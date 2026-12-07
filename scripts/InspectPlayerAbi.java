import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.TreeSet;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.value.IntEncodedValue;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;

/** Read-only inventory for a locally supplied stock APK. No patching, account data or network. */
class InspectPlayerAbi {
    private static final int MAX_OUTPUT=3000;
    private static boolean relevant(String s){
        String t=s.toLowerCase(Locale.ROOT);
        return t.contains("player")||t.contains("queue")||t.contains("lyrics")||t.contains("playlist");
    }
    private static boolean knownType(String t){
        return t.startsWith("Lcom/spotify/player/esperanto/proto/")||
            t.startsWith("Lspotify/playlist/esperanto/proto/")||
            t.startsWith("Lcom/spotify/player/model/command/")||
            ((t.startsWith("Lcom/spotify/")||t.startsWith("Lspotify/"))&&t.toLowerCase(Locale.ROOT).contains("lyrics")&&t.contains("/proto/"));
    }
    private static void add(TreeSet<String> out,String line){
        if(out.size()<MAX_OUTPUT)out.add(line);
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=1)throw new IllegalArgumentException("Usage: InspectPlayerAbi.java <local-stock.apk>");
        File apk=new File(args[0]);
        if(!apk.isFile()||apk.length()>512L*1024*1024)throw new IllegalArgumentException("Expected an APK up to 512 MiB");
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=Files.newInputStream(apk.toPath())){
            byte[] buffer=new byte[65536];int n;
            while((n=in.read(buffer))!=-1)sha.update(buffer,0,n);
        }
        System.out.println("APK SHA-256: "+HexFormat.of().formatHex(sha.digest()));
        var container=DexFileFactory.loadDexContainer(apk,Opcodes.forApi(35));
        TreeSet<String> fields=new TreeSet<>(),routes=new TreeSet<>(),models=new TreeSet<>();
        for(String entry:container.getDexEntryNames()){
            for(var cls:container.getEntry(entry).getDexFile().getClasses()){
                String type=cls.getType();
                if(type.startsWith("Lapp/spicetify/"))continue;
                if(knownType(type)){
                    for(var field:cls.getStaticFields()){
                        if(field.getName().endsWith("_FIELD_NUMBER")&&field.getInitialValue() instanceof IntEncodedValue value)
                            add(fields,type+" "+field.getName()+"="+value.getValue());
                    }
                    if(type.startsWith("Lcom/spotify/player/model/command/"))for(var method:cls.getMethods())
                        add(models,type+"->"+method.getName()+method.getParameterTypes()+":"+method.getReturnType());
                }
                for(var method:cls.getMethods()){
                    if(method.getImplementation()==null)continue;
                    for(var instruction:method.getImplementation().getInstructions()){
                        if(instruction instanceof ReferenceInstruction ref&&ref.getReference() instanceof StringReference sr){
                            String value=sr.getString();
                            if(value.length()<=180&&value.matches("sp://esperanto/[A-Za-z0-9_.]+/[A-Za-z0-9_]+")&&relevant(value))
                                add(routes,value+" in "+type+"->"+method.getName());
                        }
                    }
                }
            }
        }
        System.out.println("FIELD CONSTANTS (max "+MAX_OUTPUT+")");fields.forEach(System.out::println);
        System.out.println("EXACT ROUTE LITERALS (max "+MAX_OUTPUT+")");routes.forEach(System.out::println);
        System.out.println("PLAYER COMMAND MODEL SIGNATURES (max "+MAX_OUTPUT+")");models.forEach(System.out::println);
        System.out.println("Static inventory only; routes, request schemas and responses require further validation.");
    }
}

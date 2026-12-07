import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.value.IntEncodedValue;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;

/** Read-only inventory for a locally supplied stock APK/APKM. No patching, account data or network. */
class InspectPlayerAbi {
    private static final int MAX_OUTPUT=3000;
    static final long MAX_APK_BYTES=512L*1024*1024;
    private static final Set<String> METHODS=Set.of("GetState","GetQueue","AddToQueue","SetQueue","PlayAsNextInQueue",
        "Pause","Resume","SeekTo","SkipPrev","SkipNext","Play","SetOptions","SetShuffle","SetRepeat","Modify",
        "GetLyrics","GetLyricsV3","Get","GetColorLyrics","GetPlaylist","GetPlaylistContent","GetRootlist");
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
    private static boolean service(String s){
        return s.length()<=180&&s.matches("(?:com[.])?spotify[.][A-Za-z0-9_.]+")&&s.contains("esperanto")&&relevant(s);
    }
    private static void add(TreeSet<String> out,String line){
        if(out.size()<MAX_OUTPUT)out.add(line);
    }
    private static String sha256(Path file)throws Exception{
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=Files.newInputStream(file)){
            byte[] buffer=new byte[65536];int n;
            while((n=in.read(buffer))!=-1)sha.update(buffer,0,n);
        }
        return HexFormat.of().formatHex(sha.digest());
    }
    /** Extract only the exact root base.apk to a caller-owned temporary file, never any entry path. */
    static void extractBase(File archive,Path output,long limit)throws IOException{
        if(limit<1||limit>MAX_APK_BYTES||!archive.isFile()||archive.length()>MAX_APK_BYTES)throw new IOException("Invalid archive or limit");
        try(ZipFile zip=new ZipFile(archive)){
            if(zip.size()>256)throw new IOException("Too many split archive entries");
            ZipEntry base=null;
            var entries=zip.entries();
            while(entries.hasMoreElements()){
                ZipEntry entry=entries.nextElement();
                if("base.apk".equals(entry.getName())){
                    if(base!=null||entry.isDirectory())throw new IOException("Ambiguous base APK");
                    base=entry;
                }
            }
            if(base==null||base.getSize()<1||base.getSize()>limit)throw new IOException("Missing or oversized root base APK");
            try(InputStream in=zip.getInputStream(base);OutputStream out=Files.newOutputStream(output)){
                byte[] buffer=new byte[65536];long total=0;int n;
                while((n=in.read(buffer))!=-1){
                    total+=n;if(total>limit)throw new IOException("Base APK exceeds size limit");out.write(buffer,0,n);
                }
                if(total!=base.getSize())throw new IOException("Base APK size mismatch");
            }
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=1)throw new IllegalArgumentException("Usage: InspectPlayerAbi.java <local-stock.apk|local-stock.apkm>");
        File supplied=new File(args[0]);
        if(!supplied.isFile()||supplied.length()>MAX_APK_BYTES)throw new IllegalArgumentException("Expected an APK/APKM up to 512 MiB");
        boolean split=supplied.getName().toLowerCase(Locale.ROOT).endsWith(".apkm");
        Path temporary=null;
        try{
            File apk=supplied;
            if(split){
                System.out.println("APKM SHA-256: "+sha256(supplied.toPath()));
                temporary=Files.createTempFile("spotify-abi-base-",".apk");
                extractBase(supplied,temporary,MAX_APK_BYTES);apk=temporary.toFile();
            }
            System.out.println((split?"Base APK SHA-256: ":"APK SHA-256: ")+sha256(apk.toPath()));
            inspect(apk);
        }finally{if(temporary!=null)Files.deleteIfExists(temporary);}
    }
    private static void inspect(File apk)throws Exception{
        var container=DexFileFactory.loadDexContainer(apk,Opcodes.forApi(35));
        TreeSet<String> fields=new TreeSet<>(),routes=new TreeSet<>(),models=new TreeSet<>(),callSites=new TreeSet<>();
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
                    TreeSet<String> services=new TreeSet<>(),methods=new TreeSet<>(),calls=new TreeSet<>();
                    for(var instruction:method.getImplementation().getInstructions()){
                        if(!(instruction instanceof ReferenceInstruction ref))continue;
                        if(ref.getReference() instanceof StringReference sr){
                            String value=sr.getString();
                            if(value.length()<=180&&value.matches("sp://esperanto/[A-Za-z0-9_.]+/[A-Za-z0-9_]+")&&relevant(value))
                                add(routes,value+" in "+type+"->"+method.getName());
                            if(service(value)&&services.size()<16)services.add(value);
                            if(METHODS.contains(value)&&methods.size()<16)methods.add(value);
                        }else if(ref.getReference() instanceof MethodReference mr){
                            String owner=mr.getDefiningClass();
                            if(owner.endsWith("/ClientBase;")&&(mr.getName().equals("callSingle")||mr.getName().equals("callStream"))&&calls.size()<16)
                                calls.add(owner+"->"+mr.getName()+mr.getParameterTypes()+":"+mr.getReturnType());
                        }
                    }
                    if(!services.isEmpty()&&!methods.isEmpty()&&!calls.isEmpty())
                        add(callSites,type+"->"+method.getName()+method.getParameterTypes()+":"+method.getReturnType()
                            +" services="+services+" method literals="+methods+" client calls="+calls);
                }
            }
        }
        System.out.println("FIELD CONSTANTS (max "+MAX_OUTPUT+")");fields.forEach(System.out::println);
        System.out.println("EXACT ROUTE LITERALS (max "+MAX_OUTPUT+")");routes.forEach(System.out::println);
        System.out.println("PLAYER COMMAND MODEL SIGNATURES (max "+MAX_OUTPUT+")");models.forEach(System.out::println);
        System.out.println("CLIENT CALL-SITE CANDIDATES (max "+MAX_OUTPUT+")");callSites.forEach(System.out::println);
        System.out.println("Static inventory only; co-occurring literals do not prove argument flow, authorization or runtime support.");
    }
}

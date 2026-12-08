package app.spicetify.extension.spotify.addons;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Portable plan only: immutable sources and optional validated settings, never executable package bodies. */
public final class SetupTransfer {
    public static final int MAX_BYTES=65536;
    public static final class Item {
        public final String id,source,hash;
        public final int version;
        private final JSONObject settings;
        private Item(String id,String source,String hash,int version,JSONObject settings){
            this.id=id;this.source=source;this.hash=hash;this.version=version;this.settings=settings;
        }
        public int settingsCount(){return settings.length();}
        public JSONObject verify(AddonPackage pkg,String pinned)throws JSONException{
            if(!id.equals(pkg.id)||version!=pkg.version||!source.equals(pinned)||!hash.equals(AddonSource.fingerprint(pkg.json())))
                throw new JSONException("Downloaded package differs from setup plan");
            JSONObject out=new JSONObject();
            java.util.Iterator<String> keys=settings.keys();
            while(keys.hasNext()){
                String key=keys.next();Object value=settings.get(key);
                AddonSetting match=null;
                for(AddonSetting s:pkg.settings)if(s.key.equals(key))match=s;
                if(match==null||!match.valid(value))throw new JSONException("Invalid imported setting: "+key);
                out.put(key,value);
            }
            return out;
        }
    }
    private SetupTransfer(){}
    public static String export(AddonStore store,boolean includeSettings)throws JSONException{
        JSONArray items=new JSONArray();
        for(AddonStore.Entry entry:store.list()){
            JSONObject settings=includeSettings?store.settings(entry):new JSONObject();
            items.put(new JSONObject().put("id",entry.addon.id).put("source",entry.source)
                    .put("version",entry.addon.version).put("packageHash",AddonSource.fingerprint(entry.addon.json()))
                    .put("settings",settings));
        }
        JSONObject setup=new JSONObject().put("schema",1).put("addons",items);
        String raw=setup.toString(2);
        if(raw.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)raw=setup.toString();
        if(raw.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new JSONException("Setup exceeds 64 KiB");
        return raw;
    }
    public static List<Item> parse(String raw)throws JSONException{
        if(raw==null||raw.length()>MAX_BYTES||raw.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new JSONException("Setup exceeds 64 KiB");
        JSONObject obj=StrictJson.object(raw,MAX_BYTES);
        if(obj.length()!=2||!Integer.valueOf(1).equals(obj.get("schema")))throw new JSONException("Unsupported setup format");
        JSONArray rows=obj.getJSONArray("addons");
        List<Item> items=new ArrayList<>();HashSet<String> ids=new HashSet<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(row.length()!=5||!(row.get("id") instanceof String)||!(row.get("source") instanceof String)||!(row.get("packageHash") instanceof String))throw new JSONException("Invalid setup row");
            String id=row.getString("id"),source=row.getString("source"),hash=row.getString("packageHash");
            Object version=row.get("version");
            if(!id.matches("[a-z0-9][a-z0-9._-]{0,63}")||!ids.add(id)||!hash.matches("[a-f0-9]{64}")||!(version instanceof Integer)||(Integer)version<1)throw new JSONException("Invalid setup identity");
            AddonSource.publisher(source);
            JSONObject settings=row.getJSONObject("settings");
            if(settings.length()>8)throw new JSONException("Too many settings");
            java.util.Iterator<String> keys=settings.keys();
            while(keys.hasNext()){
                String key=keys.next();Object value=settings.get(key);
                if(!key.matches("[A-Za-z0-9_.-]{1,48}")||!(value instanceof Boolean||value instanceof Integer||value instanceof String)||value instanceof String&&(((String)value).length()>120||((String)value).matches("(?s).*\\p{C}.*")))throw new JSONException("Invalid setup setting");
            }
            items.add(new Item(id,source,hash,(Integer)version,new JSONObject(settings.toString())));
        }
        return Collections.unmodifiableList(items);
    }
}

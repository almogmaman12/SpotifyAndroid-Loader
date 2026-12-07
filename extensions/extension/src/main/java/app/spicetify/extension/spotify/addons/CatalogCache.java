package app.spicetify.extension.spotify.addons;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import org.json.JSONException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Bounded app-private metadata cache. Never caches executable package bodies. */
public final class CatalogCache {
    private static final Object LOCK=new Object();
    private final SharedPreferences prefs;
    public CatalogCache(Context c){prefs=c.getApplicationContext().getSharedPreferences("spotify_android_catalog_cache_v1",Context.MODE_PRIVATE);}
    public static final class Cached {
        public final AddonCatalog catalog;
        public final long savedAt;
        Cached(AddonCatalog catalog,long savedAt){this.catalog=catalog;this.savedAt=savedAt;}
    }
    static String key(String source){return AddonSource.fingerprint(AddonSource.publisher(source)+"\n"+AddonSource.path(source));}
    private static boolean sameSource(String source,String pinned){return key(source).equals(key(pinned));}
    public void save(String source,String pinned,String raw)throws JSONException{
        if(!sameSource(source,pinned)||raw.getBytes(StandardCharsets.UTF_8).length>AddonPackage.MAX_BYTES)throw new JSONException("Invalid cached catalog");
        AddonCatalog.parse(pinned,raw);
        synchronized(LOCK){
            String id=key(source);
            SharedPreferences.Editor editor=prefs.edit();
            Map<String,?> all=prefs.getAll();
            if(all.size()>=9&&!all.containsKey(id)){
                String oldest=null;long time=Long.MAX_VALUE;
                for(Map.Entry<String,?> e:all.entrySet()){
                    long at=0;
                    try{at=new JSONObject(String.valueOf(e.getValue())).getLong("savedAt");}catch(Exception ignored){}
                    if(oldest==null||at<time){oldest=e.getKey();time=at;}
                }
                if(oldest!=null)editor.remove(oldest);
            }
            String value=new JSONObject().put("pinned",pinned).put("raw",raw).put("savedAt",System.currentTimeMillis()).toString();
            if(!editor.putString(id,value).commit())throw new JSONException("Unable to save catalog cache");
        }
    }
    public Cached get(String source){
        synchronized(LOCK){
            try{
                JSONObject row=new JSONObject(prefs.getString(key(source),"{}"));
                String pinned=row.getString("pinned"),raw=row.getString("raw");
                long at=row.getLong("savedAt");
                if(at<=0||!sameSource(source,pinned)||raw.getBytes(StandardCharsets.UTF_8).length>AddonPackage.MAX_BYTES)return null;
                return new Cached(AddonCatalog.parse(pinned,raw),at);
            }catch(Exception invalid){return null;}
        }
    }
    public void remove(String source){synchronized(LOCK){prefs.edit().remove(key(source)).commit();}}
    public void clear(){synchronized(LOCK){prefs.edit().clear().commit();}}
}

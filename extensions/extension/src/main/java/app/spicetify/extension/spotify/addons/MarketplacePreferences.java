package app.spicetify.extension.spotify.addons;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Collections;
import java.util.Set;

/** Local favorites are bound to repository + package path + ID, not a mutable commit or name. */
public final class MarketplacePreferences {
    private static final Object LOCK=new Object();
    private static final String KEY="favoritesV1", RECENT="recentViewsV1";
    private static final int RECENT_LIMIT=40;
    private final SharedPreferences prefs;
    public MarketplacePreferences(Context c){
        prefs=c.getApplicationContext().getSharedPreferences("spotify_android_catalogs",Context.MODE_PRIVATE);
    }
    static String identity(String source,String id){
        if(id==null||!id.matches("[a-z0-9][a-z0-9._-]{0,63}"))throw new IllegalArgumentException("Invalid package ID");
        return AddonSource.fingerprint(AddonSource.publisher(source)+"\n"+AddonSource.path(source)+"\n"+id);
    }
    public boolean favorite(AddonCatalog.Item item){return favorite(item.url,item.id);}
    boolean favorite(String source,String id){
        synchronized(LOCK){return prefs.getStringSet(KEY,Collections.emptySet()).contains(identity(source,id));}
    }
    public void setFavorite(AddonCatalog.Item item,boolean favorite){setFavorite(item.url,item.id,favorite);}
    void setFavorite(String source,String id,boolean favorite){
        synchronized(LOCK){
            Set<String> values=new HashSet<>(prefs.getStringSet(KEY,Collections.emptySet()));
            String key=identity(source,id);
            if(favorite){
                if(values.size()>=256&&!values.contains(key))throw new IllegalStateException("Maximum 256 favorites");
                values.add(key);
            }else values.remove(key);
            if(!prefs.edit().putStringSet(KEY,values).commit())throw new IllegalStateException("Unable to save favorites");
        }
    }
    /** Bounded local recency list. Store only hashed identities, never names or account data. */
    private java.util.List<String> recent(){
        java.util.List<String> out=new java.util.ArrayList<>();
        try{
            String raw=prefs.getString(RECENT,"[]");
            if(raw.length()>4096)return out;
            org.json.JSONArray values=new org.json.JSONArray(raw);
            for(int i=0;i<values.length()&&out.size()<RECENT_LIMIT;i++){
                Object value=values.get(i);
                if(value instanceof String&&((String)value).matches("[a-f0-9]{64}")&&!out.contains(value))out.add((String)value);
            }
        }catch(org.json.JSONException|ClassCastException ignored){}
        return out;
    }
    public void viewed(AddonCatalog.Item item){viewed(item.url,item.id);}
    void viewed(String source,String id){
        synchronized(LOCK){
            String key=identity(source,id);
            java.util.List<String> entries=recent();
            if(!entries.isEmpty()&&key.equals(entries.get(0)))return;
            entries.remove(key);entries.add(0,key);
            if(entries.size()>RECENT_LIMIT)entries.subList(RECENT_LIMIT,entries.size()).clear();
            if(!prefs.edit().putString(RECENT,new org.json.JSONArray(entries).toString()).commit())throw new IllegalStateException("Unable to save browsing history");
        }
    }
    /** Rank 0 is most recent; -1 means not viewed in retained local history. */
    public int recentRank(AddonCatalog.Item item){return recentRank(item.url,item.id);}
    int recentRank(String source,String id){synchronized(LOCK){return recent().indexOf(identity(source,id));}}
    public void clearRecent(){
        synchronized(LOCK){if(!prefs.edit().remove(RECENT).commit())throw new IllegalStateException("Unable to clear browsing history");}
    }
    public void clear(){
        synchronized(LOCK){if(!prefs.edit().remove(KEY).commit())throw new IllegalStateException("Unable to clear favorites");}
    }
}

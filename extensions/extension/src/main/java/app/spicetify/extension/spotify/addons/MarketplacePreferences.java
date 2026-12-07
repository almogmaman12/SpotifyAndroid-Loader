package app.spicetify.extension.spotify.addons;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Collections;
import java.util.Set;

/** Local favorites are bound to repository + package path + ID, not a mutable commit or name. */
public final class MarketplacePreferences {
    private static final Object LOCK=new Object();
    private static final String KEY="favoritesV1";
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
    public void clear(){
        synchronized(LOCK){if(!prefs.edit().remove(KEY).commit())throw new IllegalStateException("Unable to clear favorites");}
    }
}

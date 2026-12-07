package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CatalogPreferences {
    private final SharedPreferences prefs;
    private static final Object LOCK=new Object();
    public CatalogPreferences(Context context) {
        prefs=context.getApplicationContext().getSharedPreferences("spotify_android_catalogs",Context.MODE_PRIVATE);
    }
    public List<String> sources() {
        synchronized(LOCK){
            List<String> result=new ArrayList<>(prefs.getStringSet("sources",Collections.emptySet()));
            Collections.sort(result);
            result.remove("https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/809b58c1bb3af1904124f40f98782d97987e70a5/catalog.json");
            result.removeIf(source->{
                try{return "almogmaman12/spotifyandroid-loader".equals(AddonSource.publisher(source))&&java.util.Arrays.asList("catalog.json","catalog-v2.json","catalog-v3.json").contains(AddonSource.path(source));}
                catch(IllegalArgumentException e){return true;}
            });
            result.add(0,AddonCatalog.OFFICIAL);
            return result;
        }
    }
    public void add(String source) {
        AddonSource.publisher(source);
        synchronized(LOCK){
            Set<String> values=new HashSet<>(prefs.getStringSet("sources",Collections.emptySet()));
            if (AddonCatalog.OFFICIAL.equals(source)) return;
            if(values.size()>=8 && !values.contains(source)) throw new IllegalArgumentException("Maximum eight custom catalogs");
            values.add(source);
            if(!prefs.edit().putStringSet("sources",values).commit()) throw new IllegalStateException("Unable to save catalogs");
        }
    }
    public void remove(String source) {
        synchronized(LOCK){
            Set<String> values=new HashSet<>(prefs.getStringSet("sources",Collections.emptySet()));
            values.remove(source);
            if(!prefs.edit().putStringSet("sources",values).commit()) throw new IllegalStateException("Unable to save catalogs");
        }
    }
}

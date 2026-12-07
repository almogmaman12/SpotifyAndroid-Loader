package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** User-controlled page pins scoped to immutable package identity, not a display name alone. */
public final class PageShortcuts {
    private static final Object LOCK=new Object();
    private static final String KEY="pagePins";
    private final SharedPreferences prefs;
    public PageShortcuts(Context c){prefs=c.getApplicationContext().getSharedPreferences("spotify_android_page_shortcuts_v1",Context.MODE_PRIVATE);}
    static String identity(String source,String id,String title){
        if(id==null||!id.matches("[a-z0-9][a-z0-9._-]{0,63}")||title==null||title.trim().isEmpty()||title.length()>60||title.matches("(?s).*\\p{C}.*"))throw new IllegalArgumentException("Invalid page identity");
        return AddonSource.fingerprint(AddonSource.publisher(source)+"\n"+AddonSource.path(source)+"\n"+id+"\n"+title);
    }
    public boolean pinned(AddonStore.Entry entry,AddonPage page){return pinned(entry.source,entry.addon.id,page.title);}
    boolean pinned(String source,String id,String title){
        synchronized(LOCK){return prefs.getStringSet(KEY,Collections.emptySet()).contains(identity(source,id,title));}
    }
    public void setPinned(AddonStore.Entry entry,AddonPage page,boolean pinned){
        if(!entry.addon.pages.contains(page))throw new IllegalArgumentException("Unknown page");
        setPinned(entry.source,entry.addon.id,page.title,pinned);
    }
    void setPinned(String source,String id,String title,boolean pinned){
        synchronized(LOCK){
            Set<String> pins=new HashSet<>(prefs.getStringSet(KEY,Collections.emptySet()));
            String key=identity(source,id,title);
            if(pinned){
                if(pins.size()>=48&&!pins.contains(key))throw new IllegalStateException("Maximum 48 page shortcuts");
                pins.add(key);
            }else pins.remove(key);
            if(!prefs.edit().putStringSet(KEY,pins).commit())throw new IllegalStateException("Could not save page shortcut");
        }
    }
    public void clear(){synchronized(LOCK){if(!prefs.edit().remove(KEY).commit())throw new IllegalStateException("Could not clear page shortcuts");}}
}

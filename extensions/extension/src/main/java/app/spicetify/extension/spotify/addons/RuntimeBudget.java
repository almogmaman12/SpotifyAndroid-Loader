package app.spicetify.extension.spotify.addons;

import java.util.LinkedHashMap;
import java.util.Map;

/** Process-local automatic execution quota. Never delay the player or enqueue a retry. */
final class RuntimeBudget {
    static final long BATCH_MS=8000,WINDOW_MS=60000;
    static final int MAX_AUTO=30, MAX_TRACKED_AUTO=64;
    private final Map<String,Window> windows=new LinkedHashMap<>();
    private static final class Window {long start;int count;Window(long start){this.start=start;}}
    synchronized boolean allow(String identity,long now,boolean explicitAction){
        if(explicitAction)return true;
        Window w=windows.get(identity);
        if(w==null){
            if(windows.size()>=MAX_TRACKED_AUTO){
                windows.entrySet().removeIf(e->now<e.getValue().start||now-e.getValue().start>=WINDOW_MS);
                if(windows.size()>=MAX_TRACKED_AUTO)return false;
            }
            w=new Window(now);windows.put(identity,w);
        }
        if(now<w.start||now-w.start>=WINDOW_MS){w.start=now;w.count=0;}
        if(w.count>=MAX_AUTO)return false;
        w.count++;return true;
    }
    static boolean exhausted(long began,long now){return now>=began&&now-began>=BATCH_MS;}
}

package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.ScriptDispatcher;
import app.spicetify.extension.spotify.addons.UpdateCenter;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;

/** Rules and isolated JavaScript events on the existing bridge. */
public final class AddonRuntime {
    private static final PlayerBridge.StateListener LISTENER = AddonRuntime::onState;
    private static volatile long generation;
    private static Context context;
    private static List<AddonStore.Entry> active = new ArrayList<>();
    private static String lastTrack;
    private static long lastToast = -3000;
    private static long lastSkip = -30000;
    private AddonRuntime() {}

    public static void reload(Context supplied) {
        Context app = supplied.getApplicationContext();
        PlayerBridge.post(() -> {
            generation++;
            PlayerBridge.removeStateListener(LISTENER);
            active = new ArrayList<>();
            lastTrack = null;
            context = app;
            try {
                if (!InstalledPatches.extensions()) return;
                AddonStore store = new AddonStore(app);
                if (store.safeMode()) return;
                UpdateCenter.start(app);
                for (AddonStore.Entry entry : store.list()) if (entry.enabled) active.add(entry);
                if (!active.isEmpty()) PlayerBridge.addStateListener(LISTENER);
            } catch (RuntimeException failure) {
                active.clear();
                Log.w("SpotifyAndroid", "Add-on runtime disabled", failure);
            }
        });
    }

    /** Native authority: only a current, explicitly enabled package may skip the current track. */
    public static void requestSkip(Context app, AddonStore.Entry entry, String track, java.util.function.BooleanSupplier current) {
        PlayerBridge.post(()->{
            try {
                if(!current.getAsBoolean() || !entry.addon.permissions.contains("player.skip") ||
                        !new AddonStore(app).isCurrent(entry) || !InstalledPatches.extensions())return;
                Esperanto.PlayerState state=PlayerBridge.lastState();
                long now=SystemClock.elapsedRealtime();
                if(state==null || state.advertisement || state.episode || !track.equals(state.trackUri) || now-lastSkip<30000)return;
                lastSkip=now;
                PlayerBridge.call(Esperanto.CONTEXT_PLAYER,"SkipNext",Esperanto.skipNext(),new PlayerBridge.Result(){
                    @Override public void done(byte[] body){
                        try{if(Esperanto.parseResult(body)!=Esperanto.OK)Log.w("SpotifyAndroid","Spotify refused add-on skip");}
                        catch(Exception e){Log.w("SpotifyAndroid","Could not read skip result",e);}
                    }
                    @Override public void failed(String reason){Log.w("SpotifyAndroid","Add-on skip failed: "+reason);}
                });
            }catch(RuntimeException e){Log.w("SpotifyAndroid","Add-on skip rejected",e);}
        });
    }

    private static String bounded(String value) { return value == null ? "" : value.substring(0, Math.min(value.length(), 256)); }

    private static void onState(Esperanto.PlayerState state) {
        String uri = state.trackUri;
        if (uri == null || state.advertisement || state.episode || !uri.startsWith("spotify:track:")) {
            lastTrack = null;
            return;
        }
        if (uri.equals(lastTrack)) return;
        String previous = lastTrack;
        lastTrack = uri;
        // Establish baseline silently, then emit only on changes. Globally rate-limit notifications.
        long now = SystemClock.elapsedRealtime();
        if (previous == null || active.isEmpty()) return;
        if (now - lastToast < 3000) return;
        lastToast = now;
        List<AddonStore.Entry> scripts = new ArrayList<>();
        for (AddonStore.Entry entry : active) if (entry.addon.script != null) scripts.add(entry);
        long scriptTicket = generation;
        if (!scripts.isEmpty()) {
            try {
                JSONArray artists = new JSONArray();
                for (String artist : state.artistUris) if (artists.length() < 16) artists.put(bounded(artist));
                JSONObject track = new JSONObject().put("uri", uri).put("name", bounded(state.trackName))
                        .put("artist", bounded(state.artistName)).put("album", bounded(state.albumName)).put("artistUris", artists);
                ScriptDispatcher.dispatch(context, scripts, track, () -> scriptTicket == generation && InstalledPatches.extensions());
            } catch (JSONException error) { Log.w("SpotifyAndroid", "Could not build track event", error); }
        }
        StringBuilder text = new StringBuilder();
        List<String> ids = new ArrayList<>();
        for (AddonStore.Entry entry : active) {
            if (entry.addon.script != null) continue;
            if (text.length() != 0) text.append("\n");
            text.append(entry.addon.message);
            ids.add(entry.addon.id);
            if (text.length() >= 120) break;
        }
        if (ids.isEmpty()) return;
        String message = text.substring(0, Math.min(120, text.length()));
        long ticket = generation;
        Context app = context;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                if (ticket != generation || !InstalledPatches.extensions()) return;
                AddonStore store = new AddonStore(app);
                if (store.safeMode()) return;
                List<String> stillEnabled = new ArrayList<>();
                for (AddonStore.Entry entry : store.list()) if (entry.enabled) stillEnabled.add(entry.addon.id);
                if (!stillEnabled.containsAll(ids)) return;
                Toast.makeText(app, message, Toast.LENGTH_SHORT).show();
            } catch (RuntimeException failure) {
                Log.w("SpotifyAndroid", "Add-on notification failed", failure);
            }
        });
    }
}

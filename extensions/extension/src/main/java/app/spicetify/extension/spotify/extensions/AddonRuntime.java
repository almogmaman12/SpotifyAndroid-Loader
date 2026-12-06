package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.ScriptDispatcher;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import java.util.ArrayList;
import java.util.List;

/** Rules and isolated JavaScript events on the existing bridge. */
public final class AddonRuntime {
    private static final PlayerBridge.StateListener LISTENER = AddonRuntime::onState;
    private static volatile long generation;
    private static Context context;
    private static List<AddonStore.Entry> active = new ArrayList<>();
    private static String lastTrack;
    private static long lastToast = -3000;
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
                for (AddonStore.Entry entry : store.list()) if (entry.enabled) active.add(entry);
                if (!active.isEmpty()) PlayerBridge.addStateListener(LISTENER);
            } catch (RuntimeException failure) {
                active.clear();
                Log.w("SpotifyAndroid", "Add-on runtime disabled", failure);
            }
        });
    }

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
        if (previous == null || now - lastToast < 3000 || active.isEmpty()) return;
        lastToast = now;
        List<AddonStore.Entry> scripts = new ArrayList<>();
        for (AddonStore.Entry entry : active) if (entry.addon.script != null) scripts.add(entry);
        long scriptTicket = generation;
        if (!scripts.isEmpty()) ScriptDispatcher.dispatch(context, scripts, uri, () -> scriptTicket == generation && InstalledPatches.extensions());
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

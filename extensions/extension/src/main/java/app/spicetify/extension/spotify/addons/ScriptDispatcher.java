package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import app.spicetify.extension.spotify.extensions.AddonRuntime;
import java.util.List;
import org.json.JSONObject;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** One bounded worker, no backlog; player callbacks never wait for downloaded code. */
public final class ScriptDispatcher {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "SpotifyAndroid JavaScript");
        thread.setDaemon(true);
        return thread;
    });
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private ScriptDispatcher() {}

    /** Explicit developer preview shares the bounded worker with production, but never records or dispatches output. */
    public static boolean preview(Context supplied,AddonPackage addon,String event,java.util.function.Consumer<String> complete){
        Context context=supplied.getApplicationContext();
        if(addon.script==null||!PreviewFixture.events(addon).contains(event)||new AddonStore(context).safeMode()||!BUSY.compareAndSet(false,true))return false;
        WORKER.execute(()->{
            String result;
            try{
                if(new AddonStore(context).safeMode()||Build.VERSION.SDK_INT<26)throw new IllegalStateException("Preview unavailable");
                ScriptResult output=ScriptSandbox.evaluate(context,addon,PreviewFixture.input(addon,event),new JSONObject(),PreviewFixture.settings(addon));
                result=new AddonStore(context).safeMode()?"Preview cancelled by safe mode":PreviewFixture.output(output,event).toString(2);
            }catch(Exception|LinkageError e){result="Preview failed: "+e.getClass().getSimpleName();}
            finally{BUSY.set(false);}
            final String display=result;
            new Handler(Looper.getMainLooper()).post(()->complete.accept(display));
        });
        return true;
    }

    public static boolean dispatch(Context context, List<AddonStore.Entry> entries, JSONObject track, BooleanSupplier current) {
        if (!BUSY.compareAndSet(false, true)) {RuntimeMetrics.dropped();return false;}
        WORKER.execute(() -> {
            try {
                AddonStore store = new AddonStore(context);
                boolean notified = false;
                for (AddonStore.Entry entry : entries) {
                    if (!current.getAsBoolean()) break;
                    if (!store.isCurrent(entry)) continue;
                    long started=android.os.SystemClock.elapsedRealtime();boolean success=false,marked=false;
                    try {
                        if (Build.VERSION.SDK_INT < 26) throw new IllegalStateException("Requires Android 8+");
                        JSONObject input=new JSONObject(track.toString());
                        if(entry.addon.api<4){input.remove("contextUri");input.remove("playlist");input.remove("contextChanged");input.remove("trackChanged");}
                        else if(!entry.addon.permissions.contains("playlist.read"))input.remove("playlist");
                        if(entry.addon.api<5 || !entry.addon.permissions.contains("playlist.read"))input.remove("playlistScan");
                        if(entry.addon.api<5 || !entry.addon.permissions.contains("library.read"))input.remove("library");
                        if(entry.addon.api<5){input.remove("event");
                            JSONObject playlist=input.optJSONObject("playlist");
                            if(playlist!=null){for(String key:new String[]{"scanned","complete","position","positionStatus","order","previous","next"})playlist.remove(key);}
                        }
                        if(entry.addon.api<9||!entry.addon.permissions.contains("events.playback")||!entry.addon.permissions.contains("timeline.read"))input.remove("playbackChanged");
                        if(entry.addon.api<9||!entry.addon.permissions.contains("events.playback")||!entry.addon.permissions.contains("queue.read"))input.remove("queueChanged");
                        if(entry.addon.api<8||!entry.addon.permissions.contains("timeline.read"))input.remove("timeline");
                        if(entry.addon.api<8||!entry.addon.permissions.contains("queue.read"))input.remove("queue");
                        if(entry.addon.api<7||!entry.addon.permissions.contains("ui.pages"))input.remove("actionKey");
                        if(entry.addon.api<6){input.remove("trackUid");input.remove("occurrenceChanged");}
                        if(entry.addon.api<6||!entry.addon.permissions.contains("library.read"))input.remove("extendedLibrary");
                        if(entry.addon.api<6||!entry.addon.permissions.contains("library.tracks"))input.remove("likedTracks");
                        if(entry.addon.api<6||!entry.addon.permissions.contains("volume.read"))input.remove("volume");
                        if("timer".equals(track.optString("event")) && !entry.addon.permissions.contains("events.timer"))continue;
                        if(!store.beginEvaluation(entry))continue;
                        marked=true;
                        ScriptResult result = ScriptSandbox.evaluate(context, entry.addon, input, store.storage(entry), store.settings(entry));
                        store.finishEvaluation(entry);marked=false;
                        success=true;
                        if (!current.getAsBoolean() || !store.record(entry, result)) continue;
                        if (result.skip && "state".equals(track.optString("event"))) AddonRuntime.requestSkip(context,entry,track.getString("uri"),track.optString("trackUid"),current);
                        if (!result.play.isEmpty() && "state".equals(track.optString("event"))) AddonRuntime.requestPlay(context,entry,track.getString("uri"),track.optString("trackUid"),result.play,current);
                        if(result.volume!=null && "state".equals(track.optString("event")))AddonRuntime.requestVolume(context,entry,track.getString("uri"),track.optString("trackUid"),result.volume,current);
                        if(!result.transport.isEmpty()&&"pageAction".equals(track.optString("event")))AddonRuntime.requestTransport(context,entry,track.getString("uri"),track.optString("trackUid"),result.transport,current);
                        String message = result.toast;
                        if (!notified && !message.isEmpty() && current.getAsBoolean() && store.isCurrent(entry)) {
                            new Handler(Looper.getMainLooper()).post(() -> {
                                try {
                                    if (current.getAsBoolean() && store.isCurrent(entry))
                                        Toast.makeText(context, entry.addon.name + ": " + message, Toast.LENGTH_SHORT).show();
                                } catch (RuntimeException error) { Log.w("SpotifyAndroid", "Toast failed", error); }
                            });
                            notified = true;
                        }
                    } catch (Exception | LinkageError error) {
                        Log.w("SpotifyAndroid", "JavaScript evaluation failed: " + entry.addon.id, error);
                        if (current.getAsBoolean()) {
                            try { store.failIfCurrent(entry, "JavaScript failed (" + error.getClass().getSimpleName() + "). Re-enable to retry."); }
                            catch (Exception persistError) { Log.w("SpotifyAndroid", "Could not disable failed add-on", persistError); }
                        }
                    }finally{try{if(marked)store.finishEvaluation(entry);}finally{RuntimeMetrics.sample(entry.addon.id,android.os.SystemClock.elapsedRealtime()-started,success);}}
                }
            } finally { BUSY.set(false); }
        });
        return true;
    }
}

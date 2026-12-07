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
    private static final RuntimeBudget BUDGET=new RuntimeBudget();
    private static final java.util.Set<String> STARTED=new java.util.LinkedHashSet<>();
    private static String resumeAt;
    private ScriptDispatcher() {}
    private static String identity(AddonStore.Entry e){return e.source+"#"+e.addon.id;}
    public static synchronized boolean hasStarted(AddonStore.Entry e){return STARTED.contains(identity(e));}
    private static synchronized void markStarted(AddonStore.Entry e){
        if(STARTED.size()>=128&&!STARTED.contains(identity(e)))STARTED.remove(STARTED.iterator().next());
        STARTED.add(identity(e));
    }

    /** Explicit developer preview shares the bounded worker with production, but never records or dispatches output. */
    public static boolean preview(Context supplied,AddonPackage addon,String event,java.util.function.Consumer<String> complete){
        return preview(supplied,addon,event,()->true,complete);
    }
    public static boolean preview(Context supplied,AddonPackage addon,String event,BooleanSupplier current,java.util.function.Consumer<String> complete){
        Context context=supplied.getApplicationContext();
        if(!current.getAsBoolean()||addon.script==null||!PreviewFixture.events(addon).contains(event)||new AddonStore(context).safeMode()||!BUSY.compareAndSet(false,true))return false;
        WORKER.execute(()->{
            String result;
            try{
                if(!current.getAsBoolean()||new AddonStore(context).safeMode()||Build.VERSION.SDK_INT<26)throw new IllegalStateException("Preview unavailable");
                ScriptResult output=ScriptSandbox.evaluate(context,addon,PreviewFixture.input(addon,event),new JSONObject(),PreviewFixture.settings(addon));
                result=!current.getAsBoolean()||new AddonStore(context).safeMode()?"Preview cancelled":PreviewFixture.output(output,event).toString(2);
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
                String event=track.optString("event");
                boolean explicit="pageAction".equals(event)||"surfaceAction".equals(event);
                long batch=android.os.SystemClock.elapsedRealtime();
                java.util.List<AddonStore.Entry> ordered=new java.util.ArrayList<>(entries);
                if(!explicit&&resumeAt!=null){
                    for(int i=0;i<ordered.size();i++)if(identity(ordered.get(i)).equals(resumeAt)){java.util.Collections.rotate(ordered,-i);break;}
                    resumeAt=null;
                }
                for (AddonStore.Entry entry : ordered) {
                    if (!current.getAsBoolean()) break;
                    if (!store.isCurrent(entry)) continue;
                    if("startup".equals(event)&&hasStarted(entry))continue;
                    if("nativeStateChanged".equals(event)&&(entry.addon.api<13||!entry.addon.permissions.contains("events.nativeState")||!entry.addon.permissions.contains("native.state")))continue;
                    long now=android.os.SystemClock.elapsedRealtime();
                    if(!explicit&&RuntimeBudget.exhausted(batch,now)){
                        if(resumeAt==null)resumeAt=identity(entry);
                        RuntimeMetrics.skipped(entry.addon.id,true);continue;
                    }
                    if(!BUDGET.allow(identity(entry),now,explicit)){RuntimeMetrics.skipped(entry.addon.id,false);continue;}
                    long started=android.os.SystemClock.elapsedRealtime(),cpuStarted=android.os.SystemClock.currentThreadTimeMillis();boolean success=false,marked=false;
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
                        if(entry.addon.api<12||!entry.addon.permissions.contains("native.state"))input.remove("nativeState");
                        if(entry.addon.api<12||!entry.addon.permissions.contains("native.queue")||!"pageAction".equals(event))input.remove("nativeQueue");
                        if(entry.addon.api<8||!entry.addon.permissions.contains("timeline.read"))input.remove("timeline");
                        if(entry.addon.api<8||!entry.addon.permissions.contains("queue.read"))input.remove("queue");
                        boolean surface=entry.addon.api>=11&&entry.addon.permissions.contains("ui.actions")&&"surfaceAction".equals(event);
                        if(!surface){input.remove("surface");input.remove("targetUri");}
                        if(!surface&&(entry.addon.api<7||!entry.addon.permissions.contains("ui.pages")))input.remove("actionKey");
                        if(entry.addon.api<6){input.remove("trackUid");input.remove("occurrenceChanged");}
                        if(entry.addon.api<6||!entry.addon.permissions.contains("library.read"))input.remove("extendedLibrary");
                        if(entry.addon.api<6||!entry.addon.permissions.contains("library.tracks"))input.remove("likedTracks");
                        if(entry.addon.api<6||!entry.addon.permissions.contains("volume.read"))input.remove("volume");
                        if("timer".equals(track.optString("event")) && !entry.addon.permissions.contains("events.timer"))continue;
                        if(entry.addon.api<18||!entry.addon.permissions.contains("native.pages.read")||!"pageAction".equals(event)||NativePageRead.forAction(entry.addon,track.optString("actionKey"))==null)input.remove("nativeListPage");
                        input.remove("lyricsLine");
                        if(entry.addon.api>=22&&entry.addon.permissions.contains("lyrics.read")&&"pageAction".equals(event)&&current.getAsBoolean()&&store.isCurrent(entry)){
                            JSONObject line=app.spicetify.extension.spotify.extensions.NativeLyrics.snapshot(context,input);
                            if(line!=null)input.put("lyricsLine",line);
                        }
                        input.remove("networkResponse");
                        if("pageAction".equals(event)&&entry.addon.api>=17&&entry.addon.permissions.contains("network.get")){
                            NetworkResource resource=NetworkResource.forAction(entry.addon,track.optString("actionKey"));
                            if(resource!=null&&current.getAsBoolean()&&store.isCurrent(entry)){
                                String body=PublicResourceFetch.get(resource,()->current.getAsBoolean()&&store.isCurrent(entry));
                                if(!current.getAsBoolean()||!store.isCurrent(entry))continue;
                                if(body!=null)input.put("networkResponse",body);
                            }
                        }
                        if(!current.getAsBoolean()||!store.isCurrent(entry))continue;
                        InstalledDraftSession.Run draft=InstalledDraftSession.capture(entry);
                        if(draft!=null){
                            try{
                                ScriptResult temporary=ScriptSandbox.evaluate(context,draft.addon,input,draft.storage,store.settings(entry));
                                if(current.getAsBoolean()&&store.isCurrent(entry))InstalledDraftSession.record(entry,draft,temporary);
                            }catch(Exception|LinkageError error){InstalledDraftSession.failed(draft);}
                            // A draft result never enters the production record/command/notification path.
                            continue;
                        }
                        if(!store.beginEvaluation(entry))continue;
                        marked=true;
                        ScriptResult result = ScriptSandbox.evaluate(context, entry.addon, input, store.storage(entry), store.settings(entry));
                        store.finishEvaluation(entry);marked=false;
                        success=true;
                        if (!current.getAsBoolean() || !store.record(entry, result)) continue;
                        if("startup".equals(event))markStarted(entry);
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
                    }finally{try{if(marked)store.finishEvaluation(entry);}finally{RuntimeMetrics.sample(entry.addon.id,android.os.SystemClock.elapsedRealtime()-started,Math.max(0,android.os.SystemClock.currentThreadTimeMillis()-cpuStarted),success);}}
                }
            } finally { BUSY.set(false); }
        });
        return true;
    }
}

package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import app.spicetify.extension.spotify.extensions.ActivityTracker;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.json.*;

/** Explicit, temporary script-only override of a read-only installed add-on. Never changes its saved package or storage. */
public final class InstalledDraftSession {
    private static final AtomicReference<InstalledDraftSession> ACTIVE=new AtomicReference<>();
    private static final Set<String> READ_ONLY=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "player.read","storage.local","logs.write","playlist.read","library.read","library.tracks","events.timer",
        "volume.read","ui.pages","timeline.read","queue.read","events.playback","ui.actions","native.state","native.queue",
        "events.nativeState","native.pages.read")));
    private final Context context;
    private final DeveloperPair pair;
    private final State state;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::refresh;
    private InstalledDraftSession(Context context,AddonStore.Entry entry,AddonPackage draft,DeveloperPair pair)throws JSONException{
        this.context=context.getApplicationContext();this.pair=pair;state=new State(entry,draft,SystemClock.elapsedRealtime()+900000L);
    }
    public static boolean eligible(AddonPackage pkg){
        return pkg!=null&&pkg.script!=null&&pkg.permissions.contains("ui.pages")&&pkg.permissions.contains("storage.local")&&
            READ_ONLY.containsAll(pkg.permissions)&&pkg.dependencies.isEmpty()&&pkg.resources.isEmpty();
    }
    static String manifest(AddonPackage pkg)throws JSONException{
        JSONObject obj=new JSONObject(pkg.json());obj.remove("script");return obj.toString();
    }
    public static boolean compatible(AddonPackage installed,AddonPackage draft){
        try{return eligible(installed)&&eligible(draft)&&manifest(installed).equals(manifest(draft));}
        catch(JSONException e){return false;}
    }
    static final class Run{
        final State state;final long generation;final AddonPackage addon;final JSONObject storage;
        Run(State state,long generation,AddonPackage addon,JSONObject storage){this.state=state;this.generation=generation;this.addon=addon;this.storage=storage;}
    }
    static final class State{
        final AddonStore.Entry entry;final long deadline;
        private AddonPackage draft;
        private long generation;
        private JSONObject storage=new JSONObject();
        private String log="";
        private boolean closed;
        State(AddonStore.Entry entry,AddonPackage draft,long deadline)throws JSONException{
            if(!compatible(entry.addon,draft))throw new JSONException("Draft manifest or permissions differ");
            this.entry=entry;this.draft=draft;this.deadline=deadline;
        }
        synchronized boolean matches(AddonStore.Entry e,long now){
            return !closed&&now<deadline&&entry.addon.id.equals(e.addon.id)&&entry.source.equals(e.source)&&
                entry.revision.equals(e.revision)&&entry.dependencyStamp.equals(e.dependencyStamp);
        }
        synchronized boolean replace(AddonPackage next)throws JSONException{
            if(closed||!compatible(entry.addon,next))return false;
            if(!next.json().equals(draft.json())){draft=next;generation++;}
            return true;
        }
        synchronized Run capture()throws JSONException{
            return closed?null:new Run(this,generation,draft,new JSONObject(storage.toString()));
        }
        synchronized boolean record(Run run,ScriptResult result)throws JSONException{
            if(closed||run.state!=this||run.generation!=generation||result.skip||!result.play.isEmpty()||
                result.volume!=null||!result.transport.isEmpty()||!result.toast.isEmpty())return false;
            storage=new JSONObject(ScriptResult.validateStorage(result.storage).toString());
            log=result.log;return true;
        }
        synchronized JSONObject values()throws JSONException{return closed?null:new JSONObject(storage.toString());}
        synchronized String description(){
            return "Temporary developer script · SHA-256 "+AddonSource.fingerprint(draft.json()).substring(0,12)+
                (log.isEmpty()?"":" · "+log);
        }
        synchronized void close(){closed=true;generation++;storage=new JSONObject();log="";}
    }
    /** Caller must show a native confirmation identifying the paired source, package and permissions. */
    public static void start(Context supplied,AddonStore.Entry entry,AddonPackage draft,DeveloperPair pair)throws JSONException{
        if(pair==null||pair.expired()||!ActivityTracker.foreground()||!new AddonStore(supplied).isCurrent(entry))
            throw new JSONException("An enabled current package and foreground pairing are required");
        InstalledDraftSession next=new InstalledDraftSession(supplied,entry,draft,pair);
        InstalledDraftSession previous=ACTIVE.getAndSet(next);
        if(previous!=null)previous.close();
        next.handler.postDelayed(next.tick,1000);
    }
    public static void stop(){InstalledDraftSession old=ACTIVE.getAndSet(null);if(old!=null)old.close();}
    private void close(){handler.removeCallbacks(tick);state.close();}
    private void stopSelf(){if(ACTIVE.compareAndSet(this,null))close();}
    private boolean usable(){
        if(ACTIVE.get()!=this)return false;
        if(pair.expired()||SystemClock.elapsedRealtime()>=state.deadline||!ActivityTracker.foreground()||!new AddonStore(context).isCurrent(state.entry)){
            stopSelf();return false;
        }
        return true;
    }
    private void refresh(){
        if(!usable())return;
        new Thread(()->{
            AddonPackage fetched=null;
            try{fetched=AddonPackage.parse(pair.fetch());}catch(Exception ignored){}
            final AddonPackage next=fetched;
            handler.post(()->{
                if(!usable())return;
                try{
                    if(next==null||!state.replace(next)){stopSelf();return;}
                    handler.postDelayed(tick,10000);
                }catch(Exception e){stopSelf();}
            });
        },"SpotifyAndroid installed draft").start();
    }
    private static InstalledDraftSession lookup(AddonStore.Entry entry){
        InstalledDraftSession s=ACTIVE.get();
        if(s==null||!s.state.entry.addon.id.equals(entry.addon.id))return null;
        if(!s.state.matches(entry,SystemClock.elapsedRealtime())||!ActivityTracker.foreground()||s.pair.expired()){
            s.stopSelf();return null;
        }
        return s;
    }
    static Run capture(AddonStore.Entry entry)throws JSONException{
        InstalledDraftSession s=lookup(entry);return s==null?null:s.state.capture();
    }
    static boolean record(AddonStore.Entry entry,Run run,ScriptResult result)throws JSONException{
        InstalledDraftSession s=lookup(entry);return s!=null&&s.state==run.state&&s.state.record(run,result);
    }
    static void failed(Run run){
        InstalledDraftSession s=ACTIVE.get();if(s!=null&&s.state==run.state)s.stopSelf();
    }
    static JSONObject values(AddonStore.Entry entry)throws JSONException{
        InstalledDraftSession s=lookup(entry);return s==null?null:s.state.values();
    }
    public static String status(AddonStore.Entry entry){
        InstalledDraftSession s=lookup(entry);return s==null?"":s.state.description();
    }
    public static String status(Context context){
        InstalledDraftSession s=ACTIVE.get();return s!=null&&s.usable()?s.state.entry.addon.name+" · "+s.state.description():"No installed developer session";
    }
}

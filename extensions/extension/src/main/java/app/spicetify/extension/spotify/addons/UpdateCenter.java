package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import app.spicetify.extension.spotify.extensions.AddonRuntime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.json.JSONException;

/** Checks are bounded to one worker, while Spotify's process is alive. No downloaded code runs here. */
public final class UpdateCenter {
    private static final Object INSTALL_LOCK=new Object();
    private static final long INTERVAL=6*60*60*1000L;
    private static final AtomicBoolean STARTED=new AtomicBoolean(), BUSY=new AtomicBoolean();
    private static final ScheduledExecutorService WORKER=Executors.newSingleThreadScheduledExecutor(r->{
        Thread t=new Thread(r,"SpotifyAndroid updates");t.setDaemon(true);return t;
    });
    private final SharedPreferences prefs;
    private final Context app;
    public static final class Candidate {
        public final int version;
        public final String source, installedSource, installedRevision, status;
        Candidate(int version,String source,String installedSource,String installedRevision,String status){
            this.version=version;this.source=source;this.installedSource=installedSource;this.installedRevision=installedRevision;this.status=status;
        }
    }
    public UpdateCenter(Context context){
        app=context.getApplicationContext();
        prefs=app.getSharedPreferences("spotify_android_update_center",Context.MODE_PRIVATE);
    }
    public boolean autoInstall(){return prefs.getBoolean("autoInstall",false);}
    public void setAutoInstall(boolean on){synchronized(INSTALL_LOCK){prefs.edit().putBoolean("autoInstall",on).apply();}}
    public boolean automatic(){return prefs.getBoolean("automatic",true);}
    public void setAutomatic(boolean on){synchronized(INSTALL_LOCK){prefs.edit().putBoolean("automatic",on).apply();}}
    public long lastScan(){return prefs.getLong("lastScan",0);}
    public boolean busy(){return BUSY.get();}
    public Candidate candidate(AddonStore.Entry entry){
        try{
            JSONObject obj=new JSONObject(prefs.getString("result:"+entry.addon.id,"{}"));
            if(!entry.source.equals(obj.optString("installedSource")) || !entry.revision.equals(obj.optString("revision")))return null;
            return new Candidate(obj.optInt("version"),obj.optString("source"),entry.source,entry.revision,obj.optString("status"));
        }catch(JSONException | ClassCastException e){return null;}
    }
    public static void start(Context context){
        Context app=context.getApplicationContext();
        if(STARTED.compareAndSet(false,true))
            WORKER.scheduleWithFixedDelay(()->{
                try{
                    UpdateCenter center=new UpdateCenter(app);
                    long elapsed=System.currentTimeMillis()-center.lastScan();
                    if(center.automatic() && (elapsed<0 || elapsed>=INTERVAL))center.scan(null);
                }catch(RuntimeException e){Log.w("SpotifyAndroid","Update scheduling failed",e);}
            },15,15,TimeUnit.MINUTES);
        UpdateCenter center=new UpdateCenter(app);
        long elapsed=System.currentTimeMillis()-center.lastScan();
        if(center.automatic() && (elapsed<0 || elapsed>=INTERVAL))center.request(false,null);
    }
    public boolean request(boolean manual,Runnable complete){
        if(!manual && !automatic() || new AddonStore(app).safeMode())return false;
        if(!BUSY.compareAndSet(false,true))return false;
        WORKER.execute(()->doScan(manual,complete));
        return true;
    }
    private void scan(Runnable complete){
        if(BUSY.compareAndSet(false,true))doScan(false,complete);
    }
    private void doScan(boolean manual,Runnable complete){
        try{
            AddonStore store=new AddonStore(app);
            if(store.safeMode() || !manual && !automatic())return;
            Map<String,String> pins=new HashMap<>();
            SharedPreferences.Editor editor=prefs.edit();
            for(String key:prefs.getAll().keySet())if(key.startsWith("result:"))editor.remove(key);
            for(AddonStore.Entry entry:store.list()){
                if(store.safeMode() || !manual && !automatic())break;
                int version=0;String source="",status;
                try{
                    String repo=AddonSource.publisher(entry.source);
                    String pinned=pins.get(repo);
                    if(pinned==null){pinned=AddonSource.latest(entry.source);pins.put(repo,pinned);}
                    source=AddonSource.atSameCommit(pinned,AddonSource.path(entry.source));
                    if(source.equals(entry.source)){status="Up to date";}
                    else{
                        String raw=AddonSource.download(source);
                        AddonPackage addon=AddonPackage.parse(raw);
                        if(!addon.id.equals(entry.addon.id))throw new SecurityException("Update ID mismatch");
                        if(addon.version>entry.addon.version){
                            PublisherTrust trust=new PublisherTrust(app);
                            String verified=trust.check(source,raw);
                            version=addon.version;
                            status=verified==null?"Update available · review required":"Signed update available";
                            boolean installed;
                            synchronized(INSTALL_LOCK){installed=autoInstall() && automatic() && !store.safeMode() && trust.installAutomatic(store,entry,addon,source,verified);}
                            if(installed){
                                status="Automatically installed v"+addon.version;
                                AddonRuntime.reload(app);
                            }
                        }else status="Up to date";
                    }
                }catch(Exception error){status="Check failed: "+error.getClass().getSimpleName();}
                try{
                    editor.putString("result:"+entry.addon.id,new JSONObject().put("version",version).put("source",source)
                            .put("installedSource",entry.source).put("revision",entry.revision).put("status",status).toString());
                }catch(JSONException ignored){}
            }
            editor.putLong("lastScan",System.currentTimeMillis()).apply();
        }catch(RuntimeException error){Log.w("SpotifyAndroid","Update scan failed",error);}
        finally{BUSY.set(false);if(complete!=null)complete.run();}
    }
}

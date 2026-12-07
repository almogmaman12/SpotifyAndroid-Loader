package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.json.JSONException;

/** Explicit user-requested discovery only. This class cannot install or execute a package. */
public final class UpdateCenter {
    private static final AtomicBoolean BUSY=new AtomicBoolean();
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"SpotifyAndroid manual update check");t.setDaemon(true);return t;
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
    public long lastScan(){return prefs.getLong("lastScan",0);}
    public boolean busy(){return BUSY.get();}
    public Candidate candidate(AddonStore.Entry entry){
        try{
            JSONObject obj=new JSONObject(prefs.getString("result:"+entry.addon.id,"{}"));
            if(!entry.source.equals(obj.optString("installedSource"))||!entry.revision.equals(obj.optString("revision")))return null;
            return new Candidate(obj.optInt("version"),obj.optString("source"),entry.source,entry.revision,obj.optString("status"));
        }catch(JSONException|ClassCastException e){return null;}
    }
    public boolean request(Runnable complete){
        if(new AddonStore(app).safeMode()||!BUSY.compareAndSet(false,true))return false;
        WORKER.execute(()->doScan(complete));return true;
    }
    private void doScan(Runnable complete){
        try{
            AddonStore store=new AddonStore(app);
            if(store.safeMode())return;
            Map<String,String> pins=new HashMap<>();
            SharedPreferences.Editor editor=prefs.edit();
            for(String key:prefs.getAll().keySet())if(key.startsWith("result:"))editor.remove(key);
            for(AddonStore.Entry entry:store.list()){
                if(store.safeMode())break;
                int version=0;String source="",status;
                try{
                    String repo=AddonSource.publisher(entry.source);
                    String pinned=pins.get(repo);
                    if(pinned==null){pinned=AddonSource.latest(entry.source);pins.put(repo,pinned);}
                    source=AddonSource.atSameCommit(pinned,AddonSource.path(entry.source));
                    if(source.equals(entry.source))status="Up to date";
                    else{
                        AddonPackage addon=AddonPackage.parse(AddonSource.download(source));
                        if(!addon.id.equals(entry.addon.id))throw new SecurityException("Update ID mismatch");
                        if(addon.version>entry.addon.version){version=addon.version;status="Update available · review required";}
                        else status="Up to date";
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

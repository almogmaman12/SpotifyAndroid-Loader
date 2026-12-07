package app.spicetify.extension.spotify.extensions;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/** One session callback, coalesced onto the existing bridge. No polling or notification listener. */
final class MediaSessionWatch {
    interface Listener {void changed(Esperanto.PlayerState state,JSONObject sample,int changed);}
    private MediaController controller;
    private MediaController.Callback callback;
    private Context app;
    private Listener listener;
    private boolean timeline,queue;
    private String trackIdentity="";
    private long lastFind=-2000;
    private final MediaEventDiff diff=new MediaEventDiff();
    void close(){
        if(controller!=null&&callback!=null)try{controller.unregisterCallback(callback);}catch(RuntimeException ignored){}
        controller=null;callback=null;app=null;listener=null;trackIdentity="";lastFind=-2000;diff.clear();
    }
    private static boolean valid(Esperanto.PlayerState s){
        return s!=null&&!s.advertisement&&!s.episode&&s.trackUri!=null&&s.trackUri.matches("spotify:track:[A-Za-z0-9]{22}");
    }
    private static String identity(Esperanto.PlayerState s){return s.trackUri+"#"+(s.trackUid==null?"":s.trackUid);}
    void update(Context context,Esperanto.PlayerState state,boolean timeline,boolean queue,Listener listener){
        if(!valid(state)||(!timeline&&!queue)){close();return;}
        String id=identity(state);
        if(!id.equals(trackIdentity)||this.timeline!=timeline||this.queue!=queue){
            close();trackIdentity=id;
        }
        this.app=context;this.listener=listener;this.timeline=timeline;this.queue=queue;
        if(controller==null){
            long now=SystemClock.elapsedRealtime();if(now-lastFind<2000)return;lastFind=now;
            try{
                MediaController candidate=MediaSessionBridge.find(context,state.trackUri);if(candidate==null)return;
                final AtomicBoolean pending=new AtomicBoolean();
                MediaController.Callback cb=new MediaController.Callback(){
                    private void signal(){
                        if(!pending.compareAndSet(false,true))return;
                        PlayerBridge.postDelayed(()->{
                            pending.set(false);
                            if(callback==this)sample();
                        },500);
                    }
                    @Override public void onPlaybackStateChanged(PlaybackState s){signal();}
                    @Override public void onMetadataChanged(MediaMetadata m){signal();}
                    @Override public void onQueueChanged(List<MediaSession.QueueItem> q){signal();}
                    @Override public void onSessionDestroyed(){PlayerBridge.post(()->{if(callback==this)close();});}
                };
                controller=candidate;callback=cb;
                candidate.registerCallback(cb,new Handler(Looper.getMainLooper()));
                sample(); // establishes a baseline, no fabricated initial transition
            }catch(RuntimeException e){close();Log.w("SpotifyAndroid","Media-session event observer unavailable",e);}
        }
    }
    private void sample(){
        try{
            if(controller==null||app==null)return;
            Esperanto.PlayerState state=PlayerBridge.lastState();
            if(!valid(state)||!identity(state).equals(trackIdentity)){close();return;}
            // Revalidate notification ownership and unique matching session before each sample.
            MediaController fresh=MediaSessionBridge.find(app,state.trackUri);
            if(fresh==null||!fresh.getSessionToken().equals(controller.getSessionToken())){close();return;}
            JSONObject data=MediaSessionBridge.snapshot(fresh,state.trackUri,timeline,queue);
            int changed=diff.accept(trackIdentity,data);
            if(data==null){close();return;}
            if(changed!=0&&listener!=null)listener.changed(state,data,changed);
        }catch(Exception e){close();Log.w("SpotifyAndroid","Media-session event unavailable",e);}
    }
}

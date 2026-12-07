package app.spicetify.extension.spotify.extensions;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.MediaDescription;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

/** Public Android APIs only. No notification listener or private Spotify route. */
final class MediaSessionBridge {
    private MediaSessionBridge(){}
    static boolean matches(String uri,String mediaId,String mediaUri){
        if(uri==null||!uri.matches("spotify:track:[A-Za-z0-9]{22}"))return false;
        return uri.equals(mediaId)||uri.equals(mediaUri)||uri.substring("spotify:track:".length()).equals(mediaId);
    }
    private static boolean matches(String uri,MediaMetadata m){
        return m!=null&&matches(uri,m.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),m.getString(MediaMetadata.METADATA_KEY_MEDIA_URI));
    }
    static MediaController find(Context app,String uri){
        NotificationManager nm=(NotificationManager)app.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null)return null;
        MediaController found=null;Set<MediaSession.Token> seen=new HashSet<>();
        for(StatusBarNotification posted:nm.getActiveNotifications()){
            if(!app.getPackageName().equals(posted.getPackageName()))continue;
            Notification n=posted.getNotification();if(n==null||n.extras==null)continue;
            Object token=n.extras.get(Notification.EXTRA_MEDIA_SESSION);
            if(!(token instanceof MediaSession.Token)||!seen.add((MediaSession.Token)token))continue;
            MediaController c=new MediaController(app,(MediaSession.Token)token);
            if(!app.getPackageName().equals(c.getPackageName())||!matches(uri,c.getMetadata()))continue;
            if(found!=null)return null;
            found=c;
        }
        return found;
    }
    static long position(long base,long duration,long updated,float speed,boolean playing,long now){
        if(base<0)return -1;
        double value=base;
        if(playing&&updated>0&&now>=updated&&!Float.isNaN(speed)&&!Float.isInfinite(speed))value+=(now-updated)*(double)speed;
        if(duration>0)value=Math.min(value,duration);
        return (long)Math.max(0,Math.min(value,Long.MAX_VALUE));
    }
    static JSONObject snapshot(Context app,String uri,boolean timeline,boolean queue)throws JSONException{
        MediaController c=find(app,uri);if(c==null)return null;
        return snapshot(c,uri,timeline,queue);
    }
    static JSONObject snapshot(MediaController c,String uri,boolean timeline,boolean queue)throws JSONException{
        MediaMetadata m=c.getMetadata();PlaybackState s=c.getPlaybackState();if(!matches(uri,m)||s==null)return null;
        JSONObject out=new JSONObject();
        long duration=m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        if(timeline){
            long pos=position(s.getPosition(),duration,s.getLastPositionUpdateTime(),s.getPlaybackSpeed(),s.getState()==PlaybackState.STATE_PLAYING,SystemClock.elapsedRealtime());
            long actions=s.getActions();MediaController.PlaybackInfo info=c.getPlaybackInfo();
            boolean local=info!=null&&info.getPlaybackType()==MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL;
            JSONArray allowed=new JSONArray();
            if(local){
                if((actions&PlaybackState.ACTION_PAUSE)!=0)allowed.put("pause");
                if((actions&PlaybackState.ACTION_PLAY)!=0)allowed.put("resume");
                if((actions&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0)allowed.put("previous");
                if((actions&PlaybackState.ACTION_SEEK_TO)!=0&&duration>0)allowed.put("seek");
            }
            String state=s.getState()==PlaybackState.STATE_PLAYING?"playing":s.getState()==PlaybackState.STATE_PAUSED?"paused":s.getState()==PlaybackState.STATE_BUFFERING?"buffering":s.getState()==PlaybackState.STATE_STOPPED?"stopped":"other";
            out.put("timeline",new JSONObject().put("positionMs",pos<0?JSONObject.NULL:pos).put("durationMs",duration>0?duration:JSONObject.NULL).put("state",state).put("local",local).put("actions",allowed).put("source","androidMediaSession"));
        }
        if(queue){
            List<MediaSession.QueueItem> items=c.getQueue();
            if(items!=null){
                JSONArray rows=new JSONArray();
                for(MediaSession.QueueItem item:items){
                    if(rows.length()>=64)break;
                    if(item==null)continue;
                    MediaDescription d=item.getDescription();if(d==null)continue;
                    String id=d.getMediaId();
                    String track=id!=null&&id.matches("spotify:track:[A-Za-z0-9]{22}")?id:null;
                    if(track==null&&d.getMediaUri()!=null&&d.getMediaUri().toString().matches("spotify:track:[A-Za-z0-9]{22}"))track=d.getMediaUri().toString();
                    rows.put(new JSONObject().put("uri",track==null?JSONObject.NULL:track).put("title",bounded(d.getTitle())).put("artist",bounded(d.getSubtitle())).put("active",item.getQueueId()==s.getActiveQueueItemId()));
                }
                out.put("queue",new JSONObject().put("items",rows).put("total",items.size()).put("truncated",items.size()>64).put("source","androidMediaSession"));
            }
        }
        if(!matches(uri,c.getMetadata()))return null;
        return out;
    }
    private static String bounded(CharSequence s){if(s==null)return "";String t=s.toString();return t.substring(0,Math.min(t.length(),160));}
    static boolean local(Context app,String uri){
        MediaController c=find(app,uri);if(c==null)return false;
        MediaController.PlaybackInfo info=c.getPlaybackInfo();
        return info!=null&&info.getPlaybackType()==MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL&&matches(uri,c.getMetadata());
    }
    static boolean transport(Context app,String uri,String command){
        MediaController c=find(app,uri);if(c==null)return false;
        MediaMetadata m=c.getMetadata();PlaybackState s=c.getPlaybackState();MediaController.PlaybackInfo info=c.getPlaybackInfo();
        if(!matches(uri,m)||s==null||info==null||info.getPlaybackType()!=MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL)return false;
        long a=s.getActions();
        if(!matches(uri,c.getMetadata()))return false;
        MediaController.TransportControls t=c.getTransportControls();
        if("pause".equals(command)&&(a&PlaybackState.ACTION_PAUSE)!=0){t.pause();return true;}
        if("resume".equals(command)&&(a&PlaybackState.ACTION_PLAY)!=0){t.play();return true;}
        if("previous".equals(command)&&(a&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0){t.skipToPrevious();return true;}
        if(command.matches("seek:[0-9]{1,9}")&&(a&PlaybackState.ACTION_SEEK_TO)!=0){
            long position=Long.parseLong(command.substring(5)),duration=m.getLong(MediaMetadata.METADATA_KEY_DURATION);
            if(duration>0&&position<=duration){t.seekTo(position);return true;}
        }
        return false;
    }
}

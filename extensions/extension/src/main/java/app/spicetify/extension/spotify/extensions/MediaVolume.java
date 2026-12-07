package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.media.AudioManager;
import android.os.SystemClock;
import org.json.JSONObject;
import org.json.JSONException;

/** Android device media stream only, never a remote Spotify Connect device. */
final class MediaVolume {
    private static long lastChange=-30000;
    private MediaVolume(){}
    private static AudioManager audio(Context app){return (AudioManager)app.getSystemService(Context.AUDIO_SERVICE);}
    static JSONObject snapshot(Context app)throws JSONException{
        AudioManager a=audio(app);if(a==null)return null;
        int max=a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int min=android.os.Build.VERSION.SDK_INT>=28?a.getStreamMinVolume(AudioManager.STREAM_MUSIC):0;
        int current=a.getStreamVolume(AudioManager.STREAM_MUSIC);
        return new JSONObject().put("current",current).put("min",min).put("max",max).put("fixed",a.isVolumeFixed()).put("scope","androidMedia");
    }
    static void set(Context app,int level){
        AudioManager a=audio(app);if(a==null||a.isVolumeFixed()||app.checkSelfPermission(android.Manifest.permission.MODIFY_AUDIO_SETTINGS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        int min=android.os.Build.VERSION.SDK_INT>=28?a.getStreamMinVolume(AudioManager.STREAM_MUSIC):0;
        int max=a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        long now=SystemClock.elapsedRealtime();
        if(level<min||level>max||now-lastChange<30000)return;
        // No volume overlay; Android may refuse on fixed-volume routes or missing host permission.
        a.setStreamVolume(AudioManager.STREAM_MUSIC,level,0);lastChange=now;
    }
}

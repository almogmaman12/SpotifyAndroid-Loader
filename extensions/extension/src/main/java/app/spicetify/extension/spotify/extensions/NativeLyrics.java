package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.os.SystemClock;
import java.lang.ref.WeakReference;
import java.util.List;
import org.json.JSONObject;
import app.spicetify.extension.spotify.settings.InstalledPatches;

/** Observe the existing rendered model only. No lyrics endpoint, entitlement override or retained lyrics copy. */
public final class NativeLyrics {
    private static final long MAX_AGE=15000;
    private static volatile Observation observed;
    private static volatile String observationStatus="Renderer not observed";
    private static volatile String readStatus="Not requested";
    public static String diagnostic(){return observationStatus+"; sample: "+readStatus;}
    private static void rejectObservation(String reason){observed=null;observationStatus=reason;}
    private static JSONObject rejectSample(String reason){readStatus=reason;return null;}
    private NativeLyrics(){}
    private static final class Observation{
        final PageActionState identity;final WeakReference<Object> model;final long at;
        Observation(PageActionState identity,Object model,long at){this.identity=identity;this.model=new WeakReference<>(model);this.at=at;}
    }
    private static Object get(Object value,String type,String field)throws ReflectiveOperationException{
        if(value==null||!type.equals(value.getClass().getName()))throw new IllegalArgumentException("Unexpected model");
        java.lang.reflect.Field f=value.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(value);
    }
    private static Object fullModel(Object rendered)throws ReflectiveOperationException{
        Object outer=get(rendered,"p.qsh0","a"),model=get(outer,"p.qyh","a");
        if(!Integer.valueOf(2).equals(get(model,"p.akh0","b"))||!Integer.valueOf(2).equals(get(model,"p.akh0","h")))return null;
        return model;
    }
    public static void observe(Object state,Object rendered){
        try{
            if(!InstalledPatches.extensions()||!ActivityTracker.foreground()){rejectObservation("Renderer outside eligible foreground");return;}
            Esperanto.PlayerState playing=PlayerBridge.lastState();
            PageActionState identity=PageActionState.capture(playing);
            if(identity==null||playing.trackUid==null||playing.trackUid.isEmpty()||!playing.trackUri.equals(get(state,"p.k0i0","a"))){rejectObservation("Renderer does not match playback");return;}
            if(fullModel(rendered)==null){rejectObservation("Renderer not eligible for synced lyrics");return;}
            observed=new Observation(identity,rendered,SystemClock.elapsedRealtime());
            observationStatus="Eligible renderer observed";
        }catch(Throwable ignored){rejectObservation("Renderer unavailable or unrecognized");}
    }
    static int currentIndex(long[] starts,long position){
        if(starts==null||starts.length==0||starts.length>256||position<0||position>999999999L)return -1;
        int selected=-1;long last=-1;
        for(int i=0;i<starts.length;i++){
            long start=starts[i];if(start<0||start>999999999L||start<=last)return -1;
            if(start<=position)selected=i;last=start;
        }
        return selected;
    }
    public static JSONObject snapshot(Context context,JSONObject event){
        Observation o=observed;
        try{
            Esperanto.PlayerState playing=PlayerBridge.lastState();
            if(o==null)return rejectSample("No eligible observation");
            if(!ActivityTracker.foreground()||!InstalledPatches.extensions())return rejectSample("Outside eligible foreground");
            if(SystemClock.elapsedRealtime()-o.at>MAX_AGE)return rejectSample("Observation expired");
            if(!o.identity.matches(playing)||!playing.trackUri.equals(event.optString("uri"))||!playing.trackUid.equals(event.optString("trackUid")))return rejectSample("Playback no longer matches");
            Object rawRenderer=o.model.get();if(rawRenderer==null)return rejectSample("Renderer was released");
            Object model=fullModel(rawRenderer);if(model==null)return rejectSample("Renderer no longer eligible");
            Object raw=get(model,"p.akh0","a");if(!(raw instanceof List))return rejectSample("Unexpected line collection");
            List<?> lines=(List<?>)raw;if(lines.isEmpty()||lines.size()>256)return rejectSample("Line count unsupported");
            JSONObject session=MediaSessionBridge.snapshot(context,playing.trackUri,true,false);
            JSONObject timeline=session==null?null:session.optJSONObject("timeline");
            if(timeline==null||!timeline.optBoolean("local")||timeline.isNull("positionMs")||!"playing".equals(timeline.optString("state"))&&!"paused".equals(timeline.optString("state")))return rejectSample("Local media position unavailable");
            long position=timeline.getLong("positionMs");long[] starts=new long[lines.size()];
            for(int i=0;i<starts.length;i++){Object value=get(lines.get(i),"p.vjh0","a");if(!(value instanceof Long))return rejectSample("Unexpected line timing");starts[i]=(Long)value;}
            int index=currentIndex(starts,position);if(index<0)return rejectSample("No safe line for current position");
            Object words=get(lines.get(index),"p.vjh0","b");
            if(!(words instanceof String)||((String)words).length()>240||((String)words).matches("(?s).*\\p{C}.*"))return rejectSample("Current line text unsupported");
            if(!ActivityTracker.foreground()||!InstalledPatches.extensions())return rejectSample("Outside eligible foreground");
            if(observed!=o||!o.identity.matches(PlayerBridge.lastState())||SystemClock.elapsedRealtime()-o.at>MAX_AGE)return rejectSample("Observation changed or expired");
            JSONObject result=new JSONObject().put("source","spotifyRenderedLyrics").put("startMs",starts[index])
                .put("nextStartMs",index+1<starts.length?starts[index+1]:JSONObject.NULL).put("positionMs",position).put("text",words);
            readStatus="Eligible synced line returned";
            return result;
        }catch(Throwable ignored){return rejectSample("Unexpected renderer format");}
    }
}

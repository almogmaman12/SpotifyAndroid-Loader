package app.spicetify.extension.spotify.extensions;

import java.io.IOException;
import org.json.JSONObject;
import org.json.JSONException;

/** Observed ContextPlayerState fields, not an extrapolated clock or a control interface. */
final class NativePlayerSnapshot {
    private Long position,duration;
    private Boolean playing,paused,buffering,shuffle,repeatContext,repeatTrack;
    static NativePlayerSnapshot parse(byte[] raw)throws IOException{
        if(raw.length>1024*1024)throw new IOException("State snapshot too large");
        NativePlayerSnapshot s=new NativePlayerSnapshot();
        Wire.Reader r=new Wire.Reader(raw);
        while(r.next())switch(r.field()){
            case 11:s.position=optionalLong(r);break;
            case 12:s.duration=optionalLong(r);break;
            case 13:s.playing=bool(r);break;
            case 14:s.paused=bool(r);break;
            case 15:s.buffering=bool(r);break;
            case 17:
                if(r.type()!=2)throw new IOException("Invalid options");
                s.options(r.message());break;
            default:r.skip();
        }
        return s;
    }
    private static Long optionalLong(Wire.Reader parent)throws IOException{
        if(parent.type()!=2)throw new IOException("Invalid optional integer");
        Wire.Reader r=parent.message();Long value=null;
        while(r.next()){
            if(r.field()==1){
                if(r.type()!=0)throw new IOException("Invalid integer");
                long v=r.varint();value=v>=0&&v<=999999999L?v:null;
            }else r.skip();
        }
        // Empty wrapper has a protobuf default of zero, but absence is not a measured value.
        return value;
    }
    private static Boolean bool(Wire.Reader r)throws IOException{
        if(r.type()!=0)throw new IOException("Invalid boolean");
        long n=r.varint();if(n!=0&&n!=1)throw new IOException("Invalid boolean");return n==1;
    }
    private void options(Wire.Reader r)throws IOException{
        while(r.next())switch(r.field()){
            case 1:shuffle=bool(r);break;
            case 2:repeatContext=bool(r);break;
            case 3:repeatTrack=bool(r);break;
            default:r.skip();
        }
    }
    /** Only known-to-known boolean transitions; no inference from absent protobuf fields. */
    static boolean optionsChanged(NativePlayerSnapshot a,NativePlayerSnapshot b){
        return a!=null&&b!=null&&(changed(a.playing,b.playing)||changed(a.paused,b.paused)
            ||changed(a.buffering,b.buffering)||changed(a.shuffle,b.shuffle)
            ||changed(a.repeatContext,b.repeatContext)||changed(a.repeatTrack,b.repeatTrack));
    }
    private static boolean changed(Boolean a,Boolean b){return a!=null&&b!=null&&!a.equals(b);}
    /** Exact option equality for cancelling superseded outputs; position changes are irrelevant. */
    static boolean sameOptions(NativePlayerSnapshot a,NativePlayerSnapshot b){
        return a==b||a!=null&&b!=null&&java.util.Objects.equals(a.playing,b.playing)
            &&java.util.Objects.equals(a.paused,b.paused)&&java.util.Objects.equals(a.buffering,b.buffering)
            &&java.util.Objects.equals(a.shuffle,b.shuffle)&&java.util.Objects.equals(a.repeatContext,b.repeatContext)
            &&java.util.Objects.equals(a.repeatTrack,b.repeatTrack);
    }
    private static Object nullable(Object v){return v==null?JSONObject.NULL:v;}
    JSONObject json()throws JSONException{
        if(position==null&&duration==null&&playing==null&&paused==null&&buffering==null&&shuffle==null&&repeatContext==null&&repeatTrack==null)return null;
        Long pos=position;
        if(pos!=null&&duration!=null&&duration>0&&pos>duration)pos=null;
        return new JSONObject().put("source","spotifyContextPlayer").put("positionMs",nullable(pos)).put("durationMs",nullable(duration))
            .put("playing",nullable(playing)).put("paused",nullable(paused)).put("buffering",nullable(buffering))
            .put("shuffle",nullable(shuffle)).put("repeatContext",nullable(repeatContext)).put("repeatTrack",nullable(repeatTrack));
    }
}

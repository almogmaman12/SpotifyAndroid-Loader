package app.spicetify.extension.spotify.extensions;

import java.io.IOException;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Bounded, read-only native Queue response; duplicates and unsupported item slots are preserved. */
final class NativeQueueSnapshot {
    private static final int LIMIT=64;
    private static final class Track {
        String uri,uid;
    }
    private static Track readTrack(Wire.Reader r)throws IOException{
        Track t=new Track();
        while(r.next()){
            if(r.field()!=1){r.skip();continue;}
            if(r.type()!=2)throw new IOException("Invalid provided track");
            Wire.Reader c=r.message();
            while(c.next()){
                if(c.field()==1||c.field()==2){
                    if(c.type()!=2)throw new IOException("Invalid track identity");
                    String value=c.string();
                    if(c.field()==1)t.uri=value;else t.uid=value;
                }else c.skip();
            }
        }
        return t;
    }
    private static Object uri(Track t){
        return t.uri!=null&&t.uri.matches("spotify:track:[A-Za-z0-9]{22}")?t.uri:JSONObject.NULL;
    }
    static final class Result {
        final JSONObject snapshot;
        final String status;
        Result(JSONObject snapshot,String status){this.snapshot=snapshot;this.status=status;}
    }
    private static Result unavailable(String status){return new Result(null,status);}
    static JSONObject parse(byte[] raw,String expectedUri,String expectedUid)throws IOException,JSONException{
        return inspect(raw,expectedUri,expectedUid).snapshot;
    }
    static Result inspect(byte[] raw,String expectedUri,String expectedUid)throws IOException,JSONException{
        if(raw==null||raw.length>1024*1024)return unavailable("Queue response missing or too large");
        if(expectedUri==null||expectedUid==null||expectedUid.isEmpty())return unavailable("Current playback occurrence unavailable");
        Wire.Reader r=new Wire.Reader(raw);Track current=null;Long revision=null;
        JSONArray next=new JSONArray(),previous=new JSONArray();int nextCount=0,previousCount=0;
        while(r.next())switch(r.field()){
            case 1:
                if(r.type()!=0)throw new IOException("Invalid queue revision");
                if(revision!=null)return unavailable("Queue revision repeated");
                revision=r.varint();break;
            case 2:if(r.type()!=2)throw new IOException("Invalid current track");current=readTrack(r.message());break;
            case 3:
                if(r.type()!=2)throw new IOException("Invalid next track");
                nextCount++;if(next.length()<LIMIT)next.put(uri(readTrack(r.message())));else r.skip();
                break;
            case 4:
                if(r.type()!=2)throw new IOException("Invalid previous track");
                previousCount++;if(previous.length()<LIMIT)previous.put(uri(readTrack(r.message())));else r.skip();
                break;
            default:r.skip();
        }
        if(current==null)return unavailable("Queue current track missing");
        if(!expectedUri.equals(current.uri))return unavailable("Queue track differs from player");
        if(current.uid==null||current.uid.isEmpty())return unavailable("Queue occurrence ID missing");
        if(!expectedUid.equals(current.uid))return unavailable("Queue occurrence differs from player");
        if(revision==null)return unavailable("Queue revision missing");
        if(revision<0)return unavailable("Queue revision has high bit set; editing unavailable");
        JSONObject snapshot=new JSONObject().put("source","spotifyContextPlayer").put("current",expectedUri)
            .put("revision",Long.toString(revision)).put("next",next).put("previous",previous)
            .put("nextCount",nextCount).put("previousCount",previousCount)
            .put("truncated",nextCount>LIMIT||previousCount>LIMIT);
        return new Result(snapshot,nextCount>LIMIT||previousCount>LIMIT?"Captured bounded queue; editing unavailable":"Captured complete queue");
    }
}

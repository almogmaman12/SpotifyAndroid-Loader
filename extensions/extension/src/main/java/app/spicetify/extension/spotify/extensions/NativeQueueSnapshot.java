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
    static JSONObject parse(byte[] raw,String expectedUri,String expectedUid)throws IOException,JSONException{
        if(raw.length>1024*1024||expectedUri==null||expectedUid==null||expectedUid.isEmpty())return null;
        Wire.Reader r=new Wire.Reader(raw);Track current=null;Long revision=null;
        JSONArray next=new JSONArray(),previous=new JSONArray();int nextCount=0,previousCount=0;
        while(r.next())switch(r.field()){
            case 1:if(r.type()!=0)throw new IOException("Invalid queue revision");revision=r.varint();break;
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
        if(current==null||!expectedUri.equals(current.uri)||!expectedUid.equals(current.uid)||revision==null||revision<0)return null;
        return new JSONObject().put("source","spotifyContextPlayer").put("current",expectedUri)
            .put("revision",Long.toString(revision)).put("next",next).put("previous",previous)
            .put("nextCount",nextCount).put("previousCount",previousCount)
            .put("truncated",nextCount>LIMIT||previousCount>LIMIT);
    }
}

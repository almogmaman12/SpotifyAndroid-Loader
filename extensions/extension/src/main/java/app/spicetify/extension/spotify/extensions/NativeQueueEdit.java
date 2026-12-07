package app.spicetify.extension.spotify.extensions;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** A conservative SetQueue builder. Preserve all untouched ProvidedTrack bytes verbatim. */
final class NativeQueueEdit {
    private static final String REV="(0|[1-9][0-9]{0,18})",INDEX="(0|[1-9]|[1-5][0-9]|6[0-3])",URI="spotify:track:[A-Za-z0-9]{22}";
    private static final int LIMIT=64;
    private NativeQueueEdit(){}
    static boolean validCommand(String command){
        return command!=null&&(command.matches("queueRemove:"+REV+":"+INDEX+":"+URI)
            ||command.matches("queueMove:"+REV+":"+INDEX+":"+INDEX+":"+URI));
    }
    private static final class Track {
        String uri,uid;
        boolean restricted;
        final byte[] raw;
        Track(byte[] raw){this.raw=raw;}
    }
    private static Track track(byte[] raw)throws IOException{
        Track t=new Track(raw);Wire.Reader r=new Wire.Reader(raw);boolean context=false;
        while(r.next()){
            if(r.field()==1){
                if(context||r.type()!=2)throw new IOException("Ambiguous context track");
                context=true;Wire.Reader c=r.message();
                while(c.next()){
                    if(c.field()==1||c.field()==2){
                        if(c.type()!=2||(c.field()==1?t.uri!=null:t.uid!=null))throw new IOException("Ambiguous identity");
                        if(c.field()==1)t.uri=c.string();else t.uid=c.string();
                    }else c.skip();
                }
            }else{
                if(r.field()==2||r.field()==3)t.restricted=true;
                r.skip();
            }
        }
        return t;
    }
    static NativeWriteRequest build(byte[] raw,String expectedUri,String expectedUid,String command)throws IOException{
        if(!validCommand(command)||raw==null||raw.length>1024*1024||expectedUri==null||expectedUid==null||expectedUid.isEmpty())return null;
        String[] args=command.split(":",command.startsWith("queueMove:")?5:4);
        boolean move=command.startsWith("queueMove:");
        long wanted;
        try{wanted=Long.parseLong(args[1]);}catch(NumberFormatException e){return null;}
        int from=Integer.parseInt(args[2]),to=move?Integer.parseInt(args[3]):-1;
        String wantedUri=args[move?4:3];
        if(move&&from==to)return null;
        Wire.Reader r=new Wire.Reader(raw);Long revision=null;Track current=null;
        List<Track> next=new ArrayList<>(),previous=new ArrayList<>();
        while(r.next())switch(r.field()){
            case 1:
                if(revision!=null||r.type()!=0)return null;
                revision=r.varint();break;
            case 2:
                if(current!=null||r.type()!=2)return null;
                current=track(r.bytes());break;
            case 3:
            case 4:
                List<Track> list=r.field()==3?next:previous;
                if(r.type()!=2||list.size()>=LIMIT)return null;
                list.add(track(r.bytes()));break;
            default:
                // Unknown queue-level fields may represent semantics we cannot preserve in SetQueue.
                return null;
        }
        if(revision==null||revision<0||revision!=wanted||current==null||current.restricted
            ||!expectedUri.equals(current.uri)||!expectedUid.equals(current.uid)
            ||from>=next.size()||(move&&to>=next.size()))return null;
        Track selected=next.get(from);
        if(selected.restricted||!wantedUri.equals(selected.uri)||selected.uid==null||selected.uid.isEmpty())return null;
        // Do not move across unavailable/restricted items or an ambiguous occurrence.
        if(move){
            for(int i=Math.min(from,to);i<=Math.max(from,to);i++){
                Track t=next.get(i);
                if(t.restricted||t.uri==null||!t.uri.matches(URI)||t.uid==null||t.uid.isEmpty())return null;
            }
        }
        int same=0;
        for(Track t:next)if(selected.uid.equals(t.uid))same++;
        if(same!=1||selected.uid.equals(current.uid))return null;
        for(Track t:previous)if(selected.uid.equals(t.uid))return null;
        next.remove(from);
        if(move)next.add(to,selected);
        Wire.Writer body=new Wire.Writer(),options=new Wire.Writer();
        for(Track t:next)body.bytes(1,t.raw);
        for(Track t:previous)body.bytes(2,t.raw);
        body.varint(3,revision);options.bool(2,true);body.message(4,options);
        byte[] result=body.toByteArray();
        if(result.length>1024*1024)return null;
        return new NativeWriteRequest("SetQueue",result);
    }
}

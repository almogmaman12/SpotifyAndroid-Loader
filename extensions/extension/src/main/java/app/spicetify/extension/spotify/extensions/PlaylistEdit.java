package app.spicetify.extension.spotify.extensions;

import app.spicetify.extension.spotify.addons.AddonSource;
import app.spicetify.extension.spotify.addons.AddonStore;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Exact single-row requests. Never remove by track URI or replace an entire playlist. */
final class PlaylistEdit {
    private static final Pattern COMMAND=Pattern.compile("(playlistRemove|playlistMoveEnd):(0|[1-9][0-9]{0,4}|100000):(spotify:track:[A-Za-z0-9]{22}):([a-f0-9]{64})");
    private static final String ROW="(0|[1-9][0-9]{0,4}|100000):(spotify:track:[A-Za-z0-9]{22}):([a-f0-9]{64})";
    private static final Pattern BEFORE=Pattern.compile("playlistMoveBefore:"+ROW+":"+ROW);
    private PlaylistEdit(){}
    static final class Command{
        final boolean move;final int offset,beforeOffset;final String track,token,beforeTrack,beforeToken;
        Command(boolean move,int offset,String track,String token){this(move,offset,track,token,-1,null,null);}
        Command(boolean move,int offset,String track,String token,int beforeOffset,String beforeTrack,String beforeToken){this.move=move;this.offset=offset;this.track=track;this.token=token;this.beforeOffset=beforeOffset;this.beforeTrack=beforeTrack;this.beforeToken=beforeToken;}
        boolean before(){return beforeOffset>=0;}
    }
    static Command parse(String value){
        if(value==null)return null;
        Matcher b=BEFORE.matcher(value);
        if(b.matches()){
            int from=Integer.parseInt(b.group(1)),to=Integer.parseInt(b.group(4));
            return from==to?null:new Command(true,from,b.group(2),b.group(3),to,b.group(5),b.group(6));
        }
        Matcher m=COMMAND.matcher(value);if(!m.matches())return null;
        return new Command("playlistMoveEnd".equals(m.group(1)),Integer.parseInt(m.group(2)),m.group(3),m.group(4));
    }
    static boolean ordinaryPlaylist(String uri){return uri!=null&&uri.matches("spotify:playlist:[A-Za-z0-9]{22}")&&!Esperanto.isLikedSongs(uri);}
    static String binding(AddonStore.Entry e){return e.source+"\n"+e.addon.id+"\n"+e.revision;}
    static byte[] rangeRequest(String uri,int offset,int limit){return rangeRequest(uri,offset,limit,false);}
    static byte[] nameRequest(String uri,Command edit){return rangeRequest(uri,edit.offset,1,true);}
    private static byte[] rangeRequest(String uri,int offset,int limit,boolean includeName){
        if(!ordinaryPlaylist(uri)||offset<0||offset>100000||limit<1||limit>64)throw new IllegalArgumentException("Invalid edit range");
        Wire.Writer request=new Wire.Writer(),query=new Wire.Writer(),range=new Wire.Writer(),policy=new Wire.Writer(),playlist=new Wire.Writer(),allows=new Wire.Writer(),item=new Wire.Writer();
        query.bytes(1,new byte[]{4,3,7,6});query.bool(8,false);range.varint(1,offset);range.varint(2,limit);query.message(4,range);
        for(int field:new int[]{2,5,19,42,49,53,54})playlist.bool(field,true);
        if(includeName)playlist.bool(3,true);
        allows.bool(1,true);allows.bool(2,true);playlist.message(35,allows);policy.message(1,playlist);
        item.bool(1,true);item.bool(9,true);policy.message(4,item);
        request.string(1,uri);request.message(2,query);request.message(3,policy);
        return request.toByteArray();
    }
    private static String text(byte[] raw,int max)throws IOException{
        if(raw==null||raw.length==0||raw.length>max*4)return null;
        String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString();
        return s.length()>max||s.trim().isEmpty()||s.matches("(?s).*\\p{C}.*")?null:s;
    }
    private static final class Row{
        final String id,uri;
        Row(String id,String uri){this.id=id;this.uri=uri;}
    }
    private static final class Reviewed{
        final String signature;final List<Row> rows;
        Reviewed(String signature,List<Row> rows){this.signature=signature;this.rows=rows;}
    }
    private static Reviewed reviewed(byte[] raw,String playlist,int limit)throws IOException{
        if(!ordinaryPlaylist(playlist)||!PlaylistAppend.permitted(raw,playlist))return null;
        byte[] data=PlaylistAppend.field(raw,2),container=PlaylistAppend.field(data,2);
        byte[] metadata=PlaylistAppend.field(container,1),allows=PlaylistAppend.field(metadata,18);
        if(allows==null||!PlaylistAppend.positive(allows,2))return null;
        String signature=text(PlaylistAppend.field(data,29),256);if(signature==null)return null;
        Wire.Reader p=new Wire.Reader(data);List<Row> rows=new ArrayList<>();Set<String> ids=new HashSet<>();
        while(p.next()){
            if(p.field()!=1){p.skip();continue;}
            if(p.type()!=2||rows.size()>=limit)return null;
            byte[] row=p.bytes();String id=text(PlaylistAppend.field(row,7),128),uri=text(PlaylistAppend.field(row,18),128);
            if(id!=null&&!ids.add(id))return null;
            rows.add(new Row(id,uri));
        }
        return new Reviewed(signature,rows);
    }
    private static String token(String binding,String playlist,int offset,String signature,Row row){
        return AddonSource.fingerprint(binding+"\n"+playlist+"\n"+offset+"\n"+signature+"\n"+row.uri+"\n"+row.id);
    }
    /** Native dialog only: an owned, freshly reviewed exact row may supply its playlist name. */
    static String verifiedName(byte[] raw,String playlist,String binding,Command edit)throws IOException{
        if(edit==null)return null;
        Reviewed value=reviewed(raw,playlist,1);
        if(value==null||value.rows.size()!=1)return null;
        Row row=value.rows.get(0);
        if(row.id==null||!edit.track.equals(row.uri)||!edit.token.equals(token(binding,playlist,edit.offset,value.signature,row)))return null;
        byte[] data=PlaylistAppend.field(raw,2),container=PlaylistAppend.field(data,2);
        return text(PlaylistAppend.field(PlaylistAppend.field(container,1),2),100);
    }
    static JSONObject reviewPage(byte[] raw,String playlist,int offset,int limit,String binding)throws IOException,JSONException{
        JSONObject page=NativeListPage.parse(raw,"playlist",playlist,offset,limit);
        if(page==null)return null;
        Reviewed reviewed=reviewed(raw,playlist,limit);
        if(reviewed==null)return page;
        JSONArray items=page.getJSONArray("items");if(items.length()!=reviewed.rows.size())return page;
        for(int i=0;i<items.length();i++){
            Row row=reviewed.rows.get(i);JSONObject item=items.optJSONObject(i);
            if(item!=null&&row.id!=null&&row.uri!=null&&row.uri.equals(item.optString("uri"))&&offset+i<=100000)
                item.put("editToken",token(binding,playlist,offset+i,reviewed.signature,row));
        }
        return page;
    }
    static byte[] build(byte[] raw,String playlist,String binding,String command)throws IOException,JSONException{
        Command edit=parse(command);if(edit==null||edit.before()||!ordinaryPlaylist(playlist))return null;
        JSONObject page=reviewPage(raw,playlist,edit.offset,1,binding);
        if(page==null)return null;JSONArray items=page.getJSONArray("items");
        JSONObject item=items.length()==1?items.optJSONObject(0):null;
        if(item==null||!edit.track.equals(item.optString("uri"))||!edit.token.equals(item.optString("editToken")))return null;
        Reviewed reviewed=reviewed(raw,playlist,1);
        if(reviewed==null||reviewed.rows.size()!=1)return null;
        Row row=reviewed.rows.get(0);
        Wire.Writer request=new Wire.Writer(),operation=new Wire.Writer();
        operation.string(1,edit.move?"move":"remove");
        if(edit.move)operation.string(3,"end");
        operation.string(8,row.id);
        request.string(1,playlist);request.message(2,operation);
        return request.toByteArray();
    }
    /** Two independently fresh row reads must carry the same full content signature. */
    static byte[] buildBefore(byte[] source,byte[] destination,String playlist,String binding,String command)throws IOException,JSONException{
        Command edit=parse(command);
        if(edit==null||!edit.before()||!ordinaryPlaylist(playlist))return null;
        JSONObject a=reviewPage(source,playlist,edit.offset,1,binding),b=reviewPage(destination,playlist,edit.beforeOffset,1,binding);
        if(a==null||b==null||a.getJSONArray("items").length()!=1||b.getJSONArray("items").length()!=1)return null;
        JSONObject first=a.getJSONArray("items").optJSONObject(0),second=b.getJSONArray("items").optJSONObject(0);
        if(first==null||second==null||!edit.track.equals(first.optString("uri"))||!edit.beforeTrack.equals(second.optString("uri"))||
            !edit.token.equals(first.optString("editToken"))||!edit.beforeToken.equals(second.optString("editToken")))return null;
        if(!Objects.equals(a.opt("total"),b.opt("total")))return null;
        Reviewed ar=reviewed(source,playlist,1),br=reviewed(destination,playlist,1);
        if(ar==null||br==null||ar.rows.size()!=1||br.rows.size()!=1||!ar.signature.equals(br.signature))return null;
        Row from=ar.rows.get(0),to=br.rows.get(0);
        if(from.id==null||to.id==null||from.id.equals(to.id)||"start".equals(to.id)||"end".equals(to.id))return null;
        Wire.Writer request=new Wire.Writer(),operation=new Wire.Writer();
        operation.string(1,"move");operation.string(2,to.id);operation.string(8,from.id);
        request.string(1,playlist);request.message(2,operation);return request.toByteArray();
    }
}

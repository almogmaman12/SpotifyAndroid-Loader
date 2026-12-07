package app.spicetify.extension.spotify.extensions;

import java.io.IOException;

/** Narrow add-only playlist operation, requiring positive fresh native permission evidence. */
final class PlaylistAppend {
    static final String SERVICE="spotify.playlist_esperanto.proto.PlaylistService";
    private static final String PLAYLIST="spotify:playlist:[A-Za-z0-9]{22}",TRACK="spotify:track:[A-Za-z0-9]{22}";
    private static final int LIMIT=1024*1024;
    private PlaylistAppend(){}
    static boolean validCommand(String command){
        return command!=null&&command.matches("playlistAdd:"+PLAYLIST+":"+TRACK);
    }
    static boolean matchesContext(String command,String uri){
        return validCommand(command)&&uri!=null&&uri.matches(PLAYLIST)&&!Esperanto.isLikedSongs(uri)&&
            command.startsWith("playlistAdd:"+uri+":");
    }
    static byte[] permissionRequest(String uri){
        if(uri==null||!uri.matches(PLAYLIST)||Esperanto.isLikedSongs(uri))throw new IllegalArgumentException("Invalid playlist");
        Wire.Writer request=new Wire.Writer(),query=new Wire.Writer(),range=new Wire.Writer(),policy=new Wire.Writer(),playlist=new Wire.Writer(),allows=new Wire.Writer();
        range.varint(1,0);range.varint(2,1);query.message(4,range);
        playlist.bool(2,true);playlist.bool(5,true);playlist.bool(19,true);
        allows.bool(1,true);playlist.message(35,allows);
        playlist.bool(42,true);playlist.bool(54,true);
        policy.message(1,playlist);
        request.string(1,uri);request.message(2,query);request.message(3,policy);
        return request.toByteArray();
    }
    static byte[] build(String command){
        if(!validCommand(command))throw new IllegalArgumentException("Invalid playlist append");
        String[] args=command.split(":");
        String playlist=args[1]+":"+args[2]+":"+args[3],track=args[4]+":"+args[5]+":"+args[6];
        if(!matchesContext(command,playlist))throw new IllegalArgumentException("Unsupported playlist");
        Wire.Writer request=new Wire.Writer(),operation=new Wire.Writer();
        operation.string(1,"add");operation.string(3,"end");operation.string(7,track);
        request.string(1,playlist);request.message(2,operation);
        return request.toByteArray();
    }
    private static void type(Wire.Reader r,int expected)throws IOException{
        if(r.type()!=expected)throw new IOException("Invalid playlist response field");
    }
    private static byte[] field(byte[] raw,int number)throws IOException{
        Wire.Reader r=new Wire.Reader(raw);byte[] value=null;
        while(r.next()){
            if(r.field()!=number){r.skip();continue;}
            type(r,2);if(value!=null)throw new IOException("Duplicate playlist response field");value=r.bytes();
        }
        return value;
    }
    private static Long scalar(byte[] raw,int number)throws IOException{
        Wire.Reader r=new Wire.Reader(raw);Long value=null;
        while(r.next()){
            if(r.field()!=number){r.skip();continue;}
            type(r,0);if(value!=null)throw new IOException("Duplicate playlist scalar");value=r.varint();
        }
        return value;
    }
    private static boolean positive(byte[] raw,int number)throws IOException{return Long.valueOf(1).equals(scalar(raw,number));}
    private static boolean ok(byte[] raw)throws IOException{
        if(raw==null||raw.length>LIMIT)return false;
        byte[] status=field(raw,1);if(status==null)return false;
        Long code=scalar(status,1);return code!=null&&code>=200&&code<=299;
    }
    static boolean permitted(byte[] raw,String uri)throws IOException{
        if(uri==null||!uri.matches(PLAYLIST)||Esperanto.isLikedSongs(uri)||!ok(raw))return false;
        byte[] data=field(raw,2);if(data==null)return false;
        Long loading=scalar(data,6);if(loading!=null&&loading!=0)return false;
        byte[] playlist=field(data,2),capabilities=field(data,24);
        if(playlist==null||capabilities==null||!positive(capabilities,5))return false;
        byte[] metadata=field(playlist,1);if(metadata==null)return false;
        byte[] link=field(metadata,1),allows=field(metadata,18);
        Long deleted=scalar(metadata,24);
        return link!=null&&uri.equals(new String(link,java.nio.charset.StandardCharsets.UTF_8))
            &&positive(metadata,4)&&positive(metadata,17)&&(deleted==null||deleted==0)
            &&allows!=null&&positive(allows,1);
    }
    static boolean success(byte[] raw)throws IOException{return ok(raw);}
}

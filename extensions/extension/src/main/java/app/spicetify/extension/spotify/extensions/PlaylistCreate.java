package app.spicetify.extension.spotify.extensions;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.*;

/** One fresh empty playlist in the current rootlist; no folder, clone, visibility or user override. */
final class PlaylistCreate {
    static final String SERVICE="spotify.playlist_esperanto.proto.RootlistModificationService";
    private static final String PREFIX="playlistCreate:";
    private PlaylistCreate(){}
    static String name(String command){
        if(command==null||!command.startsWith(PREFIX))return null;
        String name=command.substring(PREFIX.length());
        if(name.isEmpty()||name.length()>80||!name.equals(name.trim())||name.matches("(?s).*\\p{C}.*")||
            !name.codePoints().anyMatch(c->!Character.isWhitespace(c)&&!Character.isSpaceChar(c)))return null;
        return name;
    }
    static byte[] build(String command){
        String name=name(command);if(name==null)throw new IllegalArgumentException("Invalid playlist name");
        Wire.Writer wrapper=new Wire.Writer(),request=new Wire.Writer(),origin=new Wire.Writer();
        request.string(1,"create");request.string(2,"start");request.string(4,name);request.bool(5,true);
        origin.varint(1,1);request.message(14,origin); // ORIGIN_TYPE_FRESH
        wrapper.string(1,"");wrapper.message(2,request);
        return wrapper.toByteArray();
    }
    static String createdUri(byte[] raw)throws IOException{
        if(!PlaylistAppend.success(raw))return null;
        byte[] response=PlaylistAppend.field(raw,2);
        if(response==null)return null;
        Long success=PlaylistAppend.scalar(response,1);if(success!=null&&success!=1)return null;
        byte[] uri=PlaylistAppend.field(response,2);if(uri==null||uri.length>80)return null;
        String value=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(uri)).toString();
        return PlaylistEdit.ordinaryPlaylist(value)?value:null;
    }
}

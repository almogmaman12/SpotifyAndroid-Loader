package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class PlaylistAppendTest{
    private static final String P="spotify:playlist:"+"a".repeat(22),U="spotify:track:"+"b".repeat(22),C="playlistAdd:"+P+":"+U;
    private byte[] response(String uri,boolean owner,boolean insert,boolean edit,boolean loaded,boolean deleted,int status){
        Wire.Writer outer=new Wire.Writer(),s=new Wire.Writer(),data=new Wire.Writer(),playlist=new Wire.Writer(),meta=new Wire.Writer(),allows=new Wire.Writer(),caps=new Wire.Writer();
        s.varint(1,status);outer.message(1,s);meta.string(1,uri);meta.bool(4,owner);meta.bool(17,loaded);
        meta.bool(24,deleted);allows.bool(1,insert);meta.message(18,allows);playlist.message(1,meta);
        caps.bool(5,edit);data.message(2,playlist);data.message(24,caps);outer.message(2,data);return outer.toByteArray();
    }
    @Test public void requiresExplicitCurrentOwnedEditableLoadedPlaylist()throws Exception{
        assertTrue(PlaylistAppend.matchesContext(C,P));assertFalse(PlaylistAppend.matchesContext(C,"spotify:playlist:"+"c".repeat(22)));
        assertTrue(PlaylistAppend.permitted(response(P,true,true,true,true,false,200),P));
        assertFalse(PlaylistAppend.permitted(response(P,false,true,true,true,false,200),P));
        assertFalse(PlaylistAppend.permitted(response(P,true,false,true,true,false,200),P));
        assertFalse(PlaylistAppend.permitted(response(P,true,true,false,true,false,200),P));
        assertFalse(PlaylistAppend.permitted(response(P,true,true,true,false,false,200),P));
        assertFalse(PlaylistAppend.permitted(response(P,true,true,true,true,true,200),P));
        assertFalse(PlaylistAppend.permitted(response(P,true,true,true,true,false,403),P));
        assertFalse(PlaylistAppend.permitted(new byte[0],P));
        assertFalse(PlaylistAppend.permitted(response(P,true,true,true,true,false,200),"spotify:playlist:"+"c".repeat(22)));
    }
    @Test public void operationContainsOnlyAddEndAndOneTrack()throws Exception{
        Wire.Reader r=new Wire.Reader(PlaylistAppend.build(C));assertTrue(r.next());assertEquals(1,r.field());assertEquals(P,r.string());
        assertTrue(r.next());assertEquals(2,r.field());Wire.Reader op=r.message();
        assertTrue(op.next());assertEquals(1,op.field());assertEquals("add",op.string());
        assertTrue(op.next());assertEquals(3,op.field());assertEquals("end",op.string());
        assertTrue(op.next());assertEquals(7,op.field());assertEquals(U,op.string());assertFalse(op.next());assertFalse(r.next());
        assertEquals("playlist.add",NativeWriteRequest.scope(C));
        assertFalse(PlaylistAppend.validCommand("playlistAdd:"+P+":spotify:album:"+"b".repeat(22)));
        assertThrows(IllegalArgumentException.class,()->PlaylistAppend.build("playlistAdd:"+Esperanto.LIKED_SONGS+":"+U));
        assertFalse(PlaylistAppend.success(new byte[0]));assertTrue(PlaylistAppend.success(response(P,true,true,true,true,false,200)));
    }
}

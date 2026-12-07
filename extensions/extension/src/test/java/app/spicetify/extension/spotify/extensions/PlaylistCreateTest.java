package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class PlaylistCreateTest{
    private final String uri="spotify:playlist:"+"a".repeat(22);
    @Test public void createOnlyEmptyFreshRootlistPlaylist()throws Exception{
        String name="Test playlist",command="playlistCreate:"+name;
        assertEquals(name,PlaylistCreate.name(command));
        assertEquals("playlist.create",NativeWriteRequest.scope(command));
        assertThrows(IllegalArgumentException.class,()->NativeWriteRequest.build(command));
        Wire.Reader outer=new Wire.Reader(PlaylistCreate.build(command));assertTrue(outer.next());assertEquals(1,outer.field());assertEquals("",outer.string());
        assertTrue(outer.next());assertEquals(2,outer.field());Wire.Reader request=outer.message();
        assertTrue(request.next());assertEquals(1,request.field());assertEquals("create",request.string());
        assertTrue(request.next());assertEquals(2,request.field());assertEquals("start",request.string());
        assertTrue(request.next());assertEquals(4,request.field());assertEquals(name,request.string());
        assertTrue(request.next());assertEquals(5,request.field());assertEquals(1,request.varint());
        assertTrue(request.next());assertEquals(14,request.field());Wire.Reader origin=request.message();
        assertTrue(origin.next());assertEquals(1,origin.field());assertEquals(1,origin.varint());assertFalse(origin.next());assertFalse(request.next());assertFalse(outer.next());
        for(String invalid:new String[]{""," "," leading","trailing ","a\nb","\u0000","\u00a0","x".repeat(81)})assertNull(PlaylistCreate.name("playlistCreate:"+invalid));
        assertNotNull(PlaylistCreate.name("playlistCreate:Music: favorites"));
        assertNotNull(PlaylistCreate.name("playlistCreate:מוזיקה"));
    }
    private byte[] response(int code,Boolean success,String uri){
        Wire.Writer outer=new Wire.Writer(),status=new Wire.Writer(),body=new Wire.Writer();
        status.varint(1,code);outer.message(1,status);if(success!=null)body.bool(1,success);
        if(uri!=null)body.string(2,uri);outer.message(2,body);return outer.toByteArray();
    }
    @Test public void positiveStatusAndOrdinaryCreatedUriRequired()throws Exception{
        assertEquals(uri,PlaylistCreate.createdUri(response(200,true,uri)));
        assertEquals(uri,PlaylistCreate.createdUri(response(201,null,uri)));
        assertNull(PlaylistCreate.createdUri(response(403,true,uri)));
        assertNull(PlaylistCreate.createdUri(response(200,false,uri)));
        assertNull(PlaylistCreate.createdUri(response(200,true,null)));
        assertNull(PlaylistCreate.createdUri(response(200,true,Esperanto.LIKED_SONGS)));
        assertNull(PlaylistCreate.createdUri(response(200,true,"spotify:user:somebody:folder:1234")));
        assertNull(PlaylistCreate.createdUri(new byte[0]));
    }
}

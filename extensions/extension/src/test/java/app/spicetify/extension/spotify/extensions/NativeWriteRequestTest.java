package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class NativeWriteRequestTest {
    @Test public void explicitFalseAndLocalOnlyAreEncoded(){
        assertArrayEquals(new byte[]{26,2,8,0,34,2,16,1},NativeWriteRequest.build("shuffle:false").body);
        assertArrayEquals(new byte[]{18,2,8,1,34,2,16,1},NativeWriteRequest.build("repeatContext:true").body);
        assertArrayEquals(new byte[]{10,2,8,1,34,2,16,1},NativeWriteRequest.build("repeatTrack:true").body);
        assertEquals("SetOptions",NativeWriteRequest.build("shuffle:true").method);
    }
    @Test public void addsOnlyOneTrackAndNeverOverridesRestrictions()throws Exception{
        String uri="spotify:track:"+"a".repeat(22);
        NativeWriteRequest request=NativeWriteRequest.build("queueAdd:"+uri);
        assertEquals("AddToQueue",request.method);
        Wire.Reader r=new Wire.Reader(request.body);
        assertTrue(r.next());assertEquals(1,r.field());Wire.Reader track=r.message();
        assertTrue(track.next());assertEquals(1,track.field());assertEquals(uri,track.string());assertFalse(track.next());
        assertTrue(r.next());assertEquals(2,r.field());Wire.Reader options=r.message();
        assertTrue(options.next());assertEquals(2,options.field());assertEquals(1,options.varint());assertFalse(options.next());assertFalse(r.next());
        assertNull(NativeWriteRequest.scope("queueAdd:spotify:album:"+"a".repeat(22)));
        assertThrows(IllegalArgumentException.class,()->NativeWriteRequest.build("shuffle:1"));
        assertThrows(IllegalArgumentException.class,()->NativeWriteRequest.build("SetQueue"));
    }
}

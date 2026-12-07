package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class MediaSessionBridgeTest {
    @Test public void requiresMatchingTrackIdentity(){
        String uri="spotify:track:0000000000000000000001";
        assertTrue(MediaSessionBridge.matches(uri,uri,null));
        assertTrue(MediaSessionBridge.matches(uri,"0000000000000000000001",null));
        assertFalse(MediaSessionBridge.matches(uri,"0000000000000000000002",null));
        assertFalse(MediaSessionBridge.matches(uri,null,null));
    }
    @Test public void estimatesPositionOnlyWhenPlaying(){
        assertEquals(3000,MediaSessionBridge.position(1000,10000,1000,1,true,3000));
        assertEquals(1000,MediaSessionBridge.position(1000,10000,1000,1,false,3000));
        assertEquals(2000,MediaSessionBridge.position(1000,2000,1000,1,true,5000));
        assertEquals(-1,MediaSessionBridge.position(-1,10000,1000,1,true,3000));
    }
}

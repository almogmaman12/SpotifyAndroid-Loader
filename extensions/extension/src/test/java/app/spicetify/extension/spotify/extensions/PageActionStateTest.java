package app.spicetify.extension.spotify.extensions;

import org.junit.Test;
import static org.junit.Assert.*;

public class PageActionStateTest {
    private static final String URI="spotify:track:"+"a".repeat(22);
    private static Esperanto.PlayerState state(String uri,String uid,String context){
        Esperanto.PlayerState s=new Esperanto.PlayerState();
        s.trackUri=uri;s.trackUid=uid;s.contextUri=context;return s;
    }
    @Test public void identityRejectsTrackOccurrenceAndContextChanges(){
        PageActionState id=PageActionState.capture(state(URI,"one","playlist-a"));
        assertNotNull(id);
        assertTrue(id.matches(state(URI,"one","playlist-a")));
        assertFalse(id.matches(state(URI,"two","playlist-a")));
        assertFalse(id.matches(state(URI,"one","playlist-b")));
        assertFalse(id.matches(state(URI,null,"playlist-a")));
        assertFalse(id.matches(state("spotify:track:"+"b".repeat(22),"one","playlist-a")));
        assertFalse(id.matches(null));
        Esperanto.PlayerState ad=state(URI,"one","playlist-a");ad.advertisement=true;
        assertFalse(id.matches(ad));assertNull(PageActionState.capture(ad));
        Esperanto.PlayerState episode=state(URI,"one","playlist-a");episode.episode=true;
        assertFalse(id.matches(episode));assertNull(PageActionState.capture(episode));
    }
    @Test public void identityIsImmutableAndUnknownUidDoesNotMatchKnownUid(){
        Esperanto.PlayerState s=state(URI,null,null);
        PageActionState id=PageActionState.capture(s);
        assertNotNull(id);assertTrue(id.matches(state(URI,null,null)));
        s.trackUid="later";
        assertFalse(id.matches(s));assertFalse(id.matches(state(URI,null,"context")));
        assertNull(PageActionState.capture(state("spotify:track:invalid","x","y")));
        assertNull(PageActionState.capture(null));
    }
}

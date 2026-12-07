package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.JSONObject;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class NativePlayerSnapshotTest{
    @Test public void parsesVerifiedFieldsAndPreservesUnknowns()throws Exception{
        Wire.Writer root=new Wire.Writer(),position=new Wire.Writer(),duration=new Wire.Writer(),options=new Wire.Writer();
        position.varint(1,12345);duration.varint(1,180000);
        root.message(11,position);root.message(12,duration);root.bool(13,true);root.bool(14,false);
        options.bool(1,true);options.bool(3,false);root.message(17,options);
        JSONObject data=NativePlayerSnapshot.parse(root.toByteArray()).json();
        assertEquals(12345,data.getLong("positionMs"));assertEquals(180000,data.getLong("durationMs"));
        assertTrue(data.getBoolean("playing"));assertFalse(data.getBoolean("paused"));
        assertTrue(data.getBoolean("shuffle"));assertFalse(data.getBoolean("repeatTrack"));
        assertTrue(data.isNull("buffering"));assertTrue(data.isNull("repeatContext"));
    }
    @Test public void rejectsMalformedOptionalDataWithoutBreakingOldState()throws Exception{
        Wire.Writer root=new Wire.Writer();root.string(2,"spotify:playlist:test");root.varint(11,2);
        assertThrows(java.io.IOException.class,()->NativePlayerSnapshot.parse(root.toByteArray()));
        Esperanto.PlayerState state=Esperanto.parseState(root.toByteArray());
        assertEquals("spotify:playlist:test",state.contextUri);assertNull(state.nativeSnapshot);
        assertNull(NativePlayerSnapshot.parse(new byte[0]).json());
    }
}

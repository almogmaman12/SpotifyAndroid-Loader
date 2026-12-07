package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.JSONObject;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class NativeQueueSnapshotTest{
    static final String URI="spotify:track:"+"a".repeat(22);
    private Wire.Writer track(String uri,String uid){
        Wire.Writer c=new Wire.Writer(),t=new Wire.Writer();c.string(1,uri);c.string(2,uid);t.message(1,c);return t;
    }
    @Test public void snapshotMatchesOccurrenceAndPreservesSlots()throws Exception{
        Wire.Writer q=new Wire.Writer();q.varint(1,9007199254740993L);q.message(2,track(URI,"occurrence"));
        for(int i=0;i<65;i++)q.message(3,track(i==1?"spotify:episode:invalid":URI,"next"+i));
        JSONObject result=NativeQueueSnapshot.parse(q.toByteArray(),URI,"occurrence");
        assertEquals("9007199254740993",result.getString("revision"));
        assertEquals(65,result.getInt("nextCount"));assertEquals(64,result.getJSONArray("next").length());
        assertTrue(result.getJSONArray("next").isNull(1));assertTrue(result.getBoolean("truncated"));
        assertNull(NativeQueueSnapshot.parse(q.toByteArray(),URI,"other"));
        assertNull(NativeQueueSnapshot.parse(q.toByteArray(),URI,""));
    }
    @Test public void diagnosesMissingRevisionAndMismatchedOccurrenceWithoutExposingIdentity()throws Exception{
        Wire.Writer q=new Wire.Writer();q.message(2,track(URI,"occurrence"));
        assertEquals("Queue revision missing or unsupported",NativeQueueSnapshot.inspect(q.toByteArray(),URI,"occurrence").status);
        assertEquals("Queue occurrence differs from player",NativeQueueSnapshot.inspect(q.toByteArray(),URI,"other").status);
        assertEquals("Current playback occurrence unavailable",NativeQueueSnapshot.inspect(q.toByteArray(),URI,"").status);
        assertEquals("Queue current track missing",NativeQueueSnapshot.inspect(new byte[0],URI,"occurrence").status);
    }
    @Test public void failsClosedWithoutCurrentAndRevision()throws Exception{
        assertNull(NativeQueueSnapshot.parse(new byte[0],URI,"occurrence"));
        Wire.Writer q=new Wire.Writer();q.message(2,track(URI,"occurrence"));
        assertNull(NativeQueueSnapshot.parse(q.toByteArray(),URI,"occurrence"));
    }
}

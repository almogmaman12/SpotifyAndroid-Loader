package app.spicetify.extension.spotify.extensions;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class MediaEventDiffTest{
    private JSONObject sample(String state,int position,String queue)throws Exception{
        return new JSONObject().put("timeline",new JSONObject().put("state",state).put("positionMs",position))
            .put("queue",new JSONObject().put("items",new JSONArray().put(queue)));
    }
    @Test public void transitionsAndQueueChangesNotProgressOrInitialState()throws Exception{
        MediaEventDiff diff=new MediaEventDiff();
        assertEquals(0,diff.accept("a",sample("playing",100,"x")));
        assertEquals(0,diff.accept("a",sample("playing",200,"x")));
        assertEquals(MediaEventDiff.PLAYBACK,diff.accept("a",sample("paused",200,"x")));
        assertEquals(MediaEventDiff.QUEUE,diff.accept("a",sample("paused",200,"y")));
        assertEquals(3,diff.accept("a",sample("playing",300,"z")));
        assertEquals(0,diff.accept("b",sample("paused",400,"y")));
        diff.clear();assertEquals(0,diff.accept("b",sample("playing",400,"z")));
    }
}

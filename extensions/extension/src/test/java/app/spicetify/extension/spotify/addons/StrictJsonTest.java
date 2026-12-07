package app.spicetify.extension.spotify.addons;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.JSONException;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class StrictJsonTest{
    @Test public void rejectsAmbiguousMalformedAndExcessivelyNestedData()throws Exception{
        assertEquals(1,StrictJson.object("{\"a\":1,\"b\":[true,null,\"\\uD83D\\uDE00\"]}",1024).getInt("a"));
        for(String raw:new String[]{"{\"a\":1,\"a\":2}","{\"a\":1,\"\\u0061\":2}","{'a':1}","{a:1}","{\"a\":1,}","{\"a\":1}{}","{\"a\":01}","{\"a\":1.0}","{\"a\":1e0}","{\"a\":\"\\uD800\"}","{\"a\":\"\\x41\"}","{\"a\":/*comment*/1}"})
            assertThrows(JSONException.class,()->StrictJson.object(raw,1024));
        String deep="{\"a\":"+"[".repeat(40)+"0"+"]".repeat(40)+"}";
        assertThrows(JSONException.class,()->StrictJson.object(deep,1024));
        assertThrows(JSONException.class,()->StrictJson.object("{\"a\":\"😀\"}",10));
    }
}

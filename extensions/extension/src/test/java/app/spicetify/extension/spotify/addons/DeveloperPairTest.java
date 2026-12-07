package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class DeveloperPairTest{
    private JSONObject code()throws Exception{return new JSONObject().put("schema",1).put("host","192.168.1.2").put("port",8766).put("fingerprint","a".repeat(64)).put("token","b".repeat(64));}
    @Test public void validatesAddressAndPairingFields()throws Exception{
        assertEquals("192.168.1.2",DeveloperPair.parse(code().toString()).host);
        for(String host:new String[]{"8.8.8.8","localhost","192.168.01.2","127.1","172.32.0.1","192.168.1.2/path"})
            assertThrows(JSONException.class,()->DeveloperPair.parse(code().put("host",host).toString()));
        assertThrows(JSONException.class,()->DeveloperPair.parse(code().put("token","invalid").toString()));
        assertThrows(JSONException.class,()->DeveloperPair.parse(code().put("port",443).toString()));
        assertThrows(JSONException.class,()->DeveloperPair.parse(code().put("url","https://elsewhere").toString()));
    }
}

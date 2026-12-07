package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class ScriptV8Test{
    private AddonPackage pkg(boolean transport)throws Exception{
        JSONArray scopes=new JSONArray().put("player.read").put("ui.pages");if(transport)scopes.put("player.transport");
        return AddonPackage.parse(new JSONObject().put("api",8).put("runtime","javascript-v8").put("id","test").put("name","Test").put("version",1).put("script","void 0;").put("permissions",scopes).toString());
    }
    @Test public void validatesExplicitTransportRequest()throws Exception{
        String result="{\"toast\":\"\",\"log\":\"\",\"storage\":{},\"skip\":false,\"play\":\"\",\"volume\":null,\"transport\":\"seek:10000\"}";
        assertEquals("seek:10000",ScriptResult.parse(pkg(true),result).transport);
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(false),result));
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(true),result.replace("seek:10000","seek:-1")));
    }
}

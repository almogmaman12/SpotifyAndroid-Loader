package app.spicetify.extension.spotify.addons;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class ScriptV6Test {
    private AddonPackage pkg(int api,boolean volume)throws Exception{
        JSONObject p=new JSONObject("{\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"script\":\"void 0;\"}");
        JSONArray scopes=new JSONArray().put("player.read");
        if(volume)scopes.put("volume.write");
        return AddonPackage.parse(p.put("api",api).put("runtime","javascript-v"+api).put("permissions",scopes).toString());
    }
    @Test public void volumePermissionAndBounds()throws Exception{
        String valid="{\"toast\":\"\",\"log\":\"\",\"storage\":{},\"skip\":false,\"play\":\"\",\"volume\":3}";
        assertEquals(Integer.valueOf(3),ScriptResult.parse(pkg(6,true),valid).volume);
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(6,false),valid));
        assertThrows(JSONException.class,()->pkg(5,true));
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(6,true),valid.replace("3}","-1}")));
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(6,true),valid.replace("3}","3.1}")));
        assertNull(ScriptResult.parse(pkg(6,false),valid.replace("3}","null}")).volume);
    }
}

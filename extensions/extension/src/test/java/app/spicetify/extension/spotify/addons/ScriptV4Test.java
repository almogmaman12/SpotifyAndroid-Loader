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
public class ScriptV4Test {
    private AddonPackage pkg(boolean play)throws Exception{
        JSONObject p=new JSONObject("{\"api\":4,\"runtime\":\"javascript-v4\",\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"script\":\"void 0;\"}");
        JSONArray scopes=new JSONArray().put("player.read");
        if(play)scopes.put("player.play");
        return AddonPackage.parse(p.put("permissions",scopes).toString());
    }
    @Test public void playRequiresPermissionAndValidContext()throws Exception{
        String valid="{\"toast\":\"\",\"log\":\"\",\"storage\":{},\"skip\":false,\"play\":\"spotify:playlist:0123456789012345678901\"}";
        assertEquals("spotify:playlist:0123456789012345678901",ScriptResult.parse(pkg(true),valid).play);
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(false),valid));
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(true),valid.replace("spotify:playlist:","https://example.com/")));
    }
}

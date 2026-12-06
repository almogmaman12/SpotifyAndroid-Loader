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
public class ScriptV3Test {
    private AddonPackage addon(boolean skip) throws Exception {
        JSONObject obj=new JSONObject("{\"api\":3,\"runtime\":\"javascript-v3\",\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"script\":\"void 0;\"}");
        obj.put("permissions",new JSONArray().put("player.read"));
        if(skip)obj.getJSONArray("permissions").put("player.skip");
        obj.put("settings",new JSONArray().put(new JSONObject().put("key","enabled").put("label","Enabled").put("type","toggle").put("default",false)));
        return AddonPackage.parse(obj.toString());
    }
    @Test public void nativeResultChecksSkipPermission() throws Exception {
        String result="{\"toast\":\"\",\"log\":\"\",\"storage\":{},\"skip\":true}";
        assertTrue(ScriptResult.parse(addon(true),result).skip);
        assertThrows(JSONException.class,()->ScriptResult.parse(addon(false),result));
        assertFalse(ScriptResult.parse(addon(false),result.replace("true","false")).skip);
    }
    @Test public void validatesSettingsTypes() throws Exception {
        AddonPackage pkg=addon(true);
        assertEquals(1,pkg.settings.size());
        assertTrue(pkg.settings.get(0).valid(true));
        assertFalse(pkg.settings.get(0).valid("true"));
        assertThrows(JSONException.class,()->AddonPackage.parse(pkg.json().replace("\"default\":false","\"default\":\"false\"")));
    }
}

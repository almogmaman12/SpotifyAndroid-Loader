package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class AddonActionTest{
    private JSONObject pkg()throws Exception{
        return new JSONObject().put("api",11).put("runtime","javascript-v11").put("id","actions").put("name","Actions").put("version",1)
            .put("permissions",new JSONArray().put("player.read").put("ui.actions")).put("script","void 0;")
            .put("actions",new JSONArray().put(new JSONObject().put("key","save").put("label","Save track").put("surface","track")));
    }
    @Test public void validatesActionAndTarget()throws Exception{
        JSONObject p=pkg();assertEquals("track",AddonPackage.parse(p.toString()).actions.get(0).surface);
        assertTrue(AddonAction.validTarget("track","spotify:track:"+"a".repeat(22)));
        assertFalse(AddonAction.validTarget("track","spotify:artist:"+"a".repeat(22)));
        assertFalse(AddonAction.validTarget("playlist","spotify:user:private:collection"));
        assertTrue(AddonAction.validTarget("home",""));
        assertThrows(JSONException.class,()->AddonPackage.parse(pkg().put("api",10).put("runtime","javascript-v10").toString()));
        assertThrows(JSONException.class,()->AddonPackage.parse(pkg().put("permissions",new JSONArray().put("player.read")).toString()));
        JSONObject bad=pkg();bad.getJSONArray("actions").getJSONObject(0).put("surface","arbitraryView");assertThrows(JSONException.class,()->AddonPackage.parse(bad.toString()));
    }
}

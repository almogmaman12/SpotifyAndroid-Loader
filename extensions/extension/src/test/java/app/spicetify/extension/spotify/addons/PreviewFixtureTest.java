package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class PreviewFixtureTest{
    private AddonPackage pkg(int api,String... permissions)throws Exception{
        JSONArray scopes=new JSONArray().put("player.read");for(String p:permissions)scopes.put(p);
        return AddonPackage.parse(new JSONObject().put("api",api).put("runtime","javascript-v"+api).put("id","test").put("name","Test").put("version",1).put("permissions",scopes).put("script","void 0;").toString());
    }
    @Test public void syntheticInputsArePermissionGated()throws Exception{
        AddonPackage p=pkg(9,"timeline.read","events.playback");
        JSONObject t=PreviewFixture.input(p,"playbackChanged");
        assertTrue(t.getBoolean("playbackChanged"));assertTrue(t.has("timeline"));assertFalse(t.has("queue"));assertFalse(t.has("volume"));
        assertThrows(JSONException.class,()->PreviewFixture.input(p,"queueChanged"));
        assertThrows(JSONException.class,()->PreviewFixture.input(p,"pageAction:unlisted"));
        assertThrows(JSONException.class,()->PreviewFixture.input(p,"timer"));
        assertFalse(PreviewFixture.input(pkg(2),"trackChanged").has("contextUri"));
    }
    @Test public void commandOutputIsExplicitlyNotApplied()throws Exception{
        AddonPackage p=pkg(3,"player.skip");
        ScriptResult result=ScriptResult.parse(p,"{\"toast\":\"\",\"log\":\"\",\"storage\":{},\"skip\":true}");
        JSONObject output=PreviewFixture.output(result,"trackChanged");
        assertTrue(output.getBoolean("requestedSkip"));assertFalse(output.getBoolean("commandsApplied"));
    }
}

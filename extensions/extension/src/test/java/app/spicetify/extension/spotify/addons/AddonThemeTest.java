package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class AddonThemeTest{
    private JSONObject pkg()throws Exception{
        return new JSONObject().put("api",10).put("runtime","javascript-v10").put("id","palette").put("name","Palette").put("version",1)
            .put("permissions",new JSONArray().put("player.read").put("ui.theme")).put("script","void 0;")
            .put("themes",new JSONArray().put(new JSONObject().put("name","Ocean").put("background","#0B1724").put("surface","#152B3D").put("accent","#64D8CB")));
    }
    @Test public void themesAreStaticBoundedAndVersioned()throws Exception{
        JSONObject p=pkg();
        AddonPackage a=AddonPackage.parse(p.toString());
        assertEquals(1,a.themes.size());assertEquals(Integer.valueOf(0xff0b1724),a.themes.get(0).selection(a.name).colors.get("main"));
        p.put("api",9).put("runtime","javascript-v9");assertThrows(JSONException.class,()->AddonPackage.parse(p.toString()));
        JSONObject bad=pkg();bad.getJSONArray("themes").getJSONObject(0).put("background","#ffffff");assertThrows(JSONException.class,()->AddonPackage.parse(bad.toString()));
        JSONObject denied=pkg().put("permissions",new JSONArray().put("player.read"));assertThrows(JSONException.class,()->AddonPackage.parse(denied.toString()));
    }
}

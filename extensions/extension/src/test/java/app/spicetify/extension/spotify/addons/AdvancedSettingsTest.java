package app.spicetify.extension.spotify.addons;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class AdvancedSettingsTest {
    @Test public void sliderBoundsAndChoiceValidation() throws Exception {
        AddonSetting slider=AddonSetting.parse(new JSONArray("[{\"key\":\"x\",\"label\":\"Level\",\"type\":\"slider\",\"min\":0,\"max\":100,\"default\":10}]")).get(0);
        assertTrue(slider.valid(50));assertFalse(slider.valid(101));assertFalse(slider.valid("50"));
        assertThrows(JSONException.class,()->AddonSetting.parse(new JSONArray("[{\"key\":\"x\",\"label\":\"Level\",\"type\":\"slider\",\"min\":0,\"max\":10,\"default\":11}]")));
        AddonSetting select=AddonSetting.parse(new JSONArray("[{\"key\":\"mode\",\"label\":\"Mode\",\"type\":\"select\",\"options\":[\"a\",\"b\"],\"default\":\"a\"}]")).get(0);
        assertTrue(select.valid("b"));assertFalse(select.valid("c"));
    }
    @Test public void colorFormat() throws Exception {
        AddonSetting color=AddonSetting.parse(new JSONArray("[{\"key\":\"color\",\"label\":\"Color\",\"type\":\"color\",\"default\":\"#1DB954\"}]")).get(0);
        assertTrue(color.valid("#FFFFFF"));assertFalse(color.valid("#FFFFFFFF"));
    }
}

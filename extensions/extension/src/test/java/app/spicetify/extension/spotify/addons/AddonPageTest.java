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
public class AddonPageTest {
    @Test public void rejectsUnknownSettingAndWidget()throws Exception{
        java.util.List<AddonSetting> settings=AddonSetting.parse(new JSONArray("[{\"key\":\"on\",\"type\":\"toggle\",\"label\":\"On\",\"default\":true}]"));
        String valid="[{\"title\":\"Page\",\"rows\":[{\"type\":\"setting\",\"key\":\"on\"}]}]";
        assertEquals("on",AddonPage.parse(new JSONArray(valid),settings).get(0).rows.get(0).key);
        assertThrows(JSONException.class,()->AddonPage.parse(new JSONArray(valid.replace("\"on\"","\"other\"")),settings));
        assertThrows(JSONException.class,()->AddonPage.parse(new JSONArray(valid.replace("\"setting\"","\"webview\"")),settings));
    }
}

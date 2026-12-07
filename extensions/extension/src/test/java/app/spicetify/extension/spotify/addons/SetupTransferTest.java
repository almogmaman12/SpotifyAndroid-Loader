package app.spicetify.extension.spotify.addons;
import android.content.Context;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class SetupTransferTest {
    private static final String SOURCE="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
    @Test public void setupOnlyImportsReviewedExactPackageAndSettings()throws Exception{
        Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        AddonStore store=new AddonStore(c);
        AddonPackage p=AddonPackage.parse("{\"api\":3,\"runtime\":\"javascript-v3\",\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"permissions\":[\"player.read\"],\"script\":\"void 0;\",\"settings\":[{\"key\":\"count\",\"label\":\"Count\",\"type\":\"number\",\"default\":2,\"min\":1,\"max\":10}]}");
        store.install(p,SOURCE);store.setSetting(store.list().get(0),"count",7);
        assertEquals(0,SetupTransfer.parse(SetupTransfer.export(store,false)).get(0).settingsCount());
        String raw=SetupTransfer.export(store,true);assertFalse(raw.contains("void 0;"));assertFalse(raw.contains("storage"));
        SetupTransfer.Item item=SetupTransfer.parse(raw).get(0);
        assertEquals(7,item.verify(p,SOURCE).getInt("count"));
        assertThrows(JSONException.class,()->store.installSetupReviewed(item,p,SOURCE));
        assertThrows(JSONException.class,()->item.verify(p,SOURCE.replace("addon.json","other.json")));
        SetupTransfer.Item invalid=SetupTransfer.parse(raw.replace("\"count\": 7","\"count\": 99")).get(0);
        assertThrows(JSONException.class,()->invalid.verify(p,SOURCE));
        store.remove("test");store.installSetupReviewed(item,p,SOURCE);
        assertFalse(store.list().get(0).enabled);assertEquals(7,store.settings(store.list().get(0)).getInt("count"));
    }
}

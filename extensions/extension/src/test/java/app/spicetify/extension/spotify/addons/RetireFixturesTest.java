package app.spicetify.extension.spotify.addons;
import android.content.Context;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class RetireFixturesTest {
    private AddonPackage pkg(String id)throws Exception{
        return AddonPackage.parse(new JSONObject("{\"api\":1,\"runtime\":\"rules-v1\",\"name\":\"Test\",\"version\":1,\"permissions\":[\"player.read\",\"notifications.show\"],\"rule\":{\"event\":\"trackChanged\",\"action\":\"toast\",\"message\":\"Test\"}}").put("id",id).toString());
    }
    @Test public void cleanupOnlyRemovesMatchingOfficialFixtures()throws Exception{
        Context app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        AddonStore store=new AddonStore(app);
        String root="https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/0123456789012345678901234567890123456789/";
        store.install(pkg("storage-counter"),root+"examples/storage-counter/addon.json");
        store.install(pkg("track-notifier"),root.replace("almogmaman12","third-party")+"examples/track-notifier/addon.json");
        store.install(pkg("my-addon"),root+"addons/my-addon.json");
        store.retireDevelopmentFixtures();
        assertEquals(2,store.list().size());
        assertTrue(store.list().stream().anyMatch(e->e.addon.id.equals("track-notifier")));
        assertTrue(store.list().stream().anyMatch(e->e.addon.id.equals("my-addon")));
        store.install(pkg("storage-counter"),root+"examples/storage-counter/addon.json");
        store.retireDevelopmentFixtures();
        assertEquals(3,store.list().size());
    }
}

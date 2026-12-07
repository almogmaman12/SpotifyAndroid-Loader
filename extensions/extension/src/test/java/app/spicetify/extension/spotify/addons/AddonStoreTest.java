package app.spicetify.extension.spotify.addons;

import android.content.Context;
import org.json.JSONException;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, manifest = Config.NONE)
public class AddonStoreTest {
    private static final String SOURCE = "https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
    private AddonStore store;
    @Before public void setup() {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("spotify_android_addons_v1", Context.MODE_PRIVATE).edit().clear().commit();
        store = new AddonStore(app);
    }
    private String json(int version) {
        return "{\"api\":1,\"runtime\":\"rules-v1\",\"id\":\"test\",\"name\":\"Test\",\"version\":" + version +
                ",\"permissions\":[\"player.read\",\"notifications.show\"],\"rule\":{\"event\":\"trackChanged\",\"action\":\"toast\",\"message\":\"Hello\"}}";
    }
    @Test public void installUpdateRollbackRemove() throws Exception {
        store.install(AddonPackage.parse(json(1)), SOURCE);
        assertFalse(store.list().get(0).enabled);
        store.setEnabled("test", true);
        assertTrue(store.list().get(0).enabled);
        store.setSafeMode(true);
        assertTrue(store.safeMode());
        assertTrue(store.list().get(0).enabled);
        store.install(AddonPackage.parse(json(2)), SOURCE);
        assertEquals(2, store.list().get(0).addon.version);
        assertFalse(store.list().get(0).enabled);
        assertTrue(store.list().get(0).canRollback);
        store.rollback("test");
        assertEquals(1, store.list().get(0).addon.version);
        assertFalse(store.list().get(0).enabled);
        store.remove("test");
        assertTrue(store.list().isEmpty());
    }
    @Test public void rejectsPublisherChangeAndDowngrade() throws Exception {
        store.install(AddonPackage.parse(json(2)), SOURCE);
        assertThrows(JSONException.class, () -> store.install(AddonPackage.parse(json(3)), SOURCE.replace("/owner/", "/other/")));
        assertThrows(JSONException.class, () -> store.install(AddonPackage.parse(json(1)), SOURCE));
        assertEquals(2, store.list().get(0).addon.version);
    }
    @Test public void reviewedUpdateRejectsStaleReviewAndChangedPath() throws Exception {
        store.installReviewed(null,AddonPackage.parse(json(1)),SOURCE);
        store.setEnabled("test",true);
        AddonStore.Entry before=store.list().get(0);
        assertThrows(JSONException.class,()->store.installReviewed(before,AddonPackage.parse(json(2)),SOURCE.replace("addon.json","other.json")));
        store.setEnabled("test",false);
        assertThrows(JSONException.class,()->store.installReviewed(before,AddonPackage.parse(json(2)),SOURCE));
        AddonStore.Entry current=store.list().get(0);
        store.installReviewed(current,AddonPackage.parse(json(2)),SOURCE);
        assertFalse(store.list().get(0).enabled);
        assertTrue(store.list().get(0).canRollback);
        store.setEnabled("test",true);
        store.failIfCurrent(store.list().get(0),"failure");
        assertEquals(1,store.list().get(0).addon.version);
        assertFalse(store.list().get(0).enabled);
    }
    @Test public void rejectsInvalidPackages() {
        assertThrows(JSONException.class, () -> AddonPackage.parse(json(1).replace("rules-v1", "javascript")));
        assertThrows(JSONException.class, () -> AddonPackage.parse(json(1).replace("player.read", "network")));
        assertThrows(JSONException.class, () -> AddonPackage.parse(json(1).replace("\"test\"", "\"../test\"")));
        assertThrows(JSONException.class, () -> AddonPackage.parse(json(1).replace("\"api\":1", "\"api\":2")));
        assertThrows(JSONException.class, () -> AddonPackage.parse(json(1).replace("\"version\":1", "\"version\":1.1")));
        assertThrows(JSONException.class, () -> AddonPackage.parse(json(1).replace("Hello", "x".repeat(33000))));
    }
    @Test public void sourceMustBePinnedAndPublic() {
        assertEquals("owner/repo", AddonSource.publisher(SOURCE));
        assertThrows(IllegalArgumentException.class, () -> AddonSource.publisher(SOURCE.replace("0123456789012345678901234567890123456789", "main")));
        assertThrows(IllegalArgumentException.class, () -> AddonSource.publisher(SOURCE.replace("raw.githubusercontent.com", "example.com")));
        assertThrows(IllegalArgumentException.class, () -> AddonSource.publisher(SOURCE + "?token=x"));
        assertThrows(IllegalArgumentException.class, () -> AddonSource.publisher(SOURCE.replace("addon.json", "../addon.json")));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", AddonSource.fingerprint("abc"));
    }
}

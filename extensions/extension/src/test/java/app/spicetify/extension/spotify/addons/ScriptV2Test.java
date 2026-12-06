package app.spicetify.extension.spotify.addons;

import android.content.Context;
import org.json.JSONObject;
import org.json.JSONException;
import org.junit.Test;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, manifest = Config.NONE)
public class ScriptV2Test {
    static final String SOURCE = "https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
    AddonStore store;
    @Before public void setup() {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("spotify_android_addons_v1", Context.MODE_PRIVATE).edit().clear().commit();
        store = new AddonStore(app);
    }
    AddonPackage pkg(int version, boolean storage) throws JSONException {
        return AddonPackage.parse(new JSONObject("{\"api\":2,\"runtime\":\"javascript-v2\",\"id\":\"sample\",\"name\":\"Sample\",\"permissions\":[\"player.read\"" +
                (storage ? ",\"storage.local\"" : "") + "],\"script\":\"void 0;\"}").put("version",version).toString());
    }
    ScriptResult result(AddonPackage addon, String value) throws JSONException {
        return ScriptResult.parse(addon, new JSONObject().put("toast","").put("log","").put("storage",new JSONObject().put("count",value)).toString());
    }
    @Test public void enforcesOutputPermissionsAndQuotas() throws Exception {
        assertThrows(JSONException.class, () -> result(pkg(1,false),"1"));
        assertThrows(JSONException.class, () -> result(pkg(1,true),"x".repeat(513)));
        assertThrows(JSONException.class, () -> ScriptResult.parse(pkg(1,true), "{\"toast\":\"bad\",\"log\":\"\",\"storage\":{}}"));
    }
    @Test public void staleApprovalCannotEnableOrUpdateReplacement() throws Exception {
        store.install(pkg(1,false),SOURCE);
        AddonStore.Entry first = store.list().get(0);
        store.install(pkg(2,true),SOURCE);
        assertThrows(JSONException.class, () -> store.setEnabledReviewed(first));
        assertThrows(JSONException.class, () -> store.installReviewedUpdate(first,pkg(3,true),SOURCE));
        assertFalse(store.list().get(0).enabled);
        store.setEnabledReviewed(store.list().get(0));
        assertTrue(store.list().get(0).enabled);
    }

    @Test public void persistsAndRollsBackWithoutStaleWrites() throws Exception {
        AddonPackage first = pkg(1,true);
        store.install(first,SOURCE);
        store.setEnabled("sample",true);
        AddonStore.Entry entry = store.list().get(0);
        assertTrue(store.record(entry,result(first,"1")));
        assertEquals("1",store.storage(entry).getString("count"));
        store.install(pkg(2,true),SOURCE);
        store.setEnabled("sample",true);
        AddonStore.Entry second = store.list().get(0);
        assertEquals("1",store.storage(second).getString("count"));
        assertFalse(store.record(entry,result(first,"stale")));
        assertTrue(store.record(second,result(second.addon,"2")));
        store.failIfCurrent(second,"failure");
        AddonStore.Entry restored = store.list().get(0);
        assertEquals(1,restored.addon.version);
        assertFalse(restored.enabled);
        assertTrue(restored.error.contains("restored"));
        store.setEnabled("sample",true);
        restored = store.list().get(0);
        assertEquals("1",store.storage(restored).getString("count"));
        store.clearStorage("sample");
        assertFalse(store.record(restored,result(first,"stale")));
        assertEquals(0,store.storage(store.list().get(0)).length());
    }
}

package app.spicetify.extension.spotify.addons;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.JSONException;
import org.json.JSONObject;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, manifest = Config.NONE)
public class ScriptPackageTest {
    static String pkg(String script) throws JSONException {
        return new JSONObject("{\"api\":1,\"runtime\":\"javascript-v1\",\"id\":\"js-test\",\"name\":\"JS test\",\"version\":1,\"permissions\":[\"player.read\",\"notifications.show\"]}")
                .put("script", script).toString();
    }

    @Test public void validatesJavaScriptPackageAndKeepsSource() throws Exception {
        String script = "Spotify.Events.on('trackChanged', t => Spotify.Notifications.toast(t.uri));\n";
        AddonPackage addon = AddonPackage.parse(pkg(script));
        assertEquals(script, addon.script);
        assertNull(addon.message);
        assertEquals("javascript-v1", addon.runtime);
        assertThrows(JSONException.class, () -> AddonPackage.parse(pkg(" ")));
        assertThrows(JSONException.class, () -> AddonPackage.parse(pkg("x".repeat(16001))));
        assertThrows(JSONException.class, () -> AddonPackage.parse(pkg(script).replace("player.read", "network")));
    }

    @Test public void quoteEventAndRejectOversizedOrControlOutput() {
        String uri = "spotify:track:\";throw 1;";
        assertTrue(ScriptSandbox.program("void 0;", uri).contains(JSONObject.quote(uri)));
        assertEquals("ok", ScriptSandbox.validateResult("ok"));
        assertThrows(IllegalArgumentException.class, () -> ScriptSandbox.validateResult("x".repeat(121)));
        assertThrows(IllegalArgumentException.class, () -> ScriptSandbox.validateResult("x\ny"));
    }
}

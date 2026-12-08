package app.spicetify.extension.spotify.extensions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import app.spicetify.extension.spotify.addons.AddonPackage;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.UiSlotContribution;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
public class NativeComposeSlotStyleTest {
    private static final String INLINE = UiSlotContribution.INLINE_LYRICS;
    private static final String FULLSCREEN = UiSlotContribution.FULLSCREEN_LYRICS;

    private static AddonPackage style(String id, String slot, String appearance) throws Exception {
        return AddonPackage.parse("{\"id\":\"" + id + "\",\"name\":\"Test Frame\",\"version\":1,"
                + "\"api\":23,\"permissions\":[\"player.read\",\"ui.pages\",\"ui.slots\"],"
                + "\"runtime\":\"javascript-v23\",\"script\":\"void 0;\","
                + "\"uiSlots\":[{\"mode\":\"style\",\"slot\":\"" + slot + "\",\"title\":\"Example\","
                + "\"appearance\":\"" + appearance + "\",\"transitionMs\":0}]}");
    }

    private static String slot(AddonStore store, String slot) {
        return NativeComposeSlotStyle.eligibleAppearance(store, store.list(), slot);
    }

    @Test public void requiresEnabledUnambiguousProviderAndKeepsSlotsIndependent() throws Exception {
        AddonStore store = new AddonStore(RuntimeEnvironment.getApplication());
        store.install(style("inline-one", INLINE, "subtle"), "https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json");
        store.install(style("inline-two", INLINE, "focus"), "https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json");
        store.install(style("fullscreen-one", FULLSCREEN, "focus"), "https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json");
        assertNull(slot(store, INLINE));
        store.setEnabled("inline-one", true);
        assertEquals("subtle", slot(store, INLINE));
        assertNull(slot(store, FULLSCREEN));
        store.setEnabled("fullscreen-one", true);
        assertEquals("focus", slot(store, FULLSCREEN));
        store.setEnabled("inline-two", true);
        assertNull(slot(store, INLINE));
        assertEquals("focus", slot(store, FULLSCREEN));
        store.setEnabled("inline-one", false);
        assertEquals("focus", slot(store, INLINE));
        store.setSafeMode(true);
        assertNull(slot(store, INLINE));
        assertNull(slot(store, FULLSCREEN));
    }
}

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

    @Test public void replacementAndStyleConflictFallsBackOnlyOnTheSharedSlot() throws Exception {
        AddonStore store = new AddonStore(RuntimeEnvironment.getApplication());
        String source = "https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
        store.install(style("inline-style", INLINE, "subtle"), source);
        store.install(style("full-style", FULLSCREEN, "focus"), source);
        AddonPackage component = AddonPackage.parse("{\"id\":\"panel-test\",\"name\":\"Panel Test\",\"version\":1,"
                + "\"api\":23,\"permissions\":[\"player.read\",\"ui.pages\",\"ui.slots\"],"
                + "\"runtime\":\"javascript-v23\",\"script\":\"void 0;\","
                + "\"uiSlots\":[{\"mode\":\"replace\",\"slot\":\"" + INLINE + "\",\"title\":\"Test Panel\","
                + "\"appearance\":\"focus\",\"transitionMs\":0,\"layout\":{\"direction\":\"row\",\"font\":\"serif\","
                + "\"foreground\":\"#FFFFFF\",\"background\":\"#123456\",\"body\":\"No timing requested\",\"titleSp\":19}}]}");
        store.install(component, source);
        store.setEnabled("inline-style", true);
        store.setEnabled("full-style", true);
        assertEquals("subtle", slot(store, INLINE));
        store.setEnabled(component.id, true);
        assertNull(NativeComposeSlotStyle.winningRecipe(store, store.list(), INLINE));
        assertEquals("focus", slot(store, FULLSCREEN));
        store.setEnabled("inline-style", false);
        UiSlotContribution recipe = NativeComposeSlotStyle.winningRecipe(store, store.list(), INLINE);
        assertEquals(UiSlotContribution.Mode.REPLACE, recipe.mode);
        assertEquals("row", recipe.layout.direction);
        java.util.concurrent.atomic.AtomicBoolean restored = new java.util.concurrent.atomic.AtomicBoolean();
        android.widget.LinearLayout panel = (android.widget.LinearLayout) NativeComponentSlot.render(
                RuntimeEnvironment.getApplication(), recipe, false, () -> restored.set(true));
        assertEquals(2, panel.getChildCount());
        assertEquals(android.widget.LinearLayout.HORIZONTAL,
                ((android.widget.LinearLayout) panel.getChildAt(0)).getOrientation());
        panel.getChildAt(1).performClick();
        org.junit.Assert.assertTrue(restored.get());
        store.setEnabled(component.id, false);
        assertNull(NativeComposeSlotStyle.winningRecipe(store, store.list(), INLINE));
    }
}

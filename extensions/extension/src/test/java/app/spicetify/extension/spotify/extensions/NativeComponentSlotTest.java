package app.spicetify.extension.spotify.extensions;

import static org.junit.Assert.*;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.spicetify.extension.spotify.addons.AddonPackage;
import app.spicetify.extension.spotify.addons.UiSlotContribution;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, manifest = Config.NONE)
public class NativeComponentSlotTest {
    private UiSlotContribution recipe(String mode, String gesture) throws Exception {
        JSONObject control = new JSONObject().put("label", "Show tip").put("activeLabel", "Hide tip")
                .put("activeBody", "Tip is visible").put("gesture", gesture);
        JSONObject layout = new JSONObject().put("animation", "none").put("direction", "stack")
                .put("font", "sans").put("foreground", "#FFFFFF").put("background", "#000000")
                .put("body", "Tip is hidden").put("titleSp", 18).put("control", control);
        JSONObject entry = new JSONObject().put("slot", "nowPlaying.lyrics.inline").put("mode", mode)
                .put("title", "Local control").put("appearance", "subtle").put("transitionMs", 0).put("layout", layout);
        JSONObject addon = new JSONObject().put("api", 23).put("runtime", "javascript-v23").put("id", "local-control")
                .put("name", "Local control").put("version", 1).put("script", "void 0;")
                .put("permissions", new JSONArray().put("player.read").put("ui.pages").put("ui.slots"))
                .put("uiSlots", new JSONArray().put(entry));
        return AddonPackage.parse(addon.toString()).uiSlots.get(0);
    }

    private TextView body(LinearLayout root) {
        return (TextView) ((LinearLayout) root.getChildAt(0)).getChildAt(1);
    }

    @Test public void tapStateIsPerMountAndIndependentOfStockRestore() throws Exception {
        UiSlotContribution recipe = recipe("replace", "tap");
        AtomicInteger restores = new AtomicInteger();
        LinearLayout root = (LinearLayout) NativeComponentSlot.render(RuntimeEnvironment.getApplication(),
                recipe, false, restores::incrementAndGet);
        Button toggle = (Button) root.getChildAt(1);
        assertTrue(toggle.performClick());
        assertEquals("Tip is visible", body(root).getText().toString());
        assertEquals("Hide tip", toggle.getText().toString());
        assertEquals(0, restores.get());
        assertTrue(root.getChildAt(2).performClick());
        assertEquals(1, restores.get());
        LinearLayout again = (LinearLayout) NativeComponentSlot.render(RuntimeEnvironment.getApplication(),
                recipe, false, restores::incrementAndGet);
        assertEquals("Tip is hidden", body(again).getText().toString());
        assertTrue(toggle.performClick());
        assertEquals("Tip is hidden", body(root).getText().toString());
    }

    @Test public void holdUpdatesOnlyTheInsertedControl() throws Exception {
        LinearLayout root = (LinearLayout) NativeComponentSlot.render(RuntimeEnvironment.getApplication(),
                recipe("insert", "longPress"), false, () -> fail("Insertion should not restore stock"));
        Button toggle = (Button) root.getChildAt(1);
        assertEquals(2, root.getChildCount());
        assertFalse(toggle.performClick());
        assertTrue(toggle.performLongClick());
        assertEquals("Tip is visible", body(root).getText().toString());
    }
}

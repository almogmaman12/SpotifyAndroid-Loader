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
        return recipe(mode, gesture, false);
    }

    private UiSlotContribution recipe(String mode, String gesture, boolean nested) throws Exception {
        JSONObject control = new JSONObject().put("label", "Show tip").put("activeLabel", "Hide tip")
                .put("activeBody", "Tip is visible").put("gesture", gesture);
        JSONObject layout = new JSONObject().put("animation", "none").put("direction", "stack")
                .put("font", "sans").put("foreground", "#FFFFFF").put("background", "#000000")
                .put("body", "Tip is hidden").put("titleSp", 18).put("control", control);
        if (nested) {
            JSONArray row = new JSONArray().put(new JSONObject().put("kind", "body"))
                    .put(new JSONObject().put("kind", "control"));
            JSONArray col = new JSONArray().put(new JSONObject().put("kind", "title"))
                    .put(new JSONObject().put("kind", "row").put("align", "start").put("gap", 8).put("children", row));
            layout.put("tree", new JSONObject().put("kind", "column").put("align", "center")
                    .put("gap", 12).put("children", col)).put("scroll", "body").put("easing", "decelerate")
                    .put("overlay", new JSONObject().put("color", "#FFFFFF").put("opacity", 10));
        }
        JSONObject entry = new JSONObject().put("slot", nested ? "nowPlaying.lyrics.fullscreen" : "nowPlaying.lyrics.inline").put("mode", mode)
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

    @Test public void nativeFullscreenActionDoesNotRestoreInline() throws Exception {
        AtomicInteger opened = new AtomicInteger();
        AtomicInteger restored = new AtomicInteger();
        LinearLayout root = (LinearLayout) NativeComponentSlot.render(RuntimeEnvironment.getApplication(),
                recipe("replace", "tap"), false, restored::incrementAndGet, view -> opened.incrementAndGet());
        Button open = (Button) root.getChildAt(2);
        assertEquals("Open fullscreen lyrics", open.getText().toString());
        assertTrue(open.performClick());
        assertEquals(1, opened.get());
        assertEquals(0, restored.get());
        assertTrue(root.getChildAt(3).performClick());
        assertEquals(1, restored.get());
    }

    @Test public void fullscreenScrollKeepsRestoreOutsideTheRecipeTree() throws Exception {
        AtomicInteger restored = new AtomicInteger();
        LinearLayout root = (LinearLayout) NativeComponentSlot.render(RuntimeEnvironment.getApplication(),
                recipe("replace", "longPress", true), true, restored::incrementAndGet);
        android.widget.ScrollView scroll = (android.widget.ScrollView) root.getChildAt(0);
        assertEquals(1, scroll.getChildCount());
        LinearLayout column = (LinearLayout) scroll.getChildAt(0);
        LinearLayout children = (LinearLayout) column.getChildAt(1);
        TextView body = (TextView) children.getChildAt(0);
        assertTrue(children.getChildAt(1).performLongClick());
        assertEquals("Tip is visible", body.getText().toString());
        assertTrue(root.getChildAt(1).performClick());
        assertEquals(1, restored.get());
    }
}

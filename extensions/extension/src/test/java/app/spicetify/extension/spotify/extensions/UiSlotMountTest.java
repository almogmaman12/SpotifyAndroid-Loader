package app.spicetify.extension.spotify.extensions;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import app.spicetify.extension.spotify.addons.AddonPackage;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.UiSlotContribution;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
public class UiSlotMountTest {
    private static UiSlotContribution recipe() throws Exception {
        return AddonPackage.parse(new JSONObject(
                "{\"id\":\"animated-test\",\"name\":\"Animated Test\",\"version\":1,"
                + "\"api\":23,\"permissions\":[\"player.read\",\"ui.pages\",\"ui.slots\",\"timeline.read\",\"lyrics.read\"],"
                + "\"runtime\":\"javascript-v23\",\"script\":\"function onEvent(event) {}\","
                + "\"uiSlots\":[{\"slot\":\"nowPlaying.lyrics\",\"title\":\"Example\","
                + "\"appearance\":\"focus\",\"transitionMs\":180}]}"
        ).toString()).uiSlots.get(0);
    }

    @Test public void restoresTheSameStockViewWithoutReparentingOrRetainingText() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        View original = new View(activity);
        host.addView(original);
        activity.setContentView(host);
        UiSlotMount mount = new UiSlotMount(host, original);
        UiSlotContribution configured = recipe();
        assertTrue(mount.render(configured, "First test row"));
        assertEquals(View.INVISIBLE, original.getVisibility());
        TextView custom = (TextView) host.getChildAt(1);
        assertTrue(mount.render(configured, "Second test row"));
        assertSame(custom, host.getChildAt(1));
        assertEquals("Second test row", custom.getText().toString());

        assertFalse(mount.render(configured, null));
        assertEquals(1, host.getChildCount());
        assertSame(original, host.getChildAt(0));
        assertEquals(View.VISIBLE, original.getVisibility());
        assertEquals("", custom.getText().toString());

        assertTrue(mount.render(configured, "Authorized mounted row"));
        mount.close();
        mount.close();
        assertFalse(mount.render(configured, "Must not remount"));
        assertSame(original, host.getChildAt(0));
        assertEquals(View.VISIBLE, original.getVisibility());
    }

    @Test public void safeModeChangeRestoresTheStockViewAndObserverCanBeRemoved() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        View original = new View(activity);
        host.addView(original);
        activity.setContentView(host);
        UiSlotMount mount = new UiSlotMount(host, original);
        AddonStore observer = new AddonStore(activity);
        AddonStore settings = new AddonStore(activity);
        assertTrue(mount.render(recipe(), "Test-only content"));
        java.util.concurrent.atomic.AtomicInteger notifications = new java.util.concurrent.atomic.AtomicInteger();
        observer.watchUiEligibility(() -> {
            notifications.incrementAndGet();
            if (observer.safeMode()) mount.restore();
        });
        settings.setSafeMode(true);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(1, host.getChildCount());
        assertEquals(View.VISIBLE, original.getVisibility());
        assertTrue(notifications.get() > 0);
        observer.stopWatchingUiEligibility();
        int stoppedAt = notifications.get();
        settings.setSafeMode(false);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(stoppedAt, notifications.get());
        mount.close();
    }

    @Test public void styleKeepsStockContentAndDoesNotRequireTiming() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        TextView original = new TextView(activity);
        original.setText("Stock content");
        host.addView(original);
        activity.setContentView(host);
        host.layout(0, 0, 450, 240);
        UiSlotContribution style = AddonPackage.parse("{\"id\":\"style-test\",\"name\":\"Style test\","
                + "\"version\":1,\"api\":23,\"runtime\":\"javascript-v23\","
                + "\"permissions\":[\"player.read\",\"ui.pages\",\"ui.slots\"],"
                + "\"script\":\"void 0;\",\"uiSlots\":[{\"slot\":\"nowPlaying.lyrics\","
                + "\"title\":\"Frame\",\"appearance\":\"focus\",\"mode\":\"style\",\"transitionMs\":0}]}").uiSlots.get(0);
        UiSlotMount mount = new UiSlotMount(host, original);
        assertTrue(style.styleOnly);
        assertTrue(mount.restyle(style));
        assertTrue(mount.hasDecoration());
        assertEquals(1, host.getChildCount());
        assertSame(original, host.getChildAt(0));
        assertEquals(View.VISIBLE, original.getVisibility());
        assertEquals("Stock content", original.getText().toString());
        assertFalse(mount.render(style, "Must not enter synchronized path"));
        assertFalse(mount.hasDecoration());
        assertTrue(mount.restyle(style));
        mount.close();
        assertFalse(mount.hasDecoration());
        assertFalse(mount.restyle(style));
        assertEquals(View.VISIBLE, original.getVisibility());
        assertSame(original, host.getChildAt(0));
    }

    @Test public void incompatibleLayoutsAndStockVisibilityAreLeftUntouched() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        View original = new View(activity);
        host.addView(original);
        host.addView(new View(activity));
        activity.setContentView(host);
        UiSlotMount mount = new UiSlotMount(host, original);
        assertFalse(mount.render(recipe(), "Do not mount"));
        assertEquals(2, host.getChildCount());
        assertEquals(View.VISIBLE, original.getVisibility());

        host.removeViewAt(1);
        assertTrue(mount.render(recipe(), "Mount here"));
        original.setVisibility(View.GONE);
        mount.close();
        assertEquals(View.GONE, original.getVisibility());
    }
}

package app.spicetify.extension.spotify.settings;

import android.widget.Button;
import android.widget.LinearLayout;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
public class CatalogActionsTest {
    @Test public void onlineAndSavedActionsAnnounceTheirSourceAndKeepTheirCallbacks() {
        var context = RuntimeEnvironment.getApplication();
        var official = new LinearLayout(context);
        var custom = new LinearLayout(context);
        var online = new AtomicInteger();
        var saved = new AtomicInteger();
        AddonSettings.catalogActions(official, "Official marketplace", "Saved yesterday",
                ignored -> online.incrementAndGet(), ignored -> saved.incrementAndGet());
        AddonSettings.catalogActions(custom, "example/add-ons (catalog.json)", null,
                ignored -> online.incrementAndGet(), ignored -> fail("No saved action should exist"));
        assertEquals(2, official.getChildCount());
        assertEquals(1, custom.getChildCount());
        assertEquals("Browse catalog", ((Button) official.getChildAt(0)).getText().toString());
        assertEquals("Browse catalog: Official marketplace", official.getChildAt(0).getContentDescription());
        assertEquals("Browse saved catalog: Official marketplace. Saved yesterday",
                official.getChildAt(1).getContentDescription());
        assertEquals("Browse catalog: example/add-ons (catalog.json)",
                custom.getChildAt(0).getContentDescription());
        official.getChildAt(0).performClick();
        official.getChildAt(1).performClick();
        custom.getChildAt(0).performClick();
        assertEquals(2, online.get());
        assertEquals(1, saved.get());
    }
}

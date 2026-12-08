package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35, manifest=Config.NONE)
public class UiSlotContributionTest {
    private JSONObject entry() throws JSONException {
        return new JSONObject().put("slot","nowPlaying.lyrics").put("title","Animated Lyrics")
                .put("appearance","focus").put("transitionMs",180);
    }

    private JSONObject addon() throws JSONException {
        return new JSONObject().put("api",23).put("runtime","javascript-v23").put("id","animated-lyrics")
                .put("name","Animated Lyrics").put("version",1).put("script","void 0;")
                .put("permissions",new JSONArray().put("player.read").put("ui.pages").put("ui.slots")
                        .put("timeline.read").put("lyrics.read")).put("uiSlots",new JSONArray().put(entry()));
    }

    private void reject(JSONObject object) {
        assertThrows(JSONException.class, () -> AddonPackage.parse(object.toString()));
    }

    @Test public void acceptsBoundedImmutableOptInDeclaration() throws Exception {
        AddonPackage pkg = AddonPackage.parse(addon().toString());
        UiSlotContribution slot = pkg.uiSlots.get(0);
        assertEquals(UiSlotContribution.FULLSCREEN_LYRICS, slot.slot);
        assertEquals("Animated Lyrics",slot.title);
        assertEquals("focus",slot.appearance);
        assertEquals(180,slot.transitionMs);
        assertThrows(UnsupportedOperationException.class, () -> pkg.uiSlots.clear());
        for(int ms : new int[]{0, 300}) {
            JSONObject p = addon().put("uiSlots", new JSONArray().put(entry().put("transitionMs",ms).put("appearance","subtle")));
            assertEquals(ms,AddonPackage.parse(p.toString()).uiSlots.get(0).transitionMs);
        }
    }

    @Test public void inlineAndFullscreenAcceptIndependentStyleWithoutTimingPermissions() throws Exception {
        JSONObject inline = entry().put("slot", UiSlotContribution.INLINE_LYRICS).put("mode", "style");
        JSONObject fullscreen = entry().put("slot", UiSlotContribution.FULLSCREEN_LYRICS).put("mode", "style");
        JSONObject p = addon().put("permissions", new JSONArray()
                .put("player.read").put("ui.pages").put("ui.slots"));
        p.put("uiSlots", new JSONArray().put(inline).put(fullscreen));
        AddonPackage both = AddonPackage.parse(p.toString());
        assertEquals(UiSlotContribution.INLINE_LYRICS, both.uiSlots.get(0).slot);
        assertEquals(UiSlotContribution.FULLSCREEN_LYRICS, both.uiSlots.get(1).slot);
        p.put("uiSlots", new JSONArray().put(fullscreen).put(entry().put("mode","style")));
        reject(p); // legacy ID is an alias, not a third surface.
        p.put("uiSlots", new JSONArray().put(inline).put(entry()));
        reject(p); // a mixed package cannot opt out of the synced entry's read permissions.
    }

    @Test public void requiresExactSlotShapeAndExistingLyricsPermissions() throws Exception {
        reject(addon().put("api",22).put("runtime","javascript-v22"));
        JSONObject missing = addon(); missing.remove("uiSlots"); reject(missing);
        for(int index : new int[]{1,2,3,4}) {
            JSONObject p = addon(); p.getJSONArray("permissions").remove(index); reject(p);
        }
        reject(addon().put("uiSlots",new JSONArray()));
        reject(addon().put("uiSlots",new JSONArray().put(entry()).put(entry())));
        reject(addon().put("uiSlots",new JSONArray().put(entry().put("other",0))));
        reject(addon().put("uiSlots",new JSONArray().put(entry().put("slot","other"))));
        reject(addon().put("uiSlots",new JSONArray().put(entry().put("appearance","other"))));
        for(String title : new String[]{" ", "\u00A0","Bad\nTitle","a".repeat(61)})
            reject(addon().put("uiSlots",new JSONArray().put(entry().put("title",title))));
        for(Object ms : new Object[]{-1,301,10.5,"180"})
            reject(addon().put("uiSlots",new JSONArray().put(entry().put("transitionMs",ms))));
        JSONObject network = addon(); network.getJSONArray("permissions").put("network.get"); reject(network);
    }
}

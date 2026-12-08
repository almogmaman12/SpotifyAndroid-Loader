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

    private JSONObject layout() throws JSONException {
        return new JSONObject().put("direction", "row").put("font", "sans")
                .put("foreground", "#ffffff").put("background", "#123456")
                .put("body", "Details hidden").put("titleSp", 19);
    }

    private JSONObject control() throws JSONException {
        return new JSONObject().put("label", "Show").put("activeLabel", "Hide")
                .put("activeBody", "Details shown").put("gesture", "tap");
    }

    private JSONObject withLayout(JSONObject layout, String mode) throws JSONException {
        return addon().put("permissions", new JSONArray().put("player.read").put("ui.pages").put("ui.slots"))
                .put("uiSlots", new JSONArray().put(entry().put("mode", mode).put("layout", layout)));
    }

    @Test public void allowsBoundedPresentationOnlyLayoutOptionsAndDefaults() throws Exception {
        UiSlotContribution.Layout legacy = AddonPackage.parse(withLayout(layout(), "replace").toString())
                .uiSlots.get(0).layout;
        assertEquals("rise", legacy.animation);
        assertNull(legacy.control);
        for (String mode : new String[]{"insert", "replace"}) {
            for (String animation : new String[]{"none", "fade", "rise"}) {
                for (String gesture : new String[]{"tap", "longPress"}) {
                    UiSlotContribution.Layout current = AddonPackage.parse(withLayout(
                            layout().put("animation", animation).put("control", control().put("gesture", gesture)),
                            mode).toString()).uiSlots.get(0).layout;
                    assertEquals(animation, current.animation);
                    assertEquals("Show", current.control.label);
                    assertEquals("Hide", current.control.activeLabel);
                    assertEquals("Details shown", current.control.activeBody);
                    assertEquals(gesture, current.control.gesture);
                }
            }
        }
    }

    @Test public void requiresValidExactLocalControlShape() throws Exception {
        for (Object invalid : new Object[]{"spring", 1, JSONObject.NULL})
            reject(withLayout(layout().put("animation", invalid), "replace"));
        JSONObject missing = control();
        missing.remove("activeBody");
        for (Object invalid : new Object[]{JSONObject.NULL, new JSONArray(), missing, control().put("script", "void 0;"),
                control().put("gesture", "swipe"), control().put("label", "a".repeat(33)),
                control().put("activeLabel", "\u00A0"), control().put("activeLabel", "\u202Ehidden"),
                control().put("activeBody", "a".repeat(121))}) {
            reject(withLayout(layout().put("control", invalid), "replace"));
        }
        JSONObject noBody = layout();
        noBody.remove("body");
        reject(withLayout(noBody.put("animation", "fade"), "replace"));
        reject(withLayout(layout().put("control", control()), "style"));
    }

    private JSONObject leaf(String kind) throws JSONException { return new JSONObject().put("kind", kind); }

    private JSONObject container(String kind, String align, int gap, JSONObject... nodes) throws JSONException {
        JSONArray children=new JSONArray();
        for (JSONObject node : nodes) children.put(node);
        return new JSONObject().put("kind",kind).put("align",align).put("gap",gap).put("children",children);
    }

    private JSONObject nested(boolean withControl) throws JSONException {
        JSONObject row=container("row","center",4,leaf("title"),leaf("body"));
        return withControl ? container("column","start",8,row,leaf("control")) : container("column","start",8,row);
    }

    private UiSlotContribution.Layout acceptedLayout(JSONObject data) throws Exception {
        return AddonPackage.parse(withLayout(data,"replace").toString()).uiSlots.get(0).layout;
    }

    @Test public void preservesLegacyDefaultsAndCanonicalizesBoundedNestedPresentation() throws Exception {
        UiSlotContribution.Layout legacy=acceptedLayout(layout());
        assertEquals("standard",legacy.easing);
        assertEquals("none",legacy.scroll);
        assertNull(legacy.overlay);
        assertNull(legacy.tree);
        assertEquals(legacy.presentationKey(),acceptedLayout(layout().put("scroll","none").put("easing","standard"))
                .presentationKey());
        JSONObject recipe=layout().put("control",control()).put("tree",nested(true))
                .put("easing","decelerate").put("scroll","body")
                .put("overlay",new JSONObject().put("color","#123ABC").put("opacity",30));
        UiSlotContribution.Layout current=acceptedLayout(recipe);
        assertEquals("body",current.scroll);
        assertEquals("decelerate",current.easing);
        assertEquals("#123ABC",current.overlay.color);
        assertEquals(30,current.overlay.opacity);
        assertEquals("column",current.tree.kind);
        assertEquals("start",current.tree.align);
        assertEquals(8,current.tree.gap);
        assertEquals("title",current.tree.children.get(0).children.get(0).kind);
        assertEquals("control",current.tree.children.get(1).kind);
        assertNull(current.tree.children.get(1).align);
        assertThrows(UnsupportedOperationException.class,()->current.tree.children.clear());
        JSONObject differentlyOrdered=new JSONObject().put("opacity",30).put("color","#123abc");
        recipe.put("overlay",differentlyOrdered).put("body","Different legacy text");
        assertEquals(current.presentationKey(),acceptedLayout(recipe).presentationKey());
        recipe.getJSONObject("tree").put("align","end");
        assertNotEquals(current.presentationKey(),acceptedLayout(recipe).presentationKey());
    }

    @Test public void rejectsUnsupportedScrollOverlayAndTreeShapes() throws Exception {
        for (JSONObject bad : new JSONObject[]{
                leaf("title"),container("column","start",8),container("column","left",8,leaf("title"),leaf("body")),
                container("column","center",3,leaf("title"),leaf("body")),
                container("column","start",8,leaf("title"),leaf("body"),leaf("title")),
                container("column","start",8,leaf("title"),leaf("body"),leaf("control")),
                container("column","start",8,leaf("title"),leaf("body").put("html","x")),
                container("column","start",8,leaf("title"),
                        container("row","start",4,container("row","start",4,leaf("body"))))})
            reject(withLayout(layout().put("tree",bad),"replace"));
        reject(withLayout(layout().put("tree",nested(false)).put("control",control()),"replace"));
        for (Object opacity : new Object[]{-1,31,1.5,"5"}) {
            reject(withLayout(layout().put("overlay",new JSONObject().put("color","#112233").put("opacity",opacity)),
                    "replace"));
        }
        reject(withLayout(layout().put("overlay",new JSONObject().put("color","#00112233").put("opacity",5)),
                "replace"));
        reject(withLayout(layout().put("easing","bounce"),"replace"));
        reject(withLayout(layout().put("scroll","body"),"insert"));
        JSONObject inline=withLayout(layout().put("scroll","body"),"replace");
        inline.getJSONArray("uiSlots").getJSONObject(0).put("slot",UiSlotContribution.INLINE_LYRICS);
        reject(inline);
    }
}

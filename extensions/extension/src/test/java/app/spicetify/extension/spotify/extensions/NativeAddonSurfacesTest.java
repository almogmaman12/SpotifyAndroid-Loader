package app.spicetify.extension.spotify.extensions;
import android.content.Context;
import app.spicetify.extension.spotify.addons.*;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE,shadows=NativeAddonSurfacesTest.WithExtensions.class)
public class NativeAddonSurfacesTest{
    @Implements(value=InstalledPatches.class,isInAndroidSdk=false)
    public static class WithExtensions{@Implementation public static boolean extensions(){return true;}}
    private Context c;
    @Before public void init(){
        c=RuntimeEnvironment.getApplication();c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        NativeAddonSurfaces.setEnabled(c,false);Extensions.setAppContext(c);
    }
    @After public void cleanup(){NativeAddonSurfaces.setEnabled(c,false);}
    @Test public void nativeActionsAppearOnlyWhenOptedInAndCurrent()throws Exception{
        String source="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addon.json";
        JSONObject pkg=new JSONObject().put("api",11).put("runtime","javascript-v11").put("id","test").put("name","Test").put("version",1).put("script","void 0;")
            .put("permissions",new JSONArray().put("player.read").put("ui.actions"))
            .put("actions",new JSONArray().put(new JSONObject().put("key","home").put("label","Open").put("surface","home")).put(new JSONObject().put("key","playlist").put("label","Save").put("surface","playlist")));
        AddonStore store=new AddonStore(c);store.install(AddonPackage.parse(pkg.toString()),source);store.setEnabled("test",true);
        assertFalse(NativeAddonSurfaces.available(c,"home"));
        NativeAddonSurfaces.setEnabled(c,true);assertTrue(NativeAddonSurfaces.available(c,"home"));
        assertEquals(java.util.Arrays.asList("All","Add-ons","Music"),HomeChips.addonChips(java.util.Arrays.asList("All","Music"),"Add-ons"));
        assertNotNull(ExtensionMenus.addonPlaylistItem("spotify:playlist:"+"a".repeat(22)));
        assertNull(ExtensionMenus.addonPlaylistItem("spotify:album:"+"a".repeat(22)));
        store.setSafeMode(true);assertFalse(NativeAddonSurfaces.available(c,"home"));
        store.setSafeMode(false);store.setEnabled("test",false);assertFalse(NativeAddonSurfaces.available(c,"home"));
    }
    @Test public void sharedListProviderSeparatesAlbumAndPlaylistActions()throws Exception{
        String source="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addon.json";
        JSONObject pkg=new JSONObject().put("api",17).put("runtime","javascript-v17").put("id","album-test").put("name","Album test").put("version",1).put("script","void 0;")
            .put("permissions",new JSONArray().put("player.read").put("ui.actions"))
            .put("actions",new JSONArray().put(new JSONObject().put("key","album").put("label","Open album").put("surface","album")));
        AddonStore store=new AddonStore(c);store.install(AddonPackage.parse(pkg.toString()),source);store.setEnabled("album-test",true);
        String album="spotify:album:"+"a".repeat(22),playlist="spotify:playlist:"+"a".repeat(22);
        assertNull(ExtensionMenus.addonPlaylistItem(album));
        NativeAddonSurfaces.setEnabled(c,true);
        assertEquals("album",ExtensionMenus.listSurface(album));
        assertEquals("playlist",ExtensionMenus.listSurface(playlist));
        assertNull(ExtensionMenus.listSurface("spotify:track:"+"a".repeat(22)));
        assertNotNull(ExtensionMenus.addonPlaylistItem(album));
        assertNull(ExtensionMenus.addonPlaylistItem(playlist));
        assertNull(ExtensionMenus.playlistItem(album));
        store.setSafeMode(true);assertNull(ExtensionMenus.addonPlaylistItem(album));
    }
    @Test public void homeDashboardRequiresOptInPinnedPageAndActiveRevision()throws Exception{
        String source="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addon.json";
        JSONObject pkg=new JSONObject().put("api",7).put("runtime","javascript-v7").put("id","dashboard-test").put("name","Dashboard test").put("version",1).put("script","void 0;")
            .put("permissions",new JSONArray().put("player.read").put("ui.pages").put("storage.local"))
            .put("pages",new JSONArray().put(new JSONObject().put("title","Stats").put("rows",new JSONArray().put(new JSONObject().put("type","value").put("label","Count").put("key","count")))));
        AddonStore store=new AddonStore(c);store.install(AddonPackage.parse(pkg.toString()),source);store.setEnabled("dashboard-test",true);
        AddonStore.Entry e=store.list().stream().filter(x->x.addon.id.equals("dashboard-test")).findFirst().get();
        PageShortcuts pins=new PageShortcuts(c);pins.clear();pins.setPinned(e,e.addon.pages.get(0),true);
        assertFalse(NativeAddonSurfaces.available(c,"home"));
        NativeAddonSurfaces.setEnabled(c,true);
        assertTrue(app.spicetify.extension.spotify.settings.HomePinnedPages.available(c));
        assertTrue(NativeAddonSurfaces.available(c,"home"));
        assertFalse(NativeAddonSurfaces.available(c,"nowPlaying"));
        pins.clear();assertFalse(NativeAddonSurfaces.available(c,"home"));
        pins.setPinned(e,e.addon.pages.get(0),true);
        store.setSafeMode(true);assertFalse(NativeAddonSurfaces.available(c,"home"));
        store.setSafeMode(false);store.setEnabled("dashboard-test",false);assertFalse(NativeAddonSurfaces.available(c,"home"));pins.clear();
    }
}

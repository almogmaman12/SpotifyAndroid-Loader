package app.spicetify.extension.spotify.addons;
import android.content.Context;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class PermissionDependencyTest{
    private AddonStore store;
    private static final String ROOT="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/";
    @Before public void setup(){
        Context c=RuntimeEnvironment.getApplication();
        c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        store=new AddonStore(c);
    }
    private AddonPackage pkg(String id,int version,String dependency)throws Exception{
        JSONObject p=new JSONObject().put("api",9).put("runtime","javascript-v9").put("id",id).put("name",id).put("version",version).put("script","void 0;").put("permissions",new JSONArray().put("player.read").put("logs.write"));
        if(dependency!=null)p.put("dependencies",new JSONArray().put(new JSONObject().put("id",dependency).put("path",dependency+".json").put("minVersion",1).put("maxVersion",2)));
        return AddonPackage.parse(p.toString());
    }
    private AddonStore.Entry entry(String id){return store.list().stream().filter(x->x.addon.id.equals(id)).findFirst().get();}
    @Test public void revocationInvalidatesWorkAndSurvivesUpdateAndRollback()throws Exception{
        store.install(pkg("test",1,null),ROOT+"test.json");store.setEnabled("test",true);
        AddonStore.Entry before=entry("test");store.setPermissionReviewed(before,"logs.write",false);
        assertFalse(store.isCurrent(before));assertFalse(entry("test").enabled);
        assertThrows(JSONException.class,()->store.setEnabled("test",true));
        store.install(pkg("test",2,null),ROOT+"test.json");
        assertTrue(entry("test").revokedPermissions.contains("logs.write"));
        store.rollback("test");assertTrue(entry("test").revokedPermissions.contains("logs.write"));
        store.setPermissionReviewed(entry("test"),"logs.write",true);
        assertFalse(entry("test").enabled);store.setEnabled("test",true);assertTrue(store.isCurrent(entry("test")));
    }
    @Test public void dependencyChecksSourceVersionAndStaleWorkers()throws Exception{
        store.install(pkg("consumer",1,"base"),ROOT+"consumer.json");
        assertThrows(JSONException.class,()->store.setEnabled("consumer",true));
        store.install(pkg("base",1,null),ROOT.replace("/owner/repo/","/other/repo/")+"base.json");
        store.setEnabled("base",true);
        assertThrows(JSONException.class,()->store.setEnabled("consumer",true));
        store.remove("base");store.install(pkg("base",1,null),ROOT+"base.json");store.setEnabled("base",true);
        store.setEnabled("consumer",true);AddonStore.Entry running=entry("consumer");assertTrue(store.isCurrent(running));
        store.setEnabled("base",false);assertFalse(store.isCurrent(running));store.setEnabled("base",true);
        assertFalse(store.isCurrent(running));assertTrue(store.isCurrent(entry("consumer")));
        store.install(pkg("base",3,null),ROOT+"base.json");store.setEnabled("base",true);
        assertFalse(store.isCurrent(entry("consumer")));assertTrue(entry("consumer").blockedReason.contains("version"));
    }
    @Test public void safeModeToggleCannotReviveAnInFlightRevision()throws Exception{
        store.install(pkg("test",1,null),ROOT+"test.json");store.setEnabled("test",true);
        AddonStore.Entry old=entry("test");assertTrue(store.isCurrent(old));
        store.setSafeMode(true);assertFalse(store.isCurrent(old));
        store.setSafeMode(false);assertFalse(store.isCurrent(old));assertTrue(store.isCurrent(entry("test")));
    }
    @Test public void circularAndSelfDependenciesCannotActivate()throws Exception{
        assertThrows(JSONException.class,()->pkg("a",1,"a"));
        store.install(pkg("a",1,"b"),ROOT+"a.json");store.install(pkg("b",1,"a"),ROOT+"b.json");
        assertThrows(JSONException.class,()->store.setEnabled("a",true));
        assertThrows(JSONException.class,()->store.setEnabled("b",true));
    }
}

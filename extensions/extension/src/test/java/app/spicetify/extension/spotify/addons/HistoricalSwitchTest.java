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
public class HistoricalSwitchTest{
    private AddonStore store;
    private static final String SOURCE="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addons/test/addon.json";
    private static final String OLD=SOURCE.replace("a".repeat(40),"b".repeat(40));
    private String raw(int version)throws Exception{
        return new JSONObject().put("api",3).put("runtime","javascript-v3").put("id","test").put("name","Test").put("version",version)
            .put("permissions",new JSONArray().put("player.read").put("storage.local").put("logs.write"))
            .put("script","void 0;").put("settings",new JSONArray().put(new JSONObject().put("key","count").put("label","Count").put("type","number").put("default",1).put("min",0).put("max",10))).toString();
    }
    private AddonCatalog.Item item(String old)throws Exception{
        AddonCatalog.Release release=new AddonCatalog.Release(1,OLD,AddonSource.fingerprint(old),"Initial");
        return new AddonCatalog.Item("test","Test","Description",SOURCE,"a".repeat(64),3,"Tools","Dev","New",null,java.util.Collections.emptyList(),java.util.Collections.singletonList(release));
    }
    @Before public void setup(){
        Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        store=new AddonStore(c);
    }
    @Test public void downgradeRequiresExactReviewAndPreservesRecoveryCopy()throws Exception{
        store.install(AddonPackage.parse(raw(3)),SOURCE);
        store.setSetting(store.list().get(0),"count",7);
        store.setEnabled("test",true);
        AddonStore.Entry before=store.list().get(0);
        String old=raw(1);AddonCatalog.Item item=item(old);AddonCatalog.Release release=item.history.get(0);
        assertThrows(JSONException.class,()->store.installHistoricalReviewed(before,item,release,old+" "));
        assertThrows(JSONException.class,()->store.installHistoricalReviewed(null,item,release,old));
        assertThrows(JSONException.class,()->store.install(AddonPackage.parse(old),OLD));
        store.installHistoricalReviewed(before,item,release,old);
        AddonStore.Entry current=store.list().get(0);
        assertEquals(1,current.addon.version);assertFalse(current.enabled);assertFalse(store.isCurrent(before));assertTrue(current.canRollback);
        assertEquals(1,store.settings(current).getInt("count"));
        store.rollback("test");
        current=store.list().get(0);assertEquals(3,current.addon.version);assertFalse(current.enabled);
        assertEquals(7,store.settings(current).getInt("count"));assertFalse(current.canRollback);
        assertThrows(JSONException.class,()->store.installHistoricalReviewed(before,item,release,old));
    }
    @Test public void initialHistoricalInstallIsDisabledAndHashChecked()throws Exception{
        String old=raw(1);AddonCatalog.Item item=item(old);
        store.installHistoricalReviewed(null,item,item.history.get(0),old);
        assertEquals(1,store.list().get(0).addon.version);assertFalse(store.list().get(0).enabled);
    }
}

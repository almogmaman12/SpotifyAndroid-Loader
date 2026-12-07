package app.spicetify.extension.spotify.addons;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class InstalledDraftSessionTest {
    private JSONObject raw()throws Exception{
        return new JSONObject().put("api",7).put("runtime","javascript-v7").put("id","developer-session").put("name","Developer Session").put("version",1).put("script","void 0;")
            .put("permissions",new JSONArray().put("player.read").put("storage.local").put("ui.pages"))
            .put("pages",new JSONArray().put(new JSONObject().put("title","Values").put("rows",new JSONArray().put(new JSONObject().put("type","value").put("key","count").put("label","Count")))));
    }
    @Test public void exactManifestAndReadOnlyPermissionsRequired()throws Exception{
        AddonPackage installed=AddonPackage.parse(raw().toString());
        assertTrue(InstalledDraftSession.compatible(installed,AddonPackage.parse(raw().put("script","Spotify.Storage.set('count','2');").toString())));
        assertFalse(InstalledDraftSession.compatible(installed,AddonPackage.parse(raw().put("version",2).toString())));
        JSONObject write=raw();write.getJSONArray("permissions").put("player.skip");
        assertFalse(InstalledDraftSession.eligible(AddonPackage.parse(write.toString())));
        JSONObject notify=raw();notify.getJSONArray("permissions").put("notifications.show");
        assertFalse(InstalledDraftSession.eligible(AddonPackage.parse(notify.toString())));
    }
    @Test public void temporaryValuesAndGenerationNeverModifyInstalledStorage()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        AddonStore store=new AddonStore(context);AddonPackage installed=AddonPackage.parse(raw().toString());
        store.remove(installed.id);store.setSafeMode(false);
        store.install(installed,"https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addon.json");
        store.setEnabled(installed.id,true);
        AddonStore.Entry e=store.list().stream().filter(x->x.addon.id.equals(installed.id)).findFirst().get();
        InstalledDraftSession.State state=new InstalledDraftSession.State(e,installed,1000);
        assertTrue(state.matches(e,999));assertFalse(state.matches(e,1000));
        InstalledDraftSession.Run first=state.capture();
        assertTrue(first.storage.length()==0);
        ScriptResult value=ScriptResult.parse(installed,"{\"toast\":\"\",\"log\":\"\",\"storage\":{\"count\":\"2\"},\"skip\":false,\"play\":\"\",\"volume\":null}");
        assertTrue(state.record(first,value));assertEquals("2",state.values().getString("count"));
        assertTrue(store.pageValues(e).length()==0);
        assertTrue(state.replace(AddonPackage.parse(raw().put("script","void 1;").toString())));
        assertFalse(state.record(first,value));
        InstalledDraftSession.Run next=state.capture();assertEquals("2",next.storage.getString("count"));
        assertFalse(state.replace(AddonPackage.parse(raw().put("version",2).toString())));
        state.close();assertNull(state.capture());assertNull(state.values());assertFalse(state.record(next,value));
        assertTrue(store.pageValues(e).length()==0);
        store.remove(installed.id);
    }
}

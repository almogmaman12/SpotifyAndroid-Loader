package app.spicetify.extension.spotify.addons;

import android.content.Context;
import org.robolectric.RuntimeEnvironment;
import org.json.JSONObject;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class AutomaticUpdateTest {
    private static final String SOURCE="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
    private AddonPackage pkg(int version,boolean extra)throws Exception{
        JSONObject p=new JSONObject("{\"api\":2,\"runtime\":\"javascript-v2\",\"id\":\"test\",\"name\":\"Test\",\"script\":\"void 0;\"}");
        JSONArray permissions=new JSONArray().put("player.read");
        if(extra)permissions.put("logs.write");
        return AddonPackage.parse(p.put("version",version).put("permissions",permissions).toString());
    }
    @Test public void onlyExplicitSignedSamePermissionUpdates()throws Exception{
        Context context=RuntimeEnvironment.getApplication();
        context.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        AddonStore store=new AddonStore(context);
        store.installVerified(null,pkg(1,false),SOURCE,"fingerprint");
        store.setEnabled("test",true);
        AddonStore.Entry old=store.list().get(0);
        assertFalse(AddonStore.eligible(old,pkg(2,false),SOURCE,"fingerprint"));
        store.setAutoUpdate(old,true);old=store.list().get(0);
        assertTrue(AddonStore.eligible(old,pkg(2,false),SOURCE,"fingerprint"));
        assertFalse(AddonStore.eligible(old,pkg(2,true),SOURCE,"fingerprint"));
        assertFalse(AddonStore.eligible(old,pkg(2,false),SOURCE,"different"));
        assertFalse(AddonStore.eligible(old,pkg(2,false),SOURCE.replace("addon.json","other.json"),"fingerprint"));
        store.installAutomatic(old,pkg(2,false),SOURCE,"fingerprint");
        AddonStore.Entry updated=store.list().get(0);
        assertTrue(updated.enabled);
        assertTrue(updated.canRollback);
        store.failIfCurrent(updated,"test failure");
        AddonStore.Entry restored=store.list().get(0);
        assertEquals(1,restored.addon.version);
        assertFalse(restored.enabled);
        assertFalse(restored.autoUpdate);
    }
}

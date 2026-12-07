package app.spicetify.extension.spotify.addons;
import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class BackupRecoveryTest {
    @Test public void restoreReplacesCurrentStateAndDisablesEverything()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        AddonStore s=new AddonStore(c);
        String source="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
        AddonPackage a=AddonPackage.parse("{\"api\":1,\"runtime\":\"rules-v1\",\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"permissions\":[\"player.read\",\"notifications.show\"],\"rule\":{\"event\":\"trackChanged\",\"action\":\"toast\",\"message\":\"Hello\"}}");
        s.install(a,source);s.setEnabled("test",true);
        AddonStore.Entry before=s.list().get(0);s.backup();assertTrue(s.hasBackup());
        s.remove("test");assertTrue(s.list().isEmpty());
        s.restoreBackup();assertTrue(s.safeMode());assertFalse(s.list().get(0).enabled);assertFalse(s.isCurrent(before));
        s.deleteBackup();assertFalse(s.hasBackup());
    }
    @Test public void disableAllInvalidatesApprovalsAndCorruptRestoreIsAtomic()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs=c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
        AddonStore s=new AddonStore(c);
        String source="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
        AddonPackage a=AddonPackage.parse("{\"api\":1,\"runtime\":\"rules-v1\",\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"permissions\":[\"player.read\",\"notifications.show\"],\"rule\":{\"event\":\"trackChanged\",\"action\":\"toast\",\"message\":\"Hello\"}}");
        s.install(a,source);s.setEnabled("test",true);
        AddonStore.Entry before=s.list().get(0);
        s.disableAll();assertTrue(s.safeMode());assertFalse(s.list().get(0).enabled);
        s.setSafeMode(false);assertFalse(s.isCurrent(before));assertFalse(s.list().get(0).enabled);
        s.backup();
        org.json.JSONObject snapshot=new org.json.JSONObject(prefs.getString("manualBackupV1",""));
        snapshot.getJSONObject("entries").getJSONObject("test").put("previous","bad");
        prefs.edit().putString("manualBackupV1",snapshot.toString()).commit();
        try{s.restoreBackup();fail("corrupt snapshot accepted");}catch(org.json.JSONException expected){}
        assertFalse(s.safeMode());assertEquals(1,s.list().size());assertFalse(s.list().get(0).enabled);
    }
}

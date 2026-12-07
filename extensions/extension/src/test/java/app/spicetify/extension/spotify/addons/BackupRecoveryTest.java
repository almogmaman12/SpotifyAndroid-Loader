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
    @Test public void restoreRecoversSeparateSettingsAndStorageWithoutReauthorizingWork()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        AddonStore s=new AddonStore(c);
        String source="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
        String manifest="{\"api\":3,\"runtime\":\"javascript-v3\",\"id\":\"audit\",\"name\":\"Audit\",\"version\":1,"
            +"\"permissions\":[\"player.read\",\"storage.local\"],\"settings\":[{\"key\":\"marker\",\"label\":\"Marker\",\"type\":\"text\",\"default\":\"default\"}],"
            +"\"script\":\"Spotify.Events.on('trackChanged',()=>{});\"}";
        AddonPackage pkg=AddonPackage.parse(manifest);
        s.install(pkg,source);
        s.setEnabled("audit",true);
        s.setSetting(s.list().get(0),"marker","saved-setting");
        ScriptResult backupStorage=ScriptResult.parse(pkg,"{\"toast\":\"\",\"log\":\"\",\"skip\":false,\"storage\":{\"marker\":\"saved-storage\"}}");
        assertTrue(s.record(s.list().get(0),backupStorage));
        s.backup();
        s.setSetting(s.list().get(0),"marker","new-setting");
        AddonStore.Entry stale=s.list().get(0);
        ScriptResult newStorage=ScriptResult.parse(pkg,"{\"toast\":\"\",\"log\":\"\",\"skip\":false,\"storage\":{\"marker\":\"new-storage\"}}");
        assertTrue(s.record(stale,newStorage));
        s.install(AddonPackage.parse(manifest.replace("\"audit\"","\"new-only\"")),source.replace("addon.json","new-only.json"));
        s.restoreBackup();
        AddonStore reopened=new AddonStore(c);
        assertTrue(reopened.safeMode());
        assertEquals(1,reopened.list().size());
        AddonStore.Entry restored=reopened.list().get(0);
        assertEquals("audit",restored.addon.id);
        assertFalse(restored.enabled);
        assertEquals("saved-setting",reopened.settings(restored).getString("marker"));
        assertEquals(0,reopened.storage(restored).length());
        assertFalse(reopened.record(stale,newStorage));
        reopened.setSafeMode(false);
        assertFalse(reopened.isCurrent(restored));
        reopened.setEnabled("audit",true);
        AddonStore.Entry activated=reopened.list().get(0);
        assertTrue(reopened.isCurrent(activated));
        assertEquals("saved-storage",reopened.storage(activated).getString("marker"));
        assertFalse(reopened.record(stale,newStorage));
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

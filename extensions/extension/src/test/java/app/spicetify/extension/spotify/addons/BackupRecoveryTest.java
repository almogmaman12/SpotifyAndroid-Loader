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

    @Test public void roundTripsMoreThanSixteenDistinctInstallations() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        context.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        AddonStore store=new AddonStore(context);
        String base="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/";
        String manifest="{\"api\":1,\"runtime\":\"rules-v1\",\"id\":\"@ID@\",\"name\":\"Test\",\"version\":1,"
                +"\"permissions\":[\"player.read\",\"notifications.show\"],\"rule\":{\"event\":\"trackChanged\","
                +"\"action\":\"toast\",\"message\":\"Hello\"}}";
        java.util.Set<String> expected=new java.util.HashSet<>();
        for (int i=0;i<20;i++) {
            String id="item-"+i;
            store.install(AddonPackage.parse(manifest.replace("@ID@",id)),base+id+".json");
            expected.add(id);
        }
        store.setEnabled("item-19",true);
        assertEquals(20,store.list().size());
        store.backup();
        store.remove("item-19");
        store.install(AddonPackage.parse(manifest.replace("@ID@","replacement")),base+"replacement.json");
        store.restoreBackup();
        AddonStore reopened=new AddonStore(context);
        assertTrue(reopened.safeMode());
        assertEquals(20,reopened.list().size());
        for (AddonStore.Entry entry:reopened.list()) {
            assertTrue(expected.remove(entry.addon.id));
            assertFalse(entry.enabled);
        }
        assertTrue(expected.isEmpty());
    }

    @Test public void roundTripsAndReviewsMoreThanSixteenDistinctInstallations() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        context.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        AddonStore store=new AddonStore(context);
        java.util.Map<String,AddonPackage> packages=new java.util.HashMap<>();
        java.util.Map<String,String> sources=new java.util.HashMap<>();
        for (int i=0;i<20;i++) {
            String id="setup-"+i, source="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/"+id+".json";
            AddonPackage pkg=AddonPackage.parse("{\"api\":3,\"runtime\":\"javascript-v3\",\"id\":\""+id
                    +"\",\"name\":\"Test\",\"version\":1,\"permissions\":[\"player.read\"],\"script\":\"void 0;\","
                    +"\"settings\":[{\"key\":\"count\",\"label\":\"Count\",\"type\":\"number\","
                    +"\"default\":2,\"min\":1,\"max\":10}]}");
            store.install(pkg,source);
            packages.put(id,pkg);
            sources.put(id,source);
        }
        for (AddonStore.Entry entry:store.list())
            if (entry.addon.id.equals("setup-19")) store.setSetting(entry,"count",7);
        String raw=SetupTransfer.export(store,true);
        assertFalse(raw.contains("void 0;"));
        java.util.List<SetupTransfer.Item> items=SetupTransfer.parse(raw);
        assertEquals(20,items.size());
        assertThrows(org.json.JSONException.class,()->SetupTransfer.parse(raw+" ".repeat(SetupTransfer.MAX_BYTES)));
        org.json.JSONObject duplicate=new org.json.JSONObject(raw);
        duplicate.getJSONArray("addons").put(duplicate.getJSONArray("addons").getJSONObject(19));
        assertThrows(org.json.JSONException.class,()->SetupTransfer.parse(duplicate.toString()));
        for (String id:packages.keySet()) store.remove(id);
        for (SetupTransfer.Item item:items)
            store.installSetupReviewed(item,packages.get(item.id),sources.get(item.id));
        assertEquals(20,store.list().size());
        for (AddonStore.Entry entry:store.list()) {
            assertFalse(entry.enabled);
            assertEquals(entry.addon.id.equals("setup-19")?7:2,store.settings(entry).getInt("count"));
        }
    }
}

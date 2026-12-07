package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class DraftComparisonTest {
    private AddonPackage pkg(String id,int version,String permission,String script)throws Exception{
        JSONArray scopes=new JSONArray().put("player.read");if(permission!=null)scopes.put(permission);
        return AddonPackage.parse(new JSONObject().put("api",2).put("runtime","javascript-v2").put("id",id).put("name","Test").put("version",version).put("permissions",scopes).put("script",script).toString());
    }
    @Test public void reportShowsChangesWithoutExecutingSource()throws Exception{
        AddonPackage a=pkg("test",1,"storage.local","void 0;"),b=pkg("test",2,"logs.write","throw Error('never execute');");
        String report=DraftComparison.describe(a,b);
        assertTrue(report.contains("Added permissions: logs.write"));
        assertTrue(report.contains("Removed permissions: storage.local"));
        assertTrue(report.contains("Version: Newer"));
        assertTrue(report.contains("Changed manifest sections: version, script"));
        assertFalse(report.contains("never execute"));
        assertTrue(DraftComparison.describe(a,a).contains("Changed manifest sections: None"));
        assertThrows(IllegalArgumentException.class,()->DraftComparison.describe(a,pkg("other",2,null,"void 0;")));
    }
}

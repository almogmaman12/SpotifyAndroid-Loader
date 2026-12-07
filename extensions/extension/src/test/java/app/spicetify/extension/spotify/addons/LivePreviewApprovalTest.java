package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class LivePreviewApprovalTest{
    private JSONObject pkg()throws Exception{return new JSONObject().put("api",2).put("runtime","javascript-v2").put("id","preview").put("name","Preview").put("version",1).put("permissions",new JSONArray().put("player.read").put("storage.local")).put("script","void 0;");}
    @Test public void onlyScriptChangesAndActiveApprovalAreAccepted()throws Exception{
        JSONObject raw=pkg();LivePreviewApproval approval=new LivePreviewApproval(AddonPackage.parse(raw.toString()),"trackChanged");
        assertTrue(approval.allows(AddonPackage.parse(raw.put("script","Spotify.Storage.set('a','b');").toString())));
        assertFalse(approval.allows(AddonPackage.parse(pkg().put("version",2).toString())));
        assertFalse(approval.allows(AddonPackage.parse(pkg().put("name","Other").toString())));
        assertFalse(approval.allows(AddonPackage.parse(pkg().put("permissions",new JSONArray().put("player.read").put("logs.write")).toString())));
        assertThrows(JSONException.class,()->new LivePreviewApproval(AddonPackage.parse(pkg().toString()),"timer"));
        approval.cancel();assertFalse(approval.active());assertFalse(approval.allows(AddonPackage.parse(pkg().toString())));
    }
}

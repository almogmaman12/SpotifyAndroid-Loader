package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class NativePageReadTest{
    private JSONObject pkg()throws Exception{
        return new JSONObject().put("api",18).put("runtime","javascript-v18").put("id","page-test").put("name","Page Test").put("version",1).put("script","void 0;")
            .put("permissions",new JSONArray().put("player.read").put("ui.pages").put("playlist.read").put("native.pages.read"))
            .put("settings",new JSONArray().put(new JSONObject().put("key","offset").put("type","number").put("label","Offset").put("min",0).put("max",10000).put("default",512)))
            .put("pages",new JSONArray().put(new JSONObject().put("title","Read").put("rows",new JSONArray().put(new JSONObject().put("type","action").put("key","sample").put("label","Read")))))
            .put("pageReads",new JSONArray().put(new JSONObject().put("action","sample").put("source","playlist").put("offsetKey","offset").put("limit",64)));
    }
    @Test public void accountReadsDoNotRequireCurrentPlaylist()throws Exception{
        assertTrue(NativePageRead.forAction(AddonPackage.parse(pkg().toString()),"sample").usesCurrentPlaylist());
        String[] sources={"library","likedSongs"};
        String[] scopes={"library.read","library.tracks"};
        for(int i=0;i<sources.length;i++){
            JSONObject account=pkg();
            account.getJSONArray("permissions").put(scopes[i]);
            account.getJSONArray("pageReads").getJSONObject(0).put("source",sources[i]);
            assertFalse(NativePageRead.forAction(AddonPackage.parse(account.toString()),"sample").usesCurrentPlaylist());
        }
    }

    @Test public void declaredSourceAndIntegerSettingRequired()throws Exception{
        AddonPackage p=AddonPackage.parse(pkg().toString());
        NativePageRead read=NativePageRead.forAction(p,"sample");
        assertNotNull(read);assertNull(NativePageRead.forAction(p,"other"));
        assertEquals(512,read.offset(PreviewFixture.settings(p)));
        assertThrows(JSONException.class,()->read.offset(new JSONObject().put("offset","512")));
        assertThrows(JSONException.class,()->read.offset(new JSONObject().put("offset",-1)));
        assertThrows(JSONException.class,()->read.offset(new JSONObject().put("offset",100001)));
        JSONObject bad=pkg();bad.getJSONArray("pageReads").getJSONObject(0).put("source","library");
        assertThrows(JSONException.class,()->AddonPackage.parse(bad.toString()));
        JSONObject invalid=pkg();invalid.getJSONArray("pageReads").getJSONObject(0).put("limit",65);
        assertThrows(JSONException.class,()->AddonPackage.parse(invalid.toString()));
        JSONObject missing=pkg();missing.getJSONArray("pageReads").getJSONObject(0).put("offsetKey","missing");
        assertThrows(JSONException.class,()->AddonPackage.parse(missing.toString()));
        assertEquals(512,PreviewFixture.input(p,"pageAction:sample").getJSONObject("nativeListPage").getInt("offset"));
        assertFalse(PreviewFixture.input(p,"trackChanged").has("nativeListPage"));
    }
}

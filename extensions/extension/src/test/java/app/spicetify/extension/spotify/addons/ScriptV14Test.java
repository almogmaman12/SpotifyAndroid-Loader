package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class ScriptV14Test {
    private AddonPackage pkg(int api,boolean page,String scope)throws Exception{
        JSONArray scopes=new JSONArray().put("player.read");if(page)scopes.put("ui.pages");if(scope!=null)scopes.put(scope);
        return AddonPackage.parse(new JSONObject().put("api",api).put("runtime","javascript-v"+api).put("id","test").put("name","Test").put("version",1).put("script","void 0;").put("permissions",scopes).toString());
    }
    private String result(String command)throws Exception{
        return new JSONObject().put("toast","").put("log","").put("storage",new JSONObject()).put("skip",false).put("play","").put("volume",JSONObject.NULL).put("transport",command).toString();
    }
    @Test public void newWritesRequireApiAndSpecificScope()throws Exception{
        String add="queueAdd:spotify:track:"+"a".repeat(22);
        assertEquals("shuffle:false",ScriptResult.parse(pkg(14,true,"native.options.write"),result("shuffle:false")).transport);
        assertEquals(add,ScriptResult.parse(pkg(14,true,"native.queue.add"),result(add)).transport);
        assertThrows(JSONException.class,()->pkg(13,true,"native.options.write"));
        assertThrows(JSONException.class,()->pkg(14,false,"native.queue.add"));
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(14,true,"native.options.write"),result(add)));
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(14,true,"player.transport"),result("shuffle:false")));
        assertThrows(JSONException.class,()->ScriptResult.parse(pkg(14,true,"native.queue.add"),result("queueAdd:spotify:album:"+"a".repeat(22))));
    }
}

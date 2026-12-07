package app.spicetify.extension.spotify.addons;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class DynamicPageTest {
    private String pkg(int api,boolean ui,boolean storage,int max)throws Exception{
        JSONObject obj=new JSONObject().put("api",api).put("runtime","javascript-v"+api).put("id","test").put("name","Test").put("version",1).put("script","void 0;");
        JSONArray scopes=new JSONArray().put("player.read");if(ui)scopes.put("ui.pages");if(storage)scopes.put("storage.local");
        JSONObject progress=new JSONObject().put("type","progress").put("label","Count").put("key","count").put("max",max);
        return obj.put("permissions",scopes).put("pages",new JSONArray().put(new JSONObject().put("title","Stats").put("rows",new JSONArray().put(progress)))).toString();
    }
    @Test public void validatePageBindings()throws Exception{
        AddonPackage p=AddonPackage.parse(pkg(7,true,true,10));
        assertEquals(10,p.pages.get(0).rows.get(0).max);
        assertThrows(JSONException.class,()->AddonPackage.parse(pkg(7,false,true,10)));
        assertThrows(JSONException.class,()->AddonPackage.parse(pkg(7,true,false,10)));
        assertThrows(JSONException.class,()->AddonPackage.parse(pkg(6,true,true,10)));
        assertThrows(JSONException.class,()->AddonPackage.parse(pkg(7,true,true,0)));
    }
}

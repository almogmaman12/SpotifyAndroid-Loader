package app.spicetify.extension.spotify.addons;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class CatalogV3Test{
    private String catalog(String path,String commit,int api)throws Exception{
        String hash="a".repeat(64);
        JSONObject row=new JSONObject().put("id","test").put("name","Test").put("description","Example").put("version",2).put("path","addons/test/addon.json").put("sha256",hash).put("category","Tools").put("developer","Dev").put("changelog","New").put("compatibility",new JSONObject().put("api",api).put("minAndroid",26).put("spotifyVersions",new JSONArray().put("9.2.4.2644"))).put("media",new JSONArray().put(new JSONObject().put("kind","icon").put("path",path).put("sha256",hash).put("alt","Icon"))).put("history",new JSONArray().put(new JSONObject().put("version",1).put("commit",commit).put("sha256",hash).put("changelog","Initial")));
        return new JSONObject().put("schema",3).put("name","Test").put("addons",new JSONArray().put(row)).toString();
    }
    @Test public void immutableMediaHistoryAndCompatibility()throws Exception{
        String sha="b".repeat(40),source=AddonCatalogTest.URL;
        AddonCatalog.Item item=AddonCatalog.parse(source,catalog("images/test.png",sha,7)).items.get(0);
        assertEquals(source.replace("catalog.json","images/test.png"),item.media.get(0).url);
        assertTrue(item.history.get(0).url.contains("/"+sha+"/addons/test/addon.json"));
        assertNull(item.compatibility.problem(35,"9.2.4.2644"));
        assertNotNull(item.compatibility.problem(25,"9.2.4.2644"));
        assertNotNull(item.compatibility.problem(35,"9.2.5.1"));
        assertNotNull(AddonCatalog.parse(source,catalog("images/test.png",sha,99)).items.get(0).compatibility.problem(35,"9.2.4.2644"));
        assertThrows(IllegalArgumentException.class,()->AddonCatalog.parse(source,catalog("../test.png",sha,7)));
        assertThrows(IllegalArgumentException.class,()->AddonCatalog.parse(source,catalog("https://evil.test/icon.png",sha,7)));
        assertThrows(IllegalArgumentException.class,()->AddonCatalog.parse(source,catalog("images/test.svg",sha,7)));
        assertThrows(IllegalArgumentException.class,()->AddonCatalog.parse(source,catalog("images/test.png","main",7)));
    }
}

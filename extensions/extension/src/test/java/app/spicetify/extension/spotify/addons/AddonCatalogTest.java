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
@Config(sdk = 35, manifest = Config.NONE)
public class AddonCatalogTest {
    static final String URL="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/catalog.json";
    static final String PACKAGE="{\"api\":1,\"runtime\":\"rules-v1\",\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"permissions\":[\"player.read\",\"notifications.show\"],\"rule\":{\"event\":\"trackChanged\",\"action\":\"toast\",\"message\":\"Hello\"}}";
    String catalog(String path,String hash) throws Exception {
        return new JSONObject().put("schema",1).put("name","Test catalog")
            .put("addons",new JSONArray().put(new JSONObject().put("id","test").put("name","Test").put("version",1)
            .put("description","Example").put("path",path).put("sha256",hash))).toString();
    }
    @Test public void verifiesExactPackage() throws Exception {
        AddonCatalog.Item item=AddonCatalog.parse(URL,catalog("examples/test/addon.json",AddonSource.fingerprint(PACKAGE))).items.get(0);
        assertEquals(URL.replace("catalog.json","examples/test/addon.json"),item.url);
        assertEquals("test",item.verify(PACKAGE).id);
        assertThrows(JSONException.class,()->item.verify(PACKAGE.replace("Hello","Tampered")));
    }
    @Test public void rejectsCrossRepositoryAndTraversal() throws Exception {
        assertThrows(IllegalArgumentException.class,()->AddonCatalog.parse(URL,catalog("../addon.json",AddonSource.fingerprint(PACKAGE))));
        assertThrows(IllegalArgumentException.class,()->AddonCatalog.parse(URL,catalog("https://example.com/addon.json",AddonSource.fingerprint(PACKAGE))));
        assertThrows(JSONException.class,()->AddonCatalog.parse(URL,catalog("addon.json","bad")));
    }
}

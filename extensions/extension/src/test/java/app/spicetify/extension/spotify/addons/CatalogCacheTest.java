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
public class CatalogCacheTest{
    @Test public void boundedCacheUsesExactRepositoryAndPath()throws Exception{
        Context c=RuntimeEnvironment.getApplication();CatalogCache cache=new CatalogCache(c);cache.clear();
        String source="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/catalog.json";
        String pinned=source.replace("a".repeat(40),"b".repeat(40));
        String raw="{\"schema\":3,\"name\":\"Example\",\"addons\":[]}";
        cache.save(source,pinned,raw);
        assertEquals("Example",new CatalogCache(c).get(source).catalog.name);
        assertNull(cache.get(source.replace("catalog.json","other.json")));
        assertThrows(org.json.JSONException.class,()->cache.save(source,pinned.replace("/owner/repo/","/other/repo/"),raw));
        for(int i=0;i<12;i++)cache.save(source.replace("catalog.json","catalog"+i+".json"),pinned.replace("catalog.json","catalog"+i+".json"),raw);
        assertTrue(c.getSharedPreferences("spotify_android_catalog_cache_v1",Context.MODE_PRIVATE).getAll().size()<=9);
        cache.clear();assertNull(cache.get(source));
    }
}

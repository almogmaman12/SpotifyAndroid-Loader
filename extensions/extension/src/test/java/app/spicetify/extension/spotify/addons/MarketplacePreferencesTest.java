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
public class MarketplacePreferencesTest{
    @Test public void favoritesPersistAcrossVersionsButNotSourceConflicts(){
        Context c=RuntimeEnvironment.getApplication();
        MarketplacePreferences p=new MarketplacePreferences(c);p.clear();
        String source="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addons/test/addon.json";
        p.setFavorite(source,"test",true);
        MarketplacePreferences fresh=new MarketplacePreferences(c);
        assertTrue(fresh.favorite(source.replace("a".repeat(40),"b".repeat(40)),"test"));
        assertFalse(fresh.favorite(source.replace("/owner/repo/","/another/repo/"),"test"));
        assertFalse(fresh.favorite(source.replace("/test/","/other/"),"test"));
        assertFalse(fresh.favorite(source,"other"));
        fresh.setFavorite(source,"test",false);assertFalse(p.favorite(source,"test"));
        p.setFavorite(source,"test",true);fresh.clear();assertFalse(p.favorite(source,"test"));
    }
    @Test public void recentHistoryIsBoundedOrderedAndIndependentOfFavorites(){
        Context c=RuntimeEnvironment.getApplication();
        MarketplacePreferences p=new MarketplacePreferences(c);p.clear();p.clearRecent();
        String source="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addons/test/addon.json";
        p.setFavorite(source,"favorite",true);
        for(int i=0;i<41;i++)p.viewed(source,"item"+i);
        MarketplacePreferences fresh=new MarketplacePreferences(c);
        assertEquals(-1,fresh.recentRank(source,"item0"));
        assertEquals(0,fresh.recentRank(source,"item40"));
        assertEquals(39,fresh.recentRank(source,"item1"));
        String updated=source.replace("a".repeat(40),"b".repeat(40));
        fresh.viewed(updated,"item1");
        assertEquals(0,p.recentRank(source,"item1"));
        assertEquals(1,p.recentRank(source,"item40"));
        assertEquals(-1,p.recentRank(source.replace("/owner/repo/","/other/repo/"),"item1"));
        p.clear();assertEquals(0,fresh.recentRank(source,"item1"));
        p.setFavorite(source,"favorite",true);fresh.clearRecent();
        assertEquals(-1,p.recentRank(source,"item1"));assertTrue(fresh.favorite(source,"favorite"));
        p.clear();
    }
}

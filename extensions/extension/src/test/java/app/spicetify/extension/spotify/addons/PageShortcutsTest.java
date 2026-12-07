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
public class PageShortcutsTest{
    @Test public void pinsSurviveVersionChangesAndRemainSourceScoped(){
        Context c=RuntimeEnvironment.getApplication();
        PageShortcuts pins=new PageShortcuts(c);pins.clear();
        String source="https://raw.githubusercontent.com/owner/repo/"+"a".repeat(40)+"/addon.json";
        pins.setPinned(source,"test","Stats",true);
        PageShortcuts fresh=new PageShortcuts(c);
        assertTrue(fresh.pinned(source.replace("a".repeat(40),"b".repeat(40)),"test","Stats"));
        assertFalse(fresh.pinned(source.replace("/owner/","/other/"),"test","Stats"));
        assertFalse(fresh.pinned(source.replace("addon.json","other.json"),"test","Stats"));
        assertFalse(fresh.pinned(source,"other","Stats"));
        assertFalse(fresh.pinned(source,"test","Other page"));
        fresh.setPinned(source,"test","Stats",false);assertFalse(pins.pinned(source,"test","Stats"));
        for(int i=0;i<48;i++)pins.setPinned(source,"test","Page "+i,true);
        assertThrows(IllegalStateException.class,()->pins.setPinned(source,"test","Overflow",true));
        pins.clear();assertFalse(fresh.pinned(source,"test","Page 1"));
    }
}

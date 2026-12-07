package app.spicetify.extension.spotify.extensions;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class LibraryScanTest {
    private static Esperanto.Library page(int start,int count,int total){
        Esperanto.Library p=new Esperanto.Library();p.rows=count;p.total=total;p.remaining=total-start-count;
        for(int i=start;i<start+count;i++){Esperanto.LibrarySource s=new Esperanto.LibrarySource();
            s.uri="spotify:artist:"+String.format(java.util.Locale.ROOT,"%022d",i);s.artist=true;p.sources.add(s);}
        return p;
    }
    @Test public void pagesCountRawRowsAndExposeArtists()throws Exception{
        LibraryScan scan=new LibraryScan();assertTrue(scan.accept(page(0,64,80)));assertEquals(64,scan.offset());
        assertFalse(scan.accept(page(64,16,80)));JSONObject snapshot=scan.snapshot();
        assertEquals(80,snapshot.getJSONArray("items").length());assertTrue(snapshot.getBoolean("complete"));
        assertEquals("artist",snapshot.getJSONArray("items").getJSONObject(0).getString("kind"));
    }
    @Test public void capAndChangingTotalDoNotClaimCompleteness()throws Exception{
        LibraryScan scan=new LibraryScan();for(int i=0;i<256;i+=64)scan.accept(page(i,64,300));
        assertFalse(scan.snapshot().getBoolean("complete"));assertEquals(256,scan.offset());
        LibraryScan changed=new LibraryScan();changed.accept(page(0,64,100));changed.accept(page(64,36,101));
        assertFalse(changed.snapshot().getBoolean("complete"));
    }
}

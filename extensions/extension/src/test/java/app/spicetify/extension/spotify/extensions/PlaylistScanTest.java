package app.spicetify.extension.spotify.extensions;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class PlaylistScanTest {
    private static String uri(int i){return "spotify:track:"+String.format(java.util.Locale.ROOT,"%022d",i);}
    private static Esperanto.PlaylistPage page(int start,int count,int total){
        Esperanto.PlaylistPage p=new Esperanto.PlaylistPage();p.length=total;
        for(int i=start;i<start+count;i++)p.uris.add(uri(i));return p;
    }
    @Test public void positionBeyondFirstPageAndNeighbors()throws Exception{
        PlaylistScan scan=new PlaylistScan("spotify:playlist:0000000000000000000000");
        assertTrue(scan.accept(page(0,64,100)));assertFalse(scan.accept(page(64,36,100)));
        JSONObject p=scan.snapshot(uri(80));assertEquals(81,p.getInt("position"));
        assertEquals(uri(79),p.getString("previous"));assertEquals(uri(81),p.getString("next"));
        assertEquals(100,p.getInt("total"));assertTrue(p.getBoolean("complete"));
    }
    @Test public void duplicatesAndIncompleteScansNeverClaimPosition()throws Exception{
        PlaylistScan scan=new PlaylistScan("p");Esperanto.PlaylistPage p=page(0,3,3);p.uris.set(2,uri(0));scan.accept(p);
        assertTrue(scan.snapshot(uri(0)).isNull("position"));assertEquals("ambiguous",scan.snapshot(uri(0)).getString("positionStatus"));
        PlaylistScan partial=new PlaylistScan("p");partial.accept(page(0,64,1000));
        assertTrue(partial.snapshot(uri(0)).isNull("position"));
        assertEquals("incomplete",partial.snapshot(uri(0)).getString("positionStatus"));
    }
}

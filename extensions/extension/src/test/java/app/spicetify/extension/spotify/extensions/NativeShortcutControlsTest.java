package app.spicetify.extension.spotify.extensions;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class NativeShortcutControlsTest{
    @Test public void nativeTileNeverReplacesExistingRows(){
        List<Object> rows=new ArrayList<>();Object existing=new Object();rows.add(existing);
        assertSame(rows,NativeShortcutControls.appendTile(false,true,rows));
        assertSame(rows,NativeShortcutControls.appendTile(true,false,rows));
        List<Object> next=NativeShortcutControls.appendTile(true,true,rows);
        assertEquals(2,next.size());assertSame(existing,next.get(0));assertEquals(1,rows.size());
        String[] tile=(String[])next.get(1);assertEquals("spicetify:addon-dashboard",tile[0]);assertEquals("Add-on dashboard",tile[1]);assertEquals("",tile[2]);
        assertEquals(8,NativeShortcutControls.appendTile(true,true,new ArrayList<>(Collections.nCopies(8,existing))).size());
        assertEquals(8,NativeShortcutControls.appendTile(true,true,new ArrayList<>(Collections.nCopies(7,existing))).size());
        assertNull(NativeShortcutControls.appendTile(true,true,null));
        List<Object> empty=Collections.emptyList();assertSame(empty,NativeShortcutControls.appendTile(true,true,empty));
        assertTrue(NativeShortcutControls.homeTap(tile[0]));assertFalse(NativeShortcutControls.homeTap("spotify:playlist:test"));
    }
    @Test public void playerButtonRequiresSpareSpace(){
        assertTrue(NativeShortcutControls.fits(300,252,48));assertFalse(NativeShortcutControls.fits(300,253,48));
        assertFalse(NativeShortcutControls.fits(0,0,48));assertFalse(NativeShortcutControls.fits(300,-1,48));
        assertFalse(NativeShortcutControls.fits(Integer.MAX_VALUE,Integer.MAX_VALUE,48));
    }
}

package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class NativeLyricsTest{
    @Test public void currentLineRequiresStrictOrderedKnownStarts(){
        long[] starts={1000,2000,5000};
        assertEquals(-1,NativeLyrics.currentIndex(starts,999));
        assertEquals(0,NativeLyrics.currentIndex(starts,1000));
        assertEquals(1,NativeLyrics.currentIndex(starts,4999));
        assertEquals(2,NativeLyrics.currentIndex(starts,5000));
        assertEquals(-1,NativeLyrics.currentIndex(new long[]{0,0},100));
        assertEquals(-1,NativeLyrics.currentIndex(new long[]{10,5},100));
        assertEquals(-1,NativeLyrics.currentIndex(new long[]{-1,4},100));
        assertEquals(-1,NativeLyrics.currentIndex(new long[257],100));
    }
}

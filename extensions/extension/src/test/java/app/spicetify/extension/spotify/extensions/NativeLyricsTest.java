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
        assertEquals(-1,NativeLyrics.currentIndex(null,100));
        assertEquals(-1,NativeLyrics.currentIndex(new long[0],100));
        assertEquals(-1,NativeLyrics.currentIndex(starts,-1));
        assertEquals(-1,NativeLyrics.currentIndex(starts,1000000000L));
        assertEquals(-1,NativeLyrics.currentIndex(new long[]{0,1000000000L},0));
        assertEquals(0,NativeLyrics.currentIndex(new long[]{0},0));
        assertEquals(255,NativeLyrics.currentIndex(java.util.stream.LongStream.range(0,256).toArray(),999999999L));
    }
}

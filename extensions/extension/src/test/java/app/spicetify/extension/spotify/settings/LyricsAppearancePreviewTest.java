package app.spicetify.extension.spotify.settings;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class LyricsAppearancePreviewTest {
    @Test public void usesExactBoundariesAndDoesNotHoldTheFinalLineOpen() {
        assertEquals(-1, LyricsAppearancePreview.lineAt(-1));
        assertEquals(0, LyricsAppearancePreview.lineAt(0));
        assertEquals(0, LyricsAppearancePreview.lineAt(1699));
        assertEquals(1, LyricsAppearancePreview.lineAt(1700));
        assertEquals(1, LyricsAppearancePreview.lineAt(3649));
        assertEquals(2, LyricsAppearancePreview.lineAt(3650));
        assertEquals(2, LyricsAppearancePreview.lineAt(5699));
        assertEquals(-1, LyricsAppearancePreview.lineAt(5700));
        assertEquals(-1, LyricsAppearancePreview.lineAt(Long.MAX_VALUE));
    }
}

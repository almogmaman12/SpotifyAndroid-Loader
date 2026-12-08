package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Bounded declarations for host-owned opt-in UI surfaces, not executable UI. */
public final class UiSlotContribution {
    public static final String NOW_PLAYING_LYRICS = "nowPlaying.lyrics";
    public static final String INLINE_LYRICS = "nowPlaying.lyrics.inline";
    public static final String FULLSCREEN_LYRICS = "nowPlaying.lyrics.fullscreen";
    public final String slot, title, appearance;
    public final int transitionMs;
    public final boolean styleOnly;

    private UiSlotContribution(String slot, String title, String appearance, int transitionMs, boolean styleOnly) {
        this.slot = slot;
        this.title = title;
        this.appearance = appearance;
        this.transitionMs = transitionMs;
        this.styleOnly = styleOnly;
    }

    static List<UiSlotContribution> parse(JSONArray entries, Set<String> scopes) throws JSONException {
        if (entries.length() < 1 || entries.length() > 2) throw new JSONException("Declare one or two distinct slots");
        List<UiSlotContribution> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.getJSONObject(i);
            boolean styleOnly = entry.has("mode");
            if (entry.length() != (styleOnly ? 5 : 4)
                    || (styleOnly && !"style".equals(entry.get("mode"))))
                throw new JSONException("Invalid slot contribution fields");
            Object slot = entry.get("slot"), title = entry.get("title"), appearance = entry.get("appearance");
            Object transition = entry.get("transitionMs");
            String canonical = NOW_PLAYING_LYRICS.equals(slot) ? FULLSCREEN_LYRICS
                    : slot instanceof String ? (String) slot : "";
            if ((!INLINE_LYRICS.equals(canonical) && !FULLSCREEN_LYRICS.equals(canonical))
                    || !seen.add(canonical) || (!styleOnly && !scopes.contains("lyrics.read")))
                throw new JSONException("Unknown, duplicate or unauthorized slot");
            if (!(title instanceof String) || ((String) title).length() > 60 || ((String) title).matches("(?s)[\\s\\p{Z}]*|.*\\p{C}.*"))
                throw new JSONException("Invalid slot title");
            if (!"subtle".equals(appearance) && !"focus".equals(appearance))
                throw new JSONException("Invalid slot appearance");
            if (!(transition instanceof Integer) || (Integer) transition < 0 || (Integer) transition > 300)
                throw new JSONException("Invalid slot transition");
            result.add(new UiSlotContribution(canonical, (String) title, (String) appearance, (Integer) transition, styleOnly));
        }
        return result;
    }
}

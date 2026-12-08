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
    public final String slot, title, appearance;
    public final int transitionMs;

    private UiSlotContribution(String slot, String title, String appearance, int transitionMs) {
        this.slot = slot;
        this.title = title;
        this.appearance = appearance;
        this.transitionMs = transitionMs;
    }

    static List<UiSlotContribution> parse(JSONArray entries, Set<String> scopes) throws JSONException {
        if (entries.length() == 0) throw new JSONException("Slot contributions cannot be empty");
        List<UiSlotContribution> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.getJSONObject(i);
            if (entry.length() != 4) throw new JSONException("Invalid slot contribution fields");
            Object slot = entry.get("slot"), title = entry.get("title"), appearance = entry.get("appearance");
            Object transition = entry.get("transitionMs");
            if (!NOW_PLAYING_LYRICS.equals(slot) || !seen.add((String) slot) || !scopes.contains("lyrics.read"))
                throw new JSONException("Unknown, duplicate or unauthorized slot");
            if (!(title instanceof String) || ((String) title).length() > 60 || ((String) title).matches("(?s)[\\s\\p{Z}]*|.*\\p{C}.*"))
                throw new JSONException("Invalid slot title");
            if (!"subtle".equals(appearance) && !"focus".equals(appearance))
                throw new JSONException("Invalid slot appearance");
            if (!(transition instanceof Integer) || (Integer) transition < 0 || (Integer) transition > 300)
                throw new JSONException("Invalid slot transition");
            result.add(new UiSlotContribution((String) slot, (String) title, (String) appearance, (Integer) transition));
        }
        return result;
    }
}

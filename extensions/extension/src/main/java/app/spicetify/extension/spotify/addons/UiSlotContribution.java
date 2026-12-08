package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Host-owned UI recipes. They cannot execute platform code, select native views, or read their content. */
public final class UiSlotContribution {
    public static final String NOW_PLAYING_LYRICS = "nowPlaying.lyrics";
    public static final String INLINE_LYRICS = "nowPlaying.lyrics.inline";
    public static final String FULLSCREEN_LYRICS = "nowPlaying.lyrics.fullscreen";
    private static final Set<String> NATIVE_SLOTS = new HashSet<>(java.util.Arrays.asList(INLINE_LYRICS, FULLSCREEN_LYRICS));

    public enum Mode { TIMED, STYLE, INSERT, REPLACE }

    public final String slot, title, appearance;
    public final int transitionMs;
    public final Mode mode;
    public final boolean styleOnly;
    public final Layout layout;

    private UiSlotContribution(String slot, String title, String appearance, int transitionMs, Mode mode, Layout layout) {
        this.slot = slot;
        this.title = title;
        this.appearance = appearance;
        this.transitionMs = transitionMs;
        this.mode = mode;
        this.styleOnly = mode == Mode.STYLE;
        this.layout = layout;
    }

    public static final class Layout {
        public final String direction, font, foreground, background, body, animation, easing, scroll;
        public final int titleSp;
        public final Control control;
        public final Overlay overlay;
        public final Node tree;
        private final String presentationKey;

        private Layout(JSONObject row, String slot, Mode mode) throws JSONException {
            int expected = 6;
            for (String field : new String[]{"animation", "control", "easing", "scroll", "overlay", "tree"})
                if (row.has(field)) expected++;
            if (row.length() != expected) throw new JSONException("Invalid host layout fields");
            direction = option(row, "direction", new HashSet<>(java.util.Arrays.asList("stack", "row")));
            font = option(row, "font", new HashSet<>(java.util.Arrays.asList("sans", "serif", "mono")));
            foreground = color(row, "foreground");
            background = color(row, "background");
            body = checkedText(row.get("body"), 120);
            Object size = row.get("titleSp");
            if (!(size instanceof Integer) || (Integer) size < 14 || (Integer) size > 32)
                throw new JSONException("Invalid host layout title size");
            titleSp = (Integer) size;
            animation = row.has("animation")
                    ? option(row, "animation", new HashSet<>(java.util.Arrays.asList("none", "fade", "rise")))
                    : "rise";
            control = row.has("control") ? new Control(row.getJSONObject("control")) : null;
            easing = row.has("easing")
                    ? option(row, "easing", new HashSet<>(java.util.Arrays.asList("standard", "linear", "decelerate")))
                    : "standard";
            scroll = row.has("scroll") ? option(row, "scroll", new HashSet<>(java.util.Arrays.asList("none", "body"))) : "none";
            if ("body".equals(scroll) && (mode != Mode.REPLACE || !FULLSCREEN_LYRICS.equals(slot)))
                throw new JSONException("Body scrolling is fullscreen replacement only");
            overlay = row.has("overlay") ? new Overlay(row.getJSONObject("overlay")) : null;
            Set<String> leaves = new HashSet<>();
            tree = row.has("tree") ? new Node(row.getJSONObject("tree"), 1, new int[1], leaves) : null;
            if (tree != null && (!leaves.contains("title") || !leaves.contains("body")
                    || leaves.contains("control") != (control != null)))
                throw new JSONException("Missing or unexpected host UI layout leaf");
            StringBuilder key = new StringBuilder().append(easing).append('|').append(scroll).append('|');
            if (overlay != null) key.append(overlay.color.toUpperCase(java.util.Locale.ROOT)).append(':').append(overlay.opacity);
            key.append('|');
            if (tree != null) tree.appendKey(key);
            presentationKey = key.toString();
        }

        public String presentationKey() { return presentationKey; }

        private static String option(JSONObject row, String key, Set<String> options) throws JSONException {
            Object value = row.get(key);
            if (!(value instanceof String) || !options.contains(value)) throw new JSONException("Invalid layout " + key);
            return (String) value;
        }

        private static String color(JSONObject row, String key) throws JSONException {
            Object value = row.get(key);
            if (!(value instanceof String) || !((String) value).matches("#[0-9A-Fa-f]{6}"))
                throw new JSONException("Expected an opaque #RRGGBB layout color");
            return (String) value;
        }
    }

    public static final class Overlay {
        public final String color;
        public final int opacity;

        private Overlay(JSONObject row) throws JSONException {
            if (row.length() != 2) throw new JSONException("Invalid host UI layout overlay");
            color = Layout.color(row, "color");
            Object value = row.get("opacity");
            if (!(value instanceof Integer) || (Integer) value < 0 || (Integer) value > 30)
                throw new JSONException("Invalid host UI layout overlay opacity");
            opacity = (Integer) value;
        }
    }

    public static final class Node {
        public final String kind, align;
        public final int gap;
        public final List<Node> children;

        private Node(JSONObject row, int depth, int[] total, Set<String> leaves) throws JSONException {
            if (depth > 3 || ++total[0] > 12) throw new JSONException("Invalid host UI layout tree bounds");
            kind = Layout.option(row, "kind", new HashSet<>(java.util.Arrays.asList("row", "column", "title", "body", "control")));
            if ("row".equals(kind) || "column".equals(kind)) {
                if (row.length() != 4) throw new JSONException("Invalid host UI layout container");
                align = Layout.option(row, "align", new HashSet<>(java.util.Arrays.asList("start", "center", "end")));
                Object value = row.get("gap");
                if (!(value instanceof Integer) || !java.util.Arrays.asList(0, 4, 8, 12, 16).contains(value))
                    throw new JSONException("Invalid host UI layout gap");
                gap = (Integer) value;
                JSONArray items = row.getJSONArray("children");
                if (items.length() < 1 || items.length() > 4) throw new JSONException("Invalid host UI layout child count");
                List<Node> parsed = new ArrayList<>(items.length());
                for (int i = 0; i < items.length(); i++)
                    parsed.add(new Node(items.getJSONObject(i), depth + 1, total, leaves));
                children = java.util.Collections.unmodifiableList(parsed);
            } else {
                if (depth == 1 || row.length() != 1 || !leaves.add(kind))
                    throw new JSONException("Invalid or duplicate host UI layout leaf");
                align = null;
                gap = 0;
                children = java.util.Collections.emptyList();
            }
        }

        private void appendKey(StringBuilder key) {
            key.append(kind);
            if (children.isEmpty()) { key.append(';'); return; }
            key.append(':').append(align).append(':').append(gap).append('[');
            for (Node child : children) child.appendKey(key);
            key.append(']');
        }
    }

    public static final class Control {
        public final String label, activeLabel, activeBody, gesture;

        private Control(JSONObject row) throws JSONException {
            if (row.length() != 4) throw new JSONException("Invalid host layout control fields");
            label = checkedText(row.get("label"), 32);
            activeLabel = checkedText(row.get("activeLabel"), 32);
            activeBody = checkedText(row.get("activeBody"), 120);
            gesture = Layout.option(row, "gesture", new HashSet<>(java.util.Arrays.asList("tap", "longPress")));
        }
    }

    private static String checkedText(Object value, int max) throws JSONException {
        if (!(value instanceof String) || ((String) value).length() > max
                || ((String) value).matches("(?s)[\\s\\p{Z}]*|.*\\p{C}.*"))
            throw new JSONException("Invalid host UI text");
        return (String) value;
    }

    static List<UiSlotContribution> parse(JSONArray entries, Set<String> scopes) throws JSONException {
        if (entries.length() < 1 || entries.length() > NATIVE_SLOTS.size()) throw new JSONException("Invalid slot count");
        List<UiSlotContribution> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject row = entries.getJSONObject(i);
            Mode mode = Mode.TIMED;
            if (row.has("mode")) {
                Object raw = row.get("mode");
                if ("style".equals(raw)) mode = Mode.STYLE;
                else if ("insert".equals(raw)) mode = Mode.INSERT;
                else if ("replace".equals(raw)) mode = Mode.REPLACE;
                else throw new JSONException("Invalid host UI mode");
            }
            boolean hasLayout = mode == Mode.INSERT || mode == Mode.REPLACE;
            if (row.length() != (mode == Mode.TIMED ? 4 : hasLayout ? 6 : 5))
                throw new JSONException("Invalid slot contribution fields");
            Object slot = row.get("slot"), appearance = row.get("appearance"), transition = row.get("transitionMs");
            String canonical = NOW_PLAYING_LYRICS.equals(slot) ? FULLSCREEN_LYRICS
                    : slot instanceof String ? (String) slot : "";
            if (!NATIVE_SLOTS.contains(canonical) || !seen.add(canonical)
                    || (mode == Mode.TIMED && !scopes.contains("lyrics.read")))
                throw new JSONException("Unknown, duplicate or unauthorized slot");
            if (!"subtle".equals(appearance) && !"focus".equals(appearance))
                throw new JSONException("Invalid slot appearance");
            if (!(transition instanceof Integer) || (Integer) transition < 0 || (Integer) transition > 300)
                throw new JSONException("Invalid slot transition");
            result.add(new UiSlotContribution(canonical, checkedText(row.get("title"), 60), (String) appearance,
                    (Integer) transition, mode, hasLayout ? new Layout(row.getJSONObject("layout"), canonical, mode) : null));
        }
        return result;
    }
}

package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.HashSet;
import java.util.Set;

/** Versioned rule and JavaScript package formats with identical narrow permissions. */
public final class AddonPackage {
    public static final int API = 1;
    public static final int MAX_BYTES = 32768;
    public final String id, name, message, script, runtime;
    public final int version;
    private final String json;

    private AddonPackage(String id, String name, int version, String message, String script, String runtime, String json) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.message = message;
        this.script = script;
        this.runtime = runtime;
        this.json = json;
    }

    public String json() { return json; }

    public static AddonPackage parse(String raw) throws JSONException {
        if (raw == null || raw.length() > MAX_BYTES ||
                raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new JSONException("Package too large");
        JSONObject obj = new JSONObject(raw);
        String runtime = string(obj, "runtime", 32);
        if (obj.length() != 7 || integer(obj, "api") != API ||
                !("rules-v1".equals(runtime) || "javascript-v1".equals(runtime))) throw new JSONException("Unsupported package format");
        String id = string(obj, "id", 64);
        if (!id.matches("[a-z0-9][a-z0-9._-]{0,63}")) throw new JSONException("Invalid add-on ID");
        String name = string(obj, "name", 80);
        int version = integer(obj, "version");
        if (version < 1) throw new JSONException("Invalid version");
        JSONArray permissions = obj.getJSONArray("permissions");
        Set<String> scopes = new HashSet<>();
        for (int i = 0; i < permissions.length(); i++) {
            Object scope = permissions.get(i);
            if (!(scope instanceof String) || !scopes.add((String) scope))
                throw new JSONException("Invalid permission");
        }
        if (scopes.size() != 2 || !scopes.contains("player.read") || !scopes.contains("notifications.show"))
            throw new JSONException("Add-ons require player.read and notifications.show only");
        if ("javascript-v1".equals(runtime)) {
            Object source = obj.get("script");
            if (!(source instanceof String) || ((String) source).trim().isEmpty() || ((String) source).length() > 16000)
                throw new JSONException("Invalid JavaScript source");
            return new AddonPackage(id, name, version, null, (String) source, runtime, obj.toString());
        }
        JSONObject rule = obj.getJSONObject("rule");
        if (rule.length() != 3 || !"trackChanged".equals(rule.get("event")) ||
                !"toast".equals(rule.get("action"))) throw new JSONException("Unsupported rule");
        return new AddonPackage(id, name, version, string(rule, "message", 120), null, runtime, obj.toString());
    }

    private static int integer(JSONObject obj, String key) throws JSONException {
        Object value = obj.get(key);
        if (!(value instanceof Integer)) throw new JSONException("Expected integer: " + key);
        return (Integer) value;
    }

    private static String string(JSONObject obj, String key, int max) throws JSONException {
        Object value = obj.get(key);
        if (!(value instanceof String)) throw new JSONException("Expected text: " + key);
        String text = (String) value;
        if (text.trim().isEmpty() || text.length() > max || text.matches("(?s).*\\p{C}.*"))
            throw new JSONException("Invalid text: " + key);
        return text;
    }
}

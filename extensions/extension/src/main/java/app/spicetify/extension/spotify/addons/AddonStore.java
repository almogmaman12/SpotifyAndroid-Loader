package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** App-private registry. Install/update/rollback are explicit and always leave the add-on disabled. */
public final class AddonStore {
    private static final String PREFS = "spotify_android_addons_v1";
    private static final String PREFIX = "addon:";
    private static final Object LOCK = new Object();
    private final SharedPreferences prefs;

    public static final class Entry {
        public final AddonPackage addon;
        public final String source;
        public final boolean enabled, canRollback;
        public final String error;
        private Entry(AddonPackage addon, String source, boolean enabled, boolean canRollback, String error) {
            this.addon = addon; this.source = source; this.enabled = enabled; this.canRollback = canRollback; this.error = error;
        }
    }

    public AddonStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean safeMode() { return prefs.getBoolean("safeMode", false); }
    public void setSafeMode(boolean on) { synchronized (LOCK) { save(prefs.edit().putBoolean("safeMode", on)); } }

    public List<Entry> list() {
        synchronized (LOCK) {
            List<Entry> entries = new ArrayList<>();
            for (String key : prefs.getAll().keySet()) {
                if (!key.startsWith(PREFIX)) continue;
                try {
                    JSONObject row = read(key.substring(PREFIX.length()));
                    if (row == null) continue;
                    AddonPackage addon = AddonPackage.parse(row.getString("package"));
                    if (!key.equals(PREFIX + addon.id)) continue;
                    String source = row.getString("source");
                    AddonSource.publisher(source);
                    entries.add(new Entry(addon, source, row.getBoolean("enabled"), row.has("previous"), row.optString("error", "")));
                } catch (JSONException | IllegalArgumentException | ClassCastException ignored) {
                    // A malformed entry must never prevent the others from being loaded.
                }
            }
            Collections.sort(entries, Comparator.comparing(entry -> entry.addon.id));
            return entries;
        }
    }

    public void install(AddonPackage addon, String source) throws JSONException {
        String publisher = AddonSource.publisher(source);
        synchronized (LOCK) {
            JSONObject old = read(addon.id);
            if (old == null && prefs.getAll().keySet().stream().filter(k -> k.startsWith(PREFIX)).count() >= 16)
                throw new JSONException("Maximum 16 installed add-ons");
            JSONObject next = new JSONObject().put("package", addon.json()).put("source", source).put("enabled", false);
            if (old != null) {
                if (!publisher.equals(AddonSource.publisher(old.getString("source"))))
                    throw new JSONException("Publisher mismatch; uninstall first");
                if (addon.version <= AddonPackage.parse(old.getString("package")).version)
                    throw new JSONException("Update must increase the version");
                old.remove("previous");
                old.put("enabled", false);
                next.put("previous", old);
            }
            write(addon.id, next);
        }
    }

    public void setEnabled(String id, boolean enabled) throws JSONException {
        synchronized (LOCK) {
            JSONObject row = require(id);
            AddonPackage.parse(row.getString("package"));
            row.put("enabled", enabled);
            if (enabled) row.remove("error");
            write(id, row);
        }
    }

    /** Never let an old worker disable a different package version or an updated source. */
    public void failIfCurrent(Entry expected, String reason) throws JSONException {
        synchronized (LOCK) {
            JSONObject row = read(expected.addon.id);
            if (row == null || !row.getBoolean("enabled") ||
                    !expected.addon.json().equals(row.getString("package")) ||
                    !expected.source.equals(row.getString("source"))) return;
            row.put("enabled", false).put("error", reason);
            write(expected.addon.id, row);
        }
    }

    public boolean isCurrent(Entry expected) {
        synchronized (LOCK) {
            if (safeMode()) return false;
            try {
                JSONObject row = read(expected.addon.id);
                return row != null && row.getBoolean("enabled") &&
                        expected.source.equals(row.getString("source")) &&
                        expected.addon.json().equals(row.getString("package"));
            } catch (JSONException | ClassCastException ignored) { return false; }
        }
    }

    public void rollback(String id) throws JSONException {
        synchronized (LOCK) {
            JSONObject old = require(id).getJSONObject("previous");
            if (!id.equals(AddonPackage.parse(old.getString("package")).id)) throw new JSONException("Invalid backup");
            AddonSource.publisher(old.getString("source"));
            old.put("enabled", false);
            write(id, old);
        }
    }

    public void remove(String id) { synchronized (LOCK) { save(prefs.edit().remove(PREFIX + id)); } }

    private JSONObject read(String id) throws JSONException {
        String raw = prefs.getString(PREFIX + id, null);
        return raw == null ? null : new JSONObject(raw);
    }
    private JSONObject require(String id) throws JSONException {
        JSONObject row = read(id);
        if (row == null) throw new JSONException("Add-on not installed");
        return row;
    }
    private void write(String id, JSONObject row) { save(prefs.edit().putString(PREFIX + id, row.toString())); }
    private static void save(SharedPreferences.Editor editor) {
        if (!editor.commit()) throw new IllegalStateException("Couldn't persist add-on settings");
    }
}

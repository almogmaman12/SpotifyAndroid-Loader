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
        public final String error, revision, log, signer;
        public final boolean autoUpdate;
        public final int runs;
        public final long lastRun;
        private Entry(AddonPackage addon, String source, boolean enabled, boolean canRollback, String error, String revision, String log, int runs, long lastRun, String signer, boolean autoUpdate) {
            this.addon = addon; this.source = source; this.enabled = enabled; this.canRollback = canRollback; this.error = error; this.revision = revision; this.log = log; this.runs = runs; this.lastRun = lastRun; this.signer=signer; this.autoUpdate=autoUpdate;
        }
    }

    public AddonStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** One-time retirement of first-party development fixtures; never match by display name alone. */
    public void retireDevelopmentFixtures() {
        synchronized(LOCK){
            if(prefs.getBoolean("retiredFixtures17",false))return;
            SharedPreferences.Editor editor=prefs.edit();
            for(Entry entry:list()){
                if(!"almogmaman12/spotifyandroid-loader".equals(AddonSource.publisher(entry.source)))continue;
                String path=AddonSource.path(entry.source);
                String id=entry.addon.id;
                boolean fixture=(java.util.Arrays.asList("track-notifier","javascript-notifier","storage-counter","settings-skip","advanced-settings","playlist-context").contains(id) &&
                        path.equals("examples/"+id+"/addon.json")) ||
                        ("recovery-test".equals(id) && ("examples/recovery-test/good.json".equals(path)||"examples/recovery-test/timeout.json".equals(path)));
                if(fixture)editor.remove(PREFIX+id);
            }
            save(editor.putBoolean("retiredFixtures17",true));
        }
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
                    entries.add(new Entry(addon, source, row.getBoolean("enabled"), row.has("previous"), row.optString("error", ""), row.optString("revision", ""), row.optString("log", ""), row.optInt("runs", 0), row.optLong("lastRun", 0), row.optString("signer",""), row.optBoolean("autoUpdate",false)));
                } catch (JSONException | IllegalArgumentException | ClassCastException ignored) {
                    // A malformed entry must never prevent the others from being loaded.
                }
            }
            Collections.sort(entries, Comparator.comparing(entry -> entry.addon.id));
            return entries;
        }
    }

    public void install(AddonPackage addon, String source) throws JSONException {
        installInternal(addon,source,"",false,false);
    }

    private void installInternal(AddonPackage addon,String source,String signer,boolean enabled,boolean autoUpdate) throws JSONException {
        String publisher = AddonSource.publisher(source);
        synchronized (LOCK) {
            JSONObject old = read(addon.id);
            if (old == null && prefs.getAll().keySet().stream().filter(k -> k.startsWith(PREFIX)).count() >= 16)
                throw new JSONException("Maximum 16 installed add-ons");
            JSONObject next = new JSONObject().put("package", addon.json()).put("source", source).put("enabled", enabled).put("revision", revision()).put("signer",signer).put("autoUpdate",autoUpdate);
            if (old != null) {
                if (!publisher.equals(AddonSource.publisher(old.getString("source"))))
                    throw new JSONException("Publisher mismatch; uninstall first");
                if (addon.version <= AddonPackage.parse(old.getString("package")).version)
                    throw new JSONException("Update must increase the version");
                if (addon.permissions.contains("storage.local") && AddonPackage.parse(old.getString("package")).permissions.contains("storage.local") && old.has("storage"))
                    next.put("storage", old.getJSONObject("storage"));
                if (old.has("settings")) next.put("settings", old.getJSONObject("settings"));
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
            row.put("enabled", enabled).put("revision", revision());
            if (enabled) row.remove("error");
            write(id, row);
        }
    }

    /** Approval is tied to the exact reviewed package, including its permissions. */
    public void setEnabledReviewed(Entry expected) throws JSONException {
        synchronized (LOCK) {
            JSONObject row = require(expected.addon.id);
            if (!matches(row, expected)) throw new JSONException("Add-on changed; review it again");
            setEnabled(expected.addon.id, true);
        }
    }

    public void installReviewedUpdate(Entry expected, AddonPackage addon, String source) throws JSONException {
        synchronized (LOCK) {
            if (!expected.addon.id.equals(addon.id) || !matches(require(expected.addon.id), expected))
                throw new JSONException("Add-on changed; check for updates again");
            install(addon, source);
        }
    }

    public void installVerified(Entry expected, AddonPackage addon, String source, String signer) throws JSONException {
        synchronized(LOCK){
            JSONObject old=read(addon.id);
            if(expected!=null && (!expected.addon.id.equals(addon.id) || old==null || !matches(old,expected)))
                throw new JSONException("Add-on changed; review again");
            if(expected==null && old!=null) throw new JSONException("Add-on already installed; use its update button");
            installInternal(addon,source,signer,false,false);
        }
    }

    public void setAutoUpdate(Entry expected,boolean on) throws JSONException{
        synchronized(LOCK){
            JSONObject row=require(expected.addon.id);
            if(!matches(row,expected) || (on && expected.signer.isEmpty()))throw new JSONException("Install a verified signed version first");
            row.put("autoUpdate",on).put("revision",revision());
            write(expected.addon.id,row);
        }
    }

    static boolean eligible(Entry old,AddonPackage next,String source,String signer){
        return old.enabled && old.autoUpdate && !old.signer.isEmpty() && old.signer.equals(signer) &&
                old.addon.id.equals(next.id) && next.version>old.addon.version &&
                next.api==old.addon.api && next.runtime.equals(old.addon.runtime) &&
                old.addon.permissions.containsAll(next.permissions) &&
                AddonSource.publisher(old.source).equals(AddonSource.publisher(source)) &&
                AddonSource.path(old.source).equals(AddonSource.path(source));
    }

    void installAutomatic(Entry expected,AddonPackage addon,String source,String signer) throws JSONException{
        synchronized(LOCK){
            if(safeMode() || !matches(require(expected.addon.id),expected) || !eligible(expected,addon,source,signer))
                throw new JSONException("Automatic update no longer authorized");
            installInternal(addon,source,signer,true,true);
        }
    }

    private static boolean matches(JSONObject row, Entry expected) throws JSONException {
        return expected.revision.equals(row.optString("revision", "")) &&
                expected.source.equals(row.getString("source")) &&
                expected.addon.json().equals(row.getString("package"));
    }

    /** Never let an old worker disable a different package version or an updated source. */
    public void failIfCurrent(Entry expected, String reason) throws JSONException {
        synchronized (LOCK) {
            JSONObject row = read(expected.addon.id);
            if (safeMode() || row == null || !row.getBoolean("enabled") ||
                    !expected.addon.json().equals(row.getString("package")) ||
                    !expected.source.equals(row.getString("source"))) return;
            if (!expected.revision.equals(row.optString("revision", ""))) return;
            if (row.has("previous")) {
                JSONObject backup = row.getJSONObject("previous");
                if (expected.addon.id.equals(AddonPackage.parse(backup.getString("package")).id) &&
                        AddonSource.publisher(expected.source).equals(AddonSource.publisher(backup.getString("source")))) {
                    backup.put("enabled", false).put("autoUpdate",false).put("revision", revision()).put("error", "Update failed; restored previous version (disabled). " + reason);
                    write(expected.addon.id, backup);
                    return;
                }
            }
            row.put("enabled", false).put("revision", revision()).put("error", reason);
            write(expected.addon.id, row);
        }
    }

    public boolean isCurrent(Entry expected) {
        synchronized (LOCK) {
            if (safeMode()) return false;
            try {
                JSONObject row = read(expected.addon.id);
                return row != null && row.getBoolean("enabled") && expected.revision.equals(row.optString("revision", "")) &&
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
            old.put("enabled", false).put("autoUpdate",false).put("revision", revision());
            write(id, old);
        }
    }

    private static String revision() { return java.util.UUID.randomUUID().toString(); }

    public JSONObject settings(Entry expected) throws JSONException {
        synchronized(LOCK){
            JSONObject row=require(expected.addon.id);
            if(!matches(row,expected))throw new JSONException("Add-on changed; reopen settings");
            JSONObject saved=row.optJSONObject("settings"), result=new JSONObject();
            for(AddonSetting setting:expected.addon.settings){
                Object value=saved==null?null:saved.opt(setting.key);
                result.put(setting.key,setting.valid(value)?value:setting.defaultValue);
            }
            return result;
        }
    }

    public void setSetting(Entry expected,String key,Object value) throws JSONException{
        synchronized(LOCK){
            JSONObject row=require(expected.addon.id);
            if(!matches(row,expected))throw new JSONException("Add-on changed; reopen settings");
            AddonSetting found=null;
            for(AddonSetting setting:expected.addon.settings)if(setting.key.equals(key))found=setting;
            if(found==null || !found.valid(value))throw new JSONException("Invalid setting value");
            JSONObject data=settings(expected);
            data.put(key,value);
            row.put("settings",data).put("revision",revision());
            write(expected.addon.id,row);
        }
    }

    JSONObject storage(Entry expected) throws JSONException {
        synchronized (LOCK) {
            if (!isCurrent(expected) || !expected.addon.permissions.contains("storage.local")) return new JSONObject();
            JSONObject data = require(expected.addon.id).optJSONObject("storage");
            return data == null ? new JSONObject() : ScriptResult.validateStorage(data);
        }
    }

    /** Persist only validated results from the current enabled revision. */
    boolean record(Entry expected, ScriptResult result) throws JSONException {
        synchronized (LOCK) {
            if (!isCurrent(expected)) return false;
            JSONObject row = require(expected.addon.id);
            if (expected.addon.permissions.contains("storage.local")) row.put("storage", ScriptResult.validateStorage(result.storage));
            if (expected.addon.permissions.contains("logs.write")) {
                row.put("log", result.log);
                if(!result.log.isEmpty()){
                    org.json.JSONArray history=row.optJSONArray("history"), next=new org.json.JSONArray();
                    if(history!=null)for(int i=Math.max(0,history.length()-19);i<history.length();i++)next.put(history.getString(i));
                    next.put(new java.util.Date().toString()+" · "+result.log);
                    row.put("history",next);
                }
            }
            row.put("runs", Math.min((long)row.optInt("runs", 0) + 1, Integer.MAX_VALUE))
                    .put("lastRun", System.currentTimeMillis());
            write(expected.addon.id, row);
            return true;
        }
    }

    public String diagnosticHistory(Entry expected) throws JSONException {
        synchronized(LOCK){
            JSONObject row=require(expected.addon.id);
            if(!matches(row,expected))throw new JSONException("Add-on changed; refresh");
            org.json.JSONArray history=row.optJSONArray("history");
            if(history==null)return "No log history";
            StringBuilder text=new StringBuilder();
            for(int i=0;i<history.length();i++)text.append(history.getString(i)).append('\n');
            return text.toString();
        }
    }

    public void clearStorage(String id) throws JSONException {
        synchronized (LOCK) {
            JSONObject row = require(id);
            row.remove("storage");
            // Do not let in-flight work restore the deleted data, or rollback restore it.
            JSONObject old = row.optJSONObject("previous");
            if (old != null) old.remove("storage");
            row.put("revision", revision());
            write(id, row);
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

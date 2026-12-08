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

    private SharedPreferences.OnSharedPreferenceChangeListener uiEligibilityListener;

    /** Watch eligibility only while a native UI slot is attached. */
    public void watchUiEligibility(Runnable changed) {
        if (uiEligibilityListener != null) throw new IllegalStateException("Already observing UI eligibility");
        uiEligibilityListener = (p, key) -> {
            if (key == null || "safeMode".equals(key) || key.startsWith(PREFIX)) changed.run();
        };
        prefs.registerOnSharedPreferenceChangeListener(uiEligibilityListener);
    }

    public void stopWatchingUiEligibility() {
        if (uiEligibilityListener == null) return;
        prefs.unregisterOnSharedPreferenceChangeListener(uiEligibilityListener);
        uiEligibilityListener = null;
    }

    public static final class Entry {
        public final AddonPackage addon;
        public final String source;
        public final boolean enabled, canRollback;
        public final String error, revision, log;
        public final int runs;
        public final java.util.Set<String> revokedPermissions;
        public final String blockedReason,dependencyStamp;
        public final long lastRun;
        private Entry(AddonPackage addon, String source, boolean enabled, boolean canRollback, String error, String revision, String log, int runs, long lastRun,java.util.Set<String> revoked,String blockedReason,String dependencyStamp) {
            this.revokedPermissions=java.util.Collections.unmodifiableSet(revoked);this.blockedReason=blockedReason;this.dependencyStamp=dependencyStamp;
            this.addon = addon; this.source = source; this.enabled = enabled; this.canRollback = canRollback; this.error = error; this.revision = revision; this.log = log; this.runs = runs; this.lastRun = lastRun;
        }
    }

    public AddonStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        migrateManualUpdates(context.getApplicationContext());
    }

    /** Retire legacy signing/auto-update state without changing real add-on settings or enabled status. */
    private void migrateManualUpdates(Context app){
        synchronized(LOCK){
            if(prefs.getBoolean("manualUpdates181",false))return;
            SharedPreferences.Editor editor=prefs.edit();
            for(String key:prefs.getAll().keySet()){
                if(!key.startsWith(PREFIX))continue;
                try{
                    JSONObject row=read(key.substring(PREFIX.length()));
                    if(row==null)continue;
                    if("signed-ota-test".equals(key.substring(PREFIX.length())) &&
                            "almogmaman12/spotifyandroid-loader".equals(AddonSource.publisher(row.getString("source"))) &&
                            "examples/signed-ota/addon.json".equals(AddonSource.path(row.getString("source")))){
                        editor.remove(key);continue;
                    }
                    row.remove("signer");row.remove("autoUpdate");
                    JSONObject old=row.optJSONObject("previous");
                    if(old!=null){old.remove("signer");old.remove("autoUpdate");}
                    editor.putString(key,row.toString());
                }catch(JSONException | IllegalArgumentException | ClassCastException ignored){}
            }
            app.getSharedPreferences("spotify_android_publisher_keys",Context.MODE_PRIVATE).edit().clear().commit();
            SharedPreferences updates=app.getSharedPreferences("spotify_android_update_center",Context.MODE_PRIVATE);
            updates.edit().remove("automatic").remove("autoInstall").commit();
            save(editor.putBoolean("manualUpdates181",true));
        }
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

    private static final String BACKUP="manualBackupV1";
    private static final int BACKUP_LIMIT=2*1024*1024;
    /** An explicit, bounded, app-private snapshot. No network or external storage. */
    public void backup()throws JSONException{
        synchronized(LOCK){
            JSONObject entries=new JSONObject();
            for(Entry entry:list()){
                JSONObject row=require(entry.addon.id);
                entries.put(entry.addon.id,row);
            }
            JSONObject backup=new JSONObject().put("created",System.currentTimeMillis()).put("entries",entries);
            String raw=backup.toString();
            if(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>BACKUP_LIMIT)throw new JSONException("Backup exceeds 2 MiB");
            save(prefs.edit().putString(BACKUP,raw));
        }
    }
    public String backupSummary(){
        synchronized(LOCK){
            try{
                JSONObject b=new JSONObject(prefs.getString(BACKUP,"{}"));
                return b.has("entries")?b.getJSONObject("entries").length()+" add-ons · "+new java.util.Date(b.getLong("created")):"No local backup";
            }catch(Exception e){return "Backup unavailable";}
        }
    }
    public boolean hasBackup(){return prefs.contains(BACKUP);}
    public void deleteBackup(){synchronized(LOCK){save(prefs.edit().remove(BACKUP));}}
    public void restoreBackup()throws JSONException{
        synchronized(LOCK){
            String raw=prefs.getString(BACKUP,null);
            if(raw==null||raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>BACKUP_LIMIT)throw new JSONException("No valid backup");
            JSONObject snapshot=StrictJson.object(raw,BACKUP_LIMIT);
            if(snapshot.length()!=2||!(snapshot.opt("created") instanceof Number)||snapshot.getLong("created")<0)throw new JSONException("Invalid backup metadata");
            JSONObject entries=snapshot.getJSONObject("entries");
            if(entries.length()>16)throw new JSONException("Invalid backup");
            SharedPreferences.Editor editor=prefs.edit();
            for(String key:prefs.getAll().keySet())if(key.startsWith(PREFIX))editor.remove(key);
            java.util.Iterator<String> keys=entries.keys();
            while(keys.hasNext()){
                String id=keys.next();JSONObject row=entries.getJSONObject(id);
                validateBackupRow(id,row);
                JSONObject previous=row.has("previous")?row.getJSONObject("previous"):null;
                if(previous!=null){
                    if(previous.has("previous"))throw new JSONException("Nested rollback state");
                    validateBackupRow(id,previous);
                    if(!AddonSource.publisher(row.getString("source")).equals(AddonSource.publisher(previous.getString("source")))||
                        !AddonSource.path(row.getString("source")).equals(AddonSource.path(previous.getString("source"))))
                        throw new JSONException("Invalid rollback source in backup");
                    if(!validBackupVersion(row,AddonPackage.parse(row.getString("package")),AddonPackage.parse(previous.getString("package"))))throw new JSONException("Invalid rollback version in backup");
                    previous.remove("previous");previous.remove("historicalSwitch");previous.put("enabled",false).put("revision",revision());
                }
                row.put("enabled",false).put("revision",revision());
                editor.putString(PREFIX+id,row.toString());
            }
            save(editor.putBoolean("safeMode",true));
        }
    }
    private static void validateBackupRow(String id,JSONObject row)throws JSONException{
        AddonPackage pkg=AddonPackage.parse(row.getString("package"));
        if(!id.equals(pkg.id))throw new JSONException("Backup package ID mismatch");
        AddonSource.publisher(row.getString("source"));
        if(!(row.opt("enabled") instanceof Boolean)||row.has("historicalSwitch")&&!(row.opt("historicalSwitch") instanceof Boolean))throw new JSONException("Invalid backup flags");
        if(row.has("settings"))row.getJSONObject("settings");
        if(row.has("storage")){
            if(!pkg.permissions.contains("storage.local"))throw new JSONException("Invalid backup storage permission");
            ScriptResult.validateStorage(row.getJSONObject("storage"));
        }
        revoked(row,pkg);
        row.remove("signer");row.remove("autoUpdate");
    }

    private static final String PROCESS=java.util.UUID.randomUUID().toString();
    private static final String EVALUATION="activeEvaluationV1";
    private static final long RECOVERY_WINDOW=15*60*1000L;
    private static boolean recovered;
    /** Durable marker only during a JavaScript evaluation, not for the entire Spotify process. */
    boolean beginEvaluation(Entry entry)throws JSONException{
        synchronized(LOCK){
            if(!isCurrent(entry))return false;
            JSONObject marker=new JSONObject().put("process",PROCESS).put("id",entry.addon.id).put("revision",entry.revision);
            save(prefs.edit().putString(EVALUATION,marker.toString()));return true;
        }
    }
    void finishEvaluation(Entry entry){
        synchronized(LOCK){
            try{
                JSONObject marker=new JSONObject(prefs.getString(EVALUATION,"{}"));
                if(PROCESS.equals(marker.optString("process"))&&entry.addon.id.equals(marker.optString("id"))&&entry.revision.equals(marker.optString("revision")))
                    save(prefs.edit().remove(EVALUATION));
            }catch(JSONException ignored){}
        }
    }
    public void recoverInterruptedEvaluation(){
        synchronized(LOCK){
            if(recovered)return;
            recoverPreviousProcess(PROCESS,System.currentTimeMillis());
            recovered=true;
        }
    }
    // The token/time arguments allow deterministic process-restart tests.
    void recoverPreviousProcess(String process,long now){
        synchronized(LOCK){
            try{
                JSONObject marker=new JSONObject(prefs.getString(EVALUATION,"{}"));
                if(!marker.has("process")||process.equals(marker.optString("process")))return;
                SharedPreferences.Editor editor=prefs.edit().remove(EVALUATION);
                String id=marker.optString("id");JSONObject row=read(id);
                if(row!=null&&row.optBoolean("enabled")&&marker.optString("revision").equals(row.optString("revision"))){
                    long previous=prefs.getLong("interruptedAt",0);
                    int count=now>=previous&&now-previous<=RECOVERY_WINDOW?Math.min(2,prefs.getInt("interruptedCount",0)+1):1;
                    row.put("enabled",false).put("revision",revision()).put("error","Previous process ended during evaluation. Disabled as a precaution; this does not prove the add-on caused a crash.");
                    editor.putString(PREFIX+id,row.toString()).putLong("interruptedAt",now).putInt("interruptedCount",count).putString("recoveryNotice","Interrupted evaluation: "+id+". "+(count>=2?"Repeated interruptions; safe mode enabled.":"Add-on disabled as a precaution."));
                    if(count>=2)editor.putBoolean("safeMode",true);
                }
                save(editor);
            }catch(JSONException|ClassCastException e){save(prefs.edit().remove(EVALUATION));}
        }
    }
    public String recoveryNotice(){return prefs.getString("recoveryNotice","");}
    public void clearRecoveryNotice(){synchronized(LOCK){save(prefs.edit().remove("recoveryNotice"));}}

    public boolean safeMode() { return prefs.getBoolean("safeMode", false); }
    public void setSafeMode(boolean on) {
        synchronized(LOCK){
            SharedPreferences.Editor editor=prefs.edit().putBoolean("safeMode",on);
            if(!on)editor.remove("interruptedAt").remove("interruptedCount");
            if(on!=safeMode())for(String key:prefs.getAll().keySet()){
                if(!key.startsWith(PREFIX))continue;
                try{
                    JSONObject row=read(key.substring(PREFIX.length()));
                    if(row!=null){row.put("revision",revision());editor.putString(key,row.toString());}
                }catch(JSONException|ClassCastException ignored){}
            }
            save(editor);
        }
    }

    /** Disable every readable registry entry in one transaction, invalidating in-flight approvals. */
    public void disableAll(){
        synchronized(LOCK){
            SharedPreferences.Editor editor=prefs.edit().putBoolean("safeMode",true);
            for(String key:prefs.getAll().keySet()){
                if(!key.startsWith(PREFIX))continue;
                try{
                    JSONObject row=read(key.substring(PREFIX.length()));
                    if(row!=null){row.put("enabled",false).put("revision",revision());editor.putString(key,row.toString());}
                }catch(JSONException|ClassCastException ignored){}
            }
            save(editor);
        }
    }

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
                    java.util.Set<String> revoked=revoked(row,addon);
                    String problem="",stamp="";
                    try{
                        if(!revoked.isEmpty())throw new JSONException("Required permissions revoked");
                        stamp=dependencyStamp(addon,source);
                    }catch(JSONException|IllegalArgumentException e){problem=e.getMessage();}
                    entries.add(new Entry(addon, source, row.getBoolean("enabled"), row.has("previous"), row.optString("error", ""), row.optString("revision", ""), row.optString("log", ""), row.optInt("runs", 0), row.optLong("lastRun", 0),revoked,problem,stamp));
                } catch (JSONException | IllegalArgumentException | ClassCastException ignored) {
                    // A malformed entry must never prevent the others from being loaded.
                }
            }
            Collections.sort(entries, Comparator.comparing(entry -> entry.addon.id));
            return entries;
        }
    }

    public void install(AddonPackage addon, String source) throws JSONException {
        installInternal(addon,source);
    }

    private void installInternal(AddonPackage addon,String source) throws JSONException {installInternal(addon,source,null);}
    private void installInternal(AddonPackage addon,String source,JSONObject importedSettings) throws JSONException {
        String publisher = AddonSource.publisher(source);
        synchronized (LOCK) {
            JSONObject old = read(addon.id);
            if (old == null && prefs.getAll().keySet().stream().filter(k -> k.startsWith(PREFIX)).count() >= 16)
                throw new JSONException("Maximum 16 installed add-ons");
            JSONObject next = new JSONObject().put("package", addon.json()).put("source", source).put("enabled", false).put("revision", revision());
            if(importedSettings!=null){
                if(old!=null)throw new JSONException("Setup cannot replace an installed add-on");
                next.put("settings",importedSettings);
            }
            if (old != null) {
                if (!publisher.equals(AddonSource.publisher(old.getString("source"))))
                    throw new JSONException("Publisher mismatch; uninstall first");
                if (!AddonSource.path(source).equals(AddonSource.path(old.getString("source"))))
                    throw new JSONException("Package path changed; uninstall first");
                if (addon.version <= AddonPackage.parse(old.getString("package")).version)
                    throw new JSONException("Update must increase the version");
                if (addon.permissions.contains("storage.local") && AddonPackage.parse(old.getString("package")).permissions.contains("storage.local") && old.has("storage"))
                    next.put("storage", old.getJSONObject("storage"));
                if (old.has("settings")) next.put("settings", old.getJSONObject("settings"));
                carryRevocations(old,next,addon);
                old.remove("previous");
                old.remove("historicalSwitch");
                old.put("enabled", false);
                next.put("previous", old);
            }
            write(addon.id, next);
        }
    }

    public void setEnabled(String id, boolean enabled) throws JSONException {
        synchronized (LOCK) {
            JSONObject row = require(id);
            AddonPackage addon=AddonPackage.parse(row.getString("package"));
            if(enabled){
                if(!revoked(row,addon).isEmpty())throw new JSONException("Restore required permissions first");
                dependencyStamp(addon,row.getString("source"));
            }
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

    /** A user-approved install must still match the installed revision reviewed on screen. */
    public void installReviewed(Entry expected,AddonPackage addon,String source)throws JSONException{
        synchronized(LOCK){
            JSONObject old=read(addon.id);
            if(expected!=null && (!expected.addon.id.equals(addon.id)||old==null||!matches(old,expected)))
                throw new JSONException("Add-on changed; review again");
            if(expected==null && old!=null)throw new JSONException("Add-on already installed; review update");
            installInternal(addon,source);
        }
    }

    public void installSetupReviewed(SetupTransfer.Item item,AddonPackage addon,String source)throws JSONException{
        synchronized(LOCK){
            if(read(addon.id)!=null)throw new JSONException("Already installed; setup cannot replace it");
            installInternal(addon,source,item.verify(addon,source));
        }
    }
    /** Explicit history selection is distinct from ordinary monotonic update installation. */
    public void installHistoricalReviewed(Entry expected,AddonCatalog.Item item,AddonCatalog.Release release,String raw)throws JSONException{
        synchronized(LOCK){
            if(!item.history.contains(release))throw new JSONException("Unknown historical release");
            AddonPackage addon=release.verify(raw,item.id);
            String source=release.url;
            if(!AddonSource.publisher(item.url).equals(AddonSource.publisher(source))||
                !AddonSource.path(item.url).equals(AddonSource.path(source)))throw new JSONException("Historical source mismatch");
            JSONObject current=read(addon.id);
            if(expected==null){
                if(current!=null)throw new JSONException("Add-on already installed; review again");
                installInternal(addon,source);
                return;
            }
            if(current==null||!expected.addon.id.equals(addon.id)||!matches(current,expected))throw new JSONException("Add-on changed; review history again");
            if(!AddonSource.publisher(expected.source).equals(AddonSource.publisher(source))||
                !AddonSource.path(expected.source).equals(AddonSource.path(source)))throw new JSONException("Historical source mismatch");
            if(addon.version>=expected.addon.version)throw new JSONException("Use normal update review for a newer version");
            JSONObject next=new JSONObject().put("package",addon.json()).put("source",source)
                .put("enabled",false).put("revision",revision()).put("historicalSwitch",true);
            // Older code may interpret newer data incorrectly. Retain it in the single recovery copy,
            // but start the selected version with default settings and empty runtime storage.
            carryRevocations(current,next,addon);
            current.remove("previous");current.remove("historicalSwitch");current.put("enabled",false);
            next.put("previous",current);
            write(addon.id,next);
        }
    }

    private static boolean validBackupVersion(JSONObject current,AddonPackage active,AddonPackage backup){
        return backup.version<active.version || current.optBoolean("historicalSwitch",false)&&backup.version>active.version;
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
            if (!isCurrent(expected)) return;
            if (row.has("previous")) {
                JSONObject backup = row.getJSONObject("previous");
                if (expected.addon.id.equals(AddonPackage.parse(backup.getString("package")).id) &&
                        AddonSource.publisher(expected.source).equals(AddonSource.publisher(backup.getString("source"))) &&
                        AddonSource.path(expected.source).equals(AddonSource.path(backup.getString("source"))) &&
                        validBackupVersion(row,expected.addon,AddonPackage.parse(backup.getString("package")))) {
                    carryRevocations(row,backup,AddonPackage.parse(backup.getString("package")));
                    backup.put("enabled", false).put("revision", revision()).put("error", "Package failed; restored previous installation (disabled). " + reason);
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
                        expected.addon.json().equals(row.getString("package")) && revoked(row,expected.addon).isEmpty() &&
                        expected.dependencyStamp.equals(dependencyStamp(expected.addon,expected.source));
            } catch (JSONException | ClassCastException | IllegalArgumentException ignored) { return false; }
        }
    }

    public void rollback(String id) throws JSONException {
        synchronized (LOCK) {
            JSONObject current=require(id);
            JSONObject old=current.getJSONObject("previous");
            if (!id.equals(AddonPackage.parse(old.getString("package")).id)) throw new JSONException("Invalid backup");
            if(!AddonSource.publisher(current.getString("source")).equals(AddonSource.publisher(old.getString("source")))||!AddonSource.path(current.getString("source")).equals(AddonSource.path(old.getString("source")))||!validBackupVersion(current,AddonPackage.parse(current.getString("package")),AddonPackage.parse(old.getString("package"))))throw new JSONException("Invalid rollback source/version");
            carryRevocations(current,old,AddonPackage.parse(old.getString("package")));
            old.put("enabled", false).put("revision", revision());
            write(id, old);
        }
    }

    private static java.util.Set<String> revoked(JSONObject row,AddonPackage addon)throws JSONException{
        java.util.Set<String> result=new java.util.HashSet<>();
        if(!row.has("revokedPermissions"))return result; // legacy approvals preserved
        org.json.JSONArray array=row.getJSONArray("revokedPermissions");
        if(array.length()>addon.permissions.size())throw new JSONException("Invalid revoked permissions");
        for(int i=0;i<array.length();i++){
            Object scope=array.get(i);
            if(!(scope instanceof String)||!addon.permissions.contains(scope)||!result.add((String)scope))
                throw new JSONException("Invalid revoked permission");
        }
        return result;
    }
    private static void carryRevocations(JSONObject from,JSONObject to,AddonPackage target)throws JSONException{
        java.util.Set<String> scopes=revoked(to,target);
        if(from.has("revokedPermissions")){
            scopes.addAll(revoked(from,AddonPackage.parse(from.getString("package"))));
            scopes.retainAll(target.permissions);
        }
        to.put("revokedPermissions",new org.json.JSONArray(new java.util.TreeSet<>(scopes)));
    }
    /** Each manifest scope is required. Revocation immediately invalidates all pending work. */
    public void setPermissionReviewed(Entry expected,String scope,boolean granted)throws JSONException{
        synchronized(LOCK){
            JSONObject row=require(expected.addon.id);
            if(!matches(row,expected)||!expected.addon.permissions.contains(scope))throw new JSONException("Package changed; review permissions again");
            java.util.Set<String> denied=revoked(row,expected.addon);
            if(granted)denied.remove(scope);else denied.add(scope);
            row.put("revokedPermissions",new org.json.JSONArray(new java.util.TreeSet<>(denied)))
                .put("enabled",false).put("revision",revision());
            write(expected.addon.id,row);
        }
    }
    /** Every dependency must be installed, source-matched, enabled and transitively ready.
     * The stamp includes their revisions so a previous event cannot resume after dependency changes. */
    private String dependencyStamp(AddonPackage addon,String source)throws JSONException{
        if(addon.dependencies.isEmpty())return "";
        java.util.TreeMap<String,String> seen=new java.util.TreeMap<>();
        java.util.HashSet<String> visiting=new java.util.HashSet<>();
        visitDependencies(addon,source,seen,visiting);
        return AddonSource.fingerprint(new JSONObject(seen).toString());
    }
    private void visitDependencies(AddonPackage addon,String source,java.util.Map<String,String> seen,java.util.Set<String> visiting)throws JSONException{
        if(!visiting.add(addon.id))throw new JSONException("Dependency cycle involving "+addon.id);
        for(AddonDependency dep:addon.dependencies){
            if(visiting.contains(dep.id))throw new JSONException("Dependency cycle involving "+dep.id);
            JSONObject row=read(dep.id);
            if(row==null)throw new JSONException("Missing dependency: "+dep.id);
            AddonPackage target=AddonPackage.parse(row.getString("package"));String targetSource=row.getString("source");
            if(!dep.id.equals(target.id)||!AddonSource.publisher(source).equals(AddonSource.publisher(targetSource))||!dep.path.equals(AddonSource.path(targetSource)))
                throw new JSONException("Dependency source conflict: "+dep.id);
            if(target.version<dep.minVersion||target.version>dep.maxVersion)
                throw new JSONException("Dependency version conflict: "+dep.id);
            if(!row.optBoolean("enabled")||!revoked(row,target).isEmpty())throw new JSONException("Dependency disabled: "+dep.id);
            if(!seen.containsKey(dep.id)){
                if(seen.size()>=16)throw new JSONException("Dependency graph exceeds limit");
                visitDependencies(target,targetSource,seen,visiting);
                seen.put(dep.id,row.getString("revision"));
            }
        }
        visiting.remove(addon.id);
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

    /** UI bindings may read only the current active package's own validated storage. */
    public JSONObject pageValues(Entry expected)throws JSONException{
        synchronized(LOCK){
            if(!expected.addon.permissions.contains("ui.pages")||!isCurrent(expected))return new JSONObject();
            JSONObject draft=InstalledDraftSession.values(expected);
            return draft==null?storage(expected):draft;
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

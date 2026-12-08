package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.HashSet;
import java.util.Set;

/** Versioned rule and JavaScript package formats with identical narrow permissions. */
public final class AddonPackage {
    public static final int API = 1;
    public static final int MAX_API = 23;
    public static final int MAX_BYTES = 32768;
    public final String id, name, message, script, runtime;
    public final int version;
    public final int api;
    public final Set<String> permissions;
    public final java.util.List<AddonSetting> settings;
    public final java.util.List<AddonPage> pages;
    public final java.util.List<AddonDependency> dependencies;
    public final java.util.List<AddonTheme> themes;
    public final java.util.List<AddonAction> actions;
    public final java.util.List<NetworkResource> resources;
    public final java.util.List<NativePageRead> pageReads;
    public final java.util.List<UiSlotContribution> uiSlots;
    private final String json;

    private AddonPackage(String id, String name, int version, String message, String script, String runtime, String json, int api, Set<String> permissions, java.util.List<AddonSetting> settings, java.util.List<AddonPage> pages,java.util.List<AddonDependency> dependencies,java.util.List<AddonTheme> themes,java.util.List<AddonAction> actions,java.util.List<NetworkResource> resources,java.util.List<NativePageRead> pageReads,java.util.List<UiSlotContribution> uiSlots) {
        this.uiSlots=java.util.Collections.unmodifiableList(new java.util.ArrayList<>(uiSlots));
        this.dependencies=dependencies;
        this.themes=themes;
        this.actions=actions;
        this.resources=java.util.Collections.unmodifiableList(new java.util.ArrayList<>(resources));
        this.pageReads=java.util.Collections.unmodifiableList(new java.util.ArrayList<>(pageReads));
        this.id = id;
        this.name = name;
        this.version = version;
        this.message = message;
        this.script = script;
        this.runtime = runtime;
        this.json = json;
        this.api = api;
        this.pages=java.util.Collections.unmodifiableList(new java.util.ArrayList<>(pages));
        this.settings = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(settings));
        this.permissions = java.util.Collections.unmodifiableSet(new java.util.HashSet<>(permissions));
    }

    public String json() { return json; }

    public static AddonPackage parse(String raw) throws JSONException {
        if (raw == null || raw.length() > MAX_BYTES ||
                raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new JSONException("Package too large");
        JSONObject obj = StrictJson.object(raw,MAX_BYTES);
        String runtime = string(obj, "runtime", 32);
        int api = integer(obj, "api");
        int expectedFields=7+(api>=3 && obj.has("settings")?1:0)+(api>=4 && obj.has("pages")?1:0)+(api>=9 && obj.has("dependencies")?1:0)+(api>=10 && obj.has("themes")?1:0)+(api>=11 && obj.has("actions")?1:0)+(api>=17&&obj.has("resources")?1:0)+(api>=18&&obj.has("pageReads")?1:0)+(api>=23&&obj.has("uiSlots")?1:0);
        if (obj.length()!=expectedFields || !((api == API && ("rules-v1".equals(runtime) || "javascript-v1".equals(runtime))) ||
                (api == 2 && "javascript-v2".equals(runtime)) || (api == 3 && "javascript-v3".equals(runtime)) || (api == 4 && "javascript-v4".equals(runtime)) || (api == 5 && "javascript-v5".equals(runtime)) || (api == 6 && "javascript-v6".equals(runtime)) || (api == 7 && "javascript-v7".equals(runtime)) || (api == 8 && "javascript-v8".equals(runtime)) || (api == 9 && "javascript-v9".equals(runtime)) || (api == 10 && "javascript-v10".equals(runtime)) || (api == 11 && "javascript-v11".equals(runtime)) || (api == 12 && "javascript-v12".equals(runtime)) || (api == 13 && "javascript-v13".equals(runtime)) || (api == 14 && "javascript-v14".equals(runtime)) || (api == 15 && "javascript-v15".equals(runtime)) || (api == 16 && "javascript-v16".equals(runtime)) || (api == 17 && "javascript-v17".equals(runtime)) || (api == 18 && "javascript-v18".equals(runtime)) || (api == 19 && "javascript-v19".equals(runtime)) || (api == 20 && "javascript-v20".equals(runtime)) || (api == 21 && "javascript-v21".equals(runtime)) || (api == 22 && "javascript-v22".equals(runtime)) || (api == 23 && "javascript-v23".equals(runtime)))) throw new JSONException("Unsupported package format");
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
        if (!scopes.contains("player.read") || (api == 1 && (scopes.size() != 2 || !scopes.contains("notifications.show"))) ||
                !java.util.Arrays.asList("player.read", "notifications.show", "storage.local", "logs.write", "player.skip", "player.play", "playlist.read", "library.read", "events.timer", "library.tracks", "volume.read", "volume.write", "ui.pages", "timeline.read", "queue.read", "player.transport", "events.playback", "ui.theme", "ui.actions", "native.state", "native.queue", "events.nativeState", "native.options.write", "native.queue.add", "native.queue.edit", "playlist.add", "network.get", "native.pages.read", "playlist.edit", "playlist.create", "lyrics.read", "ui.slots").containsAll(scopes) ||
                (api < 3 && scopes.contains("player.skip")) || (api < 4 && (scopes.contains("player.play") || scopes.contains("playlist.read"))) ||
                (api < 5 && (scopes.contains("library.read") || scopes.contains("events.timer"))) ||
                (api < 6 && (scopes.contains("library.tracks") || scopes.contains("volume.read") || scopes.contains("volume.write"))) || (api<7 && scopes.contains("ui.pages")) || (api<8 && (scopes.contains("timeline.read")||scopes.contains("queue.read")||scopes.contains("player.transport"))) || (scopes.contains("player.transport")&&!scopes.contains("ui.pages")) || (scopes.contains("events.playback")&&(api<9||!scopes.contains("timeline.read")&&!scopes.contains("queue.read"))))
            throw new JSONException("Invalid permissions for API " + api);
        if(api<12&&(scopes.contains("native.state")||scopes.contains("native.queue")))throw new JSONException("Native state requires API 12");
        if(scopes.contains("events.nativeState")&&(api<13||!scopes.contains("native.state")))throw new JSONException("Native state events require API 13 and native.state");
        if((scopes.contains("native.options.write")||scopes.contains("native.queue.add"))&&(api<14||!scopes.contains("ui.pages")))throw new JSONException("Native write requests require API 14 and ui.pages");
        if(scopes.contains("playlist.add")&&(api<16||!scopes.contains("playlist.read")||!scopes.contains("ui.pages")))throw new JSONException("Playlist append requires API 16, playlist.read and ui.pages");
        if(scopes.contains("native.queue.edit")&&(api<15||!scopes.contains("native.queue")||!scopes.contains("ui.pages")))throw new JSONException("Queue editing requires API 15, native.queue and ui.pages");
        if(scopes.contains("native.queue")&&!scopes.contains("ui.pages"))throw new JSONException("Native queue requires ui.pages");
        if(scopes.contains("ui.theme")!=(api>=10&&obj.has("themes")))throw new JSONException("Theme contributions require API 10 and ui.theme");
        java.util.List<AddonTheme> themes=api>=10&&obj.has("themes")?AddonTheme.parse(obj.getJSONArray("themes")):java.util.Collections.emptyList();
        if(scopes.contains("ui.actions")!=(api>=11&&obj.has("actions")))throw new JSONException("Surface actions require API 11 and ui.actions");
        java.util.List<AddonAction> actions=api>=11&&obj.has("actions")?AddonAction.parse(obj.getJSONArray("actions"),api):java.util.Collections.emptyList();
        java.util.List<AddonSetting> settings = api >= 3 && obj.has("settings") ? AddonSetting.parse(obj.getJSONArray("settings")) : java.util.Collections.emptyList();
        java.util.List<AddonPage> pages=api>=4 && obj.has("pages")?AddonPage.parse(obj.getJSONArray("pages"),settings,api,scopes):java.util.Collections.emptyList();
        java.util.List<AddonDependency> dependencies=api>=9&&obj.has("dependencies")?AddonDependency.parse(id,obj.getJSONArray("dependencies")):java.util.Collections.emptyList();
        if(scopes.contains("network.get")!=(api>=17&&obj.has("resources")))throw new JSONException("Resources require API 17 and network.get");
        java.util.List<NetworkResource> resources=java.util.Collections.emptyList();
        if(scopes.contains("network.get")){
            if(!scopes.contains("ui.pages")||!java.util.Collections.disjoint(scopes,java.util.Arrays.asList("player.skip","player.play","player.transport","volume.write","native.options.write","native.queue.add","native.queue.edit","playlist.add","playlist.edit","playlist.create")))throw new JSONException("Network resources require read-only playback and ui.pages");
            resources=NetworkResource.parse(obj.getJSONArray("resources"),pages);
        }
        if(scopes.contains("native.pages.read")!=(api>=18&&obj.has("pageReads")))throw new JSONException("Page reads require API 18 and native.pages.read");
        java.util.List<NativePageRead> pageReads=java.util.Collections.emptyList();
        if(scopes.contains("native.pages.read")){
            if(!scopes.contains("ui.pages"))throw new JSONException("Page reads require ui.pages");
            pageReads=NativePageRead.parse(obj.getJSONArray("pageReads"),pages,settings,scopes,resources);
        }
        if(scopes.contains("playlist.edit")&&(api<19||!scopes.contains("playlist.read")||!scopes.contains("native.pages.read")||!scopes.contains("ui.pages")||pageReads.stream().noneMatch(r->"playlist".equals(r.source))))throw new JSONException("Playlist editing requires API 19 and a declared native playlist page");
        if(scopes.contains("lyrics.read")&&(api<22||!scopes.contains("ui.pages")||!scopes.contains("timeline.read")||!java.util.Collections.disjoint(scopes,java.util.Arrays.asList("network.get","player.skip","player.play","player.transport","volume.write","native.options.write","native.queue.add","native.queue.edit","playlist.add","playlist.edit","playlist.create"))))throw new JSONException("Lyrics requires API 22, ui.pages, timeline.read and read-only offline scopes");
        if(scopes.contains("playlist.create")&&(api<21||!scopes.contains("ui.pages")))throw new JSONException("Playlist creation requires API 21 and ui.pages");
        if(scopes.contains("ui.slots")!=obj.has("uiSlots"))throw new JSONException("Slot contributions require ui.slots");
        java.util.List<UiSlotContribution> uiSlots=java.util.Collections.emptyList();
        if(scopes.contains("ui.slots")){
            if(api<23||!scopes.contains("ui.pages"))throw new JSONException("Slot contributions require API 23 and ui.pages");
            uiSlots=UiSlotContribution.parse(obj.getJSONArray("uiSlots"),scopes);
        }
        if (runtime.startsWith("javascript-")) {
            Object source = obj.get("script");
            if (!(source instanceof String) || ((String) source).trim().isEmpty() || ((String) source).length() > 16000)
                throw new JSONException("Invalid JavaScript source");
            return new AddonPackage(id, name, version, null, (String) source, runtime, obj.toString(), api, scopes, settings, pages,dependencies,themes,actions,resources,pageReads,uiSlots);
        }
        JSONObject rule = obj.getJSONObject("rule");
        if (rule.length() != 3 || !"trackChanged".equals(rule.get("event")) ||
                !"toast".equals(rule.get("action"))) throw new JSONException("Unsupported rule");
        return new AddonPackage(id, name, version, string(rule, "message", 120), null, runtime, obj.toString(), api, scopes, settings, pages,dependencies,themes,actions,resources,pageReads,uiSlots);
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

package app.spicetify.extension.spotify.addons;

import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/** Native trust boundary for every value returned by the untrusted isolate. */
final class ScriptResult {
    final String toast, log;
    final JSONObject storage;
    final boolean skip;
    final String play,transport;
    final Integer volume;
    private ScriptResult(String toast, String log, JSONObject storage, boolean skip, String play,Integer volume,String transport) {
        this.toast = toast; this.log = log; this.storage = storage; this.skip = skip; this.play=play;this.volume=volume;this.transport=transport;
    }
    static JSONObject validateStorage(JSONObject data) throws JSONException {
        if (data.length() > 32 || data.toString().getBytes(StandardCharsets.UTF_8).length > 8192)
            throw new JSONException("Storage quota exceeded");
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = data.get(key);
            if (!key.matches("[A-Za-z0-9_.-]{1,48}") || !(value instanceof String) || ((String)value).length() > 512)
                throw new JSONException("Invalid storage entry");
        }
        return data;
    }
    static ScriptResult parse(AddonPackage addon, String raw) throws JSONException {
        if (raw == null || raw.length() > 16384) throw new JSONException("Invalid result size");
        JSONObject obj = StrictJson.object(raw,32768);
        if (obj.length() != (addon.api >= 8 ? 7 : addon.api >= 6 ? 6 : addon.api >= 4 ? 5 : addon.api == 3 ? 4 : 3)) throw new JSONException("Invalid result");
        boolean skip = false;
        if (addon.api >= 3) {
            Object command = obj.get("skip");
            if (!(command instanceof Boolean)) throw new JSONException("Invalid playback command");
            skip = (Boolean)command;
            if (skip && !addon.permissions.contains("player.skip")) throw new JSONException("Playback permission denied");
        }
        String play="";
        if(addon.api>=4){
            play=text(obj,"play",80);
            if(!play.isEmpty() && (!addon.permissions.contains("player.play") || !play.matches("spotify:(playlist|album):[A-Za-z0-9]{22}")))throw new JSONException("Invalid play context");
            if(skip && !play.isEmpty())throw new JSONException("One playback command per event");
        }
        Integer volume=null;
        if(addon.api>=6&&!obj.isNull("volume")){
            Object v=obj.get("volume");
            if(!(v instanceof Integer)||((Integer)v)<0||((Integer)v)>1000||!addon.permissions.contains("volume.write"))
                throw new JSONException("Invalid volume request");
            if(skip||!play.isEmpty())throw new JSONException("One native command per event");
            volume=(Integer)v;
        }
        if(addon.api>=6&&!obj.has("volume"))throw new JSONException("Missing volume result");
        String transport=addon.api>=8?text(obj,"transport",addon.api>=20?256:addon.api>=19?160:addon.api>=15?100:addon.api>=14?64:24):"";
        if(!transport.isEmpty()){
            boolean allowed=addon.permissions.contains("player.transport")&&transport.matches("pause|resume|previous|seek:[0-9]{1,9}");
            if(addon.api>=14&&addon.permissions.contains("ui.pages")){
                allowed|=addon.permissions.contains("native.options.write")&&transport.matches("(shuffle|repeatContext|repeatTrack):(true|false)");
                allowed|=addon.permissions.contains("native.queue.add")&&transport.matches("queueAdd:spotify:track:[A-Za-z0-9]{22}");
            }
            if(addon.api>=15&&addon.permissions.contains("native.queue.edit")&&addon.permissions.contains("native.queue")&&addon.permissions.contains("ui.pages")){
                allowed|=transport.matches("queueRemove:(0|-?[1-9][0-9]{0,18}):(0|[1-5]?[0-9]|6[0-3]):spotify:track:[A-Za-z0-9]{22}")||transport.matches("queueMove:(0|-?[1-9][0-9]{0,18}):(0|[1-5]?[0-9]|6[0-3]):(0|[1-5]?[0-9]|6[0-3]):spotify:track:[A-Za-z0-9]{22}");
            }
            if(addon.api>=16&&addon.permissions.contains("playlist.add")&&addon.permissions.contains("playlist.read")&&addon.permissions.contains("ui.pages"))allowed|=transport.matches("playlistAdd:spotify:playlist:[A-Za-z0-9]{22}:spotify:track:[A-Za-z0-9]{22}");
            if(addon.api>=19&&addon.permissions.contains("playlist.edit")&&addon.permissions.contains("playlist.read")&&addon.permissions.contains("native.pages.read")&&addon.permissions.contains("ui.pages"))allowed|=transport.matches("(playlistRemove|playlistMoveEnd):(0|[1-9][0-9]{0,4}|100000):spotify:track:[A-Za-z0-9]{22}:[a-f0-9]{64}");
            if(addon.api>=20&&addon.permissions.contains("playlist.edit")&&addon.permissions.contains("playlist.read")&&addon.permissions.contains("native.pages.read")&&addon.permissions.contains("ui.pages"))allowed|=transport.matches("playlistMoveBefore:(0|[1-9][0-9]{0,4}|100000):spotify:track:[A-Za-z0-9]{22}:[a-f0-9]{64}:(0|[1-9][0-9]{0,4}|100000):spotify:track:[A-Za-z0-9]{22}:[a-f0-9]{64}");
            if(addon.api>=21&&addon.permissions.contains("playlist.create")&&addon.permissions.contains("ui.pages")&&transport.startsWith("playlistCreate:")){
                String name=transport.substring("playlistCreate:".length());
                allowed|=name.length()>=1&&name.length()<=80&&name.equals(name.trim())&&name.codePoints().anyMatch(c->!Character.isWhitespace(c)&&!Character.isSpaceChar(c));
            }
            if(!allowed||skip||!play.isEmpty()||volume!=null)throw new JSONException("Invalid transport command");
        }
        String toast = text(obj, "toast", 120);
        String log = text(obj, "log", 240);
        JSONObject data = validateStorage(obj.getJSONObject("storage"));
        if (!addon.permissions.contains("notifications.show") && !toast.isEmpty() ||
                !addon.permissions.contains("logs.write") && !log.isEmpty() ||
                !addon.permissions.contains("storage.local") && data.length() != 0)
            throw new JSONException("Permission denied");
        return new ScriptResult(toast, log, data, skip, play,volume,transport);
    }
    private static String text(JSONObject obj, String key, int max) throws JSONException {
        Object value = obj.get(key);
        if (!(value instanceof String) || ((String)value).length() > max || ((String)value).matches("(?s).*\\p{C}.*"))
            throw new JSONException("Invalid " + key);
        return (String)value;
    }
}

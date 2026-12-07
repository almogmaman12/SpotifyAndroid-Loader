package app.spicetify.extension.spotify.addons;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;

/** Synthetic fixtures only, with the same permission boundaries as installed add-ons. */
public final class PreviewFixture {
    private PreviewFixture(){}
    public static List<String> events(AddonPackage addon){
        List<String> events=new ArrayList<>();events.add("trackChanged");
        if(addon.api>=4)events.add("contextChanged");
        if(addon.api>=5){events.add("startup");if(addon.permissions.contains("events.timer"))events.add("timer");}
        if(addon.api>=6)events.add("occurrenceChanged");
        if(addon.api>=7&&addon.permissions.contains("ui.pages"))
            for(AddonPage page:addon.pages)for(AddonPage.Row row:page.rows)
                if("action".equals(row.type)&&!events.contains("pageAction:"+row.key))events.add("pageAction:"+row.key);
        if(addon.api>=9&&addon.permissions.contains("events.playback")){
            if(addon.permissions.contains("timeline.read"))events.add("playbackChanged");
            if(addon.permissions.contains("queue.read"))events.add("queueChanged");
        }
        if(addon.api>=13&&addon.permissions.contains("events.nativeState")&&addon.permissions.contains("native.state"))events.add("nativeStateChanged");
        if(addon.api>=11&&addon.permissions.contains("ui.actions"))for(AddonAction action:addon.actions)events.add("surfaceAction:"+action.key);
        return events;
    }
    static JSONObject settings(AddonPackage addon)throws JSONException{
        JSONObject result=new JSONObject();
        for(AddonSetting setting:addon.settings)result.put(setting.key,setting.defaultValue);
        return result;
    }
    static JSONObject input(AddonPackage addon,String event)throws JSONException{
        if(!events(addon).contains(event))throw new JSONException("Unsupported preview event");
        String uri="spotify:track:0000000000000000000001",context="spotify:playlist:0000000000000000000001";
        JSONObject t=new JSONObject().put("uri",uri).put("name","Synthetic song").put("artist","Synthetic artist").put("album","Synthetic album").put("artistUris",new JSONArray());
        if(addon.api>=4)t.put("contextUri",context).put("trackChanged","trackChanged".equals(event)).put("contextChanged","contextChanged".equals(event));
        if(addon.api>=5)t.put("event",event.startsWith("surfaceAction:")?"surfaceAction":event.startsWith("pageAction:")?"pageAction":event.equals("playbackChanged")||event.equals("queueChanged")?"mediaChanged":event.equals("timer")||event.equals("startup")||event.equals("nativeStateChanged")?event:"state");
        if(addon.api>=6)t.put("trackUid","synthetic-occurrence").put("occurrenceChanged","occurrenceChanged".equals(event));
        if(event.startsWith("pageAction:"))t.put("actionKey",event.substring("pageAction:".length()));
        if(event.startsWith("surfaceAction:"))for(AddonAction action:addon.actions)if(action.key.equals(event.substring("surfaceAction:".length()))){
            String target=action.surface.equals("home")?"":action.surface.equals("playlist")?context:action.surface.equals("artist")?"spotify:artist:0000000000000000000001":action.surface.equals("album")?"spotify:album:0000000000000000000001":uri;
            t.put("actionKey",action.key).put("surface",action.surface).put("targetUri",target);
        }
        if(addon.api>=9&&addon.permissions.contains("events.playback")){
            if(addon.permissions.contains("timeline.read"))t.put("playbackChanged","playbackChanged".equals(event));
            if(addon.permissions.contains("queue.read"))t.put("queueChanged","queueChanged".equals(event));
        }
        if(addon.api>=8&&addon.permissions.contains("timeline.read"))t.put("timeline",new JSONObject().put("positionMs",12000).put("durationMs",180000).put("state","playbackChanged".equals(event)?"paused":"playing").put("local",true).put("actions",new JSONArray().put("pause").put("resume").put("previous").put("seek")).put("source","androidMediaSession"));
        if(addon.api>=8&&addon.permissions.contains("queue.read"))t.put("queue",new JSONObject().put("items",new JSONArray().put(new JSONObject().put("uri",uri).put("title","Synthetic song").put("artist","Synthetic artist").put("active",true))).put("total",1).put("truncated",false).put("source","androidMediaSession"));
        if(addon.api>=6&&addon.permissions.contains("volume.read"))t.put("volume",new JSONObject().put("current",5).put("min",0).put("max",15).put("fixed",false).put("scope","androidMedia"));
        if(addon.api>=12&&addon.permissions.contains("native.state"))t.put("nativeState",new JSONObject().put("source","spotifyContextPlayer").put("positionMs",12000).put("durationMs",180000).put("playing",!event.equals("nativeStateChanged")).put("paused",event.equals("nativeStateChanged")).put("buffering",false).put("shuffle",true).put("repeatContext",JSONObject.NULL).put("repeatTrack",false));
        if(addon.api>=12&&addon.permissions.contains("native.queue")&&event.startsWith("pageAction:"))t.put("nativeQueue",new JSONObject().put("source","spotifyContextPlayer").put("current",uri).put("revision","1").put("next",new JSONArray().put("spotify:track:0000000000000000000002")).put("previous",new JSONArray()).put("nextCount",1).put("previousCount",0).put("truncated",false));
        if(addon.api>=17&&addon.permissions.contains("network.get")&&event.startsWith("pageAction:")&&NetworkResource.forAction(addon,event.substring("pageAction:".length()))!=null)t.put("networkResponse","{\"preview\":true}");
        if(addon.api>=18&&event.startsWith("pageAction:")){
            NativePageRead read=NativePageRead.forAction(addon,event.substring("pageAction:".length()));
            if(read!=null){int offset=read.offset(settings(addon));String kind=read.source.equals("library")?"album":"track";
                t.put("nativeListPage",new JSONObject().put("source",read.source).put("uri",read.source.equals("playlist")?context:JSONObject.NULL).put("offset",offset).put("limit",read.limit).put("total",offset+1).put("nextOffset",JSONObject.NULL).put("items",new JSONArray().put(new JSONObject().put("uri","spotify:"+kind+":0000000000000000000001").put("kind",kind).put("name",JSONObject.NULL))));
                if(addon.api>=19&&addon.permissions.contains("playlist.edit")&&read.source.equals("playlist"))t.getJSONObject("nativeListPage").getJSONArray("items").getJSONObject(0).put("editToken","0".repeat(64));}
        }
        // Unavailable native data remains absent: don't fake playlist/library shapes or availability.
        if(addon.api>=22&&addon.permissions.contains("lyrics.read")&&event.startsWith("pageAction:"))t.put("lyricsLine",new JSONObject().put("source","spotifyRenderedLyrics").put("startMs",1000).put("nextStartMs",3000).put("positionMs",2000).put("text","Synthetic sample line"));
        return t;
    }
    static JSONObject output(ScriptResult result,String event)throws JSONException{
        return new JSONObject().put("preview",true).put("event",event).put("storage",result.storage)
            .put("log",result.log).put("toast",result.toast).put("requestedSkip",result.skip)
            .put("requestedPlay",result.play).put("requestedVolume",result.volume==null?JSONObject.NULL:result.volume)
            .put("requestedTransport",result.transport).put("commandsApplied",false);
    }
}

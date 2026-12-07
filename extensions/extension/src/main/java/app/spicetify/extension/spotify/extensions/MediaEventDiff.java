package app.spicetify.extension.spotify.extensions;
import org.json.JSONObject;

/** A bounded snapshot diff, not a claim about exact native seek or shuffle/repeat transitions. */
final class MediaEventDiff {
    static final int PLAYBACK=1,QUEUE=2;
    private String identity,playback,queue;
    void clear(){identity=null;playback=null;queue=null;}
    int accept(String id,JSONObject sample){
        if(sample==null){clear();return 0;}
        JSONObject timeline=sample.optJSONObject("timeline"),items=sample.optJSONObject("queue");
        String nextPlayback=timeline==null?null:timeline.optString("state",null);
        String nextQueue=items==null?null:items.toString();
        int changed=0;
        if(id.equals(identity)){
            if(playback!=null&&nextPlayback!=null&&!playback.equals(nextPlayback))changed|=PLAYBACK;
            if(queue!=null&&nextQueue!=null&&!queue.equals(nextQueue))changed|=QUEUE;
        }
        identity=id;playback=nextPlayback;queue=nextQueue;
        return changed;
    }
}

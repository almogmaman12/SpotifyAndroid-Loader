package app.spicetify.extension.spotify.extensions;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A bounded scan of the core's filtered playable playlist order, not the shuffled playback queue. */
final class PlaylistScan {
    static final int PAGE=64, CAP=512;
    private final String uri;
    private final List<String> tracks=new ArrayList<>();
    private int total=-1;
    private boolean incomplete, loading;
    PlaylistScan(String uri){this.uri=uri;}
    int size(){return tracks.size();}
    boolean accept(Esperanto.PlaylistPage page){
        if(total>=0 && total!=page.length){incomplete=true;return false;}
        total=page.length;loading|=page.loading;
        if(page.length<0||page.loading||page.uris.size()>PAGE){incomplete=true;return false;}
        for(String track:page.uris){
            if(tracks.size()>=CAP){incomplete=true;break;}
            // Keep every slot, including unexpected values, to avoid shifting indices.
            tracks.add(track!=null && track.matches("spotify:track:[A-Za-z0-9]{22}")?track:"");
        }
        if(tracks.size()>total){incomplete=true;return false;}
        if(tracks.size()<total && page.uris.size()!=PAGE){incomplete=true;return false;}
        return !incomplete && tracks.size()<total && tracks.size()<CAP;
    }
    boolean complete(){return !incomplete && total>=0 && tracks.size()==total && !loading;}
    JSONObject snapshot(String playing)throws JSONException{
        int index=-1,count=0;
        for(int i=0;i<tracks.size();i++)if(playing.equals(tracks.get(i))){index=i;count++;}
        // A partial scan cannot establish uniqueness, and duplicate URIs cannot identify the occurrence.
        String status=count>1?"ambiguous":!complete()?"incomplete":count==0?"notFound":"unique";
        JSONArray first=new JSONArray(),all=new JSONArray();
        for(int i=0;i<tracks.size();i++){String item=tracks.get(i);all.put(item.isEmpty()?JSONObject.NULL:item);if(i<32 && !item.isEmpty())first.put(item);}
        return new JSONObject().put("uri",uri).put("total",Math.max(total,0)).put("loading",loading)
                .put("tracks",first).put("scanned",tracks.size()).put("complete",complete())
                .put("position",status.equals("unique")?index+1:JSONObject.NULL)
                .put("positionStatus",status).put("order","playablePlaylist")
                .put("previous",status.equals("unique") && index>0 && !tracks.get(index-1).isEmpty()?tracks.get(index-1):JSONObject.NULL)
                .put("next",status.equals("unique") && index+1<tracks.size() && !tracks.get(index+1).isEmpty()?tracks.get(index+1):JSONObject.NULL)
                .put("scan",new JSONObject().put("tracks",all).put("total",Math.max(total,0)).put("complete",complete()));
    }
}

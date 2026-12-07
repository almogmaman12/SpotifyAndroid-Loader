package app.spicetify.extension.spotify.extensions;

import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Bounded, deduplicated Your Library results. Offsets count response rows, not unique URIs. */
final class LibraryScan {
    static final int PAGE=64,CAP=256;
    private final Map<String,Esperanto.LibrarySource> items=new LinkedHashMap<>();
    private int offset,total=-1;
    private boolean loading,complete,stopped;
    int offset(){return offset;}
    boolean accept(Esperanto.Library page){
        if(stopped)return false;
        loading|=page.loading;
        if(page.loading||page.rows>PAGE||page.rows<0||(total>=0&&page.total>=0&&page.total!=total)){stopped=true;return false;}
        if(page.total>=0)total=page.total;
        for(Esperanto.LibrarySource row:page.sources){
            if(row.uri==null||!row.uri.matches("spotify:(playlist|album|artist):[A-Za-z0-9]{22}"))continue;
            if(!items.containsKey(row.uri)&&items.size()<CAP)items.put(row.uri,row);
        }
        offset+=page.rows;
        complete=page.remaining==0||(total>=0&&offset>=total);
        stopped=complete||offset>=CAP||page.rows<PAGE;
        return !stopped;
    }
    JSONObject snapshot()throws JSONException{
        JSONArray out=new JSONArray();
        for(Esperanto.LibrarySource row:items.values()){
            String name=row.name==null?"":row.name.substring(0,Math.min(row.name.length(),256));
            out.put(new JSONObject().put("uri",row.uri).put("name",name).put("kind",row.artist?"artist":row.album?"album":"playlist")
                    .put("trackCount",row.trackCount<0?JSONObject.NULL:row.trackCount));
        }
        return new JSONObject().put("items",out).put("loading",loading).put("limit",CAP)
                .put("scanned",offset).put("total",total<0?JSONObject.NULL:total).put("complete",complete);
    }
}

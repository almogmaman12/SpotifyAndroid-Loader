package app.spicetify.extension.spotify.addons;
import java.util.*;
import org.json.*;

/** A single explicit page read, with offset taken from a native integer setting. */
public final class NativePageRead {
    public final String action,source,offsetKey;
    public final int limit;
    private NativePageRead(String action,String source,String offsetKey,int limit){this.action=action;this.source=source;this.offsetKey=offsetKey;this.limit=limit;}
    static List<NativePageRead> parse(JSONArray rows,List<AddonPage> pages,List<AddonSetting> settings,Set<String> scopes,List<NetworkResource> resources)throws JSONException{
        if(rows.length()<1||rows.length()>3)throw new JSONException("One to three native page reads required");
        Set<String> actions=new HashSet<>(),seen=new HashSet<>();
        for(AddonPage p:pages)for(AddonPage.Row r:p.rows)if("action".equals(r.type))actions.add(r.key);
        List<NativePageRead> out=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(row.length()!=4||!(row.get("action") instanceof String)||!(row.get("source") instanceof String)||!(row.get("offsetKey") instanceof String)||!(row.get("limit") instanceof Integer))throw new JSONException("Invalid native page read");
            String action=row.getString("action"),source=row.getString("source"),key=row.getString("offsetKey");
            int limit=row.getInt("limit");
            String scope="playlist".equals(source)?"playlist.read":"library".equals(source)?"library.read":"likedSongs".equals(source)?"library.tracks":null;
            if(scope==null||!scopes.contains(scope)||!actions.contains(action)||!seen.add(action)||limit<1||limit>64)throw new JSONException("Invalid native page source or action");
            for(NetworkResource r:resources)if(r.action.equals(action))throw new JSONException("Network and native page actions must be separate");
            boolean valid=false;
            for(AddonSetting s:settings)if(s.key.equals(key)&&("number".equals(s.type)||"slider".equals(s.type))&&s.min>=0)valid=true;
            if(!valid)throw new JSONException("Offset must reference a nonnegative integer setting");
            out.add(new NativePageRead(action,source,key,limit));
        }
        return out;
    }
    public static NativePageRead forAction(AddonPackage addon,String action){for(NativePageRead r:addon.pageReads)if(r.action.equals(action))return r;return null;}
    /** Library and Liked Songs are account collections, not a current-playback context. */
    public boolean usesCurrentPlaylist(){return "playlist".equals(source);}

    public int offset(JSONObject settings)throws JSONException{
        Object value=settings.get(offsetKey);
        if(!(value instanceof Integer)||(Integer)value<0||(Integer)value>100000)throw new JSONException("Invalid page offset");
        return (Integer)value;
    }
}

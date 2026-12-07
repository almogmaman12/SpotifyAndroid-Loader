package app.spicetify.extension.spotify.addons;

import java.util.*;
import org.json.*;

/** Bounded host-rendered native surface actions. No arbitrary view or callback objects. */
public final class AddonAction {
    public final String key,label,surface;
    private AddonAction(String key,String label,String surface){this.key=key;this.label=label;this.surface=surface;}
    static List<AddonAction> parse(JSONArray array)throws JSONException{return parse(array,11);}
    static List<AddonAction> parse(JSONArray array,int api)throws JSONException{
        if(array.length()<1||array.length()>4)throw new JSONException("Provide one to four surface actions");
        List<AddonAction> out=new ArrayList<>();Set<String> keys=new HashSet<>();
        for(int i=0;i<array.length();i++){
            JSONObject row=array.getJSONObject(i);
            if(row.length()!=3||!(row.get("key") instanceof String)||!(row.get("label") instanceof String)||!(row.get("surface") instanceof String))throw new JSONException("Invalid surface action fields");
            String key=row.getString("key"),label=row.getString("label"),surface=row.getString("surface");
            if(!key.matches("[A-Za-z0-9_.-]{1,48}")||!keys.add(key)||label.trim().isEmpty()||label.length()>60||label.matches("(?s).*\\p{C}.*")||
                !Arrays.asList("track","artist","playlist","home","nowPlaying").contains(surface)&&!(api>=17&&"album".equals(surface)))throw new JSONException("Invalid surface action");
            out.add(new AddonAction(key,label,surface));
        }
        return Collections.unmodifiableList(out);
    }
    public static boolean validTarget(String surface,String uri){
        if(uri==null)return false;
        switch(surface){
            case "home":return uri.isEmpty();
            case "track":case "nowPlaying":return uri.matches("spotify:track:[A-Za-z0-9]{22}");
            case "artist":return uri.matches("spotify:artist:[A-Za-z0-9]{22}");
            case "playlist":return uri.matches("spotify:playlist:[A-Za-z0-9]{22}");
            case "album":return uri.matches("spotify:album:[A-Za-z0-9]{22}");
            default:return false;
        }
    }
}

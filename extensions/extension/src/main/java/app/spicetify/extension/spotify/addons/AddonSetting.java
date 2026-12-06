package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Native-rendered, bounded settings; packages cannot render arbitrary Android views. */
public final class AddonSetting {
    public final String key,label,type;
    public final Object defaultValue;
    private AddonSetting(String key,String label,String type,Object value){
        this.key=key;this.label=label;this.type=type;this.defaultValue=value;
    }
    public boolean valid(Object value){
        return "toggle".equals(type) ? value instanceof Boolean :
                value instanceof String && ((String)value).length()<=120 &&
                        !((String)value).matches("(?s).*\\p{C}.*");
    }
    static List<AddonSetting> parse(JSONArray array) throws JSONException{
        if(array.length()>8)throw new JSONException("Maximum eight settings");
        Set<String> seen=new HashSet<>();
        List<AddonSetting> result=new ArrayList<>();
        for(int i=0;i<array.length();i++){
            JSONObject obj=array.getJSONObject(i);
            String key=obj.getString("key"),label=obj.getString("label"),type=obj.getString("type");
            if(obj.length()!=4 || !(obj.get("key") instanceof String) || !(obj.get("label") instanceof String) ||
                    !key.matches("[A-Za-z0-9_.-]{1,48}") || !seen.add(key) || label.trim().isEmpty() || label.length()>80 ||
                    label.matches("(?s).*\\p{C}.*") || !("toggle".equals(type)||"text".equals(type)))
                throw new JSONException("Invalid setting");
            AddonSetting setting=new AddonSetting(key,label,type,obj.get("default"));
            if(!setting.valid(setting.defaultValue))throw new JSONException("Invalid setting default");
            result.add(setting);
        }
        return result;
    }
}

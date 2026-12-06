package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Native-rendered, bounded settings; packages cannot render arbitrary Android views. */
public final class AddonSetting {
    public final String key,label,type,section;
    public final Object defaultValue;
    public final int min,max;
    public final List<String> options;
    private AddonSetting(String key,String label,String type,Object value,String section,int min,int max,List<String> options){
        this.key=key;this.label=label;this.type=type;this.defaultValue=value;this.section=section;
        this.min=min;this.max=max;this.options=Collections.unmodifiableList(options);
    }
    private static boolean safeText(Object value,int limit,boolean empty){
        return value instanceof String && ((String)value).length()<=limit &&
                (empty || !((String)value).trim().isEmpty()) && !((String)value).matches("(?s).*\\p{C}.*");
    }
    public boolean valid(Object value){
        switch(type){
            case "toggle":return value instanceof Boolean;
            case "text":return safeText(value,120,true);
            case "number":case "slider":return value instanceof Integer && (Integer)value>=min && (Integer)value<=max;
            case "select":return value instanceof String && options.contains(value);
            case "color":return value instanceof String && ((String)value).matches("#[0-9a-fA-F]{6}");
            default:return false;
        }
    }
    static List<AddonSetting> parse(JSONArray array) throws JSONException{
        if(array.length()>8)throw new JSONException("Maximum eight settings");
        Set<String> seen=new HashSet<>();
        List<AddonSetting> result=new ArrayList<>();
        for(int i=0;i<array.length();i++){
            JSONObject obj=array.getJSONObject(i);
            String key=obj.getString("key"),label=obj.getString("label"),type=obj.getString("type");
            if(!(obj.get("key") instanceof String)||!safeText(obj.get("label"),80,false)||
                    !key.matches("[A-Za-z0-9_.-]{1,48}")||!seen.add(key))throw new JSONException("Invalid setting");
            String section="";
            int count=4,min=0,max=0;
            List<String> options=new ArrayList<>();
            if(obj.has("section")){
                if(!safeText(obj.get("section"),40,false))throw new JSONException("Invalid section");
                section=obj.getString("section");count++;
            }
            switch(type){
                case "toggle":case "text":case "color":break;
                case "number":case "slider":
                    if(!(obj.get("min") instanceof Integer)||!(obj.get("max") instanceof Integer))throw new JSONException("Expected integer bounds");
                    min=obj.getInt("min");max=obj.getInt("max");count+=2;
                    if(min < -100000 || max > 100000 || min>=max || (long)max-min>10000)throw new JSONException("Invalid bounds");
                    break;
                case "select":
                    JSONArray values=obj.getJSONArray("options");count++;
                    if(values.length()<2||values.length()>16)throw new JSONException("Use 2–16 choices");
                    for(int j=0;j<values.length();j++){
                        Object value=values.get(j);
                        if(!safeText(value,80,false)||options.contains(value))throw new JSONException("Invalid choice");
                        options.add((String)value);
                    }
                    break;
                default:throw new JSONException("Invalid setting type");
            }
            if(obj.length()!=count)throw new JSONException("Unexpected setting fields");
            AddonSetting setting=new AddonSetting(key,label,type,obj.get("default"),section,min,max,options);
            if(!setting.valid(setting.defaultValue))throw new JSONException("Invalid setting default");
            result.add(setting);
        }
        return result;
    }
}

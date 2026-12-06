package app.spicetify.extension.spotify.addons;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Declarative native pages, limited to static text and existing setting controls. */
public final class AddonPage {
    public final String title;
    public final List<Row> rows;
    public static final class Row {
        public final String label,text,key;
        Row(String label,String text,String key){this.label=label;this.text=text;this.key=key;}
    }
    private AddonPage(String title,List<Row> rows){this.title=title;this.rows=Collections.unmodifiableList(rows);}
    private static String field(JSONObject obj,String key,int max)throws JSONException{
        Object value=obj.get(key);
        if(!(value instanceof String)||((String)value).trim().isEmpty()||((String)value).length()>max||
                ((String)value).matches("(?s).*\\p{C}.*"))throw new JSONException("Invalid page text");
        return (String)value;
    }
    static List<AddonPage> parse(JSONArray array,List<AddonSetting> settings)throws JSONException{
        if(array.length()>3)throw new JSONException("Maximum three pages");
        Set<String> keys=new HashSet<>(),titles=new HashSet<>();
        for(AddonSetting setting:settings)keys.add(setting.key);
        List<AddonPage> pages=new ArrayList<>();
        for(int i=0;i<array.length();i++){
            JSONObject page=array.getJSONObject(i);
            String title=field(page,"title",60);
            JSONArray rows=page.getJSONArray("rows");
            if(page.length()!=2||!titles.add(title)||rows.length()==0||rows.length()>8)throw new JSONException("Invalid page");
            List<Row> result=new ArrayList<>();
            for(int j=0;j<rows.length();j++){
                JSONObject row=rows.getJSONObject(j);
                String type=field(row,"type",12);
                if("info".equals(type) && row.length()==3)result.add(new Row(field(row,"label",80),field(row,"text",240),""));
                else if("setting".equals(type)&&row.length()==2){
                    String key=field(row,"key",48);
                    if(!keys.contains(key))throw new JSONException("Unknown page setting");
                    result.add(new Row("","",key));
                }else throw new JSONException("Unknown page row");
            }
            pages.add(new AddonPage(title,result));
        }
        return pages;
    }
}

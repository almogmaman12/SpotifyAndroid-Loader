package app.spicetify.extension.spotify.addons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Same-repository dependencies only. No implicit download or cross-addon code execution. */
public final class AddonDependency {
    public final String id,path;
    public final int minVersion,maxVersion;
    private AddonDependency(String id,String path,int min,int max){
        this.id=id;this.path=path;this.minVersion=min;this.maxVersion=max;
    }
    static List<AddonDependency> parse(String owner,JSONArray array)throws JSONException{
        if(array.length()>4)throw new JSONException("Maximum four dependencies");
        List<AddonDependency> result=new ArrayList<>();HashSet<String> ids=new HashSet<>();
        for(int i=0;i<array.length();i++){
            JSONObject row=array.getJSONObject(i);
            if(row.length()!=4||!(row.get("id") instanceof String)||!(row.get("path") instanceof String)||
                    !(row.get("minVersion") instanceof Integer)||!(row.get("maxVersion") instanceof Integer))
                throw new JSONException("Invalid dependency fields");
            String id=row.getString("id"),path=row.getString("path");
            int min=row.getInt("minVersion"),max=row.getInt("maxVersion");
            if(!id.matches("[a-z0-9][a-z0-9._-]{0,63}")||id.equals(owner)||!ids.add(id)||
                    path.length()>256||!path.matches("(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\\.json")||min<1||max<min)
                throw new JSONException("Invalid dependency identity or version range");
            result.add(new AddonDependency(id,path,min,max));
        }
        return Collections.unmodifiableList(result);
    }
}

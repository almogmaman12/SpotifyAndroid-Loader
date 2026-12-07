package app.spicetify.extension.spotify.addons;

import java.util.Set;
import java.util.TreeSet;
import org.json.JSONException;
import org.json.JSONObject;

/** Read-only comparison of reviewed local draft against an installed package. Never activates a draft. */
public final class DraftComparison {
    private DraftComparison(){}
    public static String describe(AddonPackage installed,AddonPackage draft)throws JSONException{
        if(installed==null||draft==null||!installed.id.equals(draft.id))throw new IllegalArgumentException("Package IDs must match");
        Set<String> added=new TreeSet<>(draft.permissions),removed=new TreeSet<>(installed.permissions);
        added.removeAll(installed.permissions);removed.removeAll(draft.permissions);
        JSONObject before=new JSONObject(installed.json()),after=new JSONObject(draft.json());
        StringBuilder changed=new StringBuilder();
        for(String field:new String[]{"name","api","runtime","version","script","rule","settings","pages","dependencies","themes","actions","resources","pageReads"}){
            if(!java.util.Objects.equals(before.optString(field,""),after.optString(field,""))){
                if(changed.length()>0)changed.append(", ");changed.append(field);
            }
        }
        return "Package: "+draft.id+"\nInstalled: v"+installed.version+" / API "+installed.api+
            "\nDraft: v"+draft.version+" / API "+draft.api+
            "\nVersion: "+(draft.version>installed.version?"Newer":draft.version==installed.version?"Same version":"Older")+
            "\nAdded permissions: "+(added.isEmpty()?"None":android.text.TextUtils.join(", ",added))+
            "\nRemoved permissions: "+(removed.isEmpty()?"None":android.text.TextUtils.join(", ",removed))+
            "\nChanged manifest sections: "+(changed.length()==0?"None":changed.toString())+
            "\n\nComparison only. The draft is not authenticated by the installed source and cannot replace it. Publish and review an immutable update separately.";
    }
}

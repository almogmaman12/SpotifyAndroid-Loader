package app.spicetify.extension.spotify.addons;

import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

/** Temporary approval for script-only edits of one synthetic preview manifest and event. */
public final class LivePreviewApproval {
    public final String event;
    private final String manifest;
    private final AtomicBoolean active=new AtomicBoolean(true);
    public LivePreviewApproval(AddonPackage pkg,String event)throws JSONException{
        if(pkg.script==null||!PreviewFixture.events(pkg).contains(event))throw new JSONException("Unsupported synthetic event");
        this.event=event;manifest=withoutScript(pkg);
    }
    private static String withoutScript(AddonPackage pkg)throws JSONException{
        JSONObject json=new JSONObject(pkg.json());json.remove("script");return json.toString();
    }
    public boolean active(){return active.get();}
    public void cancel(){active.set(false);}
    public boolean allows(AddonPackage pkg){
        try{return active()&&pkg.script!=null&&manifest.equals(withoutScript(pkg))&&PreviewFixture.events(pkg).contains(event);}
        catch(JSONException e){return false;}
    }
}

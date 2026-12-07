package app.spicetify.extension.spotify.addons;
import android.os.Build;
import androidx.javascriptengine.JavaScriptSandbox;

/** Non-invasive availability check. Required feature limits are checked by the real runtime. */
public final class SandboxAvailability {
    private SandboxAvailability(){}
    public static String problem(){
        if(Build.VERSION.SDK_INT<26)return "JavaScript add-ons require Android 8 or newer";
        try{return JavaScriptSandbox.isSupported()?null:"Android System WebView does not support the JavaScript sandbox";}
        catch(RuntimeException|LinkageError unavailable){return "JavaScript sandbox availability could not be established";}
    }
}

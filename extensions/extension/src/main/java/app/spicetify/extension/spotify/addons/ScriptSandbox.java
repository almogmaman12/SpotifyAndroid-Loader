package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.os.Build;
import androidx.annotation.RequiresApi;
import androidx.javascriptengine.IsolateStartupParameters;
import androidx.javascriptengine.JavaScriptIsolate;
import androidx.javascriptengine.JavaScriptSandbox;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.JSONObject;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** No WebView interface, native callbacks, network or file APIs are exposed. */
@RequiresApi(26)
final class ScriptSandbox {
    private ScriptSandbox() {}

    static String program(String script, String uri) {
        // A fresh isolate per event; only one plain-string output crosses the boundary.
        return "(function(){'use strict';\n" +
                "const listeners=[]; let output=''; const track=Object.freeze({uri:" +
                JSONObject.quote(uri) + "});\n" +
                "const Spotify=Object.freeze({Events:Object.freeze({on(event,fn){" +
                "if(event!=='trackChanged'||typeof fn!=='function'||listeners.length>=8)throw Error('Invalid listener');" +
                "listeners.push(fn);}}),Player:Object.freeze({currentTrack:()=>track})," +
                "Notifications:Object.freeze({toast(text){if(typeof text!=='string'||text.length>120)throw Error('Invalid toast');output=text;}})});\n" +
                "(function(Spotify){'use strict';\n" + script + "\n})(Spotify);\n" +
                "for(const fn of listeners) fn(track); return output;})()";
    }

    static String evaluate(Context context, String script, String uri) throws Exception {
        if (Build.VERSION.SDK_INT < 26 || !JavaScriptSandbox.isSupported())
            throw new IllegalStateException("Android System WebView does not support JavaScript sandbox");
        ListenableFuture<JavaScriptSandbox> connection = JavaScriptSandbox.createConnectedInstanceAsync(context);
        JavaScriptSandbox sandbox;
        try {
            sandbox = connection.get(5, TimeUnit.SECONDS);
        } catch (TimeoutException | InterruptedException error) {
            // Close even if the connection completes concurrently with timeout.
            connection.addListener(() -> {
                try { connection.get().close(); } catch (Exception ignored) { }
            }, Runnable::run);
            connection.cancel(true);
            throw error;
        }
        try (JavaScriptSandbox closeSandbox = sandbox) {
            if (!sandbox.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_ISOLATE_MAX_HEAP_SIZE) ||
                    !sandbox.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_ISOLATE_TERMINATION))
                throw new IllegalStateException("WebView lacks required sandbox limits");
            IsolateStartupParameters params = new IsolateStartupParameters();
            params.setMaxHeapSizeBytes(16 * 1024 * 1024);
            params.setMaxEvaluationReturnSizeBytes(4096);
            try (JavaScriptIsolate isolate = sandbox.createIsolate(params)) {
                String result = isolate.evaluateJavaScriptAsync(program(script, uri)).get(1, TimeUnit.SECONDS);
                return validateResult(result);
            }
        }
    }

    static String validateResult(String result) {
        if (result == null || result.length() > 120 || result.matches("(?s).*\\p{C}.*"))
            throw new IllegalArgumentException("Invalid JavaScript notification");
        return result;
    }
}

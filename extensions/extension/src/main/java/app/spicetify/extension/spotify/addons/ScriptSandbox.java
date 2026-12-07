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

    private static String run(Context context, String program) throws Exception {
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
            params.setMaxEvaluationReturnSizeBytes(32768);
            try (JavaScriptIsolate isolate = sandbox.createIsolate(params)) {
                return isolate.evaluateJavaScriptAsync(program).get(1, TimeUnit.SECONDS);
            }
        }
    }

    static String programV2(AddonPackage addon, JSONObject track, JSONObject storage) {
        return programModern(addon,track,storage,new JSONObject());
    }

    static String programModern(AddonPackage addon, JSONObject track, JSONObject storage, JSONObject settings) {
        // All inputs are quoted strings parsed as data; capture builtins before calling the script.
        // Native validation remains authoritative even if the script tampers with its JS environment.
        return "(function(){'use strict'; const parse=JSON.parse, stringify=JSON.stringify;" +
                "const track=Object.freeze(parse(" + JSONObject.quote(track.toString()) + "));" +
                "Object.freeze(track.artistUris); if(track.playlist){Object.freeze(track.playlist.tracks);Object.freeze(track.playlist);} if(track.playlistScan){Object.freeze(track.playlistScan.tracks);Object.freeze(track.playlistScan);} if(track.library){for(const item of track.library.items)Object.freeze(item);Object.freeze(track.library.items);Object.freeze(track.library);} if(track.extendedLibrary){for(const item of track.extendedLibrary.items)Object.freeze(item);Object.freeze(track.extendedLibrary.items);Object.freeze(track.extendedLibrary);} if(track.likedTracks){Object.freeze(track.likedTracks.tracks);Object.freeze(track.likedTracks);} if(track.volume)Object.freeze(track.volume); if(track.nativeState)Object.freeze(track.nativeState); if(track.lyricsLine)Object.freeze(track.lyricsLine); if(track.nativeListPage){for(const item of track.nativeListPage.items)if(item)Object.freeze(item);Object.freeze(track.nativeListPage.items);Object.freeze(track.nativeListPage);} if(track.nativeQueue){Object.freeze(track.nativeQueue.next);Object.freeze(track.nativeQueue.previous);Object.freeze(track.nativeQueue);} if(track.timeline){Object.freeze(track.timeline.actions);Object.freeze(track.timeline);} if(track.queue){for(const item of track.queue.items)Object.freeze(item);Object.freeze(track.queue.items);Object.freeze(track.queue);} const data=Object.assign(Object.create(null),parse(" +
                JSONObject.quote(storage.toString()) + ")); let toast='',log='',skip=false,play='',volume=null,transport=''; const listeners=[];" +
                "const deny=()=>{throw Error('Permission denied')};" +
                "const queueEdit=(key,rev,from,to,uri)=>{if(track.event!=='pageAction'||transport||skip||play||volume!==null)throw Error('Explicit single page action required');if(typeof rev!=='string'||!/^(0|-?[1-9][0-9]{0,18})$/.test(rev)||(rev[0]==='-'?rev.length===20&&rev.slice(1)>'9223372036854775808':rev.length===19&&rev>'9223372036854775807')||!Number.isInteger(from)||from<0||from>63||typeof uri!=='string'||!/^spotify:track:[A-Za-z0-9]{22}$/.test(uri)||(key==='queueMove'&&(!Number.isInteger(to)||to<0||to>63||from===to)))throw Error('Invalid queue edit');transport=key+':'+rev+':'+from+':'+(key==='queueMove'?to+':':'')+uri;};" +
                "const reviewedRow=(n,u,t)=>Number.isInteger(n)&&n>=0&&n<=100000&&typeof u==='string'&&/^spotify:track:[A-Za-z0-9]{22}$/.test(u)&&typeof t==='string'&&/^[a-f0-9]{64}$/.test(t);" +
                "const playlistBefore=(n,u,t,b,v,w)=>{if(track.event!=='pageAction'||transport||skip||play||volume!==null)throw Error('Explicit single page action required');if(!reviewedRow(n,u,t)||!reviewedRow(b,v,w)||n===b)throw Error('Invalid reviewed playlist move');transport='playlistMoveBefore:'+n+':'+u+':'+t+':'+b+':'+v+':'+w;};" +
                "const playlistCreate=name=>{if(track.event!=='pageAction'||transport||skip||play||volume!==null)throw Error('Explicit single page action required');if(typeof name!=='string'||name.length>80||!name.trim()||name!==name.trim()||/[\\x00-\\x1f\\x7f]/.test(name))throw Error('Invalid playlist name');transport='playlistCreate:'+name;};" +
                "const playlistEdit=(op,n,u,t)=>{if(track.event!=='pageAction'||transport||skip||play||volume!==null)throw Error('Explicit single page action required');if(!Number.isInteger(n)||n<0||n>100000||typeof u!=='string'||!/^spotify:track:[A-Za-z0-9]{22}$/.test(u)||typeof t!=='string'||!/^[a-f0-9]{64}$/.test(t))throw Error('Invalid reviewed playlist row');transport=op+':'+n+':'+u+':'+t;};" +
                "const playlistAdd=(p,u)=>{if(track.event!=='pageAction'||transport||skip||play||volume!==null)throw Error('Explicit single page action required');if(typeof p!=='string'||!/^spotify:playlist:[A-Za-z0-9]{22}$/.test(p)||p!==track.contextUri||typeof u!=='string'||!/^spotify:track:[A-Za-z0-9]{22}$/.test(u))throw Error('Invalid playlist append');transport='playlistAdd:'+p+':'+u;};" +
                "const nativeRequest=(key,v)=>{if(track.event!=='pageAction')throw Error('Explicit page action required');if(transport||skip||play||volume!==null)throw Error('One native command per event');if(key==='queueAdd'?typeof v!=='string'||!/^spotify:track:[A-Za-z0-9]{22}$/.test(v):typeof v!=='boolean')throw Error('Invalid native request');transport=key+':'+v;};" +
                "const config=Object.assign(Object.create(null),parse(" + JSONObject.quote(settings.toString()) + "));" +
                "const key=k=>{if(typeof k!=='string'||! /^[A-Za-z0-9_.-]{1,48}$/.test(k))throw Error('Invalid key');};" +
                "const Spotify=Object.freeze({Events:Object.freeze({on(e,f){if((e!=='trackChanged'"+(addon.api>=4?"&&e!=='contextChanged'":"")+(addon.api>=5?"&&e!=='startup'"+(addon.permissions.contains("events.timer")?"&&e!=='timer'":""):"")+(addon.api>=6?"&&e!=='occurrenceChanged'":"")+(addon.api>=7&&addon.permissions.contains("ui.pages")?"&&e!=='pageAction'":"")+(addon.api>=11&&addon.permissions.contains("ui.actions")?"&&e!=='surfaceAction'":"")+(addon.api>=13&&addon.permissions.contains("events.nativeState")&&addon.permissions.contains("native.state")?"&&e!=='nativeStateChanged'":"")+(addon.api>=9&&addon.permissions.contains("events.playback")?(addon.permissions.contains("timeline.read")?"&&e!=='playbackChanged'":"")+(addon.permissions.contains("queue.read")?"&&e!=='queueChanged'":""):"")+")||typeof f!=='function'||listeners.length>=8)throw Error('Invalid listener');listeners.push([e,f]);}})," +
                "Player:Object.freeze({currentTrack:()=>track" + (addon.api >= 3 ? ",skipNext:" +
                (addon.permissions.contains("player.skip") ? "()=>{skip=true;}" : "deny") : "") +
                (addon.api>=4?",state:()=>Object.freeze({track,contextUri:track.contextUri||null}),playContext:" + (addon.permissions.contains("player.play")?"u=>{if(typeof u!=='string')throw Error('Invalid URI');play=u;}":"deny"):"") +
                (addon.api>=12?",nativeState:"+(addon.permissions.contains("native.state")?"()=>track.nativeState||null":"deny"):"") +
                (addon.api>=14?",setShuffle:"+(addon.permissions.contains("native.options.write")?"v=>nativeRequest(\'shuffle\',v)":"deny")+",setRepeatContext:"+(addon.permissions.contains("native.options.write")?"v=>nativeRequest(\'repeatContext\',v)":"deny")+",setRepeatTrack:"+(addon.permissions.contains("native.options.write")?"v=>nativeRequest(\'repeatTrack\',v)":"deny"):"") +
                (addon.api>=8?",timeline:"+(addon.permissions.contains("timeline.read")?"()=>track.timeline||null":"deny")+
                ",pause:"+(addon.permissions.contains("player.transport")?"()=>{transport='pause';}":"deny")+
                ",resume:"+(addon.permissions.contains("player.transport")?"()=>{transport='resume';}":"deny")+
                ",previous:"+(addon.permissions.contains("player.transport")?"()=>{transport='previous';}":"deny")+
                ",seek:"+(addon.permissions.contains("player.transport")?"n=>{if(!Number.isInteger(n)||n<0||n>999999999)throw Error('Invalid seek');transport='seek:'+n;}":"deny"):"") + "})," +
                (addon.api>=8?"Queue:Object.freeze({snapshot:"+(addon.permissions.contains("queue.read")?"()=>track.queue||null":"deny")+(addon.api>=12?",nativeSnapshot:"+(addon.permissions.contains("native.queue")?"()=>track.nativeQueue||null":"deny"):"")+(addon.api>=14?",add:"+(addon.permissions.contains("native.queue.add")?"u=>nativeRequest('queueAdd',u)":"deny"):"")+(addon.api>=15?",remove:"+(addon.permissions.contains("native.queue.edit")?"(index,revision,uri)=>queueEdit('queueRemove',revision,index,null,uri)":"deny")+",move:"+(addon.permissions.contains("native.queue.edit")?"(from,to,revision,uri)=>queueEdit('queueMove',revision,from,to,uri)":"deny"):"")+"}),":"") +
                (addon.api >= 3 ? "Settings:Object.freeze({get:k=>config[k]??null})," : "") +
                (addon.api>=4?"Playlists:Object.freeze({current:"+ (addon.permissions.contains("playlist.read")?"()=>track.playlist||null":"deny")+
                (addon.api>=5?",page:"+(addon.permissions.contains("playlist.read")?"(offset=0,limit=32)=>{if(!Number.isInteger(offset)||offset<0||!Number.isInteger(limit)||limit<1||limit>64)throw Error('Invalid page');const p=track.playlistScan;if(!p||offset>=p.tracks.length)return null;return Object.freeze({offset,tracks:Object.freeze(p.tracks.slice(offset,offset+limit)),total:p.total,complete:p.complete});}":"deny"):"")+(addon.api>=16?",addTrack:"+(addon.permissions.contains("playlist.add")?"(p,u)=>playlistAdd(p,u)":"deny"):"")+(addon.api>=19?",removeReviewed:"+(addon.permissions.contains("playlist.edit")?"(n,u,t)=>playlistEdit('playlistRemove',n,u,t)":"deny")+",moveReviewedToEnd:"+(addon.permissions.contains("playlist.edit")?"(n,u,t)=>playlistEdit('playlistMoveEnd',n,u,t)":"deny"):"")+(addon.api>=20?",moveReviewedBefore:"+(addon.permissions.contains("playlist.edit")?"(n,u,t,b,v,w)=>playlistBefore(n,u,t,b,v,w)":"deny"):"")+(addon.api>=21?",create:"+(addon.permissions.contains("playlist.create")?"name=>playlistCreate(name)":"deny"):"")+"}),":"") +
                (addon.api>=5?"Library:Object.freeze({snapshot:"+(addon.permissions.contains("library.read")?"()=>track.library||null":"deny")+
                (addon.api>=6?",extended:"+(addon.permissions.contains("library.read")?"()=>track.extendedLibrary||null":"deny")+
                ",likedSongs:"+(addon.permissions.contains("library.tracks")?"()=>track.likedTracks||null":"deny"):"")+"}),":"") +
                (addon.api>=6?"Volume:Object.freeze({get:"+(addon.permissions.contains("volume.read")?"()=>track.volume||null":"deny")+
                ",set:"+(addon.permissions.contains("volume.write")?"n=>{if(!Number.isInteger(n)||n<0||n>1000)throw Error('Invalid volume');volume=n;}":"deny")+"}),":"") +
                (addon.api>=22?"Lyrics:Object.freeze({currentLine:"+(addon.permissions.contains("lyrics.read")?"()=>track.event==='pageAction'?track.lyricsLine||null:null":"deny")+"}),":"") +
                (addon.api>=18?"Lists:Object.freeze({page:"+(addon.permissions.contains("native.pages.read")?"()=>track.event==='pageAction'?track.nativeListPage||null:null":"deny")+"}),":"") +
                (addon.api>=17?"Network:Object.freeze({response:"+(addon.permissions.contains("network.get")?"()=>track.event==='pageAction'&&typeof track.networkResponse==='string'?track.networkResponse:null":"deny")+"}),":"") +
                "Notifications:Object.freeze({toast:" + (addon.permissions.contains("notifications.show") ?
                "s=>{if(typeof s!=='string'||s.length>120)throw Error('Invalid toast');toast=s;}" : "deny") + "})," +
                "Storage:Object.freeze({" + (addon.permissions.contains("storage.local") ?
                "get(k){key(k);return data[k]??null;},set(k,v){key(k);if(typeof v!=='string'||v.length>512)throw Error('Invalid value');data[k]=v;},remove(k){key(k);delete data[k];}" :
                "get:deny,set:deny,remove:deny") + "})," +
                "Logs:Object.freeze({info:" + (addon.permissions.contains("logs.write") ?
                "s=>{if(typeof s!=='string'||s.length>240)throw Error('Invalid log');log=s;}" : "deny") + "})});" +
                "(function(Spotify){'use strict';\n" + addon.script + "\n})(Spotify);" +
                "for(const [e,fn] of listeners) if(e==='trackChanged' ? track.trackChanged!==false : e==='contextChanged' ? track.contextChanged===true : e==='startup' ? track.event==='startup' : e==='occurrenceChanged' ? track.occurrenceChanged===true : e==='pageAction' ? track.event==='pageAction' : e==='surfaceAction' ? track.event==='surfaceAction' : e==='playbackChanged' ? track.event==='mediaChanged'&&track.playbackChanged===true : e==='queueChanged' ? track.event==='mediaChanged'&&track.queueChanged===true : e==='nativeStateChanged' ? track.event==='nativeStateChanged' : e==='timer' && track.event==='timer') fn(track); return stringify({toast,log,storage:data" + (addon.api >= 3 ? ",skip" : "") + (addon.api>=4?",play":"") + (addon.api>=6?",volume":"") + (addon.api>=8?",transport":"") + "});})()";
    }

    static ScriptResult evaluate(Context context, AddonPackage addon, JSONObject track, JSONObject storage, JSONObject settings) throws Exception {
        if (addon.api == 1) {
            String toast = validateResult(run(context, program(addon.script, track.getString("uri"))));
            return ScriptResult.parse(addon, new JSONObject().put("toast", toast).put("log", "").put("storage", new JSONObject()).toString());
        }
        return ScriptResult.parse(addon, run(context, programModern(addon, track, storage, settings)));
    }

    static String validateResult(String result) {
        if (result == null || result.length() > 120 || result.matches("(?s).*\\p{C}.*"))
            throw new IllegalArgumentException("Invalid JavaScript notification");
        return result;
    }
}

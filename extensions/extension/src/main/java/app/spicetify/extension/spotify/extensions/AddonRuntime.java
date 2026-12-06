package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.ScriptDispatcher;
import app.spicetify.extension.spotify.addons.UpdateCenter;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;

/** Rules and isolated JavaScript events on the existing bridge. */
public final class AddonRuntime {
    private static final PlayerBridge.StateListener LISTENER = AddonRuntime::onState;
    private static volatile long generation;
    private static Context context;
    private static List<AddonStore.Entry> active = new ArrayList<>();
    private static String lastTrack, lastContext;
    private static String cachedPlaylistUri;
    private static JSONObject cachedPlaylist;
    private static PlaylistScan cachedScan;
    private static long cachedAt;
    private static boolean playlistBusy;
    private static JSONObject cachedLibrary;
    private static long libraryAt;
    private static boolean libraryBusy;
    private static final java.util.Set<String> started=new java.util.HashSet<>();
    private static boolean timerScheduled;
    private static long lastToast = -3000;
    private static long lastSkip = -30000;
    private AddonRuntime() {}

    public static void reload(Context supplied) {
        Context app = supplied.getApplicationContext();
        PlayerBridge.post(() -> {
            generation++;
            PlayerBridge.removeStateListener(LISTENER);
            active = new ArrayList<>();
            lastTrack = null; lastContext=null;
            cachedPlaylist=null; cachedScan=null; cachedPlaylistUri=null;
            cachedLibrary=null;
            context = app;
            try {
                if (!InstalledPatches.extensions()) return;
                AddonStore store = new AddonStore(app);
                store.retireDevelopmentFixtures();
                if (store.safeMode()) return;
                UpdateCenter.start(app);
                for (AddonStore.Entry entry : store.list()) if (entry.enabled) active.add(entry);
                if (!active.isEmpty()) PlayerBridge.addStateListener(LISTENER);
                if(!timerScheduled && active.stream().anyMatch(e->e.addon.api>=5 && e.addon.permissions.contains("events.timer"))){
                    timerScheduled=true;PlayerBridge.postDelayed(AddonRuntime::timer,60000);
                }
            } catch (RuntimeException failure) {
                active.clear();
                Log.w("SpotifyAndroid", "Add-on runtime disabled", failure);
            }
        });
    }

    /** Native authority: only a current, explicitly enabled package may skip the current track. */
    public static void requestSkip(Context app, AddonStore.Entry entry, String track, java.util.function.BooleanSupplier current) {
        PlayerBridge.post(()->{
            try {
                if(!current.getAsBoolean() || !entry.addon.permissions.contains("player.skip") ||
                        !new AddonStore(app).isCurrent(entry) || !InstalledPatches.extensions())return;
                Esperanto.PlayerState state=PlayerBridge.lastState();
                long now=SystemClock.elapsedRealtime();
                if(state==null || state.advertisement || state.episode || !track.equals(state.trackUri) || now-lastSkip<30000)return;
                lastSkip=now;
                PlayerBridge.call(Esperanto.CONTEXT_PLAYER,"SkipNext",Esperanto.skipNext(),new PlayerBridge.Result(){
                    @Override public void done(byte[] body){
                        try{if(Esperanto.parseResult(body)!=Esperanto.OK)Log.w("SpotifyAndroid","Spotify refused add-on skip");}
                        catch(Exception e){Log.w("SpotifyAndroid","Could not read skip result",e);}
                    }
                    @Override public void failed(String reason){Log.w("SpotifyAndroid","Add-on skip failed: "+reason);}
                });
            }catch(RuntimeException e){Log.w("SpotifyAndroid","Add-on skip rejected",e);}
        });
    }

    public static void requestPlay(Context app,AddonStore.Entry entry,String track,String destination,java.util.function.BooleanSupplier current){
        PlayerBridge.post(()->{
            try{
                if(!current.getAsBoolean() || !entry.addon.permissions.contains("player.play") ||
                        !new AddonStore(app).isCurrent(entry) || !InstalledPatches.extensions() ||
                        !destination.matches("spotify:(playlist|album):[A-Za-z0-9]{22}"))return;
                Esperanto.PlayerState state=PlayerBridge.lastState();
                long now=SystemClock.elapsedRealtime();
                if(state==null || state.advertisement || state.episode || !track.equals(state.trackUri) || now-lastSkip<30000)return;
                lastSkip=now;
                PlayerBridge.call(Esperanto.CONTEXT_PLAYER,"Play",Esperanto.playContext(destination,null),new PlayerBridge.Result(){
                    public void done(byte[] body){
                        try{if(Esperanto.parseResult(body)!=Esperanto.OK)Log.w("SpotifyAndroid","Spotify refused play context");}
                        catch(Exception e){Log.w("SpotifyAndroid","Could not read play response",e);}
                    }
                    public void failed(String reason){Log.w("SpotifyAndroid","Play context failed: "+reason);}
                });
            }catch(RuntimeException e){Log.w("SpotifyAndroid","Play context rejected",e);}
        });
    }

    /** A single asynchronous, bounded playlist snapshot. It never blocks the bridge. */
    private static void dispatch(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        if(scripts.stream().anyMatch(e->e.addon.api>=5 && e.addon.permissions.contains("library.read"))){
            withLibrary(app,scripts,track,ticket,contextUri);return;
        }
        dispatchPlaylist(app,scripts,track,ticket,contextUri);
    }

    private static void dispatchPlaylist(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        if(scripts.stream().anyMatch(e->e.addon.api>=5 && e.addon.permissions.contains("playlist.read"))){
            dispatchScan(app,scripts,track,ticket,contextUri);return;
        }
        java.util.function.BooleanSupplier current=()->ticket==generation && InstalledPatches.extensions();
        boolean needsPlaylist=scripts.stream().anyMatch(e->e.addon.permissions.contains("playlist.read"));
        if(!needsPlaylist || contextUri==null || !contextUri.matches("spotify:playlist:[A-Za-z0-9]{22}")){
            ScriptDispatcher.dispatch(app,scripts,track,current);return;
        }
        if(contextUri.equals(cachedPlaylistUri) && cachedPlaylist!=null && SystemClock.elapsedRealtime()-cachedAt<60000){
            try{track.put("playlist",cachedPlaylist);}catch(JSONException ignored){}
            ScriptDispatcher.dispatch(app,scripts,track,current);return;
        }
        if(playlistBusy){ScriptDispatcher.dispatch(app,scripts,track,current);return;}
        playlistBusy=true;
        java.util.concurrent.atomic.AtomicBoolean finished=new java.util.concurrent.atomic.AtomicBoolean();
        Runnable finish=()->{
            if(!finished.compareAndSet(false,true))return;
            playlistBusy=false;
            if(current.getAsBoolean() && contextUri.equals(lastContext) && track.optString("uri").equals(lastTrack))
                ScriptDispatcher.dispatch(app,scripts,track,current);
        };
        PlayerBridge.postDelayed(finish,3000);
        PlayerBridge.call(Esperanto.PLAYLIST,"Get",Esperanto.playlistGet(contextUri,0,32),new PlayerBridge.Result(){
            public void done(byte[] body){
                if(finished.get())return;
                try{
                    Esperanto.PlaylistPage page=Esperanto.parsePlaylistGet(body);
                    JSONArray uris=new JSONArray();
                    for(String uri:page.uris)if(uris.length()<32 && uri.matches("spotify:track:[A-Za-z0-9]{22}"))uris.put(uri);
                    JSONObject snapshot=new JSONObject().put("uri",contextUri).put("total",page.length).put("loading",page.loading).put("tracks",uris);
                    if(current.getAsBoolean()){
                        cachedPlaylistUri=contextUri;cachedPlaylist=snapshot;cachedScan=null;cachedAt=SystemClock.elapsedRealtime();
                        track.put("playlist",snapshot);
                    }
                }catch(Exception e){Log.w("SpotifyAndroid","Playlist snapshot failed",e);}
                finish.run();
            }
            public void failed(String reason){finish.run();}
        });
    }

    private static void dispatchScan(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        java.util.function.BooleanSupplier current=()->ticket==generation && InstalledPatches.extensions();
        if(contextUri==null || !contextUri.matches("spotify:playlist:[A-Za-z0-9]{22}")){
            ScriptDispatcher.dispatch(app,scripts,track,current);return;
        }
        if(contextUri.equals(cachedPlaylistUri) && cachedScan!=null && SystemClock.elapsedRealtime()-cachedAt<60000){
            addScan(track,cachedScan);
            ScriptDispatcher.dispatch(app,scripts,track,current);return;
        }
        if(playlistBusy){ScriptDispatcher.dispatch(app,scripts,track,current);return;}
        playlistBusy=true;
        PlaylistScan scan=new PlaylistScan(contextUri);
        java.util.concurrent.atomic.AtomicBoolean finished=new java.util.concurrent.atomic.AtomicBoolean();
        Runnable finish=()->{
            if(!finished.compareAndSet(false,true))return;
            playlistBusy=false;
            if(!current.getAsBoolean() || !contextUri.equals(lastContext) || !track.optString("uri").equals(lastTrack))return;
            if(scan.complete()){cachedScan=scan;cachedPlaylistUri=contextUri;cachedAt=SystemClock.elapsedRealtime();cachedPlaylist=null;}
            addScan(track,scan);ScriptDispatcher.dispatch(app,scripts,track,current);
        };
        PlayerBridge.postDelayed(finish,5000);
        readPage(contextUri,scan,finished,()->current.getAsBoolean() && contextUri.equals(lastContext),finish);
    }
    private static void readPage(String uri,PlaylistScan scan,java.util.concurrent.atomic.AtomicBoolean finished,
                                 java.util.function.BooleanSupplier current,Runnable finish){
        if(finished.get())return;
        if(!current.getAsBoolean()){finish.run();return;}
        PlayerBridge.call(Esperanto.PLAYLIST,"Get",Esperanto.playlistGet(uri,scan.size(),PlaylistScan.PAGE),new PlayerBridge.Result(){
            public void done(byte[] body){
                if(finished.get())return;
                try{
                    if(scan.accept(Esperanto.parsePlaylistGet(body)))PlayerBridge.post(()->readPage(uri,scan,finished,current,finish));
                    else finish.run();
                }catch(Exception e){Log.w("SpotifyAndroid","Playlist scan failed",e);finish.run();}
            }
            public void failed(String reason){finish.run();}
        });
    }
    private static void addScan(JSONObject track,PlaylistScan scan){
        try{
            JSONObject snapshot=scan.snapshot(track.getString("uri"));
            track.put("playlistScan",snapshot.getJSONObject("scan"));snapshot.remove("scan");
            track.put("playlist",snapshot);
        }catch(JSONException e){Log.w("SpotifyAndroid","Playlist snapshot failed",e);}
    }

    private static void withLibrary(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        if(cachedLibrary!=null && SystemClock.elapsedRealtime()-libraryAt<300000){
            try{track.put("library",cachedLibrary);}catch(JSONException ignored){}
            dispatchPlaylist(app,scripts,track,ticket,contextUri);return;
        }
        if(libraryBusy){dispatchPlaylist(app,scripts,track,ticket,contextUri);return;}
        libraryBusy=true;
        java.util.concurrent.atomic.AtomicBoolean finished=new java.util.concurrent.atomic.AtomicBoolean();
        Runnable finish=()->{
            if(!finished.compareAndSet(false,true))return;
            libraryBusy=false;
            if(ticket==generation && InstalledPatches.extensions() && track.optString("uri").equals(lastTrack)
                    && java.util.Objects.equals(contextUri,lastContext))dispatchPlaylist(app,scripts,track,ticket,contextUri);
        };
        PlayerBridge.postDelayed(finish,3000);
        PlayerBridge.call(Esperanto.YOUR_LIBRARY,"All",Esperanto.yourLibraryPage(64),new PlayerBridge.Result(){
            public void done(byte[] body){
                if(finished.get())return;
                try{
                    Esperanto.Library library=Esperanto.parseYourLibrary(body);
                    JSONArray items=new JSONArray();
                    for(Esperanto.LibrarySource source:library.sources){
                        if(items.length()>=64)break;
                        if(source.uri==null || (!source.uri.matches("spotify:(playlist|album):[A-Za-z0-9]{22}") && !Esperanto.LIKED_SONGS.equals(source.uri)))continue;
                        items.put(new JSONObject().put("uri",source.uri).put("name",bounded(source.name))
                                .put("kind",source.album?"album":"playlist").put("trackCount",source.trackCount<0?JSONObject.NULL:source.trackCount));
                    }
                    JSONObject value=new JSONObject().put("items",items).put("loading",library.loading).put("limit",64);
                    if(ticket==generation){
                        if(!library.loading){cachedLibrary=value;libraryAt=SystemClock.elapsedRealtime();}
                        track.put("library",value);
                    }
                }catch(Exception e){Log.w("SpotifyAndroid","Library snapshot failed",e);}
                finish.run();
            }
            public void failed(String reason){finish.run();}
        });
    }

    private static JSONObject eventTrack(Esperanto.PlayerState state,String event,boolean changed,boolean contextChanged)throws JSONException{
        JSONArray artists=new JSONArray();
        for(String artist:state.artistUris)if(artists.length()<16)artists.put(bounded(artist));
        return new JSONObject().put("uri",state.trackUri).put("name",bounded(state.trackName))
                .put("artist",bounded(state.artistName)).put("album",bounded(state.albumName)).put("artistUris",artists)
                .put("contextUri",bounded(state.contextUri)).put("trackChanged",changed)
                .put("contextChanged",contextChanged).put("event",event);
    }

    /** Best-effort lifecycle events on an observed playable state, not Android boot or process shutdown. */
    private static void startup(Esperanto.PlayerState state){
        if(context==null)return;
        List<AddonStore.Entry> entries=new ArrayList<>();
        for(AddonStore.Entry entry:active){
            if(entry.addon.api>=5 && !started.contains(entry.source+"#"+entry.addon.id)
                    && new AddonStore(context).isCurrent(entry))entries.add(entry);
        }
        if(entries.isEmpty())return;
        try{
            long ticket=generation;
            if(ScriptDispatcher.dispatch(context,entries,eventTrack(state,"startup",false,false),()->ticket==generation && InstalledPatches.extensions())){
                for(AddonStore.Entry entry:entries)started.add(entry.source+"#"+entry.addon.id);
            }
        }catch(JSONException e){Log.w("SpotifyAndroid","Startup event failed",e);}
    }

    private static void timer(){
        timerScheduled=false;
        if(context==null || !InstalledPatches.extensions() || new AddonStore(context).safeMode())return;
        List<AddonStore.Entry> entries=new ArrayList<>();
        AddonStore store=new AddonStore(context);
        for(AddonStore.Entry entry:active)if(entry.addon.api>=5 && entry.addon.permissions.contains("events.timer") && store.isCurrent(entry))entries.add(entry);
        if(entries.isEmpty())return;
        timerScheduled=true;PlayerBridge.postDelayed(AddonRuntime::timer,60000);
        Esperanto.PlayerState state=PlayerBridge.lastState();
        if(state==null || state.advertisement || state.episode || state.trackUri==null || !state.trackUri.startsWith("spotify:track:"))return;
        try{dispatch(context,entries,eventTrack(state,"timer",false,false),generation,state.contextUri);}
        catch(JSONException e){Log.w("SpotifyAndroid","Timer event failed",e);}
    }

    private static String bounded(String value) { return value == null ? "" : value.substring(0, Math.min(value.length(), 256)); }

    private static void onState(Esperanto.PlayerState state) {
        String uri = state.trackUri;
        if (uri == null || state.advertisement || state.episode || !uri.startsWith("spotify:track:")) {
            lastTrack = null; lastContext=null;
            return;
        }
        String previous = lastTrack;
        boolean trackChanged=!uri.equals(lastTrack);
        boolean contextChanged=previous!=null && !java.util.Objects.equals(lastContext,state.contextUri);
        if(!trackChanged && !contextChanged){startup(state);return;}
        lastTrack=uri;lastContext=state.contextUri;
        // Establish baseline silently, then emit only on changes. Globally rate-limit notifications.
        long now = SystemClock.elapsedRealtime();
        if (previous == null){startup(state);return;}
        if(active.isEmpty())return;
        if (now - lastToast < 3000) return;
        lastToast = now;
        List<AddonStore.Entry> scripts = new ArrayList<>();
        for (AddonStore.Entry entry : active) if (entry.addon.script != null && (trackChanged || entry.addon.api>=4)) scripts.add(entry);
        long scriptTicket = generation;
        if (!scripts.isEmpty()) {
            try {
                JSONObject track=eventTrack(state,"state",trackChanged,contextChanged);
                dispatch(context,scripts,track,scriptTicket,state.contextUri);
            } catch (JSONException error) { Log.w("SpotifyAndroid", "Could not build track event", error); }
        }
        if(!trackChanged)return;
        StringBuilder text = new StringBuilder();
        List<String> ids = new ArrayList<>();
        for (AddonStore.Entry entry : active) {
            if (entry.addon.script != null) continue;
            if (text.length() != 0) text.append("\n");
            text.append(entry.addon.message);
            ids.add(entry.addon.id);
            if (text.length() >= 120) break;
        }
        if (ids.isEmpty()) return;
        String message = text.substring(0, Math.min(120, text.length()));
        long ticket = generation;
        Context app = context;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                if (ticket != generation || !InstalledPatches.extensions()) return;
                AddonStore store = new AddonStore(app);
                if (store.safeMode()) return;
                List<String> stillEnabled = new ArrayList<>();
                for (AddonStore.Entry entry : store.list()) if (entry.enabled) stillEnabled.add(entry.addon.id);
                if (!stillEnabled.containsAll(ids)) return;
                Toast.makeText(app, message, Toast.LENGTH_SHORT).show();
            } catch (RuntimeException failure) {
                Log.w("SpotifyAndroid", "Add-on notification failed", failure);
            }
        });
    }
}

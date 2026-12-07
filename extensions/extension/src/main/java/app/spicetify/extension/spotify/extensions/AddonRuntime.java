package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.AddonAction;
import app.spicetify.extension.spotify.addons.ScriptDispatcher;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import app.spicetify.extension.spotify.addons.NativePageRead;
import org.json.JSONArray;
import org.json.JSONException;

/** Rules and isolated JavaScript events on the existing bridge. */
public final class AddonRuntime {
    private static final PlayerBridge.StateListener LISTENER = AddonRuntime::onState;
    private static volatile long generation;
    private static Context context;
    private static List<AddonStore.Entry> active = new ArrayList<>();
    private static String lastTrack, lastContext, lastUid;
    private static JSONObject extendedLibrary,likedTracks;
    private static long extendedAt,likedAt;
    private static boolean extendedBusy,likedBusy;
    private static String cachedPlaylistUri;
    private static JSONObject cachedPlaylist;
    private static PlaylistScan cachedScan;
    private static long cachedAt;
    private static boolean playlistBusy;
    private static JSONObject cachedLibrary;
    private static long libraryAt;
    private static boolean libraryBusy;
    private static boolean timerScheduled;
    private static long lastToast = -3000;
    private static long lastSkip = -30000;
    private static long lastTransport=-30000;
    private static NativePlayerSnapshot lastNativeSnapshot;
    private static PageActionState lastNativeIdentity;
    private static long lastNativeEvent=-1000;
    private static final MediaSessionWatch MEDIA_WATCH=new MediaSessionWatch();
    private AddonRuntime() {}

    public static void reload(Context supplied) {
        Context app = supplied.getApplicationContext();
        PlayerBridge.post(() -> {
            generation++;
            MEDIA_WATCH.close();
            PlayerBridge.removeStateListener(LISTENER);
            active = new ArrayList<>();
            lastTrack = null; lastContext=null;lastUid=null;
            lastNativeSnapshot=null;lastNativeIdentity=null;
            cachedPlaylist=null; cachedScan=null; cachedPlaylistUri=null;
            cachedLibrary=null;extendedLibrary=null;likedTracks=null;
            context = app;
            try {
                if (!InstalledPatches.extensions()) return;
                AddonStore store = new AddonStore(app);
                store.retireDevelopmentFixtures();
                store.recoverInterruptedEvaluation();
                if (store.safeMode()) return;
                for (AddonStore.Entry entry : store.list()) if (store.isCurrent(entry)) active.add(entry);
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
    public static void requestSkip(Context app, AddonStore.Entry entry, String track,String uid, java.util.function.BooleanSupplier current) {
        PlayerBridge.post(()->{
            try {
                if(!current.getAsBoolean() || !entry.addon.permissions.contains("player.skip") ||
                        !new AddonStore(app).isCurrent(entry) || !InstalledPatches.extensions())return;
                Esperanto.PlayerState state=PlayerBridge.lastState();
                long now=SystemClock.elapsedRealtime();
                if(state==null || state.advertisement || state.episode || !track.equals(state.trackUri) || (!uid.isEmpty() && !uid.equals(bounded(state.trackUid))) || now-lastSkip<30000)return;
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

    public static void requestPlay(Context app,AddonStore.Entry entry,String track,String uid,String destination,java.util.function.BooleanSupplier current){
        PlayerBridge.post(()->{
            try{
                if(!current.getAsBoolean() || !entry.addon.permissions.contains("player.play") ||
                        !new AddonStore(app).isCurrent(entry) || !InstalledPatches.extensions() ||
                        !destination.matches("spotify:(playlist|album):[A-Za-z0-9]{22}"))return;
                Esperanto.PlayerState state=PlayerBridge.lastState();
                long now=SystemClock.elapsedRealtime();
                if(state==null || state.advertisement || state.episode || !track.equals(state.trackUri) || (!uid.isEmpty() && !uid.equals(bounded(state.trackUid))) || now-lastSkip<30000)return;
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

    /** Explicit native page action, bound to the observed playback identity and enabled revision. */
    private static long lastNativeQueue=-3000;
    private static boolean nativeQueueBusy;
    private static volatile String nativeQueueDiagnostic="No queue request in this process";
    public static String nativeQueueDiagnostic(){return nativeQueueDiagnostic;}
    public static String nativeStateDiagnostic(){
        try{
            Esperanto.PlayerState s=PlayerBridge.lastState();
            if(s==null||s.nativeSnapshot==null)return "No native state snapshot";
            JSONObject j=s.nativeSnapshot.json();if(j==null)return "No observed native fields";
            return "Position: "+(j.isNull("positionMs")?"missing":"present")+"; duration: "+(j.isNull("durationMs")?"missing":"present")+"; shuffle: "+(j.isNull("shuffle")?"missing":"present")+"; repeat context: "+(j.isNull("repeatContext")?"missing":"present")+"; repeat track: "+(j.isNull("repeatTrack")?"missing":"present");
        }catch(Exception e){return "Native state could not be inspected";}
    }
    public static void pageAction(Context supplied,AddonStore.Entry entry,String key,java.util.function.Consumer<Boolean> complete){
        Context app=supplied.getApplicationContext();
        Handler main=new Handler(Looper.getMainLooper());
        java.util.concurrent.atomic.AtomicBoolean reported=new java.util.concurrent.atomic.AtomicBoolean();
        java.util.function.Consumer<Boolean> report=ok->{
            if(reported.compareAndSet(false,true))main.post(()->complete.accept(ok));
        };
        PlayerBridge.post(()->{
            try{
                boolean declared=entry.addon.pages.stream().flatMap(page->page.rows.stream()).anyMatch(row->"action".equals(row.type)&&key.equals(row.key));
                if(!declared||entry.addon.api<7||!entry.addon.permissions.contains("ui.pages")||!InstalledPatches.extensions()||!new AddonStore(app).isCurrent(entry)){
                    report.accept(false);return;
                }
                Esperanto.PlayerState state=PlayerBridge.lastState();
                PageActionState identity=PageActionState.capture(state);
                NativePageRead read=NativePageRead.forAction(entry.addon,key);
                boolean accountRead=read!=null&&!read.usesCurrentPlaylist();
                if(identity==null&&!accountRead){report.accept(false);return;}
                long ticket=generation;
                java.util.function.BooleanSupplier current=()->ticket==generation&&InstalledPatches.extensions()
                    &&new AddonStore(app).isCurrent(entry)&&(accountRead||identity.matches(PlayerBridge.lastState()));
                // Do not attach a stale track, queue, session or write target to an account-only action.
                JSONObject event=(accountRead?new JSONObject().put("event","pageAction").put("uri","")
                    .put("name","").put("artist","").put("album","").put("artistUris",new JSONArray())
                    .put("trackChanged",false).put("contextChanged",false):eventTrack(state,"pageAction",false,false))
                    .put("actionKey",key);
                if(!accountRead)attachSession(app,java.util.Collections.singletonList(entry),event);
                if(read!=null){requestListPage(app,entry,state,event,current,report,read);}
                else if(entry.addon.api>=12&&entry.addon.permissions.contains("native.queue")){
                    requestNativeQueue(app,entry,state,event,current,report);
                }else report.accept(current.getAsBoolean()&&ScriptDispatcher.dispatch(app,java.util.Collections.singletonList(entry),event,current));
            }catch(Exception e){Log.w("SpotifyAndroid","Page action rejected",e);report.accept(false);}
        });
    }

    private static boolean listPageBusy;
    private static volatile String listPageDiagnostic="No list request in this process";
    public static String listPageDiagnostic(){return listPageDiagnostic;}
    private static String nativeFailure(String reason){
        if(PlayerBridge.NOT_CONNECTED.equals(reason))return "Player bridge disconnected";
        if("native request timeout".equals(reason))return "Request timed out";
        if(reason!=null&&reason.matches("status [0-9]{3}"))return "Service "+reason;
        return "Service unavailable";
    }
    private static long lastListPage=-3000;
    private static void requestListPage(Context app,AddonStore.Entry entry,Esperanto.PlayerState state,JSONObject event,
        java.util.function.BooleanSupplier current,java.util.function.Consumer<Boolean> report,NativePageRead read)throws Exception{
        int offset=read.offset(new AddonStore(app).settings(entry));
        String uri=read.usesCurrentPlaylist()?state.contextUri:"likedSongs".equals(read.source)?Esperanto.LIKED_SONGS:null;
        boolean library="library".equals(read.source);
        boolean editable="playlist".equals(read.source)&&entry.addon.api>=19&&entry.addon.permissions.contains("playlist.edit");
        java.util.function.BooleanSupplier still=()->{
            try{return current.getAsBoolean()&&offset==read.offset(new AddonStore(app).settings(entry));}
            catch(Exception e){return false;}
        };
        Runnable dispatch=()->{
            try{report.accept(still.getAsBoolean()&&ScriptDispatcher.dispatch(app,java.util.Collections.singletonList(entry),event,still));}
            catch(RuntimeException e){report.accept(false);}
        };
        long now=SystemClock.elapsedRealtime();
        if(listPageBusy||now-lastListPage<3000||!still.getAsBoolean()||
            (!library&&(uri==null||!uri.matches("spotify:playlist:[A-Za-z0-9]{22}")||"playlist".equals(read.source)&&Esperanto.isLikedSongs(uri)))){
            listPageDiagnostic=listPageBusy?"List request already in progress":now-lastListPage<3000?"List request cooldown":!still.getAsBoolean()?"Playback or add-on changed":"No supported current playlist context";
            dispatch.run();return;
        }
        listPageBusy=true;lastListPage=now;listPageDiagnostic="List request in progress";
        try{
            byte[] request=library?Esperanto.yourLibraryPage(offset,read.limit,true):editable?PlaylistEdit.rangeRequest(uri,offset,read.limit):Esperanto.playlistGet(uri,offset,read.limit);
            PlayerBridge.callBounded(library?Esperanto.YOUR_LIBRARY:Esperanto.PLAYLIST,library?"All":"Get",request,new PlayerBridge.Result(){
                public void done(byte[] body){
                    listPageBusy=false;
                    try{
                        if(still.getAsBoolean()){
                            JSONObject page=editable?PlaylistEdit.reviewPage(body,uri,offset,read.limit,PlaylistEdit.binding(entry)):NativeListPage.parse(body,read.source,"playlist".equals(read.source)?uri:null,offset,read.limit);
                            if(page!=null){event.put("nativeListPage",page);listPageDiagnostic="List response accepted";}
                            else listPageDiagnostic="List response rejected: incomplete, unavailable or incompatible";
                        }else listPageDiagnostic="Playback or add-on changed before response";
                    }catch(Exception e){listPageDiagnostic="Malformed list response";Log.w("SpotifyAndroid","Native list page unavailable");}
                    dispatch.run();
                }
                public void failed(String reason){listPageBusy=false;listPageDiagnostic=nativeFailure(reason);dispatch.run();}
            });
        }catch(RuntimeException e){listPageBusy=false;listPageDiagnostic="List request could not start";throw e;}
    }

    private static void requestNativeQueue(Context app,AddonStore.Entry entry,Esperanto.PlayerState state,JSONObject event,
        java.util.function.BooleanSupplier current,java.util.function.Consumer<Boolean> report){
        String uri=state.trackUri,uid=state.trackUid;
        Runnable dispatch=()->{
            try{report.accept(current.getAsBoolean()&&ScriptDispatcher.dispatch(app,java.util.Collections.singletonList(entry),event,current));}
            catch(RuntimeException e){Log.w("SpotifyAndroid","Native queue action rejected",e);report.accept(false);}
        };
        long now=SystemClock.elapsedRealtime();
        if(uid==null||uid.isEmpty()||nativeQueueBusy||now-lastNativeQueue<3000){
            nativeQueueDiagnostic=uid==null||uid.isEmpty()?"Current playback occurrence unavailable":nativeQueueBusy?"Queue request already in progress":"Queue request cooldown";
            dispatch.run();return;
        }
        nativeQueueBusy=true;lastNativeQueue=now;nativeQueueDiagnostic="Queue request in progress";
        try{
            PlayerBridge.readQueue(new PlayerBridge.Result(){
                public void done(byte[] body){
                    nativeQueueBusy=false;
                    try{
                        if(current.getAsBoolean()){
                            NativeQueueSnapshot.Result result=NativeQueueSnapshot.inspect(body,uri,uid);
                            nativeQueueDiagnostic=result.status;
                            event.put("nativeQueue",result.snapshot);
                        }else nativeQueueDiagnostic="Playback or add-on changed before response";
                    }catch(Exception e){nativeQueueDiagnostic="Malformed queue response";Log.w("SpotifyAndroid","Native queue snapshot unavailable");}
                    dispatch.run();
                }
                public void failed(String reason){nativeQueueBusy=false;nativeQueueDiagnostic="queue snapshot timeout".equals(reason)?"Queue response timed out":PlayerBridge.NOT_CONNECTED.equals(reason)?"Player bridge disconnected":reason!=null&&reason.matches("status [0-9]{3}")?"Queue service "+reason:"Queue service refused or unavailable";dispatch.run();}
            });
        }catch(RuntimeException e){nativeQueueBusy=false;nativeQueueDiagnostic="Queue request could not start";throw e;}
    }

    /** Explicit selected surface action. No playback command is admitted for this event type. */
    public static void surfaceAction(Context supplied,AddonStore.Entry entry,AddonAction action,String target,java.util.function.Consumer<Boolean> complete){
        Context app=supplied.getApplicationContext();
        PlayerBridge.post(()->{
            boolean accepted=false;
            try{
                if(entry.addon.api>=11&&entry.addon.permissions.contains("ui.actions")&&entry.addon.actions.contains(action)&&
                    AddonAction.validTarget(action.surface,target)&&NativeAddonSurfaces.enabled(app)&&
                    InstalledPatches.extensions()&&new AddonStore(app).isCurrent(entry)){
                    Esperanto.PlayerState state=PlayerBridge.lastState();
                    boolean playable=state!=null&&state.trackUri!=null&&!state.advertisement&&!state.episode&&state.trackUri.matches("spotify:track:[A-Za-z0-9]{22}");
                    if(!"nowPlaying".equals(action.surface)||playable&&target.equals(state.trackUri)){
                        long ticket=generation;
                        JSONObject event=playable?eventTrack(state,"surfaceAction",false,false):
                            new JSONObject().put("uri","").put("name","").put("artist","").put("album","").put("artistUris",new JSONArray()).put("trackChanged",false).put("contextChanged",false).put("event","surfaceAction");
                        event.put("actionKey",action.key).put("surface",action.surface).put("targetUri",target);
                        accepted=ScriptDispatcher.dispatch(app,java.util.Collections.singletonList(entry),event,()->ticket==generation&&NativeAddonSurfaces.enabled(app)&&InstalledPatches.extensions()&&
                            (!"nowPlaying".equals(action.surface)||currentTrackMatches(target)));
                    }
                }
            }catch(Exception e){Log.w("SpotifyAndroid","Surface action rejected",e);}
            final boolean ok=accepted;new Handler(Looper.getMainLooper()).post(()->complete.accept(ok));
        });
    }
    private static boolean currentTrackMatches(String uri){
        Esperanto.PlayerState state=PlayerBridge.lastState();
        return state!=null&&!state.advertisement&&!state.episode&&uri.equals(state.trackUri);
    }

    private static boolean nativeWriteBusy;
    private static long lastNativeWrite=-3000;
    public static void requestTransport(Context app,AddonStore.Entry entry,String uri,String uid,String command,java.util.function.BooleanSupplier current){
        if(NativeWriteRequest.scope(command)!=null){requestNativeWrite(app,entry,uri,uid,command,current);return;}
        PlayerBridge.post(()->{
            try{
                if(!current.getAsBoolean()||!InstalledPatches.extensions()||!entry.addon.permissions.contains("player.transport")||!new AddonStore(app).isCurrent(entry))return;
                Esperanto.PlayerState state=PlayerBridge.lastState();long now=SystemClock.elapsedRealtime();
                if(state==null||state.advertisement||state.episode||!uri.equals(state.trackUri)||(!uid.isEmpty()&&!uid.equals(bounded(state.trackUid)))||now-lastTransport<1000)return;
                lastTransport=now;
                if(MediaSessionBridge.transport(app,uri,command))lastSkip=now;
            }catch(Exception e){Log.w("SpotifyAndroid","Transport request refused",e);}
        });
    }
    private static void requestNativeWrite(Context app,AddonStore.Entry entry,String uri,String uid,String command,java.util.function.BooleanSupplier current){
        PlayerBridge.post(()->{
            try{
                String scope=NativeWriteRequest.scope(command);
                if(scope==null||entry.addon.api<14||!entry.addon.permissions.contains("ui.pages")||!entry.addon.permissions.contains(scope)
                    ||("native.queue.edit".equals(scope)&&(entry.addon.api<15||!entry.addon.permissions.contains("native.queue")))
                    ||("playlist.add".equals(scope)&&(entry.addon.api<16||!entry.addon.permissions.contains("playlist.read")))
                    ||("playlist.edit".equals(scope)&&(entry.addon.api<19||!entry.addon.permissions.contains("playlist.read")||!entry.addon.permissions.contains("native.pages.read")))
                    ||("playlist.create".equals(scope)&&entry.addon.api<21)
                    ||!current.getAsBoolean()||!InstalledPatches.extensions()||!new AddonStore(app).isCurrent(entry))return;
                Esperanto.PlayerState state=PlayerBridge.lastState();long now=SystemClock.elapsedRealtime();
                if(state==null||state.advertisement||state.episode||uid.isEmpty()||!uid.equals(bounded(state.trackUid))
                    ||!uri.equals(state.trackUri)||nativeWriteBusy||now-lastNativeWrite<3000||!MediaSessionBridge.local(app,uri))return;
                if(!current.getAsBoolean())return;
                if("playlist.add".equals(scope)&&!PlaylistAppend.matchesContext(command,state.contextUri))return;
                if("playlist.edit".equals(scope)){confirmPlaylistEdit(app,entry,uri,state.contextUri,command,current);return;}
                if("playlist.create".equals(scope)){confirmPlaylistCreate(app,entry,uri,command,current);return;}
                nativeWriteBusy=true;lastNativeWrite=now;
                try{
                    if("native.queue.edit".equals(scope)){
                        String rawUid=state.trackUid;
                        PlayerBridge.readQueue(new PlayerBridge.Result(){
                            public void done(byte[] body){
                                try{
                                    if(!current.getAsBoolean()||!MediaSessionBridge.local(app,uri)){nativeWriteBusy=false;return;}
                                    NativeWriteRequest request=NativeQueueEdit.build(body,uri,rawUid,command);
                                    if(request==null||!current.getAsBoolean()){nativeWriteBusy=false;return;}
                                    sendNativeWrite(request);
                                }catch(Exception e){nativeWriteBusy=false;Log.w("SpotifyAndroid","Queue edit rejected",e);}
                            }
                            public void failed(String reason){nativeWriteBusy=false;Log.w("SpotifyAndroid","Fresh queue unavailable");}
                        });
                    }else if("playlist.add".equals(scope)){
                        String playlist=state.contextUri;
                        PlayerBridge.callBounded(Esperanto.PLAYLIST,"Get",PlaylistAppend.permissionRequest(playlist),new PlayerBridge.Result(){
                            public void done(byte[] body){
                                try{
                                    if(!current.getAsBoolean()||!MediaSessionBridge.local(app,uri)||!PlaylistAppend.permitted(body,playlist)){
                                        nativeWriteBusy=false;return;
                                    }
                                    if(!current.getAsBoolean()){nativeWriteBusy=false;return;}
                                    PlayerBridge.callBounded(PlaylistAppend.SERVICE,"Modify",PlaylistAppend.build(command),new PlayerBridge.Result(){
                                        public void done(byte[] response){
                                            nativeWriteBusy=false;
                                            try{if(!PlaylistAppend.success(response))Log.w("SpotifyAndroid","Playlist append refused by Spotify");}
                                            catch(Exception e){Log.w("SpotifyAndroid","Playlist append result unavailable",e);}
                                        }
                                        public void failed(String reason){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist append failed or timed out");}
                                    });
                                }catch(Exception e){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist append rejected",e);}
                            }
                            public void failed(String reason){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist permission check unavailable");}
                        });
                    }else sendNativeWrite(NativeWriteRequest.build(command));
                }catch(RuntimeException e){nativeWriteBusy=false;throw e;}
            }catch(Exception e){Log.w("SpotifyAndroid","Native write request rejected",e);}
        });
    }

    private static boolean playlistPromptBusy;
    private static long lastPlaylistPrompt=-3000;
    private static long lastPlaylistCreate=-30000;
    private static void confirmPlaylistCreate(Context app,AddonStore.Entry entry,String playing,String command,java.util.function.BooleanSupplier current){
        String name=PlaylistCreate.name(command);long now=SystemClock.elapsedRealtime();
        if(name==null||entry.addon.api<21||playlistPromptBusy||now-lastPlaylistPrompt<3000||now-lastPlaylistCreate<30000)return;
        playlistPromptBusy=true;lastPlaylistPrompt=now;
        Handler main=new Handler(Looper.getMainLooper());
        main.post(()->{
            try{
                android.app.Activity activity=ActivityTracker.resumed();
                if(activity==null||activity.isFinishing()||activity.isDestroyed()||!current.getAsBoolean()){
                    PlayerBridge.post(()->playlistPromptBusy=false);return;
                }
                android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(activity).setTitle("Create an empty playlist?")
                    .setMessage(entry.addon.name+" requests a new playlist in your current Spotify account.\n\nName: "+name+"\n\nIt will use Spotify's normal visibility defaults. No tracks or other account settings will be changed.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Create",(d,w)->{
                        if(ActivityTracker.resumed()==activity&&!activity.isFinishing()&&!activity.isDestroyed())PlayerBridge.post(()->applyPlaylistCreate(app,entry,playing,command,current));
                    }).create();
                Runnable expire=dialog::dismiss;
                dialog.setOnDismissListener(d->{main.removeCallbacks(expire);PlayerBridge.post(()->playlistPromptBusy=false);});
                dialog.show();main.postDelayed(expire,30000);
            }catch(Exception e){PlayerBridge.post(()->playlistPromptBusy=false);}
        });
    }
    private static void applyPlaylistCreate(Context app,AddonStore.Entry entry,String playing,String command,java.util.function.BooleanSupplier current){
        try{
            String name=PlaylistCreate.name(command);long now=SystemClock.elapsedRealtime();
            if(name==null||entry.addon.api<21||!entry.addon.permissions.contains("playlist.create")||!entry.addon.permissions.contains("ui.pages")
                ||!current.getAsBoolean()||!new AddonStore(app).isCurrent(entry)||!MediaSessionBridge.local(app,playing)
                ||nativeWriteBusy||now-lastNativeWrite<3000||now-lastPlaylistCreate<30000)return;
            nativeWriteBusy=true;lastNativeWrite=now;lastPlaylistCreate=now;
            Handler main=new Handler(Looper.getMainLooper());
            java.util.function.Consumer<Boolean> report=ok->main.post(()->{
                if(ActivityTracker.resumed()!=null&&current.getAsBoolean())Toast.makeText(app,ok?"Playlist creation confirmed. Check Your Library.":"Creation not confirmed. Check Your Library before retrying.",Toast.LENGTH_LONG).show();
            });
            try{
                PlayerBridge.callBounded(PlaylistCreate.SERVICE,"Modify",PlaylistCreate.build(command),new PlayerBridge.Result(){
                    public void done(byte[] body){
                        nativeWriteBusy=false;
                        try{
                            boolean ok=PlaylistCreate.createdUri(body)!=null;
                            if(ok){cachedLibrary=null;extendedLibrary=null;}
                            report.accept(ok);
                        }catch(Exception e){report.accept(false);}
                    }
                    public void failed(String reason){nativeWriteBusy=false;report.accept(false);}
                });
            }catch(RuntimeException e){nativeWriteBusy=false;throw e;}
        }catch(Exception e){Log.w("SpotifyAndroid","Playlist creation request rejected");}
    }
    private static void confirmPlaylistEdit(Context app,AddonStore.Entry entry,String playing,String playlist,String command,java.util.function.BooleanSupplier current){
        PlaylistEdit.Command edit=PlaylistEdit.parse(command);
        long now=SystemClock.elapsedRealtime();
        if(edit==null||edit.before()&&entry.addon.api<20||!PlaylistEdit.ordinaryPlaylist(playlist)||playlistPromptBusy||now-lastPlaylistPrompt<3000)return;
        playlistPromptBusy=true;lastPlaylistPrompt=now;
        try{
            PlayerBridge.callBounded(Esperanto.PLAYLIST,"Get",PlaylistEdit.nameRequest(playlist,edit),new PlayerBridge.Result(){
                public void done(byte[] body){
                    String title=null;
                    try{title=PlaylistEdit.verifiedName(body,playlist,PlaylistEdit.binding(entry),edit);}
                    catch(java.io.IOException ignored){}
                    showPlaylistEditPrompt(app,entry,playing,playlist,command,current,edit,title);
                }
                public void failed(String reason){showPlaylistEditPrompt(app,entry,playing,playlist,command,current,edit,null);}
            });
        }catch(RuntimeException e){playlistPromptBusy=false;throw e;}
    }
    private static void showPlaylistEditPrompt(Context app,AddonStore.Entry entry,String playing,String playlist,String command,
        java.util.function.BooleanSupplier current,PlaylistEdit.Command edit,String title){
        Handler main=new Handler(Looper.getMainLooper());
        main.post(()->{
            try{
                android.app.Activity activity=ActivityTracker.resumed();
                if(activity==null||activity.isFinishing()||activity.isDestroyed()||!current.getAsBoolean()){
                    PlayerBridge.post(()->playlistPromptBusy=false);return;
                }
                String verb=edit.before()?"Move reviewed track before another":edit.move?"Move reviewed track to end":"Remove reviewed track";
                String destination=edit.before()?"\nDestination track: "+edit.beforeTrack+"\nBefore reviewed playable slot: "+(edit.beforeOffset+1):"";
                android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(activity).setTitle(verb+"?")
                    .setMessage(entry.addon.name+" requests one playlist edit.\n\nPlaylist: "+(title==null?playlist:title+"\nPlaylist URI: "+playlist)+"\nTrack: "+edit.track+"\nReviewed playable slot: "+(edit.offset+1)+destination+"\n\nThe loader will recheck the selected occurrence(s). Verify the actual result afterward.")
                    .setNegativeButton("Cancel",null).setPositiveButton(edit.move?"Move":"Remove",(d,w)->{
                        if(ActivityTracker.resumed()==activity&&!activity.isFinishing()&&!activity.isDestroyed())PlayerBridge.post(()->applyPlaylistEdit(app,entry,playing,playlist,command,current));
                    }).create();
                Runnable expire=dialog::dismiss;
                dialog.setOnDismissListener(d->{main.removeCallbacks(expire);PlayerBridge.post(()->playlistPromptBusy=false);});
                dialog.show();main.postDelayed(expire,30000);
            }catch(Exception e){PlayerBridge.post(()->playlistPromptBusy=false);}
        });
    }
    private static void applyPlaylistEdit(Context app,AddonStore.Entry entry,String playing,String playlist,String command,java.util.function.BooleanSupplier current){
        try{
            PlaylistEdit.Command edit=PlaylistEdit.parse(command);
            Esperanto.PlayerState state=PlayerBridge.lastState();long now=SystemClock.elapsedRealtime();
            if(edit==null||edit.before()&&entry.addon.api<20||state==null||!PlaylistEdit.ordinaryPlaylist(playlist)||!playlist.equals(state.contextUri)
                ||!current.getAsBoolean()||!new AddonStore(app).isCurrent(entry)||!entry.addon.permissions.contains("playlist.edit")
                ||!MediaSessionBridge.local(app,playing)||nativeWriteBusy||now-lastNativeWrite<3000)return;
            nativeWriteBusy=true;lastNativeWrite=now;
            try{
                PlayerBridge.callBounded(Esperanto.PLAYLIST,"Get",PlaylistEdit.rangeRequest(playlist,edit.offset,1),new PlayerBridge.Result(){
                    public void done(byte[] body){
                        try{
                            if(!current.getAsBoolean()||!MediaSessionBridge.local(app,playing)){nativeWriteBusy=false;return;}
                            if(edit.before()){
                                // Keep both reads bound to the same invocation and check their full content signatures.
                                PlayerBridge.callBounded(Esperanto.PLAYLIST,"Get",PlaylistEdit.rangeRequest(playlist,edit.beforeOffset,1),new PlayerBridge.Result(){
                                    public void done(byte[] target){
                                        try{
                                            if(!current.getAsBoolean()||!MediaSessionBridge.local(app,playing)){nativeWriteBusy=false;return;}
                                            byte[] request=PlaylistEdit.buildBefore(body,target,playlist,PlaylistEdit.binding(entry),command);
                                            sendPlaylistEdit(request,current);
                                        }catch(Exception e){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist destination rejected");}
                                    }
                                    public void failed(String reason){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist destination unavailable");}
                                });
                            }else sendPlaylistEdit(PlaylistEdit.build(body,playlist,PlaylistEdit.binding(entry),command),current);
                        }catch(Exception e){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist edit rejected");}
                    }
                    public void failed(String reason){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist row validation unavailable");}
                });
            }catch(RuntimeException e){nativeWriteBusy=false;throw e;}
        }catch(Exception e){Log.w("SpotifyAndroid","Playlist edit not admitted");}
    }

    private static void sendPlaylistEdit(byte[] request,java.util.function.BooleanSupplier current){
        if(request==null||!current.getAsBoolean()){nativeWriteBusy=false;Log.w("SpotifyAndroid","Reviewed playlist row unavailable or changed");return;}
        PlayerBridge.callBounded(PlaylistAppend.SERVICE,"Modify",request,new PlayerBridge.Result(){
            public void done(byte[] response){
                nativeWriteBusy=false;
                try{if(!PlaylistAppend.success(response))Log.w("SpotifyAndroid","Playlist edit refused by Spotify");}
                catch(Exception e){Log.w("SpotifyAndroid","Playlist edit result unavailable");}
            }
            public void failed(String reason){nativeWriteBusy=false;Log.w("SpotifyAndroid","Playlist edit failed or timed out");}
        });
    }

    private static void sendNativeWrite(NativeWriteRequest request){
        PlayerBridge.callBounded(Esperanto.CONTEXT_PLAYER,request.method,request.body,new PlayerBridge.Result(){
            public void done(byte[] body){
                nativeWriteBusy=false;
                try{if(Esperanto.parseResult(body)!=Esperanto.OK)Log.w("SpotifyAndroid","Native request refused by Spotify");}
                catch(Exception e){Log.w("SpotifyAndroid","Native request response unavailable",e);}
            }
            public void failed(String reason){nativeWriteBusy=false;Log.w("SpotifyAndroid","Native request failed or timed out");}
        });
    }

    private static void attachSession(Context app,List<AddonStore.Entry> scripts,JSONObject track){
        boolean timeline=scripts.stream().anyMatch(e->e.addon.api>=8&&e.addon.permissions.contains("timeline.read"));
        boolean queue=scripts.stream().anyMatch(e->e.addon.api>=8&&e.addon.permissions.contains("queue.read"));
        if(!timeline&&!queue)return;
        try{JSONObject session=MediaSessionBridge.snapshot(app,track.optString("uri"),timeline,queue);
            if(session!=null){if(session.has("timeline"))track.put("timeline",session.getJSONObject("timeline"));if(session.has("queue"))track.put("queue",session.getJSONObject("queue"));}
        }catch(Exception e){Log.w("SpotifyAndroid","Media session unavailable",e);}
    }
    public static void requestVolume(Context app,AddonStore.Entry entry,String uri,String uid,int level,java.util.function.BooleanSupplier current){
        PlayerBridge.post(()->{
            try{Esperanto.PlayerState state=PlayerBridge.lastState();if(current.getAsBoolean()&&InstalledPatches.extensions()&&entry.addon.permissions.contains("volume.write")&&new AddonStore(app).isCurrent(entry)&&state!=null&&!state.advertisement&&!state.episode&&uri.equals(state.trackUri)&&(uid.isEmpty()||uid.equals(bounded(state.trackUid))))MediaVolume.set(app,level);}
            catch(Exception e){Log.w("SpotifyAndroid","Media volume request refused",e);}
        });
    }

    /** A single asynchronous, bounded playlist snapshot. It never blocks the bridge. */
    private static void dispatch(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        attachSession(app,scripts,track);
        if(scripts.stream().anyMatch(e->e.addon.api>=6 && e.addon.permissions.contains("volume.read"))){
            try{track.put("volume",MediaVolume.snapshot(app));}catch(Exception e){Log.w("SpotifyAndroid","Volume unavailable",e);}
        }
        if(scripts.stream().anyMatch(e->e.addon.api>=6 && e.addon.permissions.contains("library.tracks"))){
            withLikedTracks(app,scripts,track,ticket,contextUri);return;
        }
        dispatchLibrary(app,scripts,track,ticket,contextUri);
    }
    private static void dispatchLibrary(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        if(scripts.stream().anyMatch(e->e.addon.api>=6 && e.addon.permissions.contains("library.read"))){
            withExtendedLibrary(app,scripts,track,ticket,contextUri);return;
        }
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

    private static boolean currentEvent(JSONObject track,long ticket,String contextUri){
        return ticket==generation && InstalledPatches.extensions() && context!=null && !new AddonStore(context).safeMode() &&
                track.optString("uri").equals(lastTrack) && java.util.Objects.equals(contextUri,lastContext) &&
                track.optString("trackUid").equals(bounded(lastUid));
    }

    private static void withExtendedLibrary(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        if(extendedLibrary!=null && SystemClock.elapsedRealtime()-extendedAt<300000){
            try{track.put("extendedLibrary",extendedLibrary);}catch(JSONException ignored){}
            withLibrary(app,scripts,track,ticket,contextUri);return;
        }
        if(extendedBusy){withLibrary(app,scripts,track,ticket,contextUri);return;}
        extendedBusy=true;LibraryScan scan=new LibraryScan();
        java.util.concurrent.atomic.AtomicBoolean done=new java.util.concurrent.atomic.AtomicBoolean();
        Runnable finish=()->{
            if(!done.compareAndSet(false,true))return;extendedBusy=false;
            if(!currentEvent(track,ticket,contextUri))return;
            try{JSONObject value=scan.snapshot();track.put("extendedLibrary",value);
                if(value.optInt("scanned")>0&&!value.optBoolean("loading")){extendedLibrary=value;extendedAt=SystemClock.elapsedRealtime();}
            }catch(JSONException e){Log.w("SpotifyAndroid","Extended library snapshot failed",e);}
            withLibrary(app,scripts,track,ticket,contextUri);
        };
        PlayerBridge.postDelayed(finish,5000);
        readLibraryPage(scan,done,()->currentEvent(track,ticket,contextUri),finish);
    }
    private static void readLibraryPage(LibraryScan scan,java.util.concurrent.atomic.AtomicBoolean done,
                                        java.util.function.BooleanSupplier current,Runnable finish){
        if(done.get())return;if(!current.getAsBoolean()){finish.run();return;}
        PlayerBridge.call(Esperanto.YOUR_LIBRARY,"All",Esperanto.yourLibraryPage(scan.offset(),LibraryScan.PAGE,true),new PlayerBridge.Result(){
            public void done(byte[] body){
                if(done.get())return;
                try{if(scan.accept(Esperanto.parseYourLibrary(body,true)))PlayerBridge.post(()->readLibraryPage(scan,done,current,finish));else finish.run();}
                catch(Exception e){Log.w("SpotifyAndroid","Extended library page failed",e);finish.run();}
            }
            public void failed(String reason){finish.run();}
        });
    }
    private static void withLikedTracks(Context app,List<AddonStore.Entry> scripts,JSONObject track,long ticket,String contextUri){
        if(likedTracks!=null && SystemClock.elapsedRealtime()-likedAt<300000){
            try{track.put("likedTracks",likedTracks);}catch(JSONException ignored){}
            dispatchLibrary(app,scripts,track,ticket,contextUri);return;
        }
        if(likedBusy){dispatchLibrary(app,scripts,track,ticket,contextUri);return;}
        likedBusy=true;
        java.util.concurrent.atomic.AtomicBoolean done=new java.util.concurrent.atomic.AtomicBoolean();
        PlaylistScan scan=new PlaylistScan(Esperanto.LIKED_SONGS);
        Runnable finish=()->{
            if(!done.compareAndSet(false,true))return;likedBusy=false;
            if(!currentEvent(track,ticket,contextUri))return;
            try{JSONObject value=scan.snapshot(track.optString("uri")).getJSONObject("scan");
                track.put("likedTracks",value);if(value.getJSONArray("tracks").length()>0){likedTracks=value;likedAt=SystemClock.elapsedRealtime();}
            }catch(JSONException e){Log.w("SpotifyAndroid","Liked Songs snapshot failed",e);}
            dispatchLibrary(app,scripts,track,ticket,contextUri);
        };
        PlayerBridge.postDelayed(finish,5000);
        readPage(Esperanto.LIKED_SONGS,scan,done,()->currentEvent(track,ticket,contextUri),finish);
    }

    private static JSONObject eventTrack(Esperanto.PlayerState state,String event,boolean changed,boolean contextChanged)throws JSONException{
        JSONArray artists=new JSONArray();
        for(String artist:state.artistUris)if(artists.length()<16)artists.put(bounded(artist));
        JSONObject out=new JSONObject().put("uri",state.trackUri).put("name",bounded(state.trackName))
                .put("artist",bounded(state.artistName)).put("album",bounded(state.albumName)).put("artistUris",artists)
                .put("contextUri",bounded(state.contextUri)).put("trackUid",bounded(state.trackUid)).put("trackChanged",changed)
                .put("contextChanged",contextChanged).put("event",event);
        if(state.nativeSnapshot!=null&&state.trackUri!=null&&state.trackUri.matches("spotify:track:[A-Za-z0-9]{22}")&&!state.advertisement&&!state.episode)out.put("nativeState",state.nativeSnapshot.json());
        return out;
    }

    /** Best-effort lifecycle events on an observed playable state, not Android boot or process shutdown. */
    private static void startup(Esperanto.PlayerState state){
        if(context==null)return;
        List<AddonStore.Entry> entries=new ArrayList<>();
        for(AddonStore.Entry entry:active){
            if(entry.addon.api>=5 && !ScriptDispatcher.hasStarted(entry)
                    && new AddonStore(context).isCurrent(entry))entries.add(entry);
        }
        if(entries.isEmpty())return;
        try{
            long ticket=generation;
            ScriptDispatcher.dispatch(context,entries,eventTrack(state,"startup",false,false),()->ticket==generation && InstalledPatches.extensions());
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

    private static void watchMedia(Esperanto.PlayerState state){
        if(context==null){MEDIA_WATCH.close();return;}
        AddonStore store=new AddonStore(context);
        boolean timeline=false,queue=false;
        for(AddonStore.Entry entry:active){
            if(entry.addon.api<9||!entry.addon.permissions.contains("events.playback")||!store.isCurrent(entry))continue;
            timeline|=entry.addon.permissions.contains("timeline.read");
            queue|=entry.addon.permissions.contains("queue.read");
        }
        MEDIA_WATCH.update(context,state,timeline,queue,AddonRuntime::mediaChanged);
    }
    private static void mediaChanged(Esperanto.PlayerState state,JSONObject sample,int changed){
        if(context==null||!InstalledPatches.extensions())return;
        try{
            AddonStore store=new AddonStore(context);List<AddonStore.Entry> entries=new ArrayList<>();
            boolean playback=(changed&MediaEventDiff.PLAYBACK)!=0,queue=(changed&MediaEventDiff.QUEUE)!=0;
            for(AddonStore.Entry entry:active)if(entry.addon.api>=9&&entry.addon.permissions.contains("events.playback")&&store.isCurrent(entry)&&
                (playback&&entry.addon.permissions.contains("timeline.read")||queue&&entry.addon.permissions.contains("queue.read")))entries.add(entry);
            if(entries.isEmpty())return;
            JSONObject event=eventTrack(state,"mediaChanged",false,false).put("playbackChanged",playback).put("queueChanged",queue);
            if(sample.has("timeline"))event.put("timeline",sample.getJSONObject("timeline"));
            if(sample.has("queue"))event.put("queue",sample.getJSONObject("queue"));
            long ticket=generation;String uri=state.trackUri,uid=bounded(state.trackUid);
            ScriptDispatcher.dispatch(context,entries,event,()->{
                Esperanto.PlayerState current=PlayerBridge.lastState();
                return ticket==generation&&InstalledPatches.extensions()&&current!=null&&!current.advertisement&&!current.episode&&uri.equals(current.trackUri)&&uid.equals(bounded(current.trackUid));
            });
        }catch(Exception e){Log.w("SpotifyAndroid","Media-session event dispatch failed",e);}
    }
    /** Read-only state events from the existing stream, no polling or command dispatch. */
    private static void nativeOptions(Esperanto.PlayerState state){
        PageActionState identity=PageActionState.capture(state);
        boolean changed=identity!=null&&state.trackUid!=null&&!state.trackUid.isEmpty()
            &&lastNativeIdentity!=null&&lastNativeIdentity.matches(state)
            &&NativePlayerSnapshot.optionsChanged(lastNativeSnapshot,state.nativeSnapshot);
        lastNativeIdentity=identity;
        lastNativeSnapshot=identity==null?null:state.nativeSnapshot;
        if(!changed||context==null||!InstalledPatches.extensions())return;
        long now=SystemClock.elapsedRealtime();
        if(now-lastNativeEvent<1000)return;
        try{
            AddonStore store=new AddonStore(context);
            List<AddonStore.Entry> entries=new ArrayList<>();
            for(AddonStore.Entry entry:active)if(entry.addon.api>=13&&entry.addon.permissions.contains("events.nativeState")
                &&entry.addon.permissions.contains("native.state")&&store.isCurrent(entry))entries.add(entry);
            if(entries.isEmpty())return;
            JSONObject event=eventTrack(state,"nativeStateChanged",false,false);
            long ticket=generation;NativePlayerSnapshot snapshot=state.nativeSnapshot;
            lastNativeEvent=now;
            ScriptDispatcher.dispatch(context,entries,event,()->{
                Esperanto.PlayerState latest=PlayerBridge.lastState();
                return ticket==generation&&InstalledPatches.extensions()&&identity.matches(latest)
                    &&NativePlayerSnapshot.sameOptions(snapshot,latest.nativeSnapshot);
            });
        }catch(Exception e){Log.w("SpotifyAndroid","Native state event unavailable",e);}
    }
    private static void onState(Esperanto.PlayerState state) {
        nativeOptions(state);
        watchMedia(state);
        String uri = state.trackUri;
        if (uri == null || state.advertisement || state.episode || !uri.startsWith("spotify:track:")) {
            lastTrack = null; lastContext=null;
            return;
        }
        String previous = lastTrack;
        boolean trackChanged=!uri.equals(lastTrack);
        boolean occurrenceChanged=!trackChanged && lastUid!=null && !lastUid.isEmpty() && state.trackUid!=null && !state.trackUid.isEmpty() && !lastUid.equals(state.trackUid);
        boolean contextChanged=previous!=null && !java.util.Objects.equals(lastContext,state.contextUri);
        if(!trackChanged && !contextChanged && !occurrenceChanged){lastUid=state.trackUid;startup(state);return;}
        lastTrack=uri;lastContext=state.contextUri;lastUid=state.trackUid;
        // Establish baseline silently, then emit only on changes. Globally rate-limit notifications.
        long now = SystemClock.elapsedRealtime();
        if (previous == null){startup(state);return;}
        if(active.isEmpty())return;
        if (now - lastToast < 3000) return;
        lastToast = now;
        List<AddonStore.Entry> scripts = new ArrayList<>();
        for (AddonStore.Entry entry : active) if (entry.addon.script != null && (trackChanged || contextChanged && entry.addon.api>=4 || occurrenceChanged && entry.addon.api>=6)) scripts.add(entry);
        long scriptTicket = generation;
        if (!scripts.isEmpty()) {
            try {
                JSONObject track=eventTrack(state,"state",trackChanged,contextChanged).put("occurrenceChanged",occurrenceChanged);
                dispatch(context,scripts,track,scriptTicket,state.contextUri);
            } catch (JSONException error) { Log.w("SpotifyAndroid", "Could not build track event", error); }
        }
        if(!trackChanged)return;
        StringBuilder text = new StringBuilder();
        List<AddonStore.Entry> rules = new ArrayList<>();
        for (AddonStore.Entry entry : active) {
            if (entry.addon.script != null) continue;
            if (text.length() != 0) text.append("\n");
            text.append(entry.addon.message);
            rules.add(entry);
            if (text.length() >= 120) break;
        }
        if (rules.isEmpty()) return;
        String message = text.substring(0, Math.min(120, text.length()));
        long ticket = generation;
        Context app = context;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                if (ticket != generation || !InstalledPatches.extensions()) return;
                AddonStore store = new AddonStore(app);
                if (store.safeMode()) return;
                for(AddonStore.Entry rule:rules)if(!store.isCurrent(rule))return;
                Toast.makeText(app, message, Toast.LENGTH_SHORT).show();
            } catch (RuntimeException failure) {
                Log.w("SpotifyAndroid", "Add-on notification failed", failure);
            }
        });
    }
}

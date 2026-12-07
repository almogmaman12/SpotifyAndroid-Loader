package app.spicetify.extension.spotify.extensions;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import app.spicetify.extension.spotify.addons.*;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import java.util.ArrayList;
import java.util.List;

/** One host-owned launcher per supported native surface, enabled by a separate local user switch. */
public final class NativeAddonSurfaces {
    public static final String HOME_ID="spicetify-addons";
    public static final String HOME_TITLE="Add-ons";
    public static final String MENU_ID="addon_actions";
    private NativeAddonSurfaces(){}
    public static boolean enabled(Context c){
        return c!=null&&c.getApplicationContext().getSharedPreferences("spotify_android_native_surfaces_v1",Context.MODE_PRIVATE).getBoolean("enabled",false);
    }
    public static void setEnabled(Context c,boolean enabled){
        if(!c.getApplicationContext().getSharedPreferences("spotify_android_native_surfaces_v1",Context.MODE_PRIVATE).edit().putBoolean("enabled",enabled).commit())
            throw new IllegalStateException("Could not save native shortcuts");
    }
    static final class Choice {
        final AddonStore.Entry entry;final AddonAction action;
        Choice(AddonStore.Entry e,AddonAction a){entry=e;action=a;}
    }
    static List<Choice> choices(Context context,String surface){
        List<Choice> out=new ArrayList<>();
        if(!enabled(context)||!InstalledPatches.extensions())return out;
        AddonStore store=new AddonStore(context);
        for(AddonStore.Entry e:store.list())if(store.isCurrent(e)&&e.addon.permissions.contains("ui.actions"))
            for(AddonAction action:e.addon.actions)if(action.surface.equals(surface))out.add(new Choice(e,action));
        return out;
    }
    public static boolean available(Context context,String surface){
        try{return !choices(context,surface).isEmpty()||"home".equals(surface)&&app.spicetify.extension.spotify.settings.HomePinnedPages.available(context);}catch(Throwable e){return false;}
    }
    public static boolean isMenuItem(String[] item){return item!=null&&item.length>=1&&MENU_ID.equals(item[0]);}
    public static String nowPlayingTarget(){
        Esperanto.PlayerState s=PlayerBridge.lastState();
        return s!=null&&!s.advertisement&&!s.episode&&AddonAction.validTarget("nowPlaying",s.trackUri)?s.trackUri:null;
    }
    public static void open(String surface,String target,boolean shuffle){
        new Handler(Looper.getMainLooper()).post(()->{
            try{
                Activity activity=ActivityTracker.resumed();
                if(activity==null||activity.isFinishing()||activity.isDestroyed())return;
                List<Choice> actions=AddonAction.validTarget(surface,target)?choices(activity,surface):new ArrayList<>();
                boolean includeShuffle=shuffle&&"nowPlaying".equals(surface)&&Extensions.isOn(activity,Extensions.SHUFFLE_PLUS);
                boolean includePages="home".equals(surface)&&app.spicetify.extension.spotify.settings.HomePinnedPages.available(activity);
                if(actions.isEmpty()&&includePages){app.spicetify.extension.spotify.settings.HomePinnedPages.show(activity);return;}
                if(actions.isEmpty()&&!includeShuffle){Toast.makeText(activity,"No active add-on actions",Toast.LENGTH_SHORT).show();return;}
                List<String> labels=new ArrayList<>();
                if(includeShuffle)labels.add("Shuffle+");
                if(includePages)labels.add("Pinned add-on dashboard");
                for(Choice choice:actions)labels.add(choice.entry.addon.name+" · "+choice.action.label);
                new AlertDialog.Builder(activity).setTitle("nowPlaying".equals(surface)?"Now Playing actions":"Add-on actions")
                    .setItems(labels.toArray(new String[0]),(d,w)->{
                        if(includeShuffle&&w==0){if(Extensions.isOn(activity,Extensions.SHUFFLE_PLUS))ShufflePlus.shuffleWhatsPlaying(activity);return;}
                        if(includePages&&w==0){app.spicetify.extension.spotify.settings.HomePinnedPages.show(activity);return;}
                        Choice choice=actions.get(w-(includeShuffle||includePages?1:0));
                        AddonRuntime.surfaceAction(activity,choice.entry,choice.action,target,ok->{
                            if(!ok&&!activity.isFinishing()&&!activity.isDestroyed())Toast.makeText(activity,"Action unavailable or runtime busy",Toast.LENGTH_SHORT).show();
                        });
                    }).setNegativeButton("Cancel",null).show();
            }catch(Throwable e){Log.w("SpotifyAndroid","Could not show native add-on actions",e);}
        });
    }
}

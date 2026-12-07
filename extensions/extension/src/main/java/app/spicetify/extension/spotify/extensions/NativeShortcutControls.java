package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import app.spicetify.extension.spotify.settings.HomePinnedPages;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import java.util.ArrayList;
import java.util.List;

/** Optional host-owned entry points. Never replace stock controls or inject listening data into a native tile. */
public final class NativeShortcutControls {
    private static final String HOME="spicetify:addon-dashboard",TITLE="Add-on dashboard";
    private NativeShortcutControls(){}
    private static SharedPreferences prefs(Context c){return c.getApplicationContext().getSharedPreferences("spotify_android_shortcut_controls",Context.MODE_PRIVATE);}
    public static boolean homeEnabled(Context c){return c!=null&&prefs(c).getBoolean("homeTile",false);}
    public static boolean playerEnabled(Context c){return c!=null&&prefs(c).getBoolean("playerButton",false);}
    public static void setHomeEnabled(Context c,boolean enabled){if(!prefs(c).edit().putBoolean("homeTile",enabled).commit())throw new IllegalStateException("Could not save Home tile");}
    public static void setPlayerEnabled(Context c,boolean enabled){if(!prefs(c).edit().putBoolean("playerButton",enabled).commit())throw new IllegalStateException("Could not save player button");}
    static List<Object> appendTile(boolean allowed,boolean shortcuts,List<Object> rows){
        if(!allowed||!shortcuts||rows==null||rows.isEmpty()||rows.size()>=8)return rows;
        List<Object> next=new ArrayList<>(rows);next.add(new String[]{HOME,TITLE,""});return next;
    }
    public static List<Object> homeTile(boolean shortcuts,List<Object> rows){
        try{
            Context c=Extensions.appContext();
            return appendTile(c!=null&&homeEnabled(c)&&InstalledPatches.homePins()&&HomePinnedPages.available(c),shortcuts,rows);
        }catch(Throwable ignored){return rows;}
    }
    public static boolean homeTap(String uri){
        if(!HOME.equals(uri))return false;
        try{
            Context c=Extensions.appContext();
            if(c!=null&&homeEnabled(c)&&InstalledPatches.homePins()&&HomePinnedPages.available(c))
                NativeAddonSurfaces.open("home","",false);
        }catch(Throwable ignored){}
        return true; // stale loader tile must never enter native URI navigation
    }
    private static int dp(View v,int n){return Math.round(n*v.getResources().getDisplayMetrics().density);}
    /** Only a fixed-width horizontal LinearLayout with spare measured space is supported. */
    static boolean fits(int available,int occupied,int wanted){return available>0&&occupied>=0&&wanted>0&&(long)occupied+wanted<=available;}
    public static void watchPlayer(View anchor){
        try{
            final class Binding implements View.OnAttachStateChangeListener,Runnable{
                ImageButton button;LinearLayout row;
                void remove(){
                    if(button!=null&&button.getParent() instanceof ViewGroup)((ViewGroup)button.getParent()).removeView(button);
                    button=null;row=null;
                }
                public void onViewAttachedToWindow(View v){v.removeCallbacks(this);v.post(this);}
                public void onViewDetachedFromWindow(View v){v.removeCallbacks(this);remove();}
                public void run(){
                    try{
                        if(!anchor.isAttachedToWindow()){remove();return;}
                        String target=NativeAddonSurfaces.nowPlayingTarget();
                        if(!anchor.isShown()||!playerEnabled(anchor.getContext())||target==null||!NativeAddonSurfaces.available(anchor.getContext(),"nowPlaying")||!(anchor.getParent() instanceof LinearLayout)){remove();return;}
                        LinearLayout candidate=(LinearLayout)anchor.getParent();
                        if(candidate.getOrientation()!=LinearLayout.HORIZONTAL||candidate.getWidth()<=0){remove();return;}
                        if(row!=null&&row!=candidate)remove();
                        int occupied=0,wanted=dp(anchor,48);
                        for(int i=0;i<candidate.getChildCount();i++){
                            View child=candidate.getChildAt(i);if(child==button||child.getVisibility()==View.GONE)continue;
                            if(!(child.getLayoutParams() instanceof LinearLayout.LayoutParams)){remove();return;}
                            LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)child.getLayoutParams();
                            if(lp.weight!=0||lp.width==ViewGroup.LayoutParams.MATCH_PARENT||child.getWidth()<=0){remove();return;}
                            occupied+=child.getWidth()+Math.max(0,lp.leftMargin)+Math.max(0,lp.rightMargin);
                        }
                        if(!fits(candidate.getWidth()-candidate.getPaddingLeft()-candidate.getPaddingRight(),occupied,wanted)||candidate.getHeight()<wanted){remove();return;}
                        if(button==null){
                            ImageButton b=new ImageButton(anchor.getContext());b.setImageResource(android.R.drawable.ic_menu_more);
                            b.setImageTintList(ColorStateList.valueOf(Color.WHITE));b.setContentDescription("Add-on actions");
                            b.setBackgroundResource(android.R.drawable.btn_default_small);
                            b.setOnClickListener(v->{
                                String now=NativeAddonSurfaces.nowPlayingTarget();
                                if(now!=null&&playerEnabled(v.getContext())&&NativeAddonSurfaces.available(v.getContext(),"nowPlaying"))NativeAddonSurfaces.open("nowPlaying",now,false);
                            });
                            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(wanted,wanted);lp.gravity=android.view.Gravity.CENTER_VERTICAL;
                            row=candidate;button=b;candidate.addView(b,candidate.indexOfChild(anchor)+1,lp);
                        }
                    }catch(Throwable ignored){remove();}
                    finally{if(anchor.isAttachedToWindow())anchor.postDelayed(this,2000);}
                }
            }
            Binding binding=new Binding();anchor.addOnAttachStateChangeListener(binding);if(anchor.isAttachedToWindow())anchor.post(binding);
        }catch(Throwable ignored){}
    }
}

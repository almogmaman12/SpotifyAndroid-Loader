package app.spicetify.extension.spotify.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import app.spicetify.extension.spotify.addons.*;
import app.spicetify.extension.spotify.extensions.NativeAddonSurfaces;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** Host-rendered, read-only dashboard on the already supported Home launcher. No new feed ABI. */
public final class HomePinnedPages {
    private static final int MAX_CARDS=12;
    private HomePinnedPages(){}
    static final class Page{
        final AddonStore.Entry entry;final AddonPage page;
        Page(AddonStore.Entry entry,AddonPage page){this.entry=entry;this.page=page;}
    }
    static List<Page> pages(Context c){
        List<Page> out=new ArrayList<>();
        if(!NativeAddonSurfaces.enabled(c)||!InstalledPatches.extensions())return out;
        AddonStore store=new AddonStore(c);if(store.safeMode())return out;
        PageShortcuts pins=new PageShortcuts(c);
        for(AddonStore.Entry e:store.list()){
            if(!store.isCurrent(e)||!e.addon.permissions.contains("ui.pages"))continue;
            for(AddonPage page:e.addon.pages){
                if(pins.pinned(e,page)&&page.rows.stream().anyMatch(r->"value".equals(r.type)||"progress".equals(r.type)||"info".equals(r.type)))
                    out.add(new Page(e,page));
            }
        }
        return out;
    }
    public static boolean available(Context c){try{return !pages(c).isEmpty();}catch(RuntimeException e){return false;}}
    public static void show(Activity activity){
        if(activity==null||activity.isFinishing()||activity.isDestroyed())return;
        List<Page> pages=pages(activity);
        if(pages.isEmpty())return;
        AddonStore store=new AddonStore(activity);
        ScrollView scroll=new ScrollView(activity);
        LinearLayout root=SpotifyStyle.column(activity);
        root.setPadding(AddonUi.dp(activity,16),AddonUi.dp(activity,8),AddonUi.dp(activity,16),AddonUi.dp(activity,12));
        root.setBackgroundColor(SpotifyStyle.background());scroll.addView(root);
        AddonUi.infoRow(root,"Pinned pages","Read-only local add-on values. Open the add-on manager for settings or actions.");
        if(pages.size()>MAX_CARDS)AddonUi.infoRow(root,"Display limit","Showing the first "+MAX_CARDS+" pinned pages.");
        List<Runnable> refreshers=new ArrayList<>();
        List<Page> shown=pages.subList(0,Math.min(pages.size(),MAX_CARDS));
        for(Page pin:shown){
            LinearLayout card=AddonUi.card(root);
            AddonUi.infoRow(card,pin.page.title,pin.entry.addon.name);
            TextView developer=AddonUi.body(activity,"");card.addView(developer);
            List<java.util.function.Consumer<JSONObject>> values=new ArrayList<>();
            for(AddonPage.Row row:pin.page.rows){
                if("info".equals(row.type)){AddonUi.infoRow(card,row.label,row.text);continue;}
                if(!"value".equals(row.type)&&!"progress".equals(row.type))continue;
                card.addView(AddonUi.title(activity,row.label,16));
                TextView value=AddonUi.body(activity,"Unavailable");value.setTextIsSelectable(true);card.addView(value);
                final ProgressBar bar="progress".equals(row.type)?new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal):null;
                if(bar!=null){bar.setMax(row.max);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(SpotifyStyle.accent()));card.addView(bar,new LinearLayout.LayoutParams(-1,AddonUi.dp(activity,12)));}
                values.add(data->{
                    String text=data.optString(row.key,"");
                    if(bar!=null){
                        int n=-1;try{n=Integer.parseInt(text);}catch(NumberFormatException ignored){}
                        boolean valid=n>=0&&n<=row.max;bar.setProgress(valid?n:0);text=valid?n+" / "+row.max:"Unavailable";
                    }else if(text.isEmpty())text="Unavailable";else if(text.length()>240)text=text.substring(0,240);
                    if(!text.contentEquals(value.getText()))value.setText(text);
                });
            }
            refreshers.add(()->{
                String status=InstalledDraftSession.status(pin.entry);
                developer.setText(status.isEmpty()?"":status+" · Temporary values only");
                JSONObject data;
                try{data=store.pageValues(pin.entry);}catch(Exception e){data=new JSONObject();}
                for(java.util.function.Consumer<JSONObject> update:values)update.accept(data);
            });
        }
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Add-on dashboard").setView(scroll).setPositiveButton("Close",null).create();
        Handler handler=new Handler(Looper.getMainLooper());
        Runnable pulse=new Runnable(){public void run(){
            if(!dialog.isShowing())return;
            try{
                if(activity.isFinishing()||activity.isDestroyed()||!NativeAddonSurfaces.enabled(activity)||!InstalledPatches.extensions()||store.safeMode()){dialog.dismiss();return;}
                PageShortcuts pins=new PageShortcuts(activity);
                for(Page pin:shown)if(!store.isCurrent(pin.entry)||!pins.pinned(pin.entry,pin.page)){dialog.dismiss();return;}
                for(Runnable refresh:refreshers)refresh.run();
                handler.postDelayed(this,2000);
            }catch(RuntimeException e){dialog.dismiss();}
        }};
        dialog.setOnDismissListener(d->handler.removeCallbacks(pulse));
        dialog.show();handler.post(pulse);
    }
}

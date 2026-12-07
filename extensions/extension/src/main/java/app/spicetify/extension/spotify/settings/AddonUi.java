package app.spicetify.extension.spotify.settings;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Theme-aware presentation primitives scoped to the add-on manager. */
final class AddonUi {
    private AddonUi(){}
    static int dp(Context c,int n){return SpotifyStyle.dp(c,n);}
    static GradientDrawable rounded(Context c,int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;
    }
    static void space(LinearLayout parent,int height){
        View v=new View(parent.getContext());parent.addView(v,new LinearLayout.LayoutParams(-1,dp(parent.getContext(),height)));
    }
    static LinearLayout card(LinearLayout parent){
        Context c=parent.getContext();LinearLayout box=SpotifyStyle.column(c);
        box.setBackground(rounded(c,SpotifyStyle.elevated(),18));box.setPadding(dp(c,16),dp(c,12),dp(c,16),dp(c,12));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(c,10);parent.addView(box,p);return box;
    }
    static LinearLayout hero(LinearLayout parent,String title,String description){
        Context c=parent.getContext();LinearLayout box=card(parent);
        int surface=SpotifyStyle.elevated(),accent=SpotifyStyle.accent();
        int tint=Color.rgb((Color.red(surface)*7+Color.red(accent))/8,(Color.green(surface)*7+Color.green(accent))/8,(Color.blue(surface)*7+Color.blue(accent))/8);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{tint,surface});
        bg.setCornerRadius(dp(c,20));box.setBackground(bg);
        box.setPadding(dp(c,18),dp(c,18),dp(c,18),dp(c,16));
        TextView eyebrow=SpotifyStyle.text(c,"SPOTIFYANDROID LOADER",11,SpotifyStyle.SUBDUED,SpotifyStyle.Font.BOLD);
        eyebrow.setLetterSpacing(.12f);box.addView(eyebrow);space(box,5);
        box.addView(title(c,title,24));space(box,4);box.addView(body(c,description));space(box,12);
        return box;
    }
    static void tabs(LinearLayout parent,String[] labels,String selected,java.util.function.IntConsumer select){
        Context c=parent.getContext();LinearLayout row=line(c);
        row.setBackground(rounded(c,SpotifyStyle.elevated(),22));row.setPadding(dp(c,4),dp(c,4),dp(c,4),dp(c,4));
        for(int i=0;i<labels.length;i++){
            boolean active=labels[i].equals(selected);int index=i;
            Button tab=button(c,labels[i],active,v->select.accept(index));
            tab.setMinWidth(0);tab.setMinimumWidth(0);tab.setTextSize(14);tab.setPadding(dp(c,4),0,dp(c,4),0);
            tab.setMaxLines(2);
            if(android.os.Build.VERSION.SDK_INT>=26)tab.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            tab.setSelected(active);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(c,48),1);
            if(i>0)p.setMarginStart(dp(c,4));row.addView(tab,p);
        }
        parent.addView(row,new LinearLayout.LayoutParams(-1,-2));space(parent,18);
    }
    static LinearLayout disclosure(LinearLayout parent,String title,String summary){
        Context c=parent.getContext();LinearLayout box=card(parent),details=SpotifyStyle.column(c);
        details.setVisibility(View.GONE);
        actionRow(box,title,summary,v->{
            boolean expanded=details.getVisibility()!=View.VISIBLE;
            details.setVisibility(expanded?View.VISIBLE:View.GONE);v.setSelected(expanded);
            if(android.os.Build.VERSION.SDK_INT>=30)v.setStateDescription(expanded?"Expanded":"Collapsed");
        });
        View heading=box.getChildAt(0);
        if(android.os.Build.VERSION.SDK_INT>=30)heading.setStateDescription("Collapsed");
        box.addView(details,new LinearLayout.LayoutParams(-1,-2));return details;
    }
    static TextView title(Context c,String value,int size){return SpotifyStyle.text(c,value,size,Color.WHITE,SpotifyStyle.Font.TITLE);}
    static TextView body(Context c,String value){return SpotifyStyle.text(c,value,14,SpotifyStyle.SUBDUED,SpotifyStyle.Font.REGULAR);}
    static void heading(LinearLayout parent,String title,String description){
        Context c=parent.getContext();
        TextView t=title(c,title,28);if(android.os.Build.VERSION.SDK_INT>=28)t.setAccessibilityHeading(true);
        parent.addView(t);
        if(description.isEmpty()){space(parent,12);return;}
        TextView d=body(c,description);d.setPadding(0,dp(c,5),0,dp(c,12));parent.addView(d);
    }
    static void label(LinearLayout parent,String value){
        Context c=parent.getContext();TextView t=SpotifyStyle.text(c,value,14,SpotifyStyle.SUBDUED,SpotifyStyle.Font.BOLD);
        t.setPadding(0,dp(c,14),0,dp(c,8));parent.addView(t);
    }
    static void chip(LinearLayout parent,String text,boolean good){
        Context c=parent.getContext();TextView t=SpotifyStyle.text(c,text,12,good?SpotifyStyle.onColor(SpotifyStyle.accent()):Color.WHITE,SpotifyStyle.Font.BOLD);
        t.setBackground(rounded(c,good?SpotifyStyle.accent():SpotifyStyle.field(),20));t.setPadding(dp(c,10),dp(c,5),dp(c,10),dp(c,5));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMarginEnd(dp(c,6));parent.addView(t,p);
    }
    static LinearLayout line(Context c){
        LinearLayout row=new LinearLayout(c);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);return row;
    }
    static LinearLayout labels(Context c,String title,String summary){
        LinearLayout labels=SpotifyStyle.column(c);labels.addView(SpotifyStyle.text(c,title,16,Color.WHITE,SpotifyStyle.Font.BOLD));
        if(summary!=null&&!summary.isEmpty()){TextView d=body(c,summary);d.setPadding(0,dp(c,4),0,0);labels.addView(d);}
        return labels;
    }
    static LinearLayout actionRow(LinearLayout parent,String title,String summary,View.OnClickListener listener){
        Context c=parent.getContext();LinearLayout row=line(c);
        row.setMinimumHeight(dp(c,60));row.setPadding(dp(c,4),dp(c,10),dp(c,4),dp(c,10));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF),null,rounded(c,Color.WHITE,12)));
        row.addView(labels(c,title,summary),new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=SpotifyStyle.text(c,"›",25,SpotifyStyle.SUBDUED,SpotifyStyle.Font.REGULAR);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(arrow);
        row.setContentDescription(title+(summary==null||summary.isEmpty()?"":". "+summary));row.setOnClickListener(listener);row.setFocusable(true);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));return row;
    }
    static void infoRow(LinearLayout parent,String title,String summary){
        Context c=parent.getContext();LinearLayout box=labels(c,title,summary);
        box.setPadding(dp(c,4),dp(c,10),dp(c,4),dp(c,10));parent.addView(box,new LinearLayout.LayoutParams(-1,-2));
    }
    static void toggleRow(LinearLayout parent,String title,String summary,boolean checked,CompoundButton.OnCheckedChangeListener listener){
        Context c=parent.getContext();LinearLayout row=line(c);
        row.setMinimumHeight(dp(c,64));row.setPadding(dp(c,4),dp(c,8),dp(c,4),dp(c,8));
        LinearLayout text=labels(c,title,summary);text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMarginEnd(dp(c,12));row.addView(text,p);
        Switch toggle=new Switch(c);SpotifyStyle.style(toggle);toggle.setChecked(checked);toggle.setContentDescription(title+(summary==null?"":". "+summary));
        toggle.setOnCheckedChangeListener(listener);row.addView(toggle);row.setOnClickListener(v->toggle.toggle());parent.addView(row);
    }
    static Button button(Context c,String label,boolean primary,View.OnClickListener listener){
        Button b=new Button(c);SpotifyStyle.style(b,primary);b.setText(label);b.setPadding(dp(c,12),0,dp(c,12),0);b.setOnClickListener(listener);return b;
    }
    static Button primary(LinearLayout parent,String label,View.OnClickListener listener){
        Context c=parent.getContext();LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(c,48));p.topMargin=dp(c,8);p.bottomMargin=dp(c,8);
        Button action=button(c,label,true,listener);
        parent.addView(action,p);
        return action;
    }
    static void empty(LinearLayout parent,String title,String description){
        LinearLayout c=card(parent);infoRow(c,title,description);
    }
}

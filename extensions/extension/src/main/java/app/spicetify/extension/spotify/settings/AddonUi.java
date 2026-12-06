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
        box.setBackground(rounded(c,SpotifyStyle.elevated(),16));box.setPadding(dp(c,14),dp(c,10),dp(c,14),dp(c,10));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(c,10);parent.addView(box,p);return box;
    }
    static TextView title(Context c,String value,int size){return SpotifyStyle.text(c,value,size,Color.WHITE,SpotifyStyle.Font.TITLE);}
    static TextView body(Context c,String value){return SpotifyStyle.text(c,value,13,SpotifyStyle.SUBDUED,SpotifyStyle.Font.REGULAR);}
    static void heading(LinearLayout parent,String title,String description){
        Context c=parent.getContext();
        TextView t=title(c,title,28);if(android.os.Build.VERSION.SDK_INT>=28)t.setAccessibilityHeading(true);
        parent.addView(t);TextView d=body(c,description);d.setPadding(0,dp(c,5),0,dp(c,12));parent.addView(d);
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
    static void actionRow(LinearLayout parent,String title,String summary,View.OnClickListener listener){
        Context c=parent.getContext();LinearLayout row=line(c);
        row.setMinimumHeight(dp(c,60));row.setPadding(dp(c,4),dp(c,10),dp(c,4),dp(c,10));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF),null,rounded(c,Color.WHITE,12)));
        row.addView(labels(c,title,summary),new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=SpotifyStyle.text(c,"›",25,SpotifyStyle.SUBDUED,SpotifyStyle.Font.REGULAR);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(arrow);
        row.setContentDescription(title+(summary==null?"":". "+summary));row.setOnClickListener(listener);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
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
    static void primary(LinearLayout parent,String label,View.OnClickListener listener){
        Context c=parent.getContext();LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(c,48));p.topMargin=dp(c,8);p.bottomMargin=dp(c,8);
        parent.addView(button(c,label,true,listener),p);
    }
    static void empty(LinearLayout parent,String title,String description){
        LinearLayout c=card(parent);infoRow(c,title,description);
    }
}

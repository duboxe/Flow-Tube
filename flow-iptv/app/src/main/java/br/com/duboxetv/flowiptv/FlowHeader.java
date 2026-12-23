package br.com.duboxetv.flowiptv;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared native TV header. Keeps all navigation controls in the same position on every tab. */
final class FlowHeader {
    interface Navigator { void go(int section); void youtube(); }
    static final String[] TABS={"📺 TV","⚽ JOGOS","🎬 FILMES","📺 SÉRIES","⭐ KIDS","⚡ ANIME","💗 DORAMA"};
    private static int px(Activity a,int n){return Math.round(a.getResources().getDisplayMetrics().density*n);}
    private static GradientDrawable box(Activity a,int fill,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(px(a,9));
        if(stroke!=0)d.setStroke(px(a,2),stroke);return d;
    }
    private static Button button(Activity a,String title,Runnable click){
        Button b=new Button(a);b.setText(title);b.setAllCaps(false);b.setTextSize(11);
        b.setSingleLine(true);b.setTextColor(Color.WHITE);b.setBackground(box(a,0xff192432,0));
        b.setOnClickListener(v->click.run());b.setFocusable(true);
        b.setOnFocusChangeListener((v,focused)->b.setBackground(box(a,focused?0xff175466:0xff192432,focused?0xff00d9ff:0)));
        return b;
    }
    static LinearLayout create(Activity activity,int active,Navigator navigator){
        LinearLayout header=new LinearLayout(activity);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);header.setBackgroundColor(0xff10151e);
        header.setPadding(px(activity,5),px(activity,2),px(activity,5),px(activity,2));
        LinearLayout brand=new LinearLayout(activity);brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon=new ImageView(activity);icon.setImageResource(R.drawable.flow_logo);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        brand.addView(icon,new LinearLayout.LayoutParams(px(activity,116),px(activity,43)));
        TextView footer=new TextView(activity);footer.setText("Dev. Du Boxe TV");footer.setTextSize(9);
        footer.setTextColor(0xffc7d6e6);brand.addView(footer);
        header.addView(brand,new LinearLayout.LayoutParams(px(activity,154),-1));
        for(int i=0;i<TABS.length;i++){
            final int tab=i;Button b=button(activity,TABS[i],()->{if(tab!=active)navigator.go(tab);});
            b.setTag("flow-nav-"+i);
            b.setOnFocusChangeListener((v,focused)->b.setBackground(box(activity,focused||tab==active?0xff215a72:0xff192432,focused||tab==active?0xff00d9ff:0)));
            if(i==active){b.setBackground(box(activity,0xff215a72,0xff00d9ff));b.setOnClickListener(v->{b.requestFocus();});b.post(b::requestFocus);}
            LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(0,px(activity,44),1f);
            layout.setMargins(px(activity,2),0,px(activity,2),0);header.addView(b,layout);
        }
        Button youtube=button(activity,"▶ YOUTUBE",navigator::youtube);youtube.setTextSize(11);
        LinearLayout.LayoutParams y=new LinearLayout.LayoutParams(px(activity,110),px(activity,44));
        y.setMargins(px(activity,2),0,px(activity,2),0);header.addView(youtube,y);
        return header;
    }
    private FlowHeader(){}
}

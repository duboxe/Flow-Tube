package br.com.duboxetv.flowiptv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.content.SharedPreferences;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.Comparator;
import java.util.Locale;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@UnstableApi
public final class MainActivity extends Activity {
    private static final String DNS="http://claroplus.xyz";
    private static final int BACK=0xff091421, PANEL=0xff1b293b, CYAN=0xff00c6ff;
    private final ExecutorService executor=Executors.newFixedThreadPool(3);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Map<String,Bitmap> icons=new LinkedHashMap<>();
    private final Map<String,List<Ch>> channelGroups=new LinkedHashMap<>();
    private final Set<String> favoriteIds=new HashSet<>();
    private final List<Attempt> attempts=new ArrayList<>();
    private int attemptIndex=0,playGeneration=0;
    private boolean tsAllowed=true,hlsAllowed=true;
    private Ch playingChannel;
    private String activeTitle="",lastPlaybackError="";
    private TextView playbackStatus,footer;
    private FrameLayout heroContainer;
    private Runnable playbackDeadline;
    private final List<Cat> cats=new ArrayList<>();
    private final List<Ch> channels=new ArrayList<>();
    private String user="",pass="",ext="ts",cat="all";
    private FrameLayout root,preview,layer;
    private LinearLayout catList,channelList;
    private TextView subtitle,loginStatus;
    private EditText username,password;
    private ExoPlayer player;
    private PlayerView video;
    private boolean full=false,drawer=false;
    private static final class Cat {
        final String id,name;
        Cat(String id,String name){this.id=id;this.name=name;}
    }
    private static final class Ch {
        final int id;
        final String name,category,icon,directSource,groupKey;
        Ch(int id,String name,String category,String icon,String directSource){
            this.id=id;this.name=name;this.category=category;this.icon=icon;this.directSource=directSource;
            this.groupKey=normalizeChannel(name);
        }
    }
    private static final class Attempt {
        final Ch channel;
        final String format;
        final String direct;
        Attempt(Ch channel,String format,String direct){this.channel=channel;this.format=format;this.direct=direct;}
    }
    private static String normalizeChannel(String name){
        String cleaned=name.toUpperCase(Locale.ROOT).replaceFirst("^\\s*\\d{1,4}[\\s|.:-]+","");
        cleaned=cleaned.replaceAll("(?i)\\s*[|()\\[\\]\\-]*\\s*(ULTRA\\s*HD|FULL\\s*HD|FHD|UHD|4K|1080P|720P|HEVC|H\\.?265|H\\.?264|HD|SD|BACKUP|BKP|LOW)\\s*$","");
        return cleaned.replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }
    private static int quality(Ch c){
        String n=c.name.toUpperCase(Locale.ROOT);
        if(n.contains("4K")||n.contains("UHD"))return 4;
        if(n.contains("FHD")||n.contains("FULL HD")||n.contains("1080"))return 3;
        if(n.contains("HD")||n.contains("720"))return 2;
        return 1;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(5894 | View.SYSTEM_UI_FLAG_FULLSCREEN);
        root=new FrameLayout(this);root.setBackgroundColor(BACK);setContentView(root);loginScreen();
    }
    private int px(int x){return Math.round(getResources().getDisplayMetrics().density*x);}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);return l;}
    private GradientDrawable shape(int color,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(px(9));
        if(stroke!=0)d.setStroke(px(2),stroke);return d;
    }
    private LinearLayout.LayoutParams lp(int w,int h,int m){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:px(w),h<0?h:px(h));
        p.setMargins(px(m),px(m),px(m),px(m));return p;
    }
    private TextView text(String s,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(null,Typeface.BOLD);t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    private Button button(String s,Runnable action){
        Button b=new Button(this);b.setText(s);b.setTextColor(Color.WHITE);b.setAllCaps(false);
        b.setTextSize(15);b.setBackground(shape(PANEL,0));b.setFocusable(true);
        b.setOnFocusChangeListener((v,focused)->b.setBackground(shape(focused?0xff214b63:PANEL,focused?CYAN:0)));
        b.setOnClickListener(v->action.run());return b;
    }
    private void dialog(String msg){
        if(isFinishing())return;
        new AlertDialog.Builder(this).setTitle("Flow IPTV Pro").setMessage(msg).setPositiveButton("OK",null).show();
    }
    private void loginScreen(){
        root.removeAllViews();full=false;drawer=false;
        LinearLayout box=col();box.setPadding(px(28),px(20),px(28),px(20));
        box.setBackground(shape(PANEL,CYAN));
        root.addView(box,new FrameLayout.LayoutParams(px(515),-2,Gravity.CENTER));
        box.addView(text("FLOW IPTV PRO",30,CYAN,true),lp(-1,56,2));
        box.addView(text("Dev. Du Boxe TV  •  Android TV",16,Color.WHITE,false),lp(-1,35,2));
        box.addView(text("Servidor: "+DNS,14,0xffb6ccdf,false),lp(-1,34,2));
        username=new EditText(this);username.setSingleLine(true);username.setTextColor(-1);
        username.setHint("Usuário XC");username.setHintTextColor(0xffcccccc);box.addView(username,lp(-1,55,3));
        password=new EditText(this);password.setSingleLine(true);password.setTextColor(-1);
        password.setHint("Senha XC");password.setHintTextColor(0xffcccccc);
        password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(password,lp(-1,55,3));
        loginStatus=text("Informe usuário e senha da sua lista.",13,0xffb6ccdf,false);box.addView(loginStatus,lp(-1,35,3));
        box.addView(button("ENTRAR",this::connect),lp(-1,56,3));username.requestFocus();
    }
    private String api(String action){
        Uri.Builder b=Uri.parse(DNS+"/player_api.php").buildUpon()
            .appendQueryParameter("username",user).appendQueryParameter("password",pass);
        if(!action.isEmpty())b.appendQueryParameter("action",action);
        return b.build().toString();
    }
    private String request(String u)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(25000);c.setRequestProperty("Accept","application/json");
        try{
            int status=c.getResponseCode();
            if(status<200||status>=300)throw new Exception("API respondeu HTTP "+status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[16384];int n;
                while((n=in.read(buf))!=-1){
                    out.write(buf,0,n);
                    if(out.size()>32_000_000)throw new Exception("Lista grande demais para o teste");
                }
                return out.toString(StandardCharsets.UTF_8.name());
            }
        }finally{c.disconnect();}
    }
    private void connect(){
        String u=username.getText().toString().trim(),p=password.getText().toString().trim();
        if(u.isEmpty()||p.isEmpty()){loginStatus.setText("Preencha usuário e senha.");return;}
        user=u;pass=p;loginStatus.setText("Conectando à API Xtream...");
        executor.execute(()->{
            try{
                JSONObject login=new JSONObject(request(api("")));
                JSONObject info=login.optJSONObject("user_info");
                if(info==null||info.optInt("auth")!=1)throw new Exception("Acesso não autorizado");
                if(!"Active".equalsIgnoreCase(info.optString("status","Active")))throw new Exception("Conta inativa");
                JSONArray forms=info.optJSONArray("allowed_output_formats");
                boolean acceptTs=forms==null,acceptHls=forms==null;
                if(forms!=null)for(int i=0;i<forms.length();i++){
                    String fmt=forms.optString(i);
                    if("ts".equalsIgnoreCase(fmt)||"mpegts".equalsIgnoreCase(fmt))acceptTs=true;
                    if("m3u8".equalsIgnoreCase(fmt)||"hls".equalsIgnoreCase(fmt))acceptHls=true;
                }
                if(!acceptTs&&!acceptHls){acceptTs=true;acceptHls=true;}
                final boolean gotTs=acceptTs,gotHls=acceptHls;
                JSONArray cdata=new JSONArray(request(api("get_live_categories")));
                JSONArray sdata=new JSONArray(request(api("get_live_streams")));
                List<Cat> c=new ArrayList<>();List<Ch> ch=new ArrayList<>();
                c.add(new Cat("favorites","★ FAVORITOS"));
                c.add(new Cat("all","▣ TODOS OS CANAIS"));
                for(int i=0;i<cdata.length();i++){
                    JSONObject o=cdata.optJSONObject(i);
                    if(o!=null)c.add(new Cat(o.optString("category_id"),o.optString("category_name")));
                }
                for(int i=0;i<sdata.length();i++){
                    JSONObject o=sdata.optJSONObject(i);
                    if(o!=null&&o.optInt("stream_id")>0)
                        ch.add(new Ch(o.optInt("stream_id"),o.optString("name"),o.optString("category_id"),
                            o.optString("stream_icon",""),o.optString("direct_source","")));
                }
                runOnUiThread(()->{
                    tsAllowed=gotTs;hlsAllowed=gotHls;
                    cats.clear();cats.addAll(c);channels.clear();channels.addAll(ch);
                    channelGroups.clear();
                    for(Ch stream:channels){
                        String key=stream.category+"@"+stream.groupKey;
                        List<Ch> list=channelGroups.get(key);
                        if(list==null){list=new ArrayList<>();channelGroups.put(key,list);}
                        list.add(stream);
                    }
                    for(List<Ch> list:channelGroups.values())
                        list.sort((a,b)->Integer.compare(quality(b),quality(a)));
                    favoriteIds.clear();
                    SharedPreferences prefs=getSharedPreferences("flowiptv",MODE_PRIVATE);
                    favoriteIds.addAll(prefs.getStringSet("fav_"+user,new HashSet<>()));
                    cat="all";tvScreen();
                });
            }catch(Exception ex){
                runOnUiThread(()->loginStatus.setText("Erro: "+ex.getClass().getSimpleName()+" — "+ex.getMessage()));
            }
        });
    }
    private void tvScreen(){
        root.removeAllViews();full=false;drawer=false;
        LinearLayout page=col();page.setBackgroundColor(BACK);root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=row();top.setBackgroundColor(0xff1b2a3b);top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(px(10),px(3),px(10),px(3));page.addView(top,lp(-1,75,0));
        top.addView(text("FLOW IPTV",23,CYAN,true),lp(180,-1,3));
        String[] tabs={"TV","JOGOS","FILMES","SÉRIES","KIDS","ANIME","DORAMA"};
        for(int i=0;i<tabs.length;i++){
            final int idx=i;
            Button b=button(tabs[i],()->{if(idx>0)dialog("Aba em desenvolvimento. Teste TV ao vivo primeiro.");});
            top.addView(b,new LinearLayout.LayoutParams(0,px(53),1));
        }
        top.addView(button("SAIR",this::logout),lp(68,54,3));
        LinearLayout body=row();body.setPadding(px(10),px(8),px(10),px(8));
        page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        ScrollView sc=new ScrollView(this);sc.setBackground(shape(PANEL,0));
        body.addView(sc,new LinearLayout.LayoutParams(px(250),-1));catList=col();sc.addView(catList);
        LinearLayout center=col();center.setPadding(px(10),0,0,0);
        body.addView(center,new LinearLayout.LayoutParams(0,-1,1));
        preview=new FrameLayout(this);preview.setBackground(shape(0xff02060a,CYAN));
        center.addView(preview,new LinearLayout.LayoutParams(-1,0,4));
        TextView splash=text("  FLOW IPTV PRO  •  Selecione um canal abaixo",23,CYAN,true);
        splash.setGravity(Gravity.CENTER);preview.addView(splash,new FrameLayout.LayoutParams(-1,-1));
        preview.setFocusable(true);preview.setOnClickListener(v->enterFullscreen());
        subtitle=text("CANAIS EM DESTAQUE • TV AO VIVO",17,Color.WHITE,true);
        center.addView(subtitle,lp(-1,39,1));
        ScrollView cs=new ScrollView(this);center.addView(cs,new LinearLayout.LayoutParams(-1,0,5));
        channelList=col();cs.addView(channelList);
        page.addView(text("  FLOW IPTV PRO • Dev. Du Boxe TV     ← Categorias no fullscreen",13,0xff98bace,false),lp(-1,37,0));
        renderCats();renderChannels();
    }
    private void renderCats(){
        catList.removeAllViews();catList.addView(text("CATEGORIAS",18,Color.WHITE,true),lp(-1,45,8));
        for(Cat c:cats){
            Button b=button(c.name,()->{cat=c.id;renderCats();renderChannels();});
            if(c.id.equals(cat))b.setBackground(shape(0xff14516b,CYAN));
            catList.addView(b,lp(-1,55,4));
        }
    }
    private void renderChannels(){
        channelList.removeAllViews();GridLayout grid=new GridLayout(this);grid.setColumnCount(4);
        channelList.addView(grid);
        int count=0;
        int width=Math.max(px(150),(getResources().getDisplayMetrics().widthPixels-px(340))/4);
        for(Ch ch:channels){
            if(!"all".equals(cat)&&!cat.equals(ch.category))continue;
            Button b=button("▣\n"+ch.name,()->play(ch));b.setGravity(Gravity.CENTER);
            b.setMaxLines(3);
            GridLayout.LayoutParams p=new GridLayout.LayoutParams();p.width=width;p.height=px(94);
            p.setMargins(px(3),px(4),px(3),px(4));grid.addView(b,p);
            if(++count>=200)break;
        }
        if(count==0)channelList.addView(text("Nenhum canal nesta categoria.",18,Color.WHITE,false));
    }
    private void play(Ch ch){
        String key=ch.category+"@"+ch.groupKey;
        List<Ch> group=channelGroups.get(key);
        if(group==null||group.isEmpty()){group=new ArrayList<>();group.add(ch);}
        playingChannel=ch;activeTitle=ch.name;attempts.clear();
        // Two full rounds: current stream, alternate resolutions in the same logical group,
        // then alternative XC format. No unrelated channel is substituted.
        List<Ch> ordered=new ArrayList<>();ordered.add(ch);
        for(Ch alt:group)if(alt.id!=ch.id)ordered.add(alt);
        for(int round=0;round<2;round++){
            for(Ch source:ordered){
                if(!source.directSource.isEmpty()&&(source.directSource.startsWith("https://")||source.directSource.startsWith("http://")))
                    attempts.add(new Attempt(source,"direct",source.directSource));
                if(tsAllowed)attempts.add(new Attempt(source,"ts",null));
                if(hlsAllowed)attempts.add(new Attempt(source,"m3u8",null));
            }
        }
        attemptIndex=0;lastPlaybackError="";
        if(subtitle!=null)subtitle.setText("▶ "+ch.name+"   •   OK para tela cheia");
        startAttempt();
    }
    private void startAttempt(){
        if(attemptIndex>=attempts.size()){
            String label=playingChannel==null?"Canal":playingChannel.name;
            String msg="Não foi possível abrir "+label+" após "+attempts.size()+" tentativas. "+lastPlaybackError;
            if(playbackStatus!=null)playbackStatus.setText("Sem sinal • escolha outro canal");
            dialog(msg);return;
        }
        Attempt a=attempts.get(attemptIndex++);
        final int generation=++playGeneration;
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        if(player!=null){player.release();player=null;}
        player=new ExoPlayer.Builder(this).build();
        final ExoPlayer playing=player;
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){
                if(generation!=playGeneration)return;
                if(state==Player.STATE_READY){
                    if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
                    if(playbackStatus!=null)playbackStatus.setText("AO VIVO  •  "+a.channel.name);
                } else if(state==Player.STATE_BUFFERING){
                    if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
                    playbackDeadline=()->{
                        if(generation==playGeneration&&playing.getPlaybackState()==Player.STATE_BUFFERING){
                            lastPlaybackError="Buffer demorou mais de 18 segundos";
                            startAttempt();
                        }
                    };
                    handler.postDelayed(playbackDeadline,18000);
                }
            }
            @Override public void onPlayerError(PlaybackException error){
                if(generation!=playGeneration)return;
                lastPlaybackError=error.getErrorCodeName();
                startAttempt();
            }
        });
        if(video==null){
            video=new PlayerView(this);video.setUseController(false);
            video.setControllerAutoShow(false);
            video.setFocusable(true);video.setOnClickListener(v->enterFullscreen());
        }
        video.setPlayer(player);
        if(full&&layer!=null){
            ViewGroup parent=(ViewGroup)video.getParent();
            if(parent!=null)parent.removeView(video);
            if(layer.indexOfChild(video)<0)layer.addView(video,0,new FrameLayout.LayoutParams(-1,-1));
        }else if(preview!=null){
            ViewGroup parent=(ViewGroup)video.getParent();
            if(parent!=null)parent.removeView(video);
            preview.removeAllViews();
            preview.addView(video,new FrameLayout.LayoutParams(-1,-1));
            addFullscreenButton();
        }
        if(playbackStatus!=null)playbackStatus.setText("Conectando • "+a.channel.name+" • "+a.format+" ("+attemptIndex+"/"+attempts.size()+")");
        String url=a.direct!=null?a.direct:(DNS+"/live/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+a.channel.id+"."+a.format);
        MediaItem.Builder item=new MediaItem.Builder().setUri(url);
        // An HLS manifest is NOT equivalent to a raw MPEG-TS stream.
        if("m3u8".equals(a.format)||url.toLowerCase(Locale.ROOT).contains(".m3u8"))
            item.setMimeType("application/x-mpegURL");
        else if("ts".equals(a.format)||url.toLowerCase(Locale.ROOT).contains(".ts"))
            item.setMimeType("video/mp2t");
        player.setMediaItem(item.build());
        player.prepare();
        player.play();
    }
    private void addFullscreenButton(){
        if(preview==null||full)return;
        Button maximize=button("⛶ TELA CHEIA",this::enterFullscreen);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(px(150),px(46),Gravity.TOP|Gravity.RIGHT);
        p.setMargins(px(8),px(8),px(12),px(8));preview.addView(maximize,p);
    }
    private void toggleFavorite(Ch ch){
        String id=String.valueOf(ch.id);
        if(!favoriteIds.add(id))favoriteIds.remove(id);
        getSharedPreferences("flowiptv",MODE_PRIVATE).edit().putStringSet("fav_"+user,new HashSet<>(favoriteIds)).apply();
        renderChannels();
    }
    private void confirmExit(){
        new AlertDialog.Builder(this).setTitle("Sair do Flow IPTV Pro?")
          .setMessage("Deseja realmente fechar o aplicativo?")
          .setNegativeButton("NÃO",null)
          .setPositiveButton("SIM",(d,w)->{if(player!=null){player.release();player=null;}finishAffinity();})
          .show();
    }
    private void enterFullscreen(){
        if(video==null){dialog("Escolha um canal antes de abrir em tela cheia.");return;}
        if(full)return;full=true;
        layer=new FrameLayout(this);layer.setBackgroundColor(Color.BLACK);
        root.addView(layer,new FrameLayout.LayoutParams(-1,-1));
        if(video.getParent()!=null)((ViewGroup)video.getParent()).removeView(video);
        layer.addView(video,new FrameLayout.LayoutParams(-1,-1));
        layer.setFocusableInTouchMode(true);layer.requestFocus();
    }
    private void openDrawer(){
        if(!full||drawer)return;drawer=true;
        ScrollView sc=new ScrollView(this);sc.setTag("drawer");sc.setBackground(shape(0xf0112134,CYAN));
        layer.addView(sc,new FrameLayout.LayoutParams(px(360),-1,Gravity.LEFT));
        LinearLayout list=col();list.setPadding(px(12),px(8),px(12),px(8));sc.addView(list);
        list.addView(text("FLOW IPTV • CATEGORIAS",20,CYAN,true),lp(-1,65,3));
        for(Cat c:cats){
            list.addView(button(c.name,()->{cat=c.id;removeDrawer();renderCats();renderChannels();openDrawer();}),lp(-1,48,2));
        }
        list.addView(text("CANAIS",18,CYAN,true),lp(-1,50,2));
        int n=0;
        for(Ch ch:channels){
            if(!"all".equals(cat)&&!cat.equals(ch.category))continue;
            list.addView(button(ch.name,()->play(ch)),lp(-1,47,2));
            if(++n>=100)break;
        }
        if(list.getChildCount()>1)list.getChildAt(1).requestFocus();
    }
    private void removeDrawer(){
        if(layer!=null){View v=layer.findViewWithTag("drawer");if(v!=null)layer.removeView(v);}
        drawer=false;if(layer!=null)layer.requestFocus();
    }
    private void leaveFullscreen(){
        if(!full)return;removeDrawer();
        if(video!=null&&video.getParent()!=null)((ViewGroup)video.getParent()).removeView(video);
        root.removeView(layer);layer=null;full=false;
        if(video!=null)preview.addView(video,new FrameLayout.LayoutParams(-1,-1));
        preview.requestFocus();
    }
    private void logout(){
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        if(player!=null){player.release();player=null;}user="";pass="";
        cats.clear();channels.clear();channelGroups.clear();cat="all";loginScreen();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(full&&e.getAction()==KeyEvent.ACTION_DOWN){
            int k=e.getKeyCode();
            if(k==KeyEvent.KEYCODE_DPAD_LEFT){openDrawer();return true;}
            if(k==KeyEvent.KEYCODE_DPAD_RIGHT&&drawer){removeDrawer();return true;}
            if(k==KeyEvent.KEYCODE_BACK){if(drawer)removeDrawer();else leaveFullscreen();return true;}
            if(k==KeyEvent.KEYCODE_MENU){if(drawer)removeDrawer();else openDrawer();return true;}
        }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed(){
        if(full){if(drawer)removeDrawer();else leaveFullscreen();}
        else confirmExit();
    }
    @Override protected void onStop(){if(player!=null)player.pause();super.onStop();}
    @Override protected void onDestroy(){
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        if(player!=null)player.release();
        executor.shutdownNow();super.onDestroy();
    }
}

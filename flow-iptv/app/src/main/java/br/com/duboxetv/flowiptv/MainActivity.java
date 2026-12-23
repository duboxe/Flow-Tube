package br.com.duboxetv.flowiptv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.app.DownloadManager;
import android.database.Cursor;
import android.os.Environment;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import java.io.File;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ClipDrawable;
import android.util.Base64;
import android.text.TextUtils;
import java.text.SimpleDateFormat;
import java.util.TimeZone;
import java.util.Date;
import java.util.Collections;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.content.SharedPreferences;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.Comparator;
import java.util.Locale;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.webkit.WebView;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.common.VideoSize;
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
    private static final String PANEL_API="https://a-live.us/appp/api.php";
    private String DNS="http://claroplus.xyz";
    private String panelToken="";
    private final Runnable panelHeartbeat=()->sendPanelHeartbeat();
    private static final int BACK=0xff050607, PANEL=0xff161719, CYAN=0xff00c6ff;
    private final ExecutorService executor=Executors.newFixedThreadPool(3);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Map<String,Bitmap> icons=new LinkedHashMap<>();
    private final Map<String,List<Ch>> channelGroups=new LinkedHashMap<>();
    private final Map<Integer,Program> programs=new LinkedHashMap<>();
    private final Map<Integer,List<Program>> schedules=new LinkedHashMap<>();
    private final Set<Integer> schedulePending=new HashSet<>();
    private boolean epgOverlay=false;
    private TextView heroLive,heroEpg,heroResolution;
    private boolean drawerChannelFocused=false;
    private final Set<Integer> epgPending=new HashSet<>();
    private final Set<Integer> epgChecked=new HashSet<>();
    private final List<Vod> kidsContent=new ArrayList<>();
    private final List<Cat> kidsCategories=new ArrayList<>();
    private String currentKidCategory="all";
    private String lastKidsFocusTag="";
    private String kidSearch="",kidProducer="";
    private String kidsError="";
    private boolean kidsLoaded=false,loadingKids=false,kidsMode=false;
    private GamesScreen gamesScreen;
    private SeriesScreen seriesScreen;
    private LinearLayout drawerChannels,drawerCats;
    private ScrollView drawerChannelScroll;
    private Ch selectedChannel;
    private int lastTvFocusedId=0,lastMovieFocusedId=0,moviePageOffset=0;
    private boolean restoreTvFocus=false,restoreMovieFocus=false;
    private int currentSection=0;
    private final Set<String> favoriteIds=new HashSet<>();
    private final List<Attempt> attempts=new ArrayList<>();
    private int attemptIndex=0,playGeneration=0;
    private boolean tsAllowed=true,hlsAllowed=true;
    private Ch playingChannel;
    private String activeTitle="",lastPlaybackError="";
    private TextView playbackStatus,footer;
    private TextView sectionTitle;
    private LinearLayout topBar;
    private FrameLayout heroContainer;
    private Runnable playbackDeadline;
    private final List<Cat> cats=new ArrayList<>();
    private final List<Ch> channels=new ArrayList<>();
    private String user="",pass="",ext="ts",cat="all";
    private FrameLayout root,preview,layer;
    private LinearLayout catList,channelList;
    private TextView subtitle,loginStatus;
    private EditText username,password;
    private Button loginEnter;
    private android.widget.ProgressBar loginProgress;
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
    private static final class Vod {
        final int id; final String name,category,poster,extension;
        Vod(int id,String name,String category,String poster,String extension){
            this.id=id;this.name=name;this.category=category;this.poster=poster;this.extension=extension;
        }
    }
    private static final class Program {
        final long start,end;final String title;
        Program(long start,long end,String title){this.start=start;this.end=end;this.title=title;}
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
        b.setOnFocusChangeListener((v,focused)->{b.setBackground(shape(focused?0xff183e49:PANEL,focused?CYAN:0));b.setElevation(focused?px(8):0);});
        b.setOnClickListener(v->action.run());return b;
    }
    private void dialog(String msg){
        if(isFinishing())return;
        new AlertDialog.Builder(this).setTitle("Flow IPTV Pro").setMessage(msg).setPositiveButton("OK",null).show();
    }
    private boolean manualLogout=false;
    private void loginScreen(){
        root.removeAllViews();full=false;drawer=false;
        LinearLayout box=col();box.setPadding(px(28),px(20),px(28),px(20));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff061020,0xff104b9d,0xff050a18}));
        box.setBackground(shape(0xff101b30,0xff4988c5));
        root.addView(box,new FrameLayout.LayoutParams(px(515),-2,Gravity.CENTER));
        ImageView brand=new ImageView(this);brand.setImageResource(R.drawable.flow_logo);brand.setScaleType(ImageView.ScaleType.FIT_CENTER);box.addView(brand,lp(-1,105,2));TextView prompt=text("Entre com seu acesso",25,Color.WHITE,true);prompt.setGravity(Gravity.CENTER);box.addView(prompt,lp(-1,55,2));
        username=new EditText(this);username.setSingleLine(true);username.setTextColor(-1);
        username.setBackground(shape(0xff19263d,CYAN));username.setPadding(px(15),0,px(15),0);username.setHint("Usuário");username.setHintTextColor(0xffcccccc);box.addView(username,lp(-1,55,3));
        password=new EditText(this);password.setSingleLine(true);password.setTextColor(-1);
        password.setBackground(shape(0xff19263d,0xff4988c5));password.setPadding(px(15),0,px(15),0);password.setHint("Senha");password.setHintTextColor(0xffcccccc);
        password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(password,lp(-1,55,3));
        SharedPreferences savedLogin=getSharedPreferences("flow_login_local",MODE_PRIVATE);
        username.setText(savedLogin.getString("user",""));
        password.setText(savedLogin.getString("pass",""));
        loginStatus=text("MAC: "+androidDeviceMac()+"\nInforme usuário e senha da sua lista.",13,0xffb6ccdf,false);box.addView(loginStatus,lp(-1,48,3));
        loginProgress=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);loginProgress.setIndeterminate(true);loginProgress.setVisibility(View.GONE);box.addView(loginProgress,lp(-1,8,2));
        loginEnter=button("Entrar",this::connect);loginEnter.setBackground(shape(0xff145bc9,CYAN));box.addView(loginEnter,lp(-1,56,3));username.requestFocus();
        if(!manualLogout&&!username.getText().toString().isEmpty()&&!password.getText().toString().isEmpty())handler.post(this::connect);
    }
    private String api(String action){
        Uri.Builder b=Uri.parse(DNS+"/player_api.php").buildUpon()
            .appendQueryParameter("username",user).appendQueryParameter("password",pass);
        if(!action.isEmpty())b.appendQueryParameter("action",action);
        return b.build().toString();
    }
    private String request(String u)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(60000);c.setRequestProperty("Accept","application/json");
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
    private String postJson(String endpoint,JSONObject payload)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();
        c.setRequestMethod("POST");c.setConnectTimeout(15000);c.setReadTimeout(20000);
        c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
        c.setRequestProperty("Accept","application/json");
        byte[] body=payload.toString().getBytes(StandardCharsets.UTF_8);
        c.setFixedLengthStreamingMode(body.length);
        try{
            try(java.io.OutputStream out=c.getOutputStream()){out.write(body);}
            int status=c.getResponseCode();
            InputStream stream=(status>=200&&status<400)?c.getInputStream():c.getErrorStream();
            String response;
            try(InputStream in=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
                response=out.toString(StandardCharsets.UTF_8.name());
            }
            if(status<200||status>=300)throw new Exception("Painel respondeu HTTP "+status+": "+response);
            return response;
        }finally{c.disconnect();}
    }
    private String androidDeviceId(){
        SharedPreferences prefs=getSharedPreferences("flow_device_identity",MODE_PRIVATE);
        String id=prefs.getString("stable_device_id","");
        if(id.isEmpty()){
            id=java.util.UUID.randomUUID().toString().replace("-","");
            prefs.edit().putString("stable_device_id",id).apply();
        }
        return id;
    }
    private String androidDeviceMac(){
        String id=androidDeviceId().toUpperCase(Locale.ROOT);
        String raw=id.length()>=12?id.substring(0,12):String.format(Locale.ROOT,"%1$-12s",id).replace(' ','0');
        return raw.substring(0,2)+":"+raw.substring(2,4)+":"+raw.substring(4,6)+":"+raw.substring(6,8)+":"+raw.substring(8,10)+":"+raw.substring(10,12);
    }
    private String deviceLoadingStatus(String message){return "MAC: "+androidDeviceMac()+"\n"+message;}
    private void loginNoPainel(String username,String password)throws Exception{
        JSONObject payload=new JSONObject();payload.put("action","login");
        payload.put("username",username);payload.put("password",password);
        payload.put("device_id",androidDeviceId());payload.put("mac",androidDeviceMac());
        payload.put("version","0.8.0");
        JSONObject result=new JSONObject(postJson(PANEL_API,payload));
        if(!result.optBoolean("ok"))throw new Exception(result.optString("error","Usuário ou senha não autorizados no painel"));
        String assignedDns=result.optString("dns","").trim();
        String token=result.optString("token","").trim();
        if(assignedDns.isEmpty()||token.isEmpty())throw new Exception("Painel não retornou DNS ou token");
        DNS=assignedDns.replaceAll("/+$","");panelToken=token;
    }
    private void schedulePanelHeartbeat(){
        handler.removeCallbacks(panelHeartbeat);
        if(!panelToken.isEmpty())handler.postDelayed(panelHeartbeat,60000);
    }
    private void sendPanelHeartbeat(){
        if(panelToken.isEmpty())return;
        executor.execute(()->{
            try{
                JSONObject payload=new JSONObject();payload.put("action","heartbeat");payload.put("token",panelToken);
                JSONObject result=new JSONObject(postJson(PANEL_API,payload));
                if(!result.optBoolean("ok"))throw new Exception("Acesso desativado pelo painel");
                String assignedDns=result.optString("dns","").trim();
                if(!assignedDns.isEmpty())DNS=assignedDns.replaceAll("/+$","");
                runOnUiThread(this::schedulePanelHeartbeat);
            }catch(Exception e){
                panelToken="";
                runOnUiThread(()->{handler.removeCallbacks(panelHeartbeat);dialog("A conexão com o painel foi encerrada. Entre novamente para validar seu acesso.");});
            }
        });
    }
    private void connect(){
        String u=username.getText().toString().trim(),p=password.getText().toString().trim();
        if(u.isEmpty()||p.isEmpty()){loginStatus.setText("Preencha usuário e senha.");return;}
        user=u;pass=p;adultUnlocked=false;loginStatus.setText(deviceLoadingStatus("Conectando... carregando canais, filmes e séries."));username.setVisibility(View.GONE);password.setVisibility(View.GONE);loginEnter.setVisibility(View.GONE);loginProgress.setVisibility(View.VISIBLE);
        executor.execute(()->{
            try{
                loginNoPainel(u,p);
                JSONObject login=new JSONObject(request(api("")));
                JSONObject info=login.optJSONObject("user_info");
                if(info==null||info.optInt("auth")!=1)throw new Exception("Acesso não autorizado");
                if(!"Active".equalsIgnoreCase(info.optString("status","Active")))throw new Exception("Conta inativa");
                getSharedPreferences("flow_login_local",MODE_PRIVATE).edit().putString("user",u).putString("pass",p).apply();
                manualLogout=false;
                JSONArray forms=info.optJSONArray("allowed_output_formats");
                boolean acceptTs=forms==null,acceptHls=forms==null;
                if(forms!=null)for(int i=0;i<forms.length();i++){
                    String fmt=forms.optString(i);
                    if("ts".equalsIgnoreCase(fmt)||"mpegts".equalsIgnoreCase(fmt))acceptTs=true;
                    if("m3u8".equalsIgnoreCase(fmt)||"hls".equalsIgnoreCase(fmt))acceptHls=true;
                }
                if(!acceptTs&&!acceptHls){acceptTs=true;acceptHls=true;}
                final boolean gotTs=true,gotHls=true;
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
                GamesScreen.preload();
                runOnUiThread(()->{
                    tsAllowed=gotTs;hlsAllowed=gotHls;
                    schedulePanelHeartbeat();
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
                    cat="all";kidsLoaded=false;kidsError="";kidsMode=false;programs.clear();epgChecked.clear();schedules.clear();schedulePending.clear();movieReady=false;movieLoading=true;movieLoadError="";startupMoviesDone=false;startupSeriesDone=false;startupHomeShown=false;loginProgress.setVisibility(View.VISIBLE);loginStatus.setText(deviceLoadingStatus("Preparando catálogos: filmes e séries..."));if(seriesScreen==null)seriesScreen=createSeriesScreen();seriesScreen.preload(()->{startupSeriesDone=true;finishStartupIfReady();});executor.execute(()->{try{preloadMovies();startupMoviesDone=true;finishStartupIfReady();}catch(Exception e){runOnUiThread(()->{movieReady=false;movieLoading=false;movieLoadError=e.getClass().getSimpleName();startupMoviesDone=true;startupSeriesDone=true;finishStartupIfReady();if(movieOpenPending){movieOpenPending=false;dialog("Não foi possível carregar os filmes. "+movieLoadError);}});}});
                });
            }catch(Exception ex){
                runOnUiThread(()->{loginProgress.setVisibility(View.GONE);username.setVisibility(View.VISIBLE);password.setVisibility(View.VISIBLE);loginEnter.setVisibility(View.VISIBLE);loginStatus.setText("Erro: "+ex.getClass().getSimpleName()+" — "+ex.getMessage());username.requestFocus();});
            }
        });
    }
    private boolean isKidsCategory(String name){
        String n=java.text.Normalizer.normalize(name.toUpperCase(Locale.ROOT),java.text.Normalizer.Form.NFD)
            .replaceAll("[^\\p{ASCII}]","");
        return !adultName(name)&&(n.contains("INFANT")||n.contains("ANIMAC")||n.contains("ANIME")||n.contains("KIDS")||n.contains("DESENH")||n.contains("CRIANC")||n.contains("CARTOON")||n.contains("PIXAR")||n.contains("DREAMWORKS")||n.contains("NICKELODEON")||n.contains("FAMILIA")||n.contains("FAMILY"));
    }
    private void fetchKids(){
        if(kidsLoaded||loadingKids)return;
        loadingKids=true;
        executor.execute(()->{
            try{
                List<Cat> eligible=new ArrayList<>();List<Vod> result=new ArrayList<>();Set<Integer> seen=new HashSet<>();
                if(movieReady){
                    for(Cat category:movieCats)if(isKidsCategory(category.name))eligible.add(category);
                    Set<String> ids=new HashSet<>();for(Cat category:eligible)ids.add(category.id);
                    for(Vod item:movies)if(ids.contains(item.category)&&!adultMovie(item)&&!adultName(item.name)&&seen.add(item.id))result.add(item);
                }else{
                    JSONArray categories=new JSONArray(request(api("get_vod_categories")));
                    for(int i=0;i<categories.length();i++){JSONObject c=categories.optJSONObject(i);if(c==null)continue;String name=c.optString("category_name",""),id=c.optString("category_id","");if(!id.isEmpty()&&isKidsCategory(name))eligible.add(new Cat(id,name));}
                    for(Cat category:eligible){
                        try{JSONArray streams=new JSONArray(request(api("get_vod_streams")+"&category_id="+Uri.encode(category.id)));
                            for(int i=0;i<streams.length();i++){JSONObject item=streams.optJSONObject(i);if(item==null)continue;String name=item.optString("name","Sem título");int id=item.optInt("stream_id",0);if(id<=0||adultName(name)||!seen.add(id))continue;result.add(new Vod(id,name,item.optString("category_id",category.id),item.optString("stream_icon",""),item.optString("container_extension","mp4")));}
                        }catch(Exception ignored){}
                    }
                }
                final List<Cat> loadedCategories=eligible;final List<Vod> loadedItems=result;
                runOnUiThread(()->{kidsCategories.clear();kidsCategories.addAll(loadedCategories);kidsContent.clear();kidsContent.addAll(loadedItems);kidsLoaded=true;loadingKids=false;if(kidsMode)kidsScreen();});
            }catch(Exception ex){runOnUiThread(()->{loadingKids=false;if(kidsMode){kidsError="Não foi possível carregar o catálogo: "+ex.getMessage();kidsScreen();}});}
        });
    }
    private boolean kidMatches(Vod item){
        if(!kidSearch.isEmpty()&&!normalizeProvider(item.name).contains(normalizeProvider(kidSearch)))return false;
        if(!"all".equals(currentKidCategory)){
            if(currentKidCategory.startsWith("age:")){
                String token=currentKidCategory.substring(4);
                boolean found=false;for(Cat c:kidsCategories)if(c.id.equals(item.category)){
                    String n=normalizeProvider(c.name);found=n.contains(token);break;
                }
                if(!found)return false;
            }else if(!currentKidCategory.equals(item.category))return false;
        }
        if(!kidProducer.isEmpty()){
            String n=normalizeProvider(item.name);
            for(Cat c:kidsCategories)if(c.id.equals(item.category)){n+=" "+normalizeProvider(c.name);break;}
            if(!n.contains(kidProducer)&&!(kidProducer.equals("PEPPA PIG")&&(n.contains("PEPPA")||n.contains("PEPA"))))return false;
        }
        return true;
    }
    private void kidsSearchDialog(){
        EditText input=new EditText(this);input.setSingleLine(true);input.setText(kidSearch);input.setHint("Nome do filme ou desenho");
        new AlertDialog.Builder(this).setTitle("Buscar no Kids").setView(input)
            .setPositiveButton("BUSCAR",(d,w)->{kidSearch=input.getText().toString().trim();kidsScreen();})
            .setNeutralButton("LIMPAR",(d,w)->{kidSearch="";kidsScreen();})
            .setNegativeButton("CANCELAR",null).show();
    }
    private void openKidsSeries(){
        if(player!=null){player.release();player=null;}kidsMode=false;full=false;
        currentSection=7;if(seriesScreen==null)seriesScreen=createSeriesScreen();
        seriesScreen.showMode("kids");
    }
    private void localArt(ImageView target,String filename){
        try(InputStream in=getAssets().open(filename+".webp.b64");ByteArrayOutputStream buffer=new ByteArrayOutputStream()){
            byte[] chunk=new byte[4096];int n;while((n=in.read(chunk))!=-1)buffer.write(chunk,0,n);
            byte[] decoded=Base64.decode(buffer.toByteArray(),Base64.DEFAULT);
            BitmapFactory.Options options=new BitmapFactory.Options();options.inPreferredConfig=Bitmap.Config.RGB_565;
            Bitmap bitmap=BitmapFactory.decodeByteArray(decoded,0,decoded.length,options);
            if(bitmap!=null)target.setImageBitmap(bitmap);
        }catch(Exception ignored){}
    }
    private int kidColor(int index){
        final int[] colors={0xffffba31,0xff2acfe1,0xff9b5de5,0xff337ae5,0xff3fc47b};
        return colors[Math.abs(index)%colors.length];
    }
    private void kidsScreen(){
        if(currentSection==4){
            View focused=getCurrentFocus();
            if(focused!=null&&focused.getTag() instanceof String)lastKidsFocusTag=(String)focused.getTag();
        }
        if((currentSection==3||currentSection==5||currentSection==6||currentSection==7)&&seriesScreen!=null)seriesScreen.stop();
        kidsMode=true;currentSection=4;full=false;drawer=false;clearMovieTrailer();movieHeroView=null;firstKidCard=null;
        if(player!=null){player.release();player=null;}
        if(video!=null){video.setPlayer(null);video=null;}
        root.removeAllViews();
        LinearLayout page=col();page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff083b4b,0xff126b70,0xff0d1522}));
        root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        page.addView(FlowHeader.create(this,4,new FlowHeader.Navigator(){
            @Override public void go(int tab){navigateFlowTab(tab);}
            @Override public void youtube(){openTizenTube();}
        }),lp(-1,58,0));
        LinearLayout body=row();body.setPadding(px(14),px(10),px(14),px(8));
        page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout kidsSide=new FrameLayout(this);
        body.addView(kidsSide,new LinearLayout.LayoutParams(px(225),-1));
        kidsSide.setBackground(shape(0xff174b50,0xff72ead0));
        ScrollView menuScroll=new ScrollView(this);menuScroll.setBackground(shape(0xff15505a,0xff72ead0));
        kidsSide.addView(menuScroll,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout menu=col();movieMenu=menu;menu.setPadding(px(6),px(8),px(6),px(9));menuScroll.addView(menu);
        menu.addView(text("🧸 FLOW KIDS • AVENTURAS",14,0xffa6fff0,true),lp(-1,41,3));
        Button kidSearchButton=button("⌕ BUSCAR POR NOME",this::kidsSearchDialog);kidSearchButton.setTag("kid-search");menu.addView(kidSearchButton,lp(-1,45,2));
        Button kidSeriesButton=button("📺 SÉRIES E DESENHOS XC",this::openKidsSeries);kidSeriesButton.setTag("kid-series");menu.addView(kidSeriesButton,lp(-1,45,2));
        Button kidAllButton=button("♥ TUDO PARA CRIANÇAS",()->{currentKidCategory="all";kidProducer="";kidSearch="";kidsScreen();});kidAllButton.setTag("kid-all");menu.addView(kidAllButton,lp(-1,45,2));
        menu.addView(text("POR PRODUTORA",14,0xffffdf60,true),lp(-1,35,2));
        String[] studios={"TODAS","DREAMWORKS","DISNEY","PIXAR","NICKELODEON","CARTOON","BARBIE","PATRULHA CANINA","PEPPA PIG","GALINHA PINTADINHA","MUNDO BITA","BLUEY","POCOYO","BOB ESPONJA","TURMA DA MÔNICA","MICKEY","MIRACULOUS"};
        for(String producer:studios){final String key=producer.equals("TODAS")?"":normalizeProvider(producer);
            Button studio=button("★ "+producer,()->{kidProducer=key;kidsScreen();});studio.setTag("kid-producer:"+key);
            if(kidProducer.equals(key))studio.setBackground(shape(0xff225569,0xff00d8ff));
            menu.addView(studio,lp(-1,38,1));
        }
        menu.addView(text("CATEGORIAS INFANTIS",14,0xffffdf60,true),lp(-1,38,3));
        for(Cat c:kidsCategories){
            Button b=button("★ "+c.name,()->{currentKidCategory=c.id;kidsScreen();});b.setTag("kid-category:"+c.id);
            b.setTextSize(12);b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);
            if(c.id.equals(currentKidCategory))b.setBackground(shape(0xff955c21,0xffffd155));
            menu.addView(b,lp(-1,47,2));
        }
        LinearLayout main=col();movieHeroView=main;main.setPadding(px(12),0,0,0);
        body.addView(main,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout banner=row();banner.setBackground(shape(0xff25344a,0xffffd257));
        main.addView(banner,lp(-1,160,2));
        LinearLayout bannerText=col();bannerText.setPadding(px(14),px(11),px(4),px(9));
        banner.addView(bannerText,new LinearLayout.LayoutParams(0,-1,2));
        bannerText.addView(text("DESTAQUE PARA AS CRIANÇAS • CONTEÚDO XC",11,0xffc5d8f0,false),lp(-1,25,1));
        Vod featured=null;
        for(Vod m:kidsContent)if(kidMatches(m)){featured=m;break;}
        final Vod selected=featured;
        String featuredTitle=featured==null?"FLOW KIDS":featured.name;
        bannerText.addView(text(featuredTitle,21,Color.WHITE,true),lp(-1,48,1));
        bannerText.addView(text("Filmes e desenhos disponíveis na sua lista",12,0xffc5d8f0,false),lp(-1,28,1));
        Button play=button("▶ ASSISTIR AGORA",()->{
            if(selected!=null)playVod(selected);
            else dialog("Nenhum conteúdo infantil disponível na API XC.");
        });
        play.setBackground(shape(0xffffc94a,0));
        play.setTextColor(0xff1e2c3c);
        bannerText.addView(play,lp(163,43,1));
        FrameLayout bannerArt=new FrameLayout(this);banner.addView(bannerArt,new LinearLayout.LayoutParams(0,-1,2));
        ImageView aquatic=new ImageView(this);aquatic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bannerArt.addView(aquatic,new FrameLayout.LayoutParams(-1,-1));localArt(aquatic,"kids_banner");
        if(featured!=null){
            ImageView featurePoster=new ImageView(this);featurePoster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(px(100),-1,Gravity.RIGHT);
            p.setMargins(px(5),px(5),px(5),px(5));bannerArt.addView(featurePoster,p);
            loadMovieArt(featurePoster,featured.poster);
        }
        main.addView(text("🌈 ESCOLHA SEU DESENHO FAVORITO",15,0xffffdf60,true),lp(-1,34,2));
        LinearLayout kidsSearchLine=row();kidsSearchLine.setGravity(Gravity.CENTER_VERTICAL);
        main.addView(kidsSearchLine,lp(-1,45,1));
        kidsSearchLine.addView(text("FILMES E DESENHOS DISPONÍVEIS",14,0xffdbe4f8,true),new LinearLayout.LayoutParams(0,px(42),1));
        EditText kidsInline=new EditText(this);kidsInline.setTag("kid-search-input");kidsInline.setId(View.generateViewId());kidsInline.setSingleLine(true);kidsInline.setText(kidSearch);
        kidsInline.setTextColor(Color.WHITE);kidsInline.setHintTextColor(0xffbdccda);kidsInline.setTextSize(12);
        kidsInline.setHint("Buscar nome...");kidsInline.setBackground(shape(0xff19314a,CYAN));
        kidsInline.setOnKeyListener((view,key,event)->{if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;if(key==KeyEvent.KEYCODE_DPAD_DOWN&&firstKidCard!=null){firstKidCard.requestFocus();return true;}if(key==KeyEvent.KEYCODE_DPAD_UP){View target=root.findViewWithTag("flow-nav-4");if(target==null)target=root.findViewWithTag("kid-search");if(target!=null&&target.isFocusable()){target.requestFocus();return true;}}return false;});kidsSearchLine.addView(kidsInline,lp(190,38,2));
        kidsSearchLine.addView(button("⌕ BUSCAR",()->{kidSearch=kidsInline.getText().toString().trim();kidsScreen();}),lp(90,40,1));
        kidsSearchLine.addView(button("LIMPAR",()->{kidSearch="";kidsInline.setText("");kidsScreen();}),lp(85,40,1));
        kidsInline.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        kidsInline.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){kidSearch=kidsInline.getText().toString().trim();kidsScreen();return true;}return false;});
        ScrollView contentScroll=new ScrollView(this);
        main.addView(contentScroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout contents=col();contentScroll.addView(contents);
        if(!kidsLoaded&&!kidsError.isEmpty()){
            contents.addView(text(kidsError,15,Color.WHITE,false));
            contents.addView(button("TENTAR NOVAMENTE",()->{kidsError="";kidsScreen();}),lp(-1,48,2));
        }else if(!kidsLoaded){
            contents.addView(text("CARREGANDO FILMES E CATEGORIAS INFANTIS...",17,0xffdbe4f8,true));
            fetchKids();
        }else{
            GridLayout grid=new GridLayout(this);grid.setColumnCount(5);grid.setClipChildren(false);grid.setClipToPadding(false);contents.setClipChildren(false);contents.setClipToPadding(false);contents.addView(grid);
            int count=0;
            int cardWidth=Math.max(px(90),(getResources().getDisplayMetrics().widthPixels-px(273))/5-px(10));
            for(Vod m:kidsContent){
                if(!kidMatches(m))continue;
                LinearLayout tile=col();tile.setId(View.generateViewId());tile.setTag("kid-card:"+m.id);tile.setBackground(shape(0xff253146,0xff344966));
                tile.setFocusable(true);tile.setFocusableInTouchMode(false);
                if(firstKidCard==null)firstKidCard=tile;
                tile.setOnFocusChangeListener((v,focused)->{tile.setBackground(shape(focused?0xff30465c:0xff253146,focused?0xff00e5ff:0xff344966));tile.setForeground(focused?shape(0x00000000,0xff00e5ff):null);tile.setElevation(focused?px(12):0);tile.setScaleX(focused?1.035f:1f);tile.setScaleY(focused?1.035f:1f);if(focused){lastKidsFocusTag="kid-card:"+m.id;scheduleMovieTrailer(m);}else if(movieTrailerTargetId==m.id)clearMovieTrailer();});
                tile.setOnClickListener(v->playVod(m));
                ImageView cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                tile.addView(cover,new LinearLayout.LayoutParams(-1,Math.round(cardWidth*1.38f)));
                if(count<100)loadMovieArt(cover,m.poster);
                String producer=normalizeProvider(m.name);for(Cat studioCat:kidsCategories)if(studioCat.id.equals(m.category)){producer+=" "+normalizeProvider(studioCat.name);break;}
                String studioLabel="";if(producer.contains("DREAMWORKS"))studioLabel="DREAMWORKS";else if(producer.contains("PIXAR"))studioLabel="PIXAR";else if(producer.contains("DISNEY")||producer.contains("MICKEY"))studioLabel="DISNEY";else if(producer.contains("NICK")||producer.contains("BOB ESPONJA"))studioLabel="NICKELODEON";else if(producer.contains("CARTOON"))studioLabel="CARTOON NETWORK";else if(producer.contains("BARBIE"))studioLabel="BARBIE";else if(producer.contains("PEPPA"))studioLabel="PEPPA PIG";else if(producer.contains("PATRULHA"))studioLabel="PATRULHA CANINA";else if(producer.contains("GALINHA PINTADINHA"))studioLabel="GALINHA PINTADINHA";else if(producer.contains("MUNDO BITA"))studioLabel="MUNDO BITA";else if(producer.contains("BLUEY"))studioLabel="BLUEY";else if(producer.contains("POCOYO"))studioLabel="POCOYO";
                if(!studioLabel.isEmpty()){TextView studio=text("★ "+studioLabel,10,0xffffdf60,true);studio.setMaxLines(1);studio.setEllipsize(TextUtils.TruncateAt.END);studio.setPadding(px(5),0,px(4),0);tile.addView(studio,lp(-1,20,0));}
                TextView name=text(m.name,11,Color.WHITE,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(px(5),px(3),px(4),px(1));
                tile.addView(name,lp(-1,42,0));
                GridLayout.LayoutParams p=new GridLayout.LayoutParams();
                p.width=cardWidth;p.height=px(Math.round(cardWidth*1.38f)+70);p.setMargins(px(3),px(3),px(3),px(3));
                grid.addView(tile,p);
                if(++count>=100)break;
            }
            if(firstKidCard!=null){kidsInline.setNextFocusDownId(firstKidCard.getId());firstKidCard.setNextFocusUpId(kidsInline.getId());}
            if(count==0)contents.addView(text(currentKidCategory.startsWith("age:")?"Nenhum título com essa classificação disponível.":"Nenhum filme infantil encontrado nas categorias XC.",15,Color.WHITE,false));
        }
        TextView foot=text("● XC ONLINE     •     ★ KIDS     •     CONTEÚDO DISPONÍVEL PELA API XC     •     IDADES NÃO PRESUMIDAS",11,0xffc0bed6,false);
        foot.setPadding(px(14),px(4),px(4),px(4));page.addView(foot,lp(-1,27,0));
        {
            String restoreTag=lastKidsFocusTag;
            page.post(()->{
                View target=restoreTag.isEmpty()?null:root.findViewWithTag(restoreTag);
                if(target!=null&&target.isFocusable()){
                    target.requestFocus();
                }else{
                    View kidsTab=root.findViewWithTag("flow-nav-4");
                    if(kidsTab!=null&&kidsTab.isFocusable())kidsTab.requestFocus();
                    else if(firstKidCard!=null)firstKidCard.requestFocus();
                }
            });
        }
    }
    private void playVod(Vod item){
        if(!kidsMode)return;
        if(player!=null){player.release();player=null;}
        String extension=item.extension==null||!item.extension.matches("[A-Za-z0-9]{2,5}")?"mp4":item.extension;
        String url=DNS+"/movie/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+item.id+"."+extension;
        player=new ExoPlayer.Builder(this).build();
        video=new PlayerView(this);video.setUseController(true);video.setPlayer(player);
        video.setFocusableInTouchMode(true);
        layer=new FrameLayout(this);layer.setBackgroundColor(Color.BLACK);
        root.addView(layer,new FrameLayout.LayoutParams(-1,-1));layer.addView(video,new FrameLayout.LayoutParams(-1,-1));
        full=true;drawer=false;layer.requestFocus();
        player.addListener(new Player.Listener(){
            @Override public void onPlayerError(PlaybackException error){
                if(kidsMode)dialog("Não foi possível reproduzir: "+error.getErrorCodeName());
            }
        });
        player.setMediaItem(MediaItem.fromUri(url));player.prepare();player.play();
    }
    private final List<Cat> movieCats=new ArrayList<>();
    private final List<Vod> movies=new ArrayList<>();
    private String movieCategory="home", movieQuery="";
    private Vod activeMovie;
    private FrameLayout moviePreview;
    private int movieGeneration;
    private LinearLayout movieHeroView;
    private View movieHeroInfo,movieHeroArt;
    private WebView movieTrailerWeb;
    private Runnable movieTrailerRunnable;
    private int movieTrailerTargetId=0;
    private final Map<String,String> movieTrailerCache=new LinkedHashMap<>();
    private static final String TMDB_TRAILER_KEY="468d8762226c005bdfdd1d8de28607cb";
    private SharedPreferences moviePrefs(){return getSharedPreferences("movies_"+user.hashCode(),MODE_PRIVATE);}
    private void saveMovie(){if(activeMovie!=null&&player!=null)moviePrefs().edit().putLong("pos_"+activeMovie.id,player.getCurrentPosition()).putLong("seen_"+activeMovie.id,System.currentTimeMillis()).apply();}
    private void stopMovie(){clearMovieTrailer();movieHeroView=null;movieHeroInfo=null;movieHeroArt=null;saveMovie();activeMovie=null;movieGeneration++;if(player!=null){player.release();player=null;}video=null;}
    private boolean movieReady=false,movieLoading=false,movieOpenPending=false;
    private boolean startupMoviesDone=false,startupSeriesDone=false,startupHomeShown=false;
    private void finishStartupIfReady(){if(startupHomeShown||!startupMoviesDone||!startupSeriesDone)return;startupHomeShown=true;runOnUiThread(()->{loginStatus.setText("Catálogos preparados. Abrindo Flow IPTV Pro...");tvScreen();});}
    private String movieLoadError="";
    private void preloadMovies() throws Exception {
        JSONArray cs=new JSONArray(request(api("get_vod_categories")));
        List<Cat> cc=new ArrayList<>();List<Vod> mm=new ArrayList<>();Set<Integer> seen=new HashSet<>();
        int failures=0;
        for(int i=0;i<cs.length();i++){
            JSONObject o=cs.optJSONObject(i);if(o==null)continue;
            String id=o.optString("category_id");if(id.isEmpty())continue;
            cc.add(new Cat(id,o.optString("category_name")));
            final int progress=i+1;runOnUiThread(()->loginStatus.setText(deviceLoadingStatus("Carregando filmes: "+progress+"/"+cs.length())));
            try{
                JSONArray ms=new JSONArray(request(api("get_vod_streams")+"&category_id="+Uri.encode(id)));
                for(int j=0;j<ms.length();j++){JSONObject v=ms.optJSONObject(j);if(v!=null&&v.optInt("stream_id")>0&&seen.add(v.optInt("stream_id")))mm.add(new Vod(v.optInt("stream_id"),v.optString("name"),v.optString("category_id",id),v.optString("stream_icon"),v.optString("container_extension","mp4")));}
            }catch(Exception e){failures++;}
        }
        if(mm.isEmpty()&&failures>0)throw new Exception("API VOD indisponível");
        final int failed=failures;Set<String> adultCats=new HashSet<>();for(Cat c:cc)if(adultName(c.name))adultCats.add(c.id);Set<Integer> blocked=new HashSet<>();for(Vod v:mm)if(adultCats.contains(v.category)||adultName(v.name))blocked.add(v.id);
        runOnUiThread(()->{adultMovieIds.clear();adultMovieIds.addAll(blocked);movieCats.clear();movieCats.addAll(cc);movies.clear();movies.addAll(mm);movieReady=true;movieLoading=false;movieLoadError=failed>0?failed+" categorias não carregadas":"";if(movieOpenPending){movieOpenPending=false;movieScreen();}});
    }
    private void openMovies(){
        if((currentSection==3||currentSection==5||currentSection==6||currentSection==7)&&seriesScreen!=null)seriesScreen.stop();
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        playGeneration++;
        currentSection=2;
        if(movieReady){movieOpenPending=false;movieScreen();return;}
        if(movieLoading){movieOpenPending=true;return;}
        movieOpenPending=false;
        dialog("Catálogo de filmes indisponível. "+movieLoadError+" Tente atualizar a lista.");
    }
    private final android.util.LruCache<String,Bitmap> movieArt=new android.util.LruCache<String,Bitmap>(8*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
    private final ExecutorService artExecutor=Executors.newFixedThreadPool(2);
    private void loadMovieArt(ImageView target,String url){
        if(url==null||url.isEmpty())return;
        if(url.startsWith("/t/p/"))url="https://image.tmdb.org"+url;else if(url.startsWith("/")&&!url.matches("/[^/]+\\.(jpg|jpeg|png|webp)"))url=DNS+url;else if(url.startsWith("/"))url="https://image.tmdb.org/t/p/w500"+url;
        url=url.replaceAll("image\\.tmdb\\.org/t/p/w[0-9]+/","image.tmdb.org/t/p/w500/");
        final String key=url;target.setTag(key);Bitmap cached=movieArt.get(key);if(cached!=null){target.setImageBitmap(cached);return;}
        artExecutor.execute(()->{HttpURLConnection c=null;try{java.io.File disk=new java.io.File(getCacheDir(),"poster_"+java.util.UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)));Bitmap stored=BitmapFactory.decodeFile(disk.getAbsolutePath());if(stored!=null){movieArt.put(key,stored);runOnUiThread(()->{if(key.equals(target.getTag()))target.setImageBitmap(stored);});return;}c=(HttpURLConnection)new URL(key).openConnection();c.setConnectTimeout(8000);c.setReadTimeout(12000);try(InputStream in=c.getInputStream()){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.RGB_565;opts.inSampleSize=key.contains("/w500/")?2:1;Bitmap b=BitmapFactory.decodeStream(in,null,opts);if(b!=null){int w=b.getWidth(),h=b.getHeight();float scale=Math.min(1f,600f/Math.max(w,h));Bitmap result=scale<1?Bitmap.createScaledBitmap(b,Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)),true):b;movieArt.put(key,result);try(java.io.FileOutputStream out=new java.io.FileOutputStream(disk)){result.compress(Bitmap.CompressFormat.JPEG,88,out);}catch(Exception ignored){}runOnUiThread(()->{if(key.equals(target.getTag()))target.setImageBitmap(result);});}}}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}});
    }
    private Button movieFavorite(Vod v){
        Button b=button("★ MINHA LISTA",()->{});
        Runnable refresh=()->{boolean fav=moviePrefs().getBoolean("fav_"+v.id,false);b.setText(fav?"★ ADICIONADO AOS FAVORITOS":"☆ MINHA LISTA");b.setTextColor(fav?0xffffd54f:Color.WHITE);b.setBackground(shape(fav?0xff403419:0xff171d28,b.hasFocus()?CYAN:(fav?0xffffd54f:0xff303c4c)));};
        b.setOnFocusChangeListener((w,focus)->refresh.run());b.setOnClickListener(w->{moviePrefs().edit().putBoolean("fav_"+v.id,!moviePrefs().getBoolean("fav_"+v.id,false)).apply();refresh.run();});refresh.run();return b;
    }
    private void clearMovieTrailer(){if(movieTrailerRunnable!=null)handler.removeCallbacks(movieTrailerRunnable);movieTrailerRunnable=null;movieTrailerTargetId=0;if(movieTrailerWeb!=null){try{movieTrailerWeb.stopLoading();movieTrailerWeb.loadUrl("about:blank");movieTrailerWeb.destroy();}catch(Exception ignored){}movieTrailerWeb=null;}if(root!=null){View overlay=root.findViewWithTag("movie-trailer-overlay");if(overlay!=null&&overlay.getParent() instanceof ViewGroup)((ViewGroup)overlay.getParent()).removeView(overlay);}if(movieHeroInfo!=null)movieHeroInfo.setVisibility(View.VISIBLE);if(movieHeroArt!=null)movieHeroArt.setVisibility(View.VISIBLE);}
    private String trailerFromVideos(JSONArray list){String fallback="";if(list!=null)for(int i=0;i<list.length();i++){JSONObject x=list.optJSONObject(i);if(x==null||!"YouTube".equalsIgnoreCase(x.optString("site")))continue;String key=x.optString("key");if(key.isEmpty())continue;String type=x.optString("type");if("Trailer".equalsIgnoreCase(type)&&x.optBoolean("official",false))return key;if("Trailer".equalsIgnoreCase(type)&&fallback.isEmpty())fallback=key;if(("Teaser".equalsIgnoreCase(type)||"Clip".equalsIgnoreCase(type))&&fallback.isEmpty())fallback=key;}return fallback;}
    private String findMovieTrailer(String title){try{String q=title.replaceAll("(?i)\\bS[0-9]{1,2}E[0-9]{1,2}\\b"," ").replaceAll("(?i)\\b(1080p|720p|4k|bluray|web-dl|hdtv|x264|x265)\\b"," ").replaceAll("[._]+"," ").trim();if(q.isEmpty())return "";for(String kind:new String[]{"movie","tv"}){String search=request("https://api.themoviedb.org/3/search/"+kind+"?api_key="+TMDB_TRAILER_KEY+"&language=pt-BR&include_adult=false&query="+Uri.encode(q));JSONArray results=new JSONObject(search).optJSONArray("results");if(results==null)continue;for(int i=0;i<Math.min(results.length(),5);i++){JSONObject item=results.optJSONObject(i);if(item==null)continue;int id=item.optInt("id");if(id<=0)continue;String base="https://api.themoviedb.org/3/"+kind+"/"+id+"/videos?api_key="+TMDB_TRAILER_KEY;String key=trailerFromVideos(new JSONObject(request(base+"&language=pt-BR")).optJSONArray("results"));if(key.isEmpty())key=trailerFromVideos(new JSONObject(request(base+"&language=en-US")).optJSONArray("results"));if(!key.isEmpty())return key;}}return "";}catch(Exception ignored){return "";}}
    private void scheduleMovieTrailer(Vod v){clearMovieTrailer();if(v==null||adultMovie(v)||(movieHeroView==null&&!kidsMode))return;movieTrailerTargetId=v.id;final int target=v.id;movieTrailerRunnable=()->{String cached=movieTrailerCache.get(v.name);if(cached!=null){if(!cached.equals("-"))showMovieTrailer(target,cached);return;}artExecutor.execute(()->{String key=findMovieTrailer(v.name);movieTrailerCache.put(v.name,key.isEmpty()?"-":key);runOnUiThread(()->{if(movieTrailerTargetId==target&&(kidsMode||movieHeroView!=null&&movieHeroView.isAttachedToWindow())&&!key.isEmpty())showMovieTrailer(target,key);});});};handler.postDelayed(movieTrailerRunnable,1800);}
    private void showMovieTrailer(int id,String key){if(key==null||key.isEmpty()||movieTrailerTargetId!=id||(movieHeroView==null&&!kidsMode))return;if(movieTrailerWeb!=null){try{ViewParent parent=movieTrailerWeb.getParent();if(parent instanceof ViewGroup)((ViewGroup)parent).removeView(movieTrailerWeb);movieTrailerWeb.stopLoading();movieTrailerWeb.loadUrl("about:blank");movieTrailerWeb.destroy();}catch(Exception ignored){}movieTrailerWeb=null;}FrameLayout overlay=new FrameLayout(this);overlay.setTag("movie-trailer-overlay");FrameLayout.LayoutParams fullParams=new FrameLayout.LayoutParams(-1,-1);fullParams.leftMargin=px(230);fullParams.topMargin=px(58);overlay.setFocusable(false);overlay.setFocusableInTouchMode(false);overlay.setClickable(false);overlay.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);root.addView(overlay,fullParams);WebView web=new WebView(this);movieTrailerWeb=web;web.setFocusable(false);web.setFocusableInTouchMode(false);web.setClickable(false);web.setBackgroundColor(Color.TRANSPARENT);web.setLayerType(View.LAYER_TYPE_HARDWARE,null);WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setMediaPlaybackRequiresUserGesture(false);settings.setDomStorageEnabled(true);web.setWebChromeClient(new WebChromeClient());int playerWidth=(int)(getResources().getDisplayMetrics().widthPixels*0.72f)-px(230);int playerHeight=(int)(playerWidth*9f/16f);playerHeight=Math.min(playerHeight,(int)(getResources().getDisplayMetrics().heightPixels*0.68f));FrameLayout.LayoutParams videoParams=new FrameLayout.LayoutParams(-1,playerHeight,Gravity.TOP|Gravity.CENTER_HORIZONTAL);videoParams.leftMargin=px(10);videoParams.rightMargin=px(10);overlay.addView(web,videoParams);String html="<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1\"><style>html,body{margin:0;padding:0;width:100%;height:100%;background:transparent;overflow:hidden}iframe{width:100%;height:100%;border:0;display:block}</style></head><body><iframe src=\"https://www.youtube-nocookie.com/embed/"+key+"?autoplay=1&mute=0&controls=1&playsinline=1&rel=0\" allow=\"autoplay; encrypted-media; picture-in-picture\" allowfullscreen></iframe></body></html>";web.loadDataWithBaseURL("https://www.youtube-nocookie.com",html,"text/html","UTF-8",null);overlay.bringToFront();}
    private void movieHero(LinearLayout content,Vod v){
        clearMovieTrailer();LinearLayout hero=row();movieHeroView=hero;hero.setPadding(px(12),px(8),px(8),px(8));hero.setBackground(shape(0xff171f2c,0xff344254));content.addView(hero,lp(-1,155,4));
        LinearLayout info=col();movieHeroInfo=info;hero.addView(info,new LinearLayout.LayoutParams(0,-1,3));info.addView(text("DESTAQUE  •  FLOW IPTV",11,CYAN,true));info.addView(text(v.name,23,Color.WHITE,true));TextView desc=text("Carregando informações...",12,0xffc3cbd5,false);desc.setMaxLines(3);info.addView(desc,new LinearLayout.LayoutParams(-1,0,1));LinearLayout actions=row();info.addView(actions);actions.addView(button("▶ ASSISTIR AGORA",()->movieDetails(v)),lp(145,36,2));actions.addView(movieFavorite(v),lp(175,36,2));
        ImageView art=new ImageView(this);movieHeroArt=art;art.setScaleType(ImageView.ScaleType.CENTER_CROP);hero.addView(art,new LinearLayout.LayoutParams(0,-1,2));loadMovieArt(art,v.poster);
        executor.execute(()->{try{JSONObject o=new JSONObject(request(api("get_vod_info")+"&vod_id="+v.id)).optJSONObject("info");if(o==null)return;JSONArray backs=o.optJSONArray("backdrop_path");String backdrop=backs==null?o.optString("backdrop_path",""):backs.optString(0,"");String synopsis=o.optString("plot",o.optString("description",""));String meta=o.optString("genre")+"  •  "+o.optString("duration")+"  •  ★ "+o.optString("rating");runOnUiThread(()->{if(hero.isAttachedToWindow()){desc.setText(meta+"\n"+synopsis);if(!backdrop.isEmpty()&&!backdrop.equals("null"))loadMovieArt(art,backdrop);}});}catch(Exception ignored){}});
    }
    private void movieShelf(LinearLayout content,String label,List<Vod> items,int limit){
        if(!label.isEmpty())content.addView(text(label,15,Color.WHITE,true),lp(-1,30,4));GridLayout grid=new GridLayout(this);grid.setColumnCount(6);content.addView(grid);int count=0;int width=Math.max(px(70),(getResources().getDisplayMetrics().widthPixels-px(240))/6-px(8));
        for(Vod v:items){                LinearLayout card=col();card.setFocusable(true);card.setId(View.generateViewId());if(firstMovieCard==null)firstMovieCard=card;card.setBackground(shape(0xff171717,0));card.setPadding(px(3),px(3),px(3),px(3));card.setOnFocusChangeListener((w,b)->{w.setForeground(b?shape(0x00000000,0xff00e5ff):null);w.setElevation(b?px(12):0);w.setScaleX(b?1.035f:1f);w.setScaleY(b?1.035f:1f);if(b){lastMovieFocusedId=v.id;Integer index=movieIndexById.get(v.id);if(index!=null){moviePageOffset=Math.max(0,index-12);}scheduleMovieTrailer(v);}else if(movieTrailerTargetId==v.id)clearMovieTrailer();});ImageView art=new ImageView(this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);card.addView(art,new LinearLayout.LayoutParams(-1,Math.round(width*1.45f)));loadMovieArt(art,v.poster);TextView title=text((moviePrefs().getBoolean("fav_"+v.id,false)?"★ ":"")+v.name,12,Color.WHITE,true);title.setTextColor(moviePrefs().getBoolean("fav_"+v.id,false)?0xffffd54f:Color.WHITE);title.setMaxLines(2);card.addView(title,lp(-1,42,1));card.setTag(v.id);if(restoreMovieFocus&&lastMovieFocusedId==v.id){restoreMovieFocus=false;card.post(card::requestFocus);}
            card.setOnClickListener(w->{lastMovieFocusedId=v.id;movieDetails(v);});card.setOnLongClickListener(w->{boolean fav=!moviePrefs().getBoolean("fav_"+v.id,false);moviePrefs().edit().putBoolean("fav_"+v.id,fav).apply();title.setText((fav?"★ ":"")+v.name);title.setTextColor(fav?0xffffd54f:Color.WHITE);return true;});GridLayout.LayoutParams p=new GridLayout.LayoutParams();p.width=width;p.height=-2;p.setMargins(px(3),px(3),px(3),px(3));grid.addView(card,p);if(++count>=limit)break;}
        if(count==0)content.addView(text("Nenhum filme encontrado",14,Color.WHITE,false));
    }
    private Runnable movieRender; private LinearLayout movieMenu;
    private View firstMovieCard,firstKidCard;
    private final Map<Integer,Integer> movieIndexById=new HashMap<>();
    private boolean adultUnlocked=false;
    private boolean adultName(String name){return normalizeProvider(name).matches(".*(ADULTO|ADULT|XXX|18\\+|EROTIC|PORN).*");}
    private final Set<Integer> adultMovieIds=new HashSet<>(); private boolean adultMovie(Vod v){return adultMovieIds.contains(v.id); }
    private boolean adultCategory(String id){
        for(Cat c:cats)if(c.id.equals(id)){String n=normalizeProvider(c.name);return n.matches(".*(ADULTO|ADULT|XXX|18\\+|EROTIC|PORN).*");}return false;
    }
    private boolean adultChannel(Ch ch){return adultCategory(ch.category)||normalizeProvider(ch.name).matches(".*(XXX|ADULTO|ADULT|18\\+|PORN).*");}
    private void parental(Runnable allowed){
        if(adultUnlocked){allowed.run();return;}
        SharedPreferences prefs=getSharedPreferences("parental",MODE_PRIVATE);String saved=prefs.getString("pin","");
        android.app.Dialog d=new android.app.Dialog(this);LinearLayout panel=col();panel.setPadding(px(22),px(18),px(22),px(18));panel.setBackground(shape(0xff252b35,0xff526070));
        TextView title=text("Controle Parental",22,Color.WHITE,true);title.setGravity(Gravity.CENTER);panel.addView(title,lp(-1,45,2));
        panel.addView(text(saved.isEmpty()?"Crie uma senha de 4 dígitos para proteger os canais adultos.":"Digite a senha para desbloquear os canais adultos.",15,0xffcbd1da,false),lp(-1,65,2));
        EditText pin=new EditText(this);pin.setTextColor(Color.WHITE);pin.setGravity(Gravity.CENTER);pin.setTextSize(26);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);pin.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});panel.addView(pin,lp(-1,60,5));
        TextView error=text("",13,0xffff7777,false);panel.addView(error,lp(-1,25,1));LinearLayout actions=row();panel.addView(actions);actions.addView(button("Cancelar",d::dismiss),new LinearLayout.LayoutParams(0,px(48),1));actions.addView(button("Confirmar",()->{String value=pin.getText().toString();if(!value.matches("[0-9]{4}")){error.setText("Informe quatro dígitos");return;}if(!saved.isEmpty()&&!saved.equals(value)){error.setText("Senha incorreta");return;}if(saved.isEmpty())prefs.edit().putString("pin",value).apply();adultUnlocked=true;d.dismiss();allowed.run();}),new LinearLayout.LayoutParams(0,px(48),1));d.setContentView(panel);d.show();d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);d.getWindow().setLayout(px(440),-2);View confirm=actions.getChildAt(1);pin.setId(View.generateViewId());confirm.setId(View.generateViewId());pin.setNextFocusDownId(confirm.getId());confirm.setNextFocusUpId(pin.getId());pin.setOnKeyListener((view,key,event)->{if(key==KeyEvent.KEYCODE_DPAD_DOWN&&event.getAction()==KeyEvent.ACTION_DOWN){confirm.requestFocus();return true;}return false;});pin.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence t,int st,int count,int after){}public void onTextChanged(CharSequence t,int st,int before,int count){if(t.length()==4)confirm.requestFocus();}public void afterTextChanged(android.text.Editable e){}});
    }
    private void resumeMovie(Vod v,long pos,int gen){
        android.app.Dialog d=new android.app.Dialog(this);LinearLayout panel=col();panel.setPadding(px(20),px(14),px(20),px(18));panel.setBackground(shape(0xff191e30,0xff46566e));
        TextView heading=text("Continuar assistindo?",22,Color.WHITE,true);heading.setGravity(Gravity.CENTER);panel.addView(heading,lp(-1,45,2));
        TextView where=text("Começar a partir de: "+String.format(Locale.ROOT,"%02d:%02d",pos/60000,(pos/1000)%60),17,Color.WHITE,false);where.setGravity(Gravity.CENTER);panel.addView(where,lp(-1,40,2));
        TextView countdown=text("5",32,0xffffb43b,true);countdown.setGravity(Gravity.CENTER);panel.addView(countdown,lp(-1,60,2));LinearLayout actions=row();panel.addView(actions);
        actions.addView(button("Começar do início",()->{d.dismiss();startMovie(v,0);}),new LinearLayout.LayoutParams(0,px(50),1));Button resume=button("Continuar",()->{d.dismiss();startMovie(v,pos);});actions.addView(resume,new LinearLayout.LayoutParams(0,px(50),1));d.setContentView(panel);d.show();d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);d.getWindow().setLayout(px(420),-2);resume.requestFocus();
        for(int i=1;i<=5;i++){final int left=5-i;handler.postDelayed(()->{if(!d.isShowing()||gen!=movieGeneration)return;if(left==0){d.dismiss();startMovie(v,pos);}else countdown.setText(String.valueOf(left));},i*1000L);}
    }
    private void movieScreen(){
        restoreMovieFocus=lastMovieFocusedId!=0;
        if((currentSection==3||currentSection==5||currentSection==6||currentSection==7)&&seriesScreen!=null)seriesScreen.stop();
        stopMovie();currentSection=2;full=false;root.removeAllViews();
        LinearLayout page=col();page.setBackgroundColor(0xff0d131e);root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        page.addView(FlowHeader.create(this,2,new FlowHeader.Navigator(){
            @Override public void go(int tab){navigateFlowTab(tab);}
            @Override public void youtube(){openTizenTube();}
        }),lp(-1,58,0));
        LinearLayout body=row();page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        ScrollView side=new ScrollView(this);body.addView(side,lp(220,-1,3));LinearLayout menu=col();movieMenu=menu;menu.setPadding(px(5),px(6),px(5),px(6));menu.setBackground(shape(0xff151e2b,0xff344254));side.addView(menu);
        ScrollView scroll=new ScrollView(this);body.addView(scroll,new LinearLayout.LayoutParams(0,-1,1));LinearLayout content=col();scroll.addView(content);
        final int[] offset={moviePageOffset}; Runnable render=()->{
            content.removeAllViews();firstMovieCard=null;scroll.scrollTo(0,0);
            List<Vod> selected=new ArrayList<>(),recent=new ArrayList<>(),launch=new ArrayList<>();Map<String,?> savedMovies=moviePrefs().getAll();String queryLower=movieQuery.toLowerCase(Locale.ROOT);
            Set<String> launchIds=new HashSet<>();for(Cat c:movieCats)if(normalizeProvider(c.name).contains("LANCAMENTO"))launchIds.add(c.id);
            for(Vod v:movies){if(adultMovie(v)&&!adultUnlocked)continue;if((savedMovies.get("pos_"+v.id) instanceof Long && (Long)savedMovies.get("pos_"+v.id)>=10000))recent.add(v);if(launchIds.contains(v.category))launch.add(v);
                if((movieCategory.equals("home")||movieCategory.equals("all")||movieCategory.equals(v.category)||movieCategory.equals("fav")&&Boolean.TRUE.equals(savedMovies.get("fav_"+v.id))||movieCategory.equals("resume")&&(savedMovies.get("pos_"+v.id) instanceof Long && (Long)savedMovies.get("pos_"+v.id)>=10000))&&v.name.toLowerCase(Locale.ROOT).contains(queryLower))selected.add(v);}
            recent.sort((x,y)->Long.compare(moviePrefs().getLong("seen_"+y.id,0),moviePrefs().getLong("seen_"+x.id,0)));
            movieIndexById.clear();
            for(int i=0;i<selected.size();i++)movieIndexById.put(selected.get(i).id,i);
            if(restoreMovieFocus&&!movieCategory.equals("home")){
                int restoreIndex=-1;
                for(int i=0;i<selected.size();i++)if(selected.get(i).id==lastMovieFocusedId){restoreIndex=i;break;}
                if(restoreIndex>=0){offset[0]=Math.max(0,restoreIndex-12);moviePageOffset=offset[0];}
                else restoreMovieFocus=false;
            }
            if(movieCategory.equals("home")&&movieQuery.isEmpty()){
                if(!recent.isEmpty())movieHero(content,recent.get(0));else if(!launch.isEmpty())movieHero(content,launch.get(0));else if(!selected.isEmpty())movieHero(content,selected.get(0));
                movieShelf(content,"LANÇAMENTOS RECENTES",launch,6);
                List<Vod> random=new ArrayList<>();for(Vod v:movies)if(!adultMovie(v)||adultUnlocked)random.add(v);Collections.shuffle(random);movieShelf(content,"RECOMENDADOS PARA VOCÊ",random,6);
                if(!recent.isEmpty())movieShelf(content,"CONTINUAR ASSISTINDO",recent,6);
            }else{if(!selected.isEmpty())movieHero(content,selected.get(0));
                LinearLayout movieSearchRow=row();movieSearchRow.setGravity(Gravity.CENTER_VERTICAL);
                content.addView(movieSearchRow,lp(-1,46,2));
                TextView heading=text("FILMES DISPONÍVEIS",15,Color.WHITE,true);
                movieSearchRow.addView(heading,new LinearLayout.LayoutParams(0,px(44),1));
                EditText localMovieSearch=new EditText(this);localMovieSearch.setSingleLine(true);
                localMovieSearch.setText(movieQuery);localMovieSearch.setTextSize(12);
                localMovieSearch.setTextColor(Color.WHITE);localMovieSearch.setHintTextColor(0xffb7c9d7);
                localMovieSearch.setHint("Pesquisar filmes nesta categoria...");
                localMovieSearch.setBackground(shape(0xff192b42,CYAN));
                localMovieSearch.setPadding(px(8),0,px(8),0);
                localMovieSearch.setId(View.generateViewId());localMovieSearch.setOnKeyListener((view,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&key==KeyEvent.KEYCODE_DPAD_DOWN&&firstMovieCard!=null){firstMovieCard.requestFocus();return true;}return false;});movieSearchRow.addView(localMovieSearch,lp(225,38,2));
                Runnable applyMovieSearch=()->{movieQuery=localMovieSearch.getText().toString().trim();
                    offset[0]=0;moviePageOffset=0;lastMovieFocusedId=0;movieRender.run();
                    if(firstMovieCard!=null)firstMovieCard.post(firstMovieCard::requestFocus);
                };
                localMovieSearch.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
                localMovieSearch.setOnEditorActionListener((v,action,event)->{
                    if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){applyMovieSearch.run();return true;}return false;});
                movieSearchRow.addView(button("⌕ BUSCAR",applyMovieSearch),lp(94,41,1));
                int start=Math.min(offset[0],Math.max(0,selected.size()-1));int end=Math.min(start+24,selected.size());final int[] loaded={end};
                if(start<end)movieShelf(content,"",selected.subList(start,end),end-start);
                scroll.setOnScrollChangeListener((View view,int sx,int sy,int oldX,int oldY)->{if(loaded[0]>=selected.size())return;View child=scroll.getChildAt(0);if(child!=null&&sy+scroll.getHeight()>=child.getHeight()-px(260)){int from=loaded[0],to=Math.min(from+24,selected.size());loaded[0]=to;movieShelf(content,"",selected.subList(from,to),to-from);}});
                }
        };
        movieRender=render;menu.addView(button("⌕ BUSCAR",()->{EditText input=new EditText(this);input.setText(movieQuery);new AlertDialog.Builder(this).setTitle("Buscar filmes").setView(input).setPositiveButton("BUSCAR",(d,w)->{movieQuery=input.getText().toString();offset[0]=0;moviePageOffset=0;lastMovieFocusedId=0;render.run();}).setNegativeButton("Cancelar",null).show();}),lp(-1,45,2));
        String[] keys={"home","fav","resume","all"},labels={"⌂ INÍCIO","★ FAVORITOS","▶ CONTINUAR","TODOS OS FILMES"};
        for(int i=0;i<keys.length;i++){
            final String key=keys[i];
            Button item=button(labels[i],()->{
                View origin=getCurrentFocus();movieCategory=key;movieQuery="";offset[0]=0;moviePageOffset=0;lastMovieFocusedId=0;render.run();
                if(origin!=null)origin.post(()->{if(origin.isAttachedToWindow())origin.requestFocus();});
            });
            item.setTag("movie-menu:"+key);menu.addView(item,lp(-1,45,2));
        }
        for(Cat c:movieCats){
            Button categoryButton=button(c.name,()->{
                Runnable select=()->{
                    View origin=getCurrentFocus();movieCategory=c.id;movieQuery="";render.run();
                    if(origin!=null)origin.post(()->{if(origin.isAttachedToWindow())origin.requestFocus();});
                };
                if(adultName(c.name))parental(select);else select.run();
            });
            categoryButton.setTag("movie-category:"+c.id);menu.addView(categoryButton,lp(-1,45,2));
        }
        page.addView(text("● XC ONLINE  •  Segure OK para favoritar",12,0xff74dea9,true),lp(-1,30,2));render.run();
    }
    private void movieDetails(Vod v){
        if(adultMovie(v)&&!adultUnlocked){parental(()->movieDetails(v));return;}
        stopMovie();activeMovie=v;root.removeAllViews();LinearLayout page=col();page.setBackgroundColor(Color.BLACK);root.addView(page,new FrameLayout.LayoutParams(-1,-1));page.addView(button("← FILMES",this::movieScreen),lp(150,48,2));LinearLayout body=row();page.addView(body,new LinearLayout.LayoutParams(-1,0,1));LinearLayout info=col();info.setPadding(px(16),px(8),px(12),px(12));body.addView(info,new LinearLayout.LayoutParams(0,-1,1));info.addView(text(v.name,28,Color.WHITE,true),lp(-1,65,4));ImageView cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.FIT_CENTER);info.addView(cover,lp(150,145,4));loadMovieArt(cover,v.poster);TextView plot=text("Carregando informações...",16,Color.WHITE,false);ScrollView sc=new ScrollView(this);sc.addView(plot);info.addView(sc,new LinearLayout.LayoutParams(-1,0,1));info.addView(button("▶ ASSISTIR",this::movieFull),lp(-1,50,4));info.addView(movieFavorite(v),lp(-1,50,4));moviePreview=new FrameLayout(this);moviePreview.setPadding(px(4),px(4),px(4),px(4));moviePreview.setBackground(shape(0xff101a28,CYAN));LinearLayout.LayoutParams previewParams=new LinearLayout.LayoutParams(0,px(250),1);previewParams.gravity=Gravity.CENTER_VERTICAL;previewParams.setMargins(px(8),0,px(12),0);body.addView(moviePreview,previewParams);moviePreview.setFocusable(true);moviePreview.setOnClickListener(w->movieFull());
        int gen=movieGeneration;executor.execute(()->{try{JSONObject data=new JSONObject(request(api("get_vod_info")+"&vod_id="+v.id));JSONObject o=data.optJSONObject("info");String desc=o==null?"Sinopse indisponível":o.optString("plot",o.optString("description","Sinopse indisponível"));runOnUiThread(()->{if(gen==movieGeneration){if(o!=null){String date=o.optString("releasedate",o.optString("release_date",o.optString("year","")));plot.setText("Ano / lançamento: "+date+"\nDiretor: "+o.optString("director","Não informado")+"\nElenco: "+o.optString("cast",o.optString("actors","Não informado"))+"\nGênero: "+o.optString("genre","")+"  •  ★ "+o.optString("rating","")+"  •  "+o.optString("duration","")+"\n\n"+desc);String poster=o.optString("movie_image","");if(poster.isEmpty()||poster.equals("null"))poster=o.optString("cover_big","");if(poster.isEmpty()||poster.equals("null"))poster=v.poster;if(!poster.isEmpty())loadMovieArt(cover,poster);JSONArray backs=o.optJSONArray("backdrop_path");String back=backs==null?o.optString("backdrop_path",""):backs.optString(0,"");if(!back.isEmpty()&&!back.equals("null"))loadMovieArt(cover,back);}else plot.setText(desc);}});}catch(Exception e){runOnUiThread(()->{if(gen==movieGeneration)plot.setText("Sinopse indisponível");});}});
        long pos=moviePrefs().getLong("pos_"+v.id,0);if(pos<10000){startMovie(v,0);return;}resumeMovie(v,pos,gen);
    }
    private void startMovie(Vod v,long pos){if(activeMovie!=v)return;player=new ExoPlayer.Builder(this).build();video=new PlayerView(this);video.setUseController(false);video.setPlayer(player);moviePreview.addView(video,new FrameLayout.LayoutParams(-1,-1));video.setFocusable(false);String ext=v.extension.matches("[A-Za-z0-9]{2,5}")?v.extension:"mp4";player.setMediaItem(MediaItem.fromUri(DNS+"/movie/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+v.id+"."+ext));player.seekTo(pos);player.prepare();player.play();}
    private void movieFull(){if(video==null||player==null)return;if(video.getParent()!=null)((ViewGroup)video.getParent()).removeView(video);layer=new FrameLayout(this);layer.setBackgroundColor(Color.BLACK);root.addView(layer,new FrameLayout.LayoutParams(-1,-1));layer.addView(video,new FrameLayout.LayoutParams(-1,-1));video.setUseController(true);video.setFocusable(true);video.requestFocus();full=true;}
    private void movieBack(){if(full){saveMovie();if(video!=null&&video.getParent()!=null)((ViewGroup)video.getParent()).removeView(video);root.removeView(layer);full=false;video.setUseController(false);moviePreview.addView(video,new FrameLayout.LayoutParams(-1,-1));moviePreview.requestFocus();}else if(activeMovie!=null)movieScreen();else{stopMovie();tvScreen();}}
    private void navigateFlowTab(int section){
        switch(section){
            case 0:tvScreen();break;
            case 1:openGames();break;
            case 2:openMovies();break;
            case 3:openSeries();break;
            case 4:kidsScreen();break;
            case 5:openAnime();break;
            case 6:openDorama();break;
            default:break;
        }
    }
    private static final String TIZEN_APK_URL="https://famys.praiatdboa.click/download.php?file=cobalt-arm.apk";
    private static final String TIZEN_APK_NAME="Flow-TizenTube-Cobalt.apk";
    private DownloadManager tizenDownloadManager;
    private long tizenDownloadId=-1;
    private ProgressDialog tizenDownloadDialog;
    private Runnable tizenDownloadPoll;
    private boolean waitingTizenInstallPermission=false;

    private void openTizenTube(){
        String installedPackage=getSharedPreferences("flow_tizen",MODE_PRIVATE)
            .getString("package_name","io.gh.reisxd.tizentube.cobalt");
        Intent launch=getPackageManager().getLaunchIntentForPackage(installedPackage);
        if(launch!=null){
            try{startActivity(launch);return;}
            catch(Exception error){dialog("Não foi possível abrir o TizenTube: "+error.getMessage());return;}
        }
        new AlertDialog.Builder(this).setTitle("YouTube • TizenTube")
            .setMessage("O TizenTube ainda não está instalado. Deseja baixar o APK diretamente pelo Flow? O download terá uma barra de progresso e, ao terminar, o Android exibirá a confirmação de instalação.")
            .setPositiveButton("BAIXAR E INSTALAR",(d,w)->downloadTizenTube())
            .setNegativeButton("CANCELAR",null).show();
    }

    private void downloadTizenTube(){
        try{
            tizenDownloadManager=(DownloadManager)getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request request=new DownloadManager.Request(Uri.parse(TIZEN_APK_URL));
            request.setTitle("TizenTube Cobalt");
            request.setDescription("Baixando instalador para o Flow IPTV Pro");
            request.setMimeType("application/vnd.android.package-archive");
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(true);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE);
            request.setDestinationInExternalFilesDir(this,Environment.DIRECTORY_DOWNLOADS,TIZEN_APK_NAME);
            tizenDownloadId=tizenDownloadManager.enqueue(request);
            getSharedPreferences("flow_tizen",MODE_PRIVATE).edit().putLong("download_id",tizenDownloadId).apply();
            tizenDownloadDialog=new ProgressDialog(this);
            tizenDownloadDialog.setTitle("Baixando TizenTube");
            tizenDownloadDialog.setMessage("Conectando ao servidor...");
            tizenDownloadDialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
            tizenDownloadDialog.setIndeterminate(false);
            tizenDownloadDialog.setMax(100);
            tizenDownloadDialog.setProgress(0);
            tizenDownloadDialog.setCancelable(false);
            tizenDownloadDialog.setButton(ProgressDialog.BUTTON_NEGATIVE,"Cancelar",(d,w)->{
                if(tizenDownloadManager!=null&&tizenDownloadId!=-1)tizenDownloadManager.remove(tizenDownloadId);
                if(tizenDownloadPoll!=null)handler.removeCallbacks(tizenDownloadPoll);
                tizenDownloadId=-1;
            });
            tizenDownloadDialog.show();
            tizenDownloadPoll=()->pollTizenDownload();
            handler.post(tizenDownloadPoll);
        }catch(Exception error){dialog("Não foi possível iniciar o download: "+error.getMessage());}
    }

    private void pollTizenDownload(){
        if(tizenDownloadManager==null||tizenDownloadId<0)return;
        DownloadManager.Query query=new DownloadManager.Query().setFilterById(tizenDownloadId);
        try(Cursor cursor=tizenDownloadManager.query(query)){
            if(cursor==null||!cursor.moveToFirst()){finishTizenDownloadError("O download não foi encontrado.");return;}
            int status=cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long total=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            long done=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            if(total>0&&tizenDownloadDialog!=null){
                int percent=(int)Math.min(100,(done*100L)/total);
                tizenDownloadDialog.setProgress(percent);
                tizenDownloadDialog.setMessage("Baixando TizenTube... "+(done/1024)+" KB de "+(total/1024)+" KB");
            }
            if(status==DownloadManager.STATUS_SUCCESSFUL){
                if(tizenDownloadDialog!=null)tizenDownloadDialog.dismiss();
                tizenDownloadId=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                requestTizenInstallPermissionAndInstall();
            }else if(status==DownloadManager.STATUS_FAILED){
                int reason=cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
                finishTizenDownloadError("Falha no download (código "+reason+"). Verifique sua conexão e tente novamente.");
            }else handler.postDelayed(tizenDownloadPoll,500);
        }catch(Exception error){finishTizenDownloadError("Erro ao acompanhar o download: "+error.getMessage());}
    }

    private void finishTizenDownloadError(String message){
        if(tizenDownloadDialog!=null&&tizenDownloadDialog.isShowing())tizenDownloadDialog.dismiss();
        if(tizenDownloadPoll!=null)handler.removeCallbacks(tizenDownloadPoll);
        dialog(message);
    }

    private void requestTizenInstallPermissionAndInstall(){
        if(android.os.Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
            waitingTizenInstallPermission=true;
            new AlertDialog.Builder(this).setTitle("Permitir instalação")
                .setMessage("O Android precisa permitir que o Flow instale este APK. Na próxima tela, ative 'Permitir desta fonte' e volte ao Flow.")
                .setPositiveButton("ABRIR CONFIGURAÇÃO",(d,w)->{
                    try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:"+getPackageName())));}
                    catch(Exception error){dialog("Abra as configurações de instalação de apps desconhecidos e permita o Flow.");}
                }).setNegativeButton("DEPOIS",null).show();
            return;
        }
        installDownloadedTizenTube();
    }

    @Override protected void onResume(){
        super.onResume();
        if(waitingTizenInstallPermission&&android.os.Build.VERSION.SDK_INT>=26
            &&getPackageManager().canRequestPackageInstalls()){
            waitingTizenInstallPermission=false;
            handler.postDelayed(this::installDownloadedTizenTube,350);
        }
    }

    private void installDownloadedTizenTube(){
        try{
            long id=tizenDownloadId;
            if(id<0)id=getSharedPreferences("flow_tizen",MODE_PRIVATE).getLong("download_id",-1);
            if(id<0)throw new Exception("Não encontrei o APK baixado. Faça o download novamente.");
            Uri apkUri=tizenDownloadManager!=null?tizenDownloadManager.getUriForDownloadedFile(id):null;
            if(apkUri==null){
                DownloadManager dm=(DownloadManager)getSystemService(Context.DOWNLOAD_SERVICE);
                apkUri=dm.getUriForDownloadedFile(id);
            }
            if(apkUri==null)throw new Exception("O arquivo APK não está disponível.");
            File apkFile=new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),TIZEN_APK_NAME);
            if(apkFile.exists()){
                PackageInfo archive=getPackageManager().getPackageArchiveInfo(apkFile.getAbsolutePath(),0);
                if(archive!=null&&archive.packageName!=null&&!archive.packageName.isEmpty()){
                    getSharedPreferences("flow_tizen",MODE_PRIVATE).edit()
                        .putString("package_name",archive.packageName).apply();
                }
            }
            Intent install=new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(apkUri,"application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(install);
        }catch(Exception error){dialog("Não foi possível abrir o instalador do Android: "+error.getMessage());}
    }
    private void openSeries(){enterSeriesMode(3);}
    private void openAnime(){enterSeriesMode(5);}
    private void openDorama(){enterSeriesMode(6);}
    private void enterSeriesMode(int section){
        if(currentSection==2)stopMovie();
        if(player!=null){player.release();player=null;}
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        full=false;drawer=false;kidsMode=false;currentSection=section;
        if(seriesScreen==null)seriesScreen=createSeriesScreen();
        seriesScreen.showMode(section==5?"anime":section==6?"dorama":"series");
    }
    private SeriesScreen createSeriesScreen(){
        return new SeriesScreen(this,root,executor,new SeriesScreen.Host(){
            @Override public String api(String action){return MainActivity.this.api(action);}
            @Override public String get(String url)throws Exception{return request(url);}
            @Override public void image(ImageView view,String url){loadMovieArt(view,url);}
            @Override public void openTizenTube(){MainActivity.this.openTizenTube();}
            @Override public void navigate(int tab){
                if(tab==0)tvScreen();else if(tab==1)openGames();else if(tab==2)openMovies();else if(tab==3)openSeries();else if(tab==4)kidsScreen();else if(tab==5)openAnime();else if(tab==6)openDorama();else dialog("Aba em desenvolvimento.");
            }
            @Override public String base(){return DNS;}
            @Override public String username(){return user;}
            @Override public String password(){return pass;}
            @Override public String trailerKey(){return TMDB_TRAILER_KEY;}
        });
    }
    private void openGames(){
        if((currentSection==3||currentSection==5||currentSection==6||currentSection==7)&&seriesScreen!=null)seriesScreen.stop();
        if(currentSection==2)stopMovie();
        if(player!=null){
            player.release();
            player=null;
        }
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        video=null;
        full=false;drawer=false;kidsMode=false;currentSection=1;
        gamesScreen=new GamesScreen(this,root,executor,new GamesScreen.Host(){
            @Override public void tv(){tvScreen();}
            @Override public void movies(){openMovies();}
            @Override public void series(){openSeries();}
            @Override public void kids(){kidsScreen();}
            @Override public void chooseChannel(String broadcast){openGameChannel(broadcast);}
            @Override public void exit(){confirmExit();}
            @Override public void navigate(int tab){navigateFlowTab(tab);}
            @Override public void youtube(){openTizenTube();}
        });
        gamesScreen.show();
    }
    private String normalizeProvider(String value){
        return java.text.Normalizer.normalize(value.toUpperCase(Locale.ROOT),
            java.text.Normalizer.Form.NFD)
            .replaceAll("[^\\p{ASCII}]","")
            .replaceAll("[^A-Z0-9+]+"," ")
            .replaceAll("\\s+"," ").trim();
    }
    private void openGameChannel(String broadcast){
        String cleaned=broadcast.replaceAll("(?i)onde assistir\\s*:", "").trim();
        List<Ch> matching=new ArrayList<>();
        Set<Integer> seen=new HashSet<>();
        String[] providers=cleaned.split("[,;/|•]");
        for(String raw:providers){
            String token=normalizeProvider(raw);
            if(token.length()<3)continue;
            for(List<Ch> group:channelGroups.values()){
                if(group.isEmpty())continue;
                Ch channel=group.get(0);
                String channelName=normalizeProvider(channel.name);
                if(channelName.equals(token)||channelName.startsWith(token+" ")||
                  channelName.contains(" "+token+" ")||
                  channelName.startsWith(token+" HD")||
                  (token.equals("SPORTV")&&channelName.startsWith("SPORTV"))){
                    if(seen.add(channel.id))matching.add(channel);
                }
            }
        }
        if(matching.isEmpty()){
            dialog("Não encontrei na sua lista XC um canal correspondente a: "+broadcast+
                ". Nenhuma transmissão será inventada. Escolha um canal manualmente na aba TV.");
            return;
        }
        // One unambiguous source opens immediately. If several XC channels
        // match, let the customer choose rather than guessing the broadcast.
        if(matching.size()==1){
            launchGameChannel(matching.get(0));
            return;
        }
        CharSequence[] names=new CharSequence[Math.min(matching.size(),45)];
        for(int i=0;i<names.length;i++)names[i]=matching.get(i).name;
        new AlertDialog.Builder(this).setTitle("Escolha o canal do jogo")
            .setItems(names,(d,index)->{
                launchGameChannel(matching.get(index));
            }).setNegativeButton("CANCELAR",null).show();
    }
    private void launchGameChannel(Ch chosen){
        tvScreen();
        cat=chosen.category;
        renderCats();renderChannels();
        selectedChannel=chosen;
        play(chosen);
        enterFullscreen();
    }
    private void tvScreen(){
        restoreTvFocus=lastTvFocusedId!=0;
        if((currentSection==3||currentSection==5||currentSection==6||currentSection==7)&&seriesScreen!=null)seriesScreen.stop();
        if(currentSection==2)stopMovie();
        root.removeAllViews();full=false;drawer=false;
        LinearLayout page=col();page.setBackgroundColor(BACK);
        root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        page.addView(FlowHeader.create(this,0,new FlowHeader.Navigator(){
            @Override public void go(int tab){navigateFlowTab(tab);}
            @Override public void youtube(){openTizenTube();}
        }),lp(-1,58,0));
        LinearLayout body=row();body.setPadding(px(15),px(10),px(15),px(7));
        page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        kidsMode=false;currentSection=0;
        ScrollView categoryScroll=new ScrollView(this);
        categoryScroll.setFillViewport(false);
        categoryScroll.setBackground(shape(0xff111214,0xff33383c));
        body.addView(categoryScroll,new LinearLayout.LayoutParams(px(215),-1));
        catList=col();catList.setPadding(px(8),px(9),px(8),px(8));
        categoryScroll.addView(catList);

        LinearLayout center=col();center.setPadding(px(18),0,0,0);
        body.addView(center,new LinearLayout.LayoutParams(0,-1,1));
        heroContainer=new FrameLayout(this);heroContainer.setBackground(shape(0xff0b0b0b,0xff303030));
        center.addView(heroContainer,new LinearLayout.LayoutParams(-1,0,7));
        preview=new FrameLayout(this);heroContainer.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        TextView placeholder=text("▶ FLOW IPTV PRO\nSELECIONE UM CANAL PARA ASSISTIR",23,0xffbbd5e9,true);
        placeholder.setGravity(Gravity.CENTER);
        preview.addView(placeholder,new FrameLayout.LayoutParams(-1,-1));
        preview.setFocusable(true);preview.setOnClickListener(v->enterFullscreen());
        playbackStatus=text("AO VIVO   •   Media3 / ExoPlayer",14,Color.WHITE,true);
        playbackStatus.setPadding(px(14),px(5),px(14),px(5));
        playbackStatus.setBackground(shape(0xce101f29,0));
        FrameLayout.LayoutParams statusParams=new FrameLayout.LayoutParams(-2,px(37),Gravity.BOTTOM|Gravity.LEFT);
        statusParams.setMargins(px(10),0,0,px(12));heroContainer.addView(playbackStatus,statusParams);
        LinearLayout heroInfo=row();
        heroInfo.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams heroInfoParams=new FrameLayout.LayoutParams(-1,px(46),Gravity.TOP);
        heroInfoParams.setMargins(px(10),px(9),px(10),0);
        heroContainer.addView(heroInfo,heroInfoParams);
        heroLive=text("● AO VIVO",13,Color.WHITE,true);
        heroLive.setBackground(shape(0xffd02731,0));
        heroLive.setPadding(px(9),px(3),px(9),px(3));
        heroInfo.addView(heroLive,lp(94,33,2));
        heroResolution=text("—",11,Color.WHITE,true);
        heroResolution.setBackground(shape(0xd0131b21,0));
        heroResolution.setGravity(Gravity.CENTER);
        heroInfo.addView(heroResolution,lp(118,33,2));
        heroEpg=text("EPG • aguarde",12,0xfff4f4f4,false);
        heroEpg.setSingleLine(true);
        heroEpg.setEllipsize(TextUtils.TruncateAt.END);
        heroEpg.setBackground(shape(0xe00c1318,0));
        heroEpg.setPadding(px(9),px(3),px(9),px(3));
        heroInfo.addView(heroEpg,new LinearLayout.LayoutParams(0,px(33),1));
        subtitle=text("CANAIS EM DESTAQUE  •  TV AO VIVO",17,0xffe3eef7,true);
        center.addView(subtitle,lp(-1,38,0));
        ScrollView channelScroll=new ScrollView(this);channelScroll.setFillViewport(false);
        center.addView(channelScroll,new LinearLayout.LayoutParams(-1,0,4));
        channelList=col();channelScroll.addView(channelList);
        footer=text("● XC ONLINE     •     AO VIVO     •     EPG QUANDO DISPONÍVEL     •     ← CATEGORIAS     •     OK SELECIONAR",11,0xffaabed2,false);
        footer.setBackgroundColor(0xff101113);
        footer.setPadding(px(22),px(6),px(10),px(6));page.addView(footer,lp(-1,34,0));
        renderCats();renderChannels();
    }
    private void renderCats(){
        catList.removeAllViews();
        catList.addView(text("CATEGORIAS",14,0xfff4f4f4,true),lp(-1,37,2));
        for(Cat c:cats){
            String decorated=c.name;
            if(!decorated.startsWith("★")&&!decorated.startsWith("▣")){
                String upper=decorated.toUpperCase(Locale.ROOT);
                String prefix=upper.contains("ESPORTE")||upper.contains("FUTEBOL")?"⚽ ":
                    upper.contains("INFANTIL")||upper.contains("KIDS")?"⭐ ":
                    upper.contains("FILME")||upper.contains("SERIE")?"🎬 ":"▣ ";
                decorated=prefix+decorated;
            }
            Button b=button(decorated,()->{
                if(adultCategory(c.id)&&!adultUnlocked){parental(()->{cat=c.id;updateCategorySelection();renderChannels();});return;}
                cat=c.id;
                updateCategorySelection();
                renderChannels();
                // Never destroy/recreate the focused category button on selection.
                // D-pad focus remains on the item chosen by the user.
            });
            b.setTag("category:"+c.id);
            b.setOnFocusChangeListener((v,focused)->v.setBackground(shape(
                focused?0xff1b4b56:(c.id.equals(cat)?0xff184953:PANEL),
                focused||c.id.equals(cat)?CYAN:0)));
            b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
            b.setPadding(px(8),0,px(3),0);
            b.setTextSize(12);b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);
            catList.addView(b,lp(-1,45,2));
        }
        updateCategorySelection();
    }
    private void updateCategorySelection(){
        for(int i=0;i<catList.getChildCount();i++){
            View v=catList.getChildAt(i);
            if(!(v instanceof Button))continue;
            boolean selected=("category:"+cat).equals(v.getTag());
            v.setBackground(shape(selected?0xff184953:PANEL,selected?CYAN:0));
        }
    }
    private void renderChannels(){
        if(channelList==null)return;
        channelList.removeAllViews();
        GridLayout grid=new GridLayout(this);grid.setColumnCount(4);
        channelList.addView(grid);
        int count=0;
        int width=Math.max(px(122),(getResources().getDisplayMetrics().widthPixels-px(270))/4-px(10));
        for(List<Ch> group:channelGroups.values()){
            if(group.isEmpty())continue;
            Ch ch=group.get(0);
            if(adultChannel(ch)&&!adultUnlocked)continue;
            if("favorites".equals(cat)){
                boolean isFavorite=false;
                for(Ch alternate:group)if(favoriteIds.contains(String.valueOf(alternate.id))){isFavorite=true;break;}
                if(!isFavorite)continue;
            }else if(!"all".equals(cat)&&!cat.equals(ch.category))continue;
            LinearLayout card=col();card.setPadding(px(7),px(7),px(7),px(7));
            card.setBackground(shape(PANEL,0xff313438));card.setFocusable(true);card.setClickable(true);
            card.setOnFocusChangeListener((v,focused)->{
                if(focused)lastTvFocusedId=ch.id;
                card.setBackground(shape(focused?0xff174954:PANEL,focused?CYAN:0xff313438));card.setElevation(focused?px(8):0);
                card.setScaleX(focused?1.025f:1f);card.setScaleY(focused?1.025f:1f);
            });
            card.setTag(ch.id);
            if(restoreTvFocus&&lastTvFocusedId==ch.id){restoreTvFocus=false;card.post(card::requestFocus);}
            card.setOnClickListener(v->{lastTvFocusedId=ch.id;if(selectedChannel!=null && selectedChannel.id==ch.id && player!=null){enterFullscreen();}else{selectedChannel=ch;play(ch);}});
            card.setOnLongClickListener(v->{toggleFavorite(ch);return true;});
            LinearLayout header=row();header.setGravity(Gravity.CENTER_VERTICAL);
            ImageView iconView=new ImageView(this);
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            header.addView(iconView,lp(27,27,1));
            if(!ch.icon.isEmpty()&&count<60)loadChannelIcon(iconView,ch.icon);
            LinearLayout details=col();
            details.addView(text(quality(ch)>=4?"4K":quality(ch)>=3?"FHD":quality(ch)>=2?"HD":"TV",10,0xff9cb9ce,true));
            details.addView(text(group.size()>1?"↻ "+group.size()+" fontes":"AO VIVO",10,0xff60cfc4,false));
            header.addView(details,new LinearLayout.LayoutParams(0,-2,1));
            card.addView(header,new LinearLayout.LayoutParams(-1,0,1));
            TextView name=text(ch.name,12,Color.WHITE,true);
            name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(name,new LinearLayout.LayoutParams(-1,0,2));
            TextView now=text("Consultando programação...",10,0xffb6c8d0,false);
            now.setMaxLines(1);now.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(now,lp(-1,18,1));
            FrameLayout bar=new FrameLayout(this);bar.setBackground(shape(0xff303235,0));
            View progress=new View(this);progress.setBackground(shape(CYAN,0));
            bar.addView(progress,new FrameLayout.LayoutParams(0,px(4)));
            card.addView(bar,lp(-1,4,1));
            Program pinfo=programs.get(ch.id);
            if(pinfo!=null){now.setText("No ar: "+pinfo.title);updateProgramBar(bar,progress,pinfo);}
            else if(epgChecked.contains(ch.id)){now.setText("Sem programação disponível");bar.setVisibility(View.INVISIBLE);}
            else if(count<48)queryProgram(ch,bar,progress,now);
            else {now.setText("Programação sob demanda");bar.setVisibility(View.INVISIBLE);}
            GridLayout.LayoutParams params=new GridLayout.LayoutParams();params.width=width;params.height=px(133);
            params.setMargins(px(4),px(4),px(4),px(4));grid.addView(card,params);
            if(++count>=160)break;
        }
        if(count==0)channelList.addView(text("Nenhum canal encontrado nesta categoria.",18,Color.WHITE,false));
        subtitle.setText("CANAIS EM DESTAQUE • "+(cat.equals("all")?"TODOS":cat.equals("favorites")?"FAVORITOS":selectedCategoryName())+"   ("+count+" grupos)");
    }
    private String selectedCategoryName(){
        for(Cat c:cats)if(c.id.equals(cat))return c.name;
        return "CATEGORIA";
    }
    private void searchChannels(){
        EditText query=new EditText(this);query.setSingleLine(true);
        query.setHint("Pesquisar canal pelo nome");
        new AlertDialog.Builder(this).setTitle("Busca de canais").setView(query)
          .setPositiveButton("BUSCAR",(d,w)->{
              String input=query.getText().toString().trim().toLowerCase(Locale.ROOT);
              if(input.isEmpty())return;
              channelList.removeAllViews();LinearLayout results=col();channelList.addView(results);
              int count=0;
              for(List<Ch> g:channelGroups.values()){
                  if(g.isEmpty()||!g.get(0).name.toLowerCase(Locale.ROOT).contains(input))continue;
                  Ch channel=g.get(0);
                  results.addView(button("▶ "+channel.name,()->play(channel)),lp(-1,53,3));
                  if(++count==80)break;
              }
              subtitle.setText("BUSCA: "+input+" • "+count+" canais");
          }).setNegativeButton("CANCELAR",null).show();
    }
    private void loadChannelIcon(ImageView target,String uri){
        if(icons.containsKey(uri)){target.setImageBitmap(icons.get(uri));return;}
        if(!uri.startsWith("https://")&&!uri.startsWith("http://"))return;
        executor.execute(()->{
            HttpURLConnection conn=null;
            try{
                conn=(HttpURLConnection)new URL(uri).openConnection();
                conn.setConnectTimeout(5000);conn.setReadTimeout(7000);
                if(conn.getResponseCode()!=200)return;
                try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buffer=new byte[8192];int count;
                    while((count=in.read(buffer))!=-1){
                        out.write(buffer,0,count);
                        if(out.size()>1024*1024)return;
                    }
                    byte[] data=out.toByteArray();
                    Bitmap original=BitmapFactory.decodeByteArray(data,0,data.length);
                    if(original==null)return;
                    Bitmap icon=Bitmap.createScaledBitmap(original,80,80,true);
                    if(!isFinishing())runOnUiThread(()->{
                        icons.put(uri,icon);target.setImageBitmap(icon);
                    });
                }
            }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();}
        });
    }

    private List<Program> parseSchedule(JSONObject json){
        JSONArray items=json.optJSONArray("epg_listings");
        if(items==null)items=json.optJSONArray("epg");
        List<Program> list=new ArrayList<>();
        if(items==null)return list;
        for(int i=0;i<items.length();i++){
            JSONObject entry=items.optJSONObject(i);
            if(entry==null)continue;
            long start=epoch(entry.optString("start_timestamp","0"));
            long end=epoch(entry.optString("stop_timestamp","0"));
            if(end==0)end=epoch(entry.optString("end_timestamp","0"));
            if(start<=0)start=parseEpgTime(entry.optString("start"));
            if(end<=0)end=parseEpgTime(entry.optString("end"));
            if(start<=0||end<=start)continue;
            String title=entry.optString("title","").trim();
            if("1".equals(entry.optString("title_is_base64","1")) &&
                title.matches("[A-Za-z0-9+/=\\r\n]+")){
                try {
                    String decoded=new String(Base64.decode(title,Base64.DEFAULT),StandardCharsets.UTF_8);
                    if(!decoded.isEmpty()&&!decoded.contains("\uFFFD")&&!decoded.contains("\u0000"))
                        title=decoded.trim();
                }catch(Exception ignored){}
            }
            list.add(new Program(start,end,title.isEmpty()?"Sem título":title));
        }
        Collections.sort(list,Comparator.comparingLong(p->p.start));
        return list;
    }
    private Program currentProgram(List<Program> list){
        long now=System.currentTimeMillis()/1000L;
        if(list!=null)for(Program p:list)if(p.start<=now&&now<p.end)return p;
        return null;
    }
    private Program followingProgram(List<Program> list){
        long now=System.currentTimeMillis()/1000L;
        if(list!=null)for(Program p:list)if(p.start>now)return p;
        return null;
    }
    private String hhmm(long seconds){
        return new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(seconds*1000L));
    }
    private void requestSchedule(Ch channel,boolean daily,Runnable callback){
        if(channel==null)return;
        int id=channel.id;
        if(schedules.containsKey(id)){
            List<Program> cached=schedules.get(id);
            if(!daily||(cached!=null&&cached.size()>12)){
                if(callback!=null)callback.run();
                return;
            }
        }
        if(schedulePending.contains(id))return;
        schedulePending.add(id);
        executor.execute(()->{
            List<Program> list=new ArrayList<>();
            try{
                String action=daily?"get_simple_data_table":"get_short_epg";
                Uri target=Uri.parse(api(action)).buildUpon()
                    .appendQueryParameter("stream_id",String.valueOf(id))
                    .appendQueryParameter("limit",daily?"200":"12").build();
                list=parseSchedule(new JSONObject(request(target.toString())));
                if(daily&&list.isEmpty()){
                    Uri fallback=Uri.parse(api("get_short_epg")).buildUpon()
                        .appendQueryParameter("stream_id",String.valueOf(id))
                        .appendQueryParameter("limit","24").build();
                    list=parseSchedule(new JSONObject(request(fallback.toString())));
                }
            }catch(Exception ignored){}
            final List<Program> result=list;
            runOnUiThread(()->{
                schedulePending.remove(id);
                if(!result.isEmpty()){
                    schedules.put(id,result);
                    Program now=currentProgram(result);
                    if(now!=null)programs.put(id,now);
                }
                if(callback!=null)callback.run();
            });
        });
    }
    private void closeGuide(){
        if(layer!=null){
            View old=layer.findViewWithTag("epg_overlay");
            if(old!=null)layer.removeView(old);
        }
        epgOverlay=false;
        if(layer!=null)layer.requestFocus();
    }
    private void showNowAndNext(){
        if(!full||kidsMode)return;
        if(drawer)removeDrawer();
        closeGuide();
        epgOverlay=true;
        LinearLayout panel=col();
        panel.setTag("epg_overlay");
        panel.setPadding(px(19),px(10),px(19),px(12));
        panel.setBackground(shape(0xf0091014,CYAN));
        FrameLayout.LayoutParams panelParams=new FrameLayout.LayoutParams(-1,px(185),Gravity.BOTTOM);
        panelParams.setMargins(px(16),0,px(16),px(12));
        layer.addView(panel,panelParams);
        String name=playingChannel==null?"Canal":playingChannel.name;
        panel.addView(text("📺  "+name+"  •  PROGRAMAÇÃO",17,CYAN,true),lp(-1,36,1));
        TextView current=text("AGORA  •  Consultando programação...",14,Color.WHITE,false);
        TextView next=text("PRÓXIMO  •  Consultando programação...",14,0xffd3dbe0,false);
        panel.addView(current,lp(-1,37,1));
        panel.addView(next,lp(-1,37,1));
        Button close=button("FECHAR",this::closeGuide);
        panel.addView(close,lp(110,39,1));
        final int channelId=playingChannel==null?0:playingChannel.id;
        Runnable refresh=()->{
            if(!full||!epgOverlay||panel.getParent()==null||playingChannel==null||playingChannel.id!=channelId)return;
            List<Program> list=schedules.get(channelId);
            Program now=currentProgram(list),soon=followingProgram(list);
            current.setText(now==null?"AGORA  •  Programação não disponível":
                "AGORA   "+hhmm(now.start)+"–"+hhmm(now.end)+"  "+now.title);
            next.setText(soon==null?"PRÓXIMO  •  Programação não disponível":
                "PRÓXIMO  "+hhmm(soon.start)+"–"+hhmm(soon.end)+"  "+soon.title);
        };
        refresh.run();
        requestSchedule(playingChannel,false,refresh);
        close.requestFocus();
    }
    private void showDailyGuide(){
        if(!full||kidsMode)return;
        if(drawer)removeDrawer();
        closeGuide();
        epgOverlay=true;
        LinearLayout panel=col();
        panel.setTag("epg_overlay");
        panel.setPadding(px(12),px(12),px(12),px(12));
        panel.setBackground(shape(0xf0091014,CYAN));
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(px(460),-1,Gravity.RIGHT);
        params.setMargins(0,px(9),px(10),px(9));
        layer.addView(panel,params);
        panel.addView(text("📅  GRADE DIÁRIA",19,CYAN,true),lp(-1,43,0));
        panel.addView(text(playingChannel==null?"Canal":playingChannel.name,14,Color.WHITE,true),lp(-1,37,1));
        ScrollView scroll=new ScrollView(this);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout entries=col();
        scroll.addView(entries);
        Button close=button("FECHAR GRADE",this::closeGuide);
        panel.addView(close,lp(-1,43,1));
        int channelId=playingChannel==null?0:playingChannel.id;
        Runnable render=()->{
            if(!full||!epgOverlay||entries.getParent()==null||playingChannel==null||playingChannel.id!=channelId)return;
            entries.removeAllViews();
            List<Program> list=schedules.get(channelId);
            if(list==null||list.isEmpty()){
                entries.addView(text("Sem grade de programação disponível pela API XC.",13,Color.WHITE,false),lp(-1,70,3));
                return;
            }
            long now=System.currentTimeMillis()/1000L;
            SimpleDateFormat df=new SimpleDateFormat("yyyyMMdd",Locale.getDefault());
            String today=df.format(new Date(now*1000L));
            int count=0;
            for(Program program:list){
                if(!today.equals(df.format(new Date(program.start*1000L))))continue;
                boolean active=program.start<=now&&now<program.end;
                TextView row=text(hhmm(program.start)+" – "+hhmm(program.end)+"\n"+program.title,14,Color.WHITE,false);
                row.setPadding(px(10),px(5),px(10),px(5));
                row.setBackground(shape(active?0xff174553:0xff1d2327,active?CYAN:0xff35404a));
                entries.addView(row,lp(-1,71,2));
                count++;
            }
            if(count==0)entries.addView(text("Nenhuma programação de hoje informada pelo servidor.",13,Color.WHITE,false),lp(-1,70,3));
        };
        entries.addView(text("Consultando programação diária...",13,Color.WHITE,false),lp(-1,50,2));
        render.run();
        requestSchedule(playingChannel,true,render);
        close.requestFocus();
    }
    private void updateProgramBar(FrameLayout track,View bar,Program p){
        long now=System.currentTimeMillis()/1000L;
        if(p.end<=p.start || now<p.start || now>=p.end){
            track.setVisibility(View.INVISIBLE);return;
        }
        track.setVisibility(View.VISIBLE);
        track.post(()->{
            if(track.getParent()==null)return;
            int width=Math.max(1,track.getWidth());
            long current=System.currentTimeMillis()/1000L;
            float ratio=Math.max(0f,Math.min(1f,(current-p.start)/(float)(p.end-p.start)));
            FrameLayout.LayoutParams size=(FrameLayout.LayoutParams)bar.getLayoutParams();
            size.width=Math.max(1,(int)(width*ratio));size.height=px(4);
            bar.setLayoutParams(size);
            track.setContentDescription("Programa: "+p.title+" • progresso "+(int)(ratio*100)+"%");
        });
    }
    private void queryProgram(Ch ch,FrameLayout track,View fill,TextView nowLabel){
        if(epgPending.contains(ch.id)||epgChecked.contains(ch.id)||programs.containsKey(ch.id))return;
        epgPending.add(ch.id);
        executor.execute(()->{
            Program found=null;
            try{
                Uri uri=Uri.parse(api("get_short_epg")).buildUpon()
                    .appendQueryParameter("stream_id",String.valueOf(ch.id))
                    .appendQueryParameter("limit","6").build();
                JSONObject result=new JSONObject(request(uri.toString()));
                JSONArray items=result.optJSONArray("epg_listings");
                if(items==null)items=result.optJSONArray("epg");
                long time=System.currentTimeMillis()/1000L;
                if(items!=null)for(int i=0;i<items.length();i++){
                    JSONObject item=items.optJSONObject(i);if(item==null)continue;
                    long start=epoch(item.optString("start_timestamp","0"));
                    long end=epoch(item.optString("stop_timestamp","0"));
                    if(end==0)end=epoch(item.optString("end_timestamp","0"));
                    if(start==0)start=parseEpgTime(item.optString("start"));
                    if(end==0)end=parseEpgTime(item.optString("end"));
                    if(start<=0||end<=start)continue;
                    if(start<=time && time<end){
                        String title=item.optString("title","");
                        if(item.optString("title_is_base64","1").equals("1")){
                            try{
                                byte[] decoded=Base64.decode(title,Base64.DEFAULT);
                                String t=new String(decoded,StandardCharsets.UTF_8);
                                if(!t.contains("\uFFFD")&&!t.isEmpty())title=t;
                            }catch(Exception ignored){}
                        }
                        found=new Program(start,end,title.isEmpty()?"Sem título":title);
                        break;
                    }
                }
            }catch(Exception ignored){}
            Program result=found;
            runOnUiThread(()->{
                epgPending.remove(ch.id);
                epgChecked.add(ch.id);
                if(result!=null)programs.put(ch.id,result);
                if(track.getParent()==null)return;
                if(result!=null){
                    nowLabel.setText("No ar: "+result.title);
                    updateProgramBar(track,fill,result);
                }else{
                    nowLabel.setText("Sem programação disponível");
                    track.setVisibility(View.INVISIBLE);
                }
            });
        });
    }
    private long epoch(String raw){
        try{long value=Long.parseLong(raw.trim());return value>100000000000L?value/1000:value;}
        catch(Exception ex){return 0;}
    }
    private long parseEpgTime(String text){
        if(text==null||text.isEmpty())return 0;
        try{
            String t=text.replace("T"," ").replace("Z","");
            SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US);
            f.setTimeZone(TimeZone.getDefault());
            Date parsed=f.parse(t);
            return parsed==null?0:parsed.getTime()/1000;
        }catch(Exception ex){return 0;}
    }
    private void play(Ch ch){
        if(adultChannel(ch)&&!adultUnlocked){selectedChannel=null;parental(()->{selectedChannel=ch;play(ch);});return;}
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
                if(tsAllowed)attempts.add(new Attempt(source,"ts",null));
                if(hlsAllowed)attempts.add(new Attempt(source,"m3u8",null));
                if(!source.directSource.isEmpty()&&(source.directSource.startsWith("https://")||source.directSource.startsWith("http://")))
                    attempts.add(new Attempt(source,"direct",source.directSource));
            }
        }
        attemptIndex=0;lastPlaybackError="";
        if(subtitle!=null)subtitle.setText("▶ "+ch.name+"   •   OK novamente para tela cheia");
        if(heroResolution!=null)heroResolution.setText("—");
        if(heroEpg!=null)heroEpg.setText("EPG • carregando");
        updateHeroEpg(ch);
        requestSchedule(ch,false,()->{
            if(playingChannel==ch&&heroEpg!=null)updateHeroEpg(ch);
        });
        startAttempt();
    }
    private void updateHeroEpg(Ch ch){
        if(heroEpg==null||ch==null)return;
        List<Program> list=schedules.get(ch.id);
        Program p=currentProgram(list);
        if(p==null)p=programs.get(ch.id);
        if(p==null)heroEpg.setText("EPG não disponível");
        else heroEpg.setText("NO AR  "+hhmm(p.start)+"–"+hhmm(p.end)+"  "+p.title);
    }
    private void startAttempt(){
        if(attemptIndex>=attempts.size()){
            String label=playingChannel==null?"Canal":playingChannel.name;
            String msg="Não foi possível abrir "+label+" após "+attempts.size()+" tentativas. "+lastPlaybackError;
            if(player!=null){player.release();player=null;}
            if(playbackStatus!=null)playbackStatus.setText("Sem sinal • escolha outro canal");
            dialog(msg);return;
        }
        Attempt a=attempts.get(attemptIndex++);
        final int generation=++playGeneration;
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        if(player!=null){player.release();player=null;}
        DefaultHttpDataSource.Factory httpSource=new DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10000)
            .setReadTimeoutMs(12000);
        player=new ExoPlayer.Builder(this)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this,httpSource)))
            .build();
        final ExoPlayer playing=player;
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){
                if(generation!=playGeneration)return;
                if(state==Player.STATE_READY){
                    if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
                    if(playbackStatus!=null)playbackStatus.setText("AO VIVO  •  "+a.channel.name+(attemptIndex>1?"  •  fonte recuperada":""));
                } else if(state==Player.STATE_ENDED){
                    handler.post(()->{if(generation==playGeneration)startAttempt();});
                } else if(state==Player.STATE_BUFFERING){
                    if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
                    playbackDeadline=()->{
                        if(generation==playGeneration&&playing.getPlaybackState()==Player.STATE_BUFFERING){
                            lastPlaybackError="Buffer excedeu 12 segundos";
                            startAttempt();
                        }
                    };
                    handler.postDelayed(playbackDeadline,12000);
                }
            }
            @Override public void onVideoSizeChanged(VideoSize size){
                if(generation!=playGeneration)return;
                if(heroResolution!=null && size.width>0 && size.height>0)
                    heroResolution.setText(size.width+"×"+size.height);
            }
            @Override public void onPlayerError(PlaybackException error){
                if(generation!=playGeneration)return;
                lastPlaybackError=error.getErrorCodeName();
                handler.post(()->{if(generation==playGeneration)startAttempt();});
            }
        });
        if(video==null){
            video=new PlayerView(this);video.setUseController(false);
            video.setControllerAutoShow(false);
            video.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
            video.setFocusable(true);video.setOnClickListener(v->enterFullscreen());
        }
        video.setPlayer(player);
        video.setResizeMode(full?AspectRatioFrameLayout.RESIZE_MODE_FIT:AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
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
        if(playbackStatus!=null)playbackStatus.setText(
            (attemptIndex==1?"CONECTANDO":"FALLBACK AUTOMÁTICO")+" • "+a.channel.name+
            " • "+a.format.toUpperCase(Locale.ROOT)+" • tentativa "+attemptIndex+"/"+attempts.size());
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
        // Fullscreen is entered by pressing OK on the selected channel again,
        // or by selecting the video itself. No overlay button covering the image.
    }
    private void toggleFavorite(Ch ch){
        String id=String.valueOf(ch.id);
        if(!favoriteIds.add(id))favoriteIds.remove(id);
        getSharedPreferences("flowiptv",MODE_PRIVATE).edit().putStringSet("fav_"+user,new HashSet<>(favoriteIds)).apply();
        renderChannels();
    }
    private void confirmExit(){
        new AlertDialog.Builder(this).setTitle("Sair do Flow Pro?")
          .setMessage("Deseja realmente fechar o aplicativo e voltar à tela inicial?")
          .setNegativeButton("NÃO",null)
          .setPositiveButton("SIM",(d,w)->{
              if(playbackDeadline!=null){handler.removeCallbacks(playbackDeadline);playbackDeadline=null;}
              if(video!=null){video.setPlayer(null);video=null;}
              if(player!=null){try{player.stop();player.clearMediaItems();player.release();}catch(Exception ignored){}player=null;}
              if(seriesScreen!=null)seriesScreen.stop();
              saveMovie();
              getWindow().getDecorView().post(()->{if(android.os.Build.VERSION.SDK_INT>=21)finishAndRemoveTask();else finish();});
          }).show();
    }
    private void enterFullscreen(){
        if(video==null){dialog("Escolha um canal antes de abrir em tela cheia.");return;}
        if(full)return;full=true;
        layer=new FrameLayout(this);layer.setBackgroundColor(Color.BLACK);
        root.addView(layer,new FrameLayout.LayoutParams(-1,-1));
        if(video.getParent()!=null)((ViewGroup)video.getParent()).removeView(video);
        video.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        layer.addView(video,new FrameLayout.LayoutParams(-1,-1));
        layer.setFocusableInTouchMode(true);layer.requestFocus();
    }
    private void openDrawer(){
        if(!full||drawer||kidsMode)return;
        drawer=true;drawerChannelFocused=false;
        LinearLayout panels=row();panels.setTag("drawer");
        panels.setBackground(shape(0xd7091420,CYAN));
        FrameLayout.LayoutParams whole=new FrameLayout.LayoutParams(px(480),-1,Gravity.LEFT);
        layer.addView(panels,whole);
        ScrollView left=new ScrollView(this);left.setBackground(shape(0xf01a2b40,0xff253b51));
        panels.addView(left,new LinearLayout.LayoutParams(px(208),-1));
        drawerCats=col();drawerCats.setPadding(px(6),px(8),px(5),px(8));left.addView(drawerCats);
        TextView header=text("← CATEGORIAS",16,CYAN,true);
        drawerCats.addView(header,lp(-1,47,2));
        ScrollView right=new ScrollView(this);right.setBackground(shape(0xf00f1d2c,0xff2c536d));
        panels.addView(right,new LinearLayout.LayoutParams(px(270),-1));
        drawerChannelScroll=right;
        drawerChannels=col();drawerChannels.setPadding(px(4),px(8),px(4),px(6));right.addView(drawerChannels);
        Button first=null;
        for(Cat item:cats){
            Button option=button(item.name,()->{
                cat=item.id;
                renderCats();renderChannels();
                showDrawerChannels(true);drawerChannelFocused=true;
            });
            option.setTag("category:"+item.id);
            option.setTextSize(12);option.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
            option.setPadding(px(8),0,px(2),0);
            option.setSingleLine(true);option.setEllipsize(TextUtils.TruncateAt.END);
            option.setOnFocusChangeListener((v,focus)->option.setBackground(shape(focus||item.id.equals(cat)?0xff184c57:PANEL,focus?CYAN:0)));
            if(item.id.equals(cat))option.setBackground(shape(0xff184c57,CYAN));
            drawerCats.addView(option,lp(-1,43,2));
            if(first==null||item.id.equals(cat))first=option;
        }
        showDrawerChannels(false);
        if(first!=null)first.requestFocus();
    }
    private void showDrawerChannels(boolean focusChannel){
        if(drawerChannels==null)return;
        drawerChannels.removeAllViews();
        drawerChannels.addView(text("CANAIS DA CATEGORIA  •  EPG",14,CYAN,true),lp(-1,46,2));
        Button first=null;
        int count=0;
        for(List<Ch> group:channelGroups.values()){
            if(group.isEmpty())continue;
            Ch ch=group.get(0);
            if("favorites".equals(cat)){
                boolean favorite=false;
                for(Ch source:group)if(favoriteIds.contains(String.valueOf(source.id)))favorite=true;
                if(!favorite)continue;
            }else if(!"all".equals(cat)&&!cat.equals(ch.category))continue;
            Program fromShort=programs.get(ch.id);
            List<Program> fromDaily=schedules.get(ch.id);
            Program current=fromDaily==null?fromShort:currentProgram(fromDaily);
            String status=current==null?"Sem programação":("No ar: "+current.title);
            Button option=button(ch.name+"\n"+status,()->{
                if(selectedChannel!=null&&selectedChannel.id==ch.id){removeDrawer();return;}
                selectedChannel=ch;play(ch);removeDrawer();
            });
            option.setTextSize(12);
            option.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
            option.setPadding(px(9),px(3),px(4),px(3));
            option.setMaxLines(3);
            option.setOnFocusChangeListener((v,focused)->{
                option.setBackground(shape(focused?0xff154d5b:PANEL,focused?CYAN:0));
                option.setElevation(focused?px(8):0);
            });
            drawerChannels.addView(option,lp(-1,63,2));
            if(current==null&&count<30){
                requestSchedule(ch,false,()->{
                    if(option.getParent()==null)return;
                    List<Program> listing=schedules.get(ch.id);
                    Program now=currentProgram(listing);
                    if(now==null)now=programs.get(ch.id);
                    option.setText(ch.name+"\n"+(now==null?"Sem programação disponível":"No ar: "+now.title));
                });
            }
            if(first==null)first=option;
            if(++count>=150)break;
        }
        if(count==0)drawerChannels.addView(text("Sem canais nesta categoria",13,Color.WHITE,false));
        if(drawerChannelScroll!=null)drawerChannelScroll.scrollTo(0,0);
        if(focusChannel&&first!=null)first.requestFocus();
    }
    private void removeDrawer(){
        if(layer!=null){View v=layer.findViewWithTag("drawer");if(v!=null)layer.removeView(v);}
        drawer=false;drawerChannelFocused=false;drawerChannels=null;drawerCats=null;drawerChannelScroll=null;
        if(layer!=null)layer.requestFocus();
    }
    private void leaveFullscreen(){
        if(!full)return;closeGuide();removeDrawer();
        if(video!=null&&video.getParent()!=null)((ViewGroup)video.getParent()).removeView(video);
        root.removeView(layer);layer=null;full=false;
        if(kidsMode){if(player!=null){player.release();player=null;}if(video!=null){video.setPlayer(null);video=null;}kidsScreen();}
        else{if(video!=null){video.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);preview.addView(video,new FrameLayout.LayoutParams(-1,-1));}preview.requestFocus();}
    }
    private void logout(){
        manualLogout=true;
        if(seriesScreen!=null){seriesScreen.stop();seriesScreen=null;}
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        if(player!=null){player.release();player=null;}user="";pass="";movieReady=false;movies.clear();movieCats.clear();
        cats.clear();channels.clear();channelGroups.clear();kidsContent.clear();kidsLoaded=false;programs.clear();epgChecked.clear();epgPending.clear();schedules.clear();schedulePending.clear();cat="all";loginScreen();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if((currentSection==3||currentSection==5||currentSection==6||currentSection==7)&&seriesScreen!=null&&seriesScreen.key(e))return true;
        if(currentSection==2){
            if(full&&player!=null){int k=e.getKeyCode();if(k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){if(e.getAction()==KeyEvent.ACTION_DOWN){if(k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_DPAD_LEFT){long p=Math.max(0,player.getCurrentPosition()+(k==KeyEvent.KEYCODE_DPAD_RIGHT?10000:-10000));if(player.getDuration()>0)p=Math.min(p,player.getDuration());player.seekTo(p);}else if(player.isPlaying())player.pause();else player.play();video.showController();saveMovie();}return true;}}
            if(!full&&activeMovie==null&&e.getAction()==KeyEvent.ACTION_DOWN&&e.getKeyCode()==KeyEvent.KEYCODE_DPAD_RIGHT&&movieMenu!=null&&firstMovieCard!=null){View focused=getCurrentFocus();if(focused!=null&&focused.getParent()==movieMenu){firstMovieCard.requestFocus();return true;}}
            return super.dispatchKeyEvent(e);
        }
        if(full && e.getAction()==KeyEvent.ACTION_DOWN){
            int key=e.getKeyCode();
            if(key==KeyEvent.KEYCODE_BACK){
                if(epgOverlay)closeGuide();
                else if(drawer)removeDrawer();
                else leaveFullscreen();
                return true;
            }
            if(!kidsMode){
                if(key==KeyEvent.KEYCODE_DPAD_LEFT){
                    if(epgOverlay)closeGuide();
                    if(!drawer){openDrawer();return true;}
                    if(drawerChannelFocused){
                        drawerChannelFocused=false;
                        if(drawerCats!=null){
                            for(int i=0;i<drawerCats.getChildCount();i++){
                                View v=drawerCats.getChildAt(i);
                                if(("category:"+cat).equals(v.getTag())){v.requestFocus();break;}
                            }
                        }
                        return true;
                    }
                }
                if(key==KeyEvent.KEYCODE_DPAD_RIGHT){
                    if(drawer){
                        drawerChannelFocused=true;
                        if(drawerChannels!=null){
                            for(int i=0;i<drawerChannels.getChildCount();i++){
                                View v=drawerChannels.getChildAt(i);
                                if(v.isFocusable()&&v.isEnabled()){v.requestFocus();break;}
                            }
                        }
                        return true;
                    }
                    showDailyGuide();return true;
                }
                if(key==KeyEvent.KEYCODE_DPAD_DOWN&&!drawer){showNowAndNext();return true;}
                if(key==KeyEvent.KEYCODE_MENU){
                    if(epgOverlay)closeGuide();
                    else if(drawer)removeDrawer();
                    else openDrawer();
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed(){
        if((currentSection==3||currentSection==5||currentSection==6||currentSection==7)&&seriesScreen!=null){seriesScreen.back();return;}
        if(currentSection==2){movieBack();return;}
        if(full){
            if(epgOverlay)closeGuide();
            else if(drawer)removeDrawer();
            else leaveFullscreen();
        }else confirmExit();
    }
    @Override protected void onStop(){handler.removeCallbacks(panelHeartbeat);if(seriesScreen!=null)seriesScreen.savePosition();saveMovie();if(player!=null)player.pause();super.onStop();}
    @Override protected void onResume(){super.onResume();if(!panelToken.isEmpty())schedulePanelHeartbeat();}
    @Override protected void onDestroy(){if(seriesScreen!=null)seriesScreen.stop();saveMovie();
        if(playbackDeadline!=null)handler.removeCallbacks(playbackDeadline);
        handler.removeCallbacks(panelHeartbeat);
        if(player!=null)player.release();
        artExecutor.shutdownNow();executor.shutdownNow();super.onDestroy();
    }
}

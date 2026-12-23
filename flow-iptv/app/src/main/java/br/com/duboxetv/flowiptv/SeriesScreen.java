package br.com.duboxetv.flowiptv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import org.json.*;
import java.util.*;
import java.util.concurrent.ExecutorService;

@UnstableApi
final class SeriesScreen {
    interface Host {
        String api(String action);
        String get(String url) throws Exception;
        void image(ImageView target,String url);
        void navigate(int tab);
        void openTizenTube();
        String base();
        String username();
        String password();
        String trailerKey();
    }
    private static final int CYAN=0xff00d8ff, BACK=0xff0a1220, SIDE=0xff151d2c;
    private final Activity a;
    private final FrameLayout root;
    private final ExecutorService executor;
    private final Host host;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final List<Cat> categories=new ArrayList<>();
    private final Map<String,List<Series>> cache=new LinkedHashMap<>();
    private final Map<String,Bitmap> decorCache=new LinkedHashMap<>();
    private final LinkedHashMap<Integer,Series> searchMatches=new LinkedHashMap<>();
    private int searchGeneration=0;
    private boolean searching=false;
    private String currentCategory="",currentPlatform="",currentQuery="",categoryFilter="",currentFranchise="";
    private String mode="series";
    private boolean focusCategoryResult=false;
    private View lastMenuSelection;
    private View selectedPlatformTile;
    private int generation=0, currentPage=0;
    private int lastFocusedSeriesId=0,lastFocusedEpisodeId=0,lastLoadedOffset=0,loadedPosters=0;
    private boolean restoreFocus=false;
    private GridLayout postersGrid;
    private ScrollView seriesScroll;
    private List<Series> displayedSeries=new ArrayList<>();
    private final Runnable saveProgress=new Runnable(){@Override public void run(){if(player!=null&&fullscreen){save();handler.postDelayed(this,5000);}}};
    private boolean loading=false,categoryReady=false,detail=false,fullscreen=false;
    private LinearLayout content,menu;
    private View firstCard;
    private FrameLayout playerOverlay;
    private WebView trailerWeb;
    private Runnable trailerRunnable;
    private int trailerTargetId=0;
    private final Map<String,String> trailerCache=new LinkedHashMap<>();
    private ExoPlayer player;
    private PlayerView video;
    private Series selected;
    private Episode selectedEpisode;
    private final String[] platforms={"NETFLIX","MAX","DISNEY","PRIME VIDEO","APPLE TV","STAR+","GLOBOPLAY","PARAMOUNT","AMC","BRASIL PARALELO","ANIMES","CRUNCHYROLL","ANIMAÇÃO","DORAMA","NOVELAS"};
    private final int[] brandColors={0xffb81424,0xff6431aa,0xff1174c2,0xff1298cd,0xff2e3541,0xff1c273c,0xffe6003d,0xff2576d0,0xff573a22,0xff323c47,0xff963c42,0xff2785ad,0xff7a537c,0xff453049,0xffd14a55};
    private static class Cat{String id,name;Cat(String i,String n){id=i;name=n;}}
    private static class Series{int id;String title,poster,category;Series(int i,String t,String p,String c){id=i;title=t;poster=p;category=c;}}
    private static class Episode{int id;String name,ext;int season,number;Episode(int id,String name,String ext,int s,int n){this.id=id;this.name=name;this.ext=ext;season=s;number=n;}}
    SeriesScreen(Activity activity,FrameLayout target,ExecutorService pool,Host callback){a=activity;root=target;executor=pool;host=callback;}
    private int px(int n){return Math.round(a.getResources().getDisplayMetrics().density*n);}
    private LinearLayout row(){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private GradientDrawable bg(int fill,int border){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(px(10));if(border!=0)d.setStroke(px(2),border);return d;}
    private TextView txt(String s,int size,int color,boolean strong){TextView t=new TextView(a);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER_VERTICAL);if(strong)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:px(w),h<0?h:px(h));p.setMargins(px(margin),px(margin),px(margin),px(margin));return p;}
    private Button button(String label,Runnable action){Button b=new Button(a);b.setText(label);b.setAllCaps(false);b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);b.setTextSize(12);b.setTextColor(Color.WHITE);b.setBackground(bg(0xff182331,0));b.setOnFocusChangeListener((v,f)->{b.setBackground(bg(f?0xff205569:0xff182331,f?CYAN:0));});b.setOnClickListener(v->action.run());return b;}
    private SharedPreferences prefs(){return a.getSharedPreferences("series_"+host.username().hashCode(),Activity.MODE_PRIVATE);}
    private String normalize(String value){return java.text.Normalizer.normalize(value.toUpperCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]","").replaceAll("[^A-Z0-9+ ]"," ").replaceAll("\\s+"," ").trim();}
    private boolean adult(String name){return normalize(name).matches(".*(ADULTO|ADULT|XXX|PORN|EROTIC).*");}
    private boolean categoryAllowed(Cat c){String n=normalize(c.name);if(adult(c.name))return false;
        if(n.contains("NOVELA")&&!n.contains("BRASIL")&&!n.contains("GLOBO")&&!n.contains("RECORD")&&!n.contains("SBT"))return false;
        if(mode.equals("kids"))return n.contains("KIDS")||n.contains("INFANTIL")||n.contains("DESENHO")||n.contains("ANIMACAO")||n.contains("CRIANC")||n.contains("CARTOON")||n.contains("DISNEY")||n.contains("NICK")||n.contains("GLOOB")||n.contains("BABY")||n.contains("TURMA DA MONICA")||n.contains("PATRULHA CANINA");
        if(mode.equals("anime"))return n.contains("ANIME")||n.contains("CRUNCHYROLL");
        if(mode.equals("dorama"))return n.contains("DORAMA");
        return !n.contains("ANIME")&&!n.contains("CRUNCHYROLL")&&!n.contains("ANIMACAO")&&!n.contains("DORAMA");}
    void showMode(String newMode){if(!newMode.equals(mode)){mode=newMode;currentCategory="home";currentPlatform="";currentQuery="";categoryFilter="";currentFranchise="";lastFocusedSeriesId=0;restoreFocus=false;}show();}
    private String platformFor(String name){String n=normalize(name);if(n.contains("BRASIL PARALELO"))return "BRASIL PARALELO";if(n.contains("ANIMACAO"))return "ANIMAÇÃO";if(n.contains("CRUNCHYROLL"))return "CRUNCHYROLL";if(n.contains("ANIMES")||n.contains("ANIME"))return "ANIMES";if(n.contains("DORAMA"))return "DORAMA";if(n.contains("NOVELA")&&(n.contains("BRASIL")||n.contains("GLOBO")||n.contains("RECORD")||n.contains("SBT")))return "NOVELAS";if(n.contains("NETFLIX"))return "NETFLIX";if(n.contains("GLOBOPLAY")||n.contains("GLOBO PLAY"))return "GLOBOPLAY";if(n.contains("DISNEY"))return "DISNEY";if(n.contains("PRIME")||n.contains("AMAZON"))return "PRIME VIDEO";if(n.contains("APPLE"))return "APPLE TV";if(n.contains("PARAMOUNT"))return "PARAMOUNT";if(n.contains("STAR+"))return "STAR+";if(n.contains("HBO")||n.matches(".*\\bMAX\\b.*"))return "MAX";if(n.contains("AMC"))return "AMC";return "";}
    void preload(){preload(null);}
    void preload(Runnable completed){
        if(categoryReady||loading){if(categoryReady&&completed!=null)a.runOnUiThread(completed);return;}
        loading=true;
        executor.execute(()->{try{
            JSONArray arr=new JSONArray(host.get(host.api("get_series_categories")));List<Cat> cs=new ArrayList<>();
            for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o==null)continue;String id=o.optString("category_id",""),name=o.optString("category_name","");if(!id.isEmpty()&&!name.isEmpty())cs.add(new Cat(id,name));}
            a.runOnUiThread(()->{categories.clear();categories.addAll(cs);categoryReady=true;loading=false;if(visible())show();if(completed!=null)completed.run();});
        }catch(Exception e){a.runOnUiThread(()->{loading=false;if(visible())message("Não foi possível carregar categorias: "+e.getMessage());if(completed!=null)completed.run();});}});
    }
    void savePosition(){save();}
    private final Set<String> pending=new HashSet<>();
    private boolean showing=false;
    private boolean visible(){return showing&&!detail&&!fullscreen;}
    void show(){
        showing=true;detail=false;fullscreen=false;restoreFocus=restoreFocus||lastFocusedSeriesId!=0;generation++;root.removeAllViews();
        LinearLayout page=col();page.setBackgroundColor(BACK);root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        int activeTab=mode.equals("kids")?4:mode.equals("anime")?5:mode.equals("dorama")?6:3;
        page.addView(FlowHeader.create(a,activeTab,new FlowHeader.Navigator(){
            @Override public void go(int tab){close();host.navigate(tab);}
            @Override public void youtube(){host.openTizenTube();}
        }),lp(-1,58,0));
        LinearLayout body=row();body.setPadding(px(10),px(7),px(10),px(7));page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout sideFrame=new FrameLayout(a);body.addView(sideFrame,lp(230,-1,2));

        ScrollView sidebar=new ScrollView(a);
        sidebar.setBackground(bg(mode.equals("anime")?0xff17152c:mode.equals("kids")?0xff183b43:SIDE,mode.equals("anime")?0xff7d54d8:mode.equals("kids")?0xff50d5c2:0xff334354));
        sideFrame.addView(sidebar,new FrameLayout.LayoutParams(-1,-1));
        menu=col();menu.setPadding(px(8),px(8),px(8),px(8));sidebar.addView(menu);
        ScrollView right=new ScrollView(a);seriesScroll=right;right.setFillViewport(false);right.setOnScrollChangeListener((View v,int x,int y,int oldX,int oldY)->{if(postersGrid!=null&&loadedPosters<displayedSeries.size()&&y>=content.getHeight()-right.getHeight()-px(300))appendPosters(12);});body.addView(right,new LinearLayout.LayoutParams(0,-1,1));
        content=col();content.setPadding(px(8),0,px(2),0);right.addView(content);
        page.addView(txt("● XC ONLINE     •     SÉRIES DO SERVIDOR     •     ◀ ▶ PLATAFORMAS     •     OK SELECIONAR",11,0xff98c4d6,false),lp(-1,28,0));
        menu.addView(txt(mode.equals("kids")?"🧸 MUNDO KIDS":mode.equals("anime")?"⚡ UNIVERSO ANIME":mode.equals("dorama")?"💗 DORAMAS":"★ MEUS FAVORITOS",15,mode.equals("anime")?0xffd8b8ff:mode.equals("kids")?0xffa6fff0:0xffe8ebef,true),lp(-1,40,2));
        menu.addView(button("⌕ BUSCAR SÉRIES",this::search),lp(-1,45,2));
        menu.addView(button("★ FAVORITOS",()->select("favorites","")),lp(-1,45,2));
        menu.addView(button("▣ TODAS AS SÉRIES",()->select("all","")),lp(-1,45,2));
        menu.addView(button("✨ LANÇAMENTOS",()->select("launch","")),lp(-1,45,2));
        menu.addView(button("▶ CONTINUAR",()->select("resume","")),lp(-1,45,2));
        menu.addView(button("▣ SÉRIES POR PLATAFORMA",()->select("home","")),lp(-1,45,2));
        if(mode.equals("anime")){
            menu.addView(txt("⚡ ESCOLHA SUA SAGA",12,0xffd8b8ff,true),lp(-1,39,2));
            String[] franchises={"TODOS OS ANIMES","DRAGON BALL","NARUTO","ONE PIECE","POKEMON","DEMON SLAYER","JUJUTSU KAISEN","ATTACK ON TITAN","MY HERO ACADEMIA","BLEACH","ONE PUNCH MAN","SAILOR MOON","DEATH NOTE","BORUTO","SPY X FAMILY"};
            for(String franchise:franchises){String key=franchise.equals("TODOS OS ANIMES")?"":normalize(franchise);
                Button item=button(franchise,()->{currentFranchise=key;currentCategory="all";currentPlatform="";currentQuery="";categoryFilter="";searchMatches.clear();searching=false;render();});
                if(currentFranchise.equals(key))item.setBackground(bg(0xff225a70,CYAN));
                menu.addView(item,lp(-1,40,2));
            }
        }
        if(mode.equals("kids"))menu.addView(txt("🌈 DESENHOS E AVENTURAS",12,0xffa6fff0,true),lp(-1,39,2));else menu.addView(txt("CATEGORIAS DO SERVIDOR",12,0xffc4d6e6,true),lp(-1,39,2));
        for(Cat c:categories)if(categoryAllowed(c)){Button item=button(c.name,()->select(c.id,platformFor(c.name)));item.setTag("category:"+c.id);menu.addView(item,lp(-1,43,2));}
        render();
        if(!categoryReady)preload();
    }
    private void select(String id,String platform){
        View origin=a.getCurrentFocus();
        lastMenuSelection=origin!=null&&menu!=null&&isChildOf(origin,menu)?origin:null;
        currentCategory=id;currentPlatform=platform;currentPage=0;lastLoadedOffset=0;restoreFocus=false;categoryFilter="";
        focusCategoryResult=true;render();
    }
    private boolean isChildOf(View child,ViewGroup ancestor){
        View v=child;while(v!=null){if(v==ancestor)return true;
            android.view.ViewParent parent=v.getParent();v=parent instanceof View?(View)parent:null;
        }return false;
    }
    private void keepSelectionFocus(){
        if(!focusCategoryResult)return;
        // A seleção feita no menu lateral deve continuar focada no mesmo item.
        // Só muda para o card da plataforma quando a origem foi um card de plataforma.
        View destination=lastMenuSelection;
        if(destination==null||!destination.isAttachedToWindow())destination=selectedPlatformTile;
        if(destination==null)destination=firstCard;
        if(destination==null&&menu!=null&&menu.getChildCount()>1)destination=menu.getChildAt(1);
        if(destination!=null){
            View focus=destination;
            focus.post(()->{
                if(focus.isAttachedToWindow()){
                    focus.requestFocus();
                    focusCategoryResult=false;
                    lastMenuSelection=null;
                }
            });
        }
    }
    private void search(){
        EditText field=new EditText(a);field.setSingleLine(true);field.setText(currentQuery);
        new AlertDialog.Builder(a).setTitle("Buscar séries").setView(field).setPositiveButton("BUSCAR",(d,w)->{
            currentQuery=field.getText().toString().trim();currentCategory="all";currentPlatform="";lastLoadedOffset=0;restoreFocus=false;
            searchMatches.clear();searchGeneration++;searching=!currentQuery.isEmpty();render();
            if(searching)searchAll(currentQuery,searchGeneration);
        }).setNegativeButton("Cancelar",null).show();
    }
    private void searchAll(String query,int version){
        executor.execute(()->{
            String target=normalize(query);int searched=0;
            for(Cat c:new ArrayList<>(categories)){
                if(version!=searchGeneration||!showing)break;
                if(!categoryAllowed(c))continue;
                try{
                    JSONArray json=new JSONArray(host.get(host.api("get_series")+"&category_id="+Uri.encode(c.id)));
                    List<Series> hits=new ArrayList<>();
                    for(int i=0;i<json.length();i++){
                        JSONObject o=json.optJSONObject(i);if(o==null)continue;
                        String name=o.optString("name","");int id=o.optInt("series_id",0);
                        if(id>0&&!adult(name)&&normalize(name).contains(target))
                            hits.add(new Series(id,name,o.optString("cover",o.optString("stream_icon","")),o.optString("category_id",c.id)));
                        if(hits.size()>=90)break;
                    }
                    final boolean lastBatch=++searched%4==0||!hits.isEmpty();
                    if(!hits.isEmpty()||lastBatch)a.runOnUiThread(()->{
                        if(version!=searchGeneration)return;
                        for(Series item:hits)if(searchMatches.size()<96)searchMatches.put(item.id,item);
                        if(visible()&&lastBatch)render();
                    });
                }catch(Exception ignored){}
                if(searched>=categories.size()||searchMatches.size()>=96)break;
            }
            a.runOnUiThread(()->{if(version==searchGeneration){searching=false;if(visible())render();}});
        });
    }
    private void message(String m){if(content!=null){content.addView(txt(m,15,0xffcad8e3,false),lp(-1,45,4));}}
    private List<Cat> matching(String platform){List<Cat> out=new ArrayList<>();for(Cat c:categories)if(categoryAllowed(c)&&(platform.isEmpty()||platformFor(c.name).equals(platform)))out.add(c);return out;}
    private void fetchCategory(String id,Runnable completion){
        if(cache.containsKey(id)||!pending.add(id))return;
        final int started=generation;
        executor.execute(()->{try{
            JSONArray json=new JSONArray(host.get(host.api("get_series")+"&category_id="+Uri.encode(id)));List<Series> entries=new ArrayList<>();
            for(int i=0;i<json.length();i++){JSONObject o=json.optJSONObject(i);if(o==null)continue;int sid=o.optInt("series_id",0);String name=o.optString("name","");if(sid>0&&!adult(name))entries.add(new Series(sid,name,o.optString("cover",o.optString("stream_icon","")),o.optString("category_id",id)));}
            a.runOnUiThread(()->{pending.remove(id);cache.put(id,entries);while(cache.size()>6)cache.remove(cache.keySet().iterator().next());if(visible()&&(currentCategory.equals(id)||currentCategory.equals("home")||currentCategory.equals("all")||currentCategory.equals("resume")||currentCategory.equals("favorites")||currentCategory.equals("launch")))completion.run();});
        }catch(Exception e){a.runOnUiThread(()->{pending.remove(id);if(started==generation&&visible())message("Falha ao carregar esta categoria: "+e.getMessage());});}});
    }
    private List<Series> available(){if(!currentQuery.isEmpty())return new ArrayList<>(searchMatches.values());LinkedHashMap<Integer,Series> result=new LinkedHashMap<>();List<Cat> wanted;
        if(currentCategory.equals("all")||currentCategory.equals("home")||currentCategory.equals("favorites")||currentCategory.equals("resume")||currentCategory.equals("launch"))wanted=matching("");
        else{wanted=new ArrayList<>();for(Cat c:categories)if(c.id.equals(currentCategory)&&categoryAllowed(c))wanted.add(c);}
        int cap=0;for(Cat c:wanted){List<Series> list=cache.get(c.id);if(list==null)continue;for(Series s:list){if(!currentQuery.isEmpty()&&!normalize(s.title).contains(normalize(currentQuery)))continue;
            if(!currentFranchise.isEmpty()&&!normalize(s.title).contains(currentFranchise))continue;
            if(currentCategory.equals("favorites")&&!prefs().getBoolean("fav_"+s.id,false))continue;
            if(currentCategory.equals("resume")&&!prefs().getBoolean("seen_"+s.id,false))continue;
            if(currentCategory.equals("launch")&&!normalize(c.name).contains("LANCAMENTO"))continue;
            result.put(s.id,s);
        }if(++cap>25)break;}return new ArrayList<>(result.values());
    }
    private void ensureData(){
        if(!currentQuery.isEmpty())return;
        if(currentCategory.matches("[0-9]+")){if(!cache.containsKey(currentCategory))fetchCategory(currentCategory,this::render);return;}
        String category="";
        if(!currentPlatform.isEmpty()){for(Cat c:matching(currentPlatform))if(!cache.containsKey(c.id)&&!pending.contains(c.id)){category=c.id;break;}}
        else {int loaded=0;for(Cat c:categories)if(cache.containsKey(c.id))loaded++;if(loaded>=2)return;
            for(Cat c:categories)if(categoryAllowed(c)&&!cache.containsKey(c.id)&&!pending.contains(c.id)){category=c.id;break;}}
        if(!category.isEmpty()){String target=category;fetchCategory(target,this::render);}
    }
    private void loadSidebarArt(ImageView target,String file){
        if(decorCache.containsKey(file)){target.setImageBitmap(decorCache.get(file));return;}
        try(InputStream input=a.getAssets().open(file+".webp.b64");ByteArrayOutputStream output=new ByteArrayOutputStream()){
            byte[] buf=new byte[2048];int n;while((n=input.read(buf))!=-1)output.write(buf,0,n);
            byte[] bytes=Base64.decode(output.toByteArray(),Base64.DEFAULT);
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.RGB_565;
            Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
            if(bitmap!=null){decorCache.put(file,bitmap);target.setImageBitmap(bitmap);}
        }catch(Exception ignored){}
    }
    private void brandArt(LinearLayout tile,String platform){
        String file="";
        if(platform.equals("PARAMOUNT"))file="paramount";else if(platform.equals("BRASIL PARALELO"))file="brasil";else if(platform.equals("ANIMES"))file="anime";else if(platform.equals("ANIMAÇÃO"))file="animacao";else if(platform.equals("DORAMA"))file="dorama";else if(platform.equals("NOVELAS"))file="novela";else if(platform.equals("NETFLIX"))file="netflix";else if(platform.equals("DISNEY"))file="disney";else if(platform.equals("PRIME VIDEO"))file="prime";else if(platform.equals("APPLE TV"))file="apple";else if(platform.equals("GLOBOPLAY"))file="globoplay";
        if(file.isEmpty()){TextView name=txt(platform,platform.length()>10?13:18,Color.WHITE,true);name.setGravity(Gravity.CENTER);tile.addView(name,new LinearLayout.LayoutParams(-1,px(77)));return;}
        ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setAdjustViewBounds(false);tile.addView(image,new LinearLayout.LayoutParams(-1,px(77)));
        if(decorCache.containsKey(file)){image.setImageBitmap(decorCache.get(file));return;}
        try(InputStream input=a.getAssets().open("series_"+file+".webp.b64");ByteArrayOutputStream output=new ByteArrayOutputStream()){
            byte[] buf=new byte[2048];int n;while((n=input.read(buf))!=-1)output.write(buf,0,n);
            byte[] bytes=Base64.decode(output.toByteArray(),Base64.DEFAULT);Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
            if(bitmap!=null){decorCache.put(file,bitmap);image.setImageBitmap(bitmap);}
        }catch(Exception e){TextView fallback=txt(platform,15,Color.WHITE,true);fallback.setGravity(Gravity.CENTER);tile.removeView(image);tile.addView(fallback,new LinearLayout.LayoutParams(-1,px(77)));}
    }
    private void render(){
        if(content==null||!visible())return;
        View focused=a.getCurrentFocus();
        int focusedId=focused!=null&&focused.getTag() instanceof Integer?(Integer)focused.getTag():0;
        if(focusedId!=0){lastFocusedSeriesId=focusedId;restoreFocus=true;}
        content.removeAllViews();firstCard=null;postersGrid=null;
        if(!categoryReady){message("Carregando categorias de séries do servidor...");return;}
        List<Series> found=available();
        Series hero=found.isEmpty()?null:found.get(0);
        if(hero==null){for(List<Series> list:cache.values()){if(!list.isEmpty()){hero=list.get(0);break;}}}
        if(mode.equals("anime")||mode.equals("kids"))themedHero(content);
        else if(hero!=null)hero(content,hero);
        else message("Aguardando séries do servidor...");
        content.addView(txt(mode.equals("kids")?"DESENHOS E SÉRIES INFANTIS":mode.equals("anime")?"ANIMES POR CATEGORIA":mode.equals("dorama")?"DORAMAS DISPONÍVEIS":"SÉRIES POR PLATAFORMA (STREAMING)",14,0xffebf1fa,true),lp(-1,36,2));
        GridLayout brands=new GridLayout(a);brands.setColumnCount(7);content.addView(brands,lp(-1,-2,0));
        selectedPlatformTile=null;
        for(int i=0;i<platforms.length;i++){final int index=i;String platform=platforms[i];
            if(mode.equals("series")&&(platform.equals("ANIMES")||platform.equals("CRUNCHYROLL")||platform.equals("ANIMAÇÃO")||platform.equals("DORAMA")))continue;
            if(mode.equals("kids")&&!(platform.equals("ANIMAÇÃO")||platform.equals("DISNEY")||platform.equals("NETFLIX")))continue;
            if(mode.equals("anime")&&!(platform.equals("ANIMES")||platform.equals("CRUNCHYROLL")))continue;
            if(mode.equals("dorama")&&!platform.equals("DORAMA"))continue;
            boolean matched=!matching(platform).isEmpty();
            LinearLayout tile=col();tile.setPadding(px(5),px(5),px(5),px(5));tile.setBackground(bg(brandColors[i],currentPlatform.equals(platform)?CYAN:0xff3b5267));tile.setFocusable(true);tile.setOnFocusChangeListener((v,f)->{tile.setForeground(f?bg(0x00000000,CYAN):null);});
            brandArt(tile,platform);
            TextView title=txt(platform+" SÉRIES",11,Color.WHITE,true);title.setGravity(Gravity.CENTER);tile.addView(title,lp(-1,30,0));
            tile.setOnClickListener(v->{List<Cat> m=matching(platform);
                if(!m.isEmpty())select(m.get(0).id,platform);
                else new AlertDialog.Builder(a).setTitle(platform).setMessage("Não há uma categoria com esse nome no servidor XC. O banner fica disponível para quando a categoria for adicionada.").setPositiveButton("OK",null).show();
            });
            if(currentPlatform.equals(platform))selectedPlatformTile=tile;
            if(!matched){tile.setAlpha(.75f);}
            GridLayout.LayoutParams p=new GridLayout.LayoutParams();p.width=px(126);p.height=px(116);p.setMargins(px(4),px(4),px(4),px(4));brands.addView(tile,p);
        }
        List<Series> show=new ArrayList<>(found);
        if(currentCategory.equals("home")){List<Series> all=available();if(!all.isEmpty())Collections.shuffle(all,new Random(73));show=all;}
        LinearLayout searchRow=row();searchRow.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(searchRow,lp(-1,48,3));
        TextView sectionLabel=txt(currentPlatform.isEmpty()?(mode.equals("kids")?"DESENHOS DISPONÍVEIS":mode.equals("anime")?"ANIMES DISPONÍVEIS":mode.equals("dorama")?"DORAMAS DISPONÍVEIS":"SÉRIES DISPONÍVEIS"):currentPlatform+" • SÉRIES DISPONÍVEIS",15,0xffeff6fa,true);
        searchRow.addView(sectionLabel,new LinearLayout.LayoutParams(0,px(43),1));
        EditText searchField=new EditText(a);
        searchField.setSingleLine(true);searchField.setTextSize(13);searchField.setTextColor(Color.WHITE);
        searchField.setHintTextColor(0xffa6b9c9);searchField.setHint("Pesquisar nesta categoria...");
        searchField.setBackground(bg(0xff1b2a3a,0xff344f68));searchField.setPadding(px(9),0,px(9),0);
        searchField.setText(categoryFilter);searchField.setId(View.generateViewId());searchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchRow.addView(searchField,lp(215,37,2));
        Runnable applyFilter=()->{categoryFilter=searchField.getText().toString().trim();lastLoadedOffset=0;focusCategoryResult=true;render();};
        searchField.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){applyFilter.run();return true;}return false;});
        Button categorySearchButton=button("⌕ BUSCAR",applyFilter);
        Button categoryClearButton=button("LIMPAR",()->{categoryFilter="";currentQuery="";currentFranchise="";searchMatches.clear();searching=false;lastLoadedOffset=0;render();});
        searchRow.addView(categorySearchButton,lp(82,39,2));
        searchRow.addView(categoryClearButton,lp(70,39,2));
        searchField.setOnKeyListener((view,key,event)->{
            if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
            View destination=null;
            if(key==KeyEvent.KEYCODE_DPAD_DOWN)destination=firstCard;
            else if(key==KeyEvent.KEYCODE_DPAD_RIGHT)destination=categorySearchButton;
            else if(key==KeyEvent.KEYCODE_DPAD_LEFT)destination=selectedPlatformTile!=null?selectedPlatformTile:lastMenuSelection;
            else if(key==KeyEvent.KEYCODE_DPAD_UP){
                destination=selectedPlatformTile!=null?selectedPlatformTile:lastMenuSelection;
                if(destination==null||!destination.isFocusable()){
                    int tab=mode.equals("kids")?4:mode.equals("anime")?5:mode.equals("dorama")?6:3;
                    destination=root.findViewWithTag("flow-nav-"+tab);
                }
                if(destination==null||!destination.isFocusable()){
                    destination=(menu!=null&&menu.getChildCount()>1)?menu.getChildAt(1):null;
                }
            }
            if(destination!=null&&destination.isFocusable()){destination.requestFocus();return true;}
            return false;
        });
        categorySearchButton.setOnKeyListener((view,key,event)->{
            if(event.getAction()==KeyEvent.ACTION_DOWN){
                if(key==KeyEvent.KEYCODE_DPAD_LEFT){searchField.requestFocus();return true;}
                if(key==KeyEvent.KEYCODE_DPAD_DOWN&&firstCard!=null){firstCard.requestFocus();return true;}
            }return false;
        });
        categoryClearButton.setOnKeyListener((view,key,event)->{
            if(event.getAction()==KeyEvent.ACTION_DOWN){
                if(key==KeyEvent.KEYCODE_DPAD_LEFT){categorySearchButton.requestFocus();return true;}
                if(key==KeyEvent.KEYCODE_DPAD_DOWN&&firstCard!=null){firstCard.requestFocus();return true;}
            }return false;
        });
        if(!categoryFilter.isEmpty()){
            List<Series> filtered=new ArrayList<>();
            for(Series entry:show)if(normalize(entry.title).contains(normalize(categoryFilter)))filtered.add(entry);
            show=filtered;
        }
        if(show.isEmpty()){message(searching?"Buscando séries em todas as categorias XC...":"Escolha uma plataforma ou use a busca para encontrar uma série.");}
        GridLayout grid=new GridLayout(a);grid.setColumnCount(6);content.addView(grid,lp(-1,-2,0));postersGrid=grid;
        displayedSeries=show;loadedPosters=0;
        if(restoreFocus&&lastFocusedSeriesId!=0){int index=-1;for(int i=0;i<show.size();i++)if(show.get(i).id==lastFocusedSeriesId){index=i;break;}
            if(index>0){lastLoadedOffset=Math.max(0,index-12);}}
        int start=Math.min(lastLoadedOffset,Math.max(0,show.size()-1));loadedPosters=start;
        appendPosters(24);
        if(firstCard!=null){
            firstCard.setNextFocusUpId(searchField.getId());
            searchField.setNextFocusDownId(firstCard.getId());
            categorySearchButton.setNextFocusDownId(firstCard.getId());
            categoryClearButton.setNextFocusDownId(firstCard.getId());
        }
        keepSelectionFocus();
        if(restoreFocus){restoreFocus=false;for(int i=0;i<grid.getChildCount();i++){View child=grid.getChildAt(i);if(child.getTag() instanceof Integer && (Integer)child.getTag()==lastFocusedSeriesId){child.post(child::requestFocus);break;}}}
        ensureData();
    }
    private void themedHero(LinearLayout parent){
        LinearLayout panel=col();panel.setPadding(px(18),px(12),px(18),px(10));
        int start=mode.equals("anime")?0xff28134f:0xff075b63;int end=mode.equals("anime")?0xff54247f:0xff159b80;
        GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{start,end});gradient.setCornerRadius(px(14));gradient.setStroke(px(2),mode.equals("anime")?0xffa875ff:0xff72ead0);panel.setBackground(gradient);parent.addView(panel,lp(-1,132,3));
        panel.addView(txt(mode.equals("anime")?"⚡ FLOW ANIME • SEU UNIVERSO OTAKU":"🌈 FLOW KIDS • DIVERSÃO E AVENTURA",12,Color.WHITE,true),lp(-1,25,0));
        panel.addView(txt(mode.equals("anime")?"Dragon Ball • Naruto • One Piece • Crunchyroll":"Desenhos, animações e histórias para toda a família",19,Color.WHITE,true),lp(-1,40,0));
        panel.addView(txt(mode.equals("anime")?"Escolha uma saga na coluna ao lado e encontre seus episódios.":"Escolha uma categoria infantil e encontre seus desenhos favoritos.",12,0xfff1eaff,false),lp(-1,28,0));
    }
    private void appendPosters(int n){
        if(postersGrid==null)return;int finish=Math.min(displayedSeries.size(),loadedPosters+n);
        for(;loadedPosters<finish;loadedPosters++)addPoster(postersGrid,displayedSeries.get(loadedPosters));
    }
    private void clearTrailer(){if(trailerRunnable!=null)handler.removeCallbacks(trailerRunnable);trailerRunnable=null;trailerTargetId=0;if(trailerWeb!=null){try{trailerWeb.stopLoading();trailerWeb.loadUrl("about:blank");trailerWeb.destroy();}catch(Exception ignored){}trailerWeb=null;}if(root!=null){View old=root.findViewWithTag("series-trailer-overlay");if(old!=null&&old.getParent() instanceof ViewGroup)((ViewGroup)old.getParent()).removeView(old);}}
    private String findTrailer(String title){try{String q=title.replaceAll("(?i)\\bS[0-9]{1,2}E[0-9]{1,2}\\b"," ").replaceAll("(?i)\\b(1080p|720p|4k|bluray|web-dl|hdtv|x264|x265|DUBLADO|DUBLAGEM|LEGENDADO|DUAL AUDIO|COMPLETO|EPISODIO|TEMPORADA|SEASON|SERIES)\\b"," ").replaceAll("[\\[\\](){}]"," ").replaceAll("[._]+"," ").replaceAll("\\s+"," ").trim();if(q.isEmpty())return "";for(String kind:new String[]{"tv","movie"}){String url="https://api.themoviedb.org/3/search/"+kind+"?api_key="+host.trailerKey()+"&language=pt-BR&query="+Uri.encode(q);JSONArray results=new JSONObject(host.get(url)).optJSONArray("results");if(results==null)continue;for(int i=0;i<Math.min(results.length(),5);i++){JSONObject item=results.optJSONObject(i);if(item==null)continue;int id=item.optInt("id");if(id<=0)continue;String base="https://api.themoviedb.org/3/"+kind+"/"+id+"/videos?api_key="+host.trailerKey();for(String lang:new String[]{"pt-BR","en-US"}){JSONArray videos=new JSONObject(host.get(base+"&language="+lang)).optJSONArray("results");String fallback="";if(videos==null)continue;for(int j=0;j<videos.length();j++){JSONObject v=videos.optJSONObject(j);if(v==null||!"YouTube".equalsIgnoreCase(v.optString("site")))continue;String key=v.optString("key");if(key.isEmpty())continue;if("Trailer".equalsIgnoreCase(v.optString("type"))&&v.optBoolean("official",false))return key;if(fallback.isEmpty()&&("Trailer".equalsIgnoreCase(v.optString("type"))||"Teaser".equalsIgnoreCase(v.optString("type"))))fallback=key;}if(!fallback.isEmpty())return fallback;}}}return "";}catch(Exception ignored){return "";}}
    private void scheduleTrailer(Series item){clearTrailer();if(item==null||adult(item.title)||adult(item.category))return;trailerTargetId=item.id;final int target=item.id;trailerRunnable=()->{String key=trailerCache.get(item.title);if(key!=null){if(!key.equals("-"))showTrailer(target,key);return;}executor.execute(()->{String found=findTrailer(item.title);trailerCache.put(item.title,found.isEmpty()?"-":found);a.runOnUiThread(()->{if(trailerTargetId==target&&visible()&&!found.isEmpty())showTrailer(target,found);});});};handler.postDelayed(trailerRunnable,2000);}
    private void showTrailer(int id,String key){if(key==null||key.isEmpty()||trailerTargetId!=id||!visible())return;clearTrailer();trailerTargetId=id;FrameLayout overlay=new FrameLayout(a);overlay.setTag("series-trailer-overlay");FrameLayout.LayoutParams op=new FrameLayout.LayoutParams(-1,px(218));op.leftMargin=px(230);op.topMargin=px(58);overlay.setFocusable(false);overlay.setFocusableInTouchMode(false);overlay.setClickable(false);overlay.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);root.addView(overlay,op);WebView web=new WebView(a);trailerWeb=web;web.setFocusable(false);web.setFocusableInTouchMode(false);web.setClickable(false);web.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);web.setBackgroundColor(Color.BLACK);web.setLayerType(View.LAYER_TYPE_HARDWARE,null);WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setMediaPlaybackRequiresUserGesture(false);web.setWebChromeClient(new WebChromeClient());int w=(int)(a.getResources().getDisplayMetrics().widthPixels*.72f)-px(230);int h=Math.min((int)(w*9f/16f),(int)(a.getResources().getDisplayMetrics().heightPixels*.68f));FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(-1,Math.min(h,px(205)),Gravity.TOP|Gravity.CENTER_HORIZONTAL);vp.leftMargin=px(10);vp.rightMargin=px(10);overlay.addView(web,vp);String html="<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>html,body{margin:0;width:100%;height:100%;background:#000;overflow:hidden}iframe{width:100%;height:100%;border:0}</style></head><body><iframe src='https://www.youtube-nocookie.com/embed/"+key+"?autoplay=1&mute=0&controls=0&playsinline=1&rel=0' allow='autoplay;encrypted-media' ></iframe></body></html>";web.loadDataWithBaseURL("https://www.youtube-nocookie.com",html,"text/html","UTF-8",null);overlay.bringToFront();}
    private void addPoster(GridLayout grid,Series s){
        LinearLayout card=col();card.setFocusable(true);card.setTag(s.id);card.setPadding(px(3),px(3),px(3),px(3));card.setBackground(bg(0xff192332,0xff324457));card.setOnFocusChangeListener((v,f)->{card.setForeground(f?bg(0x00000000,CYAN):null);if(f){lastFocusedSeriesId=s.id;lastLoadedOffset=Math.max(0,loadedPosters-24);scheduleTrailer(s);}else if(trailerTargetId==s.id)clearTrailer();});if(firstCard==null){firstCard=card;card.setId(View.generateViewId());}
        ImageView cover=new ImageView(a);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);card.addView(cover,lp(-1,138,0));host.image(cover,s.poster);
        TextView label=txt((prefs().getBoolean("fav_"+s.id,false)?"★ ":"")+s.title,11,Color.WHITE,true);label.setMaxLines(2);card.addView(label,lp(-1,35,1));card.setOnClickListener(v->{lastFocusedSeriesId=s.id;lastLoadedOffset=Math.max(0,loadedPosters-24);details(s);});
        card.setOnLongClickListener(v->{boolean b=!prefs().getBoolean("fav_"+s.id,false);prefs().edit().putBoolean("fav_"+s.id,b).apply();label.setText((b?"★ ":"")+s.title);label.setTextColor(b?0xffffcf45:Color.WHITE);return true;});
        GridLayout.LayoutParams p=new GridLayout.LayoutParams();p.width=px(132);p.height=px(183);p.setMargins(px(4),px(4),px(4),px(4));grid.addView(card,p);
    }
    private void hero(LinearLayout parent,Series s){
        LinearLayout card=row();card.setPadding(px(13),px(8),px(8),px(8));card.setBackground(bg(0xff1b273b,0xff314d69));parent.addView(card,lp(-1,170,3));
        LinearLayout left=col();card.addView(left,new LinearLayout.LayoutParams(0,-1,3));
        left.addView(txt("SÉRIE EM DESTAQUE • FLOW IPTV",12,CYAN,true),lp(-1,23,0));left.addView(txt(s.title,24,Color.WHITE,true),lp(-1,47,0));TextView subtitle=txt("Acesse as temporadas e episódios disponíveis no seu servidor XC",12,0xffbdcde0,false);subtitle.setMaxLines(2);left.addView(subtitle,lp(-1,40,0));
        LinearLayout actions=row();left.addView(actions,lp(-1,48,0));Button watch=button("▶ ASSISTIR",()->details(s));watch.setBackground(bg(0xff00b4e6,CYAN));actions.addView(watch,lp(140,42,2));
        actions.addView(button("★ MINHA LISTA",()->{boolean fav=!prefs().getBoolean("fav_"+s.id,false);prefs().edit().putBoolean("fav_"+s.id,fav).apply();Toast.makeText(a,fav?"Adicionado aos favoritos":"Removido dos favoritos",Toast.LENGTH_SHORT).show();}),lp(150,42,2));
        ImageView artwork=new ImageView(a);artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);card.addView(artwork,new LinearLayout.LayoutParams(0,-1,2));host.image(artwork,s.poster);
    }
    private void details(Series s){
        selected=s;detail=true;fullscreen=false;generation++;root.removeAllViews();
        LinearLayout page=col();page.setBackgroundColor(BACK);root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        page.addView(button("← SÉRIES",this::show),lp(170,44,4));
        LinearLayout body=row();page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        ImageView cover=new ImageView(a);cover.setScaleType(ImageView.ScaleType.FIT_CENTER);body.addView(cover,lp(210,-1,6));host.image(cover,s.poster);
        LinearLayout info=col();info.setPadding(px(16),0,px(12),0);body.addView(info,new LinearLayout.LayoutParams(0,-1,1));
        info.addView(txt(s.title,26,Color.WHITE,true),lp(-1,53,2));
        TextView description=txt("Carregando temporadas e episódios...",15,0xffd7e1ed,false);info.addView(description,lp(-1,130,3));
        LinearLayout seasons=col();ScrollView scroll=new ScrollView(a);scroll.addView(seasons);info.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        final int stamp=generation;
        executor.execute(()->{try{
            JSONObject data=new JSONObject(host.get(host.api("get_series_info")+"&series_id="+s.id));
            JSONObject meta=data.optJSONObject("info");JSONObject episodes=data.optJSONObject("episodes");
            String plot=meta==null?"Sinopse indisponível":meta.optString("plot",meta.optString("description","Sinopse indisponível"));
            String metadata=meta==null?"":"★ "+meta.optString("rating","")+" • "+meta.optString("genre","")+" • "+meta.optString("release_date","");
            LinkedHashMap<String,List<Episode>> seasonsMap=new LinkedHashMap<>();
            if(episodes!=null){Iterator<String> keys=episodes.keys();while(keys.hasNext()){String season=keys.next();JSONArray list=episodes.optJSONArray(season);if(list==null)continue;List<Episode> parts=new ArrayList<>();for(int i=0;i<list.length();i++){JSONObject o=list.optJSONObject(i);if(o==null)continue;int eid=o.optInt("id",0);if(eid<=0)continue;JSONObject epInfo=o.optJSONObject("info");String title=o.optString("title","Episódio "+(i+1));String ext=o.optString("container_extension","mp4");parts.add(new Episode(eid,title,ext,o.optInt("season",0),o.optInt("episode_num",i+1)));}seasonsMap.put(season,parts);}}
            a.runOnUiThread(()->{if(stamp!=generation||!detail)return;description.setText(metadata+"\n"+plot);seasons.removeAllViews();
                for(Map.Entry<String,List<Episode>> entry:seasonsMap.entrySet()){String season=entry.getKey();List<Episode> eps=entry.getValue();seasons.addView(txt("TEMPORADA "+season+" • "+eps.size()+" EPISÓDIOS",16,CYAN,true),lp(-1,38,1));int num=0;for(Episode ep:eps){long progress=prefs().getLong("episode_"+ep.id,0);boolean watched=prefs().getBoolean("watched_"+ep.id,false);boolean started=prefs().getBoolean("started_"+ep.id,false);
                    String mark=watched?"✓ ASSISTIDO • ":started?"▶ CONTINUAR • ":"▶ ";
                    String time=progress>=1000?" ("+String.format(Locale.ROOT,"%02d:%02d",progress/60000,(progress/1000)%60)+")":"";
                    Button episodeButton=button(mark+ep.name+time,()->resume(s,ep));if(watched)episodeButton.setTextColor(0xff68e8a9);else if(started)episodeButton.setTextColor(0xffffcf55);
                    episodeButton.setTag(ep.id);seasons.addView(episodeButton,lp(-1,44,1));
                    if(ep.id==lastFocusedEpisodeId||ep.id==prefs().getInt("last_episode_"+s.id,-1)){episodeButton.post(episodeButton::requestFocus);}
                    if(++num>=40)break;}}
                if(seasonsMap.isEmpty())seasons.addView(txt("O servidor não informou episódios para esta série.",14,Color.WHITE,false));
            });
        }catch(Exception e){a.runOnUiThread(()->{if(stamp==generation)description.setText("Não foi possível carregar episódios: "+e.getMessage());});}});
    }
    private void resume(Series series,Episode e){
        selectedEpisode=e;lastFocusedEpisodeId=e.id;
        long pos=prefs().getLong("episode_"+e.id,0);
        if(pos<10000){play(series,e,0);return;}
        final android.app.Dialog dlg=new android.app.Dialog(a);
        LinearLayout panel=col();panel.setPadding(px(23),px(15),px(23),px(22));
        panel.setBackground(bg(0xff192039,0xff435a72));
        TextView title=txt("Continuar assistindo?",22,Color.WHITE,true);title.setGravity(Gravity.CENTER);panel.addView(title,lp(-1,52,0));
        TextView where=txt("Começar a partir de: "+String.format(Locale.ROOT,"%02d:%02d",pos/60000,(pos/1000)%60),16,Color.WHITE,false);
        where.setGravity(Gravity.CENTER);panel.addView(where,lp(-1,43,0));
        TextView countdown=txt("5",29,0xffffb640,true);countdown.setGravity(Gravity.CENTER);panel.addView(countdown,lp(-1,57,0));
        LinearLayout actions=row();panel.addView(actions,lp(-1,53,0));
        Button reset=button("Começar do início",()->{dlg.dismiss();play(series,e,0);});
        Button cont=button("Continuar",()->{dlg.dismiss();play(series,e,pos);});
        LinearLayout.LayoutParams btnParams=new LinearLayout.LayoutParams(0,px(50),1);
        actions.addView(reset,btnParams);actions.addView(cont,new LinearLayout.LayoutParams(0,px(50),1));
        dlg.setContentView(panel);dlg.show();dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dlg.getWindow().setLayout(px(450),-2);cont.requestFocus();
        for(int i=1;i<=5;i++){final int left=5-i;handler.postDelayed(()->{if(!dlg.isShowing())return;
            if(left==0){dlg.dismiss();play(series,e,pos);}else countdown.setText(String.valueOf(left));},i*1000L);}
    }
    private void play(Series s,Episode e,long position){
        save();if(player!=null)player.release();selected=s;selectedEpisode=e;
        fullscreen=true;detail=false;handler.removeCallbacks(saveProgress);playerOverlay=new FrameLayout(a);playerOverlay.setBackgroundColor(Color.BLACK);root.addView(playerOverlay,new FrameLayout.LayoutParams(-1,-1));
        player=new ExoPlayer.Builder(a).build();video=new PlayerView(a);video.setPlayer(player);video.setUseController(true);playerOverlay.addView(video,new FrameLayout.LayoutParams(-1,-1));video.setFocusable(true);video.requestFocus();
        String ext=e.ext!=null&&e.ext.matches("[A-Za-z0-9]{2,5}")?e.ext:"mp4";String url=host.base()+"/series/"+Uri.encode(host.username())+"/"+Uri.encode(host.password())+"/"+e.id+"."+ext;
        player.addListener(new Player.Listener(){
            @Override public void onPlayerError(PlaybackException error){save();Toast.makeText(a,"Falha de reprodução: "+error.getErrorCodeName(),Toast.LENGTH_LONG).show();}
            @Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_ENDED){prefs().edit().putBoolean("watched_"+e.id,true).apply();save();}}
        });
        player.setMediaItem(MediaItem.fromUri(url));player.prepare();player.seekTo(position);player.play();
        prefs().edit().putBoolean("seen_"+s.id,true).putBoolean("started_"+e.id,true).putInt("last_episode_"+s.id,e.id).apply();
        handler.postDelayed(saveProgress,5000);
    }
    private void save(){if(player!=null&&selectedEpisode!=null){long position=Math.max(0,player.getCurrentPosition());long length=player.getDuration();boolean finished=length>0&&position>=Math.max(0,length-45000);
        SharedPreferences.Editor edit=prefs().edit().putLong("episode_"+selectedEpisode.id,position).putBoolean("started_"+selectedEpisode.id,true);
        if(finished)edit.putBoolean("watched_"+selectedEpisode.id,true);
        if(selected!=null)edit.putInt("last_episode_"+selected.id,selectedEpisode.id);
        edit.apply();}}
    boolean key(KeyEvent e){
        if(!fullscreen||e.getAction()!=KeyEvent.ACTION_DOWN)return false;
        if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){back();return true;}
        if(player==null)return false;
        if(e.getKeyCode()==KeyEvent.KEYCODE_DPAD_CENTER||e.getKeyCode()==KeyEvent.KEYCODE_ENTER){if(player.isPlaying())player.pause();else player.play();return true;}
        if(e.getKeyCode()==KeyEvent.KEYCODE_DPAD_LEFT||e.getKeyCode()==KeyEvent.KEYCODE_DPAD_RIGHT){long shift=e.getKeyCode()==KeyEvent.KEYCODE_DPAD_RIGHT?10000:-10000;long p=Math.max(0,player.getCurrentPosition()+shift);if(player.getDuration()>0)p=Math.min(p,player.getDuration());player.seekTo(p);save();return true;}return false;
    }
    void back(){if(fullscreen){save();handler.removeCallbacks(saveProgress);if(player!=null){player.release();player=null;}fullscreen=false;
        if(playerOverlay!=null&&playerOverlay.getParent()!=null)root.removeView(playerOverlay);
        if(selected!=null)details(selected);else show();
    }else if(detail){restoreFocus=true;show();}else host.navigate(mode.equals("kids")?4:0);}
    void stop(){showing=false;generation++;searchGeneration++;searching=false;save();handler.removeCallbacks(saveProgress);if(player!=null){player.release();player=null;}fullscreen=false;detail=false;}
    void close(){stop();}
}

package br.com.duboxetv.flowiptv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.text.TextUtils;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import org.json.*;

/** Native Android TV games tab. Only displays remote data; server remains read-only. */
final class GamesScreen {
  interface Host { void tv(); void kids(); void chooseChannel(String channels); void exit(); }
  private static final int CYAN=0xff00cfff;
  // Candidate paths are NOT verified endpoints. Users can configure the actual JSON URL.
  private static final String DEFAULT_SOURCE="http://216.22.5.34/unimax/jogos/jogos.php?format=json";
  private final Activity activity;
  private final FrameLayout root;
  private final ExecutorService executor;
  private final Host host;
  private final SharedPreferences settings;
  private final List<Match> matches=new ArrayList<>();
  private LinearLayout resultList,filterList;
  private TextView status;
  private String currentFilter="Hoje";
  private int generation=0;
  static class Match {
    String id="",home="",away="",homeLogo="",awayLogo="",league="",round="",date="",time="",status="",scoreHome="",scoreAway="",watch="",display="";
    boolean live=false,finished=false;
    String title(){return home+"  ×  "+away;}
    String score(){
      if(scoreHome.isEmpty()&&scoreAway.isEmpty())return "VS";
      return (scoreHome.isEmpty()?"–":scoreHome)+"  -  "+(scoreAway.isEmpty()?"–":scoreAway);
    }
  }
  GamesScreen(Activity a,FrameLayout r,ExecutorService e,Host h){
    activity=a;root=r;executor=e;host=h;
    settings=a.getSharedPreferences("flow_iptv_games",Context.MODE_PRIVATE);
  }
  private int px(int x){return Math.round(activity.getResources().getDisplayMetrics().density*x);}
  private LinearLayout col(){LinearLayout l=new LinearLayout(activity);l.setOrientation(1);return l;}
  private LinearLayout row(){LinearLayout l=new LinearLayout(activity);l.setOrientation(0);return l;}
  private LinearLayout.LayoutParams lp(int w,int h,int margin){
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:px(w),h<0?h:px(h));
    p.setMargins(px(margin),px(margin),px(margin),px(margin));return p;
  }
  private GradientDrawable shape(int color,int border){
    GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(px(9));
    if(border!=0)g.setStroke(px(2),border);return g;
  }
  private TextView label(String s,int size,int color,boolean bold){
    TextView t=new TextView(activity);
    t.setText(s);t.setTextColor(color);t.setTextSize(size);
    t.setGravity(Gravity.CENTER_VERTICAL);
    if(bold)t.setTypeface(null,Typeface.BOLD);return t;
  }
  private Button btn(String title,Runnable run){
    Button b=new Button(activity);b.setText(title);b.setAllCaps(false);b.setTextSize(12);
    b.setTextColor(Color.WHITE);b.setSingleLine(true);
    b.setEllipsize(TextUtils.TruncateAt.END);
    b.setBackground(shape(0xff14191f,0));
    b.setOnFocusChangeListener((v,focus)->{
      b.setBackground(shape(focus?0xff123a49:0xff14191f,focus?CYAN:0));
      b.setElevation(focus?px(9):0);
    });
    b.setOnClickListener(v->run.run());return b;
  }
  void show(){
    root.removeAllViews();
    LinearLayout page=col();page.setBackgroundColor(0xff070a0e);
    root.addView(page,new FrameLayout.LayoutParams(-1,-1));
    LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);
    top.setBackgroundColor(0xf40e1015);top.setPadding(px(7),px(2),px(7),px(2));
    page.addView(top,lp(-1,59,0));
    LinearLayout brand=col();brand.addView(label("◆ FLOW IPTV",15,CYAN,true));
    brand.addView(label("Dev. Du Boxe TV",9,0xffd1dbe1,false));
    top.addView(brand,lp(155,-1,1));
    String[] sections={"📺 TV","⚽ JOGOS","🎬 FILMES","📺 SÉRIES","⭐ KIDS","⚡ ANIME","💗 DORAMA"};
    for(int i=0;i<sections.length;i++){
      final int index=i;Button button=btn(sections[i],()->{
        if(index==0)host.tv();
        else if(index==1)show();
        else if(index==4)host.kids();
        else new AlertDialog.Builder(activity).setMessage("Esta aba ainda está em desenvolvimento.").setPositiveButton("OK",null).show();
      });
      if(i==1)button.setBackground(shape(0xff124052,CYAN));
      LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,px(40),1);
      p.setMargins(px(1),0,px(1),0);top.addView(button,p);
    }
    Button config=btn("⚙ API",this::configure);
    top.addView(config,lp(64,43,1));

    FrameLayout background=new FrameLayout(activity);
    page.addView(background,new LinearLayout.LayoutParams(-1,0,1));
    ImageView stadium=new ImageView(activity);stadium.setScaleType(ImageView.ScaleType.CENTER_CROP);
    try(InputStream stream=activity.getAssets().open("stadium.webp")){
      Bitmap bm=BitmapFactory.decodeStream(stream);stadium.setImageBitmap(bm);
    }catch(Exception e){stadium.setBackgroundColor(0xff0a283b);}
    background.addView(stadium,new FrameLayout.LayoutParams(-1,-1));
    View shade=new View(activity);shade.setBackgroundColor(0xa900090f);
    background.addView(shade,new FrameLayout.LayoutParams(-1,-1));

    LinearLayout body=row();body.setPadding(px(15),px(11),px(15),px(10));
    background.addView(body,new FrameLayout.LayoutParams(-1,-1));
    ScrollView sidebar=new ScrollView(activity);
    sidebar.setBackground(shape(0xe5071018,0xff3c5868));
    body.addView(sidebar,new LinearLayout.LayoutParams(px(254),-1));
    filterList=col();filterList.setPadding(px(7),px(10),px(7),px(9));sidebar.addView(filterList);
    LinearLayout main=col();main.setPadding(px(13),0,0,0);
    body.addView(main,new LinearLayout.LayoutParams(0,-1,1));
    LinearLayout head=row();head.setGravity(Gravity.CENTER_VERTICAL);
    main.addView(head,lp(-1,46,2));
    head.addView(label("⚽  JOGOS DO DIA",21,Color.WHITE,true),new LinearLayout.LayoutParams(0,-1,1));
    head.addView(btn("↻ ATUALIZAR",this::load),lp(112,40,2));
    status=label("Selecione um filtro",13,0xffc0e0ea,false);
    main.addView(status,lp(-1,32,1));
    ScrollView scroll=new ScrollView(activity);
    main.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    resultList=col();scroll.addView(resultList);
    TextView footer=label("● XC ONLINE     •     ⚽ DADOS DA API DE JOGOS     •     OK VER CANAL     •     VOLTAR",11,0xffb8d1dc,false);
    footer.setPadding(px(18),0,0,0);footer.setBackgroundColor(0xf40d1419);
    page.addView(footer,lp(-1,32,0));
    filters();
    load();
  }
  private void filters(){
    filterList.removeAllViews();
    filterList.addView(label("FILTROS DE JOGOS",16,Color.WHITE,true),lp(-1,49,3));
    String[] options={"Hoje","Ao Vivo","Finalizados","Todos"};
    for(String option:options){
      Button b=btn(option,()->{currentFilter=option;filters();render();});
      if(option.equals(currentFilter))b.setBackground(shape(0xff134454,CYAN));
      filterList.addView(b,lp(-1,48,2));
    }
    Set<String> leagues=new LinkedHashSet<>();
    for(Match m:matches)if(!m.league.trim().isEmpty())leagues.add(m.league);
    filterList.addView(label("CAMPEONATOS",14,0xffe2b75a,true),lp(-1,44,3));
    int n=0;
    for(String league:leagues){
      Button b=btn("🏆 "+league,()->{currentFilter="league:"+league;filters();render();});
      b.setTextSize(11);
      if(currentFilter.equals("league:"+league))b.setBackground(shape(0xff134454,CYAN));
      filterList.addView(b,lp(-1,55,2));if(++n>=30)break;
    }
  }
  private void configure(){
    EditText address=new EditText(activity);
    address.setSingleLine(true);address.setTextColor(Color.WHITE);
    address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
    address.setText(settings.getString("url",DEFAULT_SOURCE));address.selectAll();
    LinearLayout wrapper=col();wrapper.setPadding(px(17),px(4),px(17),0);
    wrapper.addView(label("URL JSON da API de jogos (somente leitura)",13,Color.WHITE,false));
    wrapper.addView(address);
    new AlertDialog.Builder(activity).setTitle("Fonte dos jogos").setView(wrapper)
      .setPositiveButton("SALVAR",(d,w)->{
        String u=address.getText().toString().trim();
        if(!u.startsWith("https://")&&!u.startsWith("http://"))return;
        settings.edit().putString("url",u).apply();load();
      })
      .setNeutralButton("RESTAURAR",(d,w)->{settings.edit().remove("url").apply();load();})
      .setNegativeButton("CANCELAR",null).show();
  }
  private String get(String url)throws Exception{
    HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
    c.setConnectTimeout(9000);c.setReadTimeout(16000);
    c.setRequestProperty("Accept","application/json");
    c.setRequestProperty("User-Agent","Flow-IPTV-Pro/0.7");
    try{
      int code=c.getResponseCode();
      if(code<200||code>=300)throw new Exception("HTTP "+code);
      try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
        byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){
          out.write(buf,0,n);
          if(out.size()>4_000_000)throw new Exception("JSON excede 4 MB");
        }
        return out.toString(StandardCharsets.UTF_8.name());
      }
    }finally{c.disconnect();}
  }
  private static JSONObject object(Object data){
    if(data instanceof JSONObject)return (JSONObject)data;
    if(data instanceof String){try{return new JSONObject((String)data);}catch(Exception ignored){}}
    return new JSONObject();
  }
  private static JSONArray findGames(Object data,int depth){
    if(depth>4)return null;
    if(data instanceof JSONArray){
      JSONArray arr=(JSONArray)data;
      if(arr.length()==0)return arr;
      Object first=arr.opt(0);
      if(first instanceof JSONObject){
        JSONObject o=(JSONObject)first;
        if(o.has("home")||o.has("mandante")||o.has("time_casa")||o.has("homeTeam")
            ||o.has("jogo")||o.has("team1")||o.has("placar"))return arr;
      }
      for(int i=0;i<Math.min(arr.length(),5);i++){
        JSONArray nested=findGames(arr.opt(i),depth+1);if(nested!=null)return nested;
      }
    }
    if(data instanceof JSONObject){
      JSONObject o=(JSONObject)data;
      for(String key:new String[]{"jogos","matches","games","partidas","eventos","fixtures","results","data","response","items","lista","today"}){
        if(o.has(key)){
          JSONArray found=findGames(o.opt(key),depth+1);
          if(found!=null)return found;
        }
      }
    }
    return null;
  }
  private static String first(JSONObject o,String... keys){
    for(String key:keys){
      Object raw=o.opt(key);
      if(raw==null||raw==JSONObject.NULL)continue;
      String value;
      if(raw instanceof JSONObject){
        JSONObject nested=(JSONObject)raw;
        value=first(nested,"name","nome","title","shortName","teamName","label","value");
      }else value=String.valueOf(raw);
      if(!value.trim().isEmpty()&&!value.equals("null"))return value.trim();
    }
    return "";
  }
  private static String logo(JSONObject o,String side){
    String[] keys=side.equals("home")?new String[]{"home_logo","logo_casa","escudo_mandante","mandante_logo","homeLogo"}
      :new String[]{"away_logo","logo_fora","escudo_visitante","visitante_logo","awayLogo"};
    String v=first(o,keys);if(!v.isEmpty())return v;
    Object nested=o.opt(side.equals("home")?"home":"away");
    return nested instanceof JSONObject?first((JSONObject)nested,"logo","crest","image","escudo"):"";
  }
  private Match parse(JSONObject o){
    Match m=new Match();
    m.home=first(o,"home","mandante","time_casa","casa","homeTeam","team1","equipe_a");
    m.away=first(o,"away","visitante","time_fora","fora","awayTeam","team2","equipe_b");
    m.homeLogo=logo(o,"home");m.awayLogo=logo(o,"away");
    m.id=first(o,"id","match_id","game_id");
    m.league=first(o,"campeonato","league","liga","competition","competicao","tournament");
    m.round=first(o,"rodada","round");
    m.date=first(o,"date","data","match_date","day");
    m.time=first(o,"time","horario","hora","start_time");
    m.status=first(o,"status","situacao","state");
    m.watch=first(o,"onde_assistir","where_to_watch","canal","canais","tv","transmissao","broadcast","channels","watch");
    Object channels=o.opt("channels");
    if(channels instanceof JSONArray){
      JSONArray arr=(JSONArray)channels;StringBuilder joined=new StringBuilder();
      for(int i=0;i<arr.length();i++){
        Object entry=arr.opt(i);
        String channel=entry instanceof JSONObject?first((JSONObject)entry,"name","nome","canal"):String.valueOf(entry);
        if(!channel.isEmpty()){if(joined.length()>0)joined.append(" • ");joined.append(channel);}
      }
      if(joined.length()>0)m.watch=joined.toString();
    }
    m.scoreHome=first(o,"home_score","placar_casa","gols_casa","score_home","score1");
    m.scoreAway=first(o,"away_score","placar_fora","gols_fora","score_away","score2");
    Object score=o.opt("score");
    if(score instanceof JSONObject){
      JSONObject p=(JSONObject)score;
      if(m.scoreHome.isEmpty())m.scoreHome=first(p,"home","mandante","a");
      if(m.scoreAway.isEmpty())m.scoreAway=first(p,"away","visitante","b");
    }
    String state=m.status.toLowerCase(Locale.ROOT);
    m.finished=state.contains("final")||state.contains("encerr")||state.contains("finish")||state.contains("ft");
    m.live=state.contains("vivo")||state.contains("live")||state.contains("andamento")||state.contains("in_progress")||state.contains("interval");
    m.display=m.live?"🔴 AO VIVO":m.finished?"✓ FINALIZADO":(m.time.isEmpty()?m.status:m.time);
    return m;
  }
  private void load(){
    if(status==null)return;
    int g=++generation;
    status.setText("Consultando API de jogos...");
    String endpoint=settings.getString("url",DEFAULT_SOURCE);
    executor.execute(()->{
      List<Match> loaded=new ArrayList<>();String error=null;
      try{
        String text=get(endpoint);
        String trimmed=text.trim();
        Object parsed=trimmed.startsWith("[")?new JSONArray(trimmed):new JSONObject(trimmed);
        JSONArray array=findGames(parsed,0);
        if(array==null)throw new Exception("A resposta não contém uma lista de partidas reconhecível.");
        for(int i=0;i<array.length();i++){
          JSONObject item=array.optJSONObject(i);
          if(item==null)continue;
          Match match=parse(item);
          if(!match.home.isEmpty()&&!match.away.isEmpty())loaded.add(match);
        }
      }catch(Exception ex){error=ex.getMessage();}
      final String failure=error;
      activity.runOnUiThread(()->{
        if(g!=generation||activity.isFinishing())return;
        matches.clear();matches.addAll(loaded);filters();
        if(failure!=null)status.setText("API não confirmou dados: "+failure+"  •  ⚙ API para configurar");
        else status.setText(matches.size()+" partidas recebidas da API");
        render();
      });
    });
  }
  private void render(){
    if(resultList==null)return;
    resultList.removeAllViews();
    int n=0;
    String today=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());
    for(Match m:matches){
      if("Ao Vivo".equals(currentFilter)&&!m.live)continue;
      if("Finalizados".equals(currentFilter)&&!m.finished)continue;
      if(currentFilter.startsWith("league:")&&!m.league.equals(currentFilter.substring(7)))continue;
      if("Hoje".equals(currentFilter)&&!m.date.isEmpty()&&!m.date.contains(today)){
        // If server sends only time or non-ISO date, let it pass without falsifying date.
        if(m.date.matches("\\d{4}-\\d{2}-\\d{2}.*"))continue;
      }
      LinearLayout card=col();card.setPadding(px(12),px(6),px(12),px(7));
      card.setBackground(shape(0xe4091c20,0xff39535e));
      card.setFocusable(true);card.setClickable(true);
      card.setOnFocusChangeListener((v,focus)->{
        card.setBackground(shape(focus?0xe91a3a42:0xe4091c20,focus?CYAN:0xff39535e));
        card.setElevation(focus?px(10):0);
      });
      card.setOnClickListener(v->select(m));
      LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);
      top.addView(label("🏆 "+(m.league.isEmpty()?"Campeonato":m.league)+"  "+m.round,11,0xffc8dae1,false),new LinearLayout.LayoutParams(0,px(24),1));
      top.addView(label(m.display,12,m.live?0xffff6666:0xffe4d27c,true),lp(130,26,0));
      card.addView(top,lp(-1,29,0));
      LinearLayout teams=row();teams.setGravity(Gravity.CENTER_VERTICAL);
      TextView home=label(m.home,16,Color.WHITE,true);
      home.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);home.setMaxLines(2);
      teams.addView(home,new LinearLayout.LayoutParams(0,px(48),3));
      ImageView homeIcon=new ImageView(activity);
      homeIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
      teams.addView(homeIcon,lp(40,42,1));
      if(n<30)loadLogo(homeIcon,m.homeLogo);
      TextView score=label(m.score(),21,CYAN,true);score.setGravity(Gravity.CENTER);
      teams.addView(score,new LinearLayout.LayoutParams(0,px(48),2));
      ImageView awayIcon=new ImageView(activity);
      awayIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
      teams.addView(awayIcon,lp(40,42,1));
      if(n<30)loadLogo(awayIcon,m.awayLogo);
      TextView away=label(m.away,16,Color.WHITE,true);away.setMaxLines(2);
      teams.addView(away,new LinearLayout.LayoutParams(0,px(48),3));
      card.addView(teams,lp(-1,51,0));
      String broadcast=m.watch.isEmpty()?"Transmissão não informada pela API":"📺 Onde assistir: "+m.watch;
      TextView watch=label(broadcast,12,0xffffdd82,false);watch.setGravity(Gravity.CENTER);
      watch.setMaxLines(1);watch.setEllipsize(TextUtils.TruncateAt.END);
      card.addView(watch,lp(-1,28,0));
      resultList.addView(card,lp(-1,124,4));n++;
      if(n>=90)break;
    }
    if(n==0){
      TextView message=label("Nenhuma partida disponível para este filtro.\n\nConfira a URL em ⚙ API e a resposta JSON do seu servidor.",16,Color.WHITE,false);
      message.setPadding(px(22),px(20),px(22),px(20));
      message.setBackground(shape(0xe209151e,0));
      resultList.addView(message,lp(-1,125,4));
    }
  }
  private void loadLogo(ImageView target,String url){
    if(url==null||(!url.startsWith("https://")&&!url.startsWith("http://")))return;
    executor.execute(()->{
      HttpURLConnection connection=null;
      try{
        connection=(HttpURLConnection)new URL(url).openConnection();
        connection.setConnectTimeout(4500);connection.setReadTimeout(6500);
        if(connection.getResponseCode()!=200)return;
        try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
          byte[] buffer=new byte[8192];int size;
          while((size=in.read(buffer))!=-1){
            out.write(buffer,0,size);
            if(out.size()>600000)return;
          }
          byte[] data=out.toByteArray();
          Bitmap bitmap=BitmapFactory.decodeByteArray(data,0,data.length);
          if(bitmap!=null)activity.runOnUiThread(()->{
            if(target.getParent()!=null&&!activity.isFinishing())target.setImageBitmap(bitmap);
          });
        }
      }catch(Exception ignored){}finally{if(connection!=null)connection.disconnect();}
    });
  }
  private void select(Match m){
    if(m.watch.isEmpty()){
      new AlertDialog.Builder(activity).setTitle(m.title())
        .setMessage("A API não informou o canal de transmissão desta partida.")
        .setPositiveButton("OK",null).show();
      return;
    }
    new AlertDialog.Builder(activity).setTitle(m.title())
      .setMessage("Onde assistir: "+m.watch+"\n\nAbrir um canal correspondente na sua lista XC?")
      .setPositiveButton("ABRIR CANAL",(d,w)->host.chooseChannel(m.watch))
      .setNegativeButton("CANCELAR",null).show();
  }
}

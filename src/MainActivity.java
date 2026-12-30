package ru.newyear.quiz.live;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.media.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends Activity {
static class Deck {
 final List<Integer> order=new ArrayList<>();
 final String[][] rows;
 Deck(String data,String saved){
 String[] lines=data.trim().split("\n");rows=new String[lines.length][];
 for(int i=0;i<lines.length;i++)rows[i]=lines[i].trim().split("[|]");
 if(!saved.isEmpty())for(String s:saved.split(","))order.add(Integer.valueOf(s));
 if(order.size()!=rows.length||new HashSet<>(order).size()!=rows.length){
 order.clear();for(int i=0;i<rows.length;i++)order.add(i);Collections.shuffle(order);
 }
 }
 String save(){StringBuilder b=new StringBuilder();for(int x:order)b.append(x).append(',');return b.toString();}
 String[] draw(int n,Set<Integer> topics){
 int t=n/5, start=t*120;
 List<Integer> tier=new ArrayList<>();
 for(int x:order)if(x/120==t)tier.add(x);
 int left=120-count[t]%120;
 Collections.shuffle(tier.subList(0,Math.min(30,left))); int id=tier.get(0);
 for(int j=0;j<left;j++){
 int x=tier.get(j);
 if(!topics.contains((x%120)/5)){id=x;break;}
 }
 topics.add((id%120)/5);order.remove(Integer.valueOf(id));order.add(id);count[t]++;
 return rows[id];
 }
 int[] count=new int[3];
 }
 Deck deck;
 void initDeck(){
 android.content.SharedPreferences prefs=getSharedPreferences("million360",0);
 try(InputStream in=getAssets().open("bank.txt")){
 deck=new Deck(read(in),prefs.getString("order",""));
 for(int k=0;k<3;k++)deck.count[k]=prefs.getInt("count"+k,0);
 }catch(Exception e){throw new IllegalStateException(e);}
 }
 void remember(){
 android.content.SharedPreferences.Editor e=getSharedPreferences("million360",0).edit().putString("order",deck.save());
 for(int k=0;k<3;k++)e.putInt("count"+k,deck.count[k]%120);
 e.apply();
 }
 class Game {
 Set<Integer> topics=new HashSet<>();
 String[][] questions=new String[15][];
 String[] money={"0","500","1 000","2 000","3 000","5 000","10 000","15 000","25 000","50 000","100 000","150 000","250 000","400 000","700 000","1 000 000"};
 int n=0,pick=-1,mask=0,used=0;
 String phase="intro",hint="";
 List<String> options=new ArrayList<>();
 int key(){return options.isEmpty()?-1:options.indexOf(questions[n][1]);}
 boolean playing(){return phase.equals("ask");}
 void ask(){questions[n]=deck.draw(n,topics);remember();
 options=new ArrayList<>(Arrays.asList(questions[n]).subList(1,5)); Collections.shuffle(options);
 phase="ask";pick=-1;mask=0;hint="";
 }
 void run(String a,int i){
 if(a.equals("start")&&phase.equals("intro"))ask();
 else if(a.equals("next")&&phase.equals("right")){n++;ask();}
 else if(playing()){
 if(a.equals("pick")&&i>=0&&i<4&&(mask&(1<<i))==0)pick=i;
 if(a.equals("check")&&pick>=0)phase=pick!=key()?"lost":n==14?"won":"right";
 if(a.equals("take"))phase="taken";
 if(a.equals("help")&&(i==1||i==2||i==4)&&(used&i)==0){
 used|=i;
 if(i==1){mask=15^(1<<key())^(1<<((key()+1+new Random().nextInt(3))%4));if(pick>=0&&(mask&(1<<pick))!=0)pick=-1;}
 else hint=i==2?"Помощь зала  •  Голосуем за варианты":"Звонок другу  •  Выберите помощника";
 }
 }
 }
 String line(){
 switch(phase){
 case "intro":return "15 вопросов   •   1 000 000 руб.";
 case "won":return "Победа!   1 000 000 руб.";
 case "lost":return "Выигрыш   "+money[n/5*5]+" руб.";
 case "taken":return "Забрали   "+money[n]+" руб.";
 case "right":return "Верно!   "+money[n+1]+" руб.";
 default:return "Вопрос "+(n+1)+" / 15    •    "+money[n+1]+" руб.";
 }
 }
 }

 boolean audible=true,foreground=false;
 MediaPlayer bed,cue;
 void silence(){
 if(bed!=null){bed.release();bed=null;}
 if(cue!=null){cue.release();cue=null;}
 }
 MediaPlayer playSound(String name,float level,boolean loop){
 if(!foreground||!million||!audible)return null;
 MediaPlayer player=new MediaPlayer();
 try(android.content.res.AssetFileDescriptor fd=getAssets().openFd(name+".wav")){
 player.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
 player.setLooping(loop);player.setVolume(level,level);
 player.setOnPreparedListener(p->{if((p==bed||p==cue)&&foreground&&audible&&million)p.start();});
 player.setOnErrorListener((p,a,b)->{android.util.Log.w("QuizAudio",name+" "+a+" "+b);return true;});
 player.prepareAsync();return player;
 }catch(Exception e){android.util.Log.w("QuizAudio",name,e);player.release();return null;}
 }
 void music(){
 silence();
 if(g.playing())bed=playSound("bed",g.n<5?.16f:g.n<10?.21f:.26f,true);
 else if(g.phase.equals("intro")||g.phase.equals("won"))cue=playSound("theme",.52f,false);
 else if(g.phase.equals("lost"))cue=playSound("no",.72f,false);
 else cue=playSound("yes",.56f,false);
 }
 void effect(String name){
 if(cue!=null)cue.release();
 cue=playSound(name,name.equals("help")?1f:.85f,false);
 }
 Game g=new Game();
 boolean million;
 Stage stage;
 JSONObject gameState() throws Exception{
 return new JSONObject().put("sound",audible).put("phase",g.phase).put("line",g.line()).put("hint",g.hint).put("used",g.used).put("mask",g.mask).put("pick",g.pick).put("q",g.options.isEmpty()?"":g.questions[g.n][0]).put("answers",new JSONArray(g.options)).put("key",g.key()).put("bank",g.money[g.n]);
 }
 class Stage extends View{
 Paint p=new Paint(3);
 android.graphics.drawable.Drawable winter; Stage(){super(MainActivity.this);winter=panel.getBackground().getConstantState().newDrawable().mutate();}
 void text(Canvas c,String s,float x,float y,float size,float width,int color){
 p.setColor(color);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);
 if(p.measureText(s)>width)p.setTextSize(size*width/p.measureText(s));
 c.drawText(s,x,y-(p.descent()+p.ascent())/2,p);
 }
 void box(Canvas c,float x,float y,float w,float h,int color){
 p.setColor(0xffedc577);c.drawRoundRect(x,y,x+w,y+h,28,28,p);
 p.setColor(color);c.drawRoundRect(x+3,y+3,x+w-3,y+h-3,26,26,p);
 }
 protected void onDraw(Canvas c){
 c.scale(getWidth()/1600f,getHeight()/900f);
 winter.setBounds(0,0,1600,900);
 winter.draw(c);
 
 int gold=0xffffdc89,blue=0xf0081746;
 p.setTypeface(Typeface.create("serif",3));p.setShadowLayer(7,0,4,0xff071435);
 text(c,"С Новым 2027 Годом!",503,134,74,910,gold);
 p.setTypeface(Typeface.DEFAULT_BOLD);
 text(c,g.line(),503,237,53,900,-1);
 if(g.phase.equals("intro")){
 text(c,"Кто хочет стать",505,370,78,910,-1);
 text(c,"миллионером?",505,470,97,910,gold);
 box(c,65,674,1470,135,blue);
 text(c,"Несгораемые суммы   •   5 000 руб.   и   100 000 руб.",800,742,46,1360,-1);return;}
 text(c,g.hint,500,304,33,900,gold);
 p.clearShadowLayer();
 box(c,54,365,1010,202,blue);
 String q=g.questions[g.n][0];int split=q.indexOf(" ",q.length()/2);
 text(c,q.substring(0,split),559,433,44,948,-1);
 text(c,q.substring(split+1),559,497,44,948,-1);
 for(int j=0;j<4;j++){
 if((g.mask&(1<<j))!=0)continue;
 int x=54+j%2*756,y=600+j/2*125;
 boolean reveal=!g.playing()&&!g.phase.equals("taken");
 int bg=reveal&&j==g.key()?0xff087453:g.pick==j?(reveal?0xffac2444:0xffa45504):blue;
 box(c,x,y,735,104,bg);
 text(c,"ABCD".substring(j,j+1),x+55,y+52,42,60,gold);
 text(c,g.options.get(j),x+405,y+52,42,595,-1);
 }
 }
 }

 boolean phrasesActive;
 PhraseGame phrases;
 PhraseStage phraseStage;

 class PhraseStage extends Stage {
    void wrapped(Canvas canvas, String value, int x, int centerY, int width, int height, int color, int maxSize) {
        android.text.TextPaint ink = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
        ink.setColor(color);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        android.text.StaticLayout layout;
        int size = maxSize;
        do {
            ink.setTextSize(size);
            layout = android.text.StaticLayout.Builder.obtain(value, 0, value.length(), ink, width)
                    .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false).build();
            size -= 2;
        } while (layout.getHeight() > height && size >= 18);
        canvas.save();
        canvas.translate(x, centerY - layout.getHeight() / 2f);
        layout.draw(canvas);
        canvas.restore();
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.scale(getWidth()/1600f,getHeight()/900f);
        winter.setBounds(0,0,1600,900);
        winter.draw(canvas);
        int gold = 0xffffdc89;
        p.setTypeface(Typeface.create("serif", 3));
        text(canvas, "С Новым 2027 Годом!", 503, 134, 74, 910, gold);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        text(canvas, "Закончи фразу", 503, 247, 66, 910, -1);
        boolean intro = phrases.phase.equals("intro");
        boolean summary = phrases.phase.equals("summary");
        boolean reveal = phrases.phase.equals("answer");
        box(canvas, 55, 335, 990, 360, 0xf0081746);
        if (intro || summary) {
            String title = intro ? "Продолжите фразу вслух" : "Итоги игры";
            String detail = intro ? "Кино, телевидение и реклама" :
                    "Угадано " + phrases.guessed + " из " + phrases.total;
            text(canvas, title, 550, 470, 55, 905, -1);
            text(canvas, detail, 550, 566, 40, 905, gold);
        } else {
            PhraseCatalog card = phrases.current;
            text(canvas, card.category, 550, 390, 35, 905, gold);
            wrapped(canvas, "«" + card.start + " …»", 95, reveal ? 470 : 520, 910, reveal ? 110 : 220, -1, 54);
            if (reveal) wrapped(canvas, card.end, 95, 602, 910, 140, gold, 54);
        }
        box(canvas, 55, 725, 990, 120, 0xf0081746);
        String footer = intro ? "Начните игру с пульта ведущего" :
                (!summary && (reveal || phrases.hint)) ? phrases.current.source :
                "Раунд " + phrases.round + " из " + phrases.total +
                "    •    Угадано " + phrases.guessed;
        wrapped(canvas, footer, 95, 785, 910, 90, -1, 36);
    }
 }
 class HomeStage extends Stage {
  @Override protected void onDraw(Canvas c) {
   c.scale(getWidth()/1600f,getHeight()/900f);
   winter.setBounds(0,0,1600,900);winter.draw(c);
   int gold=0xffffdc89,blue=0xe6081746,cyan=0xffa3fff0,muted=0xffc6d7eb;
   p.setTypeface(Typeface.create("serif",3));p.setShadowLayer(7,0,4,0xff071435);
   text(c,"С Новым 2027 Годом!",800,92,60,1450,gold);
   p.setTypeface(Typeface.DEFAULT_BOLD);p.clearShadowLayer();
   text(c,"НОВОГОДНИЙ КВИЗ   •   ГЛАВНОЕ МЕНЮ",800,165,30,1400,cyan);
   String[] names={"1   Угадай мелодию","2   Угадай фильм","3   Кто хочет стать миллионером","4   Закончи фразу"};
   String[] about={loading?"загрузка каталога…":music.length()+" песен  •  фрагмент "+musicSeconds+" с",
    loading?"загрузка каталога…":movies.length()+" фильмов  •  фрагмент "+filmSeconds+" с",
    "15 вопросов  •  1 000 000 руб.","500 карточек  •  угадайте концовку"};
   for(int i=0;i<4;i++){
    int x=70+i%2*755,y=215+i/2*160;
    box(c,x,y,735,135,i==mainSel?0xff8a5a16:blue);
    text(c,names[i],x+367,y+48,36,690,i==mainSel?0xffffffff:gold);
    text(c,about[i],x+367,y+99,24,680,i==mainSel?0xffffffe6:muted);
   }
   box(c,60,560,310,310,0xffffffff);
   if(qrBitmap!=null)c.drawBitmap(qrBitmap,null,new RectF(84,584,346,846),null);
   box(c,405,550,1135,285,blue);
   text(c,"ПУЛЬТ ВЕДУЩЕГО",972,604,40,1080,gold);
   text(c,tvIp.equals("127.0.0.1")?"Нет сети — QR недоступен":"http://"+link,972,668,40,1080,cyan);
   text(c,"Отсканируйте QR-код камерой телефона —",972,739,30,1080,-1);
   text(c,"откроется пульт ведущего. Телефон и ТВ — в одной сети.",972,787,28,1080,muted);
   p.setShadowLayer(5,0,3,0xcc071435);
   text(c,loading?"Загрузка каталогов с Nextcloud…":"D-pad — выбор игры   •   OK — начать   •   Назад — выход",800,862,28,1420,cyan);
  }
 }
 final Handler h=new Handler();
 static final String CLOUD="https://cloud.mrvision.ru/public.php/dav/files/NQRFiLHnTpF3LAA/";
 final String base=CLOUD+"app/";
 final String path="/"+(100000+new java.security.SecureRandom().nextInt(900000))+"/";
 String link="",tvIp="";
 ServerSocket server;
 ExecutorService workers=Executors.newFixedThreadPool(5);
 JSONArray songs=new JSONArray(), teams=new JSONArray();
 Set<String> used=new HashSet<>(), excluded=new HashSet<>();
 JSONObject song;
 MediaPlayer mp;
 TextureView video; Surface surface;
 TextView top,title,sub,score,year;
 ImageView qr;
 class Winter extends LinearLayout{
  final Paint glitter=new Paint(Paint.ANTI_ALIAS_FLAG);
  Winter(){super(MainActivity.this);setWillNotDraw(false);}
  protected void onDraw(Canvas c){
   super.onDraw(c);
   float time=SystemClock.uptimeMillis()/1000f;
   for(int i=1;i<72;i++){
    float x=((i*137)%997)/997f*getWidth()+dp(8)*(float)Math.sin(time*.7+i);
    float y=(i*89+time*(9+i%13)*getResources().getDisplayMetrics().density)%getHeight();
    glitter.setColor(Color.argb((x<getWidth()*.53f?42:112)+i%38,225,249,255));
    c.drawCircle(x,y,dp(1)*(0.45f+(i%6)*.18f),glitter);
   }
   if(isShown())postInvalidateDelayed(55);
  }
 }
 void makeQR(){
   try{
    com.google.zxing.common.BitMatrix m=new com.google.zxing.qrcode.QRCodeWriter().encode("http://"+link,com.google.zxing.BarcodeFormat.QR_CODE,222,222);
    Bitmap b=Bitmap.createBitmap(222,222,Bitmap.Config.ARGB_8888);
    for(int y=0;y<222;y++)for(int x=0;x<222;x++)b.setPixel(x,y,m.get(x,y)?0xff031546:Color.WHITE);
    qrBitmap=b;qr.setImageBitmap(b);
   }catch(Exception e){qrBitmap=null;qr.setVisibility(View.GONE);}
 }
 String lanIp(){
  try{
   android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
   if(cm!=null){
    android.net.Network net=cm.getActiveNetwork();
    if(net!=null){
     android.net.LinkProperties lp=cm.getLinkProperties(net);
     if(lp!=null)for(android.net.LinkAddress la:lp.getLinkAddresses()){
      java.net.InetAddress a=la.getAddress();
      if(a instanceof java.net.Inet4Address&&!a.isLoopbackAddress()&&!a.isLinkLocalAddress())return a.getHostAddress();
     }
    }
   }
  }catch(Exception ignored){}
  try{
   java.util.Enumeration<java.net.NetworkInterface> ns=java.net.NetworkInterface.getNetworkInterfaces();
   while(ns!=null&&ns.hasMoreElements()){
    java.net.NetworkInterface ni=ns.nextElement();
    if(!ni.isUp()||ni.isLoopback())continue;
    for(java.util.Enumeration<java.net.InetAddress> as=ni.getInetAddresses();as.hasMoreElements();){
     java.net.InetAddress a=as.nextElement();
     if(a instanceof java.net.Inet4Address&&!a.isLoopbackAddress()&&!a.isLinkLocalAddress())return a.getHostAddress();
    }
   }
  }catch(Exception ignored){}
  return "127.0.0.1";
 }
 void refreshLink(){
  tvIp=lanIp();String next=tvIp+":8139"+path;
  if(!next.equals(link)){link=next;android.util.Log.i("QuizLive","remote http://"+link);makeQR();if(homeStage!=null)homeStage.invalidate();}
 }

 LinearLayout panel;
 String mode="home",status="Загрузка каталога…";
 boolean cinema=false;
 int group=0,revision=0;
 boolean mainVisible=true;
 int mainSel=0;
 HomeStage homeStage;
 Bitmap qrBitmap;
 AlertDialog exitDialog,updateDialog;
 volatile boolean updateChecking;
 boolean updatePending,updateOffered;
 String updateTag="",updateUrl="";
 String updateApk="";
 long updateDownloadId=-1;
 BroadcastReceiver downloadReceiver;
 final String[] labels={"Все фильмы","Новогодние","Российские и СССР","Зарубежные"};
 JSONArray[] groups={new JSONArray(),new JSONArray(),new JSONArray(),new JSONArray()};
 void categorize(JSONArray list){
  movies=list;groups[0]=movies;
  for(int j=1;j<4;j++)groups[j]=new JSONArray();
  for(int j=0;j<list.length();j++){
   JSONObject f=list.optJSONObject(j);
   if(f.optBoolean("newYear"))groups[1].put(f);
   groups[f.optBoolean("domestic",f.optString("imdb").equals("-"))?2:3].put(f);
  }
  revision++;
  if(cinema){songs=groups[group];if(mode.equals("home"))choose(true);}
 }
 JSONArray totals(){
  JSONArray values=new JSONArray();
  for(JSONArray g:groups)values.put(g.length());
  return values;
 }
 
 JSONArray music=new JSONArray(),movies=new JSONArray();
 int musicSeconds=16,filmSeconds=30;
 int seconds=16,start,end,round;
 boolean ready,paused,loading=true;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(int size,String color){
 TextView t=new TextView(this);t.setGravity(17);t.setShadowLayer(5,0,3,0x99021649);t.setTextColor(Color.parseColor(color));t.setTextSize(size);t.setPadding(12,dp(3),12,dp(3));panel.addView(t,-1,-2);return t;}
 public void onCreate(Bundle b){
 super.onCreate(b);getWindow().addFlags(128);
 FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);
 video=new TextureView(this);frame.addView(video);
 panel=new Winter();panel.setOrientation(1);panel.setGravity(17);
 android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff124759,0xff08152f,0xff24163c});panel.setBackground(bg);
 try(InputStream asset=getAssets().open("winter.png")){
 panel.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(),BitmapFactory.decodeStream(asset)));
 }catch(Exception ignored){}
 int width=getResources().getDisplayMetrics().widthPixels;
 panel.setPadding((int)(width*.025),0,(int)(width*.435),dp(10));
 initDeck();frame.addView(panel);audible=getSharedPreferences("quiz",0).getBoolean("sound",true);stage=new Stage();stage.setVisibility(View.GONE);frame.addView(stage);
 phrases = new PhraseGame(PhraseCatalog.load(this), getSharedPreferences("quiz", 0));
 phraseStage = new PhraseStage();
 phraseStage.setVisibility(View.GONE);
 frame.addView(phraseStage);
 setContentView(frame);
 top=label(15,"#a3fff0");top.setTypeface(Typeface.DEFAULT_BOLD);top.setLetterSpacing(.13f);
 year=label(58,"#ffdd72");year.setText("2027");year.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));year.setIncludeFontPadding(false);year.setShadowLayer(8,0,dp(3),0xffc04036);
  title=label(45,"#fff4d6");title.setTypeface(Typeface.DEFAULT_BOLD);title.setMaxLines(3);title.setAutoSizeTextTypeUniformWithConfiguration(22,45,1,2);
  qr=new ImageView(this);panel.addView(qr,dp(108),dp(108));refreshLink();
 sub=label(21,"#ffdc84");score=label(18,"#ffffff");score.setMaxLines(7);
 score.setTypeface(Typeface.DEFAULT_BOLD);score.setPadding(dp(13),dp(8),dp(13),dp(8));
 android.graphics.drawable.GradientDrawable badge=new android.graphics.drawable.GradientDrawable();
 badge.setColor(0xbb071952);badge.setCornerRadius(dp(18));badge.setStroke(dp(1),0x66b7eeff);score.setBackground(badge);
 LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.topMargin=dp(7);score.setLayoutParams(lp);
 
  homeStage=new HomeStage();frame.addView(homeStage);
  try{
 android.content.SharedPreferences prefs=getSharedPreferences("quiz",0);
 group=Math.max(0,Math.min(3,prefs.getInt("group",0)));cinema=prefs.getBoolean("cinema",true);seconds=cinema?filmSeconds:musicSeconds;teams=new JSONArray(prefs.getString("teams","[]"));
 used.addAll(prefs.getStringSet("used",Collections.emptySet()));round=used.size();
 excluded.addAll(prefs.getStringSet("off",Collections.emptySet()));
  server=new ServerSocket(8139);
  workers.execute(()->{while(!server.isClosed())try{Socket s=server.accept();workers.execute(()->serve(s));}catch(Exception e){break;}});
  load();
  }catch(Exception e){status="Ошибка запуска пульта";loading=false;}
  draw();maybeCheckUpdate(false);ensureDownloadReceiver();}
 String read(InputStream in)throws Exception{try(Scanner sc=new Scanner(in,"UTF-8")){return sc.useDelimiter("\\A").next();}}
 JSONObject fetch(String url)throws Exception{URLConnection c=new URL(url.startsWith("http")?url:base+url).openConnection();c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","QuizLive/2.9");c.setRequestProperty("Accept","application/json");return new JSONObject(read(c.getInputStream()));}
 void choose(boolean film){
 stop();cinema=film;songs=film?groups[group]:music;seconds=film?filmSeconds:musicSeconds;
 round=0;JSONArray history=film?movies:music;for(int j=0;j<history.length();j++)if(used.contains(id(history.optJSONObject(j))))round++;
 song=null;screen("home",songs.length()==0?"Каталог недоступен":"В игре   •   "+pool().size());
 }
 void load(){loading=true;
 workers.execute(()->{
 try{
 JSONArray films=fetch(CLOUD+"video/movies/index.json").getJSONArray("films"),valid=new JSONArray();
 for(int j=0;j<films.length();j++){
 JSONObject f=films.getJSONObject(j);int year=f.optInt("year");
 if(f.optString("localVideoFile").matches("film_(?:[a-zA-Z0-9_-]{11}|ny2027_[0-9]{5})[.]mp4") &&
 (f.optString("imdb").equals("-")||(year>=1980&&year<=2026&&f.optDouble("rating",0)>=7.8)))valid.put(f);}
 h.post(()->categorize(valid));
 }catch(Exception e){h.post(()->{if(cinema){status="Нет каталога кино в Nextcloud";draw();}});}
 });
 workers.execute(()->{
 try{
 JSONArray all=fetch("songs.json").getJSONArray("songs"),list=new JSONArray();
 JSONObject state=fetch("state.json");JSONArray cuts=state.getJSONArray("cuts");
 Set<String> omit=new HashSet<>();for(int i=0;i<cuts.length();i++)omit.add(cuts.getString(i));
 for(int i=0;i<all.length();i++){JSONObject a=all.getJSONObject(i);
 if(a.optString("localVideoFile").matches("[\\w-]+\\.mp4")&&!omit.contains(a.optString("id")))list.put(a);}
 h.post(()->{music=list;revision++;loading=false;if(!cinema){songs=music;if(mode.equals("home"))choose(false);}
 if(!getSharedPreferences("quiz",0).contains("teams")&&state.optJSONArray("teams")!=null)teams=state.optJSONArray("teams");
 draw();});
 }catch(Exception e){h.post(()->{loading=false;if(!cinema)status="Каталог Nextcloud недоступен. Проверьте интернет";draw();});}
 });}
 String id(JSONObject a){return a.optString("localVideoFile");}
 ArrayList<JSONObject> pool(){ArrayList<JSONObject> p=new ArrayList<>();for(int i=0;i<songs.length();i++){JSONObject a=songs.optJSONObject(i);if(!used.contains(id(a))&&!excluded.contains(id(a)))p.add(a);}return p;}
 String name(JSONObject a){return a.optString("title")+"  ·  "+a.optString("artist");}
 void draw(){
  if(mainVisible){panel.setVisibility(View.GONE);stage.setVisibility(View.GONE);phraseStage.setVisibility(View.GONE);homeStage.setVisibility(View.VISIBLE);homeStage.invalidate();return;}
  homeStage.setVisibility(View.GONE);
  boolean k=(mode.equals("karaoke")||cinema&&mode.equals("clip"))&&ready;
 panel.setVisibility(k?View.GONE:View.VISIBLE);
 if(k)return;
 boolean home=mode.equals("home"),ans=mode.equals("answer"),fin=mode.equals("final");
 year.setVisibility(home?View.VISIBLE:View.GONE);qr.setVisibility(home?View.VISIBLE:View.GONE);
 top.setText(home?(cinema?"КИНО   •   "+labels[group].toUpperCase(java.util.Locale.ROOT):"НОВОГОДНИЙ КВИЗ"):fin?"НОВЫЙ ГОД   •   2027":(cinema?"КИНО":"МУЗЫКА")+"   /   РАУНД  "+round);
 title.setAutoSizeTextTypeUniformWithConfiguration(19,home?36:43,1,2);
 sub.setTextSize(home?15:21);
 score.setVisibility(home&&teams.length()>4||teams.length()==0&&!home?View.GONE:View.VISIBLE);
 score.setTextSize(teams.length()>6?14:18);
 title.setText(home?(cinema?"Угадай фильм":"Угадай мелодию"):fin?"Итоги игры":ans?song.optString("title"):mode.equals("clip")?(cinema?"Что за фильм?":"♫   Что за песня?"):mode.equals("wait")?"Ваши версии?":mode.equals("karaoke")?"Караоке":"Таблица очков");
 String line=home?"Пульт ведущего   •   "+link:ans?song.optString("artist"):mode.equals("clip")&&ready?(paused?"Пауза":"Слушаем  •  "+Math.max(0,(end-mp.getCurrentPosition()+999)/1000)+" с"):status;
 ArrayList<JSONObject> sorted=new ArrayList<>();for(int i=0;i<teams.length();i++)sorted.add(teams.optJSONObject(i));
 sorted.sort((a,b)->Integer.compare(b.optInt("score"),a.optInt("score")));
 StringJoiner names=new StringJoiner(teams.length()>3?"   •   ":"     •     "),winners=new StringJoiner(", ");
 for(JSONObject t:sorted){names.add(t.optString("name")+"   "+t.optInt("score"));if(t.optInt("score")==sorted.get(0).optInt("score"))winners.add(t.optString("name"));}
  sub.setText(fin&&teams.length()>0?"★   "+winners:line);
  score.setText(teams.length()==0?(home?status:""):names.toString());
 }
 void saveQuiz(){getSharedPreferences("quiz",0).edit().putInt("group",group).putBoolean("cinema",cinema).putString("teams",teams.toString()).putStringSet("used",new HashSet<>(used)).putStringSet("off",new HashSet<>(excluded)).apply();}
 void openGame(int idx){
  if(idx<0||idx>3)return;
  mainSel=idx;mainVisible=false;
  if(idx<2){
   million=false;phrasesActive=false;stage.setVisibility(View.GONE);phraseStage.setVisibility(View.GONE);
   choose(idx==1);
  }else if(idx==2){
   million=true;phrasesActive=false;phraseStage.setVisibility(View.GONE);stage.setVisibility(View.VISIBLE);
   screen("home","Миллионер");music();
  }else{
   million=false;phrasesActive=true;stage.setVisibility(View.GONE);phraseStage.setVisibility(View.VISIBLE);
   screen("home","Закончи фразу");silence();
  }
  saveQuiz();
 }
 void showMain(){
  mainVisible=true;stop();silence();
  million=false;phrasesActive=false;stage.setVisibility(View.GONE);phraseStage.setVisibility(View.GONE);
  mode="home";status="Готовы к игре";draw();
  if(updatePending)offerUpdate(updateTag,updateUrl);
 }
 void askExit(){
  if(exitDialog!=null&&exitDialog.isShowing())return;
  exitDialog=new AlertDialog.Builder(this).setTitle("Закрыть приложение?")
   .setMessage("Точно хотите закрыть приложение?")
   .setPositiveButton("Да",(d,w)->finishAndRemoveTask())
   .setNegativeButton("Нет",null).setCancelable(true).show();
  try{exitDialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();}catch(Exception ignored){}
 }
 String appVersionName(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "0";}}
 int appVersionCode(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionCode;}catch(Exception e){return 0;}}
 int versionNumber(String name){
  try{
   String s=name.trim();if(s.startsWith("v")||s.startsWith("V"))s=s.substring(1);
   String[] p=s.split("\\.");
   return Integer.parseInt(p[0])*1000+(p.length>1?Integer.parseInt(p[1].replaceAll("[^0-9].*$","")):0);
  }catch(Exception e){return 0;}
 }
 void maybeCheckUpdate(boolean force){
  long last=getSharedPreferences("quiz",0).getLong("updateLastCheck",0);
  if(!force&&last>0&&System.currentTimeMillis()-last<14L*24*3600*1000)return;
  if(updateChecking)return;
  updateChecking=true;
  workers.execute(()->{
   try{
    JSONObject rel=fetch("https://raw.githubusercontent.com/pmmihail/quizlive-tv/main/latest.json");
    String tag0=rel.optString("tag_name","");String tag=tag0.isEmpty()?rel.optString("versionName",""):tag0;
    String cur=appVersionName();
    int remoteCode=rel.optInt("versionCode",0);
    updateApk=rel.optString("apk","");
    getSharedPreferences("quiz",0).edit().putLong("updateLastCheck",System.currentTimeMillis()).apply();
    android.util.Log.i("QuizLive","update check: latest="+tag+" current="+cur+" remoteCode="+remoteCode);
    if(remoteCode>0?remoteCode>appVersionCode():versionNumber(tag)>versionNumber(cur)){
     String url=rel.optString("page",rel.optString("apk","https://github.com/pmmihail/quizlive-tv/releases/latest"));
     updateOffered=false;
     h.post(()->offerUpdate(tag,url));
    }else if(force){
     h.post(()->Toast.makeText(this,"Установлена последняя версия: "+cur,Toast.LENGTH_SHORT).show());
    }
   }catch(Exception e){
    getSharedPreferences("quiz",0).edit().putLong("updateLastCheck",System.currentTimeMillis()).apply();
    android.util.Log.w("QuizLive","update check failed",e);
    if(force)h.post(()->Toast.makeText(this,"Не удалось проверить обновления. Проверьте интернет.",Toast.LENGTH_LONG).show());
   }finally{updateChecking=false;}
  });
 }
 void offerUpdate(String tag,String url){
  updateTag=tag;updateUrl=url;updatePending=true;
  if(!mainVisible||isFinishing()||updateOffered||(updateDialog!=null&&updateDialog.isShowing()))return;
  updatePending=false;updateOffered=true;
  updateDialog=new AlertDialog.Builder(this).setTitle("Доступно обновление")
   .setMessage("В GitHub опубликована версия "+tag.replaceFirst("^[vV]","")+".\nСейчас установлена "+appVersionName()+".\n\nСкачать и установить обновление?")
   .setPositiveButton("Обновить",(d,w)->startUpdateDownload())
   .setNegativeButton("Позже",null).setCancelable(true).show();
  try{updateDialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();}catch(Exception ignored){}
 }
 void openUpdatePage(){
  try{
   Intent i=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(updateUrl));
   i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);
  }catch(Exception e){
   try{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("QuizLive update",updateUrl));}catch(Exception ignored){}
   Toast.makeText(this,"Не удалось открыть браузер. Ссылка скопирована: "+updateUrl,Toast.LENGTH_LONG).show();
  }
 }
 void startUpdateDownload(){
  if(updateApk==null||updateApk.isEmpty()){openUpdatePage();return;}
  try{
   DownloadManager dm=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
   DownloadManager.Request req=new DownloadManager.Request(android.net.Uri.parse(updateApk));
   req.setTitle("QuizLive "+updateTag);
   req.setDescription("Загрузка обновления приложения");
   req.setMimeType("application/vnd.android.package-archive");
   req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
   String fileName="QuizLive-update-"+System.currentTimeMillis()+".apk";
   req.setDestinationInExternalFilesDir(this,Environment.DIRECTORY_DOWNLOADS,fileName);
   updateDownloadId=dm.enqueue(req);
   getSharedPreferences("quiz",0).edit().putLong("updateDownloadId",updateDownloadId).putString("updateFileName",fileName).apply();
   Toast.makeText(this,"Загрузка обновления… По завершении откроется установщик",Toast.LENGTH_LONG).show();
  }catch(Exception e){
   Toast.makeText(this,"Не удалось начать загрузку. Открываю страницу обновления",Toast.LENGTH_LONG).show();
   openUpdatePage();
  }
 }
 void ensureDownloadReceiver(){
  if(downloadReceiver!=null)return;
  downloadReceiver=new BroadcastReceiver(){
   public void onReceive(Context c,Intent intent){
    long id=intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID,-1);
    if(id>0&&id==getSharedPreferences("quiz",0).getLong("updateDownloadId",-1)&&!checkDownloaded(id))
     Toast.makeText(MainActivity.this,"Загрузка обновления не завершилась. Проверьте интернет и повторите",Toast.LENGTH_LONG).show();
   }
  };
  IntentFilter filter=new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(downloadReceiver,filter,Context.RECEIVER_EXPORTED);
  else registerReceiver(downloadReceiver,filter);
 }
 boolean checkDownloaded(long id){
  if(id<=0)return false;
  SharedPreferences prefs=getSharedPreferences("quiz",0);
  if(id!=prefs.getLong("updateDownloadId",-1))return false;
  String name=prefs.getString("updateFileName","");
  File dir=getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
  File file=dir==null?null:new File(dir,name);
  if(name.isEmpty()||file==null||!file.exists()||file.length()==0)return false;
  prefs.edit().remove("updateDownloadId").remove("updateFileName").apply();
  updateDownloadId=-1;
  try{
   android.net.Uri uri=android.net.Uri.parse("content://"+UpdateFileProvider.AUTHORITY+"/"+android.net.Uri.encode(name));
   Intent i=new Intent(Intent.ACTION_VIEW);
   i.setDataAndType(uri,"application/vnd.android.package-archive");
   i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
   startActivity(i);
   return true;
  }catch(Exception e){
   Toast.makeText(this,"Откройте уведомление о загрузке, чтобы установить обновление",Toast.LENGTH_LONG).show();
   return false;
  }
 }
 void stop(){ready=paused=false;h.removeCallbacks(tick);if(mp!=null){MediaPlayer old=mp;Surface target=surface;mp=null;surface=null;new Thread(()->{try{old.release();}finally{if(target!=null)target.release();}}).start();}}
 void screen(String m,String s){stop();mode=m;status=s;draw();}
 Runnable tick=new Runnable(){public void run(){if(!ready||paused)return;if(mp.getCurrentPosition()>=end){screen("wait","Обсудите ответ");return;}draw();h.postDelayed(this,100);}};
 void play(boolean karaoke){
 screen(karaoke?"karaoke":"clip","Загрузка…");
 MediaPlayer p=mp=new MediaPlayer();
 try{
 if(karaoke||cinema){surface=new Surface(video.getSurfaceTexture());p.setSurface(surface);}
 p.setOnVideoSizeChangedListener((m,w,hgt)->{
 if(mp!=m||w<=0||hgt<=0)return;float ratio=(float)w/hgt;
 int vw=panel.getRootView().getWidth(),vh=panel.getRootView().getHeight();
 FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.min(vw,(int)(vh*ratio)),Math.min(vh,(int)(vw/ratio)),Gravity.CENTER);
 video.setLayoutParams(lp);});
 p.setOnErrorListener((m,w,x)->{if(mp==m)screen("wait","Ошибка видео • повторите или пропустите");return true;});
 p.setOnCompletionListener(m->{if(mp==m)screen(karaoke?"answer":"wait","Фрагмент завершён");});
 p.setOnPreparedListener(m->{if(mp!=m)return;
 if(cinema){end=Math.min(30000,seconds*1000);ready=true;status="Идёт кинофрагмент";draw();m.start();tick.run();}
 else if(karaoke){ready=true;status="Караоке";draw();m.start();}
 else{start=Math.min(45000,Math.max(0,(m.getDuration()-seconds*1000)/3));m.seekTo(start,MediaPlayer.SEEK_CLOSEST);}});
 p.setOnSeekCompleteListener(m->{if(mp!=m)return;end=m.getCurrentPosition()+seconds*1000;ready=true;status="Играет фрагмент";m.start();tick.run();});
  p.setDataSource(CLOUD+"video/"+(cinema?"movies/":"karaoke/")+id(song));p.prepareAsync();
 h.postDelayed(()->{if(mp==p&&!ready)screen("wait","Нет ответа от видеосервера");},15000);
 }catch(Exception e){screen("wait","Видео недоступно");}}
 String command(String action,String value)throws Exception{
  int i;try{i=Integer.parseInt(value);}catch(Exception e){i=-1;}
  if(action.equals("main"))showMain();
  else if(action.equals("updatecheck"))maybeCheckUpdate(true);
  else if(!action.isEmpty()&&!action.equals("catalog")&&!action.equals("refresh"))mainVisible=false;
  if(action.equals("quiz")){
 
 million=value.equals("million");
 phrasesActive=value.equals("phrases");
 stage.setVisibility(million?View.VISIBLE:View.GONE);
 phraseStage.setVisibility(phrasesActive?View.VISIBLE:View.GONE);
 if (phrasesActive) screen("home","Закончи фразу");
 if(million){screen("home","Миллионер");music();}else silence();
 }
 if(million&&action.startsWith("mil")){
 String before=g.phase;int usedBefore=g.used,pickBefore=g.pick;
 if(action.equals("milsound")){
 audible=!audible;getSharedPreferences("quiz",0).edit().putBoolean("sound",audible).apply();music();
 }
 if(action.equals("milreset"))g=new Game();else g.run(action.substring(3),i);
 if(!before.equals(g.phase)||action.equals("milreset"))music();
 else if(usedBefore!=g.used)effect("help");
 else if(pickBefore!=g.pick)effect("lock");
 stage.invalidate();
 }
 if (phrasesActive && action.startsWith("phrase.")) {
    phrases.command(action.substring("phrase.".length()), i);
    phraseStage.invalidate();
 }
 if((!million&&!phrasesActive)||action.equals("catalog")||Arrays.asList("add","remove","plus","minus").contains(action))switch(action){
 case "group":if(cinema&&i>=0&&i<4&&i!=group){group=i;choose(true);}break;
 case "quiz":if(cinema!=value.equals("movies"))choose(value.equals("movies"));break;
 case "preview":if(i>=0&&i<songs.length()){song=songs.getJSONObject(i);play(false);}break;
 case "catalog":return songs.toString();
 case "refresh":if(!loading)load();break;
 case "next":ArrayList<JSONObject> p=pool();if(!p.isEmpty()){song=p.get(new Random().nextInt(p.size()));used.add(id(song));round++;play(false);}else status="Нет доступных раундов";break;
 case "repeat":if(song!=null)play(false);break;
 case "answer":if(song!=null)screen("answer","Ответ");break;
 case "karaoke":if(!cinema&&song!=null)play(true);break;
 case "pause":if(ready){if(paused){mp.start();paused=false;if(mode.equals("clip"))tick.run();}else{mp.pause();paused=true;h.removeCallbacks(tick);}}break;
 case "scores":screen("scores","Текущий счёт");break;
 case "final":screen("final","Спасибо за игру!");break;
 case "home":song=null;screen("home","Готовы к игре");break;
 case "reset":used.clear();round=0;song=null;for(int j=0;j<teams.length();j++)teams.getJSONObject(j).put("score",0);screen("home","Новая игра");break;
 case "time":seconds=Math.min(cinema?30:60,Math.max(5,i));if(cinema)filmSeconds=seconds;else musicSeconds=seconds;break;
 case "add":if(teams.length()<10&&!value.trim().isEmpty()&&value.length()<=22)teams.put(new JSONObject().put("name",value.trim()).put("score",0));break;
 case "remove":teams.remove(i);break;
 case "plus":case "minus":JSONObject t=teams.getJSONObject(i);t.put("score",t.optInt("score")+(action.equals("plus")?1:-1));break;
 case "toggle":String f=id(songs.getJSONObject(i));if(!excluded.remove(f))excluded.add(f);break;
 case "all":for(int j=0;j<songs.length();j++)excluded.remove(id(songs.optJSONObject(j)));break;
 case "none":for(int j=0;j<songs.length();j++)excluded.add(id(songs.optJSONObject(j)));break;
 }
  if(!action.isEmpty()){draw();saveQuiz();}
  return new JSONObject().put("group",group).put("groups",totals()).put("revision",revision).put("phrases",phrasesActive?phrases.state():JSONObject.NULL).put("million",million?gameState():JSONObject.NULL).put("cinema",cinema).put("teams",teams).put("round",round).put("left",pool().size()).put("off",new JSONArray(excluded)).put("track",song==null?"":name(song)).put("main",mainVisible).put("mainSel",mainSel).put("status",status).put("paused",paused).put("ready",ready).put("seconds",seconds).put("count",songs.length()).put("loading",loading).toString();}
 void serve(Socket s){try(Socket socket=s){
 s.setSoTimeout(4000);BufferedReader r=new BufferedReader(new InputStreamReader(s.getInputStream(),"UTF-8"));
 String[] req=r.readLine().split(" ");boolean allow=false;
 for(String l;(l=r.readLine())!=null&&!l.isEmpty();)if(l.equalsIgnoreCase("X-Quiz: live"))allow=true;
 String mime="application/json",body="{}";int code=404;
 if(req[1].equals(path+"winter.jpg")){
 try(InputStream input=getAssets().open("winter.png")){
 Bitmap pic=BitmapFactory.decodeStream(input);
 ByteArrayOutputStream buf=new ByteArrayOutputStream();
 Bitmap.createScaledBitmap(pic,840,473,true).compress(Bitmap.CompressFormat.JPEG,88,buf);
 OutputStream stream=s.getOutputStream();stream.write(("HTTP/1.1 200 OK\r\nContent-Type: image/jpeg\r\nCache-Control: private, max-age=86400\r\nContent-Length: "+buf.size()+"\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));buf.writeTo(stream);return;}
 }
 if(req[1].equals(path)){body=read(getAssets().open("index.html"));mime="text/html";code=200;}
 else if(req[0].equals("POST")&&allow&&req[1].startsWith(path+"?")){
 String[] a=req[1].substring(path.length()+1).split("=",2);
 FutureTask<String> job=new FutureTask<>(()->command(a[0],URLDecoder.decode(a[1],"UTF-8")));h.post(job);body=job.get(5,TimeUnit.SECONDS);code=200;}
 byte[] bytes=body.getBytes("UTF-8");OutputStream out=s.getOutputStream();
 out.write(("HTTP/1.1 "+code+" OK\r\nContent-Type: "+mime+"; charset=utf-8\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\nContent-Length: "+bytes.length+"\r\n\r\n").getBytes("UTF-8"));out.write(bytes);
 }catch(Exception ignored){}}
 @Override public void onBackPressed(){if(mainVisible)askExit();else showMain();}
 @Override public boolean onKeyDown(int keyCode,KeyEvent event){
  if(mainVisible){
   boolean ok=true;
   switch(keyCode){
    case KeyEvent.KEYCODE_DPAD_LEFT:mainSel=mainSel/2*2;break;
    case KeyEvent.KEYCODE_DPAD_RIGHT:mainSel=mainSel/2*2+1;break;
    case KeyEvent.KEYCODE_DPAD_UP:mainSel=mainSel%2;break;
    case KeyEvent.KEYCODE_DPAD_DOWN:mainSel=mainSel%2+2;break;
    case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_NUMPAD_ENTER:
     if(event.getRepeatCount()==0)openGame(mainSel);break;
    case KeyEvent.KEYCODE_1:case KeyEvent.KEYCODE_NUMPAD_1:openGame(0);break;
    case KeyEvent.KEYCODE_2:case KeyEvent.KEYCODE_NUMPAD_2:openGame(1);break;
    case KeyEvent.KEYCODE_3:case KeyEvent.KEYCODE_NUMPAD_3:openGame(2);break;
    case KeyEvent.KEYCODE_4:case KeyEvent.KEYCODE_NUMPAD_4:openGame(3);break;
    default:ok=false;
   }
   if(ok){homeStage.invalidate();return true;}
  }
  return super.onKeyDown(keyCode,event);
 }
 protected void onResume(){super.onResume();foreground=true;refreshLink();if(million&&g.playing())music();}
 protected void onPause(){foreground=false;silence();super.onPause();if(mp!=null)screen("home","Воспроизведение остановлено");}
 protected void onDestroy(){if(downloadReceiver!=null){try{unregisterReceiver(downloadReceiver);}catch(Exception ignored){}downloadReceiver=null;}silence();try{if(server!=null)server.close();}catch(Exception ignored){}workers.shutdownNow();stop();super.onDestroy();}
}

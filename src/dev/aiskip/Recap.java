package dev.aiskip;

import android.app.Activity;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.*;
import android.widget.*;
import java.io.File;
import java.util.*;

/** "My year in TikTok" as a picture for stories. Counts only what this phone keeps, sends nothing. */
final class Recap {
 static final String NICK="recap_nick";
 static final class Year{int year,skips,streak,messages,chats,busiest;long saved;String friend="";
  int mine,days,row,best,night,hour=-1,voice,shared,watched;long feed;String bestDay="",author="";final int[] months=new int[12];final List<String[]> top=new ArrayList<>();}
 private Recap(){}

 /** Adds up "chat id, number of messages" rows. Only one-to-one chats can be the busiest one. Returns the other person's id. */
 static String messages(Year y,List<String[]> rows,String me){
  String best="";
  for(String[] r:rows){int n;try{n=Integer.parseInt(r[1]);}catch(RuntimeException e){continue;}if(n<=0)continue;y.messages+=n;y.chats++;String p=r[0]!=null&&r[0].startsWith("0:1:")?Streaks.peer(r[0],me):null;if(p!=null&&n>y.busiest){y.busiest=n;best=p;}}
  return best;
 }
 /** "yyyy-MM-dd, number" rows in order: months, the busiest day, days with messages and the longest run of days. */
 static void days(Year y,List<String[]> rows){
  long before=Long.MIN_VALUE;int run=0;
  for(String[] r:rows){int n,m;long at;try{n=Integer.parseInt(r[1]);m=Integer.parseInt(r[0].substring(5,7))-1;Calendar c=new GregorianCalendar(TimeZone.getTimeZone("UTC"));c.clear();c.set(Integer.parseInt(r[0].substring(0,4)),m,Integer.parseInt(r[0].substring(8,10)));at=c.getTimeInMillis()/86400000L;}catch(RuntimeException e){continue;}
   if(n<=0||m<0||m>11)continue;y.months[m]+=n;y.days++;run=at==before+1?run+1:1;before=at;y.row=Math.max(y.row,run);if(n>y.best){y.best=n;y.bestDay=r[0];}}
 }
 /** "hour, number" rows: the busiest hour and everything between midnight and six. */
 static void hours(Year y,List<String[]> rows){int most=0;for(String[] r:rows){int h,n;try{h=Integer.parseInt(r[0]);n=Integer.parseInt(r[1]);}catch(RuntimeException e){continue;}if(h<6)y.night+=n;if(n>most){most=n;y.hour=h;}}}
 private static int integer(String s){try{return Integer.parseInt(s);}catch(RuntimeException e){return 0;}}
 static final String[] MONTHS={"января","февраля","марта","апреля","мая","июня","июля","августа","сентября","октября","ноября","декабря"},EN={"January","February","March","April","May","June","July","August","September","October","November","December"};
 static String day(String d,boolean ru){try{int m=Integer.parseInt(d.substring(5,7))-1,n=Integer.parseInt(d.substring(8,10));return ru?n+" "+MONTHS[m]:EN[m]+" "+n;}catch(RuntimeException e){return "";}}
 static String messagesWord(int n,boolean ru){return ru?plural(n,"сообщение","сообщения","сообщений"):n==1?"message":"messages";}

 /** Background thread only. Parts that cannot be read stay zero and are left out of the picture. */
 static Year load(){
  Year y=new Year();Calendar now=Calendar.getInstance();y.year=Season.year(now);y.skips=SkipStats.skips();y.saved=SkipStats.savedMs();
  ClassLoader cl=Bridge.context.getClassLoader();
  try{List<Streaks.Item> all=Streaks.load(cl);if(all!=null)for(Streaks.Item i:all)if(i.kind!=Streaks.OUT)y.streak=Math.max(y.streak,i.streak);}catch(Throwable t){warn("streaks",t);}
  try{
   String me=Streaks.me(cl);Calendar from=Calendar.getInstance();from.clear();from.set(y.year,Calendar.JANUARY,1);Calendar to=(Calendar)from.clone();to.add(Calendar.YEAR,1);
   String peer=messages(y,ChatExport.msgQuery(me,"select conversation_id,count(*) from msg where created_time>=? and created_time<? and ifnull(deleted,0)=0 group by conversation_id",new String[]{Long.toString(from.getTimeInMillis()),Long.toString(to.getTimeInMillis())}),me);
   if(!peer.isEmpty())y.friend=name(me,peer);
   String since=Long.toString(from.getTimeInMillis()),till=Long.toString(to.getTimeInMillis()),where=" from msg where created_time>=? and created_time<? and ifnull(deleted,0)=0",time="created_time/1000,'unixepoch','localtime')";String[] span={since,till};
   try{
    days(y,ChatExport.msgQuery(me,"select strftime('%Y-%m-%d',"+time+" d,count(*)"+where+" group by d order by d",span));
    hours(y,ChatExport.msgQuery(me,"select strftime('%H',"+time+" h,count(*)"+where+" group by h",span));
    for(String[] r:ChatExport.msgQuery(me,"select sum(sender="+Long.parseLong(me)+"),sum(type in (17,1813)),sum(type=8 or content like '%\"aweType\":800%' or content like '%\"aweType\":801%')"+where,span)){y.mine=integer(r[0]);y.voice=integer(r[1]);y.shared=integer(r[2]);}
    for(String[] r:ChatExport.msgQuery(me,"select conversation_id,count(*) n"+where+" and conversation_id like '0:1:%' group by conversation_id order by n desc limit 5",span)){String p=Streaks.peer(r[0],me);if(p==null)continue;String who=name(me,p);y.top.add(new String[]{who.isEmpty()?I18n.t("Без имени","No name"):who,r[1]});}
   }catch(Throwable t){warn("details",t);}
  }catch(Throwable t){warn("messages",t);}
  FeedStats.save();y.watched=FeedStats.videos(y.year);y.feed=FeedStats.time(y.year);
  try{if(WatchHistory.enabled()){Calendar c=Calendar.getInstance();c.clear();c.set(y.year,Calendar.JANUARY,1);String[] w=WatchHistory.year(c.getTimeInMillis());y.watched=Math.max(y.watched,integer(w[0]));y.author=w[1];}}catch(Throwable t){warn("watched",t);}
  return y;
 }
 private static void warn(String what,Throwable t){android.util.Log.w("AISkip","Recap "+what+": "+t.getClass().getSimpleName());}
 private static String name(String me,String uid){
  File f=Bridge.context.getDatabasePath("db_im_contact-"+me);if(!f.exists())return "";
  try(SQLiteDatabase d=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor q=d.rawQuery("select UNIQUE_ID,NICK_NAME from IM_USER_BASE_INFO where UID=?",new String[]{uid})){
   if(!q.moveToNext())return "";String h=q.getString(0),n=q.getString(1);return h!=null&&!h.isEmpty()?"@"+h:n==null?"":n;
  }catch(Throwable t){warn("name",t);return "";}
 }

 static String plural(int n,String one,String few,String many){int a=n%10,b=n%100;return a==1&&b!=11?one:a>=2&&a<=4&&(b<12||b>14)?few:many;}
 static String number(int n){String s=Integer.toString(n);StringBuilder o=new StringBuilder();for(int i=0;i<s.length();i++){if(i>0&&(s.length()-i)%3==0)o.append('\u00a0');o.append(s.charAt(i));}return o.toString();}
 /** Big number and the words under it. Empty facts are skipped. */
 static List<String[]> facts(Year y,boolean nick,boolean ru){
  List<String[]> out=new ArrayList<>();
  if(y.watched>=100)out.add(new String[]{number(y.watched),ru?plural(y.watched,"ролик просмотрен","ролика просмотрено","роликов просмотрено"):"videos watched"});
  if(y.skips>0)out.add(new String[]{number(y.skips),ru?plural(y.skips,"реклама пропущена","рекламы пропущено","реклам пропущено"):y.skips==1?"ad skipped":"ads skipped"});
  if(y.saved>=60000)out.add(new String[]{SkipStats.duration(y.saved,ru),ru?"не смотрел рекламу":"of ads not watched"});
  if(y.streak>0)out.add(new String[]{number(y.streak),ru?plural(y.streak,"день","дня","дней")+" держится самый длинный огонёк":y.streak==1?"day, longest streak now":"days, longest streak now"});
  if(y.busiest>0){boolean show=nick&&!y.friend.isEmpty();out.add(new String[]{number(y.busiest),ru?plural(y.busiest,"сообщение","сообщения","сообщений")+(show?" с "+y.friend:" с одним человеком"):(y.busiest==1?"message":"messages")+(show?" with "+y.friend:" with one person")});}
  while(out.size()>4)out.remove(1);
  return out;
 }

 /** The three lines of the chats picture. */
 static List<String[]> chatFacts(Year y,boolean nick,boolean ru){
  List<String[]> out=new ArrayList<>();if(y.messages<=0)return out;int got=Math.max(0,y.messages-y.mine);
  out.add(new String[]{number(y.messages),messagesWord(y.messages,ru)+(ru?": "+number(y.mine)+" от меня, "+number(got)+" мне":": "+number(y.mine)+" from me, "+number(got)+" to me")});
  if(y.busiest>0){boolean show=nick&&!y.friend.isEmpty();out.add(new String[]{number(y.busiest),ru?(show?"из них с "+y.friend:"из них с одним человеком"):(show?"of them with "+y.friend:"of them with one person")});}
  if(y.best>0)out.add(new String[]{number(y.best),ru?"за один день, "+day(y.bestDay,true):"in one day, "+day(y.bestDay,false)});
  return out;
 }
 /** Name and value for the list under the pictures. Empty lines are left out. */
 static List<String[]> details(Year y,boolean ru){
  List<String[]> o=new ArrayList<>();if(y.messages>0){
   o.add(new String[]{ru?"Написал ты":"You wrote",number(y.mine)});o.add(new String[]{ru?"Написали тебе":"You received",number(Math.max(0,y.messages-y.mine))});
   o.add(new String[]{ru?"Чатов":"Chats",number(y.chats)});
   if(y.best>0)o.add(new String[]{ru?"Самый активный день":"Busiest day",day(y.bestDay,ru)+" · "+number(y.best)});
   if(y.hour>=0)o.add(new String[]{ru?"Чаще всего пишете":"Usual time",String.format(Locale.ROOT,"%02d:00–%02d:00",y.hour,(y.hour+1)%24)});
   if(y.days>0)o.add(new String[]{ru?"Дней с перепиской":"Days with messages",number(y.days)});
   if(y.row>1)o.add(new String[]{ru?"Дней подряд":"Days in a row",number(y.row)});
   if(y.night>0)o.add(new String[]{ru?"Ночью, с 0 до 6":"At night, 0 to 6",number(y.night)});
   if(y.voice>0)o.add(new String[]{ru?"Голосовых":"Voice messages",number(y.voice)});
   if(y.shared>0)o.add(new String[]{ru?"Роликов в чатах":"Videos in chats",number(y.shared)});
  }
  if(y.watched>0)o.add(new String[]{ru?"Посмотрел роликов":"Videos watched",number(y.watched)});
  if(!y.author.isEmpty())o.add(new String[]{ru?"Чаще всего смотрел":"Watched most","@"+y.author});
  if(y.feed>=60000)o.add(new String[]{ru?"Время в ленте":"Time in the feed",SkipStats.duration(y.feed,ru)});
  return o;
 }

 private static void fit(Canvas c,Paint p,String s,float x,float y,float size,int color,float max){p.setTextSize(size);float w=p.measureText(s);if(w>max)p.setTextSize(size*max/w);p.setColor(color);c.drawText(s,x,y,p);}
 static Bitmap draw(Year y,boolean nick){return draw(y,nick,false);}
 static Bitmap draw(Year y,boolean nick,boolean chats){
  int ink=0xFF14211D,paper=0xFFF6F3EA,lime=0xFFCDF24A,soft=0xFFA9B8B1,snow=0xFFEDF1EC;Random k=new Random(y.year);
  Bitmap b=Bitmap.createBitmap(1080,1920,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);
  Paint bold=new Paint(Paint.ANTI_ALIAS_FLAG),plain=new Paint(Paint.ANTI_ALIAS_FLAG),fill=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  bold.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));plain.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  fill.setShader(new LinearGradient(0,0,0,1700,new int[]{ink,0xFF1B2D27,0xFF2A443B},null,Shader.TileMode.CLAMP));c.drawRect(0,0,1080,1920,fill);fill.setShader(null);
  for(int i=0;i<150;i++){fill.setColor(0xFFFFFF|(40+k.nextInt(110))<<24);float x=k.nextInt(1080),h=230+k.nextInt(1370),r=2+k.nextFloat()*5;if(x>70&&x<960&&h>290&&h<1420)continue;c.drawCircle(x,h,r,fill);} // nothing falls on the text
  Bitmap[] f={Winter.flakeBitmap(0,26,snow),Winter.flakeBitmap(1,40,snow),Winter.flakeBitmap(1,64,snow)};
  float[][] at={{950,430,2},{790,330,0},{1015,640,0},{860,570,1},{1020,840,1},{1012,1010,2},{1030,1230,0},{1000,1340,1},{700,250,0},{38,700,0},{36,1130,0}};
  for(float[] a:at){Bitmap s=f[(int)a[2]];fill.setAlpha(120+k.nextInt(100));c.save();c.rotate(k.nextInt(60),a[0],a[1]);c.drawBitmap(s,a[0]-s.getWidth()/2f,a[1]-s.getHeight()/2f,fill);c.restore();}for(Bitmap s:f)s.recycle();
  Path hill=new Path();hill.moveTo(0,1610);hill.cubicTo(260,1500,520,1640,1080,1500);hill.lineTo(1080,1920);hill.lineTo(0,1920);hill.close();fill.setColor(0xFF9FB3A9);c.drawPath(hill,fill);
  if(!chats){Winter.tree(c,fill,900,1590,210,0xFF1F4A3C,snow);Winter.tree(c,fill,1010,1600,160,0xFF183D32,snow);Winter.tree(c,fill,775,1610,130,0xFF183D32,snow);}
  hill.reset();hill.moveTo(0,1690);hill.cubicTo(330,1560,640,1690,1080,1580);hill.lineTo(1080,1920);hill.lineTo(0,1920);hill.close();fill.setColor(snow);c.drawPath(hill,fill);
  Winter.garland(c,fill,1080,70,27,4,0,0xFF4B6B66);
  fit(c,plain,chats?I18n.t("Мои переписки за","My chats in"):I18n.t("Мой TikTok за","My TikTok in"),90,360,68,paper,900);fit(c,bold,Integer.toString(y.year),80,580,250,lime,900);
  List<String[]> rows=chats?chatFacts(y,nick,I18n.ru()):facts(y,nick,I18n.ru());int n=Math.max(1,rows.size());float step=n==1?0:Math.min(n==2?380:280,((chats?1170:1300)-800)/(float)(n-1)),big=n>3?108:chats?120:n==3?150:180,top=n==1?960:n==2?860:760+big*.35f;
  for(String[] r:rows){fit(c,bold,r[0],88,top,big,paper,900);fit(c,plain,r[1],92,top+big*.52f,big*.36f,soft,870);top+=step;}
  if(chats){ // One bar per month, the fullest one is lit.
   int most=1,lit=0;for(int i=0;i<12;i++)if(y.months[i]>most||i==0){most=Math.max(1,y.months[i]);lit=i;}
   String names=I18n.ru()?"ЯФМАМИИАСОНД":"JFMAMJJASOND";plain.setTextAlign(Paint.Align.CENTER);
   for(int i=0;i<12;i++){float x=90+i*76,h=y.months[i]==0?6:Math.max(12,170f*y.months[i]/most);fill.setColor(i==lit?lime:0xFF5B7469);c.drawRoundRect(x,1450-h,x+52,1450,8,8,fill);fit(c,plain,names.substring(i,i+1),x+26,1492,30,soft,60);}
   plain.setTextAlign(Paint.Align.LEFT);}
  // The mod's own mark: a video timeline with the cut-out ads.
  fill.setColor(0xFFC9D3CC);c.drawRoundRect(90,1700,640,1714,7,7,fill);fill.setColor(0xFF14211D);c.drawRoundRect(90,1700,400,1714,7,7,fill);fill.setColor(0xFF7FA600);for(float x:new float[]{170,300,500})c.drawRect(x,1694,x+44,1720,fill);fill.setColor(0xFF14211D);c.drawCircle(400,1707,17,fill);
  fit(c,bold,"FraxTok",90,1810,92,0xFF14211D,500);fit(c,plain,"t.me/fraxtok",92,1868,44,0xFF55675F,900);
  return b;
 }

 static void page(Activity a,Object theme,LinearLayout body)throws Exception{
  TextView wait=new TextView(a);wait.setText(I18n.t("Считаю…","Counting…"));wait.setTextSize(15);wait.setTextColor(0xFF858585);int d=Bridge.dp(a,1);wait.setPadding(16*d,40*d,16*d,24*d);body.addView(wait);
  ImageView view=new ImageView(a);view.setAdjustViewBounds(true);view.setOutlineProvider(new android.view.ViewOutlineProvider(){@Override public void getOutline(android.view.View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),Bridge.dp(a,18));}});view.setClipToOutline(true);view.setVisibility(android.view.View.GONE);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,380*d);p.gravity=android.view.Gravity.CENTER_HORIZONTAL;p.topMargin=26*d;p.bottomMargin=14*d;body.addView(view,p);
  final ImageView second=new ImageView(a);second.setAdjustViewBounds(true);second.setOutlineProvider(view.getOutlineProvider());second.setClipToOutline(true);
  final Year[] year={null};Runnable redraw=()->{if(year[0]==null)return;boolean nick=Bridge.prefs.getBoolean(NICK,false);view.setImageBitmap(draw(year[0],nick));if(year[0].messages>0)second.setImageBitmap(draw(year[0],nick,true));};
  LinearLayout more=new LinearLayout(a);more.setOrientation(LinearLayout.VERTICAL);
  LinearLayout card=ModUi.card(theme);body.addView(card);
  card.addView(ModUi.row(theme,"ic_share",I18n.t("Поделиться картинкой","Share the picture"),null,()->{
   if(year[0]==null||facts(year[0],false,true).isEmpty()){Toast.makeText(a,I18n.t("Пока нечего показать","Nothing to show yet"),Toast.LENGTH_SHORT).show();return;}
   SavedCard.send(a,()->draw(year[0],Bridge.prefs.getBoolean(NICK,false)),()->Toast.makeText(a,I18n.t("Не получилось сохранить картинку","Could not save the picture"),Toast.LENGTH_LONG).show());}));
  card.addView(ModUi.quiet(theme,I18n.t("Показывать ник друга","Show the friend's name"),"ic_eye_closed",NICK,false,redraw));
  card.addView(ModUi.quiet(theme,I18n.t("Снег и гирлянда в меню","Snow and lights in the menu"),"ic_star",Season.SNOW,true,()->{Season.decorate(a.findViewById(android.R.id.content),ModUi.inset(a));Season.decorate(body.getRootView().findViewById(android.R.id.content),ModUi.inset(a));}));
  body.addView(more);
  ModUi.note(a,theme,body,I18n.t("Считается на телефоне и никуда не отправляется. Сообщения берутся только те, что хранятся на этом телефоне, реклама — с установки FraxTok, ролики — с версии 45.","Counted on the phone, nothing is sent. Only messages kept on this phone are counted, and ads since FraxTok was installed, videos since version 45."));
  Thread t=new Thread(()->{Year y=load();Bridge.MAIN.post(()->{if(a.isFinishing())return;year[0]=y;if(facts(y,false,true).isEmpty()){wait.setText(I18n.t("Пока нечего показать: реклам ещё не пропускалось, а чаты не открыты.","Nothing to show yet: no ads skipped and chats not opened."));return;}wait.setVisibility(android.view.View.GONE);view.setVisibility(android.view.View.VISIBLE);redraw.run();try{chats(a,theme,more,second,y);}catch(Throwable x){warn("list",x);}});},"FraxTok-recap");t.setDaemon(true);t.start();
 }
 private static void chats(Activity a,Object theme,LinearLayout into,ImageView picture,Year y)throws Exception{
  int d=Bridge.dp(a,1);
  if(y.messages>0){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,380*d);p.gravity=android.view.Gravity.CENTER_HORIZONTAL;p.topMargin=24*d;p.bottomMargin=16*d;into.addView(picture,p);
   LinearLayout share=ModUi.card(theme);share.addView(ModUi.row(theme,"ic_share",I18n.t("Поделиться переписками","Share the chats picture"),null,()->SavedCard.send(a,()->draw(y,Bridge.prefs.getBoolean(NICK,false),true),()->Toast.makeText(a,I18n.t("Не получилось сохранить картинку","Could not save the picture"),Toast.LENGTH_LONG).show())));into.addView(share);}
  List<String[]> all=details(y,I18n.ru());if(!all.isEmpty()){ModUi.note(a,theme,into,I18n.t("Подробнее","Details"));table(a,theme,into,all);}
  if(!y.top.isEmpty()){List<String[]> top=new ArrayList<>();for(String[] r:y.top)top.add(new String[]{r[0],number(integer(r[1]))});ModUi.note(a,theme,into,I18n.t("С кем больше всего сообщений. На картинки этот список не попадает","People you message most. This list is not on the pictures"));table(a,theme,into,top);}
 }
 private static void table(Activity a,Object theme,LinearLayout into,List<String[]> rows)throws Exception{
  int d=Bridge.dp(a,1);LinearLayout card=ModUi.card(theme);card.setPadding(0,8*d,0,8*d);
  for(String[] r:rows){LinearLayout line=new LinearLayout(a);line.setGravity(android.view.Gravity.CENTER_VERTICAL);line.setPadding(16*d,0,16*d,0);
   TextView name=new TextView(a);name.setText(r[0]);name.setTextSize(15);name.setTextColor(ModUi.textColor(theme));name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);line.addView(name,new LinearLayout.LayoutParams(0,-2,1));
   TextView value=new TextView(a);value.setText(r[1]);value.setTextSize(15);value.setTextColor(0xFF858585);value.setFontFeatureSettings("tnum");value.setPadding(12*d,0,0,0);line.addView(value);
   card.addView(line,new LinearLayout.LayoutParams(-1,40*d));}
  into.addView(card);
 }
}

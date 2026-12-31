package dev.aiskip;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.Method;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import top.canyie.pine.*;
import top.canyie.pine.callback.MethodHook;

/** What the "Friends" button opens: TikTok's own tab, or videos and stories of people you may know. */
final class Friends {
 static final String KEY="friends_button";
 static final int OWN=0,VIDEOS=1,STORIES=2;
 private static final int PEOPLE=20,EACH=3,WANTED=36;
 static final class Video{String id="",author="",cover="";long time;}
 static final class Person{String uid="",sec="",handle="",name="",avatar="";boolean story;}
 private static final ExecutorService net=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r,"FraxTok-friends");t.setDaemon(true);return t;});
 private static final class Pictures{static final LruCache<String,Bitmap> kept=new LruCache<String,Bitmap>(12*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};}
 private static volatile boolean pass;
 /** The last answer, so that the button returns to the list after a video. Main thread only. */
 private static List<Person> keptPeople;private static List<Video> keptVideos;private static long keptAt;private static int keptScroll;
 private Friends(){}
 static int mode(){int m=Bridge.prefs==null?0:Bridge.prefs.getInt(KEY,0);return m==VIDEOS||m==STORIES?m:OWN;}
 static String modeName(int m){return m==VIDEOS?I18n.t("Ролики знакомых","Videos of people you may know"):m==STORIES?I18n.t("Истории знакомых","Stories of people you may know"):I18n.t("Друзья, как в TikTok","Friends, as in TikTok");}

 static void install(ClassLoader cl){
  try{
   Method click=Class.forName("com.ss.android.ugc.aweme.tab.FriendsTabProtocol",false,cl).getDeclaredMethod("LJII",Context.class);
   Pine.hook(click,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){
    if(pass||mode()==OWN)return;Activity a=Bridge.recoverActivity();if(a==null||a.isFinishing())return;
    final Object tab=f.thisObject,context=f.args[0];f.setResult(null);
    Bridge.MAIN.post(()->{try{open(a,mode(),()->{pass=true;try{click.setAccessible(true);click.invoke(tab,context);}catch(Throwable t){warn("tab",t);}finally{pass=false;}});}catch(Throwable t){warn("page",t);}});
   }});
   android.util.Log.i("AISkip","Friends button installed");
  }catch(Throwable t){warn("button",t);}
 }
 private static void warn(String what,Throwable t){Throwable c=t.getCause()==null?t:t.getCause();android.util.Log.w("AISkip","Friends "+what+": "+c.getClass().getSimpleName()+(c.getMessage()==null||c.getMessage().length()>40?"":" "+c.getMessage()));}

 /** Row for the feed settings. */
 static void choose(Activity a,Runnable done){
  String[] names={modeName(0),modeName(1),modeName(2)};
  new AlertDialog.Builder(a).setTitle(I18n.t("Кнопка «Друзья» открывает","The Friends button opens")).setSingleChoiceItems(names,mode(),(d,i)->{Bridge.prefs.edit().putInt(KEY,i).apply();d.dismiss();done.run();}).show();
 }

 // ---- data, background threads only
 private static String text(Object o,String getter){try{Object v=o==null?null:Bridge.call(o,getter);return v==null?"":v.toString();}catch(Throwable t){return "";}}
 private static String url(Object image){try{Object l=image==null?null:Bridge.call(image,"getUrlList");if(!(l instanceof List))return "";return pick((List<?>)l);}catch(Throwable t){return "";}}
 /** The first https address, a jpeg or webp one if there is a choice. */
 static String pick(List<?> urls){String any="";for(Object o:urls){String s=String.valueOf(o);if(!s.startsWith("https://"))continue;if(s.contains(".jpeg")||s.contains(".webp")||s.contains(".jpg"))return s;if(any.isEmpty())any=s;}return any;}
 private static Object api()throws Exception{java.lang.reflect.Field f=Class.forName("com.ss.android.ugc.aweme.relation.api.MafUserApiService",true,Bridge.context.getClassLoader()).getDeclaredField("LIZIZ");f.setAccessible(true);return f.get(null);}
 private static Method method(Object api,String name,int count)throws Exception{for(Method m:api.getClass().getDeclaredMethods())if(m.getName().equals(name)&&m.getParameterTypes().length==count){m.setAccessible(true);return m;}throw new NoSuchMethodException(name);}
 static List<Person> people(Object api)throws Exception{
  Object r=Followers.await(method(api,"LIZIZ",12).invoke(api,5,PEOPLE,null,null,null,null,null,null,0,false,null,null));
  List<Person> out=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(String list:new String[]{"userList","depUserList"}){Object v;try{v=Followers.field(r,list);}catch(NoSuchFieldException e){continue;}if(!(v instanceof List))continue;
   for(Object u:(List<?>)v){Person p=new Person();p.uid=text(u,"getUid");p.sec=text(u,"getSecUid");if(p.uid.isEmpty()||p.sec.isEmpty()||!seen.add(p.uid))continue;p.handle=text(u,"getUniqueId");p.name=text(u,"getNickname");if(p.name.isEmpty())p.name=p.handle;
    try{p.avatar=url(Bridge.call(u,"getAvatarThumb"));}catch(Throwable ignored){}try{p.story=((Number)Bridge.call(u,"getStoryStatus")).intValue()>0;}catch(Throwable ignored){}out.add(p);}}
  android.util.Log.i("AISkip","Friends people="+out.size());return out;
 }
 /** The request TikTok makes when a profile opens. */
 private static Method posts()throws Exception{for(Method m:Class.forName("X.08yN",true,Bridge.context.getClassLoader()).getDeclaredMethods())if(m.getName().equals("LJFF")&&m.getParameterTypes().length==16&&m.getReturnType().getSimpleName().equals("FeedItemList")){m.setAccessible(true);return m;}throw new NoSuchMethodException("posts");}
 private static List<Video> videos(Person p){
  List<Video> out=new ArrayList<>();
  try{
   Method posts=posts();Object headers=posts.getParameterTypes()[10].getDeclaredConstructor().newInstance();Object r=posts.invoke(null,false,p.uid,p.sec,0,0L,6,null,0,0,0,headers,"",false,"others_homepage",null,0),v=r==null?null:Bridge.call(r,"getItems");if(!(v instanceof List))return out;
   for(Object w:(List<?>)v){Video x=new Video();x.id=text(w,"getAid");x.author=p.handle;if(!x.id.matches("[0-9]{5,25}"))continue;try{x.time=((Number)Bridge.call(w,"getCreateTime")).longValue();}catch(Throwable ignored){}
    try{x.cover=url(Bridge.call(Bridge.call(w,"getVideo"),"getCover"));}catch(Throwable ignored){}out.add(x);if(out.size()>=EACH)break;}
  }catch(Throwable t){warn("videos",t);}
  return out;
 }
 /** One video from each person in turn, so nobody fills the whole screen. */
 static List<Video> mix(List<List<Video>> all){List<Video> out=new ArrayList<>();Set<String> ids=new HashSet<>();for(int i=0;i<EACH;i++)for(List<Video> one:all)if(i<one.size()&&out.size()<WANTED&&ids.add(one.get(i).id))out.add(one.get(i));return out;}
 private static Bitmap picture(String address,int side)throws IOException{
  Bitmap ready=Pictures.kept.get(address);if(ready!=null)return ready;
  HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(8000);c.setReadTimeout(8000);
  try(InputStream in=c.getInputStream()){ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while((n=in.read(b))>0){o.write(b,0,n);if(o.size()>3000000)return null;}byte[] raw=o.toByteArray();
   BitmapFactory.Options s=new BitmapFactory.Options();s.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(raw,0,raw.length,s);s.inSampleSize=1;while(s.outWidth/(s.inSampleSize*2)>=side)s.inSampleSize*=2;s.inJustDecodeBounds=false;s.inPreferredConfig=Bitmap.Config.RGB_565;
   Bitmap made=BitmapFactory.decodeByteArray(raw,0,raw.length,s);if(made!=null)Pictures.kept.put(address,made);return made;
  }finally{c.disconnect();}
 }
 private static void show(ImageView v,String address,int side){if(address.isEmpty())return;v.setTag(address);net.execute(()->{try{Bitmap b=picture(address,side);if(b!=null)Bridge.MAIN.post(()->{if(address.equals(v.getTag()))v.setImageBitmap(b);});}catch(Throwable ignored){}});}

 // ---- screen
 private static final int BACK=0xFF141415,RAISED=0xFF232325,INK=0xFFEDEDED,SOFT=0xFFA1A1A6,LIME=0xFFCDF24A;
 private static GradientDrawable round(int color,int r){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(r);return g;}
 private static TextView label(Context c,String s,int size,int color,boolean strong){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(strong?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return t;}
 static void open(Activity a,int first,Runnable own){
  int d=Bridge.dp(a,1);Dialog w=new Dialog(a,android.R.style.Theme_Black_NoTitleBar);
  LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BACK);
  LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);head.setPadding(16*d,12*d,8*d,4*d);
  head.addView(label(a,I18n.t("Вероятные знакомые","People you may know"),22,INK,true),new LinearLayout.LayoutParams(0,-2,1));
  TextView close=label(a,"✕",20,SOFT,false);close.setGravity(Gravity.CENTER);close.setContentDescription(I18n.t("Закрыть","Close"));close.setOnClickListener(v->w.dismiss());head.addView(close,new LinearLayout.LayoutParams(48*d,48*d));root.addView(head);
  LinearLayout tabs=new LinearLayout(a);tabs.setPadding(16*d,4*d,16*d,12*d);root.addView(tabs);
  ScrollView scroll=new ScrollView(a);LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(0,0,0,24*d);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  final TextView[] pills=new TextView[3];final int[] now={0};final List<Person>[] known=new List[1];final List<Video>[] ready=new List[1];
  final Runnable[] draw={null};
  String[] names={I18n.t("Ролики","Videos"),I18n.t("Истории","Stories"),I18n.t("Друзья","Friends")};
  for(int i=0;i<3;i++){final int at=i;TextView p=pills[i]=label(a,names[i],15,INK,true);p.setGravity(Gravity.CENTER);p.setPadding(16*d,0,16*d,0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,40*d);if(i>0)lp.leftMargin=8*d;tabs.addView(p,lp);
   p.setOnClickListener(v->{if(at==2){w.dismiss();own.run();return;}now[0]=at+1;scroll.scrollTo(0,0);draw[0].run();});}
  draw[0]=()->{
   for(int i=0;i<3;i++){boolean on=i==now[0]-1;pills[i].setBackground(round(on?LIME:RAISED,10*d));pills[i].setTextColor(on?0xFF14211D:INK);}
   body.removeAllViews();
   if(known[0]==null||now[0]==VIDEOS&&ready[0]==null){note(a,body,I18n.t("Загружаю…","Loading…"));return;}
   if(now[0]==VIDEOS)grid(a,body,ready[0],id->{keptScroll=scroll.getScrollY();w.dismiss();WatchHistory.open(a,id);});else stories(a,body,known[0]);
  };
  boolean fresh=keptVideos!=null&&!keptVideos.isEmpty()&&SystemClock.elapsedRealtime()-keptAt<600000;if(fresh){known[0]=keptPeople;ready[0]=keptVideos;}
  now[0]=first==STORIES?STORIES:VIDEOS;draw[0].run();if(fresh&&now[0]==VIDEOS)scroll.post(()->scroll.scrollTo(0,keptScroll));
  w.setContentView(root);Window win=w.getWindow();if(win!=null){win.setLayout(-1,-1);win.setStatusBarColor(BACK);win.setNavigationBarColor(BACK);}root.setFitsSystemWindows(true);w.show();if(fresh)return;
  net.execute(()->{
   String problem="";try{
    Object api=api();List<Person> all=people(api);Bridge.MAIN.post(()->{known[0]=all;if(w.isShowing())draw[0].run();});
    // One person after another, so the other threads stay free for pictures.
    List<List<Video>> parts=new ArrayList<>();int asked=0;
    for(Person p:all){if(!w.isShowing()||asked>=12)break;asked++;List<Video> v=videos(p);if(!v.isEmpty())parts.add(v);if(asked%4==0){List<Video> some=mix(parts);if(!some.isEmpty())Bridge.MAIN.post(()->{ready[0]=some;if(w.isShowing()&&now[0]==VIDEOS)draw[0].run();});}}
    List<Video> done=mix(parts);android.util.Log.i("AISkip","Friends videos="+done.size());Bridge.MAIN.post(()->{keptPeople=all;keptVideos=done;keptAt=SystemClock.elapsedRealtime();keptScroll=0;ready[0]=done;if(w.isShowing()&&now[0]==VIDEOS)draw[0].run();});
   }catch(Throwable t){warn("load",t);Bridge.MAIN.post(()->{if(!w.isShowing())return;body.removeAllViews();note(a,body,I18n.t("Не получилось загрузить. Проверь интернет и открой ещё раз","Could not load. Check the connection and open it again"));});}
  });
 }
 private static void note(Activity a,LinearLayout body,String s){int d=Bridge.dp(a,1);TextView t=label(a,s,15,SOFT,false);t.setPadding(16*d,24*d,16*d,0);body.addView(t);}
 private static void go(Activity a,String uri){try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(uri)).setPackage(a.getPackageName()));}catch(Throwable t){Toast.makeText(a,I18n.t("Не удалось открыть","Could not open"),Toast.LENGTH_SHORT).show();}}
 private static void grid(Activity a,LinearLayout body,List<Video> list,java.util.function.Consumer<String> play){
  if(list.isEmpty()){note(a,body,I18n.t("TikTok не прислал роликов. Посмотри вкладку «Истории» или зайди позже","TikTok sent no videos. See Stories or come back later"));return;}
  int d=Bridge.dp(a,1),gap=2*d,wide=(a.getResources().getDisplayMetrics().widthPixels-2*gap)/3;LinearLayout row=null;
  for(int i=0;i<list.size();i++){final Video v=list.get(i);if(i%3==0){row=new LinearLayout(a);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,wide*4/3);rp.bottomMargin=gap;body.addView(row,rp);}
   FrameLayout cell=new FrameLayout(a);cell.setBackgroundColor(RAISED);ImageView pic=new ImageView(a);pic.setScaleType(ImageView.ScaleType.CENTER_CROP);cell.addView(pic,new FrameLayout.LayoutParams(-1,-1));show(pic,v.cover,wide);
   TextView who=label(a,"@"+v.author,12,0xFFFFFFFF,true);who.setSingleLine();who.setEllipsize(android.text.TextUtils.TruncateAt.END);who.setPadding(8*d,16*d,8*d,8*d);who.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0,0xB0000000}));cell.addView(who,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
   cell.setContentDescription(I18n.t("Ролик @","Video by @")+v.author);cell.setOnClickListener(x->play.accept(v.id));
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(wide,-1);if(i%3>0)cp.leftMargin=gap;row.addView(cell,cp);}
 }
 private static void stories(Activity a,LinearLayout body,List<Person> all){
  List<Person> list=new ArrayList<>();for(Person p:all)if(p.story)list.add(p);
  if(list.isEmpty()){note(a,body,I18n.t("Сейчас ни у кого из вероятных знакомых нет истории","None of the people you may know has a story right now"));return;}
  note(a,body,I18n.t("Откроется профиль, история запускается нажатием на аватар","The profile opens, tap the avatar to play the story"));int d=Bridge.dp(a,1);
  for(Person p:list){LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(16*d,0,16*d,0);
   FrameLayout ring=new FrameLayout(a);GradientDrawable line=round(0,28*d);line.setStroke(2*d,LIME);ring.setBackground(line);ImageView pic=new ImageView(a);pic.setScaleType(ImageView.ScaleType.CENTER_CROP);pic.setBackground(round(RAISED,24*d));pic.setClipToOutline(true);FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(48*d,48*d,Gravity.CENTER);ring.addView(pic,ip);show(pic,p.avatar,48*d);row.addView(ring,new LinearLayout.LayoutParams(56*d,56*d));
   LinearLayout words=new LinearLayout(a);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(12*d,0,0,0);words.addView(label(a,p.name,16,INK,true));words.addView(label(a,"@"+p.handle,14,SOFT,false));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
   row.setOnClickListener(v->go(a,"https://www.tiktok.com/@"+p.handle));body.addView(row,new LinearLayout.LayoutParams(-1,72*d));}
 }
}

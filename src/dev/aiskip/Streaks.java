package dev.aiskip;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.lang.reflect.*;
import java.text.SimpleDateFormat;
import java.util.*;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/**
 * Time left next to a streak flame, and a page with every streak by its nearest deadline.
 * TikTok already keeps the server's deadlines for each chat (StreakData): the flame turns grey at activeBefore, goes
 * out at endAt and can be restored until restoreAvailableTime. Only that local data is read, nothing is requested or
 * written. When there is no deadline in the data, nothing is shown.
 */
final class Streaks {
 static final String PREF="streak_timer";
 static final int NONE=0,GREY=1,OUT=2,ACTIVE=3;
 private static final String TAG="fraxtok-streak-left",DATA="com.ss.android.ugc.aweme.im.streak.api.StreakData";
 /** Badge controllers with a visible label. Main thread only. */
 private static final Map<Object,Integer> live=new WeakHashMap<>();
 private static boolean installed,ticking,failed;
 private static Field fScene,fBadge,fSize,fUnread,fVisible,fConv,fNumber;
 private static Field dStreak,dUsers,dStart,dActive,dEnd,dRestore,dCount,dLevel,dConv,dCreate;
 private static Method update,makeBadge,setStyle,cached;private static Object grey;
 private Streaks(){}

 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(PREF,true);}
 private static Field f(Class<?> c,String name)throws Exception{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}

 private static void fields(ClassLoader cl)throws Exception{
  if(dCreate!=null)return;Class<?> d=Class.forName(DATA,false,cl);
  dStreak=f(d,"streak");dUsers=f(d,"userStreak");dStart=f(d,"activeStart");dActive=f(d,"activeBefore");dEnd=f(d,"endAt");dRestore=f(d,"restoreAvailableTime");dCount=f(d,"remainRestoreCnt");dLevel=f(d,"level");dConv=f(d,"convId");dCreate=f(d,"createTime");
 }

 static synchronized void install(ClassLoader cl){
  if(update!=null)return;
  try{
   fields(cl);Class<?> data=Class.forName(DATA,false,cl),handler=Class.forName("X.0I0B",true,cl),badge=Class.forName("X.1S1X",true,cl),style=Class.forName("X.0I1J",true,cl);
   Method u=handler.getDeclaredMethod("LJIIIZ",data,boolean.class);makeBadge=handler.getDeclaredMethod("LJFF");makeBadge.setAccessible(true);u.setAccessible(true);
   if(u.getReturnType()!=void.class||makeBadge.getReturnType()!=badge||!LinearLayout.class.isAssignableFrom(badge))throw new NoSuchMethodException("badge");
   setStyle=badge.getDeclaredMethod("LJ",badge,style,int.class,int.class,boolean.class,boolean.class,boolean.class,boolean.class,int.class);setStyle.setAccessible(true);
   for(Object e:style.getEnumConstants())if(((Enum<?>)e).name().equals("GREY"))grey=e;
   fScene=f(handler,"LLJJIJI");fBadge=f(handler,"LLJJL");fSize=f(handler,"LLJJJIL");fUnread=f(handler,"LLJJJJ");fVisible=f(handler,"LLJJJ");fConv=f(handler,"LLJJIJIL");fNumber=f(badge,"LLJJIJI");
   cached=Class.forName("X.0DhE",false,cl).getDeclaredMethod("LJ",String.class);cached.setAccessible(true);
   update=u;fake=ImDb.test("streak");
   // TikTok calls this method on the main thread only: installing there means no call can land on a half-made hook.
   Bridge.MAIN.post(()->{if(installed)return;installed=true;try{
    Pine.hook(u,new MethodHook(){@Override public void beforeCall(Pine.CallFrame c){try{unhide(c.thisObject);}catch(Throwable t){warn(t);}if(fake)try{c.args[0]=sample(String.valueOf(fConv.get(c.thisObject)));}catch(Throwable t){warn(t);}}@Override public void afterCall(Pine.CallFrame c){try{render(c.thisObject,c.args[0]);}catch(Throwable t){warn(t);}}});
    android.util.Log.i("AISkip","Streak timer installed");
   }catch(Throwable t){warn(t);}});
  }catch(Throwable t){android.util.Log.w("AISkip","Streak timer unavailable: "+t.getClass().getSimpleName()+" "+t.getMessage());}
 }
 /** adb shell setprop debug.fraxtok.export streak: made-up deadlines, to check the look on an account without streaks. */
 private static boolean fake;
 private static Object sample(String conv)throws Exception{
  Class<?> d=dStreak.getDeclaringClass(),unsafe=Class.forName("sun.misc.Unsafe");Object o=unsafe.getMethod("allocateInstance",Class.class).invoke(f(unsafe,"theUnsafe").get(null),d);
  long now=System.currentTimeMillis()/1000;int k=Math.abs(conv.hashCode())%4;
  dStreak.setInt(o,12+k*37);dUsers.set(o,new ArrayList<>());dLevel.set(o,1);dConv.set(o,conv);dCreate.setLong(o,now*1000);dStart.setLong(o,now-90000);
  dActive.setLong(o,k==0?now+30000:now-600);dEnd.setLong(o,k==0?now+90000:k==1?now+5*3600+60:k==2?now+41*60:now-3600);dRestore.setLong(o,now+31*3600+60);dCount.setInt(o,2);return o;
 }
 private static void warn(Throwable t){if(failed)return;failed=true;if(t instanceof InvocationTargetException&&t.getCause()!=null)t=t.getCause();android.util.Log.w("AISkip","Streak timer: "+t.getClass().getSimpleName()+" "+t.getMessage());}

 /** The same comparisons TikTok makes, all in seconds. Returns {kind, seconds left}. */
 static long[] state(int streak,boolean users,long start,long activeBefore,long end,long restoreUntil,int restores,long now){
  if(streak<=0||!users||end<=0)return new long[]{NONE,0};
  if(now>=end)return restores>0&&restoreUntil>now?new long[]{OUT,restoreUntil-now}:new long[]{NONE,0};
  if(now>=activeBefore)return new long[]{GREY,end-now};
  return start<=now?new long[]{ACTIVE,end-now}:new long[]{NONE,0};
 }
 private static long[] state(Object d)throws Exception{
  if(d==null)return new long[]{NONE,0};
  return state(dStreak.getInt(d),dUsers.get(d)!=null,dStart.getLong(d),dActive.getLong(d),dEnd.getLong(d),dRestore.getLong(d),dCount.getInt(d),System.currentTimeMillis()/1000);
 }
 /** Rounded down, so nobody thinks there is more time than there is. */
 static String left(long seconds){
  if(seconds>=3600)return seconds/3600+I18n.t(" ч"," h");
  return Math.max(1,seconds/60)+I18n.t(" мин"," min");
 }

 /** Rows are recycled, so the label and the dimming are reset on every update. */
 private static void render(Object h,Object d)throws Exception{
  Object scene=fScene.get(h);String where=scene instanceof Enum?((Enum<?>)scene).name():"";
  if(where.equals("SHARE_PANEL")){share(h);return;}
  boolean place=where.equals("CHAT_LIST")||where.equals("CHAT_PAGE");ViewGroup b=(ViewGroup)fBadge.get(h);
  long[] s=place&&enabled()?state(d):new long[]{NONE,0};int kind=(int)s[0];
  if(kind!=GREY&&kind!=OUT){if(b!=null){View old=b.findViewWithTag(TAG);if(old!=null){b.removeView(old);dim(b,1f);}}live.remove(h);return;}
  if(kind==OUT){
   // TikTok hides the flame completely here, although the streak can still be restored.
   if(b==null)b=(ViewGroup)makeBadge.invoke(h);if(b==null)return;
   Object level=dLevel.get(d);setStyle.invoke(null,b,grey,level instanceof Integer?level:(Object)0,dStreak.getInt(d),fSize.getInt(h)==2,false,false,fUnread.getBoolean(h),0);
   b.setVisibility(View.VISIBLE);Object shown=fVisible.get(h);if(shown!=null)Bridge.call(shown,"invoke",Boolean.TRUE);
  }
  if(b==null)return;
  TextView t=b.findViewWithTag(TAG);
  if(t==null){
   t=new TextView(b.getContext());t.setTag(TAG);t.setTextSize(11);t.setSingleLine();t.setIncludeFontPadding(false);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.gravity=Gravity.CENTER_VERTICAL;p.setMarginStart(Bridge.dp(b.getContext(),4));b.addView(t,p);
  }
  dim(b,kind==OUT?.45f:1f);String time=left(s[1]);if(!time.contentEquals(t.getText()))t.setText(time);
  t.setTextColor(kind==OUT?0xFFFE2C55:((TextView)fNumber.get(b)).getCurrentTextColor());
  t.setContentDescription((kind==GREY?I18n.t("Огонёк потухнет через ","Streak ends in "):I18n.t("Огонёк можно вернуть ещё ","Streak can be restored for "))+time);
  live.put(h,kind);tick();
 }
 // ---- new messages in the share panel ----
 private static final String MORE="fraxtok-unread";static final String SHARE="share_unread";
 /** Parts of the badge hidden because the chat has no streak: they go back before TikTok draws the row again. */
 private static final Map<View,Integer> hidden=new WeakHashMap<>();
 private static final Map<Object,Boolean> panel=new WeakHashMap<>();
 private static void unhide(Object h)throws Exception{
  if(hidden.isEmpty())return;ViewGroup b=(ViewGroup)fBadge.get(h);if(b==null)return;
  boolean mine=false;for(int i=0;i<b.getChildCount();i++){Integer was=hidden.remove(b.getChildAt(i));if(was!=null){mine=true;b.getChildAt(i).setVisibility(was);}}
  // The badge was shown only for the number. TikTok may skip a repeated "no streak", so hide it here, not there.
  if(mine){b.setVisibility(View.GONE);Object shown=fVisible.get(h);if(shown!=null)Bridge.call(shown,"invoke",Boolean.FALSE);}
 }
 private static void share(Object h)throws Exception{
  ViewGroup b=(ViewGroup)fBadge.get(h);Object conv=fConv.get(h);boolean on=Bridge.prefs!=null&&Bridge.prefs.getBoolean(SHARE,true);
  int n=!on||conv==null?0:ImDb.test("streak")?1+Math.abs(conv.hashCode())%12:Unread.of((String)conv);
  if(on&&conv!=null){panel.put(h,true);Unread.refresh(Streaks::panelAgain);}else panel.remove(h);
  TextView t=b==null?null:b.findViewWithTag(MORE);
  if(n<=0){if(t!=null)t.setVisibility(View.GONE);return;}
  if(b==null)b=(ViewGroup)makeBadge.invoke(h);if(b==null)return;
  if(t==null)t=b.findViewWithTag(MORE);
  if(b.getVisibility()!=View.VISIBLE){
   for(int i=0;i<b.getChildCount();i++){View c=b.getChildAt(i);if(c!=t&&!hidden.containsKey(c)){hidden.put(c,c.getVisibility());c.setVisibility(View.GONE);}}
   b.setVisibility(View.VISIBLE);Object shown=fVisible.get(h);if(shown!=null)Bridge.call(shown,"invoke",Boolean.TRUE);
  }
  if(t==null){
   int d=Bridge.dp(b.getContext(),1);t=new TextView(b.getContext());t.setTag(MORE);t.setTextSize(10);t.setSingleLine();t.setIncludeFontPadding(false);t.setGravity(Gravity.CENTER);t.setTextColor(0xFFFFFFFF);t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);t.setPadding(d*5,d*3/2,d*5,d*5/2);
   android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setColor(0xFFFE2C55);g.setCornerRadius(d*9);t.setBackground(g);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.gravity=Gravity.CENTER_VERTICAL;p.setMarginStart(d*3);b.addView(t,p);
  }
  t.setVisibility(View.VISIBLE);t.setText(Unread.label(n));t.setContentDescription(I18n.t("Новых сообщений: ","New messages: ")+n);
 }
 private static void panelAgain(){
  try{for(Object h:new ArrayList<>(panel.keySet())){if(h==null)continue;Object conv=fConv.get(h);if(conv==null){panel.remove(h);continue;}update.invoke(h,cached.invoke(null,conv),false);}}catch(Throwable t){warn(t);}
 }

 private static void dim(ViewGroup b,float alpha){for(int i=0;i<b.getChildCount();i++){View v=b.getChildAt(i);if(!TAG.equals(v.getTag()))v.setAlpha(alpha);}}

 /** TikTok redraws the flame at its own deadlines; the hours in between and the end of the restore window are ours. */
 private static void tick(){
  if(ticking)return;ticking=true;
  Bridge.MAIN.postDelayed(()->{ticking=false;try{
   for(Object h:new ArrayList<>(live.keySet())){
    if(h==null)continue;View b=(View)fBadge.get(h);if(b==null||!b.isAttachedToWindow()){live.remove(h);continue;}
    Object conv=fConv.get(h),d=conv instanceof String?cached.invoke(null,conv):null;if(d==null)continue;
    Integer was=live.get(h);if(was==null||was!=(int)state(d)[0])update.invoke(h,d,false);else render(h,d);
   }
  }catch(Throwable t){warn(t);}
  if(!live.isEmpty())tick();},60000);
 }

 // ---- calendar page ----
 static final class Item{final String conv,name,handle;final int streak,kind;final long left;Item(String c,String n,String h,int s,int k,long l){conv=c;name=n;handle=h;streak=s;kind=k;left=l;}}

 private static String text(Object o,String getter){try{Object v=Bridge.call(o,getter);return v==null?"":String.valueOf(v);}catch(Throwable t){return "";}}
 static String peer(String conv,String me){if(conv==null)return null;String[] p=conv.split(":");return p.length!=4?null:p[2].equals(me)?p[3]:p[3].equals(me)?p[2]:null;}

 /** Reads TikTok's local database: background thread only. Null while TikTok has not opened it yet. */
 static String me(ClassLoader cl)throws Exception{return text(Class.forName("X.03sH",true,cl).getDeclaredMethod("LIZ").invoke(null),"getCurUserId");}
 static List<Item> load(ClassLoader cl)throws Exception{
  fields(cl);
  String me=me(cl);
  Object source=f(Class.forName("X.0Dh8",true,cl),"LIZIZ").get(null);List<Object> kinds=new ArrayList<>();
  for(Object e:Class.forName("X.0DwE",true,cl).getEnumConstants())if(!((Enum<?>)e).name().equals("UNKNOWN"))kinds.add(e);
  Method all=source.getClass().getDeclaredMethod("LIZLLL",List.class);all.setAccessible(true);List<?> rows=(List<?>)all.invoke(source,kinds);if(rows==null&&!fake)return null;
  if(fake){List<Object> made=new ArrayList<>();for(String p:new String[]{"11","12","13","14","15"})made.add(sample("0:1:"+me+":"+p));rows=made;}
  Map<String,Object> newest=new LinkedHashMap<>();
  for(Object d:rows){if(d==null)continue;String c=(String)dConv.get(d);if(c==null)continue;Object old=newest.get(c);if(old==null||dCreate.getLong(d)>dCreate.getLong(old))newest.put(c,d);}
  Method user=null;for(Method m:Class.forName("X.0NKB",true,cl).getDeclaredMethods())if(m.getName().equals("LIZ")&&Modifier.isStatic(m.getModifiers())&&m.getParameterTypes().length==1&&m.getParameterTypes()[0]==String.class&&m.getReturnType().getSimpleName().equals("IMUser")){m.setAccessible(true);user=m;}
  List<Item> out=new ArrayList<>();
  for(Map.Entry<String,Object> x:newest.entrySet()){
   Object d=x.getValue();long[] s=state(d);if(s[0]==NONE)continue;String c=x.getKey(),name=I18n.t("Группа","Group"),handle="";
   if(c.contains(":")){
    String uid=peer(c,me);if(uid==null)continue;Object u=null;try{u=user==null?null:user.invoke(null,uid);}catch(Throwable ignored){}
    handle=u==null?"":text(u,"getUniqueId");name=u==null?"":text(u,"getDisplayName");if(name.isEmpty())name=handle.isEmpty()?I18n.t("Без имени","No name"):"@"+handle;
   }
   out.add(new Item(c,name,handle,dStreak.getInt(d),(int)s[0],s[1]));
  }
  Collections.sort(out,(p,q)->Long.compare(p.left,q.left));return out;
 }

 /** Days between the start of today and the day of the deadline, by the phone's calendar. */
 static int day(long now,long when,TimeZone zone){
  Calendar a=Calendar.getInstance(zone),b=Calendar.getInstance(zone);a.setTimeInMillis(now);b.setTimeInMillis(when);
  for(Calendar c:new Calendar[]{a,b}){c.set(Calendar.HOUR_OF_DAY,12);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);}
  return (int)Math.round((b.getTimeInMillis()-a.getTimeInMillis())/86400000.0);
 }

 static void page(Activity a,Object theme,LinearLayout body)throws Exception{
  LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
  body.addView(list,new LinearLayout.LayoutParams(-1,-2));fill(a,theme,list);
 }
 private static void fill(Activity a,Object theme,LinearLayout list){
  list.removeAllViews();ModUi.note(a,theme,list,I18n.t("Читаем огоньки…","Reading streaks…"));
  Thread t=new Thread(()->{
   List<Item> items=null;Throwable bad=null;try{items=load(a.getClassLoader());}catch(Throwable e){bad=e instanceof InvocationTargetException&&e.getCause()!=null?e.getCause():e;android.util.Log.w("AISkip","Streak page: "+bad.getClass().getSimpleName()+" "+bad.getMessage());}
   final List<Item> got=items;
   Bridge.MAIN.post(()->{if(a.isFinishing())return;try{show(a,theme,list,got);}catch(Throwable e){android.util.Log.w("AISkip","Streak page: "+e.getClass().getSimpleName());}});
  },"FraxTok-streaks");t.setDaemon(true);t.start();
 }
 private static void show(Activity a,Object theme,LinearLayout list,List<Item> items)throws Exception{
  list.removeAllViews();
  if(items==null){LinearLayout c=ModUi.card(theme);c.addView(ModUi.row(theme,"ic_restart",I18n.t("Попробовать ещё раз","Try again"),null,()->fill(a,theme,list)));list.addView(c);ModUi.note(a,theme,list,I18n.t("TikTok ещё не открыл список чатов. Зайди в сообщения и вернись сюда.","TikTok has not opened the chat list yet. Open your messages and come back."));return;}
  if(items.isEmpty()){ModUi.note(a,theme,list,I18n.t("Огоньков пока нет.","No streaks yet."));return;}
  List<Item> out=new ArrayList<>(),rest=new ArrayList<>();for(Item i:items)(i.kind==OUT?out:rest).add(i);
  if(!out.isEmpty()){ModUi.heading(a,theme,list,I18n.t("Потухли, ещё можно вернуть","Gone out, can still be restored"));LinearLayout c=ModUi.card(theme);for(Item i:out)c.addView(line(a,theme,i,I18n.t("исчезнет через ","gone in ")+left(i.left)));list.addView(c);}
  long now=System.currentTimeMillis();int last=Integer.MIN_VALUE;LinearLayout card=null;SimpleDateFormat date=new SimpleDateFormat("d MMMM, EEEE",Locale.getDefault()),clock=new SimpleDateFormat("HH:mm",Locale.getDefault());
  for(Item i:rest){
   Date end=new Date(now+i.left*1000);int day=day(now,end.getTime(),TimeZone.getDefault());
   if(day!=last){last=day;ModUi.heading(a,theme,list,I18n.t("Потухнут ","Go out ")+(day<=0?I18n.t("сегодня","today"):day==1?I18n.t("завтра","tomorrow"):date.format(end)));card=ModUi.card(theme);list.addView(card);}
   card.addView(line(a,theme,i,i.kind==GREY?I18n.t("серый, ","grey, ")+left(i.left):I18n.t("до ","until ")+clock.format(end)));
  }
  ModUi.note(a,theme,list,I18n.t("Сроки взяты из самого TikTok. Серый огонёк ждёт сообщений от вас обоих.","Deadlines come from TikTok itself. A grey flame is waiting for messages from both of you."));
 }
 private static View line(Activity a,Object theme,Item i,String value)throws Exception{
  return ModUi.row(theme,i.kind==ACTIVE?"ic_fire":"ic_clock",i.name+" · "+i.streak,ModUi.value(a,value),()->{if(Badges.handleOf("@"+i.handle)==null)return;try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.tiktok.com/@"+i.handle)).setPackage(a.getPackageName()));}catch(Throwable ignored){}});
 }
}

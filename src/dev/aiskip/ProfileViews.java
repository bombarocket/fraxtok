package dev.aiskip;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.json.JSONArray;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/**
 * Repeat profile views. TikTok's "Profile views" list keeps one row per viewer with the time of their latest visit
 * (ProfileViewerInfo.last_view_time). Every time a row is shown, a new last_view_time for the same user is a new visit:
 * it is stored on the device, and the row gets "N visits" next to the name. Counting starts once FraxTok is installed;
 * visits made between two openings of the list are counted as one, so the number is a lower bound.
 */
final class ProfileViews {
 private static final String PREFS="fraxtok_profile_views",TAG="fraxtok-views";
 private static final int MAX_VISITS=500;
 private static boolean installed;
 private static volatile Field infoField,timeField,userField;
 private ProfileViews(){}

 static synchronized void install(ClassLoader loader){
  if(installed)return;
  try{
   Class<?> cell=Class.forName("com.ss.android.ugc.profile.business.ci.viewer.ui.ProfileViewerCell",false,loader);
   Class<?> info=Class.forName("com.ss.android.ugc.profile.business.ci.viewer.api.ProfileViewerInfo",false,loader);
   timeField=info.getDeclaredField("lastViewTime");timeField.setAccessible(true);
   userField=info.getDeclaredField("user");userField.setAccessible(true);
   Method bind=null;
   for(Method m:cell.getDeclaredMethods())if(m.getName().equals("onBindItemView")&&m.getParameterTypes().length==1&&!m.isBridge()){bind=m;break;}
   if(bind==null){android.util.Log.w("AISkip","Profile views: bind not found");return;}
   final Class<?> infoClass=info;
   Pine.hook(bind,new MethodHook(){@Override public void afterCall(Pine.CallFrame frame){
    try{onBind(frame.thisObject,frame.args[0],infoClass);}catch(Throwable t){android.util.Log.w("AISkip","Profile views bind: "+t.getClass().getSimpleName());}
   }});
   installed=true;android.util.Log.i("AISkip","Profile view counter installed");
   // background(loader); // hotfix 2026-12-15: SIGSEGV in NetNormal after the background check was added, off until reworked
  }catch(Throwable t){android.util.Log.w("AISkip","Profile views unavailable: "+t.getClass().getSimpleName());}
 }

 // Background check. TikTok loads the list with ProfileViewerApiService.fetchViewerList(from, count, cursor, section).
 // The "from" value is copied from TikTok's own request the first time the list is opened; after that the same request
 // runs every 15 minutes while TikTok is alive, so visits made between two openings are no longer merged into one.
 private static final long PERIOD=15*60_000L,FIRST=90_000L;
 private static volatile boolean polling;

 private static void background(ClassLoader loader){
  try{
   Class<?> api=Class.forName("com.ss.android.ugc.profile.business.ci.viewer.api.ProfileViewerApiService",false,loader);
   Method fetch=null;for(Method m:api.getDeclaredMethods())if(m.getName().equals("fetchViewerList")&&m.getParameterTypes().length==4){fetch=m;break;}
   if(fetch==null)return;
   Pine.hook(fetch,new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){
    if(polling||!(frame.args[0] instanceof Integer)||Bridge.context==null)return;
    Bridge.context.getSharedPreferences(PREFS,0).edit().putInt(":from",(Integer)frame.args[0]).apply();
   }});
   final Method call=fetch;final Object service=api.getDeclaredField("LIZIZ").get(null);
   Thread t=new Thread(()->{
    try{Thread.sleep(FIRST);}catch(InterruptedException e){return;}
    while(true){
     try{poll(service,call);}catch(Throwable e){android.util.Log.w("AISkip","Profile views check: "+e.getClass().getSimpleName());}
     try{Thread.sleep(PERIOD);}catch(InterruptedException e){return;}
    }
   },"fraxtok-views");
   t.setDaemon(true);t.setPriority(Thread.MIN_PRIORITY);t.start();
   android.util.Log.i("AISkip","Profile views background check scheduled");
  }catch(Throwable t){android.util.Log.w("AISkip","Profile views background unavailable: "+t.getClass().getSimpleName());}
 }

 private static Object answer(java.lang.reflect.Method m){Class<?> r=m.getReturnType();return r==boolean.class?Boolean.FALSE:r==int.class?Integer.valueOf(0):r==long.class?Long.valueOf(0):null;}

 private static void poll(Object service,Method fetch)throws Exception{
  Context c=Bridge.context;android.content.SharedPreferences prefs=Bridge.prefs;
  if(c==null||prefs==null||!prefs.getBoolean("profile_views_bg",true))return;
  SharedPreferences own=c.getSharedPreferences(PREFS,0);if(!own.contains(":from"))return;
  Object observable;
  polling=true;try{observable=fetch.invoke(service,own.getInt(":from",0),20,"",null);}finally{polling=false;}
  if(observable==null)return;
  Method subscribe=null;
  for(Class<?> k=observable.getClass();k!=null&&subscribe==null;k=k.getSuperclass())for(Method m:k.getDeclaredMethods()){Class<?>[] p=m.getParameterTypes();if(m.getName().equals("LJJZZIII")&&p.length==2&&p[0]==p[1]&&p[0].isInterface()){subscribe=m;break;}}
  if(subscribe==null){android.util.Log.w("AISkip","Profile views check: no subscribe");return;}
  subscribe.setAccessible(true);
  final Class<?> consumer=subscribe.getParameterTypes()[0];
  final java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);final Object[] box=new Object[1];
  Object onNext=java.lang.reflect.Proxy.newProxyInstance(consumer.getClassLoader(),new Class<?>[]{consumer},(proxy,m,args)->{if(m.getName().equals("accept")){box[0]=args[0];done.countDown();}return answer(m);});
  Object onError=java.lang.reflect.Proxy.newProxyInstance(consumer.getClassLoader(),new Class<?>[]{consumer},(proxy,m,args)->{if(m.getName().equals("accept")){android.util.Log.w("AISkip","Profile views check failed: "+(args[0]==null?"?":args[0].getClass().getSimpleName()));done.countDown();}return answer(m);});
  subscribe.invoke(observable,onNext,onError);
  if(!done.await(40,java.util.concurrent.TimeUnit.SECONDS)||box[0]==null)return;
  Object list=box[0].getClass().getMethod("getViewerList").invoke(box[0]);if(!(list instanceof java.util.List))return;
  int fresh=0;
  for(Object info:(java.util.List<?>)list){
   if(info==null)continue;long time=timeField.getLong(info);Object user=userField.get(info);if(user==null||time<=0)continue;
   String uid=call(user,"getUid");if(uid==null||uid.isEmpty())continue;
   int n=add(c,uid,time);if(n<=0)continue;fresh++;
   if(n>=3&&prefs.getBoolean("profile_views_notify",true))notify(c,uid,call(user,"getNickname"),call(user,"getUniqueId"),n);
  }
  android.util.Log.i("AISkip","Profile views check: "+((java.util.List<?>)list).size()+" viewers, "+fresh+" new visits");
 }

 private static void notify(Context c,String uid,String nickname,String unique,int visits){
  try{
   android.app.NotificationManager nm=(android.app.NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return;
   String channel="fraxtok_guests";
   if(android.os.Build.VERSION.SDK_INT>=26&&nm.getNotificationChannel(channel)==null)nm.createNotificationChannel(new android.app.NotificationChannel(channel,I18n.t("Частые гости профиля","Frequent profile visitors"),android.app.NotificationManager.IMPORTANCE_DEFAULT));
   String who=nickname!=null&&!nickname.isEmpty()?nickname:unique!=null?"@"+unique:I18n.t("Кто-то","Someone");
   android.content.Intent open=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
   android.app.PendingIntent tap=open==null?null:android.app.PendingIntent.getActivity(c,0,open,android.app.PendingIntent.FLAG_IMMUTABLE|android.app.PendingIntent.FLAG_UPDATE_CURRENT);
   android.app.Notification.Builder b=android.os.Build.VERSION.SDK_INT>=26?new android.app.Notification.Builder(c,channel):new android.app.Notification.Builder(c);
   b.setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle(who).setContentText(guestText(visits)).setAutoCancel(true);if(tap!=null)b.setContentIntent(tap);
   nm.notify(TAG,uid.hashCode(),b.build());
  }catch(Throwable t){android.util.Log.w("AISkip","Guest notification: "+t.getClass().getSimpleName());}
 }

 static String guestText(int n){return I18n.ru()?"Заходит в твой профиль уже "+visitsText(n):"Visited your profile "+n+" times";}

 private static Field infoField(Class<?> item,Class<?> info){
  Field f=infoField;
  if(f!=null&&f.getDeclaringClass().isAssignableFrom(item))return f;
  for(Class<?> c=item;c!=null&&c!=Object.class;c=c.getSuperclass())for(Field x:c.getDeclaredFields())if(x.getType()==info){x.setAccessible(true);infoField=x;return x;}
  return null;
 }

 private static void onBind(Object cell,Object item,Class<?> infoClass)throws Exception{
  if(item==null)return;
  Field f=infoField(item.getClass(),infoClass);if(f==null)return;
  Object info=f.get(item);if(info==null)return;
  long time=timeField.getLong(info);Object user=userField.get(info);if(user==null||time<=0)return;
  String uid=call(user,"getUid");if(uid==null||uid.isEmpty())return;
  View row=itemView(cell);if(row==null)return;
  int visits=record(row.getContext(),uid,time);
  label(row,call(user,"getNickname"),call(user,"getUniqueId"),visits);
 }

 private static View itemView(Object holder){for(Class<?> c=holder.getClass();c!=null;c=c.getSuperclass())try{Field f=c.getDeclaredField("itemView");f.setAccessible(true);Object v=f.get(holder);return v instanceof View?(View)v:null;}catch(NoSuchFieldException ignored){}catch(Throwable t){return null;}return null;}

 private static String call(Object o,String name){try{Object v=o.getClass().getMethod(name).invoke(o);return v==null?null:v.toString();}catch(Throwable t){return null;}}

 /** Stores the visit time if it is new for this viewer and returns how many distinct visits are known. */
 static int record(Context c,String uid,long time){return Math.abs(add(c,uid,time));}

 /** Like record, but negative when this visit was already stored, so the background check can tell new visits apart. */
 static synchronized int add(Context c,String uid,long time){
  SharedPreferences p=c.getSharedPreferences(PREFS,0);
  try{
   JSONArray a=new JSONArray(p.getString(uid,"[]"));
   for(int i=0;i<a.length();i++)if(a.optLong(i)==time)return -a.length();
   a.put(time);
   if(a.length()>MAX_VISITS){JSONArray b=new JSONArray();for(int i=a.length()-MAX_VISITS;i<a.length();i++)b.put(a.optLong(i));a=b;}
   p.edit().putString(uid,a.toString()).apply();
   return a.length();
  }catch(Exception e){p.edit().putString(uid,"["+time+"]").apply();return 1;}
 }

 static int visits(Context c,String uid){try{return new JSONArray(c.getSharedPreferences(PREFS,0).getString(uid,"[]")).length();}catch(Exception e){return 0;}}

 /** Appends the visit count to the row's name text (it is set again on every bind, so this stays idempotent). */
 private static void label(View row,String nickname,String unique,int visits){
  TextView name=find(row,nickname,unique);if(name==null)return;
  CharSequence base=name.getText();String s=base.toString();
  int cut=s.indexOf("  ·  ");if(cut>=0)base=base.subSequence(0,cut);
  SpannableStringBuilder b=new SpannableStringBuilder(base);
  String tail="  ·  "+visitsText(visits);int start=b.length();b.append(tail);
  b.setSpan(new ForegroundColorSpan(visits>=3?0xFF7DBB00:0xFF8A8B91),start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  if(visits>=3)b.setSpan(new StyleSpan(Typeface.BOLD),start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  name.setText(b);name.setTag(TAG);
 }

 static String visitsText(int n){
  if(I18n.ru()){int m10=n%10,m100=n%100;String w=m10==1&&m100!=11?"раз":m10>=2&&m10<=4&&(m100<12||m100>14)?"раза":"раз";return n+" "+w;}
  return n==1?"1 visit":n+" visits";
 }

 private static TextView find(View v,String nickname,String unique){
  if(v instanceof TextView){
   String s=((TextView)v).getText().toString();if(s.isEmpty())return null;
   if(TAG.equals(v.getTag())&&s.contains("  ·  "))return (TextView)v;
   if(nickname!=null&&s.equals(nickname)||unique!=null&&s.equals(unique))return (TextView)v;
   return null;
  }
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextView t=find(g.getChildAt(i),nickname,unique);if(t!=null)return t;}}
  return null;
 }
}

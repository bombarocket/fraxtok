package dev.aiskip;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/**
 * Who left the follower list and who doesn't follow back. Runs only when the user taps the button, one page at a time,
 * with TikTok's own list requests. The lists stay in this phone's private storage.
 */
final class Followers {
 private Followers(){}
 static final int MAX=3000,PAGE=40;private static final long GAP=1300;
 static final class Person {final String uid,handle,name;Person(String uid,String handle,String name){this.uid=uid;this.handle=handle;this.name=name;}
  JSONObject json()throws JSONException{return new JSONObject().put("u",uid).put("h",handle).put("n",name);}
  static Person of(JSONObject o){return new Person(o.optString("u"),o.optString("h"),o.optString("n"));}}
 static final class Stop extends Exception {Stop(String m){super(m);}}
 private static final java.util.concurrent.atomic.AtomicBoolean running=new java.util.concurrent.atomic.AtomicBoolean();

 /** People in the old snapshot who are missing from the new one. Order of the old list is kept. */
 static List<Person> missing(Collection<Person> before,Collection<Person> now){
  Set<String> ids=new HashSet<>();for(Person p:now)ids.add(p.uid);List<Person> out=new ArrayList<>();for(Person p:before)if(!ids.contains(p.uid))out.add(p);return out;
 }

 // ---- requests
 private static Object api(ClassLoader cl)throws Exception{
  String f="com.ss.android.ugc.aweme.framework.services.";Class<?> manager=Class.forName(f+"ServiceManager",true,cl),retrofit=Class.forName(f+"IRetrofitService",true,cl);
  Object service=manager.getMethod("getService",Class.class).invoke(manager.getMethod("get").invoke(null),retrofit);
  Field base=Class.forName("com.ss.android.ugc.aweme.app.api.Api",true,cl).getDeclaredField("LIZ");base.setAccessible(true);
  Object made=retrofit.getMethod("createNewRetrofit",String.class).invoke(service,base.get(null));
  return Class.forName(f+"IRetrofit",true,cl).getMethod("create",Class.class).invoke(made,Class.forName("com.ss.android.ugc.aweme.profile.api.FollowRelationApi",true,cl));
 }
 private static Object account(ClassLoader cl)throws Exception{Method m=Class.forName("X.036Y",true,cl).getDeclaredMethod("LJFF");m.setAccessible(true);return m.invoke(null);}
 private static Object answer(Method m){Class<?> r=m.getReturnType();return r==boolean.class?Boolean.FALSE:r==int.class?(Object)0:r==long.class?(Object)0L:null;}
 static Object await(Object source)throws Exception{
  Method subscribe=null;
  for(Class<?> k=source.getClass();k!=null&&subscribe==null;k=k.getSuperclass())for(Method m:k.getDeclaredMethods()){Class<?>[] p=m.getParameterTypes();if(p.length==2&&p[0]==p[1]&&p[0].isInterface()&&!Modifier.isStatic(m.getModifiers())&&m.getReturnType()!=void.class&&consumer(p[0])){subscribe=m;break;}}
  if(subscribe==null)throw new Stop("subscribe");subscribe.setAccessible(true);
  final Class<?> consumer=subscribe.getParameterTypes()[0];final CountDownLatch done=new CountDownLatch(1);final Object[] box=new Object[2];
  Object[] sinks=new Object[2];
  for(int i=0;i<2;i++){final int slot=i;sinks[i]=Proxy.newProxyInstance(consumer.getClassLoader(),new Class<?>[]{consumer},(p,m,a)->{
   if(m.getName().equals("accept")){box[slot]=a[0];done.countDown();return null;}
   if(m.getName().equals("hashCode"))return System.identityHashCode(p);if(m.getName().equals("equals"))return p==a[0];if(m.getName().equals("toString"))return "FraxTok followers";return answer(m);});}
  subscribe.invoke(source,sinks[0],sinks[1]);
  if(!done.await(25,TimeUnit.SECONDS))throw new Stop("timeout");
  if(box[0]==null)throw new Stop(box[1]==null?"empty":box[1].getClass().getSimpleName());
  return box[0];
 }
 /** Success and error callbacks of the same type with one method, accept. Its name survives obfuscation, the names around it do not. */
 private static boolean consumer(Class<?> c){Method[] m=c.getMethods();return m.length==1&&m[0].getName().equals("accept")&&m[0].getParameterTypes().length==1;}
 static Object field(Object o,String name)throws Exception{for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(NoSuchFieldException ignored){}throw new NoSuchFieldException(name);}
 private static String text(Object user,String getter){try{Object v=Bridge.call(user,getter);return v==null?"":v.toString();}catch(Throwable t){return "";}}
 interface Progress {void at(int count,int total);}

 /** Reads a whole list. Throws instead of returning a partial one, so a cut-off list never looks like people leaving. */
 private static List<Person> load(Object api,boolean followers,String uid,String sec,boolean onlyOneWay,Progress progress)throws Exception{
  Method call=null;for(Method m:api.getClass().getMethods()){Class<?>[] p=m.getParameterTypes();if(p.length==(followers?9:11)&&p[0]==String.class&&p[2]==long.class&&p[7]==String.class){call=m;break;}}
  if(call==null)throw new Stop("api");call.setAccessible(true);
  Map<String,Person> out=new LinkedHashMap<>();Set<String> seen=new HashSet<>();long max=0;int offset=0;String token=null;Set<String> pages=new HashSet<>();
  while(true){
   if(Bridge.inBackground())throw new Stop("background");
   Object r=await(followers?call.invoke(api,uid,sec,max,PAGE,offset,1,0,token,null):call.invoke(api,uid,sec,max,PAGE,offset,1,0,token,0,null,null));
   List<?> items=(List<?>)field(r,"items");int total=((Number)field(r,"total")).intValue();boolean more=(Boolean)field(r,followers?"isHasMore":"hasMore");
   if(total>MAX)throw new Stop("big");
   int fresh=0;if(items!=null)for(Object u:items){if(u==null)continue;String id=text(u,"getUid");if(id.isEmpty()||!seen.add(id))continue;fresh++;
    if(onlyOneWay&&!"1".equals(text(u,"getFollowStatus")))continue;
    out.put(id,new Person(id,text(u,"getUniqueId"),text(u,"getNickname")));}
   android.util.Log.i("AISkip","Followers page followers="+followers+" items="+(items==null?-1:items.size())+" fresh="+fresh+" total="+total+" more="+more);
   progress.at(seen.size(),total);
   if(!more)return new ArrayList<>(out.values());
   Object next=field(r,"nextPageToken");token=next==null?null:next.toString();max=((Number)field(r,"minTime")).longValue();offset=((Number)field(r,"offset")).intValue();
   if(fresh==0||!pages.add(token+"|"+max+"|"+offset)||seen.size()>MAX)throw new Stop("loop");
   Thread.sleep(GAP);
  }
 }

 // ---- storage
 private static File file(String uid){return new File(Bridge.context.getFilesDir(),"fraxtok_followers_"+uid.replaceAll("[^0-9]","")+".json");}
 private static JSONObject read(String uid){try(InputStream in=new FileInputStream(file(uid))){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)b.write(buf,0,n);return new JSONObject(new String(b.toByteArray(),StandardCharsets.UTF_8));}catch(Exception e){return new JSONObject();}}
 private static void write(String uid,JSONObject o)throws IOException{File to=file(uid),tmp=new File(to.getPath()+".tmp");try(OutputStream w=new FileOutputStream(tmp)){w.write(o.toString().getBytes(StandardCharsets.UTF_8));}if(!tmp.renameTo(to))throw new IOException("rename");}
 private static JSONArray array(Collection<Person> list)throws JSONException{JSONArray a=new JSONArray();for(Person p:list)a.put(p.json());return a;}
 static List<Person> people(JSONArray a){List<Person> out=new ArrayList<>();if(a!=null)for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)out.add(Person.of(o));}return out;}

 private static void check(ClassLoader cl,Progress a,Progress b)throws Exception{
  Object me=account(cl);String uid=text(me,"getCurUserId"),sec=text(me,"getCurSecUserId");if(uid.isEmpty()||uid.equals("0"))throw new Stop("login");
  Object api=api(cl);List<Person> followers=load(api,true,uid,sec,false,a);Thread.sleep(GAP);List<Person> oneWay=load(api,false,uid,sec,true,b);
  JSONObject old=read(uid);long now=System.currentTimeMillis();
  JSONArray lost=new JSONArray();Set<String> back=new HashSet<>();for(Person p:followers)back.add(p.uid);
  if(old.has("list"))for(Person p:missing(people(old.optJSONArray("list")),followers)){lost.put(p.json().put("t",now));back.add(p.uid);}
  JSONArray before=old.optJSONArray("lost");if(before!=null)for(int i=0;i<before.length()&&lost.length()<200;i++){JSONObject o=before.optJSONObject(i);if(o!=null&&!back.contains(o.optString("u")))lost.put(o);}
  write(uid,new JSONObject().put("at",now).put("list",array(followers)).put("lost",lost).put("oneway",array(oneWay)));
 }

 // ---- page
 private static String reason(Throwable t){String m=t instanceof Stop?t.getMessage():"";
  if("login".equals(m))return I18n.t("Сначала войди в аккаунт TikTok.","Log in to TikTok first.");
  if("big".equals(m))return I18n.t("Список больше "+MAX+" человек, такие пока не проверяются.","Lists over "+MAX+" people are not supported yet.");
  if("background".equals(m))return I18n.t("TikTok свернули, проверка остановлена.","TikTok went to the background, the check stopped.");
  return I18n.t("TikTok не отдал список целиком. Прошлый список не изменён, попробуй позже.","TikTok did not return the whole list. Nothing was changed, try again later.");}
 private static void open(Activity a,Person p){if(Badges.handleOf("@"+p.handle)==null)return;try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.tiktok.com/@"+p.handle)).setPackage(a.getPackageName()));}catch(Throwable ignored){}}
 private static void group(Activity a,Object theme,LinearLayout list,String title,JSONArray rows,String empty,boolean dated)throws Exception{
  int n=rows==null?0:rows.length();ModUi.heading(a,theme,list,title+(n>0?" · "+n:""));if(n==0){ModUi.note(a,theme,list,empty);return;}
  LinearLayout card=ModUi.card(theme);SimpleDateFormat f=new SimpleDateFormat("d MMM",Locale.getDefault());
  for(int i=0;i<Math.min(n,100);i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;Person p=Person.of(o);card.addView(ModUi.row(theme,"ic_settings","@"+p.handle+(p.name.isEmpty()?"":"\n"+p.name),dated?ModUi.value(a,f.format(new Date(o.optLong("t")))):null,()->open(a,p)));}
  list.addView(card);if(n>100)ModUi.note(a,theme,list,I18n.t("Показаны первые 100.","First 100 shown."));
 }
 static void page(Activity a,Object theme,LinearLayout body)throws Exception{
  LinearLayout top=ModUi.card(theme);body.addView(top);TextView state=ModUi.value(a,"");LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
  Runnable show=()->{try{list.removeAllViews();JSONObject o=read(text(account(a.getClassLoader()),"getCurUserId"));
    if(!o.has("at")){ModUi.note(a,theme,list,I18n.t("Первая проверка запомнит список. Со второй будет видно, кто пропал.","The first check saves the list. From the second one you will see who left."));return;}
    if(!running.get())state.setText(new SimpleDateFormat("d MMM, HH:mm",Locale.getDefault()).format(new Date(o.optLong("at"))));
    group(a,theme,list,I18n.t("Пропали из подписчиков","No longer following you"),o.optJSONArray("lost"),I18n.t("Пока никто.","Nobody so far."),true);
    group(a,theme,list,I18n.t("Не подписаны в ответ","Don't follow you back"),o.optJSONArray("oneway"),I18n.t("Таких нет.","None."),false);
   }catch(Throwable t){android.util.Log.w("AISkip","Followers page: "+t.getClass().getSimpleName());}};
  top.addView(ModUi.row(theme,"ic_restart",I18n.t("Проверить сейчас","Check now"),state,()->{
   if(!running.compareAndSet(false,true))return;state.setText("…");
   new Thread(()->{Throwable bad=null;
    try{check(a.getClassLoader(),(n,t)->Bridge.MAIN.post(()->state.setText(n+" / "+t)),(n,t)->Bridge.MAIN.post(()->state.setText(I18n.t("подписки ","following ")+n+" / "+t)));}catch(Throwable t){bad=t instanceof InvocationTargetException&&t.getCause()!=null?t.getCause():t;android.util.Log.w("AISkip","Followers check: "+bad.getClass().getSimpleName()+" "+(bad instanceof Stop?bad.getMessage():""));}
    final Throwable error=bad;running.set(false);
    Bridge.MAIN.post(()->{if(a.isFinishing())return;state.setText("");show.run();if(error!=null)Toast.makeText(a,reason(error),Toast.LENGTH_LONG).show();});
   },"FraxTok-followers").start();}));
  ModUi.note(a,theme,body,I18n.t("Мод запрашивает у TikTok твои списки только по этой кнопке и хранит их на телефоне. Пропасть из списка можно и без отписки: аккаунт удалили, заблокировали или он закрыл тебе доступ.","Your lists are requested only when you tap this and stay on the phone. Someone can also disappear because the account was deleted, banned or blocked you."));
  body.addView(list,new LinearLayout.LayoutParams(-1,-2));show.run();
 }
}

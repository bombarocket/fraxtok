package dev.aiskip;

import android.app.*;
import android.os.SystemClock;
import android.widget.Toast;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import top.canyie.pine.*;
import top.canyie.pine.callback.MethodHook;

/** What the "Friends" tab plays: friends as in TikTok, or videos and stories of people you may know. The tab stays TikTok's own, only its list is replaced. */
final class Friends {
 static final String KEY="friends_button";
 static final int OWN=0,VIDEOS=1,STORIES=2;
 private static final int PEOPLE=20,BATCH=5,PAGE=6,REFRESH=1;private static final long FRESH=600000;
 /** One person and what is already loaded from them but not shown yet. */
 static final class Person<T>{String uid="",sec="";boolean story,done;long cursor;final ArrayDeque<T> ready=new ArrayDeque<>();}
 private static final ExecutorService net=Executors.newFixedThreadPool(BATCH,r->{Thread t=new Thread(r,"FraxTok-friends");t.setDaemon(true);return t;});
 // Guarded by the class lock: TikTok asks for one page at a time.
 private static List<Person<Object>> people=new ArrayList<>();private static long peopleAt;private static int peopleMode;private static final int[] turn={0};private static final Set<String> shown=new HashSet<>();
 private Friends(){}
 static int mode(){int m=Bridge.prefs==null?0:Bridge.prefs.getInt(KEY,0);return m==VIDEOS||m==STORIES?m:OWN;}
 static String modeName(int m){return m==VIDEOS?I18n.t("Ролики знакомых","Videos of people you may know"):m==STORIES?I18n.t("Истории знакомых","Stories of people you may know"):I18n.t("Друзья, как в TikTok","Friends, as in TikTok");}

 static void install(ClassLoader cl){
  try{
   Method load=null;for(Method m:Class.forName("X.05uH",false,cl).getDeclaredMethods())if(m.getName().equals("LIZLLL")&&m.getReturnType().getSimpleName().equals("FriendsFeedResponse"))load=m;
   if(load==null)throw new NoSuchMethodException("feed");
   Pine.hook(load,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){
    int mode=mode();if(mode==OWN)return;boolean refresh=((Number)f.args[1]).intValue()==REFRESH;
    try{Object r=response(cl,mode,refresh);if(r!=null)f.setResult(r);}
    catch(Throwable t){warn("feed",t);if(!refresh)try{f.setResult(wrap(cl,new ArrayList<>(),true));}catch(Throwable ignored){}else say(I18n.t("Ролики знакомых не загрузились, показываю друзей","Could not load people you may know, showing friends"));}
   }});
   android.util.Log.i("AISkip","Friends feed installed");
  }catch(Throwable t){warn("install",t);}
 }
 private static void say(String s){Bridge.MAIN.post(()->{try{Toast.makeText(Bridge.context,s,Toast.LENGTH_SHORT).show();}catch(Throwable ignored){}});}
 private static void warn(String what,Throwable t){Throwable c=t.getCause()==null?t:t.getCause();android.util.Log.w("AISkip","Friends "+what+": "+c.getClass().getSimpleName()+(c.getMessage()==null||c.getMessage().length()>60?"":" "+c.getMessage()));}

 /** Row for the feed settings. */
 static void choose(Activity a,Runnable done){
  String[] names={modeName(0),modeName(1),modeName(2)};
  new AlertDialog.Builder(a).setTitle(I18n.t("Во вкладке «Друзья» показывать","The Friends tab shows")).setSingleChoiceItems(names,mode(),(d,i)->{boolean changed=i!=mode();Bridge.prefs.edit().putInt(KEY,i).apply();d.dismiss();done.run();if(changed)say(I18n.t("Если вкладка уже открыта, потяни её вниз","If the tab is already open, pull it down to refresh"));}).show();
 }

 // ---- pages, never on the main thread
 private static synchronized Object response(ClassLoader cl,int mode,boolean refresh)throws Exception{
  if(peopleMode!=mode||people.isEmpty()||refresh&&SystemClock.elapsedRealtime()-peopleAt>FRESH){
   List<Person<Object>> all=load();if(all.isEmpty())throw new IllegalStateException("no people");
   if(mode==STORIES){List<Person<Object>> with=new ArrayList<>();for(Person<Object> p:all)if(p.story)with.add(p);if(with.isEmpty()){say(I18n.t("Историй у знакомых сейчас нет, показываю ролики","No stories right now, showing videos"));mode=VIDEOS;}else all=with;}
   people=all;peopleAt=SystemClock.elapsedRealtime();peopleMode=mode;turn[0]=0;shown.clear();
  }
  if(peopleMode==STORIES){
   List<Object> out=refresh?cards(people):new ArrayList<>();if(refresh&&out.isEmpty())throw new IllegalStateException("no stories");
   android.util.Log.i("AISkip","Friends stories people="+out.size());return wrap(cl,out,false);
  }
  List<Object> out=page();
  // Everything was shown already: a pull down starts over.
  if(out.isEmpty()&&refresh){shown.clear();turn[0]=0;for(Person<Object> p:people){p.ready.clear();p.cursor=0;p.done=false;}out=page();}
  if(out.isEmpty()&&refresh)throw new IllegalStateException("no videos");
  boolean more=false;for(Person<Object> p:people)more|=!p.done||!p.ready.isEmpty();
  android.util.Log.i("AISkip","Friends page mode="+peopleMode+" refresh="+refresh+" videos="+out.size()+" more="+more);
  return wrap(cl,out,more);
 }
 private static List<Object> page()throws Exception{
  List<Object> out=new ArrayList<>();List<Person<Object>> chosen=new ArrayList<>();int waiting=0;
  for(int round=0;round<4&&waiting<PAGE;round++){
   List<Person<Object>> batch=next(people,turn,BATCH);if(batch.isEmpty())break;
   List<Callable<Void>> jobs=new ArrayList<>();for(Person<Object> p:batch)if(p.ready.isEmpty()&&!p.done)jobs.add(()->{videos(p);return null;});
   if(!jobs.isEmpty())for(Future<Void> f:net.invokeAll(jobs,20,TimeUnit.SECONDS))try{f.get();}catch(ExecutionException|CancellationException e){warn("person",e);}
   for(Person<Object> p:batch)if(!chosen.contains(p)){chosen.add(p);waiting+=Math.min(2,p.ready.size());}
  }
  for(Object v:take(chosen,2))if(shown.add(text(v,"getAid")))out.add(v);
  return out;
 }
 /** The next few people in a circle who still have something to show. */
 static <T> List<Person<T>> next(List<Person<T>> all,int[] turn,int count){List<Person<T>> out=new ArrayList<>();for(int i=0;i<all.size()&&out.size()<count;i++){Person<T> p=all.get(turn[0]%all.size());turn[0]=(turn[0]+1)%all.size();if(!p.done||!p.ready.isEmpty())out.add(p);}return out;}
 /** One from each in turn, so the same person does not come twice in a row. */
 static <T> List<T> take(List<Person<T>> batch,int each){List<T> out=new ArrayList<>();for(int i=0;i<each;i++)for(Person<T> p:batch)if(!p.ready.isEmpty())out.add(p.ready.poll());return out;}

 private static Object wrap(ClassLoader cl,List<Object> videos,boolean more)throws Exception{
  Object r=Class.forName("com.ss.android.ugc.aweme.friendstab.api.FriendsFeedResponse",true,cl).getDeclaredConstructor().newInstance();Class<?> item=Class.forName("com.ss.android.ugc.aweme.feed.model.friends.FriendsFeed",true,cl);
  List<Object> list=new ArrayList<>();for(Object v:videos){Object one=item.getDeclaredConstructor().newInstance();set(one,"aweme",v);list.add(one);}
  set(r,"friendFeedData",list);set(r,"hasMore",more);return r;
 }
 private static void set(Object o,String name,Object v)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}

 // ---- TikTok's own requests
 private static String text(Object o,String getter){try{Object v=o==null?null:Bridge.call(o,getter);return v==null?"":v.toString();}catch(Throwable t){return "";}}
 private static List<Person<Object>> load()throws Exception{
  Field f=Class.forName("com.ss.android.ugc.aweme.relation.api.MafUserApiService",true,Bridge.context.getClassLoader()).getDeclaredField("LIZIZ");f.setAccessible(true);Object api=f.get(null);
  Method m=null;for(Method k:api.getClass().getDeclaredMethods())if(k.getName().equals("LIZIZ")&&k.getParameterTypes().length==12)m=k;if(m==null)throw new NoSuchMethodException("people");m.setAccessible(true);
  Object r=Followers.await(m.invoke(api,5,PEOPLE,null,null,null,null,null,null,0,false,null,null));
  List<Person<Object>> out=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(String list:new String[]{"userList","depUserList"}){Object v;try{v=Followers.field(r,list);}catch(NoSuchFieldException e){continue;}if(!(v instanceof List))continue;
   for(Object u:(List<?>)v){Person<Object> p=new Person<>();p.uid=text(u,"getUid");p.sec=text(u,"getSecUid");if(p.uid.isEmpty()||p.sec.isEmpty()||!seen.add(p.uid))continue;try{p.story=((Number)Bridge.call(u,"getStoryStatus")).intValue()>0;}catch(Throwable ignored){}out.add(p);}}
  android.util.Log.i("AISkip","Friends people="+out.size());return out;
 }
 private static void keep(Person<Object> p,Object list){if(list instanceof List)for(Object v:(List<?>)list)if(v!=null&&text(v,"getAid").matches("[0-9]{5,25}"))p.ready.add(v);}
 /** The request TikTok makes when a profile opens. */
 private static void videos(Person<Object> p)throws Exception{
  Method posts=null;for(Method m:Class.forName("X.08yN",true,Bridge.context.getClassLoader()).getDeclaredMethods())if(m.getName().equals("LJFF")&&m.getParameterTypes().length==16&&m.getReturnType().getSimpleName().equals("FeedItemList"))posts=m;
  if(posts==null)throw new NoSuchMethodException("posts");posts.setAccessible(true);
  Object headers=posts.getParameterTypes()[10].getDeclaredConstructor().newInstance(),r=posts.invoke(null,false,p.uid,p.sec,0,p.cursor,PAGE,null,0,0,0,headers,"",false,"others_homepage",null,0);
  if(r==null){p.done=true;return;}keep(p,Bridge.call(r,"getItems"));
  long at=0;boolean more=false;try{at=((Number)Followers.field(r,"maxCursor")).longValue();Object h=Followers.field(r,"hasMore");more=h instanceof Boolean?(Boolean)h:((Number)h).intValue()!=0;}catch(NoSuchFieldException e){warn("cursor",e);}
  p.done=!more||at==0||at==p.cursor;p.cursor=at;
 }
 /** One request for everybody: each answer is TikTok's own card with all stories of one person, photos included. */
 private static List<Object> cards(List<Person<Object>> all)throws Exception{
  Class<?> type=Class.forName("com.ss.android.ugc.aweme.story.api.StoryApi",true,Bridge.context.getClassLoader());Field f=type.getDeclaredField("LIZIZ");f.setAccessible(true);
  Method m=type.getDeclaredMethod("getUserStoriesSingle",String.class,String.class,int.class,String.class);m.setAccessible(true);
  StringBuilder ids=new StringBuilder();for(Person<Object> p:all)ids.append(ids.length()==0?"[":",").append(p.uid);ids.append(']');
  Object v=Followers.field(Followers.await(m.invoke(f.get(null),ids.toString(),null,0,"{}")),"awemes");List<Object> out=new ArrayList<>();
  if(v instanceof List)for(Object card:(List<?>)v){Object story=card==null?null:Bridge.call(card,"getUserStory"),list=story==null?null:Followers.field(story,"stories");
   android.util.Log.i("AISkip","Friends card type="+text(card,"getAwemeType")+" stories="+(list instanceof List?((List<?>)list).size():-1));if(list instanceof List&&!((List<?>)list).isEmpty())out.add(card);}
  return out;
 }
}

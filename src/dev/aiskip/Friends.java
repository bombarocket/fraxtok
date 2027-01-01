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
 private static final String SEEN="friends_seen";private static final long SEEN_FOR=86400000;
 static final int OWN=0,VIDEOS=1,STORIES=2;
 private static final int PEOPLE=30,BATCH=5,PAGE=6,STORY_PAGE=10,REFRESH=1;private static final long FRESH=600000;
 /** One person and what is already loaded from them but not shown yet. */
 static final class Person<T>{String uid="",sec="";boolean story,done;long cursor;final ArrayDeque<T> ready=new ArrayDeque<>();}
 private static final ExecutorService net=Executors.newFixedThreadPool(BATCH,r->{Thread t=new Thread(r,"FraxTok-friends");t.setDaemon(true);return t;});
 // Guarded by the class lock: TikTok asks for one page at a time.
 private static final List<Person<Object>> people=new ArrayList<>();private static String token;private static Map<String,Long> seen;private static long peopleAt;private static int askedMode,peopleMode;private static final int[] turn={0};private static final Set<String> shown=new HashSet<>();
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
  if(askedMode!=mode||people.isEmpty()||refresh&&SystemClock.elapsedRealtime()-peopleAt>FRESH){
   people.clear();token=null;askedMode=peopleMode=mode;turn[0]=0;shown.clear();
   if(!more(null))throw new IllegalStateException("no people");
   peopleAt=SystemClock.elapsedRealtime();
  }
  // Without stories the tab plays videos until the list of people is loaded again.
  if(peopleMode==STORIES){
   List<Object> out=stories(refresh);
   if(!out.isEmpty()||!refresh)return wrap(cl,out,token!=null||!waiting().isEmpty());
   say(I18n.t("Историй у знакомых сейчас нет, показываю ролики","No stories right now, showing videos"));peopleMode=VIDEOS;
  }else if(!refresh&&token!=null)try{more(token);}catch(Exception e){warn("more people",e);}
  List<Object> out=page();
  // Everything was shown already: a pull down starts over.
  if(out.isEmpty()&&refresh){shown.clear();turn[0]=0;for(Person<Object> p:people){p.ready.clear();p.cursor=0;p.done=false;}out=page();}
  if(out.isEmpty()&&refresh)throw new IllegalStateException("no videos");
  boolean more=false;for(Person<Object> p:people)more|=!p.done||!p.ready.isEmpty();
  android.util.Log.i("AISkip","Friends page mode="+peopleMode+" refresh="+refresh+" videos="+out.size()+" more="+more);
  return wrap(cl,out,more);
 }
 // TikTok gives people you may know in pages. Stories are shown from everyone in that list, and those who were not
 // shown for the longest time go first, so pulling the feed down brings other people.
 private static List<Person<Object>> waiting(){List<Person<Object>> out=new ArrayList<>();for(Person<Object> p:people)if(p.story&&!shown.contains(p.uid))out.add(p);return out;}
 private static List<Object> stories(boolean refresh)throws Exception{
  if(seen==null)seen=readSeen(Bridge.prefs.getString(SEEN,""),System.currentTimeMillis());
  if(refresh)shown.clear();
  List<Object> out=new ArrayList<>();
  for(int round=0;round<3&&out.size()<PAGE;round++){
   for(int i=0;i<4&&token!=null&&fresh(waiting(),seen)<STORY_PAGE;i++)try{more(token);}catch(Exception e){if(waiting().isEmpty())throw e;warn("more people",e);break;}
   List<Person<Object>> all=longestAgo(waiting(),seen),part=new ArrayList<>(all.subList(0,Math.min(STORY_PAGE,all.size())));if(part.isEmpty())break;
   try{out.addAll(cards(part));}catch(Exception e){if(out.isEmpty())throw e;warn("more stories",e);break;}long now=System.currentTimeMillis();for(Person<Object> p:part){shown.add(p.uid);seen.put(p.uid,now);}
  }
  Bridge.prefs.edit().putString(SEEN,writeSeen(seen)).apply();
  android.util.Log.i("AISkip","Friends stories refresh="+refresh+" shown="+out.size()+" waiting="+waiting().size()+" people="+people.size()+" more="+(token!=null));return out;
 }
 static <T> int fresh(List<Person<T>> all,Map<String,Long> seen){int n=0;for(Person<T> p:all)if(!seen.containsKey(p.uid))n++;return n;}
 /** Never shown first, then the ones shown longest ago; TikTok's order otherwise. */
 static <T> List<Person<T>> longestAgo(List<Person<T>> all,Map<String,Long> seen){
  List<Person<T>> out=new ArrayList<>(all);Collections.sort(out,(a,b)->{Long x=seen.get(a.uid),y=seen.get(b.uid);return Long.compare(x==null?0:x,y==null?0:y);});return out;
 }
 static Map<String,Long> readSeen(String s,long now){
  Map<String,Long> out=new LinkedHashMap<>();
  for(String one:s.split(",")){String[] p=one.split(":");if(p.length==2&&p[0].matches("[0-9]{1,25}")&&p[1].matches("[0-9]{1,15}")){long at=Long.parseLong(p[1]);if(at<=now&&now-at<SEEN_FOR)out.put(p[0],at);}}
  return out;
 }
 static String writeSeen(Map<String,Long> seen){
  List<Map.Entry<String,Long>> all=new ArrayList<>(seen.entrySet());Collections.sort(all,(a,b)->Long.compare(b.getValue(),a.getValue()));
  StringBuilder b=new StringBuilder();for(int i=0;i<all.size()&&i<400;i++)b.append(i==0?"":",").append(all.get(i).getKey()).append(':').append(all.get(i).getValue());return b.toString();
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
 /** Adds the next page of people. False if TikTok gave nobody new. */
 private static boolean more(String from)throws Exception{
  Field f=Class.forName("com.ss.android.ugc.aweme.relation.api.MafUserApiService",true,Bridge.context.getClassLoader()).getDeclaredField("LIZIZ");f.setAccessible(true);Object api=f.get(null);
  Method m=null;for(Method k:api.getClass().getDeclaredMethods())if(k.getName().equals("LIZIZ")&&k.getParameterTypes().length==12)m=k;if(m==null)throw new NoSuchMethodException("people");m.setAccessible(true);
  Object r=Followers.await(m.invoke(api,5,PEOPLE,from,null,null,null,null,null,0,false,null,null));
  Set<String> known=new HashSet<>();for(Person<Object> p:people)known.add(p.uid);int before=people.size();
  for(String list:new String[]{"userList","depUserList"}){Object v;try{v=Followers.field(r,list);}catch(NoSuchFieldException e){continue;}if(!(v instanceof List))continue;
   for(Object u:(List<?>)v){Person<Object> p=new Person<>();p.uid=text(u,"getUid");p.sec=text(u,"getSecUid");if(p.uid.isEmpty()||p.sec.isEmpty()||!known.add(p.uid))continue;try{p.story=((Number)Bridge.call(u,"getStoryStatus")).intValue()>0;}catch(Throwable ignored){}people.add(p);}}
  String next=null;try{Object t=Followers.field(r,"nextPageToken"),h=Followers.field(r,"hasMore");if(Boolean.TRUE.equals(h)&&t!=null&&!t.toString().isEmpty()&&!t.toString().equals(from))next=t.toString();}catch(NoSuchFieldException e){warn("pages",e);}
  // A page with nobody new ends the list, otherwise a looping answer would be asked for again and again.
  token=people.size()>before?next:null;
  android.util.Log.i("AISkip","Friends people="+people.size()+" more="+(token!=null));return people.size()>before;
 }
 private static void keep(Person<Object> p,Object list){if(list instanceof List)for(Object v:(List<?>)list)if(v!=null&&text(v,"getAid").matches("[0-9]{5,25}"))p.ready.add(v);}
 static final class Posts{List<?> items=new ArrayList<>();long cursor;boolean more;}
 /** The request TikTok makes when a profile opens. */
 static Posts posts(String uid,String sec,long cursor,int count)throws Exception{
  Method posts=null;for(Method m:Class.forName("X.08yN",true,Bridge.context.getClassLoader()).getDeclaredMethods())if(m.getName().equals("LJFF")&&m.getParameterTypes().length==16&&m.getReturnType().getSimpleName().equals("FeedItemList"))posts=m;
  if(posts==null)throw new NoSuchMethodException("posts");posts.setAccessible(true);
  Object headers=posts.getParameterTypes()[10].getDeclaredConstructor().newInstance(),r=posts.invoke(null,false,uid,sec,0,cursor,count,null,0,0,0,headers,"",false,"others_homepage",null,0);
  Posts out=new Posts();if(r==null)return out;Object items=Bridge.call(r,"getItems");if(items instanceof List)out.items=(List<?>)items;
  long at=0;boolean more=false;try{at=((Number)Followers.field(r,"maxCursor")).longValue();Object h=Followers.field(r,"hasMore");more=h instanceof Boolean?(Boolean)h:((Number)h).intValue()!=0;}catch(NoSuchFieldException e){warn("cursor",e);}
  out.more=more&&at!=0&&at!=cursor;out.cursor=at;return out;
 }
 private static void videos(Person<Object> p)throws Exception{Posts r=posts(p.uid,p.sec,p.cursor,PAGE);keep(p,r.items);p.done=!r.more;p.cursor=r.cursor;}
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

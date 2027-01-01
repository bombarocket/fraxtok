package dev.aiskip;

import android.app.Activity;
import android.view.View;
import java.util.*;

/**
 * The last 30 clips of this run, so that a clip lost to a feed refresh can be opened again even with the watch history
 * off. Lives in memory; only the id of the very last clip is kept on disk, for when Android closes TikTok.
 */
final class Recent {
 private Recent(){}
 static final String KEY="return_clip";private static final String LAST="last_clip";static final int KEEP=30;private static final long RETURN_FOR=45*60000;
 private static final LinkedHashMap<String,WatchHistory.Item> clips=new LinkedHashMap<>();
 /** For each feed on screen: the clip on its first page and the one watched last. */
 private static final Map<View,String[]> feeds=new WeakHashMap<>();
 private static String noted="";private static boolean started;
 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(KEY,true);}

 private static java.lang.ref.WeakReference<View> at=new java.lang.ref.WeakReference<>(null);private static int atPage;
 /** The feed has moved on to a page whose video has not started yet, or never will (a live card). */
 static boolean moved(Activity a){try{View pager=Screen.pager(a);return pager!=null&&pager==at.get()&&((Number)Bridge.call(pager,"getCurrentItem")).intValue()!=atPage;}catch(Throwable t){return false;}}

 /** Called on each playback tick. */
 static void seen(Object aweme,String id,long position){
  if(position<1500||id.equals(noted))return;noted=id;
  String author="",text="";try{author=String.valueOf(Bridge.call(Bridge.call(aweme,"getAuthor"),"getUniqueId"));}catch(Throwable ignored){}try{Object d=Bridge.call(aweme,"getDesc");if(d!=null)text=d.toString();}catch(Throwable ignored){}
  add(new WatchHistory.Item(id,author,text.length()>400?text.substring(0,400):text,System.currentTimeMillis()));
 }
 static synchronized void add(WatchHistory.Item item){clips.remove(item.id);clips.put(item.id,item);Iterator<String> it=clips.keySet().iterator();while(clips.size()>KEEP){it.next();it.remove();}}
 static synchronized List<WatchHistory.Item> list(){List<WatchHistory.Item> out=new ArrayList<>(clips.values());Collections.reverse(out);return out;}
 static synchronized boolean has(String id){return clips.containsKey(id);}

 /** The first page shows another clip than before: the feed was reloaded. Returns the clip that got lost, or null. */
 static String lost(String[] feed,int page,String id){
  String back=null;
  if(page==0){if(feed[0]!=null&&!feed[0].equals(id)&&feed[1]!=null&&!feed[1].equals(id))back=feed[1];feed[0]=id;}
  feed[1]=id;return back;
 }
 /** A new clip has started, main thread. */
 static void focus(String id){
  try{
   Activity a=Bridge.recoverActivity();View pager=Screen.pager(a);if(pager==null)return;
   int page=((Number)Bridge.call(pager,"getCurrentItem")).intValue();String[] feed=feeds.get(pager);if(feed==null)feeds.put(pager,feed=new String[2]);
   at=new java.lang.ref.WeakReference<>(pager);atPage=page;
   String first=feed[0],last=feed[1],back=lost(feed,page,id);
   android.util.Log.i("AISkip","Feed page="+page+" first="+first+" last="+last+" lost="+back+(back==null?"":" seen="+has(back)));
   if(!started){started=true;if(back==null)back=before(Bridge.prefs.getString(LAST,""),id,System.currentTimeMillis());}
   else if(back!=null&&!has(back))back=null;
   if(back==null||!enabled())return;final String clip=back;
   Bridge.MAIN.postDelayed(()->{if(id.equals(Bridge.currentId))Bridge.showChip("back:"+clip,I18n.t("Вернуть прошлый ролик","Back to the last video"),()->{Activity on=Bridge.recoverActivity();if(on!=null)WatchHistory.open(on,clip);},8000);},500);
  }catch(Throwable t){android.util.Log.w("AISkip","Recent: "+t.getClass().getSimpleName());}
 }
 /** The clip TikTok was closed on, if that was not long ago. */
 static String before(String saved,String now,long time){
  String[] p=saved.split(":");if(p.length!=2||!p[0].matches("[0-9]{5,25}")||!p[1].matches("[0-9]{1,15}")||p[0].equals(now))return null;
  long age=time-Long.parseLong(p[1]);return age>=0&&age<RETURN_FOR?p[0]:null;
 }
 static void paused(){if(Bridge.prefs!=null&&enabled()&&!noted.isEmpty())Bridge.prefs.edit().putString(LAST,noted+":"+System.currentTimeMillis()).apply();}
}

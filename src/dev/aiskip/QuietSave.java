package dev.aiskip;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.widget.*;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Consumer;
import top.canyie.pine.*;
import top.canyie.pine.callback.MethodHook;

/** Ghost mode for the bookmark button: the video goes to a list on this phone and TikTok gets no request, so the author is not told. */
final class QuietSave {
 static final String KEY="quiet_save";static final int KEEP=2000,SHOW=200;
 static final class Item{final String id,author,text;final long at;Item(String i,String a,String t,long w){id=i;author=a;text=t;at=w;}}
 private static SQLiteOpenHelper helper;private static boolean pageHooked;
 private QuietSave(){}
 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(KEY,false);}

 static void install(ClassLoader cl){
  try{
   Class<?> vm=Class.forName("com.ss.android.ugc.aweme.feed.favorite.VideoFavoriteVM",false,cl);
   MethodHook hook=new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){
    if(!enabled())return;
    try{
     // Taking a video out of TikTok's own favourites works as usual.
     if(Boolean.TRUE.equals(Bridge.call(f.thisObject,"I93")))return;
     Object item=Bridge.call(f.thisObject,"getItem"),aweme=item==null?null:Bridge.call(item,"getAweme");String id=aweme==null?"":read(aweme,"getAid");
     if(!id.matches("[0-9]{5,25}")){f.setResult(null);say(I18n.t("Не получилось сохранить","Could not save"));return;}
     f.setResult(null);toggle(aweme,id);
    }catch(Throwable t){
     // Never fall back to a request the author would see.
     f.setResult(null);say(I18n.t("Тихое сохранение не сработало, ничего не отправлено","Quiet save failed, nothing was sent"));android.util.Log.w("AISkip","Quiet save: "+t.getClass().getSimpleName());
    }
   }};
   Pine.hook(vm.getDeclaredMethod("G93",String.class),hook);Pine.hook(vm.getDeclaredMethod("H93",String.class,boolean.class),hook);
   // Other ways to the same request: the feed's quick button and the older screens. Only the id is known there.
   int more=0;for(Method m:Class.forName("com.ss.android.ugc.aweme.favorites.business.aweme.AwemeCollectionAgent",false,cl).getDeclaredMethods())if(m.getName().equals("collect")&&m.getParameterTypes().length==4&&!m.isBridge()){Pine.hook(m,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){if(enabled()){f.setResult(null);byId(f.args[0]);}}});more++;}
   Method old=Class.forName("X.0rAn",false,cl).getDeclaredMethod("sendRequest",Object[].class);
   Pine.hook(old,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){if(!enabled())return;Object[] v=(Object[])f.args[0];if(v!=null&&v.length>2&&Integer.valueOf(2).equals(v[0])&&Integer.valueOf(1).equals(v[2])){f.setResult(false);byId(v[1]);}}});more++;
   android.util.Log.i("AISkip","Quiet save installed, extra "+more);
  }catch(Throwable t){android.util.Log.w("AISkip","Quiet save unavailable: "+t.getClass().getSimpleName());}
 }
 private static void byId(Object id){String s=String.valueOf(id);if(s.matches("[0-9]{5,25}"))toggle(null,s);else say(I18n.t("Не получилось сохранить","Could not save"));}
 private static String read(Object o,String name){try{Object v=o==null?null:Bridge.call(o,name);return v==null?"":v.toString();}catch(Throwable t){return "";}}
 private static void say(String s){Bridge.MAIN.post(()->Toast.makeText(Bridge.context,s,Toast.LENGTH_SHORT).show());}

 private static synchronized SQLiteDatabase db(){
  if(helper==null)helper=new SQLiteOpenHelper(Bridge.context,"fraxtok_saved.db",null,1){
   public void onCreate(SQLiteDatabase d){d.execSQL("CREATE TABLE saved(id TEXT PRIMARY KEY,author TEXT,body TEXT,at INTEGER)");}
   public void onUpgrade(SQLiteDatabase d,int a,int b){}
  };
  return helper.getWritableDatabase();
 }
 private static void work(Runnable r){Thread t=new Thread(()->{try{r.run();}catch(Throwable e){say(I18n.t("Не получилось сохранить","Could not save"));android.util.Log.w("AISkip","Quiet save: "+e.getClass().getSimpleName());}},"FraxTok-saved");t.setDaemon(true);t.start();}
 private static void toggle(Object aweme,String id){
  Object user=null;try{user=Bridge.call(aweme,"getAuthor");}catch(Throwable ignored){}final String author=read(user,"getUniqueId"),text=read(aweme,"getDesc");
  work(()->{SQLiteDatabase d=db();synchronized(QuietSave.class){
   if(d.delete("saved","id=?",new String[]{id})>0){say(I18n.t("Убрано из тихих сохранений","Removed from quiet saves"));return;}
   ContentValues v=new ContentValues();v.put("id",id);v.put("author",author);v.put("body",text.length()>400?text.substring(0,400):text);v.put("at",System.currentTimeMillis());
   d.insertOrThrow("saved",null,v);d.execSQL("DELETE FROM saved WHERE at<(SELECT at FROM saved ORDER BY at DESC LIMIT 1 OFFSET "+KEEP+")");
   say(I18n.t("Сохранено тихо, автор не узнает","Saved quietly, the author is not told"));
  }});
 }
 static List<Item> all(){List<Item> out=new ArrayList<>();try(Cursor c=db().query("saved",new String[]{"id","author","body","at"},null,null,null,null,"at DESC",Integer.toString(SHOW))){while(c.moveToNext())out.add(new Item(c.getString(0),c.getString(1),c.getString(2),c.getLong(3)));}return out;}

 static void page(Activity a,Object theme,LinearLayout body){
  LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);body.addView(list);
  ModUi.note(a,theme,body,I18n.t("Список хранится только на этом телефоне. В избранном TikTok этих роликов не будет, поэтому автору ничего не приходит. Чтобы убрать ролик, нажми закладку ещё раз.","The list is kept only on this phone. These videos are not in TikTok's favourites, so the author gets nothing. Tap the bookmark again to remove a video."));
  work(()->{final List<Item> items=all();Bridge.MAIN.post(()->{if(a.isFinishing())return;try{
   if(items.isEmpty()){ModUi.note(a,theme,list,I18n.t("Пока пусто. Включи тихое сохранение и нажми закладку на ролике","Empty for now. Turn on quiet saves and tap the bookmark on a video"));return;}
   LinearLayout card=ModUi.card(theme);SimpleDateFormat f=new SimpleDateFormat("d MMM",Locale.getDefault());
   for(Item i:items){String s=i.text.replaceAll("\\s+"," ").trim();if(s.length()>70)s=s.substring(0,70).trim()+"…";card.addView(ModUi.row(theme,"ic_star",(i.author.isEmpty()?I18n.t("Видео","Video"):"@"+i.author)+(s.isEmpty()?"":"\n"+s),ModUi.value(a,f.format(new Date(i.at))),()->WatchHistory.open(a,i.id)));}
   list.addView(card);
  }catch(Throwable t){android.util.Log.w("AISkip","Quiet saves page: "+t.getClass().getSimpleName());}});});
 }
 static void rows(Activity a,Object theme,LinearLayout body)throws Exception{
  LinearLayout card=ModUi.card(theme);
  card.addView(ModUi.quiet(theme,I18n.t("Сохранять ролики тихо","Save videos quietly"),"ic_eye_closed",KEY,false,null));
  card.addView(ModUi.row(theme,"ic_star",I18n.t("Тихие сохранения","Quiet saves"),null,()->ModUi.openPage(a,theme,I18n.t("Тихие сохранения","Quiet saves"),b->page(a,theme,b))));
  body.addView(card);
  ModUi.note(a,theme,body,I18n.t("Закладка кладёт ролик в список на телефоне, автору не приходит уведомление.","The bookmark puts the video in a list on the phone, the author gets no notification."));
 }
 static boolean ghost(String title){String s=title==null?"":title.toLowerCase(Locale.ROOT);return s.contains("призрак")||s.contains("ghost");}
 /** The base mod builds its ghost page itself: our rows are added under its own. */
 @SuppressWarnings("unchecked")
 static void ghostPage(Activity a,Object theme){
  if(pageHooked)return;pageHooked=true;
  try{
   Method m=Bridge.method(Class.forName("Z.ag",true,theme.getClass().getClassLoader()),"a",String.class,Consumer.class);
   Pine.hook(m,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){
    if(!ghost((String)f.args[0])||f.args[1]==null)return;final Consumer<LinearLayout> old=(Consumer<LinearLayout>)f.args[1];
    f.args[1]=(Consumer<LinearLayout>)body->{old.accept(body);try{Activity now=Bridge.recoverActivity();rows(now==null?a:now,theme,body);}catch(Throwable t){android.util.Log.w("AISkip","Ghost rows: "+t.getClass().getSimpleName());}};
   }});
  }catch(Throwable t){android.util.Log.w("AISkip","Ghost page: "+t.getClass().getSimpleName());}
 }
}

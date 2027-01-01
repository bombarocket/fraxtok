package dev.aiskip;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.net.Uri;

import android.text.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** Watched videos with search. Off until the user turns it on; stored only in this phone's private storage. */
final class WatchHistory {
 private WatchHistory(){}
 static final String KEY="watch_history";static final int KEEP=5000,SHOW=60;
 static final class Item {final String id,author,text;final long time;Item(String id,String author,String text,long time){this.id=id;this.author=author;this.text=text;this.time=time;}}
 private static SQLiteOpenHelper helper;private static String lastId="";
 // One short-lived thread: disk work never runs on the player's thread.
 private static final ThreadPoolExecutor disk=new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,new LinkedBlockingQueue<>(64),r->{Thread t=new Thread(r,"FraxTok-history");t.setDaemon(true);return t;},new ThreadPoolExecutor.DiscardOldestPolicy());
 static{disk.allowCoreThreadTimeOut(true);}

 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(KEY,false);}
 private static synchronized SQLiteDatabase db(){
  if(helper==null)helper=new SQLiteOpenHelper(Bridge.context,"fraxtok_history.db",null,1){
   public void onCreate(SQLiteDatabase d){d.execSQL("CREATE TABLE seen(id TEXT PRIMARY KEY,author TEXT,body TEXT,find TEXT,at INTEGER)");d.execSQL("CREATE INDEX seen_at ON seen(at)");}
   public void onUpgrade(SQLiteDatabase d,int from,int to){}
  };
  return helper.getWritableDatabase();
 }
 private static String read(Object o,String name){try{Object v=o==null?null:Bridge.call(o,name);return v==null?"":v.toString();}catch(Throwable t){return "";}}
 /** SQLite's LIKE ignores case only for Latin letters, so a lower-case copy is searched instead. */
 static String key(String s){return s.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("\\s+"," ").trim();}
 static String[] patterns(String query){String k=key(query);if(k.isEmpty())return new String[0];String[] w=k.split(" ");for(int i=0;i<w.length;i++)w[i]="%"+w[i].replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";return w;}

 /** Called while a video plays; stores it once it has been on screen for 2 seconds of playback. */
 static void seen(Object aweme,String id,long position){
  if(position<2000||id.equals(lastId)||!enabled())return;lastId=id;
  Object user=null;try{user=Bridge.call(aweme,"getAuthor");}catch(Throwable ignored){}
  final String author=read(user,"getUniqueId"),nick=read(user,"getNickname"),text=read(aweme,"getDesc");final long now=System.currentTimeMillis();
  disk.execute(()->{try{
   ContentValues v=new ContentValues();v.put("id",id);v.put("author",author);v.put("body",text.length()>400?text.substring(0,400):text);v.put("find",key("@"+author+" "+nick+" "+text));v.put("at",now);
   SQLiteDatabase d=db();d.insertWithOnConflict("seen",null,v,SQLiteDatabase.CONFLICT_REPLACE);
   d.execSQL("DELETE FROM seen WHERE at<(SELECT at FROM seen ORDER BY at DESC LIMIT 1 OFFSET "+KEEP+")");
  }catch(Throwable t){android.util.Log.w("AISkip","History: "+t.getClass().getSimpleName());}});
 }
 static List<Item> find(String query){
  List<Item> out=new ArrayList<>();String[] p=patterns(query);StringBuilder w=new StringBuilder();for(int i=0;i<p.length;i++)w.append(i==0?"":" AND ").append("find LIKE ? ESCAPE '\\'");
  try(Cursor c=db().query("seen",new String[]{"id","author","body","at"},p.length==0?null:w.toString(),p.length==0?null:p,null,null,"at DESC",String.valueOf(SHOW))){while(c.moveToNext())out.add(new Item(c.getString(0),c.getString(1),c.getString(2),c.getLong(3)));}
  return out;
 }
 /** Videos remembered since the given time and the author watched most. Not on the main thread. */
 static String[] year(long from){
  String[] a={Long.toString(from)};String n="0",who="";
  try(Cursor c=db().rawQuery("SELECT count(*) FROM seen WHERE at>=?",a)){if(c.moveToNext())n=c.getString(0);}
  try(Cursor c=db().rawQuery("SELECT author FROM seen WHERE at>=? AND author<>'' GROUP BY author HAVING count(*)>1 ORDER BY count(*) DESC LIMIT 1",a)){if(c.moveToNext())who=c.getString(0);}
  return new String[]{n,who};
 }
 static void clear(Runnable done){disk.execute(()->{try{db().delete("seen",null,null);}catch(Throwable ignored){}lastId="";Bridge.MAIN.post(done);});}

 static void open(Activity a,String id){
  if(!id.matches("[0-9]{5,25}"))return;
  try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("snssdk1233://aweme/detail/"+id)).setPackage(a.getPackageName()));}catch(Throwable t){Toast.makeText(a,I18n.t("Не удалось открыть видео","Could not open the video"),Toast.LENGTH_SHORT).show();}
 }
 static void page(Activity a,Object theme,LinearLayout body)throws Exception{
  LinearLayout top=ModUi.card(theme);body.addView(top);
  top.addView(ModUi.toggle(a,theme,I18n.t("Запоминать просмотренное","Remember watched videos"),KEY,false,"ic_clock"));
  ModUi.note(a,theme,body,I18n.t("Хранится только на этом телефоне, до 5000 видео. Записываются ролики, которые ты смотрел дольше 2 секунд.","Kept only on this phone, up to 5,000 videos. Videos watched for over 2 seconds are saved."));
  EditText input=new EditText(a);input.setSingleLine(true);input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);input.setTextColor(ModUi.textColor(theme));input.setHintTextColor(0xFF888888);input.setHint(I18n.t("Слово из описания или @ник","Word from the caption or @handle"));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.leftMargin=lp.rightMargin=Bridge.dp(a,12);body.addView(input,lp);
  LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);body.addView(list,new LinearLayout.LayoutParams(-1,-2));
  final int[] turn={0};
  Runnable load=()->{final int mine=++turn[0];final String q=input.getText().toString();disk.execute(()->{List<Item> found;try{found=find(q);}catch(Throwable t){found=new ArrayList<>();}final List<Item> items=found;Bridge.MAIN.post(()->{if(mine==turn[0]&&!a.isFinishing())show(a,theme,list,items,q);});});};
  input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int x,int y,int z){}public void onTextChanged(CharSequence s,int x,int y,int z){}public void afterTextChanged(Editable e){Bridge.MAIN.removeCallbacks(load);Bridge.MAIN.postDelayed(load,250);}});
  LinearLayout end=ModUi.card(theme);body.addView(end);
  end.addView(ModUi.row(theme,"ic_restart",I18n.t("Очистить историю","Clear history"),null,()->new android.app.AlertDialog.Builder(a).setTitle(I18n.t("Удалить всю историю просмотров?","Delete the whole watch history?")).setMessage(I18n.t("Вернуть её не получится.","This cannot be undone.")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(I18n.t("Удалить","Delete"),(d,i)->clear(load)).show()));
  load.run();
 }
 private static void show(Activity a,Object theme,LinearLayout list,List<Item> items,String query){
  try{list.removeAllViews();
   // With the history off the page still lists what was watched since TikTok started; nothing of it is written down.
   if(!enabled()&&query.trim().isEmpty()){List<Item> recent=Recent.list();if(!recent.isEmpty()){ModUi.heading(a,theme,list,I18n.t("Последние ролики","Latest videos"));items=recent;}}
   if(items.isEmpty()){ModUi.note(a,theme,list,!query.trim().isEmpty()?I18n.t("Ничего не нашлось.","Nothing found."):enabled()?I18n.t("Пока пусто. Посмотри пару роликов и вернись.","Empty for now. Watch a few videos and come back."):I18n.t("Включи запоминание, и просмотренные ролики появятся здесь.","Turn it on and watched videos will appear here."));return;}
   LinearLayout card=ModUi.card(theme);SimpleDateFormat f=new SimpleDateFormat("d MMM, HH:mm",Locale.getDefault());
   for(Item it:items){String text=it.text.replaceAll("\\s+"," ").trim();if(text.length()>70)text=text.substring(0,70).trim()+"…";
    card.addView(ModUi.row(theme,"ic_clock","@"+it.author+(text.isEmpty()?"":"\n"+text),ModUi.value(a,f.format(new Date(it.time))),()->open(a,it.id)));}
   list.addView(card);
  }catch(Throwable t){android.util.Log.w("AISkip","History page: "+t.getClass().getSimpleName());}
 }
}

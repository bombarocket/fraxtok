package dev.aiskip;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.Toast;
import java.net.*;
import java.util.Locale;
import java.util.regex.*;

/** Lightweight update checker backed by GitHub Releases (version.json). */
final class Updater {
 static final int MOD_BUILD=49;
 static final String MOD_VERSION="v47.2";
 /** The build the What's New window describes. A small fix does not open it again. */
 static final int NOTES_BUILD=45;
 static final String DEFAULT_URL="https://raw.githubusercontent.com/bombarocket/fraxtok/main/version.json";
 static final String LOCAL="http://127.0.0.1:";
 static volatile boolean checking;
 static volatile Info pending;
 static volatile int shownBuild;
 static volatile AlertDialog showing;
 private static boolean shownRequired,restored;
 /** The last answer that offered an update, so the window appears at the next start before the network answers. */
 private static final String BODY="update_body",LATER="dismissed_update_at";
 static final long EVERY=10*60000L,REMIND=24*3600000L;
 static boolean due(long now,long last){return last<=0||now<last||now-last>=EVERY;}
 /** "Later" hides a build for a day. */
 static boolean snoozed(int build,int dismissed,long at,long now){return build<=dismissed&&now>=at&&now-at<REMIND;}
 private static boolean snoozed(Info i){return !i.required&&snoozed(i.build,Bridge.prefs.getInt("dismissed_update_build",0),Bridge.prefs.getLong(LATER,0),System.currentTimeMillis());}
 private static void restore(){
  if(restored||Bridge.prefs==null)return;restored=true;
  Info i=parse(Bridge.prefs.getString(BODY,""),MOD_BUILD);
  if(i!=null&&pending==null&&(i.required||Bridge.prefs.getBoolean("auto_update_check",true))&&!snoozed(i))pending=i;
 }

 static final class Info {
  final int build;final boolean required;
  final String version,apkUrl,notes;
  /** The same build as a light update, if version.json offers one with a valid signature. */
  Patch patch;String patchUrl="";int patchSize;
  Info(int b,String v,String u,String n){this(b,v,u,n,false);}
  Info(int b,String v,String u,String n,boolean r){build=b;version=v;apkUrl=u;notes=n;required=r;}
 }

 private static String jsonString(String raw,String key){
  Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(raw);
  if(!m.find())return "";
  return m.group(1).replace("\\n","\n").replace("\\\"","\"").replace("\\\\","\\").trim();
 }

 private static int jsonInt(String raw,String key){
  Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*([0-9]+)").matcher(raw);
  return m.find()?Integer.parseInt(m.group(1)):0;
 }

 /** The support page from version.json. Only Telegram links are accepted, so a changed file cannot send people elsewhere. */
 static String supportUrl(String raw){if(raw==null)return "";String u=jsonString(raw,"supportUrl");return u.matches("https://t\\.me/[A-Za-z0-9_]{4,64}(/[0-9]{1,9})?")?u:"";}

 static Info parse(String raw,int currentBuild){
  if(raw==null||raw.trim().isEmpty())return null;
  try{
   int build=jsonInt(raw,"build");
   String version=jsonString(raw,"version");
   String apkUrl=jsonString(raw,"apkUrl");
   String notes=jsonString(raw,"notes");
   if(build<=currentBuild||!apkUrl.startsWith("https://"))return null;
   if(version.isEmpty())version="v"+build;
   Info info=new Info(build,version,apkUrl,notes,currentBuild<jsonInt(raw,"minBuild"));
   Patch p=Patch.parse(jsonInt(raw,"patchAbi")+"\n"+build+"\n"+jsonString(raw,"patchSha256").toLowerCase(Locale.US)+"\n"+jsonString(raw,"patchSig"));
   String url=jsonString(raw,"patchUrl");
   if(p!=null&&(url.startsWith("https://github.com/bombarocket/fraxtok/")||url.startsWith(LOCAL)&&!LightUpdate.testUrl().isEmpty())){info.patch=p;info.patchUrl=url;info.patchSize=jsonInt(raw,"patchSize");}
   return info;
  }catch(Exception ignored){return null;}
 }

 static void check(boolean manual){
  if(Bridge.prefs==null||Bridge.context==null||checking)return;
  long now=System.currentTimeMillis();
  if(!manual){
   if(!Bridge.prefs.getBoolean("update_required",false)&&!Bridge.prefs.getBoolean("auto_update_check",true))return;
   if(!Bridge.prefs.getBoolean("update_required",false)&&!due(now,Bridge.prefs.getLong("last_update_check",0)))return;
  }
  checking=true;
  Thread t=new Thread(()->{
   HttpURLConnection c=null;
   try{
    String url=Bridge.prefs.getString("update_url",DEFAULT_URL);
    if(!url.startsWith("https://"))url=DEFAULT_URL;String local=LightUpdate.testUrl();if(!local.isEmpty())url=local;
    String fetchUrl=url;
    if(url.equals(DEFAULT_URL))fetchUrl=url+"?t="+(manual?System.currentTimeMillis():(System.currentTimeMillis()/60000L));
    c=(HttpURLConnection)new URL(fetchUrl).openConnection();
    c.setInstanceFollowRedirects(true);
    c.setConnectTimeout(6000);c.setReadTimeout(6000);
    c.setRequestProperty("Cache-Control","no-cache");
    int code=c.getResponseCode();
    if(code!=200){android.util.Log.w("AISkipUpdater","Check HTTP="+code);if(manual)toast(I18n.t("Сервер обновлений недоступен (HTTP "+code+")","Update server unavailable (HTTP "+code+")"));return;}
    String body=Engine.read(c.getInputStream(),32*1024);
    Bridge.prefs.edit().putLong("last_update_check",System.currentTimeMillis()).apply();
    Support.remember(supportUrl(body));
    Info info=parse(body,MOD_BUILD);Bridge.prefs.edit().putBoolean("update_required",info!=null&&info.required).putString(BODY,info==null?"":body).apply();
    // The window may come from the saved answer. Take it down if the server no longer says the same.
    Bridge.MAIN.post(()->{AlertDialog open=showing;if(open!=null&&open.isShowing()&&(info==null||info.build!=shownBuild||info.required!=shownRequired)){shownBuild=0;open.dismiss();}});
    if(info==null){pending=null;Activity act=Bridge.recoverActivity();android.util.Log.i("AISkipUpdater","Up to date current="+MOD_BUILD+" activity="+(act==null?"null":act.getClass().getSimpleName()));if(manual)toast(I18n.t("Установлена последняя версия ("+MOD_VERSION+")","Up to date ("+MOD_VERSION+")"));return;}
    android.util.Log.i("AISkipUpdater","Update available current="+MOD_BUILD+" remote="+info.build+" version="+info.version);
    if(!manual&&(info.build<=LightUpdate.installed||snoozed(info)))return;
    pending=info;
    Bridge.MAIN.post(()->{Activity a=Bridge.recoverActivity();android.util.Log.i("AISkipUpdater","Prompt dispatch activity="+(a==null?"null":a.getClass().getSimpleName()));prompt(a,info,manual);});
   }catch(Throwable e){
    android.util.Log.w("AISkipUpdater","Check failed: "+e.getClass().getSimpleName());
    if(manual)toast(I18n.t("Не удалось проверить обновления","Failed to check for updates"));
   }finally{
    if(c!=null)c.disconnect();
    checking=false;
   }
  },"AI-update-check");
  t.setDaemon(true);
  t.start();
 }

 static final String SEEN="release_notes_build";
 static boolean shouldShowNotes(int seen,int build){return seen>0&&seen<build;}
 static void initNotes(){
  if(!Bridge.prefs.contains(SEEN)){
   // v37 and older already set this migration flag. Fresh installs start at the current build.
   int prior=Bridge.prefs.contains("local_v24")?NOTES_BUILD-1:NOTES_BUILD;
   Bridge.prefs.edit().putInt(SEEN,prior).apply();
  }
 }
 static Dialog notes;
 static boolean showNotes(Activity a,boolean manual){
  if(notes!=null&&notes.isShowing())return true;
  if(!manual&&!shouldShowNotes(Bridge.prefs.getInt(SEEN,NOTES_BUILD),NOTES_BUILD))return false;
  try{
   notes=WhatsNew.create(a);
   notes.setOnDismissListener(d->{if(notes==d)notes=null;});
   notes.show();
   Bridge.prefs.edit().putInt(SEEN,MOD_BUILD).apply();
   return true;
  }catch(RuntimeException e){notes=null;return false;}
 }

 static void onResume(Activity a){
  restore();
  Info info=pending;
  if(info!=null&&a!=null&&!a.isFinishing()){prompt(a,info,false);return;}
  if(!readyActivity(a)||Bridge.prefs==null||Bridge.prefs.getBoolean("update_required",false))return;
  if(showing!=null&&showing.isShowing())return;
  if(shouldShowNotes(Bridge.prefs.getInt(SEEN,NOTES_BUILD),NOTES_BUILD)){
   // Let the current activity draw before attaching the dialog.
   Bridge.MAIN.postDelayed(()->{
    if(Bridge.activity.get()==a&&readyActivity(a)&&pending==null&&!Bridge.prefs.getBoolean("update_required",false)
      &&(showing==null||!showing.isShowing()))showNotes(a,false);
   },1200);
  }else if((notes==null||!notes.isShowing())&&!AdBase.maybeAsk(a)){Support.maybeAsk(a);Bridge.MAIN.postDelayed(()->Season.streaks(0),2500);}
 }

 private static boolean readyActivity(Activity a){
  if(a==null||a.isFinishing())return false;
  try{if(a.isDestroyed())return false;}catch(Throwable ignored){}
  String cls=a.getClass().getName().toLowerCase(Locale.US);
  return !cls.contains("splash")&&!cls.contains("launcher");
 }

 private static void prompt(Activity a,Info info,boolean manual){
  if(!manual&&!readyActivity(a))return;
  if(a==null||a.isFinishing())return;
  if(!manual&&!info.required&&shownBuild==info.build)return;
  AlertDialog open=showing;if(open!=null&&open.isShowing())return;
  try{
   if(notes!=null&&notes.isShowing())notes.dismiss();
   String msg=(info.required?I18n.t("Эта версия мода больше не поддерживается. Чтобы TikTok работал дальше, установи обновление.\n\n","This mod version is no longer supported. Install the update to keep using TikTok.\n\n"):"")+(info.notes.isEmpty()?I18n.t("Доступна новая сборка мода.","A new mod build is available."):info.notes)+"\n\n"+I18n.t("Текущая версия: "+MOD_VERSION+" → Новая: "+info.version,"Current: "+MOD_VERSION+" → New: "+info.version)
    +(LightUpdate.ready(info)?"\n\n"+I18n.t("Скачается "+LightUpdate.size(info.patchSize)+", переустанавливать не нужно.","Download: "+LightUpdate.size(info.patchSize)+", no reinstall needed."):"");
   AlertDialog.Builder b=new AlertDialog.Builder(a)
    .setTitle((info.required?I18n.t("Нужно обновить "+Brand.NAME+" ","Update required: "+Brand.NAME+" "):I18n.t("Обновление "+Brand.NAME+" ",Brand.NAME+" Update "))+info.version)
    .setMessage(msg)
    .setCancelable(!info.required)
    .setPositiveButton(LightUpdate.ready(info)?I18n.t("Обновить","Update"):I18n.t("Скачать","Download"),(d,w)->{
     pending=info.required?info:null;
     if(LightUpdate.ready(info))LightUpdate.start(a,info);else download(a,info);
    });
   if(!info.required)b.setNegativeButton(I18n.t("Позже","Later"),(d,w)->{pending=null;Bridge.prefs.edit().putInt("dismissed_update_build",info.build).putLong(LATER,System.currentTimeMillis()).apply();});
   AlertDialog dialog=b.create();
   if(info.required)dialog.setCanceledOnTouchOutside(false);
   dialog.show();showing=dialog;
   shownBuild=info.build;shownRequired=info.required;
   pending=info.required?info:null;
   android.util.Log.i("AISkipUpdater","Update dialog shown build="+info.build);
  }catch(Throwable t){
   android.util.Log.w("AISkipUpdater","Dialog deferred: "+t.getClass().getSimpleName());
  }
 }


 /** Downloads the APK with the system download manager: the browser could hang on "downloading" after a 400 MB file finished. */
 static void download(Activity a,Info info){
  try{
   final DownloadManager dm=(DownloadManager)a.getSystemService(Context.DOWNLOAD_SERVICE);if(dm==null)throw new IllegalStateException();
   long old=Bridge.prefs.getLong("update_download_id",-1);
   if(old>=0&&Bridge.prefs.getInt("update_download_build",0)==info.build){int st=status(dm,old);if(st==DownloadManager.STATUS_RUNNING||st==DownloadManager.STATUS_PENDING||st==DownloadManager.STATUS_PAUSED){toast(I18n.t("Обновление уже скачивается, прогресс в шторке уведомлений","The update is already downloading, see notifications"));return;}if(st==DownloadManager.STATUS_SUCCESSFUL){try{dm.openDownloadedFile(old).close();openDownloads(a);return;}catch(Throwable gone){dm.remove(old);}}}
   DownloadManager.Request r=new DownloadManager.Request(Uri.parse(info.apkUrl))
    .setTitle(Brand.NAME+" "+info.version).setDescription(I18n.t("Обновление мода. Нажми, когда скачается, чтобы установить","Mod update. Tap when done to install"))
    .setMimeType("application/vnd.android.package-archive")
    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
    .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS,Brand.NAME+"-"+info.version+".apk");
   final long id=dm.enqueue(r);Bridge.prefs.edit().putLong("update_download_id",id).putInt("update_download_build",info.build).apply();
   final Context app=a.getApplicationContext();
   BroadcastReceiver done=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){
    if(i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID,-1)!=id)return;try{app.unregisterReceiver(this);}catch(Throwable ignored){}
    if(status(dm,id)==DownloadManager.STATUS_SUCCESSFUL){toast(I18n.t("Обновление скачано. Нажми на файл "+Brand.NAME+"-"+info.version+".apk, чтобы установить","Update downloaded. Tap "+Brand.NAME+"-"+info.version+".apk to install"));Activity now=Bridge.activity.get();openDownloads(now!=null?now:app);}
    else toast(I18n.t("Не удалось скачать обновление, попробуй ещё раз","Update download failed, try again"));
   }};
   IntentFilter f=new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
   if(android.os.Build.VERSION.SDK_INT>=33)app.registerReceiver(done,f,2/*RECEIVER_EXPORTED*/);else app.registerReceiver(done,f);
   toast(I18n.t("Скачивание началось, прогресс в шторке уведомлений","Download started, see notifications"));
  }catch(Throwable t){
   android.util.Log.w("AISkipUpdater","Download manager: "+t.getClass().getSimpleName());
   try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(info.apkUrl)));}catch(Throwable ignored){toast(I18n.t("Не удалось открыть ссылку","Could not open link"));}
  }
 }

 private static int status(DownloadManager dm,long id){try(android.database.Cursor c=dm.query(new DownloadManager.Query().setFilterById(id))){return c!=null&&c.moveToFirst()?c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)):-1;}catch(Throwable t){return -1;}}

 private static void openDownloads(Context c){try{c.startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Throwable ignored){}}
 private static void toast(String text){
  Bridge.MAIN.post(()->{Activity a=Bridge.activity.get();if(a!=null&&!a.isFinishing())Toast.makeText(a,text,Toast.LENGTH_SHORT).show();});
 }
}

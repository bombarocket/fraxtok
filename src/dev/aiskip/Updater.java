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
 static final int MOD_BUILD=36;
 static final String MOD_VERSION="v36";
 static final String DEFAULT_URL="https://raw.githubusercontent.com/bombarocket/fraxtok/main/version.json";
 static volatile boolean checking;
 static volatile Info pending;
 static volatile int shownBuild;
 static volatile AlertDialog showing;

 static final class Info {
  final int build;final boolean required;
  final String version,apkUrl,notes;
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

 static Info parse(String raw,int currentBuild){
  if(raw==null||raw.trim().isEmpty())return null;
  try{
   int build=jsonInt(raw,"build");
   String version=jsonString(raw,"version");
   String apkUrl=jsonString(raw,"apkUrl");
   String notes=jsonString(raw,"notes");
   if(build<=currentBuild||!apkUrl.startsWith("https://"))return null;
   if(version.isEmpty())version="v"+build;
   return new Info(build,version,apkUrl,notes,currentBuild<jsonInt(raw,"minBuild"));
  }catch(Exception ignored){return null;}
 }

 static void check(boolean manual){
  if(Bridge.prefs==null||Bridge.context==null||checking)return;
  long now=System.currentTimeMillis();
  if(!manual){
   if(!Bridge.prefs.getBoolean("update_required",false)&&!Bridge.prefs.getBoolean("auto_update_check",true))return;
   if(!Bridge.prefs.getBoolean("update_required",false)&&now-Bridge.prefs.getLong("last_update_check",0)<6L*3600000L)return;
  }
  checking=true;
  Thread t=new Thread(()->{
   HttpURLConnection c=null;
   try{
    String url=Bridge.prefs.getString("update_url",DEFAULT_URL);
    if(!url.startsWith("https://"))url=DEFAULT_URL;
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
    Info info=parse(body,MOD_BUILD);Bridge.prefs.edit().putBoolean("update_required",info!=null&&info.required).apply();
    if(info==null){pending=null;Activity act=Bridge.recoverActivity();android.util.Log.i("AISkipUpdater","Up to date current="+MOD_BUILD+" activity="+(act==null?"null":act.getClass().getSimpleName()));if(manual)toast(I18n.t("Установлена последняя версия ("+MOD_VERSION+")","Up to date ("+MOD_VERSION+")"));return;}
    android.util.Log.i("AISkipUpdater","Update available current="+MOD_BUILD+" remote="+info.build+" version="+info.version);
    if(!manual&&!info.required&&info.build<=Bridge.prefs.getInt("dismissed_update_build",0))return;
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

 static void onResume(Activity a){
  Info info=pending;
  if(info!=null&&a!=null&&!a.isFinishing())prompt(a,info,false);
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
   String msg=(info.required?I18n.t("Эта версия мода больше не поддерживается. Чтобы TikTok работал дальше, установи обновление.\n\n","This mod version is no longer supported. Install the update to keep using TikTok.\n\n"):"")+(info.notes.isEmpty()?I18n.t("Доступна новая сборка мода.","A new mod build is available."):info.notes)+"\n\n"+I18n.t("Текущая версия: "+MOD_VERSION+" → Новая: "+info.version,"Current: "+MOD_VERSION+" → New: "+info.version);
   AlertDialog.Builder b=new AlertDialog.Builder(a)
    .setTitle((info.required?I18n.t("Нужно обновить "+Brand.NAME+" ","Update required: "+Brand.NAME+" "):I18n.t("Обновление "+Brand.NAME+" ",Brand.NAME+" Update "))+info.version)
    .setMessage(msg)
    .setCancelable(!info.required)
    .setPositiveButton(I18n.t("Скачать","Download"),(d,w)->{
     pending=info.required?info:null;
     try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(info.apkUrl)));}
     catch(Throwable ignored){toast(I18n.t("Не удалось открыть ссылку","Could not open link"));}
    });
   if(!info.required)b.setNegativeButton(I18n.t("Позже","Later"),(d,w)->{pending=null;Bridge.prefs.edit().putInt("dismissed_update_build",info.build).apply();});
   AlertDialog dialog=b.create();
   if(info.required)dialog.setCanceledOnTouchOutside(false);
   dialog.show();showing=dialog;
   shownBuild=info.build;
   pending=info.required?info:null;
   android.util.Log.i("AISkipUpdater","Update dialog shown build="+info.build);
  }catch(Throwable t){
   android.util.Log.w("AISkipUpdater","Dialog deferred: "+t.getClass().getSimpleName());
  }
 }

 private static void toast(String text){
  Bridge.MAIN.post(()->{Activity a=Bridge.activity.get();if(a!=null&&!a.isFinishing())Toast.makeText(a,text,Toast.LENGTH_SHORT).show();});
 }
}

package dev.aiskip;

import android.app.*;
import android.content.*;
import java.io.*;
import java.net.*;
import java.util.zip.GZIPInputStream;

/** Downloads a signed module update (about 1 MB) and restarts TikTok with it. The full APK stays as the fallback. */
final class LightUpdate {
 private LightUpdate(){}
 private static volatile boolean busy;
 /** Installed but not running yet: it starts with the next launch. */
 static volatile int installed;

 /** Development only: version.json from this computer. The property can be set only over adb, and the signature is still required. */
 static String testUrl(){
  try{String u=String.valueOf(Class.forName("android.os.SystemProperties").getMethod("get",String.class).invoke(null,"debug.fraxtok.update"));return u.startsWith(Updater.LOCAL)?u:"";}
  catch(Throwable e){return "";}
 }

 static boolean ready(Updater.Info i){
  if(i==null||i.patch==null||Bridge.context==null)return false;
  try{return i.patch.fits(Core.abi(),Core.apkBuild())&&i.patch.build!=Patch.bad(Patch.dir(Bridge.context.getFilesDir()))&&i.patch.signed();}catch(Throwable t){return false;}
 }
 static String size(int bytes){
  if(bytes<=0)return I18n.t("около 1 МБ","about 1 MB");
  return bytes<1000000?Math.max(1,bytes/1000)+I18n.t(" КБ"," KB"):String.format(java.util.Locale.US,"%.1f",bytes/1e6)+I18n.t(" МБ"," MB");
 }

 static void start(Activity a,Updater.Info info){
  if(busy){toast(I18n.t("Обновление уже скачивается","The update is already downloading"));return;}
  busy=true;toast(I18n.t("Скачиваю обновление","Downloading the update"));
  Thread t=new Thread(()->{
   boolean ok=false;File tmp=null;
   try{
    File dir=Patch.dir(Bridge.context.getFilesDir());if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("dir");
    tmp=new File(dir,"download.tmp");
    HttpURLConnection c=(HttpURLConnection)new URL(info.patchUrl).openConnection();
    try{
     c.setInstanceFollowRedirects(true);c.setConnectTimeout(10000);c.setReadTimeout(20000);
     if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
     try(InputStream in=new GZIPInputStream(new BufferedInputStream(c.getInputStream()));FileOutputStream o=new FileOutputStream(tmp)){
      if(!Patch.hash(in,o).equals(info.patch.sha))throw new IOException("hash");o.getFD().sync();
     }
    }finally{c.disconnect();}
    Patch.install(dir,tmp,info.patch);installed=info.build;ok=true;
    android.util.Log.i("AISkipUpdater","Light update "+info.build+" installed");
   }catch(Throwable e){android.util.Log.w("AISkipUpdater","Light update failed: "+e.getClass().getSimpleName()+" "+e.getMessage());}
   finally{busy=false;if(tmp!=null)tmp.delete();}
   final boolean done=ok;Bridge.MAIN.post(()->finished(info,done));
  },"fraxtok-light-update");t.setDaemon(true);t.start();
 }

 private static void finished(Updater.Info info,boolean ok){
  Activity a=Bridge.recoverActivity();if(a==null||a.isFinishing()){if(ok)Updater.pending=null;return;}
  try{
   if(ok){
    Updater.pending=null;
    new AlertDialog.Builder(a).setTitle(I18n.t("Обновление готово","Update is ready")).setMessage(I18n.t(Brand.NAME+" "+info.version+" включится после перезапуска TikTok.",Brand.NAME+" "+info.version+" starts after TikTok restarts."))
     .setCancelable(!info.required).setPositiveButton(I18n.t("Перезапустить","Restart"),(d,w)->restart(a)).setNegativeButton(info.required?null:I18n.t("Позже","Later"),null).show();
   }else new AlertDialog.Builder(a).setTitle(I18n.t("Не получилось обновить","Update failed")).setMessage(I18n.t("Проверь интернет и попробуй ещё раз. Можно скачать и полный APK.","Check your connection and try again, or download the full APK."))
     .setPositiveButton(I18n.t("Ещё раз","Try again"),(d,w)->start(a,info)).setNegativeButton(I18n.t("Полный APK","Full APK"),(d,w)->Updater.download(a,info)).show();
  }catch(Throwable ignored){}
 }

 static void restart(Activity a){
  try{
   Intent open=a.getPackageManager().getLaunchIntentForPackage(a.getPackageName());
   if(open!=null&&open.getComponent()!=null)a.startActivity(Intent.makeRestartActivityTask(open.getComponent()));
  }catch(Throwable ignored){}
  Bridge.MAIN.postDelayed(()->Runtime.getRuntime().exit(0),300);
 }
 private static void toast(String s){Bridge.MAIN.post(()->{Activity a=Bridge.activity.get();if(a!=null&&!a.isFinishing())android.widget.Toast.makeText(a,s,android.widget.Toast.LENGTH_SHORT).show();});}
}

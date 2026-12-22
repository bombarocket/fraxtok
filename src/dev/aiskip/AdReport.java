package dev.aiskip;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.SystemClock;
import android.widget.Toast;
import java.io.OutputStream;
import static dev.aiskip.I18n.t;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * "There is an ad here, the mod missed it" and "this was not an ad" reports, so the detector can be improved.
 * Sent to the same Google Form as crash reports, as plain text with whitelisted fields only: report kind,
 * public video id, second of the video, mod build. No nick, uid, account, chat or device id. At most 10 a day.
 */
final class AdReport {
 private AdReport(){}
 static final int DAILY=10;

 static String text(String kind,String videoId,long second,int build){
  if(!validKind(kind)||!validId(videoId)||second<0||build<=0)throw new IllegalArgumentException();
  return "kind: "+kind+"\nvideo: "+videoId+"\nsecond: "+second+"\nbuild: "+build;
 }

 static boolean validId(String id){return id!=null&&id.matches("[0-9]{8,25}");}

 static boolean validKind(String kind){return "missed_ad".equals(kind)||"false_ad".equals(kind);}
 static boolean fresh(long age,long position,long duration){
  return age>=0&&age<=120000&&position>=0&&duration>0&&position<=duration;
 }
 static void missed(Activity a){
  String id=Bridge.currentId;
  long pos=Bridge.lastPosition;
  if(!validId(id)||!fresh(SystemClock.elapsedRealtime()-Bridge.lastPositionAt,pos,Bridge.lastDuration)||!id.equals(Bridge.currentId)){
   Toast.makeText(a,t("Сначала открой видео и остановись на рекламе","Play a video and pause at the ad first"),Toast.LENGTH_LONG).show();return;
  }
  confirm(a,"missed_ad",id,pos);
 }
 static void confirm(Activity a,String kind,String id,long ms){
  if(a==null||a.isFinishing()||a.isDestroyed()||!validId(id)||!validKind(kind)||ms<0)return;
  String title="false_ad".equals(kind)?t("Это не реклама","Not an ad"):t("Пропущенная реклама","Missed ad");
  new AlertDialog.Builder(a).setTitle(title)
   .setMessage(t("В Google-форму FraxTok уйдут только тип отчёта, ID видео, секунда и версия мода.",
     "Only the report type, video ID, second and build go to the FraxTok Google Form.")
     +"\n\n"+id+" · "+ms/1000+t(" с"," s")+" · "+Updater.MOD_VERSION)
   .setNegativeButton(android.R.string.cancel,null)
   .setPositiveButton(t("Отправить","Send"),(d,w)->{
    if(!send(kind,id,ms))Toast.makeText(a,t("Лимит — 10 отчётов в сутки","Limit of 10 reports per day"),Toast.LENGTH_SHORT).show();
   }).show();
 }

 /** Returns false when the report was not queued (bad id or daily limit). */
 static synchronized boolean send(String kind,String videoId,long positionMs){
  if(Bridge.prefs==null||!validKind(kind)||!validId(videoId)||positionMs<0)return false;
  String day=Stats.today(System.currentTimeMillis());
  int n=day.equals(Bridge.prefs.getString("ad_report_day",""))?Bridge.prefs.getInt("ad_report_n",0):0;
  if(n>=DAILY)return false;
  Bridge.prefs.edit().putString("ad_report_day",day).putInt("ad_report_n",n+1).apply();
  String body=text(kind,videoId,Math.max(0,positionMs/1000),Updater.MOD_BUILD);
  Thread t=new Thread(()->{HttpURLConnection c=null;boolean ok=false;try{
   byte[] data=(CrashReport.FIELD+"="+URLEncoder.encode(body,"UTF-8")).getBytes("UTF-8");
   c=(HttpURLConnection)new URL(CrashReport.FORM).openConnection();c.setInstanceFollowRedirects(false);c.setDoOutput(true);c.setRequestMethod("POST");
   c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
   try(OutputStream o=c.getOutputStream()){o.write(data);}
   int code=c.getResponseCode();ok=code>=200&&code<300;
  }catch(Throwable ignored){}finally{if(c!=null)c.disconnect();}
   final boolean sent=ok;
   Bridge.MAIN.post(()->Toast.makeText(Bridge.context,sent?t("Отчёт отправлен","Report sent"):t("Не удалось отправить отчёт","Could not send report"),Toast.LENGTH_SHORT).show());
  },"fraxtok-ad-report");t.setDaemon(true);t.start();
  return true;
 }
}

package dev.aiskip;

import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Anonymous usage counter. At most once per calendar day (UTC) the mod downloads a tiny
 * public file from the project's GitHub releases. GitHub counts asset downloads, so the
 * daily growth of that counter is roughly the number of active installs. Nothing is sent:
 * no ID, no account, no device data, no query string; the request is an ordinary GET like
 * the update check. Turn off with the "anon_stats" setting.
 */
final class Stats {
 static final String PING_URL="https://github.com/bombarocket/tiktok-you-updates/releases/download/stats/ping.txt";
 private static volatile boolean running;

 private Stats(){}

 static String today(long now){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setTimeZone(TimeZone.getTimeZone("UTC"));return f.format(new Date(now));}

 static boolean due(String lastDay,long now,boolean enabled){return enabled&&!today(now).equals(lastDay);}

 static void maybePing(){
  if(Bridge.prefs==null||running)return;
  long now=System.currentTimeMillis();
  if(!due(Bridge.prefs.getString("stats_day",""),now,Bridge.prefs.getBoolean("anon_stats",true)))return;
  running=true;
  Thread t=new Thread(()->{
   HttpURLConnection c=null;
   try{
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
    c=(HttpURLConnection)new URL(PING_URL).openConnection();
    c.setInstanceFollowRedirects(true);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setUseCaches(false);
    int code=c.getResponseCode();
    if(code==200){c.getInputStream().close();Bridge.prefs.edit().putString("stats_day",today(now)).apply();}
   }catch(Throwable ignored){
   }finally{if(c!=null)c.disconnect();running=false;}
  },"aiskip-stats");
  t.setDaemon(true);t.start();
 }
}

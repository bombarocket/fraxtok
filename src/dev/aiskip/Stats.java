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
 static final String PING_URL="https://github.com/bombarocket/fraxtok/releases/download/stats/ping.txt";
 private static volatile boolean running;

 private Stats(){}

 static String today(long now){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setTimeZone(TimeZone.getTimeZone("UTC"));return f.format(new Date(now));}

 static boolean due(String lastDay,long now,boolean enabled){return enabled&&!today(now).equals(lastDay);}

 /** Crash counter: after an abnormal exit the mod downloads stats/crash-<kind>.txt once. GitHub counts the download;
  * nothing else is sent (plain GET, no ID, no query). Always on: it is how crashes are noticed. At most 5 a day. */
 static void crashPing(){
  if(Bridge.prefs==null)return;String kind=Bridge.prefs.getString("crash_ping","");if(kind.isEmpty())return;
  String day=today(System.currentTimeMillis());int n=day.equals(Bridge.prefs.getString("crash_ping_day",""))?Bridge.prefs.getInt("crash_ping_n",0):0;
  if(n>=5){Bridge.prefs.edit().remove("crash_ping").apply();return;}
  Thread t=new Thread(()->{HttpURLConnection c=null;try{
   c=(HttpURLConnection)new URL("https://github.com/bombarocket/fraxtok/releases/download/stats/crash-"+kind+".txt").openConnection();
   c.setInstanceFollowRedirects(true);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setUseCaches(false);
   if(c.getResponseCode()==200){c.getInputStream().close();Bridge.prefs.edit().remove("crash_ping").putString("crash_ping_day",day).putInt("crash_ping_n",n+1).apply();}
  }catch(Throwable ignored){}finally{if(c!=null)c.disconnect();}},"fraxtok-crash-ping");t.setDaemon(true);t.start();
 }

 static void maybePing(){
  crashPing();CrashReport.sendPending();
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

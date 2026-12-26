package dev.aiskip;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Crash reports. After an abnormal exit the next start sends one short report to the project's Google Form.
 * Whitelist only: exit kind, mod build, Android version, phone model, exception class and stack frame names
 * (class.method:line). Never the exception message, nick, uid, chats, tokens or keys. At most 5 a day.
 * Always on: crashes can't be fixed if nobody sees them. The text that was sent is shown in the settings.
 */
final class CrashReport {
 static final String FORM="https://docs.google.com/forms/d/e/1FAIpQLScQ7VX5ioe9KH6NX9GHIlpZMAVqu1tC9kFs-gWnJ7kr04DyJw/formResponse";
 static final String FIELD="entry.1247160242";
 private CrashReport(){}

 /** Remembers the Java stack of an uncaught exception (frames only), then lets TikTok's own handler run. */
 static void installHandler(){
  final Thread.UncaughtExceptionHandler prev=Thread.getDefaultUncaughtExceptionHandler();
  Thread.setDefaultUncaughtExceptionHandler((t,e)->{
   try{if(Bridge.prefs!=null)Bridge.prefs.edit().putString("crash_stack",stack(e)).putLong("crash_stack_time",System.currentTimeMillis()).commit();}catch(Throwable ignored){}
   if(prev!=null)prev.uncaughtException(t,e);
  });
 }

 static String stack(Throwable e){
  StringBuilder s=new StringBuilder();int depth=0;
  for(Throwable x=e;x!=null&&depth<3;x=x.getCause(),depth++){
   if(depth>0)s.append("caused by ");s.append(x.getClass().getName()).append('\n');
   StackTraceElement[] f=x.getStackTrace();
   for(int i=0;i<f.length&&i<25;i++)s.append("  at ").append(f[i].getClassName()).append('.').append(f[i].getMethodName()).append(':').append(f[i].getLineNumber()).append('\n');
  }
  return s.length()>3500?s.substring(0,3500):s.toString();
 }

 static String text(String kind,int build,int sdk,String model,String stack){
  return "kind: "+kind+"\nbuild: "+build+"\nandroid: "+sdk+"\nmodel: "+model+(stack==null||stack.isEmpty()?"":"\n\n"+stack);
 }

 /** Called on start after Experiments.recordExit put the exit kind into crash_ping. */
 static void maybeSend(String kind,long exitTime,int build){
  try{
   String st=Bridge.prefs.getString("crash_stack","");long stTime=Bridge.prefs.getLong("crash_stack_time",0);
   if(Math.abs(exitTime-stTime)>60_000)st="";
   String body=text(kind,build,android.os.Build.VERSION.SDK_INT,android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL,st);
   Bridge.prefs.edit().putString("crash_report_pending",body).remove("crash_stack").apply();
  }catch(Throwable ignored){}
 }

 static void sendPending(){
  if(Bridge.prefs==null)return;String body=Bridge.prefs.getString("crash_report_pending","");if(body.isEmpty())return;
  String day=Stats.today(System.currentTimeMillis());int n=day.equals(Bridge.prefs.getString("crash_report_day",""))?Bridge.prefs.getInt("crash_report_n",0):0;
  if(n>=5){Bridge.prefs.edit().remove("crash_report_pending").apply();return;}
  Thread t=new Thread(()->{HttpURLConnection c=null;try{
   byte[] data=(FIELD+"="+URLEncoder.encode(body,"UTF-8")).getBytes("UTF-8");
   c=(HttpURLConnection)new URL(FORM).openConnection();c.setDoOutput(true);c.setRequestMethod("POST");
   c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
   try(OutputStream o=c.getOutputStream()){o.write(data);}
   if(c.getResponseCode()<400)Bridge.prefs.edit().remove("crash_report_pending").putString("crash_report_sent",body).putString("crash_report_day",day).putInt("crash_report_n",n+1).apply();
  }catch(Throwable ignored){}finally{if(c!=null)c.disconnect();}},"fraxtok-crash-report");t.setDaemon(true);t.start();
 }
 /**
  * The base mod shows a window about the last native crash and marks it as read only when one of its buttons is
  * pressed. Closed with "back", it came up again on every new screen. The window has been shown by now: mark it.
  */
 static void reportShown(){
  Thread t=new Thread(()->{try{
   Class<?> guard=Class.forName("com.windukk.stable.NativeCrashGuard",true,Bridge.context.getClassLoader());
   java.util.List<?> files=(java.util.List<?>)guard.getMethod("pendingReports",android.content.Context.class).invoke(null,Bridge.context);
   for(Object f:files)guard.getMethod("markSeen",java.io.File.class).invoke(null,f);
   if(!files.isEmpty())android.util.Log.i("AISkip","Crash window reports marked as read: "+files.size());
  }catch(Throwable error){android.util.Log.w("AISkip","Crash window: "+error.getClass().getSimpleName());}},"fraxtok-crash-window");t.setDaemon(true);t.start();
 }
 /** Sends one report text to the form. Not for the main thread. */
 static boolean post(String body){
  HttpURLConnection c=null;
  try{
   byte[] data=(FIELD+"="+URLEncoder.encode(body,"UTF-8")).getBytes("UTF-8");
   c=(HttpURLConnection)new URL(FORM).openConnection();c.setInstanceFollowRedirects(false);c.setDoOutput(true);c.setRequestMethod("POST");
   c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
   try(OutputStream o=c.getOutputStream()){o.write(data);}
   int code=c.getResponseCode();return code>=200&&code<300;
  }catch(Throwable e){return false;}finally{if(c!=null)c.disconnect();}
 }
}

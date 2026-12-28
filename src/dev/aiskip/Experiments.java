package dev.aiskip;
import android.app.ActivityManager;import android.app.ApplicationExitInfo;import android.os.*;

/**
 * Experimental features: off by default, turned on by the user. Crash guard: a flag marks the first minute after
 * start; if TikTok then crashed (Android's own exit record says crash or native crash) while experiments were on,
 * the next start turns every experiment off and tells the user which ones, so a bad experiment can't break the mod.
 */
final class Experiments {
 static final String[] KEYS={"exp_block_analytics","exp_greeting","exp_scheduled","exp_views_background"};
 static final String RUN_BUILD="run_build";
 private Experiments(){}

 static boolean on(String key){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(key,false);}

 static void boot(){
  try{
   if(Bridge.prefs==null||Bridge.context==null)return;
   boolean pending=Bridge.prefs.getBoolean("exp_boot_pending",false);
   if(pending&&anyOn()&&crashedLastTime()){
    StringBuilder off=new StringBuilder();android.content.SharedPreferences.Editor e=Bridge.prefs.edit();
    for(String k:KEYS)if(on(k)){e.putBoolean(k,false);if(off.length()>0)off.append(", ");off.append(name(k));}
    e.putString("exp_disabled_note",I18n.t("TikTok упал после включения экспериментов. Выключено: ","TikTok crashed with experiments on. Turned off: ")+off).apply();
    android.util.Log.w("AISkip","Experiments turned off after a crash: "+off);
   }
   // The exit belongs to the build that was running then; after an update that is the previous one.
   int ran=Bridge.prefs.getInt(RUN_BUILD,Bridge.prefs.getInt(Updater.SEEN,Updater.MOD_BUILD));Bridge.prefs.edit().putInt(RUN_BUILD,Updater.MOD_BUILD).apply();
   recordExit(ran);
   Bridge.prefs.edit().putBoolean("exp_boot_pending",anyOn()).apply();
   new Handler(Looper.getMainLooper()).postDelayed(()->Bridge.prefs.edit().putBoolean("exp_boot_pending",false).apply(),60000);
  }catch(Throwable ignored){}
 }

 static boolean anyOn(){for(String k:KEYS)if(on(k))return true;return false;}

 static boolean crashedLastTime(){
  if(Build.VERSION.SDK_INT<30)return false;
  try{ActivityManager am=(ActivityManager)Bridge.context.getSystemService(android.content.Context.ACTIVITY_SERVICE);
   for(ApplicationExitInfo x:am.getHistoricalProcessExitReasons(Bridge.context.getPackageName(),0,1)){int r=x.getReason();return r==ApplicationExitInfo.REASON_CRASH||r==ApplicationExitInfo.REASON_CRASH_NATIVE;}
  }catch(Throwable ignored){}
  return false;
 }

 /** Keeps the last abnormal exit (crash, native crash, freeze, killed for memory) so the user can see why TikTok closed. */
 static void recordExit(int build){
  if(Build.VERSION.SDK_INT<30)return;
  try{ActivityManager am=(ActivityManager)Bridge.context.getSystemService(android.content.Context.ACTIVITY_SERVICE);
   for(ApplicationExitInfo x:am.getHistoricalProcessExitReasons(Bridge.context.getPackageName(),0,1)){
    String why=exitName(x.getReason());if(why==null)return;
    long when=x.getTimestamp();if(when<=Bridge.prefs.getLong("last_exit_time",0))return;
    String d=x.getDescription();CrashReport.maybeSend(exitKind(x.getReason())+("other".equals(exitKind(x.getReason()))?" reason="+x.getReason()+(d!=null&&d.matches("[A-Za-z ]{1,60}")?" ("+d+")":""):""),when,build);if(x.getReason()==ApplicationExitInfo.REASON_ANR)CrashReport.addFreeze(x);Bridge.prefs.edit().putString("crash_ping",exitKind(x.getReason())).putString("last_exit",why+" · "+(x.getPss()/1024)+" MB").putLong("last_exit_time",when).apply();
   }
  }catch(Throwable ignored){}
 }

 static String exitName(int r){
  switch(r){
   case ApplicationExitInfo.REASON_CRASH:return I18n.t("вылет (Java)","crash (Java)");
   case ApplicationExitInfo.REASON_CRASH_NATIVE:return I18n.t("вылет (нативный)","native crash");
   case ApplicationExitInfo.REASON_ANR:return I18n.t("завис (ANR)","froze (ANR)");
   case ApplicationExitInfo.REASON_LOW_MEMORY:return I18n.t("закрыт системой: мало памяти","killed by system: low memory");
   case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE:return I18n.t("закрыт системой: перегрузка","killed by system: excessive use");
   default:return null;
  }
 }

 static String exitKind(int r){switch(r){case ApplicationExitInfo.REASON_CRASH:return "java";case ApplicationExitInfo.REASON_CRASH_NATIVE:return "native";case ApplicationExitInfo.REASON_ANR:return "anr";case ApplicationExitInfo.REASON_LOW_MEMORY:return "lowmem";default:return "other";}}

 static String lastExit(){
  if(Bridge.prefs==null)return "";String s=Bridge.prefs.getString("last_exit","");if(s.isEmpty())return "";
  String sent=Bridge.prefs.getString("crash_report_sent","");return I18n.t("Последнее аварийное закрытие: ","Last abnormal exit: ")+s+", "+android.text.format.DateFormat.format("dd.MM HH:mm",Bridge.prefs.getLong("last_exit_time",0))+(sent.isEmpty()?"":I18n.t("\nОтчёт разработчику (без ника и переписок):\n","\nReport sent to the developer (no nick, no chats):\n")+sent);
 }

 static String name(String key){
  switch(key){
   case "exp_block_analytics":return I18n.t("блокировка аналитики","analytics blocking");
   case "exp_greeting":return I18n.t("приветствие незнакомцам","greeting for strangers");
   case "exp_scheduled":return I18n.t("отложенные сообщения","scheduled messages");
   case "exp_views_background":return I18n.t("фоновая проверка просмотров","background profile views check");
   default:return key;
  }
 }
}

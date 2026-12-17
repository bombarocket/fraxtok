package dev.aiskip;
import android.content.*;import android.os.*;

/**
 * Battery saver: below the threshold and not charging, heavy local work (banner OCR, offline speech, analysing
 * videos ahead) pauses. Marks already found keep skipping. Everything resumes on its own when the phone charges or
 * the level rises. The battery state comes from the sticky ACTION_BATTERY_CHANGED broadcast: no receiver to leak.
 */
final class Power {
 private static volatile long checkedAt;private static volatile boolean saving;private static volatile int level=-1;
 private Power(){}

 static boolean saving(){
  long now=SystemClock.elapsedRealtime();
  if(now-checkedAt<20000)return saving;
  checkedAt=now;
  try{
   if(Bridge.prefs==null||Bridge.context==null||!Bridge.prefs.getBoolean("battery_saver",true)){saving=false;return false;}
   Intent b=Bridge.context.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
   if(b==null){saving=false;return false;}
   int raw=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b.getIntExtra(BatteryManager.EXTRA_SCALE,100);
   boolean plugged=b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;
   level=raw<0||scale<=0?-1:raw*100/scale;
   saving=decide(level,plugged,Bridge.prefs.getInt("battery_saver_level",20));
  }catch(Throwable error){saving=false;}
  return saving;
 }

 /** Pure rule, unit tested: unknown level or charging never saves. */
 static boolean decide(int percent,boolean plugged,int threshold){return !plugged&&percent>=0&&percent<=threshold;}

 static int level(){return level;}

 static String status(){return I18n.t("Экономия заряда: локальная проверка на паузе","Battery saver: local check paused");}
}

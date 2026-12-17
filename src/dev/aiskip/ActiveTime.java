package dev.aiskip;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Calendar;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/**
 * Exact "last active" time. TikTok gets the viewer's last activity as a unix time (ActivityStatus.active_time) and
 * turns it into "5m ago", "2h ago", "Active today" or "Active yesterday" in one place, X.0ERK.LIZ (TikTok 47.9.3).
 * Chat title, inbox, profile viewers, likes and followers lists all call it, so the hook swaps that text for the
 * clock time of the visit. "Active now", hidden statuses and group summaries are left as TikTok made them.
 */
final class ActiveTime {
 private static final String FORMATTER="X.0ERK",STATUS="X.0ERy",PRESENCE="X.0ESD",TEXT="X.0Dhv";
 private static boolean installed;
 private ActiveTime(){}

 static synchronized void install(ClassLoader loader){
  if(installed)return;
  try{
   Class<?> formatter=Class.forName(FORMATTER,true,loader),status=Class.forName(STATUS,false,loader),presence=Class.forName(PRESENCE,false,loader),text=Class.forName(TEXT,false,loader);
   Method format=null;
   for(Method m:formatter.getDeclaredMethods())if(m.getName().equals("LIZ")&&m.getReturnType()==text&&m.getParameterTypes().length==3&&m.getParameterTypes()[0]==status){format=m;break;}
   if(format==null){android.util.Log.w("AISkip","Active time: formatter not found");return;}
   final Field single=field(status,presence);
   final Field seconds=presence.getDeclaredField("LIZIZ");seconds.setAccessible(true);
   final Field label=text.getDeclaredField("LIZ"),type=text.getDeclaredField("LIZIZ"),level=text.getDeclaredField("LIZJ"),extra=text.getDeclaredField("LIZLLL"),minutes=text.getDeclaredField("LJ"),members=text.getDeclaredField("LJFF");
   for(Field f:new Field[]{label,type,level,extra,minutes,members})f.setAccessible(true);
   final Constructor<?> make=text.getDeclaredConstructor(String.class,type.getType(),level.getType(),String.class,int.class,int.class,int.class);make.setAccessible(true);
   Pine.hook(format,new MethodHook(){@Override public void afterCall(Pine.CallFrame frame){
    try{
     if(Bridge.prefs!=null&&!Bridge.prefs.getBoolean("exact_active",true))return;
     Object result=frame.getResult(),arg=frame.args[0];if(result==null||arg==null||single==null)return;
     Object lv=level.get(result);if(lv==null)return;
     boolean yesterday;String name=((Enum<?>)lv).name();
     if(name.equals("ACTIVE_YESTERDAY"))yesterday=true;else if(name.equals("ACTIVE_MINUTE")||name.equals("ACTIVE_HOUR")||name.equals("ACTIVE_TODAY"))yesterday=false;else return;
     Object p=single.get(arg);if(p==null)return;long at=seconds.getLong(p)*1000L;if(at<=0)return;
     String clock=clock(at,h24());
     frame.setResult(make.newInstance(label(clock,yesterday,I18n.ru()),type.get(result),lv,(String)extra.get(result),minutes.getInt(result),members.getInt(result),0));
    }catch(Throwable t){android.util.Log.w("AISkip","Active time: "+t.getClass().getSimpleName());}
   }});
   installed=true;android.util.Log.i("AISkip","Exact active time installed");
  }catch(Throwable t){android.util.Log.w("AISkip","Active time unavailable: "+t.getClass().getSimpleName());}
 }

 private static boolean h24(){android.content.Context c=Bridge.context;return c==null||android.text.format.DateFormat.is24HourFormat(c);}

 private static Field field(Class<?> owner,Class<?> type){for(Field f:owner.getDeclaredFields())if(f.getType()==type){f.setAccessible(true);return f;}return null;}

 static String clock(long millis,boolean h24){
  Calendar c=Calendar.getInstance();c.setTimeInMillis(millis);int h=c.get(Calendar.HOUR_OF_DAY),m=c.get(Calendar.MINUTE);
  if(h24)return h+":"+(m<10?"0":"")+m;
  int h12=h%12==0?12:h%12;return h12+":"+(m<10?"0":"")+m+(h<12?" AM":" PM");
 }

 static String label(String clock,boolean yesterday,boolean ru){
  if(ru)return yesterday?"В сети вчера в "+clock:"В сети в "+clock;
  return yesterday?"Active yesterday at "+clock:"Active at "+clock;
 }
}

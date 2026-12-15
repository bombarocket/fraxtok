package dev.aiskip;
import java.lang.reflect.Method;import top.canyie.pine.Pine;import top.canyie.pine.callback.MethodHook;

/**
 * Auto-streak pacing. The base mod sends streak messages one conversation after another with a fixed 3 s pause, and
 * several triggers (exact alarm, backup alarm, app start) can start a run at the same time after the phone slept;
 * TikTok then rejects part of the burst as spam. Every send (Z.u0.a(conversation, ...)) is serialized here and spaced
 * by a random 8-15 s gap, with a longer break after every 10 messages. Never runs on the main thread.
 */
final class StreakPacer {
 private static final Object LOCK=new Object();
 private static volatile long lastSend;private static long count,windowStart;
 private static boolean installed;
 private StreakPacer(){}

 static synchronized void install(ClassLoader loader){
  if(installed)return;
  try{
   Class<?> sender=Class.forName("Z.u0",false,loader);Method send=null;
   for(Method m:sender.getDeclaredMethods())if(m.getName().equals("a")&&m.getReturnType()==boolean.class&&m.getParameterTypes().length==2&&m.getParameterTypes()[0]==String.class&&m.getParameterTypes()[1]==String.class&&java.lang.reflect.Modifier.isStatic(m.getModifiers())){send=m;break;}
   if(send==null){android.util.Log.w("AISkip","Streak pacer: sender not found");return;}
   Pine.hook(send,new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){pace();}@Override public void afterCall(Pine.CallFrame frame){lastSend=android.os.SystemClock.elapsedRealtime();}});
   installed=true;android.util.Log.i("AISkip","Streak pacer installed");
  }catch(Throwable t){android.util.Log.w("AISkip","Streak pacer unavailable: "+t.getClass().getSimpleName());}
 }

 /** Waits outside the UI thread until the next send is allowed; concurrent runs queue up behind each other. */
 static void pace(){
  if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())return;
  synchronized(LOCK){
   long now=android.os.SystemClock.elapsedRealtime();
   if(now-windowStart>10*60000L){windowStart=now;count=0;}
   long gap=8000+(long)(Math.random()*7000);
   if(count>0&&count%10==0)gap+=45000+(long)(Math.random()*30000);
   long wait=lastSend==0?0:lastSend+gap-now;
   if(wait>0)try{Thread.sleep(wait);}catch(InterruptedException e){Thread.currentThread().interrupt();}
   count++;lastSend=android.os.SystemClock.elapsedRealtime();
  }
 }
}

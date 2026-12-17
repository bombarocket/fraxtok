package dev.aiskip;
import java.lang.reflect.*;import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/**
 * Ghost mode request blocking without hooking CallServerInterceptor.intercept.
 *
 * The original mod hooks intercept(), so every TikTok request runs the Pine backup of that method for the whole
 * network round trip. On Android 13 (user crash reports 2026-12-15/16) that long-lived interpreted backup frame
 * crashes in NterpGetInstanceFieldOffset (SIGSEGV, NetNormal/NetDownload threads). Here the check moves to the
 * static createRawCall lancet, which intercept() calls before any network I/O: it only builds the call object, so
 * the backup frame is short. An IOException thrown there is handled by intercept() exactly like the original
 * mod's IOException from intercept() itself. The block decision is still the original mod's (Z.xl.a), so its
 * ghost settings keep working unchanged.
 */
final class GhostNet {
 private static final String TAG="AISkipHooks";
 private static Method decide,path;private static Object owner;

 /** Returns true if the replacement hook is active; false means the caller should fall back to the original hook. */
 static boolean install(Class<?> interceptor){
  try{
   ClassLoader mod=PineBridge.class.getClassLoader();
   Class<?> xl=Class.forName("Z.xl",true,mod);
   Field instance=xl.getDeclaredField("a");instance.setAccessible(true);owner=instance.get(null);
   decide=xl.getDeclaredMethod("a",xl,String.class);decide.setAccessible(true);
   if(decide.getReturnType()!=boolean.class||owner==null)return false;
   Class<?> request=Class.forName("com.bytedance.retrofit2.client.Request",false,interceptor.getClassLoader());
   path=request.getMethod("getPath");
   Method create=interceptor.getDeclaredMethod("com_bytedance_retrofit2_CallServerInterceptor_com_ss_android_ugc_aweme_feed_lancet_NetworkUtilsLancet_createRawCall",interceptor,request);
   Pine.hook(create,new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){
    try{Object r=frame.args[1];if(r==null)return;String p=(String)path.invoke(r);if(Bridge.prefs!=null&&Bridge.prefs.getBoolean("debug_net_paths",false))android.util.Log.i(TAG,"NET "+p);
     if(p!=null&&blocked(p)){if(!analytics(p))android.util.Log.i(TAG,"Ghost mode blocked request "+p);frame.setThrowable(new java.io.IOException("ttmod ghost mode: blocked "+p));}}
    catch(Throwable ignored){}
   }});
   android.util.Log.i(TAG,"Ghost network check moved to createRawCall");
   new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->android.util.Log.i(TAG,"Ghost decision: activity="+blocked("/tiktok/v1/activity_status/report")+" profile="+blocked("/tiktok/user/profile/view_record/add/v1")+" story="+blocked("/tiktok/story/view/report/v1")+" feed="+blocked("/aweme/v1/feed/")),15000);
   return true;
  }catch(Throwable error){android.util.Log.w(TAG,"Ghost network check fallback to intercept hook",error);return false;}
 }

 /** TikTok telemetry only (event log, performance monitor, screen-time upload): never feed, chat, login or video. */
 static boolean analytics(String p){return p.startsWith("/service/2/app_log/")||p.startsWith("/monitor/collect/")||p.equals("/track_event")||p.equals("/tiktok/v1/screen_time/upload/");}

 static boolean blocked(String p){
  // Only the three report endpoints can ever be blocked; skip reflection for every other request.
  if(analytics(p))return Bridge.prefs!=null&&Bridge.prefs.getBoolean("exp_block_analytics",false);
  if(!p.endsWith("/activity_status/report")&&!p.endsWith("/view_record/add/v1")&&!p.endsWith("/story/view/report/v1"))return false;
  try{return (Boolean)decide.invoke(null,owner,p);}catch(Throwable error){return false;}
 }
}

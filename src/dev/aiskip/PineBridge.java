package dev.aiskip;
import java.lang.reflect.*;import java.util.*;import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/**
 * Pine backend for the original mod's HookBridge (its private native calls are redirected here at build time).
 * The original native engine (libttmod) guards itself and returns working-looking but inert hooks, so Pine is required.
 *
 * Hooks go through typed stubs (HookStubs). Pine's own register bridge loses objects that the garbage collector
 * moves and stays only as a fallback: a shape without a free stub, and Android below 8.
 *
 * Pine's arm64 bridge trampoline takes a per-method lock until Java copies the arguments. Stock Pine waits for it
 * forever: if the holder is paused for GC in that window, a second thread entering the same method spins in native
 * code, GC never completes and the app freezes at 100% CPU. The bundled libpine.so is patched
 * (work/native-runtime/patch_pine_lock.py) to wait at most ~10 ms and then run that one call without the hook.
 */
public final class PineBridge {
 private static final String TAG="AISkipHooks";
 private static final Map<Member,MethodHook.Unhook> hooks=new HashMap<>();
 private static final Object[] EMPTY=new Object[0];
 private static boolean initialized;
 /** Debug only (pref debug_hook_trace): log the first call of every hooked method once. */
 private static volatile boolean trace;
 private static final Set<String> traced=Collections.synchronizedSet(new HashSet<>());

 public static synchronized boolean initialize0(String arg){
  if(initialized)return true;
  try{
   PineConfig.debug=false;PineConfig.debuggable=false;Pine.ensureInitialized();
   try{HookStubs.install(stubs());}catch(Throwable error){android.util.Log.e(TAG,"Typed stubs unavailable",error);}
   if(!top.canyie.pine.enhances.PineEnhances.enableDelayHook())throw new IllegalStateException("Safe delayed class hooks unavailable");
   for(String name:new String[]{"com.bytedance.common.jato.scheduler.ClassVisiblyInitializedOpt","com.bytedance.common.jato.scheduler.ClassVisiblyInitializedOptV2"})try{Class<?> type=Class.forName(name,false,PineBridge.class.getClassLoader());for(Method method:type.getDeclaredMethods())if(method.getName().equals("enable")&&Modifier.isNative(method.getModifiers())){Class<?> result=method.getReturnType();Pine.hook(method,new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){frame.setResult(result==boolean.class?Boolean.FALSE:result==int.class?Integer.valueOf(0):null);}});android.util.Log.i(TAG,"Disabled conflicting class-linker optimization: "+type.getSimpleName());}}catch(ClassNotFoundException absent){}
   initialized=true;android.util.Log.i(TAG,"Pine runtime initialized with delayed static hooks");
   new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->trace=Core.prefs!=null&&Core.prefs.getBoolean("debug_hook_trace",false),12000);
   new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->android.util.Log.i(TAG,"Hooks: "+HookStubs.counts()),30000);
   return true;
  }catch(Throwable error){android.util.Log.e(TAG,"Pine initialization failed",error);return false;}
 }
 private static byte[] stubs()throws java.io.IOException{
  try(java.io.InputStream in=PineBridge.class.getClassLoader().getResourceAsStream("assets/ai-skip-runtime/stubs.dex")){
   if(in==null)throw new java.io.FileNotFoundException("stubs.dex");
   java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream(1<<17);byte[] part=new byte[1<<15];for(int n;(n=in.read(part))>0;)out.write(part,0,n);return out.toByteArray();
  }
 }
 private static int deferTries;
 /**
  * The original mod parses its cached list of 5900+ supporters (Z.v1.a(Context)) on the main thread at every start,
  * about a third of the mod's whole start time. The list only decorates names, so load it on a background thread later.
  * Called with the first hooks, when the mod's classes are loadable and the badge step has not run yet.
  */
 private static void deferSupporters(){
  if(deferTries<0||deferTries>=3)return;deferTries++;
  try{
   final Method load=Class.forName("Z.v1",true,PineBridge.class.getClassLoader()).getDeclaredMethod("a",android.content.Context.class);
   if(load.getReturnType()!=void.class||!Modifier.isStatic(load.getModifiers()))throw new NoSuchMethodException();
   deferTries=-1;
   Pine.hook(load,new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){
    if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper())return;
    final Object context=frame.args[0];frame.setResult(null);
    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{Thread t=new Thread(()->{
     android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
     try{Pine.invokeOriginalMethod(load,null,context);android.util.Log.i(TAG,"Supporter list loaded in background");}
     catch(Throwable error){android.util.Log.w(TAG,"Supporter list: "+error.getClass().getSimpleName());}
    },"FraxTok-supporters");t.setDaemon(true);t.start();},8000);
   }});
   android.util.Log.i(TAG,"Supporter list deferred");
  }catch(Throwable error){android.util.Log.w(TAG,"Supporter list not deferred: "+error.getClass().getSimpleName());}
 }
 public static Member hook0(Object info,Member target,Method callback){
  synchronized(hooks){
   deferSupporters();
   MethodHook.Unhook existing=hooks.get(target);if(existing!=null)return Pine.getHookRecord(Pine.getArtMethod(target)).backup;
   final String name=target.getDeclaringClass().getName()+"."+target.getName();
   // Ghost mode's intercept() hook keeps a Pine backup frame alive for the whole network call: SIGSEGV on Android 13.
   if(name.equals("com.bytedance.retrofit2.CallServerInterceptor.intercept")&&target instanceof Method&&GhostNet.install(target.getDeclaringClass()))return target;
   MethodHook adapter=new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){
    if(trace){if(traced.add(name))android.util.Log.i(TAG,"First call: "+name);if(name.endsWith("CallServerInterceptor.intercept"))tracePath(frame.args);}
    Object[] args=frame.args;if(!Modifier.isStatic(target.getModifiers())){Object[] all=new Object[args.length+1];all[0]=frame.thisObject;System.arraycopy(args,0,all,1,args.length);args=all;}
    try{frame.setResult(callback.invoke(info,new Object[]{args}));}catch(InvocationTargetException error){frame.setThrowable(error.getCause());}catch(Throwable error){frame.setThrowable(error);}
   }};
   MethodHook.Unhook unhook=Pine.hook(target,adapter);Method backup=Pine.getHookRecord(Pine.getArtMethod(target)).backup;if(backup==null){unhook.unhook();throw new IllegalStateException("Missing original method backup");}hooks.put(target,unhook);return backup;
  }
 }
 /** Debug only: request paths that ghost mode is meant to block (activity status, profile and story views). */
 private static void tracePath(Object[] args){
  try{Object request=args[0].getClass().getMethod("request").invoke(args[0]);String path=String.valueOf(request.getClass().getMethod("getPath").invoke(request));
   if(path.contains("activity_status")||path.contains("view_record")||path.contains("story")||path.contains("/im/"))android.util.Log.i(TAG,"Request path: "+path);}catch(Throwable ignored){}
 }
 public static boolean unhook0(Member target){synchronized(hooks){MethodHook.Unhook unhook=hooks.remove(target);if(unhook==null)return false;unhook.unhook();return true;}}
 public static boolean isHooked0(Member target){synchronized(hooks){return hooks.containsKey(target);}}
 public static Object invokeOriginalMethod(Member target,Object receiver,Object[] args)throws IllegalAccessException,InvocationTargetException{return Pine.invokeOriginalMethod(target,receiver,args==null?EMPTY:args);}
 public static Object original(Object info,Object receiver,Object[] args)throws IllegalAccessException,InvocationTargetException{
  try{return Pine.invokeOriginalMethod((Member)info.getClass().getMethod("getMethod").invoke(info),receiver,args==null?EMPTY:args);}catch(NoSuchMethodException error){throw new IllegalStateException(error);}
 }
 public static boolean deoptimize0(Member target){try{return Pine.decompile(target,true);}catch(Throwable error){return false;}}
 public static boolean disableHiddenApiRestrictions0(){return initialized||initialize0("hidden-api");}
 public static boolean disableProfileSaver0(){try{return Pine.disableProfileSaver();}catch(Throwable error){return false;}}
 public static boolean makeClassInheritable0(Class<?> type){try{Field flags=Class.class.getDeclaredField("accessFlags");flags.setAccessible(true);flags.setInt(type,flags.getInt(type)&~Modifier.FINAL);return !Modifier.isFinal(type.getModifiers());}catch(Throwable error){return false;}}
 public static boolean pauseNativeLogging0(){return true;}
 public static void resumeNativeLogging0(){}
}

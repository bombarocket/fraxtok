package dev.aiskip;
import java.lang.reflect.*;import java.util.*;import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/** Tablet-only compatibility experiment. Retains the original mod's callback dispatcher. */
public final class PineBridge {
 private static final Map<Member,MethodHook.Unhook> hooks=new HashMap<>();
 private static boolean initialized;
 public static synchronized boolean initialize0(String unused){if(initialized)return true;try{PineConfig.debug=false;PineConfig.debuggable=false;Pine.ensureInitialized();if(!top.canyie.pine.enhances.PineEnhances.enableDelayHook())throw new IllegalStateException("Safe delayed class hooks unavailable");
  for(String name:new String[]{"com.bytedance.common.jato.scheduler.ClassVisiblyInitializedOpt","com.bytedance.common.jato.scheduler.ClassVisiblyInitializedOptV2"})try{Class<?> type=Class.forName(name,false,PineBridge.class.getClassLoader());for(Method method:type.getDeclaredMethods())if(method.getName().equals("enable")&&Modifier.isNative(method.getModifiers())){Class<?> result=method.getReturnType();Pine.hook(method,new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){frame.setResult(result==boolean.class?Boolean.FALSE:result==int.class?Integer.valueOf(0):null);}});android.util.Log.i("AISkipPine","Disabled conflicting class-linker optimization: "+type.getSimpleName());}}catch(ClassNotFoundException absent){}
  initialized=true;new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(PineNativeChecks::run,12000);android.util.Log.i("AISkipPine","ART runtime initialized with delayed static hooks");return true;}catch(Throwable error){android.util.Log.e("AISkipPine","Runtime initialization failed",error);return false;}}
 public static Member hook0(Object info,Member target,Method callback){
  synchronized(hooks){
   MethodHook.Unhook existing=hooks.get(target);if(existing!=null)return Pine.getHookRecord(Pine.getArtMethod(target)).backup;
   MethodHook adapter=new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){
    Object[] args=frame.args;if(!Modifier.isStatic(target.getModifiers())){Object[] all=new Object[args.length+1];all[0]=frame.thisObject;System.arraycopy(args,0,all,1,args.length);args=all;}
    try{frame.setResult(callback.invoke(info,new Object[]{args}));}catch(InvocationTargetException error){frame.setThrowable(error.getCause());}catch(Throwable error){frame.setThrowable(error);}
   }};
   MethodHook.Unhook unhook=Pine.hook(target,adapter);Method backup=Pine.getHookRecord(Pine.getArtMethod(target)).backup;if(backup==null){unhook.unhook();throw new IllegalStateException("Missing original method backup");}hooks.put(target,unhook);return backup;
  }
 }
 public static boolean unhook0(Member target){synchronized(hooks){MethodHook.Unhook unhook=hooks.remove(target);if(unhook==null)return false;unhook.unhook();return true;}}
 public static boolean isHooked0(Member target){synchronized(hooks){return hooks.containsKey(target);}}
 public static Object invokeOriginalMethod(Member target,Object receiver,Object[] args)throws IllegalAccessException,InvocationTargetException{return Pine.invokeOriginalMethod(target,receiver,args==null?new Object[0]:args);}
 public static Object original(Object info,Object receiver,Object[] args)throws IllegalAccessException,InvocationTargetException{
  try{return invokeOriginalMethod((Member)info.getClass().getMethod("getMethod").invoke(info),receiver,args);}catch(NoSuchMethodException error){throw new IllegalStateException(error);}
 }
 public static boolean deoptimize0(Member target){try{return Pine.decompile(target,true);}catch(Throwable error){return false;}}
 public static boolean disableHiddenApiRestrictions0(){return initialize0(null);}
 public static boolean disableProfileSaver0(){try{return Pine.disableProfileSaver();}catch(Throwable error){return false;}}
 public static boolean makeClassInheritable0(Class<?> type){try{Field flags=Class.class.getDeclaredField("accessFlags");flags.setAccessible(true);flags.setInt(type,flags.getInt(type)&~Modifier.FINAL);return !Modifier.isFinal(type.getModifiers());}catch(Throwable error){return false;}}
 public static boolean pauseNativeLogging0(){return true;}
 public static void resumeNativeLogging0(){}
}

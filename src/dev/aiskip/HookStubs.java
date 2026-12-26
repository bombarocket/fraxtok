package dev.aiskip;
import java.lang.reflect.*;import java.util.*;import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/**
 * Installs Pine hooks through typed stubs instead of Pine's register bridge.
 *
 * Pine's bridge keeps object arguments as raw addresses while Java allocates arrays to read them, and it keeps the
 * original method in memory the garbage collector does not know. When the collector moves an object in that window,
 * the call gets a dead reference: SIGSEGV in ArgArray::BuildArgArrayFromObjectArray (Android 17, issue #2) and in
 * NterpGetInstanceFieldOffset (Android 13). A stub has the hooked method's own signature, so the runtime tracks its
 * arguments, and the original method is stored in a real method slot of the stub class, which the collector updates.
 * Check on a device: work/native-runtime/stubs/test (the old bridge dies within seconds there).
 *
 * The stubs live in their own in-memory dex: ART may save the app's own classes to a startup image, and a slot
 * holding another class's method must not get there.
 */
final class HookStubs implements Pine.HookHandler {
 private static final String TAG="AISkipHooks";
 private static final class Shape {Class<?> type;Method[] stubs,slots;HookCall[] calls;int used;}
 private final Pine.HookHandler bridge;private final ClassLoader loader;private final Method visible;private final Map<?,?> records;
 private final Map<String,Shape> shapes=new HashMap<>();
 private static int typed,built,bridged;private static long spent;

 private HookStubs(Pine.HookHandler bridge,byte[] dex)throws Exception{
  this.bridge=bridge;loader=new dalvik.system.InMemoryDexClassLoader(java.nio.ByteBuffer.wrap(dex),HookStubs.class.getClassLoader());
  visible=Pine.class.getDeclaredMethod("makeClassesVisiblyInitialized",long.class);visible.setAccessible(true);
  Field f=Pine.class.getDeclaredField("sHookRecords");f.setAccessible(true);records=(Map<?,?>)f.get(null);
 }
 /** Call before PineEnhances.enableDelayHook(), which wraps the current handler. */
 static void install(byte[] dex)throws Exception{
  if(android.os.Build.VERSION.SDK_INT<26)return;
  HookStubs h=new HookStubs(Pine.getHookHandler(),dex);h.preload();Pine.setHookHandler(h);
 }
 static String counts(){return typed+" typed ("+built+" shapes built here), "+bridged+" bridged, "+spent/1000000+" ms";}

 /** Loads the whole stubs.dex at once: waiting for visible initialization stops every thread, so do it once. */
 private void preload(){
  long start=System.nanoTime();
  try{
   for(String item:((String)Class.forName("dev.aiskip.stub.All",true,loader).getField("SHAPES").get(null)).split(" "))shapes.put(item,read(Class.forName("dev.aiskip.stub.S_"+item,true,loader)));
   settle();
  }catch(Exception error){shapes.clear();android.util.Log.w(TAG,"Stub preload",error);}
  spent+=System.nanoTime()-start;
 }
 private static Shape read(Class<?> type)throws Exception{
  Shape s=new Shape();s.type=type;s.calls=(HookCall[])type.getField("C").get(null);s.stubs=new Method[s.calls.length];s.slots=new Method[s.calls.length];
  // Read every method before the first hook: a used slot no longer describes itself.
  for(Method m:type.getDeclaredMethods()){m.setAccessible(true);int n=Integer.parseInt(m.getName().substring(1));(m.getName().charAt(0)=='h'?s.stubs:s.slots)[n]=m;}
  return s;
 }
 /** Until a class is visibly initialized its static methods still start at the resolution trampoline. */
 private void settle()throws Exception{if(android.os.Build.VERSION.SDK_INT>=29)visible.invoke(null,Pine.currentArtThread0());}
 /** A class with a free stub: from stubs.dex, or built here when that one is missing or full. */
 private Shape shape(String name)throws Exception{
  Shape s=shapes.get(name);if(s!=null&&s.used<s.stubs.length)return s;
  long start=System.nanoTime();Class<?> type=null;
  if(s==null)try{type=Class.forName("dev.aiskip.stub.S_"+name,true,loader);}catch(ClassNotFoundException absent){}
  if(type==null){
   int count=s==null?2:StubDex.MAX;
   type=Class.forName("dev.aiskip.stub.S_"+name,true,new dalvik.system.InMemoryDexClassLoader(java.nio.ByteBuffer.wrap(StubDex.build(name,count)),HookStubs.class.getClassLoader()));
   type.getField("C").set(null,new HookCall[count]);built++;
  }
  s=read(type);settle();spent+=System.nanoTime()-start;
  shapes.put(name,s);return s;
 }
 private boolean typed(Pine.HookRecord record,boolean init)throws Exception{
  String name=HookCall.shape(record.target);Shape s;int n;
  // Only the slot is taken under the lock. Pine may run a static initializer below, and the main thread must not wait for it.
  synchronized(this){
   try{s=shape(name);}catch(Throwable error){bridged++;android.util.Log.w(TAG,"No typed stub "+name,error);return false;}
   n=s.used++;typed++;
  }
  if(android.util.Log.isLoggable(TAG,android.util.Log.DEBUG))android.util.Log.d(TAG,"Typed stub "+name);
  s.calls[n]=new HookCall(record);
  records.remove(record.artMethod);// Pine.hook has just added this record, hookReplace adds it again.
  Pine.hookReplace(record,s.stubs[n],s.slots[n],init);
  s.type.getField("mark").set(null,record);// A tracked write, so a partial collection visits this class and its new slot.
  return true;
 }
 @Override public MethodHook.Unhook handleHook(Pine.HookRecord record,MethodHook hook,int modifiers,boolean newMethod,boolean canInit){
  if(newMethod)try{if(typed(record,canInit))newMethod=false;}
   catch(Exception error){throw new IllegalStateException("Typed hook failed: "+record.target,error);}
  return bridge.handleHook(record,hook,modifiers,newMethod,canInit);
 }
 @Override public void handleUnhook(Pine.HookRecord record,MethodHook hook){bridge.handleUnhook(record,hook);}
}

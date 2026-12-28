package dev.aiskip;

import android.app.*;
import android.content.Context;
import android.os.*;
import android.view.View;
import java.io.*;

/**
 * The only class TikTok's patched methods call. It starts the module from a light update if there is a valid one,
 * otherwise from the APK. The update lives in its own class loader, so TikTok's precompiled code can't mix the two.
 */
public final class Gate {
 private static final String TAG="FraxTokGate";
 private static volatile Entry entry;
 private Gate(){}

 public static void init(Application app,Context base){
  releaseStartWait(app);
  Entry e=entry;if(e==null)e=start(app,base);
  e.init(app,base);
 }
 public static void onFeed(Object response){Entry e=entry;if(e!=null)e.feed(response);}
 public static void onProgress(Object player,String source,long position,long duration){Entry e=entry;if(e!=null)e.progress(player,source,position,duration);}
 public static void attach(Object assem,View view){Entry e=entry;if(e!=null)e.attach(assem,view);}
 public static void bind(Object assem,Object item){Entry e=entry;if(e!=null)e.bind(assem,item);}

 /**
  * Two of TikTok's start tasks (PreloaderInAppInit.LJIIZILJ) wait in an empty loop for a static long (X.02mk.LJIIL)
  * that attachBaseContext sets right after the mod has started. PatchStartFlag makes the field volatile, so the loop
  * always ends; setting it here, before the module is loaded, keeps two cores free during the start. A light update
  * loaded first once left both tasks spinning for good. attachBaseContext writes its own timestamp afterwards.
  */
 private static void releaseStartWait(Application app){
  try{
   java.lang.reflect.Field f=Class.forName("X.02mk",true,app.getClassLoader()).getDeclaredField("LJIIL");f.setAccessible(true);
   if(f.getType()==long.class&&f.getLong(null)==0L)f.setLong(null,SystemClock.uptimeMillis());
  }catch(Throwable ignored){}
 }

 private static synchronized Entry start(Application app,Context c){
  if(entry!=null)return entry;
  Entry made=null;
  try{
   final File dir=Patch.dir(c.getFilesDir());
   if(new File(dir,Patch.INFO).isFile()){
    long t=SystemClock.uptimeMillis();boolean main=c.getPackageName().equals(process());
    Patch p=Patch.choose(dir,Core.abi(),Core.apkBuild(),main);
    if(p!=null){
     File dex=new File(dir,Patch.DEX);if(dex.canWrite())dex.setReadOnly();
     made=(Entry)new Loader(dex.getPath(),c.getCodeCacheDir().getPath(),Gate.class.getClassLoader()).loadClass("dev.aiskip.Main").newInstance();
     if(main)watch(app,new File(dir,Patch.BOOTS));
     android.util.Log.i(TAG,"Module from update "+p.build+" in "+(SystemClock.uptimeMillis()-t)+" ms");
    }else android.util.Log.w(TAG,"Update ignored, module from the APK");
   }
  }catch(Throwable e){android.util.Log.e(TAG,"Update not loaded, module from the APK",e);made=null;}
  return entry=made==null?new Main():made;
 }

 /** The start counts as good after 10 seconds or once the user leaves the first screen. */
 private static void watch(Application app,final File boots){
  new Handler(Looper.getMainLooper()).postDelayed(boots::delete,10000);
  if(app!=null)app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
   public void onActivityPaused(Activity a){boots.delete();}
   public void onActivityCreated(Activity a,Bundle b){} public void onActivityStarted(Activity a){} public void onActivityResumed(Activity a){}
   public void onActivityStopped(Activity a){} public void onActivitySaveInstanceState(Activity a,Bundle b){} public void onActivityDestroyed(Activity a){}
  });
 }

 private static String process(){
  if(Build.VERSION.SDK_INT>=28)return Application.getProcessName();
  String s=Patch.read(new File("/proc/self/cmdline"));int end=s==null?-1:s.indexOf(0);return s==null?"":end<0?s.trim():s.substring(0,end);
 }

 /** Module classes come from the update; Entry, Core, the libraries and TikTok itself from the APK. */
 private static final class Loader extends dalvik.system.DexClassLoader {
  Loader(String dex,String cache,ClassLoader apk){super(dex,cache,null,apk);}
  @Override protected Class<?> loadClass(String name,boolean resolve)throws ClassNotFoundException{
   if(name.startsWith("dev.aiskip.")&&!name.equals("dev.aiskip.Entry")&&!name.equals("dev.aiskip.Core")){
    synchronized(this){Class<?> c=findLoadedClass(name);if(c!=null)return c;try{return findClass(name);}catch(ClassNotFoundException ignored){}}
   }
   return super.loadClass(name,resolve);
  }
 }
}

package dev.aiskip;

import android.util.Log;
import java.lang.reflect.*;
import java.util.*;

/** Local startup checks: synthetic model objects only, no account data or API calls. */
final class NativeDiagnostics {
 static volatile boolean probing;
 private static Class<?> type(String name)throws Exception{return Class.forName(name,false,Bridge.context.getClassLoader());}
 private static void log(String text){Log.i("AISkipNative",text);}
 static void run(){
  try{
   log("Original mod started="+(type("com.windukk.mod.Main").getField("e").get(null)!=null));
   Object settings=type("Z.ac").getMethod("e").invoke(null);
   boolean hide=type("Z.bc").getField("d").getBoolean(settings);
   log("hide_ads="+hide);
   Class<?> model=type("com.ss.android.ugc.aweme.feed.model.FeedItemList");
   for(String name:new String[]{"getItems","getPreloadAds","isHasAd"})hook(model.getMethod(name));
   hook(type("com.ss.android.ugc.aweme.story.feed.immersive.digg.ImmersiveStoryDiggAssem").getMethod("onViewCreated",android.view.View.class));
   try{hook(type("com.ss.android.ugc.aweme.story.feed.immersive.component.StoryShareComponent").getMethod("A4",Object.class));}catch(NoSuchMethodException e){hook(type("com.ss.android.ugc.aweme.story.feed.immersive.component.StoryShareComponent").getMethod("l4",Object.class));}
   for(Method m:type("com.ss.android.ugc.trill.download.configuration.AwemeVideoDownloadConfiguration").getDeclaredMethods())if(m.getName().equals("LJFF"))hook(m);
   for(Method m:type("X.0W4G").getDeclaredMethods())if(m.getName().equals("LIZIZ"))hook(m);
   for(Method m:type("com.ss.android.ugc.aweme.watermark.WaterMarkServiceImpl").getDeclaredMethods())if(m.getName().equals("waterMark"))hook(m);
   Map<?,?> overrides=(Map<?,?>)type("Z.b3").getField("a").get(null);
   log("Original config count="+overrides.size()+" timestamp="+overrides.get("feed_title_timestamp_trial")+" auto_scroll="+overrides.get("fyp_auto_scroll"));
   probing=true;
   try{
    Class<?> aweme=type("com.ss.android.ugc.aweme.feed.model.Aweme");
    Object normal=aweme.newInstance(),ad=aweme.newInstance();
    aweme.getMethod("setAid",String.class).invoke(normal,"local-diagnostic-normal");aweme.getMethod("setAid",String.class).invoke(ad,"local-diagnostic-ad");
    aweme.getMethod("setAd",boolean.class).invoke(ad,true);
    Class<?> raw=type("com.ss.android.ugc.aweme.feed.model.AwemeRawAd");
    aweme.getMethod("setAwemeRawAd",raw).invoke(ad,raw.newInstance());
    boolean classified=(Boolean)type("Z.a").getMethod("a",aweme).invoke(null,ad);
    Object response=model.newInstance();
    model.getField("items").set(response,new ArrayList<>(Arrays.asList(normal,ad)));
    List<?> result=(List<?>)model.getMethod("getItems").invoke(response);
    log("Synthetic native ad classified="+classified+" remaining="+result.size()+" normalKept="+result.contains(normal)+" adKept="+result.contains(ad));
    probing=false;
    model.getField("items").set(response,new ArrayList<>(Arrays.asList(normal,ad)));
    model.getField("preloadAds").set(response,new ArrayList<>(Collections.singletonList(ad)));
    model.getField("hasAd").setBoolean(response,true);
    NativeFeed.prepare(response);
    List<?> direct=(List<?>)model.getField("items").get(response);
    log("Direct original filter remaining="+direct.size()+" normalKept="+direct.contains(normal)+" adKept="+direct.contains(ad)+" preloads="+((List<?>)model.getField("preloadAds").get(response)).size()+" hasAd="+model.getField("hasAd").getBoolean(response));
   }finally{probing=false;}
  }catch(Throwable failure){probing=false;log("Startup check failed="+failure.getClass().getSimpleName());}
 }
 private static void hook(Method method)throws Exception{
  boolean hooked=(Boolean)type("com.windukk.hook.HookBridge").getMethod("isHooked",Member.class).invoke(null,method);
  log(method.getDeclaringClass().getSimpleName()+"."+method.getName()+" hooked="+hooked);
 }
}

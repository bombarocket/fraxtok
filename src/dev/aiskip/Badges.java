package dev.aiskip;
import java.util.*;
import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/**
 * FraxTok badge next to a profile's @handle. Only mod users see it: it is drawn on the phone, TikTok's servers know
 * nothing about it. The list is built in and refreshed once a day from badges.json in the project repository.
 * The file can only pick a known badge kind per handle ("dev", "supporter"); it never supplies text, so it cannot inject anything.
 */
final class Badges {
 static final String URL="https://raw.githubusercontent.com/bombarocket/fraxtok/main/badges.json";
 private static volatile Map<String,String> kinds=builtIn();
 private Badges(){}

 static Map<String,String> builtIn(){Map<String,String> m=new HashMap<>();m.put("fraspix1","dev");return m;}

 static void install(ClassLoader loader){
  try{
   load();
   Class<?> describe=Class.forName("com.ss.android.ugc.profile.platform.base.data.Describe",true,loader);
   Pine.hook(describe.getDeclaredMethod("getText"),new MethodHook(){@Override public void afterCall(Pine.CallFrame frame){
    try{Object r=frame.getResult();if(r instanceof String){String d=decorate((String)r);if(d!=null)frame.setResult(d);}}catch(Throwable ignored){}
   }});
   // ART inlines the tiny getter into its callers on many phones, so also decorate where the profile header renders it:
   // CommonInfoBaseUIComponent.Tr(text, suffix, rtl) and Dr(view, text, suffix) (TikTok 47.9.3).
   try{
    Class<?> info=Class.forName("com.ss.android.ugc.profile.platform.business.header.business.info.business.userinfo.base.CommonInfoBaseUIComponent",true,loader);
    for(java.lang.reflect.Method m:info.getDeclaredMethods()){
     Class<?>[] p=m.getParameterTypes();int at=-1;
     if(p.length==3&&p[0]==CharSequence.class&&p[1]==CharSequence.class&&p[2]==boolean.class&&m.getReturnType()==CharSequence.class)at=0;
     else if(p.length==3&&p[1]==CharSequence.class&&p[2]==CharSequence.class&&m.getReturnType()==CharSequence.class)at=1;
     if(at<0)continue;final int i=at;
     Pine.hook(m,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){
      try{Object t=f.args[i];if(t instanceof CharSequence){String d=decorate(t.toString());if(d!=null)f.args[i]=d;}}catch(Throwable ignored){}
     }});
    }
   }catch(Throwable t){android.util.Log.w("AISkip","FraxTok badges header: "+t.getClass().getSimpleName());}
   refreshLater();
   android.util.Log.i("AISkip","FraxTok badges installed");
  }catch(Throwable error){android.util.Log.w("AISkip","FraxTok badges unavailable",error);}
 }


 /** The handle with the badge and the user's note appended, or null when there is nothing to add or it is already added. */
 static String decorate(String s){
  if(s==null||s.contains("◆")||s.contains("  · "))return null;
  boolean badges=Bridge.prefs==null||Bridge.prefs.getBoolean("fraxtok_badges",true);
  String h=handleOf(s.trim().startsWith("@")?s:"@"+s.trim());if(h==null)return null;
  String label=badges?label(kinds.get(h),I18n.ru()):null,note=Notes.get(h);if(label==null&&note==null)return null;
  return s.trim()+(label!=null?"  "+label:"")+(note!=null?"  · "+note:"");
 }

 /** "@fraspix1" -> "fraspix1"; anything already decorated or not a handle -> null. */
 static String handleOf(String s){if(s==null)return null;s=s.trim();if(!s.startsWith("@"))return null;String h=s.substring(1).toLowerCase(Locale.ROOT);return h.matches("[a-z0-9._]{2,24}")?h:null;}

 /** Accounts of the mod's author: their videos are never skipped. */
 static boolean own(String handle){if(handle==null)return false;String h=handle.trim().toLowerCase(Locale.ROOT);if(h.startsWith("@"))h=h.substring(1);return "dev".equals(kinds.get(h));}

 static String label(String kind,boolean ru){if("dev".equals(kind))return ru?"◆ автор FraxTok":"◆ FraxTok dev";if("supporter".equals(kind))return ru?"◆ поддержал FraxTok":"◆ FraxTok supporter";return null;}

 static Map<String,String> parse(String json){
  Map<String,String> m=builtIn();
  try{org.json.JSONObject o=new org.json.JSONObject(json);Iterator<String> it=o.keys();while(it.hasNext()){String h=it.next(),k=o.optString(h);h=h.toLowerCase(Locale.ROOT);if(h.matches("[a-z0-9._]{2,24}")&&label(k,true)!=null)m.put(h,k);}}catch(Throwable ignored){}
  return m;
 }

 static void load(){if(Bridge.prefs!=null){String saved=Bridge.prefs.getString("badges_json",null);if(saved!=null)kinds=parse(saved);}}

 static void refreshLater(){
  if(Bridge.prefs==null)return;long now=System.currentTimeMillis();if(now-Bridge.prefs.getLong("badges_at",0)<86400000L)return;
  Thread t=new Thread(()->{java.net.HttpURLConnection c=null;try{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);Thread.sleep(30000);
   c=(java.net.HttpURLConnection)new java.net.URL(URL).openConnection();c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setUseCaches(false);
   if(c.getResponseCode()==200){byte[] buf=new byte[16384];int n,total=0;java.io.InputStream in=c.getInputStream();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();while((n=in.read(buf))>0&&(total+=n)<=16384)out.write(buf,0,n);String body=out.toString("UTF-8");kinds=parse(body);Bridge.prefs.edit().putString("badges_json",body).putLong("badges_at",System.currentTimeMillis()).apply();}
   else if(c.getResponseCode()==404)Bridge.prefs.edit().putLong("badges_at",System.currentTimeMillis()).apply();
  }catch(Throwable ignored){}finally{if(c!=null)c.disconnect();}},"fraxtok-badges");t.setDaemon(true);t.start();
 }
}

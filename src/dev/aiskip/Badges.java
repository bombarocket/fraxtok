package dev.aiskip;
import java.util.*;
import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/**
 * FraxTok badge next to a profile's @handle. Only mod users see it: it is drawn on the phone, TikTok's servers know
 * nothing about it. The list is built in and refreshed once a day from badges.json in the project repository.
 * The file can only pick a known badge kind per handle ("dev"); it never supplies text, so it cannot inject anything.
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
    try{Object r=frame.getResult();if(!(r instanceof String))return;boolean badges=Bridge.prefs==null||Bridge.prefs.getBoolean("fraxtok_badges",true);String s=(String)r;String h=handleOf(s.trim().startsWith("@")?s:"@"+s.trim());if(h==null)return;String label=badges?label(kinds.get(h),I18n.ru()):null,note=Notes.get(h);if(label==null&&note==null)return;frame.setResult(s.trim()+(label!=null?"  "+label:"")+(note!=null?"  · "+note:""));}catch(Throwable ignored){}
   }});
   refreshLater();
   android.util.Log.i("AISkip","FraxTok badges installed");
  }catch(Throwable error){android.util.Log.w("AISkip","FraxTok badges unavailable",error);}
 }


 /** "@fraspix1" -> "fraspix1"; anything already decorated or not a handle -> null. */
 static String handleOf(String s){if(s==null)return null;s=s.trim();if(!s.startsWith("@"))return null;String h=s.substring(1).toLowerCase(Locale.ROOT);return h.matches("[a-z0-9._]{2,24}")?h:null;}

 static String label(String kind,boolean ru){if("dev".equals(kind))return ru?"◆ автор FraxTok":"◆ FraxTok dev";return null;}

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

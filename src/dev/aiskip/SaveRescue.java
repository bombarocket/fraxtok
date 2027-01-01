package dev.aiskip;

import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.util.*;
import top.canyie.pine.*;
import top.canyie.pine.callback.MethodHook;

/** TikTok gives up on a video after its one link fails ("Couldn't download video. Tap to retry"), which happens with
 * stories. Before that message the video is taken from the player's cache or from the post's other links. */
final class SaveRescue {
 private SaveRescue(){}
 private static final long MAX=300L*1024*1024;
 private static final Set<String> busy=Collections.synchronizedSet(new HashSet<String>());
 static void install(ClassLoader cl){
  try{
   Method failed=Class.forName("X.1QYs",false,cl).getDeclaredMethod("invokeSuspend",Object.class);
   Class<?> own=Class.forName("X.14YT",false,cl);
   Pine.hook(failed,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){
    try{
     Object step=Followers.field(f.thisObject,"LL"),job=Followers.field(step,"LIZ"),listener=Followers.field(job,"LIZLLL");
     if(!own.isInstance(listener))return;
     Object post=Followers.field(listener,"LIZIZ"),ui=Followers.field(step,"LJI");int code=((Number)Followers.field(Followers.field(step,"LJFF"),"LIZLLL")).intValue();
     boolean show=Boolean.TRUE.equals(Followers.field(step,"LJII"));
     String id=String.valueOf(Bridge.call(post,"getAid"));Object video=Bridge.call(post,"getVideo");
     List<String> links=links(video);List<String> keys=video==null?new ArrayList<String>():CacheMedia.keys(video);
     if(links.isEmpty()&&keys.isEmpty()||!busy.add(id))return;
     long ms=0;try{ms=((Number)Bridge.call(video,"getDuration")).longValue();}catch(Exception ignored){}
     final long length=ms;
     android.util.Log.i("AISkip","Save rescue start code="+code+" links="+links.size());
     f.setResult(unit(cl));
     Thread t=new Thread(()->{
      boolean ok=false;try{ok=save(id,links,keys,length);}catch(Throwable e){android.util.Log.w("AISkip","Save rescue: "+e.getClass().getSimpleName());}
      busy.remove(id);final boolean done=ok;android.util.Log.i("AISkip","Save rescue done="+done);
      // The listener only clears TikTok's "downloading" state; the bar on screen belongs to ui.
      Bridge.MAIN.post(()->{try{call(listener,"onFailed");if(done)call(ui,"onSuccess");else if(show)for(Method m:ui.getClass().getMethods())if(m.getName().equals("onFailed")&&m.getParameterTypes().length==1){m.setAccessible(true);m.invoke(ui,code);break;}
      }catch(Throwable e){android.util.Log.w("AISkip","Save rescue end: "+e.getClass().getSimpleName());}});
     },"FraxTok-save");t.start();
    }catch(Throwable t){android.util.Log.w("AISkip","Save rescue hook: "+t.getClass().getSimpleName());}
   }});
   android.util.Log.i("AISkip","Save rescue installed");
  }catch(Throwable t){android.util.Log.w("AISkip","Save rescue unavailable: "+t.getClass().getSimpleName());}
 }
 private static Object unit(ClassLoader cl)throws Exception{Class<?> u=Class.forName("kotlin.Unit",false,cl);for(Field f:u.getDeclaredFields())if(Modifier.isStatic(f.getModifiers())&&f.getType()==u){f.setAccessible(true);return f.get(null);}throw new NoSuchFieldException();}
 private static void call(Object o,String name)throws Exception{Method m=o.getClass().getMethod(name);m.setAccessible(true);m.invoke(o);}

 /** Links without a watermark first, best quality first; the watermarked copy is the last resort. */
 static List<String> links(Object video){
  List<String> out=new ArrayList<>();if(video==null)return out;
  for(String g:new String[]{"getDownloadNoWatermarkAddr","getPlayAddrH264"})try{Engine.addUrls(out,Bridge.call(video,g));}catch(Exception ignored){}
  try{Object rates=Bridge.call(video,"getRawBitRate");if(rates instanceof List){List<Object> all=new ArrayList<>((List<?>)rates);Collections.sort(all,(a,b)->Integer.compare(rate(b),rate(a)));
   for(Object r:all)try{if(!Boolean.TRUE.equals(Bridge.call(r,"isDash"))&&Engine.compatibleRate(r))Engine.addUrls(out,Bridge.call(r,"getPlayAddr"));}catch(Exception ignored){}}}catch(Exception ignored){}
  for(String g:new String[]{"getProperPlayAddr","getPlayAddrBytevc1","getDownloadAddr"})try{Engine.addUrls(out,Bridge.call(video,g));}catch(Exception ignored){}
  return out.size()>16?new ArrayList<>(out.subList(0,16)):out;
 }
 private static int rate(Object r){int n=Engine.bitrate(r);return n==Integer.MAX_VALUE?0:n;}

 private static boolean save(String id,List<String> links,List<String> keys,long length)throws Exception{
  File media=CacheMedia.copy(keys,length,MAX);
  if(media!=null&&!DashSource.hasAudio(media)){media.delete();media=null;}
  android.util.Log.i("AISkip","Save rescue cache="+(media!=null));
  // A short loss of signal is a common reason for the failure: give the network a moment to come back.
  if(media==null)for(int i=0;i<40&&!online();i++)Thread.sleep(500);
  File silent=null;long end=SystemClock.elapsedRealtime()+180000;
  for(int i=0;media==null&&i<links.size()&&SystemClock.elapsedRealtime()<end;i++){
   File f=File.createTempFile("fraxtok-save-",".mp4",Bridge.context.getCacheDir());boolean ok=false;
   try{load(links.get(i),f);ok=CacheMedia.unsupportedCodec(f)==null&&f.length()>1024&&DashSource.hasAudio(f);
    // A clip without sound is kept only when no other link has it.
    if(!ok&&silent==null&&Engine.validMedia(f,length)){silent=f;f=File.createTempFile("fraxtok-save-",".mp4",Bridge.context.getCacheDir());}}
   catch(Exception e){android.util.Log.i("AISkip","Save rescue link "+(i+1)+": "+(e instanceof IOException&&String.valueOf(e.getMessage()).startsWith("HTTP ")?e.getMessage():e.getClass().getSimpleName()));}
   finally{if(!ok)f.delete();}
   if(ok)media=f;
  }
  if(media==null)media=silent;else if(silent!=null)silent.delete();
  if(media==null)return false;
  try{publish(media,"fraxtok_"+id+".mp4");return true;}finally{media.delete();}
 }
 private static boolean online(){
  try{android.net.ConnectivityManager m=(android.net.ConnectivityManager)Bridge.context.getSystemService(Context.CONNECTIVITY_SERVICE);android.net.NetworkInfo n=m.getActiveNetworkInfo();return n!=null&&n.isConnected();}
  catch(Throwable t){return true;}
 }
 private static void load(String url,File to)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  try{
   c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("Referer","https://www.tiktok.com/");
   c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36");
   String cookie=null;try{cookie=android.webkit.CookieManager.getInstance().getCookie(url);}catch(Throwable ignored){}
   if(cookie!=null&&!cookie.trim().isEmpty())c.setRequestProperty("Cookie",cookie);
   int code=c.getResponseCode();if(code!=200)throw new IOException("HTTP "+code);
   long size=c.getContentLengthLong(),got=0;if(size>MAX)throw new IOException("size");
   try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(to)){byte[] b=new byte[65536];for(int n;(n=in.read(b))>0;){got+=n;if(got>MAX)throw new IOException("size");out.write(b,0,n);}}
   if(size>0&&got!=size)throw new IOException("cut");
  }finally{c.disconnect();}
 }
 private static void publish(File media,String name)throws IOException{
  Context c=Bridge.context;
  if(Build.VERSION.SDK_INT>=29){
   ContentResolver r=c.getContentResolver();ContentValues v=new ContentValues();
   v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.MIME_TYPE,"video/mp4");v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/TikTokYou/Videos");v.put(MediaStore.MediaColumns.IS_PENDING,1);
   Uri uri=r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException("insert");
   boolean ok=false;
   try{try(InputStream in=new FileInputStream(media);OutputStream out=r.openOutputStream(uri)){if(out==null)throw new IOException("open");copy(in,out);}
    v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);ok=r.update(uri,v,null,null)==1;if(!ok)throw new IOException("publish");
   }finally{if(!ok)r.delete(uri,null,null);}
  }else{
   File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"TikTokYou/Videos");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("dir");
   File to=new File(dir,name);for(int i=1;to.exists();i++)to=new File(dir,name.replace(".mp4"," ("+i+").mp4"));
   try(InputStream in=new FileInputStream(media);OutputStream out=new FileOutputStream(to)){copy(in,out);}
   android.media.MediaScannerConnection.scanFile(c,new String[]{to.getPath()},null,null);
  }
 }
 private static void copy(InputStream in,OutputStream out)throws IOException{byte[] b=new byte[65536];for(int n;(n=in.read(b))>0;)out.write(b,0,n);}
}

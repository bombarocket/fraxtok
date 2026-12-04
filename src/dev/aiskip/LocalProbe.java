package dev.aiskip;
import java.io.*;import java.util.*;import java.lang.reflect.*;

/** Development-only USB fixture check, gated by a private preference. Never fetches a URL. */
final class LocalProbe {
 static volatile boolean busy;
 static final String ID="aiskip-local-usb-check",KEY="aiskip_local_usb_cache_check";
 static void start(){if(!Bridge.prefs.getBoolean("debug_local_probe",false))return;new Thread(LocalProbe::run,"AI-local-USB-check").start();}
 static void run(){Object loader=null;String previous=Bridge.currentId;Set<String> wanted=Engine.wantedIds;boolean enabled=Bridge.prefs.getBoolean("enabled",true),local=Bridge.prefs.getBoolean("local_visual",false),auto=Bridge.prefs.getBoolean("local_auto",false),cloud=Bridge.prefs.getBoolean("cloud_fallback",true);File source=new File(Bridge.context.getCacheDir(),"aiskip-local-check.mp4"),trigger=new File(Bridge.context.getCacheDir(),"aiskip-local-run");
  try{
   long triggerDeadline=android.os.SystemClock.elapsedRealtime()+120000;while(!trigger.isFile()&&android.os.SystemClock.elapsedRealtime()<triggerDeadline)Thread.sleep(500);if(!trigger.isFile())throw new IOException("USB trigger timeout");
   if(!source.isFile()||source.length()>8L*1024*1024)throw new IOException("USB fixture absent or too large");
   Class<?> type=Class.forName("com.ss.mediakit.medialoader.AVMDLDataLoader",false,Bridge.context.getClassLoader());long deadline=android.os.SystemClock.elapsedRealtime()+45000;
   while(android.os.SystemClock.elapsedRealtime()<deadline){loader=type.getField("mInstance").get(null);if(loader!=null&&((Number)Bridge.field(loader,"mState")).intValue()==1)break;Thread.sleep(500);}
   if(loader==null||((Number)Bridge.field(loader,"mState")).intValue()!=1)throw new IOException("Playback cache service not initialized");
   Method write=type.getMethod("writeDataToFile",String.class,long.class,long.class,int.class,byte[].class);long offset=0;
   try(InputStream in=new FileInputStream(source)){byte[] bytes=new byte[65536];int n;while((n=in.read(bytes))!=-1){int code=((Number)write.invoke(loader,KEY,source.length(),offset,n,bytes)).intValue();if(code<0)throw new IOException("Native cache fixture write failed "+code);offset+=n;}}
   android.media.MediaMetadataRetriever metadata=new android.media.MediaMetadataRetriever();long duration;try{metadata.setDataSource(source.getAbsolutePath());duration=Long.parseLong(metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));}finally{try{metadata.release();}catch(Exception ignored){}}
   busy=true;Bridge.prefs.edit().putBoolean("enabled",true).putBoolean("local_visual",true).putBoolean("local_auto",true).putBoolean("cloud_fallback",false).apply();Bridge.currentId=ID;long started=android.os.SystemClock.elapsedRealtime();Engine.focus(new AwemeFixture(duration),Collections.emptyList());
   while(android.os.SystemClock.elapsedRealtime()-started<120000){Thread.sleep(500);if(!Engine.pending.contains(ID))break;}
   Engine.Result result=Engine.get(ID);StringBuilder summary=new StringBuilder();if(result==null)summary.append("no local result");else{summary.append("segments=").append(result.segments.length);for(SkipPolicy.Segment s:result.segments)summary.append(" [").append(s.start).append("..").append(s.end).append(s.clear?" auto]":" mark]");}String message=summary.toString();
   Bridge.prefs.edit().putString("local_probe_result",message).apply();android.util.Log.i("AISkipLocal","USB integration "+message+" elapsed_ms="+(android.os.SystemClock.elapsedRealtime()-started));
  }catch(Throwable error){android.util.Log.w("AISkipLocal","USB integration unavailable: "+error.getClass().getSimpleName()+" "+String.valueOf(error.getMessage()));}
  finally{
   Bridge.prefs.edit().putBoolean("enabled",enabled).putBoolean("local_visual",local).putBoolean("local_auto",auto).putBoolean("cloud_fallback",cloud).putBoolean("debug_local_probe",false).apply();Bridge.currentId=previous;Engine.wantedIds=wanted;Engine.results.remove(ID);busy=false;
   if(loader!=null)try{loader.getClass().getMethod("removeCacheFile",String.class).invoke(loader,KEY);}catch(Exception ignored){}
   try{Engine.cache(ID,"local-visual-v2",true).delete();}catch(Exception ignored){}source.delete();trigger.delete();
  }
 }
 public static final class Address {public String getUrlKey(){return KEY;}public String getUri(){return KEY;}public List<String> getUrlList(){return Collections.singletonList("https://example.invalid/local-fixture-network-disabled");}}
 public static final class VideoFixture {final long duration;VideoFixture(long value){duration=value;}public long getDuration(){return duration;}public List<?> getRawBitRate(){return Collections.emptyList();}public Address getProperPlayAddr(){return new Address();}public Address getPlayAddrH264(){return new Address();}public Address getDownloadAddr(){return new Address();}public Object getCaptionModel(){return null;}public Object getCaptionDownloadAddr(){return null;}}
 public static final class AwemeFixture {final VideoFixture video;AwemeFixture(long d){video=new VideoFixture(d);}public String getAid(){return ID;}public VideoFixture getVideo(){return video;}public String getDesc(){return "USB local integration fixture";}}
}

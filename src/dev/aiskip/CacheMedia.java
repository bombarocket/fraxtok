package dev.aiskip;
import java.io.*;import java.util.*;import java.lang.reflect.*;import android.media.MediaMetadataRetriever;

/** Never requests playback or preload; exports only an already complete native cache entry. */
final class CacheMedia {
 static List<String> keys(Object video){LinkedHashSet<String> keys=new LinkedHashSet<>();
  for(String getter:new String[]{"getProperPlayAddr","getPlayAddrH264","getPlayAddrBytevc1","getDownloadAddr"})try{add(keys,Bridge.call(video,getter));}catch(Exception ignored){}
  try{Object rates=Bridge.call(video,"getRawBitRate");if(rates instanceof List)for(Object rate:(List<?>)rates)try{add(keys,Bridge.call(rate,"getPlayAddr"));}catch(Exception ignored){}}catch(Exception ignored){}
  return new ArrayList<>(keys);
 }
 private static void add(Set<String> keys,Object address){if(address==null)return;for(String name:new String[]{"getUrlKey","getUri","getRatioUri","getBitRatedRatioUri"})try{Object value=Bridge.call(address,name);if(value instanceof String&&((String)value).matches("[A-Za-z0-9_.-]{8,180}"))keys.add((String)value);}catch(Exception ignored){}}
 static File copy(List<String> keys,long expectedDuration){return copy(keys,expectedDuration,20L*1024*1024);}
 static File copy(List<String> keys,long expectedDuration,long maximum){
  try{
   Class<?> loaderClass=Class.forName("com.ss.mediakit.medialoader.AVMDLDataLoader",false,Bridge.context.getClassLoader());Object loader=loaderClass.getField("mInstance").get(null);if(loader==null)return null;
   Method infoMethod=loaderClass.getMethod("getCacheInfo",String.class),copyMethod=loaderClass.getMethod("copyFile",String.class,String.class,boolean.class);
   for(String key:keys){Object info=infoMethod.invoke(loader,key);if(info==null)continue;
    long size=((Number)Bridge.field(info,"mContentLenght")).longValue(),ready=((Number)Bridge.field(info,"mCacheSize")).longValue();
    if(size<256||size>maximum||ready<size)continue;
    File result=File.createTempFile("aiskip-local-",".mp4",Bridge.context.getCacheDir());boolean accepted=false;
    try{long started=android.os.SystemClock.elapsedRealtime();copyMethod.invoke(loader,key,result.getAbsolutePath(),false);
     if(result.length()<256||result.length()>maximum)continue;
     MediaMetadataRetriever reader=new MediaMetadataRetriever();try{reader.setDataSource(result.getAbsolutePath());long duration=Long.parseLong(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));if(Math.abs(duration-expectedDuration)>1500)continue;}finally{try{reader.release();}catch(Exception ignored){}}
     android.util.Log.i("AISkipLocal","Exported complete cache bytes="+result.length()+" ms="+(android.os.SystemClock.elapsedRealtime()-started));accepted=true;return result;
    }finally{if(!accepted)result.delete();}
   }
  }catch(Throwable failure){android.util.Log.i("AISkipLocal","Cache unavailable: "+failure.getClass().getSimpleName());}return null;
 }
}

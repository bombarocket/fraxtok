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
 /** Sample entries Android's MediaExtractor/MediaCodec and the bundled mp4 parser understand. TikTok's own player can
  *  cache ByteVC2 ("bvc2") streams that only its software decoder reads; such a copy must fall back to a download. */
 static final java.util.Set<String> DECODABLE=new java.util.HashSet<>(java.util.Arrays.asList("avc1","avc3","hvc1","hev1","mp4a","Opus","ac-3","ec-3","vp09","av01"));
 static String unsupportedCodec(File file){
  try(java.io.RandomAccessFile in=new java.io.RandomAccessFile(file,"r")){
   long pos=0,end=in.length();
   while(pos+8<=end){in.seek(pos);long size=in.readInt()&0xffffffffL;int type=in.readInt();long header=8;
    if(size==1){size=in.readLong();header=16;}else if(size==0)size=end-pos;
    if(size<header)return null;
    if(type==0x6d6f6f76){if(size>16L*1024*1024)return null;byte[] moov=new byte[(int)(size-header)];in.readFully(moov);return unsupportedEntry(moov);}
    pos+=size;}
  }catch(Exception ignored){}
  return null;
 }
 static String unsupportedEntry(byte[] moov){
  for(int i=0;i+20<=moov.length;i++){
   if(moov[i]!='s'||moov[i+1]!='t'||moov[i+2]!='s'||moov[i+3]!='d')continue;
   String entry=new String(moov,i+16,4,java.nio.charset.StandardCharsets.ISO_8859_1);
   if(!DECODABLE.contains(entry))return entry.replaceAll("[^\\x20-\\x7e]","?");
  }
  return null;
 }
 static File copy(List<String> keys,long expectedDuration){return copy(keys,expectedDuration,20L*1024*1024);}
 static File copy(List<String> keys,long expectedDuration,long maximum){
  try{
   Class<?> loaderClass=Class.forName("com.ss.mediakit.medialoader.AVMDLDataLoader",false,Bridge.context.getClassLoader());Object loader=loaderClass.getField("mInstance").get(null);if(loader==null)return null;
   Method infoMethod=loaderClass.getMethod("getCacheInfo",String.class),copyMethod=copier(loaderClass);
   for(String key:keys){Object info=infoMethod.invoke(loader,key);if(info==null)continue;
    long size=((Number)Bridge.field(info,"mContentLenght")).longValue(),ready=((Number)Bridge.field(info,"mCacheSize")).longValue();
    if(size<256||size>maximum||ready<size)continue;
    File result=File.createTempFile("aiskip-local-",".mp4",Bridge.context.getCacheDir());boolean accepted=false;
    try{long started=android.os.SystemClock.elapsedRealtime();invokeCopy(copyMethod,loader,key,result.getAbsolutePath());
     if(result.length()<256||result.length()>maximum)continue;
     MediaMetadataRetriever reader=new MediaMetadataRetriever();try{reader.setDataSource(result.getAbsolutePath());long duration=Long.parseLong(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));if(Math.abs(duration-expectedDuration)>1500)continue;}finally{try{reader.release();}catch(Exception ignored){}}
     String codec=unsupportedCodec(result);if(codec!=null){android.util.Log.i("AISkipLocal","Cache copy skipped: player codec "+codec+" is not decodable here");continue;}
     android.util.Log.i("AISkipLocal","Exported complete cache bytes="+result.length()+" ms="+(android.os.SystemClock.elapsedRealtime()-started));accepted=true;return result;
    }finally{if(!accepted)result.delete();}
   }
  }catch(Throwable failure){android.util.Log.i("AISkipLocal","Cache unavailable: "+failure.getClass().getSimpleName());}return null;
 }
 /** 47.4.3 had copyFile(String,String,boolean); 47.9.3 keeps copyFile(String,String) and copyFile(String,String,boolean,boolean). */
 static Method copier(Class<?> c)throws NoSuchMethodException{for(Class<?>[] t:new Class<?>[][]{{String.class,String.class},{String.class,String.class,boolean.class,boolean.class},{String.class,String.class,boolean.class}})try{return c.getMethod("copyFile",t);}catch(NoSuchMethodException ignored){}throw new NoSuchMethodException("copyFile");}
 static void invokeCopy(Method m,Object loader,String key,String path)throws Exception{int n=m.getParameterTypes().length;if(n==2)m.invoke(loader,key,path);else if(n==4)m.invoke(loader,key,path,false,false);else m.invoke(loader,key,path,false);}
}

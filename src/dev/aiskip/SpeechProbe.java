package dev.aiskip;
import java.io.*;import java.util.*;import org.json.*;
/** USB fixture through the real Engine pipeline in TikTok, with no media/caption URLs. */
final class SpeechProbe {
 static void start(){if(!Bridge.prefs.getBoolean("debug_speech_probe",false))return;new Thread(SpeechProbe::run,"AI-speech-USB-probe").start();}
 static void run(){
  android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
  File source=new File(Bridge.context.getCacheDir(),"aiskip-speech-check.mp4"),out=new File(Bridge.context.getFilesDir(),"aiskip-speech-report.json");long start=android.os.SystemClock.elapsedRealtime();
  String id="aiskip-speech-usb-"+start,previousId=Engine.focusedId,previousStatus=Bridge.status;Set<String> wanted=Engine.wantedIds;boolean busy=LocalProbe.busy,enabled=Bridge.prefs.getBoolean("enabled",true),local=Bridge.prefs.getBoolean("local_speech",false),reserve=Bridge.prefs.getBoolean("local_on_quota",true),visual=Bridge.prefs.getBoolean("local_visual",false);final long[] first={0};Thread observer=null;
  try{
   if(!source.isFile())throw new IOException("USB speech fixture missing");long duration=Long.parseLong(duration(source));
   LocalProbe.busy=true;Bridge.prefs.edit().putBoolean("enabled",true).putBoolean("local_speech",false).putBoolean("local_on_quota",true).putBoolean("local_visual",false).commit();Engine.wantedIds=Collections.singleton(id);Engine.focusedId=id;
   Engine.Video video=new Engine.Video(id,duration,Collections.emptyList(),Collections.emptyList(),"USB offline fixture");
   try(MediaCache.Lease saved=Engine.mediaCache().keep(Engine.mediaKey(video)+"-speech",source,System.currentTimeMillis())){}
   Engine.Task task=new Engine.Task(video,Engine.epoch);Engine.running.set(task);
   observer=new Thread(()->{try{while(!Thread.currentThread().isInterrupted()){Engine.Result seen=Engine.get(id);if(seen!=null&&seen.segments.length>0){first[0]=android.os.SystemClock.elapsedRealtime()-start;return;}Thread.sleep(50);}}catch(InterruptedException ignored){}},"AI-speech-probe-observer");observer.start();
   if(!Engine.tryLocalFallback(task))throw new IOException("Quota reserve was not entered");Engine.Result result=Engine.get(id);if(result==null||!Engine.completed.contains(id))throw new IOException("Offline Engine did not complete");
   android.os.Debug.MemoryInfo mem=new android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(mem);JSONObject report=OfflineSpeech.json(result.segments).put("release",Engine.RELEASE).put("elapsed_ms",android.os.SystemClock.elapsedRealtime()-start).put("first_mark_ms",first[0]).put("pss_kib",mem.getTotalPss()).put("original_jna",true).put("real_engine_pipeline",true).put("quota_reserve",task.localFallback).put("media_and_caption_urls",0);
   try(Writer writer=new OutputStreamWriter(new FileOutputStream(out),"UTF-8")){writer.write(report.toString(2));}android.util.Log.i("AISkipSpeech","USB speech PASS "+report);
  }catch(Throwable failure){android.util.Log.e("AISkipSpeech","USB speech FAIL",failure);try(Writer w=new OutputStreamWriter(new FileOutputStream(out),"UTF-8")){w.write(new JSONObject().put("error",failure.getClass().getName()+": "+failure.getMessage()).toString());}catch(Exception ignored){}}
  finally{if(observer!=null)observer.interrupt();Engine.running.remove();Engine.results.remove(id);Engine.completed.remove(id);Engine.wantedIds=wanted;Engine.focusedId=previousId;LocalProbe.busy=busy;Bridge.status=previousStatus;Bridge.prefs.edit().putBoolean("enabled",enabled).putBoolean("local_speech",local).putBoolean("local_on_quota",reserve).putBoolean("local_visual",visual).putBoolean("debug_speech_probe",false).commit();}
 }
 static String duration(File source)throws Exception{android.media.MediaMetadataRetriever reader=new android.media.MediaMetadataRetriever();try{reader.setDataSource(source.getAbsolutePath());return reader.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);}finally{reader.release();}}
}

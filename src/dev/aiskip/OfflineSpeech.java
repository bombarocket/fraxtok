package dev.aiskip;
import android.app.ActivityManager;import android.content.*;import android.os.*;
import java.io.*;import java.util.*;import java.util.concurrent.locks.ReentrantLock;
import org.json.*;import org.vosk.*;import com.sun.jna.NativeLibrary;

/** On-device Russian speech + literal commercial offers. NEVER invokes an API or cloud fallback. */
final class OfflineSpeech {
 static final ReentrantLock LOCK=new ReentrantLock();
 static volatile String lastVtt="";
 static final class Unavailable extends IOException {Unavailable(String message){super(message);}}
 interface Control {void check()throws Exception;void found(SkipPolicy.Segment[] marks);}
 static boolean selected(){Engine.Task task=Engine.running.get();return Bridge.prefs!=null&&(Bridge.prefs.getBoolean("local_speech",false)||Providers.key().isEmpty()||task!=null&&task.localFallback);}
 static void active()throws TrafficGuard.Cancelled {Engine.Task task=Engine.running.get();if(Thread.currentThread().isInterrupted()||task!=null&&(task.cancelled||task.version!=Engine.epoch||!Bridge.enabled()||Bridge.inBackground()||!Engine.wantedIds.contains(task.id)))throw new TrafficGuard.Cancelled();}
 static void copy(Context context,String path,File destination,Control control)throws Exception{String[] children=context.getAssets().list(path);if(children.length>0){if(!destination.isDirectory()&&!destination.mkdirs())throw new IOException(I18n.t("Нет места для локальной модели","No storage space for local model"));for(String child:children)copy(context,path+"/"+child,new File(destination,child),control);}else if(!destination.isFile()){File temp=new File(destination.getPath()+".tmp");try(InputStream in=context.getAssets().open(path);OutputStream out=new FileOutputStream(temp)){byte[] bytes=new byte[65536];int n;while((n=in.read(bytes))>=0){control.check();out.write(bytes,0,n);}}catch(Exception e){temp.delete();throw e;}if(!temp.renameTo(destination))throw new IOException(I18n.t("Не удалось сохранить локальную модель","Failed to save local speech model"));}}
 static File prepare(Context context,Control control)throws Exception{
  File model=new File(context.getNoBackupFilesDir(),"aiskip-speech-ru-0.22");copy(context,"ai-skip-speech/model",model,control);
  // Use TikTok's existing matching JNA classes/native library; never replace its libjnidispatch.
  File nativeDir=context.getDir("aiskip-speech-native",0),nativeLib=new File(nativeDir,"libvosk.so");
  if(nativeLib.length()!=10042800L){File temp=new File(nativeDir,"libvosk.so.tmp");try(java.util.zip.ZipFile apk=new java.util.zip.ZipFile(context.getApplicationInfo().sourceDir);InputStream in=apk.getInputStream(apk.getEntry("lib/arm64-v8a/libvosk.so"));OutputStream out=new FileOutputStream(temp)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){control.check();out.write(b,0,n);}}if(!temp.renameTo(nativeLib))throw new IOException(I18n.t("Не удалось подготовить локальный движок","Failed to prepare local speech engine"));}
  NativeLibrary.addSearchPath("vosk",nativeDir.getAbsolutePath());LibVosk.setLogLevel(LogLevel.WARNINGS);return model;
 }
 static boolean hasMemory(Context context,long minBytes){try{ActivityManager manager=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();manager.getMemoryInfo(mem);return !mem.lowMemory&&mem.availMem>=minBytes;}catch(Throwable ignored){return false;}}
 static String toWebVtt(List<SpeechOffers.Word> words){
  if(words==null||words.isEmpty())return "";
  StringBuilder out=new StringBuilder("WEBVTT\n\n");
  int start=0;
  for(int i=0;i<words.size();i++){
   boolean last=i==words.size()-1;
   boolean gap=!last&&words.get(i+1).start-words.get(i).end>.6;
   boolean full=i-start+1>=10||words.get(i).end-words.get(start).start>=4.0;
   if(last||gap||full){
    double from=words.get(start).start,until=words.get(i).end;
    if(until>from){out.append(Captions.timestamp(from)).append(" --> ").append(Captions.timestamp(until)).append('\n');for(int j=start;j<=i;j++){if(j>start)out.append(' ');out.append(words.get(j).text);}out.append("\n\n");}
    start=i+1;
   }
  }
  return out.length()>8?out.toString():"";
 }
 static String transcribeVtt(Context context,File source,long duration,Control control)throws Exception{
  while(!LOCK.tryLock(100,java.util.concurrent.TimeUnit.MILLISECONDS))control.check();
  try{
   control.check();if(!hasMemory(context,450L*1024*1024))return "";
   File folder=prepare(context,control);List<SpeechOffers.Word> all=new ArrayList<>();
   try(Model model=new Model(folder.getAbsolutePath())){
    double seconds=duration/1000.0;
    for(double begin=0;begin<seconds;begin+=58){
     control.check();double end=Math.min(seconds,begin+60);
     try(Recognizer recognizer=new Recognizer(model,16000)){
      recognizer.setWords(true);final double[] base={Double.NaN};final List<SpeechOffers.Word> chunk=new ArrayList<>();
      SpeechPcm.decode(source,begin,end,new SpeechPcm.Sink(){
       public void check()throws Exception{control.check();}
       public void audio(byte[] pcm,int count,double at)throws Exception{control.check();if(Double.isNaN(base[0]))base[0]=at;if(recognizer.acceptWaveForm(pcm,count))chunk.addAll(words(new JSONObject(recognizer.getResult()),"result",base[0]));}
      });
      if(!Double.isNaN(base[0]))chunk.addAll(words(new JSONObject(recognizer.getFinalResult()),"result",base[0]));
      for(SpeechOffers.Word w:chunk)if(all.isEmpty()||w.start>=all.get(all.size()-1).end-.05)all.add(w);
     }
    }
   }
   return toWebVtt(all);
  }finally{LOCK.unlock();}
 }
 static SkipPolicy.Segment[] scan(Context context,File source,long duration,long position,Control control)throws Exception{return scan(context,source,duration,position,"",null,control);}
 /** The recognizer takes about 200 MB. Starting it close to the system's own limit gets TikTok killed on 4 GB phones. */
 static long needed(long threshold){return Math.max(300L*1024*1024,threshold+200L*1024*1024);}
 /** Phones sold as 4 GB and less: one heavy check at a time. */
 static boolean weak(Context context){ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();((ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);return weak(mem.totalMem);}
 static boolean weak(long totalMem){return totalMem>0&&totalMem<4300L*1024*1024;}
 static SkipPolicy.Segment[] scan(Context context,File source,long duration,long position,String description,List<SpeechOffers.Word> captions,Control control)throws Exception{
  while(!LOCK.tryLock(100,java.util.concurrent.TimeUnit.MILLISECONDS))control.check();
  long started=SystemClock.elapsedRealtime();try{
   control.check();ActivityManager manager=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();manager.getMemoryInfo(mem);if(mem.lowMemory||mem.availMem<needed(mem.threshold))throw new Unavailable(I18n.t("Мало свободной памяти для локальной речи; облако не включалось","Not enough free RAM for local speech; cloud skipped"));
   lastVtt="";List<String> anchors=VideoHints.anchors(description);
   if(captions!=null&&CaptionSpeech.gaps(captions,duration/1000.0).isEmpty()){SkipPolicy.Segment[] ready=segments(SpeechOffers.find(captions,anchors),duration);control.found(ready);return ready;}
   SpeechPcm.RmsTracker rms=new SpeechPcm.RmsTracker(duration/1000.0);
   File folder=prepare(context,control);List<SpeechOffers.Word> settled=new ArrayList<>(),allWords=new ArrayList<>();final List<SpeechOffers.Mark> marks=captions==null?new ArrayList<>():SpeechOffers.find(captions,anchors);
   try(Model model=new Model(folder.getAbsolutePath())){
    List<double[]> windows=captions==null?new ArrayList<>():CaptionSpeech.gaps(captions,duration/1000.0);double seconds=duration/1000.0;if(captions==null)for(double begin=0;begin<seconds;begin+=52)windows.add(new double[]{begin,Math.min(seconds,begin+60)});
    int first=captions==null?Math.min(windows.size()-1,(int)(Math.max(0,position/1000.0-3)/52)):0;List<double[]> ordered=new ArrayList<>();for(int i=first;i<windows.size();i++)ordered.add(windows.get(i));for(int i=0;i<first;i++)ordered.add(windows.get(i));
    int decodedWindows=0;IOException lastDecodeError=null;
    for(double[] range:ordered){control.check();Bridge.status=I18n.t("Без API: читаем речь "+(int)range[0]+"–"+(int)range[1]+" с","Offline: scanning speech "+(int)range[0]+"–"+(int)range[1]+"s");
     try(Recognizer recognizer=new Recognizer(model,16000)){
      recognizer.setWords(true);recognizer.setPartialWords(true);final double[] base={Double.NaN};final long[] bytes={0};final String[] previous={""};
      try{
       SpeechPcm.decode(source,range[0],range[1],new SpeechPcm.Sink(){
        public void check()throws Exception{control.check();}
        public void audio(byte[] pcm,int count,double at)throws Exception{
         control.check();if(Double.isNaN(base[0]))base[0]=at;bytes[0]+=count;rms.add(pcm,count,at);
         if(recognizer.acceptWaveForm(pcm,count)){settled.addAll(words(new JSONObject(recognizer.getResult()),"result",base[0]));publish(settled,anchors,marks,duration,control);previous[0]="";}
         else if(bytes[0]%(32000)<count){JSONObject partial=new JSONObject(recognizer.getPartialResult());List<SpeechOffers.Word> tentative=new ArrayList<>(settled);tentative.addAll(words(partial,"partial_result",base[0]));List<SpeechOffers.Mark> found=SpeechOffers.find(tentative,anchors);String signature=signature(found);
          // Only repeatable literal evidence gets a preview. Preview remains manual, never automatic.
          if(!signature.isEmpty()&&signature.equals(previous[0])){List<SpeechOffers.Mark> preview=new ArrayList<>(marks);merge(preview,found);control.found(segments(preview,duration));}previous[0]=signature;
         }
        }
       });
       decodedWindows++;
      }catch(IOException chunkError){
       lastDecodeError=chunkError;
       android.util.Log.w("AISkipSpeech","Chunk "+(int)range[0]+".."+(int)range[1]+" skipped: "+chunkError.getMessage());
       if(windows.size()==1&&range[0]==0)throw chunkError;
       settled.clear();
       continue;
      }
      if(!Double.isNaN(base[0]))settled.addAll(words(new JSONObject(recognizer.getFinalResult()),"result",base[0]));publish(settled,anchors,marks,duration,control);for(SpeechOffers.Word w:settled)if(allWords.isEmpty()||w.start>=allWords.get(allWords.size()-1).end-.05)allWords.add(w);
     }
     // Overlap is for phrases crossing windows; finalized detections are deduplicated below.
     settled.clear();
    }
    if(decodedWindows==0&&lastDecodeError!=null)throw lastDecodeError;
   }
   SkipPolicy.Segment[] result=segments(SpeechOffers.refineBoundaries(marks,rms.finish(),rms.bucketSec,duration/1000.0),duration);if(Bridge.prefs!=null&&Bridge.prefs.getBoolean("hidden_captions",true)&&!allWords.isEmpty()&&captions==null)lastVtt=toWebVtt(allWords);Bridge.prefs.edit().putLong("last_local_speech_ms",SystemClock.elapsedRealtime()-started).putInt("last_local_speech_marks",result.length).apply();return result;
  }finally{LOCK.unlock();}
 }
 static List<SpeechOffers.Word> words(JSONObject value,String key,double offset)throws JSONException{List<SpeechOffers.Word> words=new ArrayList<>();JSONArray items=value.optJSONArray(key);if(items!=null)for(int i=0;i<items.length();i++){JSONObject x=items.getJSONObject(i);double start=x.optDouble("start",Double.NaN),end=x.optDouble("end",Double.NaN);if(Double.isFinite(start)&&Double.isFinite(end)&&end>start)words.add(new SpeechOffers.Word(x.optString("word"),start+offset,end+offset,x.optDouble("conf",1)));}return words;}
 static String signature(List<SpeechOffers.Mark> found){StringBuilder s=new StringBuilder();for(SpeechOffers.Mark m:found)s.append(Math.round(m.start*2)).append(':').append(m.evidence.split(" ")[0]).append(';');return s.toString();}
 static void merge(List<SpeechOffers.Mark> marks,List<SpeechOffers.Mark> found){for(SpeechOffers.Mark m:found){int existing=-1;for(int i=0;i<marks.size();i++)if(m.start<marks.get(i).end&&m.end>marks.get(i).start){existing=i;break;}if(existing<0)marks.add(m);else if(m.end-m.start>marks.get(existing).end-marks.get(existing).start)marks.set(existing,m);}Collections.sort(marks,Comparator.comparingDouble(m->m.start));}
 static void publish(List<SpeechOffers.Word> words,List<String> anchors,List<SpeechOffers.Mark> marks,long duration,Control control)throws Exception{control.check();merge(marks,SpeechOffers.find(words,anchors));control.found(segments(marks,duration));}
 static SkipPolicy.Segment[] segments(List<SpeechOffers.Mark> marks,long duration){boolean auto=Bridge.prefs!=null&&Bridge.prefs.getBoolean("local_auto",true);List<SkipPolicy.Segment> out=new ArrayList<>();for(SpeechOffers.Mark mark:marks){SkipPolicy.Segment s=new SkipPolicy.Segment(Math.max(0,Math.round(mark.start*1000)),Math.min(duration-120,Math.round(mark.end*1000)),auto&&mark.strong?.93:.8,auto&&mark.strong,mark.evidence);if(s.valid(duration))out.add(s);}return out.toArray(new SkipPolicy.Segment[0]);}
 static JSONObject json(SkipPolicy.Segment[] marks)throws JSONException{JSONArray a=new JSONArray();for(SkipPolicy.Segment s:marks)a.put(new JSONObject().put("start",s.start).put("end",s.end).put("banner_clear",s.clear).put("confidence",s.confidence).put("evidence",AdCategory.brief(s.evidence,1000)));return new JSONObject().put("segments",a);}
 static boolean unquoted(JSONObject json){JSONArray items=json==null?null:json.optJSONArray("segments");if(items!=null)for(int i=0;i<items.length();i++)if(items.optJSONObject(i)!=null&&!items.optJSONObject(i).has("evidence"))return true;return false;}
 static SkipPolicy.Segment[] read(JSONObject json,long duration)throws JSONException{List<SkipPolicy.Segment> marks=new ArrayList<>();JSONArray items=json.getJSONArray("segments");for(int i=0;i<items.length();i++){JSONObject x=items.getJSONObject(i);SkipPolicy.Segment s=new SkipPolicy.Segment(x.getLong("start"),x.getLong("end"),x.optDouble("confidence",.8),x.optBoolean("banner_clear",false),x.optString("evidence"));if(s.valid(duration))marks.add(s);}return marks.toArray(new SkipPolicy.Segment[0]);}
}

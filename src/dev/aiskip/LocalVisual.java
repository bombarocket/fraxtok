package dev.aiskip;
import android.content.Context;import android.graphics.Bitmap;import android.media.MediaMetadataRetriever;import android.os.SystemClock;
import com.googlecode.tesseract.android.TessBaseAPI;import java.io.*;import java.util.*;

/** Experimental known VPN banner detector. No URL, HTTP, microphone or screen-capture access. */
public final class LocalVisual {
 public interface Control {boolean active();void found(SkipPolicy.Segment[] segments);default void covers(Cover.Area[] areas){}}
 public static final class Cancelled extends IOException {}
 public static final class Stats {public int frames,ocrMatches,dropped;public long decodeMs,ocrMs;}
 private static void active(Control c)throws Cancelled{if(!c.active())throw new Cancelled();}
 private static void model(Context c,File root,String lang)throws IOException{File data=new File(root,"tessdata/"+lang+".traineddata");if(data.isFile()&&data.length()>1000000)return;data.getParentFile().mkdirs();File pending=new File(data.getPath()+".tmp");try(InputStream in=c.getAssets().open("ai-skip-ocr/"+lang+".traineddata");OutputStream out=new FileOutputStream(pending)){byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);}if(!pending.renameTo(data)){pending.delete();throw new IOException("Local model unavailable");}}
 /** Fast grid + OCR-on-candidates scan; the old frame-by-frame OCR stays as a fallback for decoders that refuse flexible YUV. */
 public static SkipPolicy.Segment[] scan(Context context,File video,long duration,boolean automatic,Control control,Stats stats)throws Exception{
  try{return OverlayScan.scan(context,video,duration,automatic,control,stats);}
  catch(Cancelled c){throw c;}
  catch(Exception e){android.util.Log.w("AISkipLocal","Overlay scan failed, legacy OCR: "+e.getClass().getSimpleName()+" "+e.getMessage());}
  return scanLegacy(context,video,duration,automatic,control,stats);
 }
 static TessBaseAPI ocr(Context context)throws IOException{File root=new File(context.getFilesDir(),"ai-skip-ocr");model(context,root,"eng");model(context,root,"rus");TessBaseAPI tess=new TessBaseAPI();if(!tess.init(root.getAbsolutePath(),"rus+eng",TessBaseAPI.OEM_LSTM_ONLY)){tess.recycle();throw new IOException("Local OCR initialization failed");}tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT);return tess;}
 static SkipPolicy.Segment[] scanLegacy(Context context,File video,long duration,boolean automatic,Control control,Stats stats)throws Exception{

  if(android.os.Build.VERSION.SDK_INT<27)throw new IOException("Local video frames require Android 8.1");
  android.app.ActivityManager manager=(android.app.ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);if(manager!=null){android.app.ActivityManager.MemoryInfo memory=new android.app.ActivityManager.MemoryInfo();manager.getMemoryInfo(memory);if(memory.lowMemory||memory.availMem<192L*1024*1024)throw new IOException("Local scan paused for memory pressure");}
  active(control);File root=new File(context.getFilesDir(),"ai-skip-ocr");model(context,root,"eng");model(context,root,"rus");
  TessBaseAPI tess=new TessBaseAPI();MediaMetadataRetriever reader=new MediaMetadataRetriever();android.media.MediaExtractor extractor=new android.media.MediaExtractor();ArrayList<SkipPolicy.Segment> found=new ArrayList<>();
  try{
   if(!tess.init(root.getAbsolutePath(),"eng+rus",TessBaseAPI.OEM_LSTM_ONLY))throw new IOException("Local OCR initialization failed");
   tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT);reader.setDataSource(video.getAbsolutePath());extractor.setDataSource(video.getAbsolutePath());boolean selected=false;for(int track=0;track<extractor.getTrackCount();track++){String mime=extractor.getTrackFormat(track).getString(android.media.MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("video/")){extractor.selectTrack(track);selected=true;break;}}if(!selected)throw new IOException("Local video track unavailable");
   long actual=Long.parseLong(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));if(Math.abs(actual-duration)>1500)throw new IOException("Local duration mismatch");
   long stepMs=duration>60000?1500:1100;
   for(long position=0;position<duration-400;position+=stepMs){
    active(control);if(found.size()>=60)break;long began=SystemClock.elapsedRealtime();Bitmap image=frame(reader,position,stats,false);if(image==null)continue;
    String evidence;boolean match;Plate plate=null;try{evidence=read(tess,image,stats);match=LocalEvidence.knownVpnBanner(evidence);if(!match&&LocalEvidence.productHint(evidence)){for(int step=400;step<=1200&&!match;step+=400){active(control);Bitmap detail=reader.getScaledFrameAtTime(Math.min(duration-120,position+step)*1000,MediaMetadataRetriever.OPTION_CLOSEST,540,960);if(detail!=null)try{evidence=evidence+"\n"+read(tess,detail,stats);match=LocalEvidence.knownVpnBanner(evidence);}finally{detail.recycle();}}}if(match)plate=Plate.learn(image);}finally{image.recycle();}
    if(match){
     stats.ocrMatches++;long adjacent=Math.max(0,position-450);Bitmap confirmation=frame(reader,adjacent,stats);boolean second=false;
     if(confirmation!=null)try{String confirming=read(tess,confirmation,stats);second=LocalEvidence.knownVpnBanner(confirming)||LocalEvidence.productHint(confirming);if(!second){Bitmap detail=reader.getScaledFrameAtTime(adjacent*1000,MediaMetadataRetriever.OPTION_CLOSEST,540,960);if(detail!=null)try{second=match(tess,detail,stats);}finally{detail.recycle();}}}finally{confirmation.recycle();}
     if(!second&&position+450<duration-150){Bitmap forward=frame(reader,position+450,stats);if(forward!=null)try{String confirming=read(tess,forward,stats);second=LocalEvidence.knownVpnBanner(confirming)||LocalEvidence.productHint(confirming);}finally{forward.recycle();}}
     android.util.Log.i("AISkipLocal","OCR candidate ms="+position+" confirmed="+second+" plate="+(plate!=null));
     if(second&&plate!=null){long left=Math.max(0,position-8000),right=Math.min(duration-120,position+9000);
      if(!present(reader,left,plate,control,stats)&&!present(reader,right,plate,control,stats)){
       long start=transition(reader,left,position,plate,true,control,stats),end=transition(reader,position,right,plate,false,control,stats);
       if(end-start>=900&&end-start<=18000&&(found.isEmpty()||start>=found.get(found.size()-1).end)){
        SkipPolicy.Segment segment=new SkipPolicy.Segment(start,end,.97,automatic,evidence);if(segment.valid(duration)){found.add(segment);control.found(found.toArray(new SkipPolicy.Segment[0]));position=Math.max(position,end);}
       }
      }
     }
    }
    // Leave scheduling headroom for playback even on a weak device.
    Thread.sleep(Math.min(350,Math.max(40,(SystemClock.elapsedRealtime()-began)/2)));
   }
   return found.toArray(new SkipPolicy.Segment[0]);
  }finally{tess.recycle();extractor.release();try{reader.release();}catch(Exception ignored){}}
 }
 private static Bitmap frame(MediaMetadataRetriever reader,long position,Stats stats){return frame(reader,position,stats,false);}
 private static Bitmap frame(MediaMetadataRetriever reader,long position,Stats stats,boolean sync){long start=SystemClock.elapsedRealtime();Bitmap b=reader.getScaledFrameAtTime(position*1000,sync?MediaMetadataRetriever.OPTION_CLOSEST_SYNC:MediaMetadataRetriever.OPTION_CLOSEST,360,640);stats.frames++;stats.decodeMs+=SystemClock.elapsedRealtime()-start;if(b==null)throw new IllegalStateException("Local video decoder returned no frame");return b;}
 private static boolean match(TessBaseAPI tess,Bitmap image,Stats stats){return LocalEvidence.knownVpnBanner(read(tess,image,stats));}
 private static String read(TessBaseAPI tess,Bitmap image,Stats stats){Bitmap region=Bitmap.createBitmap(image,0,image.getHeight()*14/100,image.getWidth(),image.getHeight()*66/100),scaled=Bitmap.createScaledBitmap(region,(int)(region.getWidth()*1.8),(int)(region.getHeight()*1.8),true);region.recycle();if(scaled.getConfig()!=Bitmap.Config.ARGB_8888){Bitmap copy=scaled.copy(Bitmap.Config.ARGB_8888,false);scaled.recycle();scaled=copy;}long start=SystemClock.elapsedRealtime();try{tess.setImage(scaled);return tess.getUTF8Text();}finally{stats.ocrMs+=SystemClock.elapsedRealtime()-start;tess.clear();scaled.recycle();}}
 private static boolean present(MediaMetadataRetriever reader,long time,Plate p,Control c,Stats stats)throws Cancelled{active(c);Bitmap image=frame(reader,time,stats);if(image==null)return false;try{return p.present(image);}finally{image.recycle();}}
 private static long transition(MediaMetadataRetriever reader,long lo,long hi,Plate p,boolean entering,Control c,Stats stats)throws Cancelled{while(hi-lo>180){long mid=(hi+lo)/2;boolean match=present(reader,mid,p,c,stats);if(match==entering)hi=mid;else lo=mid;}return hi;}
 static final class Plate {
  final int color;final double top,bottom;final double threshold;
  Plate(int c,double t,double b,double threshold){color=c;top=t;bottom=b;this.threshold=threshold;}
  static Plate learn(Bitmap image){int[] histogram=new int[4096];int width=image.getWidth(),height=image.getHeight();for(int y=height*14/100;y<height*80/100;y+=2)for(int x=0;x<width;x+=3){int c=image.getPixel(x,y),r=(c>>16)&255,g=(c>>8)&255,b=c&255;if(r+g+b<420&&!(b>r+20&&b>g+5&&b>25&&r+g+b>45))continue;histogram[((r>>4)<<8)|((g>>4)<<4)|(b>>4)]++;}int best=0;for(int i=1;i<histogram.length;i++)if(histogram[i]>histogram[best])best=i;if(histogram[best]<100)return null;int color=0xff000000|(((best>>8)&15)*16+8)<<16|(((best>>4)&15)*16+8)<<8|((best&15)*16+8);int first=-1,last=-1;for(int y=height*14/100;y<height*80/100;y+=2){int count=0,total=0;for(int x=0;x<width;x+=3){total++;if(close(image.getPixel(x,y),color))count++;}if(count>total*.32){if(first<0)first=y;last=y;}}if(first<0||last-first<height*.08||last-first>height*.36)return null;Plate plate=new Plate(color,first/(double)height,(last+2)/(double)height,.09);if(plate.ratio(image)<.24)return null;return plate;}
  static boolean close(int a,int b){int tolerance=(((b>>16)&255)+((b>>8)&255)+(b&255)<300)?35:65;return Math.abs(((a>>16)&255)-((b>>16)&255))+Math.abs(((a>>8)&255)-((b>>8)&255))+Math.abs((a&255)-(b&255))<tolerance;}
  double ratio(Bitmap image){int matched=0,total=0;for(int y=(int)(top*image.getHeight());y<bottom*image.getHeight();y+=3)for(int x=0;x<image.getWidth();x+=4){total++;if(close(image.getPixel(x,y),color))matched++;}return total==0?0:matched/(double)total;}
  boolean present(Bitmap image){return ratio(image)>=threshold;}
 }
}

package dev.aiskip;
import java.io.*;

/** Development-only: runs the local banner scan on fixture files listed in cache/overlay-probe (one "path durationMs" per line). Never fetches anything. */
final class OverlayProbe {
 static void maybeStart(){
  File trigger=new File(Bridge.context.getCacheDir(),"overlay-probe");if(!trigger.isFile())return;
  new Thread(()->{
   try(BufferedReader in=new BufferedReader(new FileReader(trigger))){
    String line;while((line=in.readLine())!=null){line=line.trim();if(line.isEmpty())continue;String[] p=line.split(" ");File f=new File(p[0]);long duration=Long.parseLong(p[1]);
     long t0=android.os.SystemClock.elapsedRealtime();LocalVisual.Stats stats=new LocalVisual.Stats();
     try{SkipPolicy.Segment[] s=LocalVisual.scan(Bridge.context,f,duration,true,new LocalVisual.Control(){public boolean active(){return true;}public void found(SkipPolicy.Segment[] x){android.util.Log.i("AISkipProbe","partial "+f.getName()+" n="+x.length+" at ms="+(android.os.SystemClock.elapsedRealtime()-t0));}},stats);
      StringBuilder b=new StringBuilder();for(SkipPolicy.Segment x:s)b.append(String.format(java.util.Locale.ROOT," [%.2f-%.2f c=%.2f]",x.start/1000.0,x.end/1000.0,x.confidence));
      android.util.Log.i("AISkipProbe","DONE "+f.getName()+" ms="+(android.os.SystemClock.elapsedRealtime()-t0)+" frames="+stats.frames+" ocrMs="+stats.ocrMs+" decodeMs="+stats.decodeMs+b);
     }catch(Throwable t){android.util.Log.w("AISkipProbe","FAIL "+f.getName()+" "+t,t);}
    }
   }catch(Throwable t){android.util.Log.w("AISkipProbe","probe "+t);}
   trigger.delete();
  },"AI-overlay-probe").start();
 }
}

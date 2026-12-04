package dev.aiskip;
import java.io.*;
/** A physical excerpt with original compressed samples and timestamps reset to zero. */
final class MediaClip implements AutoCloseable {
 final File file;final double offset,duration;
 private MediaClip(File f,double[] range){file=f;offset=range[0];duration=range[1];}
 static MediaClip create(File source,double from,double to,File folder)throws Exception{
  if(from<0||to<=from)throw new IOException("Invalid clip range");File out=File.createTempFile("aiskip-clip-",".mp4",folder);boolean success=false;
  try{double[] range=Mp4ClipWriter.write(source,from,to,out,()->{if(Engine.running.get()!=null)TrafficGuard.check();});success=true;return new MediaClip(out,range);}finally{if(!success)out.delete();}
 }
 public void close(){file.delete();}
}

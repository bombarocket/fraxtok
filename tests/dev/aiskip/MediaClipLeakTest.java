package dev.aiskip;
import java.io.File;import java.nio.file.Files;
import dev.aiskip.mp4parser.muxer.Movie;import dev.aiskip.mp4parser.muxer.Track;import dev.aiskip.mp4parser.muxer.container.mp4.MovieCreator;

/** v32: clipping must not leave MediaDataBox temp copies (they leaked 2.6 GB on a test tablet). */
public final class MediaClipLeakTest {
 static int checks;static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 static int parserCopies(File dir){int n=0;File[] all=dir.listFiles();if(all!=null)for(File f:all)if(f.getName().startsWith("MediaDataBox"))n++;return n;}
 public static void main(String[] args)throws Exception{
  File temp=Files.createTempDirectory("aiskip-leak").toFile();System.setProperty("java.io.tmpdir",temp.getAbsolutePath());
  File source=new File("work/audit/long-story.mp4");if(!source.isFile())source=new File("work/audit/natria-excerpt.mp4");
  if(!source.isFile()){System.out.println("SKIP: no sample MP4 for clip leak checks");return;}
  File out=new File(temp,"clip.mp4");
  for(int round=0;round<3;round++){double[] range=Mp4ClipWriter.write(source,4,9,out,()->{});System.out.println("range "+range[0]+" +"+range[1]);check(range[0]<=4&&range[0]+range[1]>=9&&range[1]<=20,"clip covers requested window round "+round);}
  check(out.length()>10000&&out.length()<source.length(),"clip has real samples and is smaller than source");
  check(parserCopies(temp)==0,"no MediaDataBox temp copies after clipping");
  Movie movie=MovieCreator.build(out.getAbsolutePath()),original=MovieCreator.build(source.getAbsolutePath());double seconds=0;int samples=0;java.nio.ByteBuffer clipFrame=null,sourceFrame=null;
  for(Track t:movie.getTracks()){if("vide".equals(t.getHandler())){seconds=t.getDuration()/(double)t.getTrackMetaData().getTimescale();samples=t.getSamples().size();clipFrame=t.getSamples().get(10).asByteBuffer();}}
  for(Track t:original.getTracks())if("vide".equals(t.getHandler()))sourceFrame=t.getSamples().get(10).asByteBuffer();
  check(seconds>=9&&seconds<=20&&samples>30,"clipped video re-parses with frames");
  check(clipFrame!=null&&sourceFrame!=null&&clipFrame.remaining()>100&&clipFrame.equals(sourceFrame),"clip frame bytes match the source frame (payload read from source, not the skipped mdat)");
  for(Track t:movie.getTracks())t.close();for(Track t:original.getTracks())t.close();
  check(parserCopies(temp)==0,"re-parsing the clip also leaves no temp copies");
  long now=System.currentTimeMillis();File stale=new File(temp,"MediaDataBox123dev.aiskip.mp4parser.boxes.iso14496.part12.MediaDataBox@1");Files.write(stale.toPath(),new byte[10]);stale.setLastModified(now-3600000);
  File busy=new File(temp,"aiskip-clip-42.mp4");Files.write(busy.toPath(),new byte[10]);File foreign=new File(temp,"tiktok-video.mp4");Files.write(foreign.toPath(),new byte[10]);foreign.setLastModified(now-86400000);
  check(TempFiles.sweep(temp,now,TempFiles.ORPHAN_AGE)==10&&!stale.exists(),"sweep removes stale parser copies");
  check(busy.exists(),"sweep keeps a temp file that may still be in use");check(foreign.exists(),"sweep never touches TikTok's own cache files");
  System.out.println("PASS: "+checks+" clip leak and temp sweep checks");
 }
}

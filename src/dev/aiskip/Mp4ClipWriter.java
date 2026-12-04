package dev.aiskip;
import java.io.*;import java.util.*;
import dev.aiskip.mp4parser.muxer.*;import dev.aiskip.mp4parser.muxer.container.mp4.MovieCreator;import dev.aiskip.mp4parser.muxer.tracks.ClippedTrack;import dev.aiskip.mp4parser.muxer.builder.DefaultMp4Builder;

/** Preserves original decoding/composition timestamp tables, including B frames. */
public final class Mp4ClipWriter {
 static void merge(File videoFile,File audioFile,File destination)throws Exception{
  synchronized(Mp4ClipWriter.class){if(dev.aiskip.mp4parser.PropertyBoxParserImpl.BOX_MAP_CACHE==null){Properties mapping=new Properties();try(InputStream input=Mp4ClipWriter.class.getResourceAsStream("/aiskip-isoparser2-default.properties")){if(input==null)throw new IOException("MP4 parser definitions unavailable");mapping.load(input);}dev.aiskip.mp4parser.PropertyBoxParserImpl.BOX_MAP_CACHE=mapping;}}
  Movie video=MovieCreator.build(videoFile.getAbsolutePath()),audio=null;try{audio=MovieCreator.build(audioFile.getAbsolutePath());Track v=null,a=null;for(Track track:video.getTracks())if("vide".equals(track.getHandler())){v=track;break;}for(Track track:audio.getTracks())if("soun".equals(track.getHandler())){a=track;break;}if(v==null||a==null)throw new IOException("Paired stream track missing");double vd=v.getDuration()/(double)v.getTrackMetaData().getTimescale(),ad=a.getDuration()/(double)a.getTrackMetaData().getTimescale();if(Math.abs(vd-ad)>1.5)throw new IOException("Paired streams do not share the video timeline");TrafficGuard.check();Movie combined=new Movie();combined.setMatrix(video.getMatrix());combined.addTrack(v);combined.addTrack(a);try(FileOutputStream out=new FileOutputStream(destination)){new DefaultMp4Builder().build(combined).writeContainer(out.getChannel());}TrafficGuard.check();}finally{for(Track track:video.getTracks())try{track.close();}catch(Exception ignored){}if(audio!=null)for(Track track:audio.getTracks())try{track.close();}catch(Exception ignored){}}
 }
 public interface Control {void check()throws IOException;}
 public static double[] write(File source,double from,double to,File destination,Control control)throws Exception{
  synchronized(Mp4ClipWriter.class){if(dev.aiskip.mp4parser.PropertyBoxParserImpl.BOX_MAP_CACHE==null){Properties mapping=new Properties();try(InputStream input=Mp4ClipWriter.class.getResourceAsStream("/aiskip-isoparser2-default.properties")){if(input==null)throw new IOException("MP4 parser definitions unavailable");mapping.load(input);}dev.aiskip.mp4parser.PropertyBoxParserImpl.BOX_MAP_CACHE=mapping;}}
  Movie original=MovieCreator.build(source.getAbsolutePath());List<Track> tracks=new ArrayList<>(original.getTracks());
  try{
   Track video=null;for(Track track:tracks)if("vide".equals(track.getHandler())){video=track;break;}if(video==null)throw new IOException("Clip has no video track");
   double base=0,finish=to,time=0,scale=video.getTrackMetaData().getTimescale();long[] sync=video.getSyncSamples(),durations=video.getSampleDurations();int syncIndex=0;
   if(sync==null||sync.length==0)throw new IOException("Clip sync samples unavailable");
   for(int i=0;i<durations.length;i++){if(syncIndex<sync.length&&sync[syncIndex]==i+1){if(time<=from+.0001)base=time;if(time>=to){finish=time;break;}syncIndex++;}time+=durations[i]/scale;}
   if(finish>time&&time>=to)finish=to;Movie cropped=new Movie();cropped.setMatrix(original.getMatrix());
   for(Track track:tracks){
    control.check();if(!"vide".equals(track.getHandler())&&!"soun".equals(track.getHandler()))continue;
    long[] steps=track.getSampleDurations();double ticks=track.getTrackMetaData().getTimescale(),position=0;int begin=-1,end=steps.length;
    for(int i=0;i<steps.length;i++){if(begin<0&&position>=base-.0001)begin=i;if(position>=finish-.0001){end=i;break;}position+=steps[i]/ticks;}
    if(begin<0||end<=begin)throw new IOException("Empty clip track");cropped.addTrack(new ClippedTrack(track,begin,end));
   }
   control.check();try(FileOutputStream out=new FileOutputStream(destination)){new DefaultMp4Builder().build(cropped).writeContainer(out.getChannel());}control.check();return new double[]{base,finish-base};
  }finally{for(Track track:tracks)try{track.close();}catch(Exception ignored){}}
 }
}

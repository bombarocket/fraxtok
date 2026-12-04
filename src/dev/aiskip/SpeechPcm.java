package dev.aiskip;
import android.media.*;import java.io.*;import java.nio.*;

/** Streaming playback-track decoder with lightweight 100ms RMS energy tracking. */
final class SpeechPcm {
 interface Sink {void audio(byte[] pcm,int size,double seconds)throws Exception;void check()throws Exception;}
 static final class RmsTracker {
  final double bucketSec=0.1;final double[] buckets;final long[] counts;
  RmsTracker(double durationSec){int n=Math.max(1,(int)Math.ceil(durationSec/bucketSec)+4);buckets=new double[n];counts=new long[n];}
  void add(byte[] pcm,int bytes,double startSec){
   int samples=bytes/2;
   for(int i=0;i<samples;i++){
    int lo=pcm[i*2]&0xff,hi=pcm[i*2+1];
    short s=(short)((hi<<8)|lo);
    int b=(int)((startSec+i/16000.0)/bucketSec);
    if(b>=0&&b<buckets.length){buckets[b]+=s*(double)s;counts[b]++;}
   }
  }
  double[] finish(){
   double[] out=new double[buckets.length];
   for(int i=0;i<buckets.length;i++)out[i]=counts[i]>0?Math.sqrt(buckets[i]/counts[i]):0;
   return out;
  }
 }
 static void decode(File source,double from,double until,Sink sink)throws Exception{
  MediaExtractor extractor=new MediaExtractor();MediaCodec decoder=null;boolean started=false;
  try{extractor.setDataSource(source.getAbsolutePath());MediaFormat format=null;for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);if(f.getString(MediaFormat.KEY_MIME).startsWith("audio/")){format=f;extractor.selectTrack(i);break;}}if(format==null)throw new IOException(I18n.t("В ролике нет звуковой дорожки","Video has no audio track"));
   int rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);decoder=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));decoder.configure(format,null,null,0);decoder.start();started=true;extractor.seekTo((long)(from*1000000),MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
   boolean inputEnd=false,outputEnd=false;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();Resampler resampler=new Resampler(rate,channels,sink);long deadline=android.os.SystemClock.elapsedRealtime()+Math.max(90000,(long)((until-from)*2500));double first=Double.NaN;
   while(!outputEnd){sink.check();if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException(I18n.t("Локальный разбор звука занял слишком долго","Local audio decode timed out"));
    if(!inputEnd){int slot=decoder.dequeueInputBuffer(10000);if(slot>=0){ByteBuffer buffer=decoder.getInputBuffer(slot);long time=extractor.getSampleTime();int size=time==-1L||time>until*1000000?-1:extractor.readSampleData(buffer,0);if(size<0){decoder.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{decoder.queueInputBuffer(slot,0,size,time,0);extractor.advance();}}}
    int slot=decoder.dequeueOutputBuffer(info,10000);if(slot==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat actual=decoder.getOutputFormat();int encoding=actual.containsKey(MediaFormat.KEY_PCM_ENCODING)?actual.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;if(encoding!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException(I18n.t("Неподдерживаемый формат локального звука","Unsupported local audio format"));rate=actual.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=actual.getInteger(MediaFormat.KEY_CHANNEL_COUNT);resampler=new Resampler(rate,channels,sink);}
    else if(slot>=0){try{ByteBuffer buffer=decoder.getOutputBuffer(slot);if(info.size>0&&buffer!=null){buffer.position(info.offset);buffer.limit(info.offset+info.size);buffer.order(ByteOrder.LITTLE_ENDIAN);double pts=info.presentationTimeUs/1000000.0;int frames=info.size/(2*channels);int skip=Math.max(0,(int)Math.ceil((from-pts)*rate-1e-6));int count=Math.max(0,Math.min(frames,(int)Math.ceil((until-pts)*rate))-skip);if(count>0){if(Double.isNaN(first)){first=pts+skip/(double)rate;resampler.base=first;}buffer.position(info.offset+skip*2*channels);resampler.add(buffer,count);}}outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;}finally{decoder.releaseOutputBuffer(slot,false);}}
   }resampler.flush();if(Double.isNaN(first))throw new IOException(I18n.t("Пустая звуковая дорожка","Empty audio track"));
  }finally{if(decoder!=null){try{if(started)decoder.stop();}finally{decoder.release();}}extractor.release();}
 }
 static final class Resampler {final int rate,channels;final Sink sink;final byte[] pcm=new byte[8000];int used,n;long frame,output;double sum,base;
  Resampler(int r,int c,Sink s){rate=r;channels=c;sink=s;}
  void add(ByteBuffer in,int frames)throws Exception{for(int at=0;at<frames;at++){int sample=0;for(int c=0;c<channels;c++)sample+=in.getShort();sum+=sample/(double)channels;n++;frame++;while(frame*16000L>=((output+1)*rate)){short value=(short)Math.max(-32768,Math.min(32767,Math.round(n>0?sum/n:sample/(double)channels)));pcm[used++]=(byte)value;pcm[used++]=(byte)(value>>8);output++;sum=0;n=0;if(used==pcm.length)flush();}}}
  void flush()throws Exception{if(used>0){sink.audio(pcm,used,base+(output-used/2)/(double)16000);used=0;}}
 }
}

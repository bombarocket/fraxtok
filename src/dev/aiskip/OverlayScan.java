package dev.aiskip;
import android.content.Context;import android.graphics.Bitmap;import android.media.*;import android.os.SystemClock;
import com.googlecode.tesseract.android.TessBaseAPI;import java.io.*;import java.nio.ByteBuffer;import java.util.*;

/**
 * Fast local banner finder for weak devices. One sequential hardware decode of an already available file; every
 * ~0.25 s the frame is reduced to an 18x32 grid of colour cells. A sponsor overlay shows up as an abrupt change of a
 * compact part of the frame (not a scene cut). Only those bands are read with OCR, and only literal commercial text
 * (offer, price, call to action plus a service name) turns a band into an ad segment. No network access.
 */
final class OverlayScan {
 static final int GX=18,GY=32,N=GX*GY;
 static final double STEP=.25;
 static final int CELL_DIFF=70,MAX_SHOTS=4;
 static final int[] SHOT_DELAYS={2,6,12}; // samples after the first change: 0.5 s, 1.5 s, 3 s

 static final class Pop{final int index;final double time;final int x0,y0,x1,y1,count;Pop(int i,double t,int a,int b,int c,int d,int n){index=i;time=t;x0=a;y0=b;x1=c;y1=d;count=n;}}
 static final class Cluster{
  final List<Pop> pops=new ArrayList<>();int x0=GX,y0=GY,x1=-1,y1=-1;final List<Bitmap> shots=new ArrayList<>();final List<Double> shotTimes=new ArrayList<>();
  void add(Pop p){pops.add(p);x0=Math.min(x0,p.x0);y0=Math.min(y0,p.y0);x1=Math.max(x1,p.x1);y1=Math.max(y1,p.y1);}
  boolean touches(Pop p){return p.x0<=x1+1&&p.x1>=x0-1&&p.y0<=y1+1&&p.y1>=y0-1;}
  double first(){return pops.get(0).time;}double last(){return pops.get(pops.size()-1).time;}
  /** Keeps the first and the newest snapshot and, in between, the ones spread widest in time: an overlay that shows
   *  up late in a busy cluster (captions changing around it) must not be pushed out by the pops of its own exit. */
  void shot(Bitmap b,double time){
   shots.add(b);shotTimes.add(time);
   if(shots.size()<=MAX_SHOTS)return;
   int drop=1;double best=1e9;
   for(int i=1;i<shots.size()-1;i++){double gap=shotTimes.get(i)-shotTimes.get(i-1);if(gap<best){best=gap;drop=i;}}
   shots.remove(drop).recycle();shotTimes.remove(drop);
  }
  void recycle(){for(Bitmap b:shots)b.recycle();shots.clear();shotTimes.clear();}
 }

 // ---- pure grid logic (no Android types), checked on desktop against ffmpeg frames ----
 static int diff(byte[] a,byte[] b,int c){return Math.abs((a[c*3]&255)-(b[c*3]&255))+Math.abs((a[c*3+1]&255)-(b[c*3+1]&255))+Math.abs((a[c*3+2]&255)-(b[c*3+2]&255));}
 static Pop pop(int index,double time,byte[] previous,byte[] current){
  int n=0,x0=GX,y0=GY,x1=-1,y1=-1;
  for(int c=0;c<N;c++)if(diff(current,previous,c)>CELL_DIFF){n++;int x=c%GX,y=c/GX;if(x<x0)x0=x;if(x>x1)x1=x;if(y<y0)y0=y;if(y>y1)y1=y;}
  double fraction=n/(double)N;if(fraction<.03||fraction>.6)return null;
  int area=(x1-x0+1)*(y1-y0+1);if(n/(double)area<.45)return null;
  if(x1-x0+1>=GX-2&&y1-y0+1>=GY*3/4)return null; // scene change or camera move, not an overlay
  return new Pop(index,time,x0,y0,x1,y1,n);
 }
 static double global(byte[] a,byte[] b){int n=0;for(int c=0;c<N;c++)if(diff(a,b,c)>CELL_DIFF)n++;return n/(double)N;}
 static double changed(byte[] a,byte[] b,Cluster box){int n=0,total=0;for(int y=box.y0;y<=box.y1;y++)for(int x=box.x0;x<=box.x1;x++){int c=y*GX+x;total++;if(diff(a,b,c)>CELL_DIFF)n++;}return total==0?0:n/(double)total;}
 static boolean candidate(Cluster c){int w=c.x1-c.x0+1,h=c.y1-c.y0+1;return w>=4&&h>=2&&c.last()-c.first()<=25;}
 /** Overlay start and end in seconds: it ends when the band shows the original background again or at a scene cut. */
 static double[] bounds(Cluster c,List<byte[]> cells,List<Double> times){
  Pop first=c.pops.get(0),last=c.pops.get(c.pops.size()-1);
  int pre=Math.max(0,first.index-1);double start=Math.max(0,times.get(pre)+.05);
  for(int k=first.index+1;k<cells.size()&&times.get(k)-first.time<=25;k++){
   byte[] cur=cells.get(k);
   if(global(cur,cells.get(k-1))>.6)return new double[]{start,times.get(k-1)+.1};
   if(k>last.index&&changed(cur,cells.get(pre),c)<.15)return new double[]{start,times.get(k-1)+.1};
  }
  int end=cells.size()-1;
  return new double[]{start,Math.min(times.get(end),Math.max(last.time+1.5,first.time+3))};
 }

 static SkipPolicy.Segment[] scan(Context context,File video,long duration,boolean automatic,LocalVisual.Control control,LocalVisual.Stats stats)throws Exception{
  long began=SystemClock.elapsedRealtime();
  MediaExtractor extractor=new MediaExtractor();MediaCodec decoder=null;TessBaseAPI[] tess={null};boolean running=false;int[] ocrRuns={0};
  List<byte[]> cells=new ArrayList<>();List<Double> times=new ArrayList<>();List<Cluster> open=new ArrayList<>();
  ArrayList<SkipPolicy.Segment> found=new ArrayList<>();Map<Integer,List<Cluster>> pendingShots=new HashMap<>();Rows rows=new Rows();
  // Four full frames: a banner that hangs the whole time never pops up and is read there.
  final boolean covers=Cover.enabled();final Bitmap[] whole=new Bitmap[4];final int[] wholeAt={-1,-1,-1,-1};List<Cover.Area> boxes=new ArrayList<>();
  try{
   extractor.setDataSource(video.getAbsolutePath());MediaFormat format=null;
   for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("video/")){format=f;extractor.selectTrack(i);break;}}
   if(format==null)throw new IOException("Local video track unavailable");
   String mimeType=format.getString(MediaFormat.KEY_MIME);boolean hevc="video/hevc".equals(mimeType);boolean avc="video/avc".equals(mimeType);if(!hevc&&!avc)hevc=false;final boolean skipNonRef=hevc||avc;
   format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
   decoder=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));decoder.configure(format,null,null,0);decoder.start();running=true;
   android.util.Log.i("AISkipLocal","Overlay decoder "+decoder.getName()+" "+format.getInteger(MediaFormat.KEY_WIDTH)+"x"+format.getInteger(MediaFormat.KEY_HEIGHT));
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean inputEnd=false,outputEnd=false;double next=0,inputNext=0;long deadline=began+Math.max(90000,duration*3);
   while(!outputEnd){
    if(!control.active())throw new LocalVisual.Cancelled();
    if(SystemClock.elapsedRealtime()>deadline)throw new IOException("Local decode deadline");
    if(!inputEnd){int input=decoder.dequeueInputBuffer(2000);if(input>=0){ByteBuffer buffer=decoder.getInputBuffer(input);buffer.clear();int size=extractor.readSampleData(buffer,0);
       // Non-reference frames are never needed by other frames: skipping them roughly halves decoder work.
       // The input side keeps its own sampling grid (output lags behind by the decoder latency): a droppable frame is
       // skipped unless it is the first one at or after the next sampling point.
       while(size>0&&!sampleEnded(extractor)&&skipNonRef&&extractor.getSampleTime()/1000000.0+.001<inputNext&&droppable(buffer,size,hevc)){stats.dropped++;extractor.advance();buffer.clear();size=extractor.readSampleData(buffer,0);}
       if(size>0&&!sampleEnded(extractor)){double ts=extractor.getSampleTime()/1000000.0;while(inputNext<=ts+.001)inputNext+=STEP;}
       if(size<0){decoder.queueInputBuffer(input,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{decoder.queueInputBuffer(input,0,size,extractor.getSampleTime(),0);extractor.advance();}}}
    int output=decoder.dequeueOutputBuffer(info,2000);
    if(output<0)continue;
    try{
     double seconds=info.presentationTimeUs/1000000.0;
     if(info.size>0&&seconds+.001>=next){
      Image image=decoder.getOutputImage(output);
      if(image!=null)try{
       long d0=SystemClock.elapsedRealtime();rows.bind(image);byte[] grid=rows.grid();int index=cells.size();cells.add(grid);times.add(seconds);stats.frames++;
       if(covers&&rows.h>=rows.w)for(int i=0;i<4;i++)if(whole[i]==null&&seconds*1000>=duration*(i+1)*.2){whole[i]=rows.full();wholeAt[i]=index;break;}
       List<Cluster> wanted=pendingShots.remove(index);if(wanted!=null)for(Cluster c:wanted)if(open.contains(c)&&!gone(c,cells,index))c.shot(rows.band(c),seconds);
       if(index>0){Pop p=pop(index,seconds,cells.get(index-1),grid);if(p!=null){Cluster target=null;for(Cluster c:open)if(c.touches(p)&&seconds-c.last()<=3){target=c;break;}
         if(target==null){target=new Cluster();open.add(target);target.add(p);for(int delay:SHOT_DELAYS)schedule(pendingShots,index+delay,target);}
         else{target.add(p);schedule(pendingShots,index+2,target);}}}
       stats.decodeMs+=SystemClock.elapsedRealtime()-d0;
      }finally{image.close();}
      while(next<=seconds)next+=STEP;
     }
     if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)outputEnd=true;
    }finally{decoder.releaseOutputBuffer(output,false);}
    double now=times.isEmpty()?0:times.get(times.size()-1);
    for(Iterator<Cluster> it=open.iterator();it.hasNext();){Cluster c=it.next();if(outputEnd||now-c.last()>8&&now-c.first()>10||now-c.first()>26){it.remove();try{judge(context,c,cells,times,duration,automatic,found,control,tess,stats,ocrRuns,boxes);}finally{c.recycle();}}}
   }
   for(Cluster c:open)try{judge(context,c,cells,times,duration,automatic,found,control,tess,stats,ocrRuns,boxes);}finally{c.recycle();}
   open.clear();
   android.util.Log.i("AISkipLocal","Overlay scan frames="+stats.frames+" ocr="+stats.ocrMatches+"/"+ocrRuns[0]+" ms="+(SystemClock.elapsedRealtime()-began)+" dropped="+stats.dropped+" gridMs="+stats.decodeMs+" ocrMs="+stats.ocrMs+" found="+found.size());
   Collections.sort(found,(a,b)->Long.compare(a.start,b.start));
   SkipPolicy.Segment[] marks=found.toArray(new SkipPolicy.Segment[0]);
   if(covers)cover(context,whole,wholeAt,cells,times,duration,marks,boxes,rows.h>=rows.w,control,tess,stats);
   return SkipPolicy.standing(marks,duration);
  }finally{
   for(Bitmap b:whole)if(b!=null)b.recycle();
   for(Cluster c:open)c.recycle();
   if(decoder!=null){try{if(running)decoder.stop();}catch(Exception ignored){}decoder.release();}
   extractor.release();if(tess[0]!=null)tess[0].recycle();
  }
 }
 /** Banners that stay for most of the clip: the ones that popped up several times, and the one that never left. */
 private static void cover(Context context,Bitmap[] whole,int[] at,List<byte[]> cells,List<Double> times,long duration,SkipPolicy.Segment[] marks,List<Cover.Area> boxes,boolean portrait,LocalVisual.Control control,TessBaseAPI[] tess,LocalVisual.Stats stats)throws Exception{
  long began=SystemClock.elapsedRealtime(),total=0;List<Cover.Area> out=new ArrayList<>();
  for(SkipPolicy.Segment s:marks)total+=s.end-s.start;
  if(portrait&&SkipPolicy.standing(marks.length,total,duration))for(Cover.Area a:boxes)if(a.valid())out.add(a);
  int still=Cover.count(Cover.still(cells));
  boolean four=true;for(Bitmap b:whole)if(b==null)four=false;
  Cover.Area strip=null;
  if(four){
   // A sponsor strip changes its picture all the time, but its edge stays in place.
   boolean[] edges=Cover.edges(whole);
   for(int side=0;side<2&&strip==null;side++){
    float deep=Cover.deepest(edges,side==1);if(deep==0)continue;if(tess[0]==null)tess[0]=LocalVisual.ocr(context);List<Cover.Line> text=new ArrayList<>();
    for(Bitmap b:whole){if(!control.active())throw new LocalVisual.Cancelled();int h=Math.round(b.getHeight()*deep),y=side==1?b.getHeight()-h:0;Bitmap part=Bitmap.createBitmap(b,0,y,b.getWidth(),h);
     try{for(Cover.Line l:Cover.letters(tess[0],part,35))text.add(new Cover.Line(l.text,l.l,(y+l.t*h)/b.getHeight(),l.r,(y+l.b*h)/b.getHeight(),l.sure));}finally{if(part!=b)part.recycle();}}
    strip=Cover.strip(text,edges,side==1,duration);
    if(Bridge.prefs!=null&&Bridge.prefs.getBoolean("debug_feed",false))android.util.Log.i("AISkipLocal","Strip "+side+" deep="+deep+" text="+Cover.join(text).replace('\n',' '));
   }
   if(strip!=null){out.clear();out.add(strip);}
  }
  if(strip==null&&four&&still>=6){
   if(tess[0]==null)tess[0]=LocalVisual.ocr(context);
   List<Cover.Line> first=Cover.read(tess[0],whole[1],35,false);if(!control.active())throw new LocalVisual.Cancelled();
   if(LocalEvidence.overlayOffer(Cover.join(first))){
    List<Cover.Line> second=Cover.read(tess[0],whole[3],35,false);if(!control.active())throw new LocalVisual.Cancelled();
    Cover.Area a=Cover.standing(first,second,cells,times,at[1],at[3],duration);
    if(a!=null){out.clear();out.add(a);}
   }
  }
  stats.ocrMs+=SystemClock.elapsedRealtime()-began;
  android.util.Log.i("AISkipLocal","Cover still="+still+" areas="+out.size()+" ms="+(SystemClock.elapsedRealtime()-began));
  if(!out.isEmpty())control.covers(out.toArray(new Cover.Area[0]));
 }
 /** One frame of a video file or address, the last one shown by the given time. Null if it cannot be decoded in 12 s. */
 static Bitmap frame(String source,long position)throws Exception{
  MediaExtractor extractor=new MediaExtractor();MediaCodec decoder=null;boolean running=false;long until=SystemClock.elapsedRealtime()+12000,at=position*1000;
  try{
   extractor.setDataSource(source);MediaFormat format=null;
   for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("video/")){format=f;extractor.selectTrack(i);break;}}
   if(format==null)return null;extractor.seekTo(at,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
   format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
   decoder=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));decoder.configure(format,null,null,0);decoder.start();running=true;
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean inputEnd=false;
   while(SystemClock.elapsedRealtime()<until){
    if(!inputEnd){int input=decoder.dequeueInputBuffer(2000);if(input>=0){int size=extractor.readSampleData(decoder.getInputBuffer(input),0);if(size<0){decoder.queueInputBuffer(input,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{decoder.queueInputBuffer(input,0,size,extractor.getSampleTime(),0);extractor.advance();}}}
    int output=decoder.dequeueOutputBuffer(info,2000);if(output<0)continue;
    try{boolean end=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
     if(info.size>0&&info.presentationTimeUs+40000>=at){Image image=decoder.getOutputImage(output);if(image==null)return null;try{Rows rows=new Rows();rows.bind(image);Cluster all=new Cluster();all.x0=0;all.y0=0;all.x1=GX-1;all.y1=GY-1;return rows.band(all);}finally{image.close();}}
     if(end)return null;
    }finally{decoder.releaseOutputBuffer(output,false);}
   }
   return null;
  }finally{if(decoder!=null){try{if(running)decoder.stop();}catch(Exception ignored){}decoder.release();}extractor.release();}
 }
 static boolean sampleEnded(MediaExtractor e){return e.getSampleTime()<0;}
 /** True when the sample's first picture NAL is a non-reference frame. MediaExtractor normally hands out Annex-B
  *  samples (start codes); length-prefixed (AVCC/HVCC) samples are handled too. */
 static boolean droppable(ByteBuffer b,int size,boolean hevc){
  int p=b.position(),end=p+size;
  if(size>4&&b.get(p)==0&&b.get(p+1)==0&&(b.get(p+2)==1||b.get(p+2)==0&&b.get(p+3)==1)){
   for(int i=p;i+3<end;i++){
    if(b.get(i)!=0||b.get(i+1)!=0||b.get(i+2)!=1)continue;
    int h=b.get(i+3)&255;i+=3;
    if(hevc){int type=(h>>1)&63;if(type<=31)return type<=14&&(type&1)==0;}
    else{int type=h&31;if(type==1||type==5)return type==1&&((h>>5)&3)==0;}
   }
   return false;
  }
  while(p+5<=end){int len=((b.get(p)&255)<<24)|((b.get(p+1)&255)<<16)|((b.get(p+2)&255)<<8)|(b.get(p+3)&255);if(len<=0||p+4+len>end)return false;int h=b.get(p+4)&255;
   if(hevc){int type=(h>>1)&63;if(type<=31)return type<=14&&(type&1)==0;}
   else{int type=h&31;if(type==1||type==5)return type==1&&((h>>5)&3)==0;}
   p+=4+len;}
  return false;
 }
 /** The cluster's area looks like it did before the first pop again: the overlay has left, a snapshot is useless. */
 static boolean gone(Cluster c,List<byte[]> cells,int index){int pre=Math.max(0,c.pops.get(0).index-1);return index<cells.size()&&index>c.pops.get(0).index+2&&changed(cells.get(index),cells.get(pre),c)<.15;}
 static void schedule(Map<Integer,List<Cluster>> pending,int index,Cluster c){List<Cluster> list=pending.get(index);if(list==null){list=new ArrayList<>(2);pending.put(index,list);}if(!list.contains(c))list.add(c);}

 private static void judge(Context context,Cluster c,List<byte[]> cells,List<Double> times,long duration,boolean automatic,List<SkipPolicy.Segment> found,LocalVisual.Control control,TessBaseAPI[] tess,LocalVisual.Stats stats,int[] ocrRuns,List<Cover.Area> boxes)throws Exception{
  if(!candidate(c)||c.shots.isEmpty())return;
  double[] b=bounds(c,cells,times);long start=Math.round(b[0]*1000),end=Math.min(Math.round(b[1]*1000),duration-120);
  if(end-start<900||end-start>30000)return;
  for(SkipPolicy.Segment s:found)if(start<s.end&&end>s.start)return;
  if(tess[0]==null)tess[0]=LocalVisual.ocr(context);
  StringBuilder all=new StringBuilder();int hits=0;
  // Latest snapshot first: an overlay that animates in is complete on the later ones.
  for(int done=0,i=c.shots.size()-1;i>=0;i--,done++){Bitmap shot=c.shots.get(i);if(!control.active())throw new LocalVisual.Cancelled();long t0=SystemClock.elapsedRealtime();String text;
   try{
    // Sticker lettering is unreadable in the full picture: near-black and near-white lettering is read on its own first, at a fifth of the cost.
    StringBuilder read=new StringBuilder();
    for(int pass=0;pass<3&&!LocalEvidence.overlayOffer(read.toString());pass++){Bitmap image=pass==2?shot:lettering(shot,pass==0);try{tess[0].setImage(image);String part=tess[0].getUTF8Text();if(part!=null)read.append(part).append('\n');}finally{tess[0].clear();if(image!=shot)image.recycle();}if(!control.active())throw new LocalVisual.Cancelled();}
    text=read.toString();
   }finally{stats.ocrMs+=SystemClock.elapsedRealtime()-t0;ocrRuns[0]++;}
   all.append(text).append('\n');if(LocalEvidence.overlayOffer(text))hits++;
   if(hits>0)break;
   // OCR is the slow part on weak phones: past a budget only busy clusters or text that hints at an offer are read on
   String sofar=all.toString();boolean keep=hits>0||hint(sofar)||c.pops.size()>=3;
   if(!keep&&done>=1&&ocrRuns[0]>=OCR_BUDGET/2)break;
   if(!keep&&ocrRuns[0]>=OCR_BUDGET)break;}
  String evidence=all.toString().replaceAll("\\s+"," ").trim();
  boolean match=hits>0||LocalEvidence.overlayOffer(evidence);
  android.util.Log.i("AISkipLocal","Overlay "+String.format(Locale.ROOT,"%.1f-%.1f [%.1f-%.1f] box=%d,%d-%d,%d pops=%d hits=%d text=%s",c.first(),c.last(),b[0],b[1],c.x0,c.y0,c.x1,c.y1,c.pops.size(),hits,evidence.length()>200?evidence.substring(0,200):evidence));
  if(!match)return;
  stats.ocrMatches++;
  SkipPolicy.Segment segment=new SkipPolicy.Segment(start,end,hits>=1?.96:.9,automatic,evidence);
  if(!segment.valid(duration))return;
  boxes.add(new Cover.Area(start,end,c.x0/(float)GX,c.y0/(float)GY,(c.x1+1)/(float)GX,(c.y1+1)/(float)GY,evidence));
  found.add(segment);List<SkipPolicy.Segment> sorted=new ArrayList<>(found);Collections.sort(sorted,(x,y)->Long.compare(x.start,y.start));control.found(SkipPolicy.standing(sorted.toArray(new SkipPolicy.Segment[0]),duration));
 }

 static final int LETTER_WIDTH=540;
 static boolean letter(int rgb,boolean dark){int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;return dark?Math.max(r,Math.max(g,b))<70:Math.min(r,Math.min(g,b))>185;}
 /** Black lettering on white: keeps only near-black (dark) or near-white pixels of the snapshot. */
 static Bitmap lettering(Bitmap shot,boolean dark){
  Bitmap small=Bitmap.createScaledBitmap(shot,LETTER_WIDTH,Math.max(1,shot.getHeight()*LETTER_WIDTH/shot.getWidth()),true);int w=small.getWidth(),h=small.getHeight();int[] px=new int[w*h];small.getPixels(px,0,w,0,0,w,h);if(small!=shot)small.recycle();
  for(int i=0;i<px.length;i++)px[i]=letter(px[i],dark)?0xff000000:0xffffffff;
  return Bitmap.createBitmap(px,w,h,Bitmap.Config.ARGB_8888);
 }
 static final int OCR_BUDGET=45;
 static int letters(String s){int n=0;for(int i=0;i<s.length();i++)if(Character.isLetter(s.charAt(i)))n++;return n;}
 private static final String[] HINTS={"vpn","впн","бот","bot","тг","telegram","телеграм","ozon","wildberr","руб","₽","забер","забр","клик","взял","перех","скач","промо","бонус","@","ggsel","http",".ru",".com","скидк","бесплат","ссылк","подар","деньг",".gg","case","кейс","дроп","улучш"};
 static boolean hint(String s){String low=s.toLowerCase(Locale.ROOT);for(String h:HINTS)if(low.contains(h))return true;return false;}

 static int clamp(double v){return v<0?0:v>255?255:(int)v;}

 /** Row-wise bulk reads of the decoder's YUV planes (per-pixel ByteBuffer access is far too slow on weak phones). */
 static final class Rows {
  int w,h,ys,yp,us,up,vs,vp;ByteBuffer Y,U,V;byte[] ry=new byte[0],ru=new byte[0],rv=new byte[0];int cy=-1,cu=-1;
  void bind(Image image){w=image.getWidth();h=image.getHeight();Image.Plane[] p=image.getPlanes();Y=p[0].getBuffer().duplicate();U=p[1].getBuffer().duplicate();V=p[2].getBuffer().duplicate();ys=p[0].getRowStride();yp=p[0].getPixelStride();us=p[1].getRowStride();up=p[1].getPixelStride();vs=p[2].getRowStride();vp=p[2].getPixelStride();
   if(ry.length<ys)ry=new byte[ys];if(ru.length<us)ru=new byte[us];if(rv.length<vs)rv=new byte[vs];cy=-1;cu=-1;}
  static void row(ByteBuffer b,int offset,byte[] into,int stride){int len=Math.max(0,Math.min(stride,b.limit()-offset));b.position(offset);b.get(into,0,len);}
  void load(int y){if(y!=cy){row(Y,y*ys,ry,ys);cy=y;}int uy=y>>1;if(uy!=cu){row(U,uy*us,ru,us);row(V,uy*vs,rv,vs);cu=uy;}}
  int rgb(int x){int yy=ry[x*yp]&255,u=(ru[(x>>1)*up]&255)-128,v=(rv[(x>>1)*vp]&255)-128;return (clamp(yy+1.402*v)<<16)|(clamp(yy-.344*u-.714*v)<<8)|clamp(yy+1.772*u);}
  /** 18x32 RGB cell means, sampling every 8th pixel. */
  byte[] grid(){
   boolean portrait=h>=w;int gx=portrait?GX:GY,gy=portrait?GY:GX;int[] sr=new int[N],sg=new int[N],sb=new int[N],cnt=new int[N];
   for(int y=0;y<h;y+=8){load(y);int cyy=Math.min(gy-1,y*gy/h);for(int x=0;x<w;x+=8){int cx=Math.min(gx-1,x*gx/w);int c=portrait?cyy*GX+cx:cx*GX+cyy;sr[c]+=ry[x*yp]&255;sg[c]+=ru[(x>>1)*up]&255;sb[c]+=rv[(x>>1)*vp]&255;cnt[c]++;}}
   // means in YUV, converted once per cell
   byte[] out=new byte[N*3];for(int c=0;c<N;c++)if(cnt[c]>0){double yy=sr[c]/(double)cnt[c],u=sg[c]/(double)cnt[c]-128,v=sb[c]/(double)cnt[c]-128;out[c*3]=(byte)clamp(yy+1.402*v);out[c*3+1]=(byte)clamp(yy-.344*u-.714*v);out[c*3+2]=(byte)clamp(yy+1.772*u);}
   return out;
  }
  /** The whole frame, 540 to 720 wide: enough to read a banner. */
  Bitmap full(){Cluster all=new Cluster();all.x0=0;all.y0=0;all.x1=GX-1;all.y1=GY-1;Bitmap b=band(all);if(b.getWidth()<=720)return b;Bitmap s=Bitmap.createScaledBitmap(b,720,b.getHeight()*720/b.getWidth(),true);if(s!=b)b.recycle();return s;}
  /** Full-width band of the cluster at native resolution, upscaled on narrow videos so text is ~30 px tall for OCR. */
  Bitmap band(Cluster c){
   int top=Math.max(0,(c.y0-1)*h/GY),bottom=Math.min(h,(c.y1+2)*h/GY);if(h<w){top=0;bottom=h;}
   double scale=w<900?1.5:1.0;int ow=(int)(w*scale),oh=Math.max(1,(int)((bottom-top)*scale));int[] px=new int[ow*oh];int[] xs=new int[ow];for(int ox=0;ox<ow;ox++)xs[ox]=Math.min(w-1,(int)(ox/scale));
   int[] line=new int[ow];int last=-1;
   for(int oy=0;oy<oh;oy++){int y=Math.min(h-1,top+(int)(oy/scale));if(y!=last){load(y);for(int ox=0;ox<ow;ox++)line[ox]=0xff000000|rgb(xs[ox]);last=y;}System.arraycopy(line,0,px,oy*ow,ow);}
   cy=-1;cu=-1;
   return Bitmap.createBitmap(px,ow,oh,Bitmap.Config.ARGB_8888);
  }
 }
}

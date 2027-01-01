package dev.aiskip;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.*;
import com.googlecode.tesseract.android.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/**
 * A banner that hangs over the clip for most of it cannot be skipped without losing the clip, so it is covered instead:
 * a blurred patch is drawn over the player, under TikTok's own buttons. Found on the phone by OverlayScan.
 */
final class Cover {
 private Cover(){}
 static final String KEY="cover_banners";
 static final float TALLEST=.45f;
 /** Place in the frame (0..1) and time in milliseconds. */
 static final class Area{final long start,end;final float l,t,r,b;final String evidence;
  Area(long start,long end,float l,float t,float r,float b,String evidence){this.start=start;this.end=end;this.l=Math.max(0,l);this.t=Math.max(0,t);this.r=Math.min(1,r);this.b=Math.min(1,b);this.evidence=evidence==null?"":evidence;}
  boolean valid(){return end>start&&r-l>.05f&&b-t>.01f&&b-t<=TALLEST;}}
 static final class Line{final String text;final float l,t,r,b,sure;Line(String text,float l,float t,float r,float b,float sure){this.text=text;this.l=l;this.t=t;this.r=r;this.b=b;this.sure=sure;}}
 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(KEY,true);}

 // ---- pure logic, checked on desktop
 private static String compact(String s){return s.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[^\\p{L}\\p{N}]","");}
 /** The same line read twice: OCR errors change a few letters between frames. */
 static boolean similar(String a,String b){
  a=compact(a);b=compact(b);if(a.length()<3||b.length()<3)return a.length()>=2&&a.equals(b);
  Map<String,Integer> grams=new HashMap<>();for(int i=0;i+2<=a.length();i++)grams.merge(a.substring(i,i+2),1,Integer::sum);
  int same=0;for(int i=0;i+2<=b.length();i++){String g=b.substring(i,i+2);Integer n=grams.get(g);if(n!=null&&n>0){same++;grams.put(g,n-1);}}
  return 2.0*same/(a.length()+b.length()-2)>=.5;
 }
 /** Lines that stand in the same place in both frames. */
 static List<Line> persistent(List<Line> first,List<Line> second){
  List<Line> out=new ArrayList<>();
  for(Line a:first)for(Line b:second)if(Math.abs((a.t+a.b)/2-(b.t+b.b)/2)<.025f&&Math.min(a.r,b.r)>Math.max(a.l,b.l)&&similar(a.text,b.text)){out.add(new Line(a.text+" "+b.text,Math.min(a.l,b.l),Math.min(a.t,b.t),Math.max(a.r,b.r),Math.max(a.b,b.b),Math.max(a.sure,b.sure)));break;}
  return out;
 }
 /** Neighbouring lines form one block; only a block that reads as an offer is an ad. The clip's own title stays visible. */
 static Line offer(List<Line> lines){
  List<Line> sorted=new ArrayList<>(lines);Collections.sort(sorted,(a,b)->Float.compare(a.t,b.t));
  List<Line> blocks=new ArrayList<>();
  for(Line x:sorted){Line last=blocks.isEmpty()?null:blocks.get(blocks.size()-1);
   if(last!=null&&x.t-last.b<=Math.max(.02f,(x.b-x.t)*1.3f))blocks.set(blocks.size()-1,new Line(last.text+"\n"+x.text,Math.min(last.l,x.l),last.t,Math.max(last.r,x.r),Math.max(last.b,x.b),Math.max(last.sure,x.sure)));else blocks.add(x);}
  for(Line b:blocks)if(LocalEvidence.overlayOffer(b.text))return b;
  return null;
 }
 /** Grid cells that look the same in nearly every sample: a banner over a moving clip. */
 static boolean[] still(List<byte[]> cells){
  boolean[] out=new boolean[OverlayScan.N];int n=cells.size();if(n<6)return out;byte[] ref=cells.get(n/2);
  for(int c=0;c<out.length;c++){int same=0;for(byte[] k:cells)if(OverlayScan.diff(k,ref,c)<=40)same++;out[c]=same>=n*.85;}
  return out;
 }
 static int count(boolean[] cells){int n=0;for(boolean b:cells)if(b)n++;return n;}
 /** The banner's picture is larger than its text: takes in still rows and columns next to it. In a still clip that says nothing. */
 static float[] grow(Line text,boolean[] still){
  int gx=OverlayScan.GX,gy=OverlayScan.GY;int x0=clamp((int)(text.l*gx),gx),x1=clamp((int)(text.r*gx),gx),y0=clamp((int)(text.t*gy),gy),y1=clamp((int)(text.b*gy),gy);
  float l=text.l-.02f,r=text.r+.02f,t=text.t-.012f,b=text.b+.012f;
  if(count(still)<=still.length/2){
   for(int i=0;i<5&&y0>0&&row(still,y0-1,x0,x1);i++){y0--;t=Math.min(t,y0/(float)gy);}
   for(int i=0;i<5&&y1<gy-1&&row(still,y1+1,x0,x1);i++){y1++;b=Math.max(b,(y1+1)/(float)gy);}
   for(int i=0;i<6&&x0>0&&column(still,x0-1,y0,y1);i++){x0--;l=Math.min(l,x0/(float)gx);}
   for(int i=0;i<6&&x1<gx-1&&column(still,x1+1,y0,y1);i++){x1++;r=Math.max(r,(x1+1)/(float)gx);}
  }
  return new float[]{Math.max(0,l),Math.max(0,t),Math.min(1,r),Math.min(1,b)};
 }
 private static int clamp(int v,int n){return Math.max(0,Math.min(n-1,v));}
 private static boolean row(boolean[] s,int y,int a,int b){int n=0;for(int x=a;x<=b;x++)if(s[y*OverlayScan.GX+x])n++;return n>=(b-a+1)*.8;}
 private static boolean column(boolean[] s,int x,int a,int b){int n=0;for(int y=a;y<=b;y++)if(s[y*OverlayScan.GX+x])n++;return n>=(b-a+1)*.8;}
 /** When the area looks as it does in the sample `at`, in seconds. Short flickers are bridged. */
 static double[] extent(float[] box,List<byte[]> cells,List<Double> times,int at){
  int gx=OverlayScan.GX,gy=OverlayScan.GY,x0=clamp((int)(box[0]*gx+.5f),gx),x1=clamp((int)(box[2]*gx-.5f),gx),y0=clamp((int)(box[1]*gy+.5f),gy),y1=clamp((int)(box[3]*gy-.5f),gy);
  if(x1<x0)x1=x0;if(y1<y0)y1=y0;byte[] ref=cells.get(at);int first=at,last=at;
  for(int k=at;k>=0&&times.get(first)-times.get(k)<=2;k--)if(same(cells.get(k),ref,x0,y0,x1,y1))first=k;
  for(int k=at;k<cells.size()&&times.get(k)-times.get(last)<=2;k++)if(same(cells.get(k),ref,x0,y0,x1,y1))last=k;
  return new double[]{times.get(first),times.get(last)};
 }
 private static boolean same(byte[] a,byte[] b,int x0,int y0,int x1,int y1){int n=0,all=0;for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){all++;if(OverlayScan.diff(a,b,y*OverlayScan.GX+x)<=OverlayScan.CELL_DIFF)n++;}return n>=all*.6;}
 /** Blocks from two frames turned into the place and time to cover, or null. */
 static Area standing(List<Line> first,List<Line> second,List<byte[]> cells,List<Double> times,int a,int b,long duration){
  Line text=offer(persistent(first,second));if(text==null)return null;
  float[] box=grow(text,still(cells));if(box[3]-box[1]>TALLEST)box=new float[]{text.l-.02f,text.t-.012f,text.r+.02f,text.b+.012f};
  double[] when=extent(box,cells,times,a);long start=Math.round(when[0]*1000),end=Math.round(when[1]*1000);
  // Letters without a plate over a moving picture: the grid cannot follow them, but they were read twice.
  if(when[1]<times.get(b)){start=0;end=duration;}
  if(start<700)start=0;if(end>duration-900)end=duration;
  if((end-start)*10<duration*6)return null;
  Area out=new Area(start,end,box[0],box[1],box[2],box[3],text.text);return out.valid()?out:null;
 }
 // A strip along the top or bottom with changing ads: only its edge stands still.
 static final int EW=180,EH=320;private static final float NEAR=.28f;
 /** One of these names is enough; of the words a game server's strip is made of, two different ones. */
 private static final java.util.regex.Pattern STRIP=java.util.regex.Pattern.compile("амазинг.{0,8}онла[ий]н|amazing.{0,8}online|radmir|радмир|majestic|маджестик|arizonar|аризонар|blackrussia|блекраша|блэкраша|промокод");
 private static final java.util.regex.Pattern WORDS=java.util.regex.Pattern.compile("амазинг|онла[ий]нигр|взрослыеигрок|голосово[ий]чат|выборрол|ролевая|прямовигр|родныедвор|бесплатная|скача[ий]");
 static boolean sponsor(String text){
  String s=compact(text);if(LocalEvidence.overlayOffer(text)||STRIP.matcher(s).find())return true;
  Set<String> words=new HashSet<>();java.util.regex.Matcher m=WORDS.matcher(s);while(m.find())words.add(m.group());return words.size()>=2;
 }
 private static boolean word(String line){String s=compact(line);return LocalEvidence.overlayOffer(line)||STRIP.matcher(s).find()||WORDS.matcher(s).find();}
 /** Light and dark lettering only. */
 static List<Line> letters(TessBaseAPI tess,Bitmap part,float least){List<Line> out=new ArrayList<>();for(int pass=0;pass<2;pass++){Bitmap image=OverlayScan.lettering(part,pass==1);try{out.addAll(lines(tess,image,least));}finally{image.recycle();}}return best(out);}
 static boolean[] edges(Bitmap[] shots){int[][] px=new int[shots.length][];for(int i=0;i<shots.length;i++){Bitmap s=Bitmap.createScaledBitmap(shots[i],EW,EH,true);px[i]=new int[EW*EH];s.getPixels(px[i],0,EW,0,0,EW,EH);if(s!=shots[i])s.recycle();}return edges(px);}
 /** Rows where the picture breaks across most of the width, at the same height in all frames but one. */
 static boolean[] edges(int[][] frames){
  boolean[] out=new boolean[EH];boolean[][] hit=new boolean[frames.length][EH];
  for(int f=0;f<frames.length;f++)for(int y=1;y<EH-1;y++){int n=0;for(int x=0;x<EW;x++){int a=frames[f][(y-1)*EW+x],b=frames[f][(y+1)*EW+x];if(Math.max(Math.abs((a>>16&255)-(b>>16&255)),Math.max(Math.abs((a>>8&255)-(b>>8&255)),Math.abs((a&255)-(b&255))))>18)n++;}hit[f][y]=n>=EW*.55;}
  for(int y=1;y<EH-1;y++){int n=0;for(boolean[] h:hit)if(h[y]||h[y-1]||h[y+1])n++;out[y]=n>=frames.length-1;}
  return out;
 }
 /** Height of the deepest possible strip on this side, 0 if there is none. */
 static float deepest(boolean[] edges,boolean bottom){for(int d=(int)(EH*NEAR);d>=EH*.05f;d--)if(edges[bottom?EH-1-d:d])return (d+1)/(float)EH;return 0;}
 /** The smallest strip that holds the ad's words. */
 static Area strip(List<Line> text,boolean[] edges,boolean bottom,long duration){
  String all=join(text);if(!sponsor(all))return null;
  float reach=0;for(Line l:text)if(word(l.text))reach=Math.max(reach,bottom?1-l.t:l.b);
  if(reach==0){List<Float> deep=new ArrayList<>();for(Line l:text)deep.add(bottom?1-l.t:l.b);Collections.sort(deep);reach=deep.get(deep.size()*3/4);}
  for(int d=Math.max((int)(EH*.05f),(int)(reach*EH));d<=EH*NEAR;d++)if(edges[bottom?EH-1-d:d]){float h=(d+1)/(float)EH+.008f;return new Area(0,duration,0,bottom?1-h:0,1,bottom?1:h,all);}
  return null;
 }
 /** Lines read in several passes over one picture: the surest reading of each place wins. */
 static List<Line> best(List<Line> all){
  List<Line> sorted=new ArrayList<>(all),out=new ArrayList<>();Collections.sort(sorted,(a,b)->Float.compare(b.sure,a.sure));
  for(Line x:sorted){boolean taken=false;for(Line y:out){float h=Math.min(x.b,y.b)-Math.max(x.t,y.t);if(h>Math.min(x.b-x.t,y.b-y.t)*.4f&&Math.min(x.r,y.r)>Math.max(x.l,y.l)){taken=true;break;}}if(!taken)out.add(x);}
  Collections.sort(out,(a,b)->Float.compare(a.t,b.t));return out;
 }

 // ---- OCR
 static List<Line> lines(TessBaseAPI tess,Bitmap image,float least){
  List<Line> out=new ArrayList<>();tess.setImage(image);tess.getUTF8Text();ResultIterator it=tess.getResultIterator();if(it==null)return out;
  int level=TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE;float w=image.getWidth(),h=image.getHeight();
  try{it.begin();do{String s=it.getUTF8Text(level);if(s==null||s.trim().isEmpty())continue;float sure=it.confidence(level);if(sure<least)continue;Rect r=it.getBoundingRect(level);out.add(new Line(s.trim(),r.left/w,r.top/h,r.right/w,r.bottom/h,sure));}while(it.next(level));}
  finally{it.delete();tess.clear();}
  return out;
 }
 /** Light and dark lettering on their own first: that is how stickers are read, at a fifth of the cost. The full picture
  *  is read for the text window (`all`) or when the letters already hint at an offer. */
 static List<Line> read(TessBaseAPI tess,Bitmap shot,float least,boolean all){
  List<Line> out=new ArrayList<>();
  for(int pass=0;pass<3;pass++){
   if(!all&&(LocalEvidence.overlayOffer(join(out))||pass==2&&!OverlayScan.hint(join(out))))break;
   Bitmap image=pass==2?shot:OverlayScan.lettering(shot,pass==1);try{out.addAll(lines(tess,image,least));}finally{if(image!=shot)image.recycle();}}
  return best(out);
 }
 static String join(List<Line> lines){StringBuilder b=new StringBuilder();for(Line l:lines)b.append(l.text).append('\n');return b.toString().trim();}

 // ---- what was found, by video
 private static final Map<String,Area[]> found=Collections.synchronizedMap(new LinkedHashMap<String,Area[]>(32,.75f,true){protected boolean removeEldestEntry(Map.Entry<String,Area[]> e){return size()>60;}});
 private static final Set<String> revealed=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>()),told=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
 private static final ThreadPoolExecutor disk=new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,new LinkedBlockingQueue<>(16),r->{Thread t=new Thread(r,"FraxTok-cover");t.setDaemon(true);return t;},new ThreadPoolExecutor.DiscardOldestPolicy());
 static{disk.allowCoreThreadTimeOut(true);}
 private static File file(String id)throws Exception{return Engine.cache(id,"cover-v1",false);}
 static void put(String id,Area[] areas){
  if(areas==null||areas.length==0)return;found.put(id,areas);
  disk.execute(()->{try{JSONArray a=new JSONArray();for(Area x:areas)a.put(new JSONObject().put("start",x.start).put("end",x.end).put("l",x.l).put("t",x.t).put("r",x.r).put("b",x.b).put("text",AdCategory.brief(x.evidence,600)));Engine.write(file(id),a.toString());}catch(Throwable t){android.util.Log.w("AISkip","Cover save: "+t.getClass().getSimpleName());}});
 }
 private static void load(String id){
  if(found.containsKey(id))return;
  disk.execute(()->{try{File f=file(id);if(!f.isFile())return;JSONArray a=new JSONArray(Engine.read(new FileInputStream(f),64*1024));List<Area> out=new ArrayList<>();
   for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);Area x=new Area(o.getLong("start"),o.getLong("end"),(float)o.getDouble("l"),(float)o.getDouble("t"),(float)o.getDouble("r"),(float)o.getDouble("b"),o.optString("text"));if(x.valid())out.add(x);}
   if(!out.isEmpty()&&!found.containsKey(id))found.put(id,out.toArray(new Area[0]));}catch(Throwable t){android.util.Log.w("AISkip","Cover load: "+t.getClass().getSimpleName());}});
 }
 private static Area at(String id,long position){
  Area[] all=found.get(id);if(all==null||!enabled())return null;int off=AdCategory.off();
  for(Area x:all)if(position>=x.start&&position<x.end&&(off==0||!AdCategory.of(x.evidence).off(off)))return x;return null;
 }
 static boolean covers(String id,long position){return !revealed.contains(id)&&at(id,position)!=null;}
 static boolean hidden(String id,long position){return revealed.contains(id)&&at(id,position)!=null;}
 static void reveal(String id,boolean show){if(show)revealed.add(id);else revealed.remove(id);if(show)Bridge.MAIN.post(Cover::hide);}

 // ---- drawing, main thread only except the two checks in tick()
 private static volatile Area shown;private static Patch patch;private static ViewGroup host;private static long placed;
 static void focus(String id){shown=null;Bridge.MAIN.post(Cover::hide);load(id);}
 static void tick(String id,long position){
  Area want=revealed.contains(id)?null:at(id,position);long now=SystemClock.elapsedRealtime();
  if(want==shown&&(want==null||now-placed<1000))return;shown=want;placed=now;
  Bridge.MAIN.post(()->{if(want==null)hide();else if(id.equals(Bridge.currentId))show(id,want);});
 }
 private static void hide(){if(host!=null&&patch!=null)host.getOverlay().remove(patch);host=null;patch=null;}
 private static void show(String id,Area area){
  try{
   Activity a=Bridge.recoverActivity();View video=Screen.video(a);if(video==null||!(video.getParent() instanceof ViewGroup)){hide();shown=null;return;}
   ViewGroup parent=(ViewGroup)video.getParent();Rect at=place(video,area);
   if(host==parent&&patch!=null&&patch.area==area){if(!patch.getBounds().equals(at)){patch.setBounds(at);parent.invalidate();}return;}
   hide();Patch p=new Patch(a,area);p.setBounds(at);host=parent;patch=p;parent.getOverlay().add(p);
   android.util.Log.i("AISkip","Banner covered "+id+" "+at.toShortString());
   blur(p,video,parent,4);
   if(told.add(id))Bridge.MAIN.postDelayed(()->{if(id.equals(Bridge.currentId)&&patch==p)Bridge.showChip("cover:"+id,I18n.t("Рекламный баннер закрыт · Показать","Ad banner covered · Show"),()->reveal(id,true),4000);},350);
  }catch(Throwable t){android.util.Log.w("AISkip","Cover: "+t.getClass().getSimpleName());}
 }
 /** The player may not have drawn its first frame yet: then the picture is asked for again. */
 private static void blur(Patch p,View video,ViewGroup parent,int tries){
  if(patch!=p)return;
  Screen.shot(video,240,b->{if(patch!=p)return;if(b!=null){p.picture(Bitmap.createScaledBitmap(b,SMALL,Math.max(1,b.getHeight()*SMALL/b.getWidth()),true));parent.invalidate();}else if(tries>1)Bridge.MAIN.postDelayed(()->blur(p,video,parent,tries-1),400);else android.util.Log.w("AISkip","Cover picture not taken");});
 }
 private static Rect place(View video,Area area){
  RectF r=new RectF(area.l*video.getWidth(),area.t*video.getHeight(),area.r*video.getWidth(),area.b*video.getHeight());
  if(video instanceof TextureView){Matrix m=((TextureView)video).getTransform(null);if(m!=null)m.mapRect(r);}
  r.offset(video.getX(),video.getY());Rect out=new Rect();r.roundOut(out);return out;
 }
 private static final int SMALL=40;
 static final class Patch extends Drawable{
  final Area area;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);private final Path clip=new Path();private final float radius,size;private Bitmap blur;
  Patch(Activity a,Area area){this.area=area;radius=area.l<=0&&area.r>=1?0:Bridge.dp(a,12);size=Bridge.dp(a,12);}
  /** A tiny picture of the frame, smoothed and stretched back: the banner stays a soft colour spot. */
  void picture(Bitmap b){
   int w=b.getWidth(),h=b.getHeight();int[] px=new int[w*h];b.getPixels(px,0,w,0,0,w,h);for(int i=0;i<3;i++)px=smooth(px,w,h);
   int x=clamp((int)(area.l*w),w),y=clamp((int)(area.t*h),h),x1=clamp((int)Math.ceil(area.r*w)-1,w),y1=clamp((int)Math.ceil(area.b*h)-1,h);
   Bitmap full=Bitmap.createBitmap(px,w,h,Bitmap.Config.ARGB_8888);blur=Bitmap.createBitmap(full,x,y,Math.max(1,x1-x+1),Math.max(1,y1-y+1));invalidateSelf();
  }
  @Override public void draw(Canvas c){
   Rect r=getBounds();if(r.isEmpty())return;int save=c.save();clip.reset();clip.addRoundRect(new RectF(r),radius,radius,Path.Direction.CW);c.clipPath(clip);
   if(blur!=null){paint.setColor(0xFFFFFFFF);c.drawBitmap(blur,null,r,paint);c.drawColor(0x59000000);}else c.drawColor(0xFF1B1F1D);
   if(r.height()>size*2&&area.t>.12f&&area.b<.8f){paint.setColor(0xB3FFFFFF);paint.setTextSize(size);paint.setTextAlign(Paint.Align.CENTER);c.drawText(I18n.t("Реклама","Ad"),r.exactCenterX(),r.exactCenterY()+size*.35f,paint);}
   c.restoreToCount(save);
  }
  @Override public void setAlpha(int alpha){}
  @Override public void setColorFilter(ColorFilter f){}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
 static int[] smooth(int[] px,int w,int h){
  int[] out=new int[px.length];
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){int r=0,g=0,b=0,n=0;for(int j=Math.max(0,y-2);j<=Math.min(h-1,y+2);j++)for(int i=Math.max(0,x-2);i<=Math.min(w-1,x+2);i++){int c=px[j*w+i];r+=c>>16&255;g+=c>>8&255;b+=c&255;n++;}out[y*w+x]=0xff000000|r/n<<16|g/n<<8|b/n;}
  return out;
 }
}

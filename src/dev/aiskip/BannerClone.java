package dev.aiskip;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.os.SystemClock;
import java.io.File;
import java.util.*;
import org.json.*;

/** Fast perceptual repeat detector: clones confirmed popup banners across long videos without extra API calls. */
final class BannerClone {
 private static final int GRID=12;
 static boolean validBox(JSONObject box){
  if(box==null)return false;
  double l=box.optDouble("left",-1),t=box.optDouble("top",-1),r=box.optDouble("right",-1),b=box.optDouble("bottom",-1);
  if(r>1&&r<=1000&&b>1&&b<=1000){l/=1000;r/=1000;t/=1000;b/=1000;}
  if(!Double.isFinite(l)||!Double.isFinite(t)||!Double.isFinite(r)||!Double.isFinite(b))return false;
  double w=r-l,h=b-t;
  return l>=0&&t>=0&&r<=1&&b<=1&&w>=.22&&h>=.07&&w*h<=.72;
 }
 static double[] normBox(JSONObject box){
  double l=box.optDouble("left",0),t=box.optDouble("top",0),r=box.optDouble("right",0),b=box.optDouble("bottom",0);
  if(r>1&&r<=1000&&b>1&&b<=1000){l/=1000;r/=1000;t/=1000;b/=1000;}
  return new double[]{Math.max(0,l),Math.max(0,t),Math.min(1,r),Math.min(1,b)};
 }
 static int[] signature(Bitmap frame,double[] box){
  if(frame==null)return null;
  int w=frame.getWidth(),h=frame.getHeight();
  int x0=Math.max(0,(int)(box[0]*w)),y0=Math.max(0,(int)(box[1]*h));
  int x1=Math.min(w,(int)(box[2]*w)),y1=Math.min(h,(int)(box[3]*h));
  if(x1-x0<8||y1-y0<8)return null;
  int[] sig=new int[GRID*GRID*3];
  int idx=0;
  for(int gy=0;gy<GRID;gy++){
   int py=y0+(y1-y0)*(gy*2+1)/(GRID*2);
   for(int gx=0;gx<GRID;gx++){
    int px=x0+(x1-x0)*(gx*2+1)/(GRID*2);
    int c=frame.getPixel(px,py);
    sig[idx++]=(c>>16)&255;
    sig[idx++]=(c>>8)&255;
    sig[idx++]=c&255;
   }
  }
  return sig;
 }
 static double mad(int[] a,int[] b){
  if(a==null||b==null||a.length!=b.length)return 255;
  long sum=0;
  for(int i=0;i<a.length;i++)sum+=Math.abs(a[i]-b[i]);
  return sum/(double)a.length;
 }
 private static int[] sampleAt(MediaMetadataRetriever r,double sec,double[] box){
  Bitmap b=null;
  try{
   b=r.getScaledFrameAtTime((long)(sec*1000000),MediaMetadataRetriever.OPTION_CLOSEST,160,284);
   return signature(b,box);
  }catch(Throwable ignored){return null;}finally{if(b!=null)b.recycle();}
 }
 static List<JSONObject> findRepeats(File media,double duration,JSONArray seedSegments,JSONArray existing){
  List<JSONObject> out=new ArrayList<>();
  if(media==null||!media.isFile()||duration<120||seedSegments==null||seedSegments.length()==0)return out;
  List<JSONObject> seeds=new ArrayList<>();
  for(int i=0;i<seedSegments.length();i++){
   JSONObject s=seedSegments.optJSONObject(i);
   if(s!=null&&s.optBoolean("_verified",false)&&!s.optBoolean("_cloned",false)&&"banner_overlay".equals(s.optString("presentation"))&&validBox(s.optJSONObject("banner_box"))){
    double d=s.optDouble("end",0)-s.optDouble("start",0);
    if(d>=1.5&&d<=18)seeds.add(s);
   }
  }
  if(seeds.isEmpty())return out;
  MediaMetadataRetriever r=new MediaMetadataRetriever();
  long deadline=SystemClock.elapsedRealtime()+12000;
  try{
   r.setDataSource(media.getAbsolutePath());
   for(JSONObject seed:seeds){
    if(SystemClock.elapsedRealtime()>deadline)break;
    double[] box=normBox(seed.getJSONObject("banner_box"));
    double s0=seed.getDouble("start"),e0=seed.getDouble("end"),mid=(s0+e0)/2;
    int[] ref=sampleAt(r,mid,box);
    if(ref==null)continue;
    int[] before=s0>=1.2?sampleAt(r,s0-1.0,box):null;
    int[] after=e0+1.2<=duration?sampleAt(r,e0+1.0,box):null;
    if((before==null||mad(ref,before)<18)&&(after==null||mad(ref,after)<18))continue;
    for(double t=1.5;t<duration-1.0;t+=1.5){
     if(SystemClock.elapsedRealtime()>deadline)break;
     if(t>=s0-1.5&&t<=e0+1.5)continue;
     if(covered(t,existing)||covered(t,out))continue;
     try{TrafficGuard.check();}catch(Exception stop){return out;}
     int[] probe=sampleAt(r,t,box);
     if(mad(ref,probe)>10.5)continue;
     double lo=Math.max(0,t-4.0),hi=t;
     while(hi-lo>.25){double m=(lo+hi)/2;if(mad(ref,sampleAt(r,m,box))<=11.5)hi=m;else lo=m;}
     double start=Math.max(0,lo);
     lo=t;hi=Math.min(duration,t+12.0);
     while(hi-lo>.25){double m=(lo+hi)/2;if(mad(ref,sampleAt(r,m,box))<=11.5)lo=m;else hi=m;}
     double end=Math.min(duration,hi);
     double len=end-start;
     if(len<1.5||len>18)continue;
     int[] pre=start>=1.0?sampleAt(r,start-.8,box):null;
     int[] post=end+1.0<=duration?sampleAt(r,end+.8,box):null;
     if((pre!=null&&mad(ref,pre)<15)||(post!=null&&mad(ref,post)<15))continue;
     JSONObject clone=new JSONObject(seed.toString());
     clone.put("start",start).put("end",end).put("confidence",.94).put("boundary_clear",true).put("_verified",true).put("_cloned",true);
     out.add(clone);
     t=end+1.5;
    }
   }
  }catch(Throwable ignored){}finally{try{r.release();}catch(Exception ignored){}}
  return out;
 }
 private static boolean covered(double t,JSONArray arr){
  if(arr==null)return false;
  for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o!=null&&t>=o.optDouble("start",0)-1.5&&t<=o.optDouble("end",0)+1.5)return true;}
  return false;
 }
 private static boolean covered(double t,List<JSONObject> list){
  for(JSONObject o:list)if(t>=o.optDouble("start",0)-1.5&&t<=o.optDouble("end",0)+1.5)return true;
  return false;
 }
}

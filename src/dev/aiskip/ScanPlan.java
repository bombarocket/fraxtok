package dev.aiskip;
import java.util.*;
/** Balanced excerpts: longer windows for native video, compact windows for sampled frames. */
public final class ScanPlan {
 public static List<double[]> windows(double duration){return windows(duration,true);}
 public static List<double[]> windows(double duration,boolean compact){
  List<double[]> out=new ArrayList<>();
  if(compact){
   if(duration<=72){out.add(new double[]{0,duration});return out;}
   out.add(new double[]{0,18});
   for(double from=14;from<duration;from+=52){double end=Math.min(duration,from+56);out.add(new double[]{from,end});if(end>=duration)break;}
   return out;
  }
  if(duration<=105){out.add(new double[]{0,duration});return out;}
  out.add(new double[]{0,24});
  for(double from=16;from<duration;from+=100){double end=Math.min(duration,from+110);out.add(new double[]{from,end});if(end>=duration)break;}
  return out;
 }
 public static int next(List<double[]> windows,long position,Set<Integer> visited){double seconds=Math.max(0,position)/1000.0;int target=0;for(int i=0;i<windows.size();i++)if(windows.get(i)[0]<=seconds)target=i;for(int i=target;i<windows.size();i++)if(!visited.contains(i))return i;for(int i=0;i<target;i++)if(!visited.contains(i))return i;return -1;}
 public static String part(String id,double[] range){return id+"-range-"+Math.round(range[0]*1000)+"-"+Math.round(range[1]*1000);}
}

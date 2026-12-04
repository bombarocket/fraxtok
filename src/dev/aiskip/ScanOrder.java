package dev.aiskip;
import java.util.Set;
/** Prefer the playback neighborhood, then future windows, then unfinished earlier windows. */
public final class ScanOrder {
 public static int count(double duration,double window,double step){return duration<=window?1:(int)Math.ceil((duration-window)/step)+1;}
 public static int next(int count,double step,long position,Set<Integer> visited){
  int target=Math.max(0,Math.min(count-1,(int)(Math.max(0,position)/1000.0/step)));
  for(int i=target;i<count;i++)if(!visited.contains(i))return i;
  for(int i=0;i<target;i++)if(!visited.contains(i))return i;return -1;
 }
}

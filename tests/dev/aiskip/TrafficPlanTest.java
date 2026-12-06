package dev.aiskip;
public class TrafficPlanTest {
 static int checks;static void check(boolean x,String why){checks++;if(!x)throw new AssertionError(why);}
 public static void main(String[] args){
  check(!TrafficPlan.prefetchReady(true,2999,0),"fast swipe does not prefetch next video");check(TrafficPlan.prefetchReady(true,3000,0),"steady viewing enables preparation");check(TrafficPlan.prefetchReady(false,0,0),"speed setting permits immediate preparation");
  check(!TrafficPlan.downloadAhead(true,121000),"unwatched long video is not downloaded speculatively");check(TrafficPlan.downloadAhead(true,120000),"short next video remains eligible");check(TrafficPlan.aheadWindows(true)==2,"only opening windows are prepared");
  check(TrafficPlan.inlineLimit(true,true)==1024*1024,"large payload avoids base64 expansion in saving mode");check(TrafficPlan.inlineLimit(true,false)==8*1024*1024,"speed setting retains inline path");check(TrafficPlan.inlineLimit(false,false)==512*1024,"mobile payload remains conservative");
  check(TrafficPlan.startDelay(true,0,0)==350,"very fast swipes have a short debounce");check(TrafficPlan.startDelay(true,400,0)==0,"steady current video has no remaining delay");System.out.println("PASS: "+checks+" traffic planning checks");
 }
}

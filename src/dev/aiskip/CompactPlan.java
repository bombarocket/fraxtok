package dev.aiskip;
public final class CompactPlan {
 public static int frames(double duration,boolean verification){return Math.max(1,Math.min(verification?96:64,(int)Math.ceil(duration*(verification?2:1))));}
 public static double step(double duration,boolean verification){return duration/frames(duration,verification);}
 public static boolean precise(double step){return step<=.55;}
 public static long reservation(long source,long duration,boolean compact){return source+(compact?Math.min(source,256*1024L+(long)Math.ceil(duration/1000.0*32000)):source);}
 public static int tokens(int images,double seconds,int promptChars){return (int)Math.min(Integer.MAX_VALUE,1000L+promptChars/3L+images*560L+(long)Math.ceil(seconds*32));}
}

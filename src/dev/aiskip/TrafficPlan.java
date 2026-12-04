package dev.aiskip;
/** Payload and speculative-work choices; never changes advertising evidence rules. */
public final class TrafficPlan {
 public static boolean prefetchReady(boolean save,long now,long focusedAt){return !save||now-focusedAt>=3000;}
 public static int inlineLimit(boolean wifi,boolean save){return wifi?(save?1024*1024:8*1024*1024):512*1024;}
 public static boolean downloadAhead(boolean save,long duration){return !save||duration<=120000;}
 public static int aheadWindows(boolean save){return save?2:Integer.MAX_VALUE;}
 public static long startDelay(boolean save,long now,long focusedAt){return save?Math.max(0,350-(now-focusedAt)):0;}
}

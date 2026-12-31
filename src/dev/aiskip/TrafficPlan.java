package dev.aiskip;
/** Payload and speculative-work choices; never changes advertising evidence rules. */
public final class TrafficPlan {
 public static boolean prefetchReady(boolean save,long now,long focusedAt){return !save||now-focusedAt>=3000;}
 /** The next video is only fetched, not sent anywhere: free Wi-Fi, and the current one is done or has been on screen for a while. */
 public static boolean warmNext(boolean freeWifi,boolean currentDone,long now,long focusedAt){return freeWifi&&focusedAt>0&&now-focusedAt>=(currentDone?1000:6000);}
 /** Addresses on servers that have refused this session go last; the order is otherwise kept. */
 public static java.util.List<String> order(java.util.List<String> urls,java.util.Set<String> refused){java.util.List<String> good=new java.util.ArrayList<>(),late=new java.util.ArrayList<>();for(String u:urls)(refused.contains(host(u))?late:good).add(u);good.addAll(late);return good;}
 public static String host(String url){int from=url.indexOf("://");if(from<0)return "";from+=3;int to=url.indexOf('/',from);return to<0?url.substring(from):url.substring(from,to);}
 public static int inlineLimit(boolean wifi,boolean save){return wifi?(save?1024*1024:8*1024*1024):512*1024;}
 public static boolean downloadAhead(boolean save,long duration){return !save||duration<=120000;}
 public static int aheadWindows(boolean save){return save?2:Integer.MAX_VALUE;}
 public static long startDelay(boolean save,long now,long focusedAt){return save?Math.max(0,350-(now-focusedAt)):0;}
}

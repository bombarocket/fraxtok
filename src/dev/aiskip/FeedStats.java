package dev.aiskip;

import java.util.Calendar;

/** How many videos were watched and for how long, by year. Two numbers on this phone, no list of videos. */
final class FeedStats {
 private FeedStats(){}
 private static final long SAVE=30000;
 private static String id="",counted="";private static long last,saved;static int videos;static long ms;

 /** One playback tick. A video counts after two seconds on screen; pauses between ticks are not watch time. */
 static synchronized void add(String now,long at){
  if(!now.equals(id)){id=now;last=at;started=0;return;}
  long d=at-last;last=at;if(d<=0||d>1500)return;ms+=d;started+=d;
  if(started>=2000&&!id.equals(counted)){counted=id;videos++;}
 }
 private static long started;
 static void tick(String now,long at){
  add(now,at);if(at-saved<SAVE)return;
  synchronized(FeedStats.class){if(saved==0){saved=at;return;}saved=at;flush();}
 }
 private static synchronized void flush(){
  if(Bridge.prefs==null||videos==0&&ms==0)return;int y=Calendar.getInstance().get(Calendar.YEAR);
  Bridge.prefs.edit().putInt("feed_videos_"+y,videos(y)+videos).putLong("feed_ms_"+y,time(y)+ms).apply();videos=0;ms=0;
 }
 static int videos(int year){return Bridge.prefs==null?0:Bridge.prefs.getInt("feed_videos_"+year,0);}
 static long time(int year){return Bridge.prefs==null?0:Bridge.prefs.getLong("feed_ms_"+year,0);}
 static void save(){flush();}
}

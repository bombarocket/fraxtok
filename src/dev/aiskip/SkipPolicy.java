package dev.aiskip;

import java.util.HashSet;
import java.util.Set;

/** Playback decisions: protect user seeks and undo, including when a pending mark becomes confirmed. */
public final class SkipPolicy {
 public static final class Segment {
  public final long start,end; public final double confidence; public final boolean clear;public final String evidence;
  public Segment(long s,long e,double c,boolean b){this(s,e,c,b,"");}
  public Segment(long s,long e,double c,boolean b,String text){this(s,e,c,b,text,new AdCategory[1]);}
  /** Read from the evidence once and shared with copies: playback asks on every tick. */
  private final AdCategory[] kind;
  private Segment(long s,long e,double c,boolean b,String text,AdCategory[] k){start=s;end=e;confidence=c;clear=b;evidence=text;kind=k;}
  /** A mark from the shared list: its kind is known, there is no quote to read it from. */
  static Segment known(long s,long e,AdCategory k){return new Segment(s,e,.95,true,"",new AdCategory[]{k});}
  public AdCategory kind(){AdCategory k=kind[0];if(k==null)kind[0]=k=AdCategory.of(evidence);return k;}
  Segment with(double c,boolean b){return new Segment(start,end,c,b,evidence,kind);}
  public boolean valid(long duration){return start>=0&&end>start+800&&end<=duration+300&&confidence>=0&&confidence<=1;}
 }
 private String video=""; private long lastPosition=-1,lastTime=0,holdUntil=0,autoTarget=-1,autoSeekAt=0;
 private final Set<Long> armed=new HashSet<>(),consumed=new HashSet<>(),seen=new HashSet<>(),ready=new HashSet<>(),refused=new HashSet<>();
 public synchronized void reset(String id){video=id;lastPosition=-1;lastTime=0;holdUntil=0;autoTarget=-1;autoSeekAt=0;armed.clear();consumed.clear();seen.clear();ready.clear();refused.clear();}
 /** The user took the skip back: this mark stays off until another video is opened. */
 public synchronized void suppress(long start){consumed.add(start);refused.add(start);}
 public synchronized void skipped(long start){consumed.add(start);}
 /** The video ended and started again: ads are skipped on every round. */
 private static boolean loop(long from,long to,long duration){return duration>=5000&&from>=duration-2000&&to<=2000;}
 public synchronized void noteAutoSeek(long target,long now){autoTarget=target;autoSeekAt=now;}
 public static boolean canSeek(Segment s,long position,long duration){return s!=null&&s.valid(duration)&&position>=s.start&&position<s.end-300;}
 public synchronized Segment update(String id,long position,long duration,long now,Segment[] segments,boolean automatic){
  if(!video.equals(id))reset(id);
  if(lastPosition>=0&&loop(lastPosition,position,duration)){
   autoTarget=-1;holdUntil=0;armed.clear();seen.clear();ready.clear();consumed.clear();consumed.addAll(refused);
  }else if(lastPosition>=0){
   long movement=position-lastPosition,elapsed=Math.max(0,now-lastTime);
   if(movement < -700 || movement > Math.max(1600,elapsed*3+700)){
    boolean expectedJump=autoTarget>=0&&now-autoSeekAt<=2500&&position>=autoTarget-1500&&position<=autoTarget+2800;
    autoTarget=-1;
    if(!expectedJump){holdUntil=now+2500;armed.clear();}
   }
  }
  boolean continuous=lastPosition>=0&&now>=holdUntil;lastPosition=position;lastTime=now;
  for(Segment s:segments){
   if(!s.valid(duration))continue;
   boolean lateSafe=continuous&&s.clear&&s.confidence>=.9&&position>=s.start&&position<=s.end-800;
   boolean first=seen.add(s.start),newlyReady=now>=holdUntil&&s.clear&&s.confidence>=.9&&ready.add(s.start);
   if(first&&position<=s.start+400||newlyReady&&lateSafe)armed.add(s.start);
   if(automatic&&now>=holdUntil&&s.clear&&s.confidence>=.9&&armed.contains(s.start)&&!consumed.contains(s.start)&&position>=s.start&&(position<=s.start+650||lateSafe)){consumed.add(s.start);return s;}
  }
  return null;
 }
 /** "Skip every ad" mode: confident marks (cloud markable or local speech/OCR) become automatic even without a second boundary pass. */
 public static Segment[] aggressive(Segment[] segments){if(segments==null)return new Segment[0];Segment[] out=new Segment[segments.length];for(int i=0;i<segments.length;i++){Segment s=segments[i];out[i]=!s.clear&&s.confidence>=AGGRESSIVE_MIN&&s.confidence<=1?s.with(Math.max(.9,s.confidence),true):s;}return out;}
 static final double AGGRESSIVE_MIN=.78,STANDING=.72;
 /** Banners that hang over the clip for a large part of it (server promo above a stream, sponsor strip under the news):
  *  cutting them would cut the video itself, so they never skip on their own; the manual button stays. */
 public static boolean standing(int count,long total,long duration){return total>=20000&&(count>=4||total*4>=duration);}
 public static Segment[] standing(Segment[] banners,long duration){
  long total=0;for(Segment s:banners)total+=s.end-s.start;if(!standing(banners.length,total,duration))return banners;
  Segment[] out=new Segment[banners.length];for(int i=0;i<out.length;i++){Segment s=banners[i];out[i]=s.with(Math.min(STANDING,s.confidence),false);}return out;
 }
 public synchronized Segment manual(long position,long duration,Segment[] segments){
  for(Segment s:segments)if(s.valid(duration)&&s.confidence>=.7&&!consumed.contains(s.start)&&position>=s.start&&position<s.end-700)return s;
  return null;
 }
}

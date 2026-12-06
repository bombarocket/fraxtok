package dev.aiskip;
import java.io.File;

/** Removes leftovers of interrupted analyses (temp clips, audio, downloads) and old parser mdat copies from TikTok's cache dir. */
final class TempFiles {
 static final long ORPHAN_AGE=45L*60000,PARSER_AGE=10L*60000;
 static boolean parserCopy(String name){return name.startsWith("MediaDataBox")&&name.contains("dev.aiskip.mp4parser");}
 static boolean ours(String name){return parserCopy(name)||name.matches("aiskip-(?:clip-|audio-|proof-audio-|local-)?-?[0-9]+\\.(?:mp4|m4a)");}
 /** Deletes only files this module creates, and only once they are older than the given age (active analyses keep theirs). */
 static long sweep(File dir,long now,long minAge){
  File[] all=dir==null?null:dir.listFiles();if(all==null)return 0;long freed=0;
  for(File f:all){String name=f.getName();if(!f.isFile()||!ours(name))continue;long age=parserCopy(name)?Math.min(minAge,PARSER_AGE):minAge;if(now-f.lastModified()<age)continue;long length=f.length();if(f.delete())freed+=length;}
  return freed;
 }
 static void startSweep(final android.content.Context context){
  Thread t=new Thread(()->{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);try{long freed=sweep(context.getCacheDir(),System.currentTimeMillis(),ORPHAN_AGE);if(freed>0)android.util.Log.i("AISkip","Removed stale temp files bytes="+freed);}catch(Throwable ignored){}},"AI-temp-sweep");
  t.setDaemon(true);t.start();
 }
}

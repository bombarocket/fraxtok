package dev.aiskip;

import android.app.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Shared list of ads people have already found: ads/base.txt in the project's GitHub repository. A video from the list
 * needs no analysis, the marks are there at once. The whole list is downloaded once a day, so nobody learns which
 * videos were opened. Line format: video id, start, end (tenths of a second), kind; one line per ad.
 *
 * Sharing own finds is asked once and off until the user agrees. A find is sent only after the ad was skipped and the
 * skip was not undone: video id, seconds and kind of ad, to the same Google Form as other reports.
 */
final class AdBase {
 private AdBase(){}
 static final String URL_LIST="https://raw.githubusercontent.com/bombarocket/fraxtok/main/ads/base.txt",SHARE="share_ads",ASK="share_ads_ask",SENT="share_ads_sent";
 static final int MAX_BYTES=3*1024*1024,MAX_LINES=60000,PER_VIDEO=12,DAILY=20;
 static final long DAY=86400000L;
 private static volatile Map<String,SkipPolicy.Segment[]> base=Collections.emptyMap();
 private static volatile String undone="";
 private static boolean busy;

 static Map<String,SkipPolicy.Segment[]> parse(Reader in)throws IOException{
  Map<String,List<SkipPolicy.Segment>> all=new HashMap<>();BufferedReader r=new BufferedReader(in);String line;int n=0;
  while((line=r.readLine())!=null&&n<MAX_LINES){
   String[] p=line.trim().split(",");
   if(p.length!=4||!AdReport.validId(p[0])||!p[1].matches("[0-9]{1,6}")||!p[2].matches("[0-9]{1,6}")||!p[3].matches("[A-Z]{2,12}"))continue;
   long s=Long.parseLong(p[1])*100,e=Long.parseLong(p[2])*100;if(e<=s+800)continue;
   List<SkipPolicy.Segment> list=all.get(p[0]);if(list==null)all.put(p[0],list=new ArrayList<>());
   if(list.size()<PER_VIDEO){list.add(SkipPolicy.Segment.known(s,e,kind(p[3])));n++;}
  }
  Map<String,SkipPolicy.Segment[]> out=new HashMap<>();
  for(Map.Entry<String,List<SkipPolicy.Segment>> x:all.entrySet()){Collections.sort(x.getValue(),(a,b)->Long.compare(a.start,b.start));out.put(x.getKey(),x.getValue().toArray(new SkipPolicy.Segment[0]));}
  return out;
 }
 /** A kind added by a later version reads as "everything else". */
 static AdCategory kind(String name){try{return AdCategory.valueOf(name);}catch(IllegalArgumentException e){return AdCategory.OTHER;}}

 static boolean enabled(){return Bridge.prefs==null||Bridge.prefs.getBoolean("ad_base",true);}
 static SkipPolicy.Segment[] marks(String id){SkipPolicy.Segment[] s=base.get(id);return s==null||!enabled()?new SkipPolicy.Segment[0]:s;}
 static boolean has(String id){return base.containsKey(id)&&enabled();}
 static int size(){return base.size();}

 private static File file(){return new File(Bridge.context.getFilesDir(),"fraxtok_ads.txt");}
 static synchronized void boot(){
  if(busy||Bridge.context==null||!enabled())return;busy=true;
  Thread t=new Thread(()->{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
   try{
    File f=file();if(f.isFile())load(f);
    Thread.sleep(8000);// The network is busy while TikTok starts.
    long now=System.currentTimeMillis(),last=Bridge.prefs.getLong("ad_base_time",0);
    if(now-last>=DAY||last>now||!f.isFile()){if(fetch(f))load(f);Bridge.prefs.edit().putLong("ad_base_time",now).apply();}
   }catch(Throwable e){android.util.Log.w("AISkip","Ad base: "+e.getClass().getSimpleName());}
   finally{synchronized(AdBase.class){busy=false;}}
  },"fraxtok-ad-base");t.setDaemon(true);t.start();
 }
 private static void load(File f)throws IOException{
  try(Reader r=new InputStreamReader(new FileInputStream(f),StandardCharsets.US_ASCII)){base=parse(r);}
  Timeline.invalidateAll();android.util.Log.i("AISkip","Ad base: "+base.size()+" videos");
 }
 private static boolean fetch(File f)throws IOException{
  HttpURLConnection c=(HttpURLConnection)new URL(URL_LIST).openConnection();
  try{
   c.setConnectTimeout(8000);c.setReadTimeout(15000);String tag=Bridge.prefs.getString("ad_base_tag","");
   if(f.isFile()&&!tag.isEmpty())c.setRequestProperty("If-None-Match",tag);
   if(c.getResponseCode()!=200)return false;
   File tmp=new File(f.getPath()+".tmp");long all=0;
   try(InputStream in=c.getInputStream();OutputStream o=new FileOutputStream(tmp)){byte[] b=new byte[32768];int n;while((n=in.read(b))>0){all+=n;if(all>MAX_BYTES)throw new IOException("too big");o.write(b,0,n);}}
   if(!tmp.renameTo(f)){tmp.delete();return false;}
   String next=c.getHeaderField("ETag");Bridge.prefs.edit().putString("ad_base_tag",next==null?"":next).apply();return true;
  }finally{c.disconnect();}
 }

 static void undone(String id){undone=id;}
 /** Called a few seconds after a skip. */
 static void skipped(String id,long duration){
  try{
   if(Bridge.prefs==null||id.equals(undone)||has(id)||!Engine.completed.contains(id))return;
   int share=Bridge.prefs.getInt(SHARE,0);
   if(share==0){Bridge.prefs.edit().putBoolean(ASK,true).apply();return;}
   if(share!=1)return;
   Engine.Result r=Engine.get(id);String text=r==null?null:report(id,duration,r.segments,Updater.MOD_BUILD);if(text==null)return;
   String sent=Bridge.prefs.getString(SENT,"");if((","+sent+",").contains(","+id+","))return;
   String day=Stats.today(System.currentTimeMillis());int n=day.equals(Bridge.prefs.getString("share_ads_day",""))?Bridge.prefs.getInt("share_ads_n",0):0;if(n>=DAILY)return;
   Bridge.prefs.edit().putString("share_ads_day",day).putInt("share_ads_n",n+1).putString(SENT,remember(sent,id)).apply();
   Thread t=new Thread(()->{if(!CrashReport.post(text))android.util.Log.w("AISkip","Ad base: find not sent");},"fraxtok-ad-share");t.setDaemon(true);t.start();
  }catch(Throwable e){android.util.Log.w("AISkip","Ad base share: "+e.getClass().getSimpleName());}
 }
 static String remember(String sent,String id){String s=sent.isEmpty()?id:sent+","+id;String[] p=s.split(",");return p.length<=100?s:s.substring(p[0].length()+1);}

 /** Null if there is nothing safe to share: only marks that skip on their own and together leave most of the video. */
 static String report(String id,long duration,SkipPolicy.Segment[] segments,int build){
  if(!AdReport.validId(id)||duration<=0||segments==null)return null;
  StringBuilder s=new StringBuilder();long total=0;int n=0;
  for(SkipPolicy.Segment x:segments){
   if(!x.valid(duration)||!x.clear||x.confidence<.9)continue;
   long end=Math.min(x.end,duration);total+=end-x.start;if(++n>PER_VIDEO)return null;
   s.append("\nad: ").append(x.start/100).append(',').append(end/100).append(',').append(x.kind().name());
  }
  if(n==0||total*2>duration)return null;
  return "kind: ad_mark\nvideo: "+id+"\nlength: "+duration/100+"\nbuild: "+build+s;
 }

 /** One question, after the first ad the mod found and skipped. */
 static boolean maybeAsk(Activity a){
  if(a==null||a.isFinishing()||Bridge.prefs==null||Bridge.prefs.getInt(SHARE,0)!=0||!Bridge.prefs.getBoolean(ASK,false))return false;
  try{
   new AlertDialog.Builder(a).setTitle(I18n.t("Помочь другим пропускать рекламу?","Help others skip ads?"))
    .setMessage(I18n.t("Когда мод найдёт и пропустит рекламу, её место в видео попадёт в общую базу FraxTok, и у других она пропустится сразу.\n\nОтправляются только номер и длина видео, секунды и вид рекламы и версия мода. Без ника, аккаунта и данных телефона. Выключить можно в настройках пропуска.",
      "When the mod finds and skips an ad, its place in the video goes to the shared FraxTok list, so others skip it at once.\n\nOnly the video number and length, seconds and kind of ad, and the mod version are sent. No nickname, account or phone data. You can turn it off in the ad skip settings."))
    .setPositiveButton(I18n.t("Помогать","Help"),(d,w)->Bridge.prefs.edit().putInt(SHARE,1).apply())
    .setNegativeButton(I18n.t("Нет","No"),(d,w)->Bridge.prefs.edit().putInt(SHARE,2).apply()).show();
   Bridge.prefs.edit().putBoolean(ASK,false).apply();return true;
  }catch(RuntimeException e){return false;}
 }
}

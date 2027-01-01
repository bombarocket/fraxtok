package dev.aiskip;

import android.app.Activity;
import android.widget.Toast;
import java.util.*;
import java.util.regex.*;

/** "Part 1" in the caption: finds the next part among the author's own videos. Runs only when the user taps. */
final class Parts {
 private Parts(){}
 private static final String WORD="(?:часть|часті|частина|ч|part|pt|серия|серія|эпизод|епізод|episode|ep)";
 private static final Pattern AFTER=Pattern.compile("(?<![\\p{L}\\p{N}])"+WORD+"[\\s.:№#_-]{0,3}(\\d{1,3})(?![\\p{L}\\p{N}]|[.,:]\\d)");
 private static final Pattern BEFORE=Pattern.compile("(?<![\\p{L}\\p{N}.,:/])(\\d{1,3})\\s?-?\\s?(?:я|а|st|nd|rd|th)?\\s*(?:часть|частина|серия|серія|part|эпизод|episode)(?![\\p{L}])");
 private static final Pattern OF=Pattern.compile("(?<![\\p{N}/.,])(\\d{1,2})\\s?/\\s?(\\d{1,2})(?![\\p{N}/]|[.,]\\d)");
 private static final Pattern NEXT=Pattern.compile("^[\\s.,:!)—–-]*(?:(?:уже|будет|скоро|завтра|сегодня|ищи\\p{L}*|смотри\\p{L}*|вже|буде|is|coming|soon|tomorrow|out|already)(?![\\p{L}])|(?:в|у|на|in|on)\\s+(?:профил|канал|комм|тг|тел|аккаунт|шапк|my|the|profile|bio|comm))");
 private static final String[][] WORDS={{"перв","first"},{"втор","second"},{"трет","third"},{"четв[её]рт","fourth"},{"пят","fifth"}};
 private static final Pattern[] NAMED=new Pattern[WORDS.length];
 static{for(int i=0;i<WORDS.length;i++)NAMED[i]=Pattern.compile("(?<![\\p{L}])(?:"+WORDS[i][0]+"(?:ая|ья)\\s+(?:часть|серия)|(?:часть|серия)\\s+"+WORDS[i][0]+"(?:ая|ья)|"+WORDS[i][1]+"\\s+part|part\\s+"+(new String[]{"one","two","three","four","five"})[i]+")(?![\\p{L}])");}
 static final int PAGES=6,COUNT=30;private static volatile boolean busy;

 /** Which part this video is, 0 if the caption does not say. "Part 2 is in my profile" means this is part 1. */
 static int number(String caption){
  if(caption==null)return 0;String s=caption.toLowerCase(Locale.ROOT);
  for(Pattern p:new Pattern[]{AFTER,BEFORE}){Matcher m=p.matcher(s);if(m.find()){int n=Integer.parseInt(m.group(1));if(n<1||n>300)continue;return NEXT.matcher(s.substring(m.end())).find()?n-1:n;}}
  for(int i=0;i<NAMED.length;i++){Matcher m=NAMED[i].matcher(s);if(m.find())return NEXT.matcher(s.substring(m.end())).find()?i:i+1;}
  Matcher m=OF.matcher(s);if(m.find()){int n=Integer.parseInt(m.group(1)),all=Integer.parseInt(m.group(2));if(n>=1&&all>=2&&n<=all&&all<=30)return n;}
  return 0;
 }
 /** Words of the title without the part number, hashtags and mentions. */
 static Set<String> title(String caption){
  Set<String> out=new HashSet<>();if(caption==null)return out;
  String s=caption.toLowerCase(Locale.ROOT).replaceAll("[#@][^\\s#@]+"," ");s=AFTER.matcher(s).replaceAll(" ");s=BEFORE.matcher(s).replaceAll(" ");s=OF.matcher(s).replaceAll(" ");
  for(String w:s.split("[^\\p{L}\\p{N}]+"))if(w.length()>=3)out.add(w);return out;
 }
 static double alike(Set<String> a,Set<String> b){if(a.isEmpty()||b.isEmpty())return 0;int n=0;for(String w:a)if(b.contains(w))n++;return 2.0*n/(a.size()+b.size());}
 /** How well a video with the right number fits; below 0 it is from another story. Times are in seconds. */
 static double score(String from,long at,String other,long then){
  Set<String> a=title(from),b=title(other);double same=alike(a,b),days=(then-at)/86400.0;
  // Later parts come out after the first one; an old "part 2" of another story must not win.
  if(days<-1)return -1;
  if(same<.25&&(!a.isEmpty()&&!b.isEmpty()&&days>3||days>21))return -1;
  return same*2+Math.max(0,1-days/30);
 }
 private static String text(Object o,String getter){try{Object v=o==null?null:Bridge.call(o,getter);return v==null?"":v.toString();}catch(Throwable t){return "";}}
 private static long time(Object aweme){try{return ((Number)Bridge.call(aweme,"getCreateTime")).longValue();}catch(Throwable t){return 0;}}

 static void open(Object aweme){
  if(aweme==null||busy)return;busy=true;final String caption=text(aweme,"getDesc"),id=text(aweme,"getAid");final int want=number(caption)+1;final long at=time(aweme);
  say(I18n.t("Ищу часть "+want+"…","Looking for part "+want+"…"));
  new Thread(()->{try{
   Object author=Bridge.call(aweme,"getAuthor");String uid=text(author,"getUid"),sec=text(author,"getSecUid");if(uid.isEmpty()||sec.isEmpty())throw new IllegalStateException("author");
   String best="";double top=-1;int seen=0;Friends.Posts page=null;
   for(int i=0;i<PAGES;i++){
    page=Friends.posts(uid,sec,page==null?0:page.cursor,COUNT);boolean older=false;
    for(Object v:page.items){seen++;String other=text(v,"getAid");if(other.equals(id)||!other.matches("[0-9]{5,25}"))continue;String words=text(v,"getDesc");
     if(Bridge.prefs.getBoolean("debug_feed",false))android.util.Log.i("AISkip","Part? "+number(words)+" "+words.replace('\n',' '));
     if(number(words)==want){double s=score(caption,at,words,time(v));if(s>top){top=s;best=other;}}
     older=at>0&&time(v)>0&&time(v)<at-86400;}
    // The list goes from new to old: everything after this video has been looked at.
    if(!page.more||older)break;
   }
   android.util.Log.i("AISkip","Part "+want+" looked="+seen+" found="+!best.isEmpty()+" score="+Math.round(top*100));
   final String found=best;
   Bridge.MAIN.post(()->{Activity a=Bridge.recoverActivity();if(a==null)return;if(found.isEmpty())say(I18n.t("Части "+want+" у автора не нашлось","The author has no part "+want));else WatchHistory.open(a,found);});
  }catch(Throwable t){Throwable c=t.getCause()==null?t:t.getCause();android.util.Log.w("AISkip","Part: "+c.getClass().getSimpleName());say(I18n.t("Не получилось посмотреть ролики автора","Could not load the author's videos"));}finally{busy=false;}},"FraxTok-part").start();
 }
 private static void say(String s){Bridge.MAIN.post(()->{try{Toast.makeText(Bridge.context,s,Toast.LENGTH_SHORT).show();}catch(Throwable ignored){}});}
}

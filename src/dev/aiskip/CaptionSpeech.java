package dev.aiskip;
import java.util.*;
import java.util.regex.*;

/** TikTok's own timed subtitles as a ready transcript: the local recognizer only has to read what they leave out. */
final class CaptionSpeech {
 private static final Pattern TIMES=Pattern.compile("((?:\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{3})\\s*-->\\s*((?:\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{3})");
 static final double GAP=3,PAD=1,WINDOW=60,STEP=52;
 static List<SpeechOffers.Word> words(String vtt){
  List<SpeechOffers.Word> out=new ArrayList<>();if(vtt==null)return out;
  for(String block:vtt.split("\\r?\\n\\r?\\n")){
   Matcher m=TIMES.matcher(block);if(!m.find())continue;
   double start=Captions.seconds(m.group(1)),end=Captions.seconds(m.group(2));int line=block.indexOf('\n',m.end());if(line<0||end<=start)continue;
   if(!out.isEmpty()&&start<out.get(out.size()-1).end-.3)continue; // a second language or a rolling duplicate
   List<String> parts=new ArrayList<>();int letters=0;
   for(String raw:block.substring(line).replaceAll("<[^>]*>"," ").split("\\s+")){String w=raw.replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$","");if(!w.isEmpty()){parts.add(w);letters+=w.length()+1;}}
   double at=start;for(String w:parts){double next=at+(end-start)*(w.length()+1)/letters;out.add(new SpeechOffers.Word(w,at,next,.9));at=next;}
  }
  return out;
 }
 /** Subtitles of a song or a translation say nothing about a Russian voice-over; those videos still go to the recognizer in full. */
 static boolean usable(List<SpeechOffers.Word> words){
  int cyrillic=0;for(SpeechOffers.Word w:words)if(w.text.matches(".*[а-яіїєґ].*"))cyrillic++;
  return cyrillic>=8&&cyrillic*10>=words.size()*6;
 }
 /** Stretches without subtitles, where an inserted voice ad could hide. */
 static List<double[]> gaps(List<SpeechOffers.Word> words,double total){
  List<double[]> raw=new ArrayList<>();double last=0;
  for(SpeechOffers.Word w:words){if(w.start-last>=GAP)raw.add(new double[]{Math.max(0,last-PAD),Math.min(total,w.start+PAD)});last=Math.max(last,w.end);}
  if(total-last>=GAP)raw.add(new double[]{Math.max(0,last-PAD),total});
  List<double[]> out=new ArrayList<>();
  for(double[] r:raw)for(double from=r[0];from<r[1];from+=STEP){out.add(new double[]{from,Math.min(r[1],from+WINDOW)});if(from+WINDOW>=r[1])break;}
  return out;
 }
}

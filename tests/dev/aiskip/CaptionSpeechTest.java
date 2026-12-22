package dev.aiskip;
import java.util.*;
/** Cases taken from user reports sent by build 38. */
public final class CaptionSpeechTest {
 static int checks;
 static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
 static String vtt(Object... cues){StringBuilder b=new StringBuilder("WEBVTT\n\n");for(int i=0;i<cues.length;i+=3)b.append(Captions.timestamp(((Number)cues[i]).doubleValue())).append(" --> ").append(Captions.timestamp(((Number)cues[i+1]).doubleValue())).append('\n').append(cues[i+2]).append("\n\n");return b.toString();}
 static SpeechOffers.Mark one(String text,String why){List<SpeechOffers.Mark> m=SpeechOffers.find(CaptionSpeech.words(text));check(m.size()==1,why+": "+m.size()+" marks");check(m.get(0).strong,why+": confident");return m.get(0);}
 static void none(String text,String why){check(SpeechOffers.find(CaptionSpeech.words(text)).isEmpty(),why);}
 public static void main(String[] args){
  SpeechOffers.Mark m=one(vtt(26,27,"сынок послушай",27,30,"в рыбалке самое главное это тишина",30,34,"а улучшить свои подарки ты можешь",34,36,"в рубап",36,38,"рыба не любит когда вокруг кто-то шумит"),"RubUP inside a fishing sketch");
  check(m.start>=29.9&&m.start<=30.3&&m.end>=35&&m.end<=36.1,"RubUP bounds "+m.start+"-"+m.end);
  m=one(vtt(55,57,"а вы чё встречаетесь",57,62,"ты смеёшься а улучшить свои подарки ты можешь",62,64,"в рубап",64,66,"да нет мы просто друзья"),"RubUP inside a story");
  check(m.start>57.5&&m.end<=64.1,"story continues after the pitch "+m.start+"-"+m.end);
  m=one(vtt(16,22,"вариант первый обидеться и молчать неделю вариант второй",22,25,"лети за картой вантартик волет",25,27,"сделать вид что тебя не задело"),"wallet card pitch");
  check(m.start>=21.9&&m.end<=25.1,"wallet bounds "+m.start+"-"+m.end);
  check(SpeechOffers.find(CaptionSpeech.words(vtt(22,25.12,"говорит он а улучшить свои подарки ты можешь",26.68,27.48,"врубап",28.92,30.92,"она улыбается ему и он уходит",94.12,96.16,"а улучшить свои подарки ты можешь",97.72,98.52,"врубать",99.68,100.96,"что случилось на перемене"))).size()==2,"the name comes after a pause and is glued to the preposition");
  none(vtt(0,4,"купить подарки ты можешь в магазине у дома",4,8,"он пришел за картой валет и ушел"),"ordinary speech about gifts and cards");
  none(vtt(24,26,"здесь богатенькие мажорики сливают бабки на роскошные вечеринки",35,38,"чтобы купить этот кофе и пройти по престижному району",48,52,"а что если денег совсем не хватает"),"documentary about money");
  none(vtt(0,6,"не верь что улучшить подарки ты можешь в рубап это развод"),"a warning is not an ad");

  List<SpeechOffers.Word> w=CaptionSpeech.words(vtt(0,2,"<c>Привет,</c> это тест!",2,4,"второй кусок речи",10,12,"третий кусок речи"));
  check(w.size()==9&&w.get(0).text.equals("привет")&&w.get(2).text.equals("тест"),"tags and punctuation are dropped");
  check(CaptionSpeech.usable(w),"Russian subtitles are a transcript");
  List<double[]> g=CaptionSpeech.gaps(w,20);
  check(g.size()==2&&Math.abs(g.get(0)[0]-3)<.01&&Math.abs(g.get(0)[1]-11)<.01&&Math.abs(g.get(1)[0]-11)<.01&&g.get(1)[1]==20,"stretches without subtitles still go to the recognizer");
  check(CaptionSpeech.gaps(w,12.5).size()==1,"a short tail is not a gap");
  g=CaptionSpeech.gaps(CaptionSpeech.words(vtt(0,2,"начало")),150);check(g.size()==3&&g.get(0)[1]-g.get(0)[0]==60&&g.get(2)[1]==150,"long gaps are split into overlapping windows");
  check(!CaptionSpeech.usable(CaptionSpeech.words(vtt(0,5,"put your glass feet up higher a lover's climbing up"))),"song subtitles are not a transcript");
  check(!CaptionSpeech.usable(CaptionSpeech.words(""))&&CaptionSpeech.words(null).isEmpty(),"no subtitles");

  check(LocalEvidence.overlayOffer("BeeCase bee-case.gg"),"case site address on a silent banner");
  check(LocalEvidence.overlayOffer("superdrop.gg"),"drop site address");
  check(!LocalEvidence.overlayOffer("alphabet.com better.com")&&!LocalEvidence.overlayOffer("ЗВОНИТ В СРЕДУ"),"ordinary addresses and subtitles");

  SkipPolicy.Segment[] strip=new SkipPolicy.Segment[]{new SkipPolicy.Segment(6000,24000,.96,true),new SkipPolicy.Segment(25000,47000,.96,true)};
  for(SkipPolicy.Segment s:SkipPolicy.aggressive(SkipPolicy.standing(strip,48000)))check(!s.clear,"a sponsor strip under the news is not cut out");
  check(new SkipPolicy().manual(8000,48000,SkipPolicy.standing(strip,48000))!=null,"it can still be skipped by hand");
  SkipPolicy.Segment[] promo=new SkipPolicy.Segment[5];for(int i=0;i<5;i++)promo[i]=new SkipPolicy.Segment(20000+i*40000,26000+i*40000,.96,true);
  check(!SkipPolicy.standing(promo,261000)[0].clear,"a rotating server promo is not cut out");
  SkipPolicy.Segment[] pop={new SkipPolicy.Segment(30000,36000,.96,true)};
  check(SkipPolicy.standing(pop,89000)[0].clear,"a pop-up banner is skipped as before");
  check("◆ поддержал FraxTok".equals(Badges.label("supporter",true))&&Badges.label("other",true)==null&&!Badges.own("someone"),"supporter badge");
  System.out.println("CaptionSpeechTest: "+checks+" checks");
 }
}

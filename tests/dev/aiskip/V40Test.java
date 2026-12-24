package dev.aiskip;
import java.util.*;
public final class V40Test {
 static int n;static void check(boolean ok,String m){n++;if(!ok)throw new AssertionError(m);}
 static List<SpeechOffers.Word> words(String s){List<SpeechOffers.Word> w=new ArrayList<>();double t=1;for(String x:s.split(" ")){w.add(new SpeechOffers.Word(x,t,t+.35,1));t+=.4;}return w;}
 public static void main(String[] args){
  String[][] l=SavedCard.lines("2 ч 14 мин");check(l.length==2&&l[0][0].equals("2")&&l[1][1].equals("мин"),"two lines");
  check(SavedCard.lines("45 с").length==1,"one line");
  check(SavedCard.inserts(1).equals("1 вставка")&&SavedCard.inserts(3).equals("3 вставки")&&SavedCard.inserts(11).equals("11 вставок")&&SavedCard.inserts(112).equals("112 вставок")&&SavedCard.inserts(21).equals("21 вставка"),"plural");
  check(WatchHistory.key("  Ёлка\nДОМА ").equals("елка дома"),"search key");
  check(WatchHistory.patterns("  ").length==0,"empty query");
  String[] p=WatchHistory.patterns("Кот 100%_");check(p.length==2&&p[0].equals("%кот%")&&p[1].equals("%100\\%\\_%"),"wildcards are escaped");
  Followers.Person x=new Followers.Person("1","a",""),y=new Followers.Person("2","b",""),y2=new Followers.Person("2","renamed","");
  List<Followers.Person> gone=Followers.missing(Arrays.asList(x,y),Arrays.asList(y2));check(gone.size()==1&&gone.get(0).uid.equals("1"),"a renamed account is not an unfollow");
  check(Followers.missing(new ArrayList<>(),Arrays.asList(x)).isEmpty(),"first check finds nobody");
  List<SpeechOffers.Word> ad=words("я такое вижу завал по учебе студия спасает курсовые дипломы презентации пиши нашему боту в телеграм бот передаст задание мастеру");
  List<SpeechOffers.Mark> found=SpeechOffers.find(ad);check(found.size()==1&&found.get(0).evidence.startsWith("завал по учебе"),"study ad starts at its first line "+(found.isEmpty()?"none":found.get(0).evidence));
  check(SpeechOffers.find(words("я сдал курсовые и дипломы на отлично и пошел домой спать")).isEmpty(),"a story about studies is not an ad");
  found=SpeechOffers.find(words("мой диплом лежит дома пиши нашему боту в телеграм бот передаст задание мастеру"));check(found.size()==1&&found.get(0).evidence.startsWith("пиши"),"one study word doesn't move the start");
  check(LocalEvidence.overlayOffer("nid кликнул и взял на ggsel _~"),"sticker call read from dark lettering");
  check(LocalEvidence.overlayOffer("ggsel Re\nЖ игры ъх")&&LocalEvidence.overlayOffer("ggsel\nсD НОВОГОДНЯЯ распродажа м."),"shop sticker without its call");
  check(!LocalEvidence.overlayOffer("ggsel")&&!LocalEvidence.overlayOffer("новогодняя распродажа игры и подписки")&&!LocalEvidence.overlayOffer("мтоонивелели"),"a name or goods alone are not an offer");
  check(OverlayScan.letter(0xff101820,true)&&!OverlayScan.letter(0xffe91e63,true)&&OverlayScan.letter(0xfff5f5f5,false)&&!OverlayScan.letter(0xffe91e63,false),"lettering masks");
  check(!LocalEvidence.overlayOffer("LED-вспышку на корпусе POCO X8 Pro AnTuTu v10 Нагрев процессора Установить кулер"),"an install button is not an offer");
  check(LocalEvidence.overlayOffer("установи Boosty прямо сейчас"),"a call to install is");
  check(!SavedCard.countFits(10400,41)&&SavedCard.countFits(8040000,412)&&!SavedCard.countFits(0,0),"old skip counter is not shown next to a few seconds");
  System.out.println("PASS: "+n+" v40 checks");
 }
}

package dev.aiskip;

import java.util.*;

public final class V48Test {
 static int n;
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);n++;}
 static void part(int want,String s){int got=Parts.number(s);check(got==want,"part "+want+" != "+got+": "+s);}
 static Cover.Line line(String s,float t){return new Cover.Line(s,.1f,t,.9f,t+.03f,80);}
 static byte[] grid(int seed,int y0,int y1){byte[] g=new byte[OverlayScan.N*3];Random r=new Random(seed*0x9E3779B97F4A7C15L);for(int i=0;i<9;i++)r.nextInt();for(int c=0;c<OverlayScan.N;c++){int y=c/OverlayScan.GX;int v=y>=y0&&y<=y1?200:r.nextInt(256);g[c*3]=g[c*3+1]=g[c*3+2]=(byte)v;}return g;}
 public static void main(String[] a){
  part(1,"История про кота, часть 1");part(1,"Часть 1 #рек");part(2,"2 часть истории");part(1,"#часть1 как я купил дом");part(3,"ч.3 продолжение");part(4,"Storytime part 4 #fyp");part(1,"Pt. 1");part(1,"1/3 как собрать пк");part(1,"первая часть");part(2,"Part two of my story");part(12,"12-я серия");part(8,"Блэкаут • 8часть #выживание");part(1,"Абсолютный ноль • 1 часть #анимация");
  part(1,"Часть 2 уже в профиле");part(1,"часть 2 в тг канале");part(1,"Part 2 is on my profile");part(1,"Часть 1. Часть 2 в профиле");
  part(0,"");part(0,null);part(0,"лучшая часть дня");part(0,"10 причин, 5 минут");part(0,"party 2026");part(0,"12/25/2026");part(0,"счёт 2.5/10");part(0,"Учимся 24/7");part(0,"запчасть 15");
  long day=86400;
  check(Parts.score("Как я жил в лесу часть 1",1000*day,"Как я жил в лесу часть 2",1001*day)>Parts.score("Как я жил в лесу часть 1",1000*day,"Ремонт машины часть 2",1002*day),"the same title wins");
  check(Parts.score("Как я жил в лесу часть 1",1000*day,"Ремонт машины часть 2",1040*day)<0,"another story a month later");
  check(Parts.score("Как я жил в лесу часть 1",1000*day,"Как я жил в лесу часть 2",900*day)<0,"an old second part");
  check(Parts.score("часть 1",1000*day,"часть 2",1001*day)>0&&Parts.score("часть 1",1000*day,"часть 2",1060*day)<0,"no title: only close in time");

  String[] feed=new String[2];
  check(Recent.lost(feed,0,"a")==null&&Recent.lost(feed,1,"b")==null&&Recent.lost(feed,0,"a")==null,"swiping back is not a refresh");
  Recent.lost(feed,1,"b");Recent.lost(feed,2,"c");check("c".equals(Recent.lost(feed,0,"x")),"refresh from the third page");check(Recent.lost(feed,1,"y")==null,"and on");
  feed=new String[2];Recent.lost(feed,0,"a");check("a".equals(Recent.lost(feed,0,"z")),"refresh on the first page");
  long now=1_800_000_000_000L;
  check("12345".equals(Recent.before("12345:"+(now-60000),"777",now)),"closed a minute ago");
  check(Recent.before("12345:"+(now-60000),"12345",now)==null&&Recent.before("12345:"+(now-3*3600000L),"777",now)==null&&Recent.before("","1",now)==null&&Recent.before("x:y","1",now)==null,"same clip, too old, broken");
  for(int i=0;i<40;i++)Recent.add(new WatchHistory.Item(""+i,"","",i));Recent.add(new WatchHistory.Item("20","","",99));
  check(Recent.list().size()==30&&Recent.list().get(0).id.equals("20")&&Recent.list().get(1).id.equals("39")&&!Recent.has("9"),"last 30, newest first");

  Controls.Press p=new Controls.Press();
  check(p.take(false,true,0,true)==Controls.EAT&&p.take(false,false,0,false)==Controls.NEXT,"volume down");
  check(p.take(true,true,0,true)==Controls.EAT&&p.take(true,false,0,false)==Controls.BACK,"volume up");
  check(p.take(true,true,0,true)==Controls.EAT&&p.take(true,true,1,false)==Controls.PASS&&p.take(true,false,0,false)==Controls.PASS,"holding changes the volume");
  check(p.take(true,true,0,false)==Controls.PASS&&p.take(true,false,0,false)==Controls.PASS,"outside the feed");

  check(VideoText.clean("| Как собрать ПК\n~ .\na b\n— Шаг 1: блок питания |\n%$#1").equals("Как собрать ПК\nШаг 1: блок питания"),"noise "+VideoText.clean("| Как собрать ПК\n~ .\na b\n— Шаг 1: блок питания |\n%$#1"));
  check(VideoText.clean("ge\ngor\nee\nVPN\n500 р\nон и она\nда").equals("VPN\n500 р\nон и она")||VideoText.clean("ge\ngor\nee\nVPN\n500 р\nда").equals("VPN\n500 р"),"short noise "+VideoText.clean("ge\ngor\nee\nVPN\n500 р\nда"));
  check(VideoText.plain("WEBVTT\n\n00:00:00.000 --> 00:00:01.000\nПривет всем.\n\n00:00:01.000 --> 00:00:02.000\n<c>Сегодня</c> готовим\n\n00:00:02.000 --> 00:00:03.000\nСегодня готовим\n\n00:00:03.000 --> 00:00:04.000\nборщ").equals("Привет всем.\nСегодня готовим борщ"),"subtitles");
  check(VideoText.plain("").isEmpty()&&VideoText.plain(null).isEmpty(),"no subtitles");

  check(Cover.similar("Забери 500 рублей в боте","Заб3ри 500 рублей в боте")&&!Cover.similar("Забери 500 рублей","Как я ездил в лес"),"OCR variants");
  List<Cover.Line> f=Arrays.asList(line("Как я жил в лесу",.1f),line("Забери бонус 500 рублей",.5f),line("переходи в бот @luckybot",.54f),line("и тут медведь",.8f)),s=Arrays.asList(line("Как я жил в лесу",.1f),line("Забери бонус 500 рублей",.5f),line("переходи в бот @luckybot",.54f),line("а я убежал",.8f));
  Cover.Line offer=Cover.offer(Cover.persistent(f,s));check(Cover.persistent(f,s).size()==3&&offer!=null&&offer.t>.49f&&offer.b<.58f,"only the banner, the title stays");
  check(Cover.offer(Cover.persistent(Arrays.asList(line("Как я жил в лесу",.1f)),Arrays.asList(line("Как я жил в лесу",.1f))))==null,"a title alone is not an ad");
  List<byte[]> cells=new ArrayList<>();List<Double> times=new ArrayList<>();for(int i=0;i<80;i++){cells.add(grid(i,15,19));times.add(i*.25);}
  check(Cover.count(Cover.still(cells))==5*OverlayScan.GX,"still cells are the banner");
  Cover.Area area=Cover.standing(f,s,cells,times,24,56,20000);
  check(area!=null&&area.start==0&&area.end==20000&&Math.abs(area.t-15/32f)<.02f&&Math.abs(area.b-20/32f)<.02f,"whole clip, whole plate "+(area==null?"none":area.t+" "+area.b+" "+area.start+" "+area.end));
  for(int i=0;i<80;i++)if(i<20||i>44)cells.set(i,grid(i,40,40));
  check(Cover.standing(f,s,cells,times,24,40,20000)==null,"a banner for a third of the clip is skipped, not covered");
  check(!new Cover.Area(0,1000,0,.1f,1,.9f,"").valid(),"never covers most of the frame");
  check(Cover.best(Arrays.asList(new Cover.Line("мусор",.1f,.5f,.9f,.53f,40),new Cover.Line("текст",.1f,.5f,.9f,.53f,90),line("ниже",.7f))).size()==2,"the surest reading");
  check(LocalEvidence.overlayOffer("ЗАМУРОВАТЬ \\ a a4 що DASTSKIN ЧТО ТУДА")&&LocalEvidence.overlayOffer("Ищи в Telegram @PEPEUPx Подарок дня за подписку"),"banners from the reports");
  check(!LocalEvidence.overlayOffer("SHOWCASE 2026")&&!LocalEvidence.overlayOffer("NIKON RAINDROP test")&&!LocalEvidence.overlayOffer("подписывайся на мой телеграм")&&!LocalEvidence.overlayOffer("подарок маме")&&!LocalEvidence.overlayOffer("new skin and case"),"ordinary words");
  int[][] px=new int[4][Cover.EW*Cover.EH];Random rnd=new Random(7);for(int k=0;k<4;k++)for(int y=0;y<Cover.EH;y++)for(int x=0;x<Cover.EW;x++){int v=y<46&&k!=2?230:40+k*10+rnd.nextInt(6);px[k][y*Cover.EW+x]=v<<16|v<<8|v;}
  boolean[] edges=Cover.edges(px);check(edges[46]&&!edges[60]&&Cover.deepest(edges,true)==0&&Cover.deepest(edges,false)>.14f,"the edge stands in three frames of four");
  Cover.Area top=Cover.strip(Arrays.asList(line("АМАЗИНГ ОНЛАЙН",.05f),line("ВЗРОСЛЫЕ ИГРОКИ",.03f),line("БОЛЬШОЙ ВЫБОР РОЛЕЙ",.1f)),edges,false,42200);
  check(top!=null&&top.valid()&&top.t==0&&top.l==0&&top.r==1&&top.b>.14f&&top.b<.16f&&top.end==42200,"a changing sponsor strip");
  check(Cover.sponsor("’. нии ум ВЗРОСЛЫЕ ИГРОКИ К И ГОЛОСОВОЙ ЧАТ О с")&&Cover.sponsor("ПЛАТНАЯ BEC! АМАЗИНГ nw ОНЛАИН о 4"),"as read on the tablet");
  check(!Cover.sponsor("скачай потом")&&!Cover.sponsor("Бесплатная медицина")&&!Cover.sponsor("НОВЫЙ СОСТАВ ФАЛЬКОНС ИМБА!")&&!Cover.sponsor("МЭДЖИКС ВЗЯЛ МЫШКУ ДОНКА"),"headers of ordinary clips");
  check(Cover.strip(Arrays.asList(line("Топ 3 смешных моментов",.05f)),edges,false,42200)==null,"a header is not an ad");
  check(Cover.strip(Arrays.asList(line("АМАЗИНГ ОНЛАЙН",.05f)),new boolean[Cover.EH],false,42200)==null,"no edge, no strip");
  check(Updater.NOTES_BUILD==50&&Updater.shouldShowNotes(45,Updater.NOTES_BUILD)&&Updater.shouldShowNotes(49,Updater.NOTES_BUILD)&&!Updater.shouldShowNotes(50,Updater.NOTES_BUILD),"the new notes are shown once");
  System.out.println("V48 "+n+" checks");
 }
}

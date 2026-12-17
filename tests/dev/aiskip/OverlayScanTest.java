package dev.aiskip;

import java.nio.ByteBuffer;

/** On-device overlay detector: offer lexicon on real OCR output, frame skipping, visit counter wording. */
public final class OverlayScanTest {
 static int checks;static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}

 static ByteBuffer annexB(int... nalHeaders){
  ByteBuffer b=ByteBuffer.allocate(nalHeaders.length*12);
  for(int h:nalHeaders){b.put((byte)0).put((byte)0).put((byte)0).put((byte)1).put((byte)h).put(new byte[7]);}
  b.flip();return b;
 }
 static ByteBuffer avcc(int nalHeader){ByteBuffer b=ByteBuffer.allocate(12);b.putInt(8).put((byte)nalHeader).put(new byte[7]);b.flip();return b;}

 static byte[] stsd(String entry){byte[] b=new byte[40];byte[] tag="stsd".getBytes();System.arraycopy(tag,0,b,8,4);b[15]=1;b[19]=24;System.arraycopy(entry.getBytes(),0,b,24,4);return b;}

 public static void main(String[] args){
  // OCR text read on the tablet from the two videos sent by users and the regression set
  check(LocalEvidence.overlayOffer("Ла | | owe Забрать деньги nd =~ =e ee СХ 16 ® Ozon Wildberries Alisa Al Yandex - - же Забери легкие 500 рублей ТГК: HomeUpp y"),"marketplace cashback banner");
  check(LocalEvidence.overlayOffer(". Ozon Wildberries Telegram Заберы В\" И Е ЕЕ. | Г 28868 Ozon Wildberries Telegram Alisa Al Yandex ee te"),"store list alone");
  check(LocalEvidence.overlayOffer("Uj 7 nEPEY ET кликнУул и взял на Gggsel = 3 и взял на кКликнУл Gggsel"),"sticker: clicked and took it on a store");
  check(LocalEvidence.overlayOffer("$ ТЫся НАХУЙ ТЫСЯЧУ ПРОБЛЕМ— 4 ЕСТЬ «ГЛУШИЛКА VPN» 48"),"quoted VPN product name");
  check(LocalEvidence.overlayOffer("В ОДИН ТАП MUMU VPN Убедись в деле - Переходи в ТГ $ @mumuvpn_bot"),"known VPN bot banner");
  check(!LocalEvidence.overlayOffer("ВИКУ ПОХОРОНИЛИ В СУББОТУ 16:20 al 26 участников 9 ноября Вика кто не спит? 03:00 Артём вышел из чата $"),"chat screenshot in a story");
  check(!LocalEvidence.overlayOffer("ПРОДОЛЖЕНИЕ СЛЕДУЕТ BATA . СЕРИЯ 7 Подпишись, чтобы не пропустить"),"episode end card");
  check(!LocalEvidence.overlayOffer("БАТЯ . СЕРИЯ 6"),"episode title");
  check(!LocalEvidence.overlayOffer("я включил vpn и смотрю видео"),"VPN mentioned in a subtitle");
  check(!LocalEvidence.overlayOffer("тогда надо ехать за рулем ты ладно держись"),"dialogue subtitles");
  check(LocalEvidence.overlayOffer("ЕСО ия красота СВОБОДА {1% [МУМО VPN | VPN ЕЕ И"),"OCR-garbled VPN logo");
  check(!LocalEvidence.overlayOffer("ЧТО ТАКОЕ VPN И ЗАЧЕМ ОН НУЖЕН"),"VPN explainer title");
  check(!LocalEvidence.overlayOffer("ЛУЧШИЙ VPN 2026 обзор"),"review title without a product");
  check(!LocalEvidence.overlayOffer(null),"no OCR text");

  // non-reference frames: HEVC TRAIL_N (type 0) is droppable, TRAIL_R (type 1) and IDR are not
  check(OverlayScan.droppable(annexB(0<<1),12,true),"HEVC TRAIL_N in Annex-B");
  check(!OverlayScan.droppable(annexB(1<<1),12,true),"HEVC TRAIL_R is a reference");
  check(OverlayScan.droppable(annexB(32<<1,0<<1),24,true),"parameter sets before a picture are skipped, picture decides");
  check(!OverlayScan.droppable(annexB(19<<1),12,true),"HEVC IDR");
  check(OverlayScan.droppable(annexB(0x01),12,false),"H.264 slice with nal_ref_idc 0");
  check(!OverlayScan.droppable(annexB(0x41),12,false),"H.264 reference slice");
  check(!OverlayScan.droppable(annexB(0x65),12,false),"H.264 IDR");
  check(OverlayScan.droppable(avcc(0x01),12,false),"length-prefixed H.264 non-reference");
  check(!OverlayScan.droppable(avcc(0x41),12,false),"length-prefixed H.264 reference");

  check(OverlayScan.hint("@mumuvpn_bot")&&OverlayScan.hint("500 руб")&&!OverlayScan.hint("серия 7"),"OCR hint words");


  // TikTok's own ByteVC2 cache entries are not decodable here and must make the mod download a regular variant
  check(CacheMedia.unsupportedEntry(stsd("bvc2")).equals("bvc2"),"ByteVC2 cache entry rejected");
  check(CacheMedia.unsupportedEntry(stsd("hvc1"))==null&&CacheMedia.unsupportedEntry(stsd("avc1"))==null&&CacheMedia.unsupportedEntry(stsd("mp4a"))==null,"standard entries accepted");

  I18n.testOverride=true;
  check(ProfileViews.visitsText(1).equals("1 раз")&&ProfileViews.visitsText(3).equals("3 раза")&&ProfileViews.visitsText(5).equals("5 раз")&&ProfileViews.visitsText(12).equals("12 раз")&&ProfileViews.visitsText(22).equals("22 раза"),"Russian visit plurals");
  check(ProfileViews.guestText(3).equals("Заходит в твой профиль уже 3 раза")&&ProfileViews.guestText(5).equals("Заходит в твой профиль уже 5 раз"),"guest notification RU");
  I18n.testOverride=false;
  check(ProfileViews.guestText(4).equals("Visited your profile 4 times"),"guest notification EN");
  check(ProfileViews.visitsText(1).equals("1 visit")&&ProfileViews.visitsText(4).equals("4 visits"),"English visit plurals");
  java.util.Calendar at=java.util.Calendar.getInstance();at.set(2026,11,15,9,5,0);long t=at.getTimeInMillis();
  check(ActiveTime.clock(t,true).equals("9:05")&&ActiveTime.clock(t,false).equals("9:05 AM"),"active clock 24h/12h");
  at.set(2026,11,15,0,30,0);check(ActiveTime.clock(at.getTimeInMillis(),false).equals("12:30 AM"),"active clock midnight");
  check(ActiveTime.label("14:32",false,true).equals("В сети в 14:32")&&ActiveTime.label("23:10",true,true).equals("В сети вчера в 23:10")&&ActiveTime.label("2:05 PM",true,false).equals("Active yesterday at 2:05 PM"),"active labels");
  check(Power.decide(15,false,20)&&Power.decide(20,false,20)&&!Power.decide(21,false,20)&&!Power.decide(5,true,20)&&!Power.decide(-1,false,20),"battery saver rule");
  check(SkipStats.duration(8040000,true).equals("2 ч 14 мин")&&SkipStats.duration(840000,true).equals("14 мин")&&SkipStats.duration(45000,false).equals("45 s")&&SkipStats.duration(-5,true).equals("0 с"),"skip stats duration");
  check("fraspix1".equals(Badges.handleOf(" @FraSpix1 "))&&Badges.handleOf("fraspix1")==null&&Badges.handleOf("@fraspix1  ◆ автор FraxTok")==null&&"◆ автор FraxTok".equals(Badges.label("dev",true))&&Badges.label("<b>x</b>",true)==null,"badge handle and label");
  long now=1800000000L;check(LikeGuard.ask(1,0,false,now-40*86400L,now,30)&&!LikeGuard.ask(0,0,false,now-400*86400L,now,30)&&LikeGuard.ask(0,0,true,now-31*86400L,now,30)&&!LikeGuard.ask(2,1,false,now-5*86400L,now,30)&&"тест".equals(Notes.clean("  тест\n"))&&Notes.clean(new String(new char[99]).replace((char)0,(char)120)).length()==Notes.MAX,"like guard rule and note cleaning");
  check(ChatLock.valid("1234")&&!ChatLock.valid("12a4")&&!ChatLock.valid("123")&&ChatLock.hash("s","1234").equals(ChatLock.hash("s","1234"))&&!ChatLock.hash("s","1234").equals(ChatLock.hash("t","1234"))&&ChatLock.locked(10000000L)==(ChatLock.unlockedAt==0||true),"chat lock pin rules");
  {long me=1,h=3600000L;java.util.List<long[]> m=new java.util.ArrayList<>();m.add(new long[]{1,0});m.add(new long[]{2,60000});m.add(new long[]{1,180000});m.add(new long[]{2,10*h});ChatStats.Result r=ChatStats.compute(m,me);check(r.mine==2&&r.theirs==2&&r.starts==2&&r.startedByMe==1&&r.myReplies==1&&r.myReplySum==120000&&r.theirReplies==1&&r.theirReplySum==60000&&"@a".equals(ChatStats.partner("0:1:5000:9000",9000,java.util.Collections.singletonMap(5000L,"@a"))),"chat stats");}
  check("hi".equals(ChatExport.label(7,"{\"text\":\"hi\",\"aweType\":700}"))&&ChatExport.esc("<a&\"").equals("&lt;a&amp;&quot;")&&ChatExport.label(17,"").startsWith("[")&&ChatExport.CONV.matcher("x 0:1:12:34 y").find(),"chat export");
  I18n.testOverride=null;
  System.out.println("PASS: "+checks+" overlay detector checks");
 }
}

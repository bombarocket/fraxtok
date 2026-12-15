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
  I18n.testOverride=false;
  check(ProfileViews.visitsText(1).equals("1 visit")&&ProfileViews.visitsText(4).equals("4 visits"),"English visit plurals");
  I18n.testOverride=null;
  System.out.println("PASS: "+checks+" overlay detector checks");
 }
}

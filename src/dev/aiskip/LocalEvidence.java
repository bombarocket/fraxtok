package dev.aiskip;
import java.text.Normalizer;import java.util.Locale;
/** OCR is untrusted content. Only literal commercial markers are inspected. */
public final class LocalEvidence {
 public static boolean productHint(String text){String s=compact(text);return s.contains("natriavpn")||s.contains("mumuvpn")||s.contains("luxervpn")||s.contains("springvpn")||s.contains("pringlesvpn")||s.contains("rubup")||s.contains("rubapp")||s.contains("рубапп")||s.contains("кейс")||s.contains("case")||s.contains("скин")||s.contains("skin")||s.contains("подар")||s.contains("промокод")||s.contains("promo")||s.contains("ggsel")||junkService(s)||(s.contains("vpn")||s.contains("впн"))&&(s.contains("бот")||s.contains("bot")||s.contains("telegram")||s.contains("телеграм")||s.contains("тг")||s.contains("месяц"));}
 /** Generic junk-ad services: case/drop sites, gambling, crypto/earning, donate shops, marketplaces. No brand list. */
 static boolean junkService(String s){return s.contains("дроп")||s.contains("drop")||s.contains("казино")||s.contains("casino")||s.contains("слот")||s.contains("slots")||s.contains("ставк")||s.contains("фриспин")||s.contains("freespin")||s.contains("крипт")||s.contains("crypto")||s.contains("airdrop")||s.contains("аирдроп")||s.contains("донат")||s.contains("робукс")||s.contains("robux")||s.contains("артикул")||s.contains("займ")||s.contains("upgrade")||s.contains("апгрейд");}
 static boolean junkAction(String s){return s.contains("играт")||s.contains("играй")||s.contains("крутит")||s.contains("крути")||s.contains("регистр")||s.contains("получит")||s.contains("скачат")||s.contains("скачай")||s.contains("установ")||s.contains("перейти")||s.contains("заходи")||s.contains("испытай")||s.contains("депозит")||s.contains("промокод")||s.contains("бесплат")||s.contains("заработ")||s.contains("вывод")||s.contains("пополн");}
 private static String compact(String text){return Normalizer.normalize(text==null?"":text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^a-zа-яё0-9]","");}
 public static boolean knownVpnBanner(String text){return known(text,false);}
 /** strictOnly: OCR noise ($, digits, "бот" inside words) must not satisfy the generic cloud-evidence fallback. */
 static boolean known(String text,boolean strictOnly){
  if(text==null||text.trim().isEmpty())return false;
  String normalized=Normalizer.normalize(text,Normalizer.Form.NFKC).replace('\n',' ').replaceAll("\\s+"," ").trim();
  String compact=compact(normalized);
  boolean product=compact.contains("mumuvpn")||compact.contains("muvpnbot")||compact.contains("umuvpnbot")||compact.contains("luxervpn")||compact.contains("luxervpnbot")||compact.contains("springvpn")||compact.contains("pringlesvpn");
  boolean offer=compact.contains("переход")||compact.contains("убедись")||compact.contains("telegram")||compact.contains("телеграм")||compact.contains("ссылка")||compact.contains("ищи")||compact.contains("месяц");
  boolean natria=compact.contains("natria")&&compact.contains("vpn")&&(offer||compact.contains("когдаобычный")&&(compact.contains("несправ")||compact.contains("vpnуже")));
  boolean app=(compact.contains("rubapp")||compact.contains("рубапп")||compact.contains("rubup"))&&(offer||compact.contains("скача")||compact.contains("установ")||compact.contains("промокод")||compact.contains("заработ")||compact.contains("вывод")||compact.contains("улучш")||compact.contains("открыт")||compact.contains("бесплат"));
  boolean promo=compact.contains("промокод")&&(compact.contains("скидк")||compact.contains("бонус")||compact.contains("рубл")||compact.contains("покупк")||compact.contains("пополн"));
  boolean genericService=(compact.contains("vpn")||compact.contains("впн")||compact.contains("бот")||compact.contains("кейс")||compact.contains("скин")||compact.contains("skin")&&!compact.contains("skincare")||compact.contains("маркетплейс")||compact.contains("любойсайт")||junkService(compact))&&(compact.contains("переход")&&compact.contains("бот")||compact.contains("открыт")||compact.contains("улучш")||compact.contains("забрат")||compact.contains("забира")||compact.contains("вложит")||compact.contains("бонус")||compact.contains("месяц")||junkAction(compact)||compact.contains("бесплат")&&(compact.contains("telegram")||compact.contains("телеграм")||compact.contains("шапк")||compact.contains("профил")||compact.contains("описан")));
  return product&&offer||natria||app||promo||genericService||!strictOnly&&OfferProof.explicit(normalized);
 }
 private static final String[] STORES={"ozon","wildberries","telegram","yandex","яндекс","aliexpress","avito","авито","googleplay","appstore","rustore","сбер","тинькоф","alisaai"};
 private static final java.util.regex.Pattern BRAND=java.util.regex.Pattern.compile("(?<![a-z])[a-z][a-z0-9]{3,14}(?![a-z])");
 private static final java.util.Set<String> PLAIN=new java.util.HashSet<>(java.util.Arrays.asList("the","this","that","with","from","your","have","what","when","video","like","love","tiktok","follow","part","series","story","home","free","more","next","soon","please","subscribe"));
 private static final java.util.regex.Pattern PRICE=java.util.regex.Pattern.compile("(?iu)[0-9]{2,}\\s*(?:₽|руб|р\\b|rub)");
 /** Overlay bands found by OverlayScan: money/CTA offers, or a named service with a "clicked and got it" pitch. Subscribe/follow requests alone never count. */
 static final java.util.regex.Pattern QUOTED_VPN=java.util.regex.Pattern.compile("[«\"“]\\s*[a-zа-яё]{4,16}\\s+(?:vpn|впн)\\s*[»\"”]");
 static final java.util.regex.Pattern LOGO_VPN=java.util.regex.Pattern.compile("(?<![\\p{L}])([A-ZА-ЯЁ]{4,12})\\s+VPN\\b");
 private static final java.util.Set<String> NOT_A_NAME=new java.util.HashSet<>(java.util.Arrays.asList("ЛУЧШИЙ","БЕСПЛАТНЫЙ","ОБЫЧНЫЙ","ЛЮБОЙ","ЭТОТ","ТВОЙ","СВОЙ","МОЙ","ЧЕРЕЗ","НУЖЕН","ВКЛЮЧИ","ВКЛЮЧИЛ","ВКЛЮЧАЙ","ВЫКЛЮЧИ","БЕЗ","FREE","BEST","YOUR","WITH","FAST","ТОП","НОВЫЙ","ПЛАТНЫЙ","КАКОЙ","ТАКОЙ","ПРОСТО","ДАЖЕ","ПРОСТОЙ","ТАКОЕ","ЗАЧЕМ","ПОЧЕМУ","ВКЛЮЧЕННЫЙ","ВКЛЮЧЁННЫЙ","ХОРОШИЙ"));
 /** A word in capitals right before "VPN" on an overlay that popped up is a product logo ("MUMU VPN", OCR-garbled "МУМО VPN"). */
 static boolean logoVpn(String text){java.util.regex.Matcher m=LOGO_VPN.matcher(text);while(m.find())if(!NOT_A_NAME.contains(m.group(1)))return true;return false;}
 /** A skin or case site's logo on its own: one word in capitals ("DASTSKIN"). */
 private static final java.util.regex.Pattern LOGO_SKIN=java.util.regex.Pattern.compile("(?<![\\p{L}0-9])(?!SHOW|LOWER|UPPER|SUIT|BRIEF|STAIR|BOOK|NUT|BACK|RAIN|AIR|TEAR|GUM|DEW|BEAR|DEER|SNAKE|SHEEP|FORE|PIG|BUCK|OIL)[A-Z]{3,12}(?:SKINS?|CASES?|DROP)(?![\\p{L}0-9])");
 /** The address alone is the whole pitch of a case, skin or betting site ("bee-case.gg"). */
 static final java.util.regex.Pattern JUNK_DOMAIN=java.util.regex.Pattern.compile("(?iu)(?<![a-z0-9])(?!showcase|alphabet)[a-z0-9-]*(?:case|drop|skin|casino|slots|upgrade|(?:bet(?![a-z])))[a-z0-9-]*\\s?[.,]\\s?(?:gg|com|ru|net|org|pro|io|bet|win|fun|top|xyz|site|online)(?![a-z])");
 /** The call "установи", not the ordinary button or verb "установить". */
 private static final java.util.regex.Pattern INSTALL=java.util.regex.Pattern.compile("установи(?!т|л|м|в)");
 /** "Install" next to a repository or a command line is a lesson, not an ad. */
 private static final java.util.regex.Pattern CODE=java.util.regex.Pattern.compile("github|gitlab|claude|colab|python|npm|pip |docker|терминал|репозитор");
 public static boolean overlayOffer(String text){
  if(text==null||text.trim().length()<5)return false;
  if(known(text,true)||JUNK_DOMAIN.matcher(text).find())return true;
  String low=Normalizer.normalize(text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT),s=compact(text);
  boolean money=PRICE.matcher(low).find()||s.contains("рубл")||s.contains("деньг")||s.contains("бонус")||s.contains("кэшб")||s.contains("кешб")||s.contains("скидк")||s.contains("промокод")||s.contains("бесплатн")||s.contains("cashback")||s.contains("bonus");
  boolean take=s.contains("забер")||s.contains("забрат")||s.contains("забир")||s.contains("получи")||s.contains("получа")||s.contains("выигр")||s.contains("вывод")||s.contains("заработ")||s.contains("дарим")||s.contains("claim");
  boolean click=s.contains("кликн")||s.contains("взялна")||s.contains("взялана")||s.contains("купилна")||s.contains("заказална")||s.contains("скачай")||INSTALL.matcher(s).find()&&!CODE.matcher(low).find()||s.contains("переходи")||s.contains("жмина")||s.contains("нажмина")||s.contains("заходина")||s.contains("регистрируй");
  int stores=0;for(String store:STORES)if(s.contains(store))stores++;
  boolean brand=false;java.util.regex.Matcher m=BRAND.matcher(low);while(m.find())if(!PLAIN.contains(m.group())){brand=true;break;}
  boolean namedVpn=QUOTED_VPN.matcher(low).find()||s.contains("глушилкаvpn")||logoVpn(Normalizer.normalize(text,Normalizer.Form.NFKC));
  // A key shop's name next to what it sells is its sticker, even when the "clicked and took it" line was not read.
  boolean shop=s.contains("ggsel")&&(s.contains("распродаж")||s.contains("подписк")||s.contains("донат")||s.contains("софт")||s.contains("игры")||s.contains("взял"));
  // A present for subscribing to a Telegram channel is a paid insert; a bare "subscribe" is not.
  boolean gift=s.contains("подар")&&s.contains("подписк")&&(s.contains("telegram")||s.contains("телеграм"));
  return namedVpn||shop||gift||LOGO_SKIN.matcher(Normalizer.normalize(text,Normalizer.Form.NFKC)).find()||money&&take||click&&(brand||money)||stores>=3||stores>=2&&(money||take||click);
 }
}

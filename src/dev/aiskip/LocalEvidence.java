package dev.aiskip;
import java.text.Normalizer;import java.util.Locale;
/** OCR is untrusted content. Only literal commercial markers are inspected. */
public final class LocalEvidence {
 public static boolean productHint(String text){String s=compact(text);return s.contains("natriavpn")||s.contains("mumuvpn")||s.contains("luxervpn")||s.contains("springvpn")||s.contains("pringlesvpn")||s.contains("rubup")||s.contains("rubapp")||s.contains("рубапп")||s.contains("кейс")||s.contains("case")||s.contains("скин")||s.contains("skin")||s.contains("подар")||s.contains("промокод")||s.contains("promo")||s.contains("ggsel")||(s.contains("vpn")||s.contains("впн"))&&(s.contains("бот")||s.contains("bot")||s.contains("telegram")||s.contains("телеграм")||s.contains("тг")||s.contains("месяц"));}
 private static String compact(String text){return Normalizer.normalize(text==null?"":text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^a-zа-яё0-9]","");}
 public static boolean knownVpnBanner(String text){
  if(text==null||text.trim().isEmpty())return false;
  String normalized=Normalizer.normalize(text,Normalizer.Form.NFKC).replace('\n',' ').replaceAll("\\s+"," ").trim();
  String compact=compact(normalized);
  boolean product=compact.contains("mumuvpn")||compact.contains("muvpnbot")||compact.contains("umuvpnbot")||compact.contains("luxervpn")||compact.contains("luxervpnbot")||compact.contains("springvpn")||compact.contains("pringlesvpn");
  boolean offer=compact.contains("переход")||compact.contains("убедись")||compact.contains("telegram")||compact.contains("телеграм")||compact.contains("ссылка")||compact.contains("ищи")||compact.contains("месяц");
  boolean natria=compact.contains("natria")&&compact.contains("vpn")&&(offer||compact.contains("когдаобычный")&&(compact.contains("несправ")||compact.contains("vpnуже")));
  boolean app=(compact.contains("rubapp")||compact.contains("рубапп")||compact.contains("rubup"))&&(offer||compact.contains("скача")||compact.contains("установ")||compact.contains("промокод")||compact.contains("заработ")||compact.contains("вывод")||compact.contains("улучш")||compact.contains("открыт")||compact.contains("бесплат"));
  boolean promo=compact.contains("промокод")&&(compact.contains("скидк")||compact.contains("бонус")||compact.contains("рубл")||compact.contains("покупк")||compact.contains("пополн"));
  boolean genericService=(compact.contains("vpn")||compact.contains("впн")||compact.contains("бот")||compact.contains("кейс")||compact.contains("скин")||compact.contains("маркетплейс")||compact.contains("любойсайт"))&&(compact.contains("переход")&&compact.contains("бот")||compact.contains("открыт")||compact.contains("улучш")||compact.contains("забрат")||compact.contains("забира")||compact.contains("вложит")||compact.contains("бонус")||compact.contains("месяц")||compact.contains("бесплат")&&(compact.contains("telegram")||compact.contains("телеграм")||compact.contains("шапк")||compact.contains("профил")||compact.contains("описан")));
  return product&&offer||natria||app||promo||genericService||OfferProof.explicit(normalized);
 }
}

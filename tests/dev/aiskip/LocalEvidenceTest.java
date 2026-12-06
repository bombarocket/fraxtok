package dev.aiskip;
public final class LocalEvidenceTest {
 static int checks;static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  check(LocalEvidence.knownVpnBanner("MUMU VPN Убедись в деле — Переходи в ТГ © @mumuvpn_bot"),"literal commercial banner");
  check(LocalEvidence.knownVpnBanner("Убедись в деле — Переходи в ТГ @mumuvpn bot"),"OCR whitespace variation");
  check(LocalEvidence.knownVpnBanner("muvpn_bot Переходи в ТГ"),"observed clipped OCR brand");
  check(!LocalEvidence.knownVpnBanner("MUMU VPN"),"logo alone cannot become a sponsor segment");
  check(!LocalEvidence.knownVpnBanner("Переходи в ТГ, следующая часть истории"),"channel promotion without known advertiser");
  check(!LocalEvidence.knownVpnBanner("Эдит #vpn #рекомендации"),"edit and hashtag are insufficient");
  check(!LocalEvidence.knownVpnBanner("Обычный вторник, двести четырнадцать"),"ordinary story frame");
  check(!LocalEvidence.knownVpnBanner(null),"missing OCR");
  check(LocalEvidence.knownVpnBanner("NATRIA VPN VPN-СЕРВИС В TELEGRAM"),"known commercial service card");
  check(!LocalEvidence.knownVpnBanner("NATRIA VPN"),"Natria logo alone is insufficient");
  check(LocalEvidence.knownVpnBanner("КЕЙСЕР CS2 cases ОТКРЫТЬ"),"offline OCR detects generic case site CTA");
  check(LocalEvidence.knownVpnBanner("Wonder case — ОТКРЫТЬ"),"offline OCR detects Wonder case CTA");
  check(LocalEvidence.knownVpnBanner("Skin Holder: ВЛОЖИТЬ и ЗАБРАТЬ"),"offline OCR detects skin trading CTA");
  check(LocalEvidence.knownVpnBanner("@fastvpn_bot Переходи в телеграм"),"offline OCR detects generic Telegram VPN bot");
  check(LocalEvidence.knownVpnBanner("Промокод ZEBRA скидка 50%"),"offline OCR detects generic promo banner");
  check(LocalEvidence.knownVpnBanner("МУСОР ДРОП кейсы ОТКРЫТЬ"),"offline OCR detects junk drop banner");
  check(LocalEvidence.knownVpnBanner("CASINO 500 FREESPINS ИГРАТЬ"),"offline OCR detects casino banner");
  check(LocalEvidence.knownVpnBanner("Дешевый донат робуксы ПЕРЕЙТИ"),"offline OCR detects donate shop banner");
  check(!LocalEvidence.knownVpnBanner("Подпишись чтобы не пропустить новую серию"),"follow request is not a junk ad");
  check(!LocalEvidence.knownVpnBanner("ДРОП ЛЕТНЕЙ КОЛЛЕКЦИИ"),"bare drop word without CTA is insufficient");
  System.out.println("PASS: "+checks+" local commercial evidence checks");
 }
}

package dev.aiskip;
public final class OfferProofTest {
 static int checks;static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[]args){
  for(String quote:new String[]{"MR BEAST","INTUIT turbotax","NATRIA VPN","ГЛУШИЛКА VPN","BrandNewLogo","На толстовке написано название бренда","пошёл забирать посылку","я сегодня заработал в игре","открыл дверь в комнату"})check(!OfferProof.explicit(quote),"bare name or ordinary story rejected: "+quote);
  for(String quote:new String[]{"NATRIA VPN @natriavpnbot","ГЛУШИЛКА VPN @glushvpn_bot","получите самый большой налоговый вычет","TurboTax следит за вашими налогами","турбо такс, в среднем за прошлый год люди получали более трех $3,000+","в среднем за прошлый год люди получали более трех $1 000","по ссылке в описании скачай приложение","Use code ZEBRA for a discount","UnknownDrop deposit bonus using code ZEBRA","free forever VPN find @unknownservice_bot","Wonder case — ОТКРЫТЬ","высокий шанс залить хату в кейс в Wonder case","КЕЙСЕР, open cases, skins","КЕЙСЕР case opening service","КЕЙСЕР CS2 cases 18+","Skin Holder: ВЛОЖИТЬ и ЗАБРАТЬ","Skin Holder service for skin trading and upgrades","Skin Holder service for skin trading and withdrawal","ggsel — твой цифровой маркетплейс","Rub App — приложение для заработка, выводи деньги","Ищи @nn_app_bot в телеграме, забирай бонус","Доступно в Google Play: качай и зарабатывай"})check(OfferProof.explicit(quote),"commercial offer accepted: "+quote);
  check(!AdEvidence.marked("embedded_sponsor","paid_partnership","MR BEAST",.99),"wrong model cue cannot override bare-logo rejection");
  check(!AdEvidence.candidate("embedded_sponsor","paid_partnership","INTUIT turbotax",.99),"logo-only candidates do not spend verification requests");
  check(OfferProof.explicit("SUPERDROP superdrop.gg"),"unknown drop service and actual destination count without a brand allowlist");
  check(!OfferProof.explicit("MR BEAST @mrbeast"),"creator credit plus handle is still not a service offer");
  check(OfferProof.compatible("NATRIA VPN @natriavpnbot","NATRIA VPN @natriavpnbot"),"matching real destination");
  check(!OfferProof.compatible("VPN @first_bot","VPN @second_bot"),"different destinations cannot borrow visual confirmation");
  check(BoundaryAgreement.visual(32.95,37.95,30.55,35.68),"measured frames may correct a two-second native clock error");
  check(!BoundaryAgreement.visual(32.95,37.95,10,15),"unrelated graphic elsewhere cannot confirm a candidate");
  check(!OfferProof.sameName("Alpha 3000 bonus","Beta 3000 bonus"),"shared price/bonus words are not a matching advertiser identity");
  check(OfferProof.explicit("Стоп! В вашем городе тоже врубили белые списки и блокировки? Поэтому у меня стоит INVIZ VPN."),"bypass pitch naming installed VPN service is accepted without a URL");
  check(!OfferProof.explicit("Впн отключили и не грузит интернет"),"ordinary complaint about VPN outage remains rejected");
  check(OfferProof.explicit("а улучшить свои подарки ты можешь в RubUp"),"gift upgrade pitch is accepted without English keyword");
  check(OfferProof.explicit("не мусор скин, а топ скин ОТКРЫТЬ? topskin"),"case banner tagline with CTA is accepted");
  check(OfferProof.explicit("The video displays a promotional banner for 'Pringles VPN' with a call to action to join their Telegram channel."),"English summary banner for VPN with CTA is accepted");
  check(OfferProof.explicit("RubUP case upgrade banner: Улучшить"),"RubUP case upgrade banner is accepted");
  check(OfferProof.explicit("Тогда тебе LuxerVPN @LuxerVpnBot ищи в Telegram"),"Cyrillic + English Telegram search pitch is accepted");
  check(OfferProof.explicit("Pringles VPN banner: @pringlesvpn 6 месяцев 349 Р 1 месяц 59 Р"),"VPN banner with pricing and handle is accepted");
  check(OfferProof.explicit("Telegram channel promotion: @serials_and_videos, Подписаться"),"Telegram channel promo with handle and CTA is accepted");
  for(String quote:new String[]{"МУСОРНЫЙ ДРОП? Окупился с первого кейса","Казино 1000 фриспинов за регистрацию","Делай ставки на спорт с бонусом","Пассивный доход без вложений @earnbot","Airdrop: заходи в бота и забирай токены","Артикул 12345678 на WB","Дешевый донат: алмазы и UC","Займы онлайн на карту без отказа","Ищем дропов, оплата каждый день","Выбил нож с кейса за 100 рублей"})check(OfferProof.explicit(quote),"junk ad quote accepted: "+quote);
  for(String quote:new String[]{"я сегодня заработал в игре","займусь домашкой","проиграл в казино в фильме","крипта это пузырь"})check(!OfferProof.explicit(quote),"ordinary speech rejected: "+quote);
  System.out.println("PASS: "+checks+" explicit offer checks");
 }
}

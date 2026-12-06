package dev.aiskip;
import java.util.*;
public final class SpeechOffersTest {
 static int checks;
 static List<SpeechOffers.Word> words(String text){List<SpeechOffers.Word> words=new ArrayList<>();int i=0;for(String w:text.split(" ")){words.add(new SpeechOffers.Word(w,i*.25,(i+1)*.25,.9));i++;}return words;}
 static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
 static void yes(String t){check(!SpeechOffers.find(words(t)).isEmpty(),"missing literal offer: "+t);}
 static void no(String t){check(SpeechOffers.find(words(t)).isEmpty(),"false offer: "+t);}
 public static void main(String[]args){
  yes("лечить бесплатный навсегда бен одержав цветочка нет поиски телеграмма введи эти жалости точка нет и найдешь круто телега летает");
  yes("введи промокод зебра забирай бонус на баланс ссылка в описании");
  yes("скачай новую игру переходи по ссылке в описании");
  yes("закажи товар в нашем магазине ссылка в профиле");
  yes("бонус по моему промокоду на кейсы и апгрейды");
  yes("забирай бесплатные скины переходи на сайт открывай кейсы");
  yes("зарегистрируйся забирай бонус на баланс ссылка в закрепе");
  yes("установите приложение по ссылке в описании");
  yes("получите скидку по промокоду зебра в нашем магазине");
  yes("подключай крутой впн по ссылке в шапке профиля");
  yes("залетай на кейсы по ссылке в закрепе");
  yes("выбивай скины и забирай бонус на сайте");
  yes("в вашем городе тоже врубили белые списки и блокировки поэтому у меня стоит инвиз впн");
  yes("советую отличный впн в моем телеграме ссылка в профиле");
  no("бесплатный урок истории сегодня мы обсуждаем магазины и рекламу");
  no("игра очень красивая я сделал эдит с любимыми персонажами");
  no("ссылка на источник в описании это урок монтажа");
  no("не скачивай приложение по ссылке там мошенники и обещают бонус");
  no("обманули меня ввел промокод а бонус не дали переходи в комментарии обсудим");
  no("подпишись на мой телеграм ссылка в описании");
  no("впн перестал работать что делать с интернетом");
  no("промокод сгорел а в игре закончились кейсы");
  List<SpeechOffers.Word> both=words("введи промокод зебра забирай бонус ссылка в описании");int count=both.size();for(SpeechOffers.Word w:words("скачай игру бонус по ссылке в описании"))both.add(new SpeechOffers.Word(w.text,w.start+30,w.end+30,w.confidence));check(SpeechOffers.find(both).size()==2,"separate sponsors");
  List<SpeechOffers.Word> weak=words("скачай игру бонус по ссылке в описании");for(int i=0;i<weak.size();i++){SpeechOffers.Word w=weak.get(i);weak.set(i,new SpeechOffers.Word(w.text,w.start,w.end,.2));}check(SpeechOffers.find(weak).isEmpty(),"weak speech evidence");
  List<SpeechOffers.Mark> marks=SpeechOffers.find(words("обычный сюжет скачать затем бесплатный навсегда бен поиски телеграмма введи название круто сюжет продолжается"));check(!marks.isEmpty()&&marks.get(0).start>=1,"do not absorb preceding scene");check(marks.get(0).end<=3,"stop before ordinary response");
  List<SpeechOffers.Word> three=words("введи промокод альфа забирай бонус ссылка в описании");for(SpeechOffers.Word w:words("скачай игру бонус по ссылке в описании"))three.add(new SpeechOffers.Word(w.text,w.start+20,w.end+20,w.confidence));for(SpeechOffers.Word w:words("подключай впн по ссылке в шапке профиля"))three.add(new SpeechOffers.Word(w.text,w.start+45,w.end+45,w.confidence));check(SpeechOffers.find(three).size()==3,"three separate spoken sponsors in one video");
  check(SpeechOffers.find(words("введи промокод зебра забирай бонус на баланс ссылка в описании")).get(0).strong,"explicit high-confidence promo marks strong for offline auto-skip");
  String vtt=OfflineSpeech.toWebVtt(both);check(vtt.startsWith("WEBVTT")&&vtt.contains("-->")&&!Captions.slice(vtt,29,10).isEmpty(),"hidden local WebVTT slices cleanly");
  java.util.List<String> anch=VideoHints.anchors("Тг бот @luxervpnbot промокод: LUX50");
  check(!SpeechOffers.find(words("переходи в люксер впн бот и забирай бонус"),anch).isEmpty(),"fuzzy phonetic anchor match in distorted Vosk speech");
  check(!SpeechOffers.find(words("переходи в телеграм канал забирай бонус бесплатно")).isEmpty(),"3-class sliding window catches offer without brand");
  check(SpeechOffers.find(words("вчера я скачал приложение в телефон и просто смотрел видео"),anch).isEmpty(),"ordinary story with single class does not trigger");
  double[] rms=new double[60];for(int i=0;i<rms.length;i++)rms[i]=800;rms[18]=30;rms[42]=20;
  java.util.List<SpeechOffers.Mark> rawMarks=java.util.Arrays.asList(new SpeechOffers.Mark(2.2,3.8,"test",true));
  java.util.List<SpeechOffers.Mark> snapped=SpeechOffers.refineBoundaries(rawMarks,rms,0.1,6.0);
  check(Math.abs(snapped.get(0).start-1.8)<.01&&Math.abs(snapped.get(0).end-4.2)<.01,"RMS pause snaps boundaries cleanly");
  // v31: any junk ad, not only VPN.
  yes("заходи в казино по ссылке в описании и забирай фриспины");
  yes("делай ставки на спорт с нашим промокодом и получай бонус");
  yes("мусорный дроп окупился выбил нож на сайте по ссылке в профиле");
  yes("заходи на сайт открывай кейсы окупаемость сто процентов промокод в описании");
  yes("пассивный доход без вложений переходи в бота в телеграме");
  yes("тапалка аирдроп заходи в бота ссылка в шапке");
  yes("артикул в описании заказывай на вайлдберриз");
  yes("дешевый донат алмазы и робуксы на сайте по ссылке в профиле");
  yes("займы онлайн на карту без отказа переходи по ссылке");
  no("вчера в казино крутил слоты и проиграл все деньги");
  no("я открыл кейс и выпал нож как же я рад");
  no("мой друг говорит что крипта это пузырь");
  no("купил кроссовки на вайлдберриз и пришел не тот размер");
  no("займусь уроками а потом поиграю в игру");
  System.out.println("PASS: "+checks+" offline speech offer checks");
 }
}

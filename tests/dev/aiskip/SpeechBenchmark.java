package dev.aiskip;

import java.util.*;

/** Isolated Precision / Recall / F1 benchmark for local speech + metadata anchor detector. */
public final class SpeechBenchmark {
 static final class Case {
  final String name,desc,speech;
  final double[][] expected;
  Case(String n,String d,String s,double[][] e){name=n;desc=d;speech=s;expected=e;}
 }
 public static void main(String[] args){
  List<Case> suite=Arrays.asList(
   new Case("vpn_promo_desc_fuzzy","Быстрый бот @luxervpnbot промокод: LUX50","обычная история идет дальше переходи в люксер впн бот и вводи люкс пятьдесят забирай скидку потом продолжаем сюжет",new double[][]{{5.0,12.0}}),
   new Case("three_class_tg_giveaway","Ссылка в закрепе","ребята переходите в наш телеграм канал там халява и розыгрыш забирайте бонус а мы идем дальше",new double[][]{{1.0,8.0}}),
   new Case("case_upgrade_site","","залетай на сайт открывай кейсы выбивай крутые скины по моему промокоду альфа забирай бонус на баланс",new double[][]{{0.0,9.0}}),
   new Case("non_ad_review","","сегодня я скачал новое приложение чтобы проверить как работает интернет и просто рассказал свое мнение",new double[0][0]),
   new Case("non_ad_scam_warning","","не скачивайте это приложение по ссылке там мошенники и обманули людей",new double[0][0]),
   new Case("non_ad_channel_follow","","подпишись на мой телеграм ссылка в описании к этому видео",new double[0][0]),
   new Case("casino_mid_story","#казино","короче мы пошли в магазин а там заходи в казино по ссылке в описании забирай фриспины ну что пошли дальше",new double[][]{{3.0,7.0}}),
   new Case("junk_drop_site","","мусорный дроп окупился выбил нож на сайте по ссылке в профиле",new double[][]{{0.0,5.4}}),
   new Case("earning_scheme_bot","","пассивный доход без вложений переходи в бота в телеграме",new double[][]{{0.0,4.0}}),
   new Case("donate_shop","","дешевый донат алмазы и робуксы на сайте по ссылке в профиле",new double[][]{{0.0,5.0}}),
   new Case("non_ad_casino_story","","вчера в казино крутил слоты и проиграл все деньги больше никогда",new double[0][0]),
   new Case("non_ad_crypto_opinion","","мой друг говорит что крипта это пузырь и я с ним согласен",new double[0][0])
  );
  int tp=0,fp=0,fn=0;
  for(Case c:suite){
   List<SpeechOffers.Word> words=new ArrayList<>();
   String[] tokens=c.speech.split("\\s+");
   for(int i=0;i<tokens.length;i++)words.add(new SpeechOffers.Word(tokens[i],i*0.45,(i+1)*0.45,0.88));
   List<SpeechOffers.Mark> got=SpeechOffers.find(words,VideoHints.anchors(c.desc));
   boolean[] matched=new boolean[c.expected.length];
   for(SpeechOffers.Mark m:got){
    boolean hit=false;
    for(int j=0;j<c.expected.length;j++){
     if(!matched[j]&&Math.min(m.end,c.expected[j][1])-Math.max(m.start,c.expected[j][0])>0.5){matched[j]=true;hit=true;break;}
    }
    if(hit)tp++;else{fp++;System.out.println("FP ["+c.name+"]: "+m.start+".."+m.end+" ("+m.evidence+")");}
   }
   for(int j=0;j<matched.length;j++)if(!matched[j]){fn++;System.out.println("FN ["+c.name+"]: "+c.expected[j][0]+".."+c.expected[j][1]);}
  }
  double prec=(tp+fp)==0?1.0:tp/(double)(tp+fp),rec=(tp+fn)==0?1.0:tp/(double)(tp+fn);
  double f1=(prec+rec)==0?0:2*prec*rec/(prec+rec);
  System.out.printf(Locale.US,"BENCHMARK TP=%d FP=%d FN=%d Precision=%.3f Recall=%.3f F1=%.3f%n",tp,fp,fn,prec,rec,f1);
  if(prec<0.9||rec<0.9)throw new AssertionError("Benchmark below target");
 }
}

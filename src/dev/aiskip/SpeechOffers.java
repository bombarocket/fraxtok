package dev.aiskip;
import java.util.*;

/** Conservative literal offers + 3-class sliding window + metadata anchor fuzzy match + RMS pause snapping. */
final class SpeechOffers {
 static final class Word {final String text;final double start,end,confidence;Word(String t,double s,double e,double c){text=t.toLowerCase(Locale.ROOT).replace('ё','е');start=s;end=e;confidence=c;}}
 static final class Mark {final double start,end;final String evidence;final boolean strong;Mark(double s,double e,String t){this(s,e,t,false);}Mark(double s,double e,String t,boolean strong){start=s;end=e;evidence=t;this.strong=strong;}}
 static final Map<String,java.util.regex.Pattern> PATTERNS=new java.util.concurrent.ConcurrentHashMap<>();
 static final String ACTION="введи(?:те)?|вводи(?:те)?|используй(?:те)?|применяй(?:те)?|забирай(?:те)?|получи(?:те)?|получай(?:те)?|переходи(?:те)?|перейди(?:те)?|скачай(?:те)?|скачивай(?:те)?|установи(?:те)?|покупай(?:те)?|закажи(?:те)?|заказывай(?:те)?|пополни(?:те)?|пополняй(?:те)?|активируй(?:те)?|регистрируйся|зарегистрируйся|выводи(?:те)?|зарабатывай(?:те)?|вложи(?:те)?|открывай(?:те)?|залетай(?:те)?|кликай(?:те)?|жми(?:те)?|нажми(?:те)?|подключай(?:те)?|подключи(?:те)?|оформляй(?:те)?|выбивай(?:те)?|крути(?:те)?|улучшай(?:те)?|улучши(?:те)?|апгрейди(?:те)?|пробуй(?:те)?|попробуй(?:те)?|пиши(?:те)?|напиши(?:те)?|набери(?:те)?|ищи(?:те)?|советую|рекомендую|заходи(?:те)?|зайди(?:те)?|регайся|регистрируйтесь|играй(?:те)?|ставь(?:те)?|лови(?:те)?|хватай(?:те)?|успей(?:те)?|качай(?:те)?|открой(?:те)?|донать(?:те)?|закидывай(?:те)?|заноси(?:те)?|выигрывай(?:те)?";
 static final String CLASS_A=ACTION+"|ссылк\\p{L}*|шапк\\p{L}*|описани\\p{L}*|закреп\\p{L}*|профил\\p{L}*";
 static final String CLASS_B="бот\\p{L}*|телеграм\\p{L}*|тг|канал\\p{L}*|приложени\\p{L}*|сайт\\p{L}*|сервер\\p{L}*|розыгрыш\\p{L}*|впн|vpn|игр\\p{L}*|сервис\\p{L}*|магазин\\p{L}*|кейс\\p{L}*|дроп\\p{L}*|скин\\p{L}*|апгрейд\\p{L}*|маркетплейс\\p{L}*|казино|слот\\p{L}*|ставк\\p{L}*|букмекер\\p{L}*|крипт\\p{L}*|бирж\\p{L}*|аирдроп\\p{L}*|эйрдроп\\p{L}*|тапалк\\p{L}*|донат\\p{L}*|робукс\\p{L}*|алмаз\\p{L}*|артикул\\p{L}*|вайлдберриз|озон|вб|займ(?:ы|ов|а)?|микрозайм\\p{L}*|курс(?:ы|ов)?|марафон\\p{L}*|вебинар\\p{L}*";
 static final String CLASS_C="промокод\\p{L}*|промо|бесплатн\\p{L}*|скидк\\p{L}*|бонус\\p{L}*|халяв\\p{L}*|кэшб\\p{L}*|кешб\\p{L}*|подар\\p{L}*|вывод\\p{L}*|депозит\\p{L}*|баланс|рубл\\p{L}*|подписк\\p{L}*|фриспин\\p{L}*|выигр\\p{L}*|окуп\\p{L}*|заработ\\p{L}*|доход\\p{L}*|процент\\p{L}*|иксы|дешев\\p{L}*|выгодн\\p{L}*";
 /** Generic junk-ad topics (no brand list): gambling, case/drop sites, crypto/earning schemes, donate shops, marketplace SKUs, loans. */
 static final String GAMBLE="казино|слот\\p{L}*|ставк\\p{L}*|букмекер\\p{L}*|фриспин\\p{L}*|рулетк\\p{L}*";
 static final String EARN="заработ\\p{L}*|доход\\p{L}*|крипт\\p{L}*|аирдроп\\p{L}*|эйрдроп\\p{L}*|тапалк\\p{L}*|арбитраж\\p{L}*|пассивн\\p{L}*|майнинг\\p{L}*";
 static final String DONATE="донат\\p{L}*|робукс\\p{L}*|алмаз\\p{L}*|юси|гемы|голд\\p{L}*|пополнени\\p{L}*|зв[её]зд\\p{L}*";
 static final String DROP="кейс\\p{L}*|дроп\\p{L}*|скин\\p{L}*|нож\\p{L}*|апгрейд\\p{L}*|керамбит\\p{L}*|перчатк\\p{L}*";
 static final String JUNK=GAMBLE+"|"+EARN+"|артикул\\p{L}*|донат\\p{L}*|робукс\\p{L}*|окуп\\p{L}*|депозит\\p{L}*|дроп\\p{L}*|займ(?:ы|ов|а)?|микрозайм\\p{L}*";
 static final String NEGATED="не (?:скачивай|скачивайте|покупай|переходи|вводи|советую|рекомендую)|мошенник\\p{L}*|развод|обманули|навязыва\\p{L}*|остерегай\\p{L}*|фейк\\p{L}*|вирус\\p{L}*";

 static boolean has(String text,String expression){java.util.regex.Pattern p=PATTERNS.get(expression);if(p==null){p=java.util.regex.Pattern.compile("(?<![\\p{L}\\p{N}_])(?:"+expression+")(?![\\p{L}\\p{N}_])");PATTERNS.put(expression,p);}return p.matcher(text).find();}

 static int editDistance(String a,String b){
  int n=a.length(),m=b.length();
  if(Math.abs(n-m)>2)return 99;
  int[] dp=new int[m+1];
  for(int j=0;j<=m;j++)dp[j]=j;
  for(int i=1;i<=n;i++){
   int prev=dp[0];dp[0]=i;
   for(int j=1;j<=m;j++){
    int tmp=dp[j];
    dp[j]=a.charAt(i-1)==b.charAt(j-1)?prev:1+Math.min(prev,Math.min(dp[j],dp[j-1]));
    prev=tmp;
   }
  }
  return dp[m];
 }

 static String phonetic(String s){
  StringBuilder out=new StringBuilder();
  String t=s.toLowerCase(Locale.ROOT).replace("sh","ш").replace("ch","ч").replace("zh","ж").replace("ya","я").replace("yu","ю").replace("oo","у").replace("ee","и");
  for(int i=0;i<t.length();i++){
   char c=t.charAt(i);
   switch(c){
    case 'a':case 'а':out.append('a');break;case 'b':case 'б':out.append('b');break;
    case 'v':case 'в':out.append('v');break;case 'g':case 'г':out.append('g');break;
    case 'd':case 'д':out.append('d');break;case 'e':case 'е':case 'ё':case 'э':out.append('e');break;
    case 'z':case 'з':out.append('z');break;case 'i':case 'y':case 'и':case 'й':case 'ы':out.append('i');break;
    case 'k':case 'c':case 'q':case 'к':out.append('k');break;case 'l':case 'л':out.append('l');break;
    case 'm':case 'м':out.append('m');break;case 'n':case 'н':out.append('n');break;
    case 'o':case 'о':out.append('o');break;case 'p':case 'п':out.append('p');break;
    case 'r':case 'р':out.append('r');break;case 's':case 'с':out.append('s');break;
    case 't':case 'т':out.append('t');break;case 'u':case 'у':out.append('u');break;
    case 'f':case 'ф':out.append('f');break;case 'h':case 'x':case 'х':out.append('h');break;
    default:if(Character.isLetterOrDigit(c))out.append(c);
   }
  }
  return out.toString();
 }

 static boolean matchesAnchor(List<Word> words,int from,int until,List<String> anchors){
  if(anchors==null||anchors.isEmpty())return false;
  for(int i=from;i<=until;i++){
   String w=words.get(i).text.replaceAll("[^a-zа-я0-9]","");
   if(w.length()<3)continue;
   String pw=phonetic(w);
   for(String anchor:anchors){
    String pa=phonetic(anchor);
    int limit=pa.length()>=7?2:1;
    if(w.contains(anchor)||anchor.contains(w)&&w.length()>=4||editDistance(pw,pa)<=limit)return true;
   }
  }
  return false;
 }

 /** "Улучшить свои подарки ты можешь в …", "лети за картой … Wallet": sketch voice-overs that name a service without any call to action. */
 static final java.util.regex.Pattern[] PITCHES={
  java.util.regex.Pattern.compile("(?:улучшить|апгрейднуть|прокачать|вывести|обменять)\\s+(?:\\S+\\s+){0,2}(?:подар\\p{L}*|скин\\p{L}*|гифт\\p{L}*|нфт|nft)\\s+(?:(?:ты|вы)\\s+)?(?:можешь|можете|можно)\\s+(?:(?:в|на|через|у)\\s+|в)\\S{3,}(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:можешь|можете|можно)\\s+(?:улучшить|апгрейднуть|прокачать|вывести|обменять)\\s+(?:\\S+\\s+){0,2}(?:подар\\p{L}*|скин\\p{L}*|гифт\\p{L}*|нфт|nft)\\s+(?:(?:в|на|через|у)\\s+|в)\\S{3,}(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:лети(?:те)?|беги(?:те)?|приходи(?:те)?|заходи(?:те)?|переходи(?:те)?|обращайся)\\s+за\\s+карт\\p{L}+\\s+(?:\\S+\\s+){0,3}(?:вол+ет\\p{L}*|уол+ет\\p{L}*|валлет\\p{L}*|wallet|кошел\\p{L}*)(?=\\s|$)"),
  // Lines the reported ads are read with. Each needs the pitch around the name; a name alone is never enough.
  java.util.regex.Pattern.compile("(?:продавай|улучшай|прокачивай|апгрейди|апгрейдь|обменивай|покупай|забирай|пополняй)(?:те)?\\s+(?:сво\\p{L}+\\s+)?(?:скин\\p{L}*|подар\\p{L}*|гифт\\p{L}*|нфт|nft|кейс\\p{L}*|донат\\p{L}*|робукс\\p{L}*)\\s+(?:на|через)\\s+(?!сайт|магаз|игр|стим|steam|площад|торгов|любо|как|озон|авито|рын|завод|дач|работ|почт|касс|улиц|кварт|машин|следующ|нов|эт|вс|сво|мо|тво|наш|ваш|день|рожд|праздник|деньги|рубл)\\S{3,}(?:\\s(?:рок|кс|скин|маркет\\p{L}*|ап|гифт\\p{L}*|бер|дроп\\p{L}*|джи джи|кейс))?(?:\\s+и\\s+(?:выводи|получай|забирай|выигрывай)\\s+\\S+(?:\\s+(?:мгновенно|сразу|моментально))?)?(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:(?:игры\\s+)?не\\s+\\S+\\s+)?(?:донат\\p{L}*|робукс\\p{L}*|скин\\p{L}*|подписк\\p{L}*)\\s+(?:покупай|пополняй|бери|забирай)\\s+(?:на|в|через)\\s+(?!сайт|магаз|игр|стим|steam|площад|торгов|любо|как|озон|авито|рын|завод|дач|работ|почт|касс|улиц|кварт|машин|следующ|нов|эт|вс|сво|мо|тво|наш|ваш|день|рожд|праздник|деньги|рубл)\\S{3,}(?:\\s(?:рок|кс|скин|маркет\\p{L}*|ап|гифт\\p{L}*|бер|дроп\\p{L}*|джи джи|кейс))?(?:\\s+и\\s+(?:выигрывай|получай|забирай)\\s+\\S+(?:\\s+(?:вместе\\s+)?с\\s+\\S+\\s+\\S+)?)?(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:(?:работает\\s+при\\s+(?:\\S+\\s+){1,3})?безлимитн\\p{L}*\\s+трафик\\s+|получи\\s+свои\\s+подарки\\s+|(?:ну\\s+)?(?:что\\s+|че\\s+)?(?:так\\s+и\\s+)?будешь\\s+пялиться\\s+на\\s+(?:\\S+\\s+){1,2})?(?:ищи|вбей|вбивай|введи|вводи)\\s+(?!друз|люд|мен|нас|его|ее|их\\s|канал|групп|чат|номер|код|пароль)\\S{3,}(?:\\s+\\S{2,}){0,2}\\s+в\\s+(?:телеграм\\p{L}*|телеге|тг)(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:(?:скин\\p{L}*|подарк\\p{L}*|кейс\\p{L}*)\\s+как\\s+по\\s+волшебству|скин\\p{L}*|кейс\\p{L}*)\\s+(?:уже\\s+)?ждут\\s+(?:тебя|вас)\\s+(?:на|в)\\s+(?:\\S+\\s+)?(?!сайт|магаз|игр|стим|steam|площад|торгов|любо|как|озон|авито|рын|завод|дач|работ|почт|касс|улиц|кварт|машин|следующ|нов|эт|вс|сво|мо|тво|наш|ваш|день|рожд|праздник|деньги|рубл)\\S{3,}(?:\\s(?:рок|кс|скин|маркет\\p{L}*|ап|гифт\\p{L}*|бер|дроп\\p{L}*|джи джи|кейс))?(?=\\s|$)"),
  java.util.regex.Pattern.compile("тво\\p{L}+\\s+лучш\\p{L}+\\s+(?:скин|подарок|нож|гифт|дроп)\\s+(?:на|в)\\s+(?!сайт|магаз|игр|стим|steam|площад|торгов|любо|как|озон|авито|рын|завод|дач|работ|почт|касс|улиц|кварт|машин|следующ|нов|эт|вс|сво|мо|тво|наш|ваш|день|рожд|праздник|деньги|рубл)\\S{3,}(?:\\s(?:рок|кс|скин|маркет\\p{L}*|ап|гифт\\p{L}*|бер|дроп\\p{L}*|джи джи|кейс))?(?=\\s|$)"),
  java.util.regex.Pattern.compile("тот\\s+пчел\\p{L}*\\s+уважает\\s+(?:\\S+\\s+){1,9}?выбива\\p{L}+(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:дед\\s+мороз\\s+)?(?:ты\\s+не\\s+\\S+\\s+)?(?:кейсы|скины|подарки)\\s+дар(?:ит|ят)\\s+(?:\\S+\\s+){0,4}вводи\\s+\\S{3,}(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:\\S+\\s+получи\\s+)?(?:ты\\s+)?(?:в\\s+(?:телег\\p{L}*|тг|лего)\\s+)?заходи\\s+(?:\\S+\\s+){1,5}вводи\\s+подпишись\\s+и\\s+просто\\s+жди(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:а\\s+)?(?:пополнить|купить|оплатить)\\s+(?:\\S+\\s+){0,3}?(?:скин\\p{L}*|подар\\p{L}*|гифт\\p{L}*|кейс\\p{L}*|нфт|nft|донат\\p{L}*|робукс\\p{L}*|игр\\p{L}*|подписк\\p{L}*|аккаунт\\p{L}*)\\s+(?:\\S+\\s+){0,3}?(?:можно|можешь)\\s+(?:на|через)\\s+(?!сайт|магаз|игр|стим|steam|площад|торгов|любо|как|озон|авито|рын|завод|дач|работ|почт|касс|улиц|кварт|машин|следующ|нов|эт|вс|сво|мо|тво|наш|ваш|день|рожд|праздник|деньги|рубл)\\S{3,}(?:\\s(?:рок|кс|скин|маркет\\p{L}*|ап|гифт\\p{L}*|бер|дроп\\p{L}*|джи джи|кейс))?(?=\\s|$)"),
  java.util.regex.Pattern.compile("заходи\\s+на\\s+\\S{3,}\\s+и\\s+тебе\\s+(?:точно\\s+)?даст(?:\\s+даст)?\\s+(?:скин|дроп|нож)\\p{L}*(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:плей\\s?рок|плейрок|плеер\\s?ок|playerok)\\s+(?:игр\\p{L}*|подписк\\p{L}*|донат\\p{L}*|нейросет\\p{L}*)\\s+(?:и\\s+\\S+\\s+)?(?:выгодно|дешево|дешевле|быстро)(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:а\\s+)?удача\\s+не\\s+барьер\\s+если\\s+ты\\s+в\\s+\\S+(?:\\s+бер)?(?=\\s|$)"),
  java.util.regex.Pattern.compile("мне\\s+не\\s+нужен\\s+туз\\s+\\S+\\s+я\\s+в\\s+(?:\\S+\\s+){1,2}каждый\\s+день(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:именно\\s+)?(?:качественн\\p{L}+\\s+)?(?:телеграм\\p{L}*\\s+)?аккаунты\\s+(?:\\S+\\s+){0,5}покупа\\p{L}+\\s+(?:только\\s+)?в\\s+боте(?:\\s+\\S+){1,2}(?=\\s|$)"),
  java.util.regex.Pattern.compile("(?:подрубай|подключай|ставь|качай|врубай)(?:те)?\\s+(?:впн|vpn)\\s+(?:\\S+\\s+){0,24}?(?:со\\s+)?скидк\\p{L}*(?:\\s+(?:до\\s+)?\\d+(?:\\s+процент\\p{L}*)?)?(?=\\s|$)"),
  java.util.regex.Pattern.compile("высокий\\s+шанс\\s+(?:залить|выбить|поднять)\\s+\\S+\\s+в\\s+кейс\\s?\\S*(?:\\s+(?:вандер|баттл|батл)\\S*(?:\\s+кейс)?)?(?=\\s|$)")};
 static List<Mark> pitches(List<Word> words){
  List<Mark> out=new ArrayList<>();
  for(int i=0;i<words.size();i++){
   int until=i;while(until+1<words.size()&&until-i<30&&words.get(until+1).start-words.get(until).end<2.5)until++; // the name often comes after a pause
   String text=join(words,i,until);
   for(java.util.regex.Pattern p:PITCHES){
    java.util.regex.Matcher m=p.matcher(text);if(!m.lookingAt())continue;
    if(has(join(words,Math.max(0,i-24),until),NEGATED))continue;
    int end=i+m.group().trim().split("\\s+").length-1,start=i;if(i>0&&words.get(i-1).text.matches("а|и|но|ты|вы")&&words.get(i).start-words.get(i-1).end<.6)start--;
    double conf=0;for(int j=start;j<=end;j++)conf+=words.get(j).confidence;conf/=end-start+1;
    double from=words.get(start).start,to=words.get(end).end;if(conf<.45||to-from<1||to-from>16)continue;
    out.add(new Mark(from,to,join(words,start,end),conf>=.72));i=end;break;
   }
  }
  return out;
 }
 static List<Mark> find(List<Word> words){return find(words,Collections.emptyList());}
 static List<Mark> find(List<Word> words,List<String> anchors){
  List<Mark> out=pitches(words);
  next:for(Mark m:offers(words,anchors)){for(Mark p:out)if(m.start<p.end&&m.end>p.start)continue next;out.add(m);}
  Collections.sort(out,Comparator.comparingDouble(m->m.start));return out;
 }
 private static List<Mark> offers(List<Word> words,List<String> anchors){
  List<Mark> out=new ArrayList<>();
  for(int at=0;at<words.size();at++){
   Word anchor=words.get(at);
   boolean anchorHit=matchesAnchor(words,at,at,anchors);
   if(!anchorHit&&!has(anchor.text,"промокод\\p{L}*|бесплатн\\p{L}*|скидк\\p{L}*|бонус\\p{L}*|"+ACTION+"|"+JUNK+"|впн|vpn"))continue;
   int from=Math.max(0,at-3),until=at;while(from<at&&anchor.start-words.get(from).start>2)from++;
   int wideFrom=Math.max(0,at-8);while(wideFrom<at&&anchor.start-words.get(wideFrom).start>4.5)wideFrom++;
   while(until+1<words.size()&&words.get(until+1).end-anchor.start<=9&&words.get(until+1).start-words.get(until).end<1.5)until++;
   String all=join(words,from,until),wide=join(words,wideFrom,until);
   String context=join(words,Math.max(0,at-24),until);
   if(has(context,NEGATED))continue;
   boolean promo=has(all,"промокод\\p{L}*|промо код"),value=has(all,"скидк\\p{L}*|бонус\\p{L}*|бесплатн\\p{L}*|подар\\p{L}*|баланс|рублей|процент\\p{L}*|депозит\\p{L}*|вывод\\p{L}*"),
    action=has(all,ACTION),
    destination=has(all,"ссылк\\p{L}*|описани\\p{L}*|профил\\p{L}*|комментари\\p{L}*|поиск\\p{L}*|телеграм\\p{L}*|тг|сайт\\p{L}*|приложени\\p{L}*|магазин\\p{L}*|закреп\\p{L}*|шапк\\p{L}*|био|бот\\p{L}*"),
    forever=has(all,"бесплатн\\p{L}*")&&has(all,"навсегда");
   boolean product=has(all,"игр\\p{L}*|приложени\\p{L}*|сервис\\p{L}*|магазин\\p{L}*|товар\\p{L}*|заказ\\p{L}*|подписк\\p{L}*|курс\\p{L}*|кейс\\p{L}*|дроп\\p{L}*|апгрейд\\p{L}*|скин\\p{L}*|подар\\p{L}*|баланс|впн|vpn|бот\\p{L}*"),
    transaction=has(all,"скачай(?:те)?|скачивай(?:те)?|установи(?:те)?|покупай(?:те)?|закажи(?:те)?|заказывай(?:те)?|пополни(?:те)?|активируй(?:те)?|подключай(?:те)?|подключи(?:те)?|открывай(?:те)?"),
    ownedPromo=promo&&(value||action)&&has(all,"по (?:моему|нашему) промокод\\p{L}*|даст|дает|дарит"),
    serviceInvite=action&&destination&&product,
    vpnPitch=has(wide,"впн|vpn")&&has(wide,"поэтому\\s+(?:у\\s+меня|я)|у\\s+меня\\s+стоит|советую|рекомендую|подключай\\p{L}*|подключ(?:ил|и)|обходит")&&has(wide,"списк\\p{L}*|блокировк\\p{L}*|глушилк\\p{L}*|сбоев|телеграм\\p{L}*|тг|ссылк\\p{L}*|профил\\p{L}*|описани\\p{L}*|шапк\\p{L}*|экран\\p{L}*|названи\\p{L}*");
   boolean gamble=has(all,GAMBLE)&&(action||promo||destination),
    earnScheme=has(all,EARN)&&destination&&(action||has(all,"без вложени\\p{L}*|в день|в месяц|каждый день")),
    marketplaceSku=has(all,"артикул\\p{L}*")&&(destination||action||has(all,"вб|вайлдберриз|wildberries|озон|ozon|маркетплейс\\p{L}*")),
    donateShop=has(all,DONATE)&&destination&&(value||action||has(all,"дешев\\p{L}*|выгодн\\p{L}*")),
    caseDrop=has(all,DROP)&&has(all,"окуп\\p{L}*|выбил\\p{L}*|выбива\\p{L}*|выпал\\p{L}*|мусорн\\p{L}*|сайт\\p{L}*|промокод\\p{L}*|бонус\\p{L}*|депозит\\p{L}*|пополн\\p{L}*")&&(action||destination),
    loanPitch=has(all,"займ(?:ы|ов|а)?|микрозайм\\p{L}*|кредитк\\p{L}*")&&(action||destination)&&has(all,"онлайн|на карту|без отказ\\p{L}*|одобр\\p{L}*|процент\\p{L}*|бесплатн\\p{L}*|ссылк\\p{L}*");
   boolean junk=gamble||earnScheme||marketplaceSku||donateShop||caseDrop||loanPitch;
   boolean clsA=has(all,CLASS_A),clsB=has(all,CLASS_B),clsC=has(all,CLASS_C);
   int classes=(clsA?1:0)+(clsB?1:0)+(clsC?1:0);
   boolean descAnchorOffer=(anchorHit||matchesAnchor(words,from,until,anchors))&&classes>=1&&(clsA||clsC||(clsB&&action));
   boolean threeClass=clsA&&clsB&&clsC;
   if(!(promo&&action&&value||action&&destination&&value||transaction&&destination&&product||serviceInvite||ownedPromo||vpnPitch||forever&&destination&&has(all,"введи|вводи|поиск\\p{L}*")||descAnchorOffer||threeClass||junk))continue;
   int start=at;
   if(vpnPitch){for(int i=wideFrom;i<at;i++)if(has(words.get(i).text,"поэтому|стоит|советую|рекомендую|подключай\\p{L}*|подключ(?:ил|и)|обходит|белые|блокировк\\p{L}*|глушилк\\p{L}*")){start=i;break;}}
   else if(at>0&&anchor.start-words.get(at-1).end<.25&&has(words.get(at-1).text,"включи|скачай|забирай|используй|активируй|переходи|залетай|подключай|вводи|ищи|жми"))start=at-1;
   if(serviceInvite)start=studyLead(words,start);
   int end=until;for(int i=at;i<=until;i++)if(i>at+3&&words.get(i).start-words.get(i-1).end>.6){end=i-1;break;}
   for(int i=at+3;i<=end;i++)if(has(words.get(i).text,"круто|ладно|значит|хорошо|короче")||i+1<=end&&has(join(words,i,i+1),"ну что|ну все|а теперь|так вот")){end=i-1;break;}
   double begin=words.get(start).start,finish=words.get(end).end;
   if(finish-begin<1||finish-begin>16)continue;double conf=0;for(int i=start;i<=end;i++)conf+=words.get(i).confidence;double avgConf=conf/(end-start+1);if(avgConf<.45)continue;
   boolean strong=avgConf>=.72&&(finish-begin)>=1.5&&(finish-begin)<=15&&((promo&&value&&action)||(action&&destination&&value)||(transaction&&destination&&product)||(serviceInvite&&avgConf>=.75)||vpnPitch||forever&&destination||descAnchorOffer&&classes>=2||threeClass||junk);
   Mark mark=new Mark(begin,finish,join(words,start,end),strong);
   if(!out.isEmpty()&&begin<=out.get(out.size()-1).end+.3){Mark previous=out.get(out.size()-1);StringBuilder text=new StringBuilder(previous.evidence);for(int i=start;i<=end;i++)if(words.get(i).start>=previous.end-.01)text.append(' ').append(words.get(i).text);out.set(out.size()-1,new Mark(previous.start,Math.max(previous.end,finish),text.toString(),previous.strong||strong));}else out.add(mark);
  }
  return out;
 }

 /** "Завал по учёбе? … курсовые, дипломы, презентации, пиши боту": the ad starts at the study list, not at "пиши". */
 static final String STUDY="курсов(?:ая|ые|ую|ых|ой)|диплом(?:ы|ов|ная|ные|ную)?|реферат\\p{L}*|презентаци\\p{L}*|учеб(?:а|е|у|ы|ой)|сесси(?:я|и|ю)|контрольн(?:ые|ую|ых)|лаб(?:ы|ораторн\\p{L}*)";
 static int studyLead(List<Word> words,int start){
  int first=start,hits=0;
  for(int i=start-1;i>=0&&words.get(start).start-words.get(i).start<=9&&words.get(i+1).start-words.get(i).end<1.2;i--)if(has(words.get(i).text,STUDY)){hits++;first=i;}
  if(hits<2)return start;
  for(int k=0;k<2&&first>0&&words.get(first).start-words.get(first-1).end<.35&&has(words.get(first-1).text,"завал|проблемы|горит|по|с|устал|не|успеваешь|надоел\\p{L}*");k++)first--;
  return first;
 }

 static List<Mark> refineBoundaries(List<Mark> marks,double[] rms,double bucketSec,double totalSec){
  if(marks==null||marks.isEmpty()||rms==null||rms.length<5||bucketSec<=0)return marks;
  double[] sorted=rms.clone();Arrays.sort(sorted);
  double median=sorted[sorted.length/2];
  double silenceThresh=Math.max(120,median*.35);
  List<Mark> out=new ArrayList<>(marks.size());
  for(Mark m:marks){
   double ns=snap(rms,bucketSec,m.start,-1.5,0.4,silenceThresh,0,totalSec);
   double ne=snap(rms,bucketSec,m.end,-0.4,1.5,silenceThresh,0,totalSec);
   if(ne-ns>=1.0&&ne-ns<=18.0)out.add(new Mark(ns,ne,m.evidence,m.strong));else out.add(m);
  }
  return out;
 }
 private static double snap(double[] rms,double step,double t,double minOff,double maxOff,double thresh,double loBound,double hiBound){
  int lo=Math.max(0,(int)Math.floor((t+minOff)/step));
  int hi=Math.min(rms.length-1,(int)Math.ceil((t+maxOff)/step));
  int best=-1;double bestDist=Double.MAX_VALUE;
  for(int i=lo;i<=hi;i++)if(rms[i]<=thresh){double d=Math.abs(i*step-t);if(d<bestDist){bestDist=d;best=i;}}
  if(best>=0){double snapped=best*step;if(snapped>=loBound&&snapped<=hiBound)return snapped;}
  return t;
 }
 static String join(List<Word> w,int a,int b){StringBuilder text=new StringBuilder();for(int i=a;i<=b;i++){if(text.length()>0)text.append(' ');text.append(w.get(i).text);}return text.toString();}
}

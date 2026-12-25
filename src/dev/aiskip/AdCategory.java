package dev.aiskip;
import java.text.Normalizer;import java.util.Locale;import java.util.regex.Pattern;

/** What an ad sells, read from the quote that proved it. Pure text rules: the same for cloud answers, OCR and speech, no requests. */
public enum AdCategory {
 // The order is stored as bits in "kinds_off": add new kinds at the end only.
 VPN("VPN и обход блокировок","VPN & unblocking","ic_globe"),
 BET("Казино и ставки","Casino & betting","ic_fire"),
 CASES("Кейсы, скины, апгрейды","Cases, skins & upgrades","ic_musordrop"),
 EARN("Крипта и заработок","Crypto & earning","ic_coin"),
 STUDY("Курсовые, учёба, курсы","Coursework & courses","ic_document"),
 SHOP("Магазины, донат, товары","Shops & game top-ups","ic_ads"),
 TELEGRAM("Telegram-боты и каналы","Telegram bots & channels","ic_telegram"),
 OTHER("Остальная реклама","Everything else","ic_list");

 static final String PREF="kinds_off";
 final String ru,en,icon;
 AdCategory(String r,String e,String i){ru=r;en=e;icon=i;}
 public int bit(){return 1<<ordinal();}
 public String title(){return I18n.t(ru,en);}
 public boolean off(int mask){return (mask&bit())!=0;}

 /** Whole words only. No \b: it means different things on Android and on a desktop JVM. "_" ends a word, so "@some_bot" counts. */
 private static Pattern p(String words){return Pattern.compile("(?<![\\p{L}\\p{N}])(?:"+words+")(?![\\p{L}\\p{N}])");}
 private static final String E="\\p{L}*",UP="(?:улучш|апгрейд|прокач|upgrad|покращ)"+E,LOOT="(?:подар(?:ок|к|ун)|гифт|gift|скин(?:ы|ов|а)?(?!\\p{L})|нфт|nft|кейс|case)"+E;

 private static final Pattern VPN_NAME=Pattern.compile("vpn|(?<![\\p{L}])впн(?:а|у|е|ы|ом|ов|чик"+E+")?(?![\\p{L}])");
 private static final Pattern UNBLOCK=p("обход"+E+"\\s+(?:\\S+\\s+){0,2}(?:блокиров|глушил|глуше|замедлен|обмежен)"+E+"|обходит\\s+(?:белые\\s+списки|блокиров"+E+"|глушил"+E+")|белы[ехй]\\s+спис"+E+"|блокировк"+E+"\\s+(?:ни\\s+к\\s+чему|не\\s+страшн"+E+"|нипочем)|unblock"+E+"\\s+(?:youtube|discord|sites?)|(?:mtproto|бесплатн"+E+")[ -]прокси");
 /** "Works without VPN", "turn your VPN on first": a remark inside an ad for something else. */
 private static final Pattern VPN_ASIDE=Pattern.compile("(?:без|через|without|с\\s+включенным|включи(?:те)?|выключи(?:те)?|отключи(?:те)?|увімкни|вимкни)\\s+(?:vpn|впн)(?![\\p{L}])|(?:vpn|впн)\\s+(?:не\\s+(?:нужен|нужна|требуется|потрібен)|not\\s+(?:needed|required))");

 private static final Pattern BETS=p("(?:онлайн[- ])?казино|\\p{L}*casinos?|фри\\s?спин"+E+"|free\\s?spins?|букмекер"+E+"|bookmakers?|sportsbook|betting|gambling|игров(?:ые|ых|і|их)\\s+(?:автомат"+E+"|слот"+E+")|ігров"+E+"\\s+автомат"+E+"|джекпот"+E+"|jackpots?|покер"+E+"|poker|блэк\\s?джек"+E+"|blackjack|lucky\\s?jet|(?:дела(?:й|йте|ть)|сдела(?:й|йте|ть)|став(?:ь|ьте|ить)|роби(?:ти)?|зроби)\\s+(?:\\S+\\s+)?ставк"+E+"|ставк"+E+"\\s+на\\s+(?:спорт|матч|футбол|кибер|кібер|теннис|теніс|бокс|хоккей)"+E+"|лига\\s+ставок|place\\s+(?:a|your)\\s+bets?|крут"+E+"\\s+(?:\\S+\\s+){0,2}(?:слот(?:ы|ов|ах|и)?|рулетк"+E+"|спин"+E+")|слот(?:ы|ах|и)\\s+(?:\\S+\\s+){0,2}(?:онлайн|казино|бонус"+E+"|депозит"+E+")|online\\s+slots?|slots?\\s+(?:online|bonus)|1\\s?xbet|1xставка|1\\s?win|1вин|мелбет|melbet|fonbet|фонбет|winline|винлайн|parimatch|париматч|паріматч|mostbet|мостбет|vavada|вавада|bet\\s?boom|бетбум|betcity|бетсити|favbet|фавбет|[a-z0-9-]{2,}bet\\s?[.,]\\s?(?:com|ru|net|gg|win|bet|io|pro)");

 /** Ordinary words with "case" or "drop" inside: cut out before anything else is asked. */
 private static final Pattern IDIOMS=p("in\\s+(?:any\\s+)?case|cases?\\s+stud(?:y|ies)|бизнес[- ]?кейс"+E+"|(?:show|suit|brief|book|stair|pillow|lower|upper)case|(?:back|rain|tear|snow|dew|gum|eaves|eye)drops?");
 private static final Pattern PHONE_CASE=p("(?:чехол|чехл|чохол|чохл)"+E+"|кейс"+E+"\\s+(?:для|под)\\s+(?:телефон|смартфон|айфон|iphone|наушник|навушник|airpods|аирподс|ноутбук|планшет|samsung|xiaomi)"+E+"|phonecase|(?:phone|airpods?|iphone|laptop)\\s+cases?|cases?\\s+for\\s+(?:\\S+\\s+)?(?:phone|iphone|airpods?|laptop|samsung)");
 private static final Pattern CASE_ANY=p("кейс(?:ы|ов|ам|ах|ами|и|ів|а|е|у)?|кейсер|cases?");
 private static final Pattern CASE_PLAY=p("откр(?:ыт|ыва|ой|ы)"+E+"|відкри"+E+"|open(?:ing)?|upgrad"+E+"|апгрейд"+E+"|улучш"+E+"|cs\\s?2|cs:?\\s?go|кс\\s?(?:2|го)?|дроп"+E+"|drops?|окуп"+E+"|выбил"+E+"|выбива"+E+"|выпа"+E+"|залит"+E+"|залет"+E+"|рулетк"+E+"|roulette|spin|промокод"+E+"|бонус"+E+"|bonus|депозит"+E+"|сайт"+E+"|site|website|ссылк"+E+"|reward|шанс"+E);
 private static final Pattern LOOTS=p("(?:cs\\s?2|cs:?\\s?go|кс\\s?(?:2|го))\\s+(?:\\S+\\s+)?(?:кейс"+E+"|скин"+E+"|дроп"+E+"|cases?|skins?|drops?)|кейс(?:ы|ов)\\s+(?:и|или|та)\\s+(?:скин|апгрейд)"+E+"|скин(?:ы|ов|ам|ами|ах|и|ів)?|skins|\\p{L}*skin\\s+(?:hold|upgrad|trad|cas|drop|sit)"+E+"|topskin|мусор"+E+"\\s+(?:дроп|скин)"+E+"|дроп"+E+"\\s+(?:\\S+\\s+)?(?:окуп|выпал|кейс)"+E+"|окуп"+E+"\\s+(?:\\S+\\s+){0,2}(?:дроп|кейс)"+E+"|выби(?:л|ва|ть|вай)"+E+"\\s+(?:\\S+\\s+){0,2}(?:нож"+E+"|перчатк"+E+"|керамбит"+E+"|awp|авп)|(?:апгрейдер|upgrader)"+E+"|"+UP+"\\s+(?:\\S+\\s+){0,3}"+LOOT+"|"+LOOT+"\\s+(?:\\S+\\s+){0,3}"+UP+"|rub\\s?up|в?руб\\s?ап+|[a-z0-9]{2,}[- ]?case\\s?[.,]\\s?[a-z]{2,4}|[a-z0-9-]*(?:drop|skins?|upgrade)[a-z0-9-]*\\s?[.,]\\s?(?:gg|com|ru|net|org|pro|io|fun|top)|(?!air)[a-z]{3,}drop|beecase|bee-case");

 private static final Pattern EARNS=p("крипт(?:а|ы|у|е|ой|о|і|ою|овалют"+E+"|обирж"+E+"|окошел"+E+")|crypto"+E+"|биткои?[ий]?н"+E+"|біткоїн"+E+"|bitcoins?|btc|usdt|эфириум"+E+"|toncoin|тонкоин"+E+"|notcoin|hamster\\s+kombat|binance|бинанс"+E+"|bybit|байбит"+E+"|air\\s?drops?|а[иі]рдроп"+E+"|эйрдроп"+E+"|ейрдроп"+E+"|тапалк"+E+"|tap[- ]to[- ]earn|p2p|п2п|арбитраж"+E+"|арбітраж"+E+"|стейкинг"+E+"|майнинг"+E+"|майнінг"+E+"|mining|трейдинг"+E+"|трейдер"+E+"|трейдинг"+E+"|форекс|forex|(?:crypto|forex|stock)\\s+trading|заработ(?:ок|ка|ку|ком|ке|ай|айте|ать|аешь|ки)|зарабатыва"+E+"|заробіт"+E+"|заробля"+E+"|зароби(?:ти)?|(?:пассивн|пасивн)"+E+"\\s+(?:доход|дохід)"+E+"|(?:легк|быстр|легкі|швидк)"+E+"\\s+(?:деньг|денег|грош)"+E+"|без\\s+вложени"+E+"|без\\s+вкладень|подработк"+E+"|підробіт"+E+"|(?:ищ|нужн|набира|потрібн|шука)"+E+"\\s+(?:дроп|курьер|кур.єр)"+E+"|(?:make|earn|easy)\\s+(?:\\S+\\s+)?money|passive\\s+income|rub\\s?app|карт"+E+"\\s+(?:\\S+\\s+){0,3}(?:вол+ет|уол+ет|валлет|wallet)"+E);

 private static final Pattern STUDIES=p("курсов(?:ая|ые|ую|ых|ой|і|у|а|их)(?!\\s+(?:разниц|устойчив|різниц))|дипломн"+E+"|дипломы|дипломов|(?:напиш|закаж|сдел|замов|помо)"+E+"\\s+(?:\\S+\\s+){0,2}диплом|реферат"+E+"|антиплагиат"+E+"|домашк"+E+"|домашн(?:ее|их|ие)\\s+задани"+E+"|гдз|контрольн(?:ые|ых|ую)\\s+(?:работ"+E+"|и|,)|лабораторн"+E+"|завал"+E+"\\s+(?:по|на|з)\\s+(?:учеб|навчан)"+E+"|репетитор"+E+"|егэ|огэ|нмт|зно|онлайн[- ]?(?:школ|курс|обучен|навчан)"+E+"|курсы(?!\\s+валют)|курсов\\s+по|курс(?:а|е|у|ом)?\\s+(?:по|з)\\s+\\p{L}+|(?:бесплатн|безкоштовн|мо[йемяю]|наш)"+E+"\\s+курс(?:а|е|у|и)?|вебинар"+E+"|вебінар"+E+"|webinars?|наставничеств"+E+"|(?:online|free|my|our)\\s+(?:\\S+\\s+)?courses?|coursework|term\\s+papers?|essay\\s+(?:writing|service|help)");

 private static final Pattern APP_STORE=Pattern.compile("app\\s?store|play\\s?store|google\\s?play|rustore|магазин"+E+"\\s+приложени"+E);
 private static final Pattern STORES=p("ozon|озон(?:е|а|у)?|wildberr"+E+"|вайлдберр"+E+"|валдберр"+E+"|вб|wb|aliexpress|алиэкспресс"+E+"|temu|shein|шеин"+E+"|яндекс\\s?маркет"+E+"|мегамаркет"+E+"|розетк(?:а|е|и|у)\\s+(?:скидк|знижк)"+E+"|авито|avito|prom\\.ua|olx|marketplaces?|маркетплейс"+E+"|артикул"+E+"|магазин"+E+"|інтернет-?магазин"+E+"|(?:online|our|this|key|game|web)?\\s?(?:shop|store)s?|g+sel|гг?сел(?:л|ь|е)?|funpay|фанпе[йе]"+E+"|playerok|плеерок|plati\\.market|(?:дешев|выгодн|вигідн)"+E+"\\s+(?:донат|пополнен|поповнен|алмаз|гем|голд|робукс|юси|uc)"+E+"|донат"+E+"|робукс"+E+"|robux|v-?bucks|(?:купи|пополни|алмаз|куп)"+E+"\\s+(?:\\S+\\s+)?(?:uc|юси|гем"+E+"|голд"+E+"|алмаз"+E+"|steam|стим)|telegram\\s+(?:stars|premium)|зв[её]зд"+E+"\\s+(?:в\\s+)?(?:телеграм|тг|telegram)"+E+"|распродаж"+E+"|розпродаж"+E);
 private static final Pattern GOODS=p("скидк"+E+"|знижк"+E+"|discounts?|sale|buy|order|purchase|купи(?:те)?|купить|купити|покупай(?:те)?|покупк"+E+"|закажи(?:те)?|заказыва"+E+"|замов(?:ляй|ити|лення|те)?|товар"+E+"|доставк"+E);

 private static final Pattern TG=Pattern.compile("(?<![\\p{L}\\p{N}])(?:t\\.me/|@[a-z0-9_]*bot(?![a-z0-9])|telegram|телеграм\\p{L}*|(?:телег(?:а|у|е|и|ой)|тгк?|tg|бот(?:а|у|е|ы|ом|ов|и|ів)?|чат-?бот\\p{L}*|bots?)(?![\\p{L}\\p{N}]))");

 /** Long OCR dumps end with the snapshot that proved the ad, so the tail matters more than the middle. */
 static String brief(String text,int max){return text==null?"":text.length()<=max?text:text.substring(0,max/4)+" "+text.substring(text.length()-(max-max/4-1));}
 static String clean(String text){
  if(text==null)return "";String s=Normalizer.normalize(brief(text,2000),Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё','е');
  return s.replaceAll("[\\s«»\"“”'‘’]+"," ").trim();
 }
 /** Topics are tried from the most telling to the vaguest: almost every ad ends with "in our Telegram", so that one goes last. */
 public static AdCategory of(String evidence){
  String s=IDIOMS.matcher(clean(evidence)).replaceAll(" ");if(s.trim().isEmpty())return OTHER;
  boolean vpn=VPN_NAME.matcher(s).find()||UNBLOCK.matcher(s).find();
  if(vpn&&!VPN_ASIDE.matcher(s).find())return VPN;
  if(BETS.matcher(s).find())return BET;
  boolean phoneCase=PHONE_CASE.matcher(s).find();
  if(LOOTS.matcher(s).find()||!phoneCase&&CASE_ANY.matcher(s).find()&&CASE_PLAY.matcher(s).find())return CASES;
  if(EARNS.matcher(s).find())return EARN;
  if(STUDIES.matcher(s).find())return STUDY;
  String shop=APP_STORE.matcher(s).replaceAll(" ");
  if(STORES.matcher(shop).find())return SHOP;
  if(vpn)return VPN;
  if(phoneCase||GOODS.matcher(shop).find())return SHOP;
  return TG.matcher(s).find()?TELEGRAM:OTHER;
 }
 /** Kinds the user switched off keep their marks and the button but never skip on their own. 0 = nothing is off: same array, no text is read. */
 public static SkipPolicy.Segment[] gate(SkipPolicy.Segment[] segments,int off){
  if(off==0||segments==null)return segments;SkipPolicy.Segment[] out=segments;
  for(int i=0;i<segments.length;i++)if(segments[i].clear&&segments[i].kind().off(off)){if(out==segments)out=segments.clone();out[i]=segments[i].with(segments[i].confidence,false);}
  return out;
 }
 static int off(){return Bridge.prefs==null?0:Bridge.prefs.getInt(PREF,0);}
 static int count(int mask){int n=0;for(AdCategory c:values())if(!c.off(mask))n++;return n;}
}

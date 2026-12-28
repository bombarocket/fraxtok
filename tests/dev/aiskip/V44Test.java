package dev.aiskip;
import java.io.StringReader;
/** Phrases and frames from user reports sent by builds 41 and 42. */
public final class V44Test {
 static int n;static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
 static java.util.List<SpeechOffers.Mark> find(String ad){return SpeechOffers.find(CaptionSpeech.words(CaptionSpeechTest.vtt(5,10,"он зашел домой и сел за стол",10,14,ad,14,20,"потом все пошли гулять в парк")));}
 static void ad(String text){java.util.List<SpeechOffers.Mark> m=find(text);check(m.size()==1&&m.get(0).strong,"found: "+text);check(m.get(0).start>=9.9&&m.get(0).end<=14.1&&m.get(0).end>12,"only the ad is cut: "+text+" "+m.get(0).start+"-"+m.get(0).end);}
 static void talk(String text){check(find(text).isEmpty(),"not an ad: "+text);}
 public static void main(String[] args)throws Exception{
  ad("продавай скины на аванмаркет и выводи деньги мгновенно");ad("улучшай свои скины на даст кс");ad("твой лучший скин на топ скин");
  ad("игры не рассеки донат покупай на плей рок и выигрывай призы с мэд кидом");ad("плей рок игры и нейросети выгодно");
  ad("ну что так и будешь пялиться на чужие подарки вбей рифт ап в телеграме");ad("получи свои подарки ищи стонгс гифт в телеграме");
  ad("работает при блокировке лте безлимитный трафик ищи саут в телеграме");ad("скины как по волшебству уже ждут тебя на гарри дропер");
  ad("тот пчелок уважает тот нож в би кейс джи джи выбивает");ad("дед мороз ты не 1 кейсы дарит и топ скин вводи нарезка");
  ad("ты в телегу заходи азаров 2 2 2 вводи подпишись и просто жди");ad("а пополнить игры сервисы подписки можно на анлимит");
  ad("заходи на даст и тебе точно даст даст скин");ad("а удача не барьер если ты в уно бер");
  ad("подрубайте впн с обходом лимитов и до января его можно подключить со скидкой 90");
  talk("одежду он покупает не в магазине а в разделе одежда для палок от швабры");talk("ищи меня в телеграме я там почти всегда сижу");
  talk("подарки уже ждут тебя на кухне под новогодней елкой");talk("твой лучший подарок на день рождения это билет в кино");
  talk("заходи на кухню и тебе дадут поесть горячего супа");talk("купить игры можно на рынке рядом с нашим домом");
  talk("продавай скины на рынке если цена тебя устраивает");talk("кому скины нищие подарите пожалуйста скины мы нищие");
  talk("продавай скины на торговой площадке стима");
  talk("я думал удача не барьер но сегодня мне не повезло");

  check(!LocalEvidence.overlayOffer("github.com/googlecolab/colab-mcp Claude Code Установи и подключи к Colab"),"a lesson with a repository is not an ad");
  check(LocalEvidence.overlayOffer("Установи Rubapp бесплатно"),"an install call for an app still counts");

  String trace="----- pid 1 -----\nDALVIK THREADS (2):\n\"Signal Catcher\" daemon prio=10 tid=6 Runnable\n  at x.Other.run(Other.java:1)\n\n"
   +"\"main\" prio=5 tid=1 Native\n  | group=\"main\" sCount=1 obj=0x72fa0eb8\n"
   +"  native: #00 pc 000000000004b350  /apex/com.android.runtime/lib64/bionic/libc.so (syscall+32)\n"
   +"  native: #03 pc 00000000000370e8  /data/app/~~secret==/com.zhiliaoapp.musically-AbC==/lib/arm64/libpine.so (???)\n"
   +"  at top.canyie.pine.enhances.ClassInitMonitor.<clinit>(ClassInitMonitor.java:17)\n  - waiting to lock <0x0a1b> (a java.lang.Object) held by thread 12\n  at X.02nm.run(SourceFile:-1)\n  at java.lang.Object.wait(Native method)\n\n\"nick somebody\" prio=5 tid=2 Waiting\n  at x.Private.chat(Private.java:5)\n";
  String place=CrashReport.freeze(new StringReader(trace));
  check(place.equals("  lib libc.so\n  lib libpine.so\n  at top.canyie.pine.enhances.ClassInitMonitor.<clinit>:17\n  waits for java.lang.Object\n  at X.02nm.run:-1\n  at java.lang.Object.wait\n"),"names from the main thread only: "+place);
  String raw="----- Waiting Channels: pid 77 at 2026 -----\nsysTid=77     0\n\n----- pid 77 at 2026-12-28 17:39:20 -----\nCmd line: x\n\n\"nick\" sysTid=78\n    #00 pc 0001  /system/lib64/libother.so (a+1)\n\n\"aoapp.musically\" sysTid=77\n"
   +"    #00 pc 000000000009c314  /apex/com.android.runtime/lib64/bionic/libc.so!libc.so (offset 0x9c000) (__ioctl+4) (BuildId: be9c)\n"
   +"    #01 pc 0000000000057c60  /apex/com.android.runtime/lib64/bionic/libc.so (ioctl+156) (BuildId: be9c)\n"
   +"    #02 pc 0000000000051ae4  /data/app/~~secret==/com.zhiliaoapp.musically-AbC==/lib/arm64/libpine.so (android::IPCThreadState::talk(bool)+296) (BuildId: 64b5)\n"
   +"    #03 pc 0000000000228544  /system/framework/arm64/boot-framework.oat (art_jni_trampoline+196) (BuildId: 9f52)\n"
   +"    #04 pc 00000000006ebc2c  /system/framework/arm64/boot-framework.oat (android.os.BinderProxy.transact+1084) (BuildId: 9f52)\n\n\"other\" sysTid=79\n    #00 pc 0001  /x/y.oat (x.Private.chat+5)\n";
  place=CrashReport.freeze(new StringReader(raw));
  check(place.equals("  lib libc.so\n  lib libpine.so\n  at android.os.BinderProxy.transact\n"),"the other trace kind: "+place);
  check(CrashReport.freeze(new StringReader("no threads here\n")).isEmpty(),"no main thread, no text");

  long mb=1024L*1024;
  check(OfflineSpeech.weak(3700*mb)&&!OfflineSpeech.weak(5600*mb)&&!OfflineSpeech.weak(0),"4 GB phones run one check at a time");
  check(OfflineSpeech.needed(100*mb)==300*mb&&OfflineSpeech.needed(400*mb)==600*mb,"the recognizer leaves memory for the system");
  check(Core.abi()==2,"the start fix is in the APK, so older APKs get the full one");
  System.out.println("PASS: "+n+" v44 checks");
 }
}

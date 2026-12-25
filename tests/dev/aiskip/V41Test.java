package dev.aiskip;
public final class V41Test {
 static int n;static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
 public static void main(String[] args){
  check(LocalEvidence.overlayOffer("МОЖНО ЗАБРАТЬ\nДень 7 из 7\nSkin\nHolder"),"skin service with a take button");
  check(LocalEvidence.overlayOffer("АКТИВНЫЙ ВЛОЖИТЬ Skin Holder"),"skin service with an invest button");
  check(!LocalEvidence.overlayOffer("skincare routine забрать"),"skincare is not a skin service");
  check(!LocalEvidence.overlayOffer("Skin Holder"),"a name alone is not an offer");
  check(CrashReport.text("native",39,33,"X Y","").contains("build: 39"),"report names the build that crashed");
  check(Dictation.fit("","привет как дела").equals("Привет как дела"),"a new message starts with a capital");
  check(Dictation.fit("Привет,","как дела").equals(" как дела")&&Dictation.fit("Привет ","как дела").equals("как дела"),"one space after typed text");
  check(Dictation.fit("Привет.","как дела").equals(" Как дела")&&Dictation.fit("a"," ").isEmpty(),"new sentence and silence");
  check(Dictation.join("один "," два").equals("один два")&&Dictation.join("","два").equals("два")&&Dictation.join("один","").equals("один"),"phrases are joined");
  long[] s=Streaks.state(5,true,100,200,300,900,1,150);check(s[0]==Streaks.ACTIVE&&s[1]==150,"burning flame");
  s=Streaks.state(5,true,100,200,300,900,1,200);check(s[0]==Streaks.GREY&&s[1]==100,"grey flame counts to its end");
  s=Streaks.state(5,true,100,200,300,900,1,300);check(s[0]==Streaks.OUT&&s[1]==600,"gone out counts to the end of the restore window");
  check(Streaks.state(5,true,100,200,300,900,0,300)[0]==Streaks.NONE&&Streaks.state(5,true,100,200,300,900,1,900)[0]==Streaks.NONE,"nothing to restore");
  check(Streaks.state(0,true,100,200,300,900,1,150)[0]==Streaks.NONE&&Streaks.state(5,false,100,200,300,900,1,150)[0]==Streaks.NONE&&Streaks.state(5,true,0,0,0,0,0,150)[0]==Streaks.NONE,"no streak or no deadline");
  check(Streaks.left(7199).startsWith("1 ")&&Streaks.left(3599).startsWith("59 ")&&Streaks.left(20).startsWith("1 "),"time is rounded down");
  check("22".equals(Streaks.peer("0:1:11:22","11"))&&"11".equals(Streaks.peer("0:1:11:22","22"))&&Streaks.peer("0:1:11:22","33")==null&&Streaks.peer("777","11")==null,"the other person in a chat");
  java.util.TimeZone z=java.util.TimeZone.getTimeZone("Europe/Kiev");long evening=1798228800000L;check(Streaks.day(evening,evening+60000,z)==0&&Streaks.day(evening,evening+86400000L,z)==1&&Streaks.day(evening,evening+3*86400000L,z)==3,"calendar days");
  System.out.println("PASS: "+n+" v41 checks");
 }
}

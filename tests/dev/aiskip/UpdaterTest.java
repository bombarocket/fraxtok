package dev.aiskip;
public final class UpdaterTest {
 static int checks;
 static void check(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 public static void main(String[] args){
  check(Updater.parse(null,19)==null,"null json ignored");
  check(Updater.parse("",19)==null,"empty json ignored");
  check(Updater.parse("{\"build\":19,\"version\":\"v19\",\"apkUrl\":\"https://example.com/a.apk\"}",19)==null,"same build does not trigger update");
  check(Updater.parse("{\"build\":18,\"version\":\"v18\",\"apkUrl\":\"https://example.com/a.apk\"}",19)==null,"older build does not trigger update");
  check(Updater.parse("{\"build\":20,\"version\":\"v20\",\"apkUrl\":\"http://example.com/a.apk\"}",19)==null,"non-https url rejected");
  check(Updater.parse("{\"build\":20,\"minBuild\":20,\"apkUrl\":\"https://example.com/a.apk\"}",19).required,"minBuild above current makes update required");
  check(!Updater.parse("{\"build\":20,\"minBuild\":19,\"apkUrl\":\"https://example.com/a.apk\"}",19).required,"minBuild at current stays optional");
  Updater.Info newer=Updater.parse("{\"build\":20,\"version\":\"v20-fast\",\"apkUrl\":\"https://github.com/bombarocket/fraxtok/releases/download/v20/app.apk\",\"notes\":\"Bug fixes\"}",19);
  check(newer!=null&&newer.build==20&&"v20-fast".equals(newer.version)&&"Bug fixes".equals(newer.notes),"newer valid update parsed");
  long h=3600000L,now=1000*h;
  check(Updater.due(now,0),"first check runs");
  check(!Updater.due(now,now-60000),"a minute later no second check");
  check(Updater.due(now,now-Updater.EVERY),"coming back later checks again");
  check(Updater.due(now,now+h),"clock moved back does not stop checks");
  check(Updater.snoozed(20,20,now-h,now),"later hides the build for a day");
  check(!Updater.snoozed(20,20,now-24*h,now),"a day later it is offered again");
  check(!Updater.snoozed(21,20,now-h,now),"a newer build is offered at once");
  check(!Updater.snoozed(20,20,0,now),"an old dismissal without time is offered again");
  System.out.println("PASS: "+checks+" updater checks");
 }
}

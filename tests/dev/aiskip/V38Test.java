package dev.aiskip;

import java.util.Arrays;
import java.util.TimeZone;

public final class V38Test {
 static int n;
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);n++;}
 public static void main(String[] args){
  check(Updater.MOD_BUILD==49&&"v47.2".equals(Updater.MOD_VERSION),"build");
  check(Updater.shouldShowNotes(37,38)&&!Updater.shouldShowNotes(38,38)&&!Updater.shouldShowNotes(39,38),"upgrade");
  check(AdReport.validKind("missed_ad")&&AdReport.validKind("false_ad")&&!AdReport.validKind("x"),"types");
  check(!AdReport.validId(null)&&!AdReport.validId("12345678\nother")&&!AdReport.validId("123"),"id");
  check(AdReport.text("false_ad","123456789",15,38).equals("kind: false_ad\nvideo: 123456789\nsecond: 15\nbuild: 38"),"allowlist");
  check(AdReport.fresh(120000,10,100)&&!AdReport.fresh(120001,10,100)&&!AdReport.fresh(10,101,100),"stale");
  check(Badges.own("@FrAspix1")&&!Badges.own("fraspix11")&&!Badges.own(null),"exemption");
  check(FeedFilters.inRange(5000,5,60)&&FeedFilters.inRange(60000,5,60)&&FeedFilters.inRange(0,5,60),"inclusive");
  check(!FeedFilters.inRange(4999,5,60)&&!FeedFilters.inRange(60001,5,60)&&!FeedFilters.inRange(800,5,0),"thresholds");
  check("1234".equals(ExactDisplay.count(1234L,"1,2 тыс.",true)),"ru");
  check("1234567890".equals(ExactDisplay.count(1234567890,"1.2B",true)),"en");
  check(ExactDisplay.count(1250L,"€1.25K",true)==null&&ExactDisplay.count(-1L,"",false)==null,"unrelated");
  TimeZone.setDefault(TimeZone.getTimeZone("GMT+02:00"));
  check("01.01.2024 02:00".equals(ExactDisplay.date(1704067200)),"seconds");
  check("01.01.2024 02:00".equals(ExactDisplay.date(1704067200000L)),"millis");
  check(ExactDisplay.date(0)==null&&ExactDisplay.date(Long.MAX_VALUE)==null,"invalid dates");
  ScreenHistory h=new ScreenHistory();
  check(h.append(Arrays.asList(new ScreenHistory.Cell(null,1,0,"12 дек. 2026 г., 14:05","center"),
    new ScreenHistory.Cell(null,2,20,"test","right")),1)==ScreenHistory.Step.ENOUGH,"limit");
  check(h.size()==1&&"12 дек. 2026 г., 14:05".equals(h.ordered().get(0).displayDate),"header on boundary");
  System.out.println("PASS: "+n+" v38 checks");
 }
}

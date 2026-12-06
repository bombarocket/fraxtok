package dev.aiskip;
public class StatsTest {
 static int checks;
 static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  long t=1796515200000L; // 2026-12-06 00:00 UTC
  check(Stats.today(t).equals("2026-12-06"),"UTC day");
  check(Stats.today(t+86399000L).equals("2026-12-06"),"same day until midnight UTC");
  check(Stats.due("",t,true),"first run pings");
  check(!Stats.due("2026-12-06",t+3600000L,true),"once per day");
  check(Stats.due("2026-12-06",t+86400000L,true),"next day pings again");
  check(!Stats.due("",t,false),"disabled never pings");
  check(Stats.PING_URL.startsWith("https://github.com/bombarocket/tiktok-you-updates/releases/download/")&&Stats.PING_URL.indexOf('?')<0,"plain public URL without parameters");
  System.out.println("StatsTest: "+checks+" checks passed");
 }
}

package dev.aiskip;
import java.util.*;
/** New Year dates, unread counters and the yearly recap. */
public final class V45Test {
 static int n;static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
 static Calendar at(int y,int m,int d,int h){Calendar c=Calendar.getInstance();c.clear();c.set(y,m-1,d,h,0);return c;}
 public static void main(String[] args){
  check(!Season.on(at(2026,12,19,23)),"19 Dec is early");check(Season.on(at(2026,12,20,0)),"20 Dec");check(Season.on(at(2027,1,14,23)),"14 Jan");check(!Season.on(at(2027,1,15,0)),"15 Jan is late");check(!Season.on(at(2026,7,5,0)),"summer");
  check(Season.year(at(2026,12,31,23))==2026&&Season.year(at(2027,1,3,1))==2026,"January still shows the last year");
  check(Season.night(at(2026,12,31,15))==-1&&Season.night(at(2026,12,30,20))==-1&&Season.night(at(2027,1,1,1))==-1,"only the evening of 31 Dec");
  check(Season.night(at(2026,12,31,18))==18*3600000L,"until noon on 1 Jan");
  Map<String,Integer> m=new HashMap<>();m.put("0:1:10:20",6);m.put("0:2:10:30",9);
  check(Unread.find(m,"0:1:10:20")==6&&Unread.find(m,"20")==6,"by chat and by person");check(Unread.find(m,"30")==0&&Unread.find(m,"2")==0&&Unread.find(m,null)==0,"a group is not a person");
  check(Unread.label(0).isEmpty()&&Unread.label(6).equals("+6")&&Unread.label(250).equals("+99"),"labels");
  Recap.Year y=new Recap.Year();
  String friend=Recap.messages(y,Arrays.asList(new String[]{"0:1:10:20","40"},new String[]{"0:1:10:21","7"},new String[]{"0:2:10:30","900"},new String[]{"x",null}),"10");
  check(friend.equals("20")&&y.busiest==40&&y.messages==947&&y.chats==3,"the busiest chat is a person, not a group");
  y.friend="@pal";y.skips=21;y.saved=59000;check(Recap.facts(y,false,true).size()==2,"less than a minute and no streak are left out");
  check(!Recap.facts(y,false,true).get(1)[1].contains("pal")&&Recap.facts(y,true,true).get(1)[1].contains("@pal"),"the name only when asked");
  check(Recap.facts(y,false,true).get(0)[1].equals("реклама пропущена"),"21 реклама");y.skips=1234;check(Recap.facts(y,false,true).get(0)[0].equals("1\u00a0234"),"thousands");
  check(Recap.facts(new Recap.Year(),true,true).isEmpty(),"nothing to show");
  Recap.Year c=new Recap.Year();Recap.days(c,Arrays.asList(new String[]{"2026-02-28","3"},new String[]{"2026-03-01","9"},new String[]{"2026-03-02","1"},new String[]{"2026-05-10","4"},new String[]{null,"5"}));
  check(c.days==4&&c.row==3&&c.best==9&&c.months[2]==10,"days, run over the month's end and months");check(Recap.day(c.bestDay,true).equals("1 марта"),"day");
  Recap.hours(c,Arrays.asList(new String[]{"02","5"},new String[]{"21","11"}));check(c.night==5&&c.hour==21,"night and usual hour");
  check(Recap.chatFacts(c,true,true).isEmpty()&&Recap.details(c,true).isEmpty(),"no messages, no chats picture");c.messages=17;c.mine=10;c.chats=2;c.busiest=9;c.friend="@pal";
  check(Recap.chatFacts(c,false,true).size()==3&&!Recap.chatFacts(c,false,true).get(1)[1].contains("pal")&&Recap.chatFacts(c,false,true).get(0)[1].contains("10 от меня, 7 мне"),"chats picture without a name");
  for(int i=0;i<=30;i++)FeedStats.add("a",1000+i*100);FeedStats.add("a",60000);FeedStats.add("b",60100);FeedStats.add("b",60200);
  check(FeedStats.videos==1&&FeedStats.ms==3100,"a pause is not watch time, a skipped video is not counted");
  Friends.Person<String> p1=new Friends.Person<>(),p2=new Friends.Person<>(),p3=new Friends.Person<>();p1.ready.addAll(Arrays.asList("a1","a2","a3"));p2.ready.add("b1");p3.done=true;
  int[] turn={0};List<Friends.Person<String>> all=Arrays.asList(p1,p3,p2);check(Friends.next(all,turn,2).equals(Arrays.asList(p1,p2))&&turn[0]==0,"people without videos are skipped");
  check(Friends.take(Arrays.asList(p1,p2),2).equals(Arrays.asList("a1","b1","a2")),"people take turns");
  check(!TrafficPlan.warmNext(false,true,9000,1),"no fetching ahead on mobile data");check(TrafficPlan.warmNext(true,true,9000,1),"next video after the current one");check(!TrafficPlan.warmNext(true,false,5000,1),"current video first");
  check(TrafficPlan.order(Arrays.asList("https://a/1","https://b/1","https://a/2"),new HashSet<>(Arrays.asList("a"))).equals(Arrays.asList("https://b/1","https://a/1","https://a/2")),"refused server goes last");
  System.out.println("V45Test: "+n+" checks");
 }
}

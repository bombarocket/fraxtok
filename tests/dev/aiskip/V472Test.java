package dev.aiskip;

import java.util.*;

public final class V472Test {
 static int n;
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);n++;}
 static Friends.Person<String> p(String uid){Friends.Person<String> p=new Friends.Person<>();p.uid=uid;p.story=true;return p;}
 static String ids(List<Friends.Person<String>> l){StringBuilder b=new StringBuilder();for(Friends.Person<String> p:l)b.append(p.uid).append(' ');return b.toString().trim();}
 public static void main(String[] a){
  List<Friends.Person<String>> all=Arrays.asList(p("1"),p("2"),p("3"),p("4"));Map<String,Long> seen=new HashMap<>();
  check(ids(Friends.longestAgo(all,seen)).equals("1 2 3 4")&&Friends.fresh(all,seen)==4,"TikTok's order when nobody was shown");
  seen.put("1",500L);seen.put("2",300L);
  check(ids(Friends.longestAgo(all,seen)).equals("3 4 2 1")&&Friends.fresh(all,seen)==2,"new people first, then shown longest ago");
  long now=100L*86400000;String text=Friends.writeSeen(new HashMap<String,Long>(){{put("7",now-1000);put("8",now-2000);}});
  check(text.equals("7:"+(now-1000)+",8:"+(now-2000)),"newest first "+text);
  check(Friends.readSeen(text,now).equals(new HashMap<String,Long>(){{put("7",now-1000);put("8",now-2000);}}),"read back");
  check(Friends.readSeen(text,now+2L*86400000).isEmpty(),"forgotten after a day");
  check(Friends.readSeen("",now).isEmpty()&&Friends.readSeen("x:1,5,6:,9:"+(now+5),now).isEmpty(),"broken or future entries");
  Map<String,Long> many=new HashMap<>();for(int i=1;i<=900;i++)many.put(""+i,now-i);
  Map<String,Long> kept=Friends.readSeen(Friends.writeSeen(many),now);check(kept.size()==400&&kept.containsKey("1")&&!kept.containsKey("900"),"the list stays short");
  System.out.println("V472 "+n+" checks");
 }
}

package dev.aiskip;
import java.io.*;import java.util.*;
public final class AdBaseTest {
 static int checks;static void check(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 static SkipPolicy.Segment seg(long s,long e,double c,boolean b,String t){return new SkipPolicy.Segment(s,e,c,b,t);}
 public static void main(String[] a)throws Exception{
  String id="7300000000000000001",other="7300000000000000002";
  Map<String,SkipPolicy.Segment[]> m=AdBase.parse(new StringReader("# comment\n"+id+",300,420,VPN\n"+id+",100,150,CASES\r\n"+other+",0,90,NEWKIND\nbad,1,2,VPN\n"+other+",50,40,VPN\n"+other+",5,x,VPN\n,,,\n"));
  check(m.size()==2&&m.get(id).length==2&&m.get(other).length==1,"only good lines are read");
  SkipPolicy.Segment s=m.get(id)[0];check(s.start==10000&&s.end==15000&&s.kind()==AdCategory.CASES,"sorted, tenths become ms, kind kept");
  check(m.get(other)[0].kind()==AdCategory.OTHER,"unknown kind reads as other");
  check(AdCategory.gate(m.get(id),AdCategory.VPN.bit()).length==2&&!AdCategory.gate(m.get(id),AdCategory.VPN.bit())[1].clear,"switched off kind does not skip on its own");
  SkipPolicy p=new SkipPolicy();p.reset(id);p.update(id,9900,60000,1000,m.get(id),true);SkipPolicy.Segment hit=p.update(id,10050,60000,1150,m.get(id),true);check(hit!=null&&hit.end==15000,"a shared mark skips by itself");
  StringBuilder many=new StringBuilder();for(int i=0;i<40;i++)many.append(id).append(',').append(i*20).append(',').append(i*20+15).append(",VPN\n");check(AdBase.parse(new StringReader(many.toString())).get(id).length==AdBase.PER_VIDEO,"marks per video are limited");
  SkipPolicy.Segment ad=seg(10000,15040,.95,true,"скачай vpn"),weak=seg(20000,25000,.8,true,"казино"),loose=seg(30000,33000,.95,false,"казино");
  String r=AdBase.report(id,60000,new SkipPolicy.Segment[]{ad,weak,loose},42);
  check(("kind: ad_mark\nvideo: "+id+"\nlength: 600\nbuild: 42\nad: 100,150,VPN").equals(r),"report has only sure marks and no text from the video: "+r);
  check(AdBase.report(id,60000,new SkipPolicy.Segment[]{weak},42)==null,"nothing sure, nothing sent");
  check(AdBase.report(id,60000,new SkipPolicy.Segment[]{seg(0,40000,.95,true,"vpn")},42)==null,"a video that is mostly ad is not shared");
  check(AdBase.report("abc",60000,new SkipPolicy.Segment[]{ad},42)==null&&AdBase.report(id,0,new SkipPolicy.Segment[]{ad},42)==null,"bad id or length refused");
  String sent="";for(int i=0;i<150;i++)sent=AdBase.remember(sent,"id"+i);check(sent.split(",").length==100&&sent.endsWith("id149")&&sent.startsWith("id50,"),"remembers the last 100 videos");
  check(AdBase.marks(id).length==0&&!AdBase.has(id),"empty until loaded");
  System.out.println("PASS: "+checks+" shared ad list checks");
 }
}

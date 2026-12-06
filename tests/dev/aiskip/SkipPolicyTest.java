package dev.aiskip;
public class SkipPolicyTest {
 static int checks;
 static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  SkipPolicy p=new SkipPolicy();SkipPolicy.Segment a=new SkipPolicy.Segment(10000,15000,.98,true),b=new SkipPolicy.Segment(20000,24000,.99,true);SkipPolicy.Segment[] both={a,b};
  check(p.update("a",9000,30000,1000,both,true)==null,"preload does not jump early");
  check(p.update("a",10050,30000,2000,both,true)==a,"crossing skips a ready segment");
  check(p.update("a",10100,30000,2100,both,true)==null,"does not repeat a skip");
  p.reset("a");check(p.update("a",12500,30000,3000,both,true)==null,"late analysis never jumps automatically");
  check(p.manual(12500,30000,both)==a,"late result offers manual skip");
  p.reset("a");p.update("a",9000,30000,1000,both,true);p.suppress(a.start);
  check(p.update("a",10100,30000,2100,both,true)==null,"undo suppresses repeat");
  check(p.update("a",19000,30000,11000,both,true)==null,"approach second ad");
  check(p.update("a",20100,30000,12100,both,true)==b,"multiple ads are independent");
  p.reset("a");p.update("a",1000,30000,1000,both,true);
  check(p.update("a",10100,30000,1200,both,true)==null,"user seek is not overridden");
  p.reset("a");check(p.update("a",10020,30000,1000,new SkipPolicy.Segment[]{new SkipPolicy.Segment(10000,15000,.98,false)},true)==null,"uncertain boundary is manual only");
  p.reset("a");check(p.update("a",10020,30000,1000,new SkipPolicy.Segment[]{new SkipPolicy.Segment(10000,15000,.8,true)},true)==null,"low confidence is manual only");
  p.reset("a");check(p.update("a",10020,30000,1000,both,false)==null,"manual mode never auto seeks");
  check(!new SkipPolicy.Segment(-1,15000,.9,true).valid(30000),"negative boundary invalid");
  check(!new SkipPolicy.Segment(10000,40000,.9,true).valid(30000),"past-end boundary invalid");
  check(p.update("new-video",10050,30000,3000,both,true)==a,"new video clears suppression");
  check(SkipPolicy.canSeek(a,12000,30000),"live position inside ad permits skip");
  check(!SkipPolicy.canSeek(a,16000,30000),"stale button after ad cannot seek back into ordinary content");
  check(!SkipPolicy.canSeek(a,9000,30000),"queued action cannot skip before the real ad begins");
  p.reset("late");p.update("late",11000,30000,1000,new SkipPolicy.Segment[0],true);
  check(p.update("late",12000,30000,2000,both,true)==a,"continuous playback skips remaining confirmed late ad");
  p.reset("past");p.update("past",15000,30000,1000,new SkipPolicy.Segment[0],true);
  check(p.update("past",16000,30000,2000,both,true)==null,"late result after ad cannot rewind ordinary video");
  SkipPolicy.Segment pending=new SkipPolicy.Segment(10000,15000,.82,false);
  p.reset("confirm");check(p.update("confirm",11000,30000,1000,new SkipPolicy.Segment[]{pending},true)==null,"pending mark never auto skips");
  check(p.update("confirm",12000,30000,2000,both,true)==a,"confirming a pending mark can skip remaining ad during continuous playback");
  p.reset("undo-pending");p.update("undo-pending",11000,30000,1000,new SkipPolicy.Segment[]{pending},true);p.suppress(a.start);check(p.update("undo-pending",12000,30000,2000,both,true)==null,"confirmation respects undo of the pending segment");
  p.reset("first-late");p.update("first-late",12000,30000,1000,both,true);check(p.update("first-late",12500,30000,1500,both,true)==null,"joining inside an already ready segment does not arm it a tick later");
  SkipPolicy.Segment mid=new SkipPolicy.Segment(10000,15000,.92,true);
  p.reset("tick");check(p.update("tick",10300,30000,1000,new SkipPolicy.Segment[]{mid},true)==mid,"first tick within 400ms still arms auto skip");
  p.reset("late-92");p.update("late-92",11000,30000,1000,new SkipPolicy.Segment[0],true);check(p.update("late-92",12000,30000,2000,new SkipPolicy.Segment[]{mid},true)==mid,"late confirmed ad at 0.92 confidence still auto skips");
  SkipPolicy.Segment s1=new SkipPolicy.Segment(5000,10000,.96,true),s2=new SkipPolicy.Segment(11200,15000,.95,true),s3=new SkipPolicy.Segment(16500,22000,.97,true);
  SkipPolicy.Segment[] three={s1,s2,s3};
  p.reset("multi-3");
  check(p.update("multi-3",4000,30000,1000,three,true)==null,"approach ad 1 of 3");
  check(p.update("multi-3",5100,30000,2000,three,true)==s1,"auto-skip ad 1 of 3");
  p.noteAutoSeek(s1.end,2010);
  check(p.update("multi-3",10050,30000,2100,three,true)==null,"programmatic jump after ad 1 keeps playback continuous");
  check(p.update("multi-3",11300,30000,3200,three,true)==s2,"close ad 2 within 2.5s auto-skips immediately without hold");
  p.noteAutoSeek(s2.end,3210);
  check(p.update("multi-3",15050,30000,3300,three,true)==null,"programmatic jump after ad 2 keeps ad 3 armed");
  check(p.update("multi-3",16600,30000,4800,three,true)==s3,"ad 3 auto-skips cleanly");
  SkipPolicy.Segment[] loud=SkipPolicy.aggressive(new SkipPolicy.Segment[]{new SkipPolicy.Segment(10000,15000,.8,false),new SkipPolicy.Segment(20000,24000,.7,false)});
  check(loud[0].clear&&loud[0].confidence>=.9,"skip-all promotes a confident unverified mark to automatic");
  check(!loud[1].clear,"skip-all keeps weak marks manual");
  p.reset("z");check(p.update("z",10020,30000,1000,loud,true)!=null,"skip-all auto-skips a local speech mark");
  System.out.println("PASS: "+checks+" playback policy checks");
 }
}

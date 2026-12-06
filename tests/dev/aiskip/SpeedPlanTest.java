package dev.aiskip;
public class SpeedPlanTest {
 static int checks;static void check(boolean v,String name){checks++;if(!v)throw new AssertionError(name);}
 public static void main(String[]args){
  check(SpeedPlan.inlineLimit(true,true,true)==8*1024*1024,"fast Wi-Fi avoids Files processing for small excerpts");
  check(SpeedPlan.inlineLimit(false,true,true)==512*1024,"mobile transport allowance stays conservative");
  check(SpeedPlan.inlineLimit(true,true,false)==1024*1024,"traffic saver is available when fast mode is off");
  check("MINIMAL".equals(SpeedPlan.thinkingLevel("gemini-3.6-flash",true,false)),"Flash 3.6 discovery no longer defaults to medium thinking");
  check("LOW".equals(SpeedPlan.thinkingLevel("gemini-3.6-flash",true,true)),"boundary check retains low thinking");
  check("LOW".equals(SpeedPlan.thinkingLevel("gemini-3.8-flash",true,false)),"3.8 uses its supported LOW setting, never unsupported MINIMAL");
  check("".equals(SpeedPlan.thinkingLevel("unknown",true,false)),"unknown models do not receive unsupported thinking parameters");
  check(SpeedPlan.thinkingBudget("gemini-2.5-flash",true,false)==0,"2.5 discovery uses supported budget control");
  check(SpeedPlan.thinkingBudget("gemini-2.5-flash-lite",true,true)==512,"2.5 verification retains bounded thinking");
  check(SpeedPlan.thinkingBudget("gemini-3.8-flash",true,false)==-1,"3.x receives level rather than 2.5 budget");
  check(SpeedPlan.prefetch(true,false,true,"gemini-3.1-flash-lite",101,false),"cheap next opening can prepare after first current result");
  check(!SpeedPlan.prefetch(true,false,true,"gemini-3.6-flash",20,false),"fallback 20/day model cannot consume speculative requests");
  check(!SpeedPlan.prefetch(true,false,true,"gemini-3.1-flash-lite",100,false),"low daily headroom disables early preparation");
  check(!SpeedPlan.prefetch(true,false,true,"gemini-3.1-flash-lite",500,true),"known server pause disables preparation despite local headroom");
  check(!SpeedPlan.prefetch(false,false,true,"gemini-3.1-flash-lite",500,false),"legacy saver still waits for completion");
  System.out.println("PASS: "+checks+" fast inference and transport checks");
 }
}

package dev.aiskip;
public class CompactPlanTest {public static void main(String[]args){
 if(CompactPlan.frames(48,false)!=48||CompactPlan.frames(60,false)!=60||CompactPlan.frames(180,false)!=64)throw new AssertionError("bounded discovery coverage");
 if(!CompactPlan.precise(CompactPlan.step(12,true))||!CompactPlan.precise(CompactPlan.step(48,true))||CompactPlan.precise(CompactPlan.step(100,true)))throw new AssertionError("sparse long verification never promises fine visual boundaries");
 if(CompactPlan.reservation(23000000,177000,true)>=CompactPlan.reservation(23000000,177000,false))throw new AssertionError("mobile download preflight no longer always reserves a duplicate original upload");
 if(CompactPlan.tokens(50,50,3000)<18000)throw new AssertionError("images reserve their larger LOW image token cost rather than video-frame cost");
 System.out.println("PASS: 8 compact sampling and traffic checks");
}}

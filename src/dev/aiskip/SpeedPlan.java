package dev.aiskip;
/** Transport and inference choices; commercial evidence/seek rules are unchanged. */
public final class SpeedPlan {
 public static int inlineLimit(boolean wifi,boolean save,boolean fast){return wifi&&fast?8*1024*1024:TrafficPlan.inlineLimit(wifi,save);}
 public static String thinkingLevel(String model,boolean fast,boolean verification){
  if(!fast)return "gemini-3.1-flash-lite".equals(model)||"gemini-3.5-flash-lite".equals(model)?"MINIMAL":"";
  if("gemini-3.8-flash".equals(model))return "LOW";
  if("gemini-3.5-flash".equals(model)||"gemini-3.6-flash".equals(model)||"gemini-3.7-flash".equals(model)||"gemini-3-flash-preview".equals(model))return verification?"LOW":"MINIMAL";
  return "gemini-3.1-flash-lite".equals(model)||"gemini-3.5-flash-lite".equals(model)?"MINIMAL":"";
 }
 public static int thinkingBudget(String model,boolean fast,boolean verification){return fast&&("gemini-2.5-flash".equals(model)||"gemini-2.5-flash-lite".equals(model))?(verification?512:0):-1;}
 public static boolean prefetch(boolean fast,boolean completed,boolean firstResult,String actualModel,int remaining,boolean paused){return !paused&&("gemini-3.1-flash-lite".equals(actualModel)||"gemini-3.5-flash-lite".equals(actualModel))&&remaining>(completed?50:100)&&(completed||fast&&firstResult);}
}

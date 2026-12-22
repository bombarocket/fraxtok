package dev.aiskip;

import android.content.Context;
import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.graphics.Rect;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Pattern;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/** TikTok 47.9.3 UI formatters. Only reformat numeric inputs, never infer a total from rounded text. */
final class ExactDisplay {
 static final String COUNTS="feed_exact_counts",DATES="feed_exact_dates";
 private static final Pattern COMPACT=Pattern.compile("(?iu)\\s*[0-9.,\\s\\u00a0\\u202f]+(?:[kmbкм]|тыс\\.?|млн\\.?|млрд\\.?)\\s*");
 private ExactDisplay(){}

 static String count(Number number,CharSequence rendered,boolean shared){
  if(!(number instanceof Long||number instanceof Integer)||number.longValue()<1000||rendered==null||rendered.length()==0)return null;
  if(shared&&!COMPACT.matcher(rendered).matches())return null;
  return Long.toString(number.longValue());
 }
 static String date(long time){
  // The callers use both Unix seconds and milliseconds. Ignore durations and sentinels.
  if(time>=946684800L&&time<4102444800L)time*=1000;
  if(time<946684800000L||time>=4102444800000L)return null;
  return new SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.US).format(new Date(time));
 }
 private static boolean installed;
 static boolean enabled(){return Bridge.prefs!=null&&(Bridge.prefs.getBoolean(COUNTS,false)||Bridge.prefs.getBoolean(DATES,false));}

 // Preloaded feed cells may have rendered before the formatters were installed. Only touch
 // the focused cell after scrolling settles, using the original model values, never rounded labels.
 static void focus(Object aweme,String id){
  if(!enabled())return;
  Bridge.MAIN.postDelayed(()->refresh(aweme,id),550);
  Bridge.MAIN.postDelayed(()->refresh(aweme,id),2200);
 }
 private static int likesId,dateId;
 private static void refresh(Object aweme,String id){
  try{
   Activity a=Bridge.activity.get();
   if(a==null||a.isFinishing()||!id.equals(Bridge.currentId)||!enabled())return;
   if(!id.equals(Bridge.call(Bridge.getAweme(Bridge.controller.get()),"getAid")))return;
   View root=a.findViewById(android.R.id.content);
   if(root==null||!root.hasWindowFocus())return;
   if(likesId==0)likesId=a.getResources().getIdentifier("gei","id",a.getPackageName());
   if(dateId==0)dateId=a.getResources().getIdentifier("tv_post_time","id",a.getPackageName());
   TextView[] slots=new TextView[2];
   visible(root,slots,new Rect(),0);
   if(slots[0]!=null&&Bridge.prefs.getBoolean(COUNTS,false)){
    Number likes=(Number)Bridge.call(Bridge.call(aweme,"getStatistics"),"getDiggCount");
    String full=count(likes,slots[0].getText(),true);
    if(full!=null){
     if(android.os.Build.VERSION.SDK_INT>=26)slots[0].setAutoSizeTextTypeUniformWithConfiguration(8,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
     slots[0].setText(full);
    }
   }
   if(slots[1]!=null&&Bridge.prefs.getBoolean(DATES,false)){
    String when=date(((Number)Bridge.call(aweme,"getCreateTime")).longValue());
    if(when!=null)slots[1].setText("· "+when);
   }
  }catch(Exception ignored){}
 }
 private static void visible(View v,TextView[] slots,Rect rect,int depth){
  if(depth>60||v.getVisibility()!=View.VISIBLE||v.getAlpha()==0)return;
  if(v instanceof TextView&&(v.getId()==likesId||v.getId()==dateId)&&v.getGlobalVisibleRect(rect)&&rect.height()>=v.getHeight()*.9f){
   slots[v.getId()==likesId?0:1]=(TextView)v;
  }
  if(v instanceof ViewGroup){
   ViewGroup g=(ViewGroup)v;
   for(int i=0;i<g.getChildCount()&&(slots[0]==null||slots[1]==null);i++)visible(g.getChildAt(i),slots,rect,depth+1);
  }
 }

 static synchronized void install(ClassLoader cl){
  if(installed)return;
  installed=true;
  int n=0;
  for(String name:new String[]{"0FMX.LIZIZ","0J1e.LIZ","08aQ.LIZ","0u1C.LIZ","00P5.LIZ"})
   n+=attach(cl,name,false);
  for(String name:new String[]{"088q.LIZJ","088q.LJII","088q.LJI","18Qp.LIZ","0EFa.LJFF","0EFa.LJI","0EFa.LJIILIIL","0EFa.LIZIZ"})
   n+=attach(cl,name,true);
  android.util.Log.i("AISkip","Exact display formatters="+n);
 }
 private static int attach(ClassLoader cl,String name,boolean dates){
  try{
   String[] part=name.split("\\.");
   boolean shared="00P5".equals(part[0]);
   Class<?> type=Class.forName("X."+part[0],false,cl);
   Class<?>[] args=shared?new Class<?>[]{Number.class,Class.forName("X.00RD",false,cl),int.class,Boolean.class,int.class}:
    dates&&!"0EFa".equals(part[0])?new Class<?>[]{long.class,Context.class}:new Class<?>[]{long.class};
   Method m=type.getDeclaredMethod(part[1],args);
   if(m.getReturnType()!=String.class&&m.getReturnType()!=CharSequence.class)return 0;
   Pine.hook(m,new MethodHook(){
    @Override public void afterCall(Pine.CallFrame frame){
     try{
      if(Bridge.prefs==null||!Bridge.prefs.getBoolean(dates?DATES:COUNTS,false))return;
      Object old=frame.getResult();
      if(!(old instanceof CharSequence)||((CharSequence)old).length()==0)return;
      Number value=(Number)frame.args[0];
      String text=dates?date(value.longValue()):count(value,(CharSequence)old,shared);
      if(text!=null)frame.setResult(text);
     }catch(RuntimeException ignored){}
    }
   });
   return 1;
  }catch(Throwable e){android.util.Log.w("AISkip","Display unavailable "+name+" "+e.getClass().getSimpleName());return 0;}
 }
}

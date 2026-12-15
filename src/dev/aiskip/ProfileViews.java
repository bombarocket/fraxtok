package dev.aiskip;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.json.JSONArray;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/**
 * Repeat profile views. TikTok's "Profile views" list keeps one row per viewer with the time of their latest visit
 * (ProfileViewerInfo.last_view_time). Every time a row is shown, a new last_view_time for the same user is a new visit:
 * it is stored on the device, and the row gets "N visits" next to the name. Counting starts once FraxTok is installed;
 * visits made between two openings of the list are counted as one, so the number is a lower bound.
 */
final class ProfileViews {
 private static final String PREFS="fraxtok_profile_views",TAG="fraxtok-views";
 private static final int MAX_VISITS=500;
 private static boolean installed;
 private static volatile Field infoField,timeField,userField;
 private ProfileViews(){}

 static synchronized void install(ClassLoader loader){
  if(installed)return;
  try{
   Class<?> cell=Class.forName("com.ss.android.ugc.profile.business.ci.viewer.ui.ProfileViewerCell",false,loader);
   Class<?> info=Class.forName("com.ss.android.ugc.profile.business.ci.viewer.api.ProfileViewerInfo",false,loader);
   timeField=info.getDeclaredField("lastViewTime");timeField.setAccessible(true);
   userField=info.getDeclaredField("user");userField.setAccessible(true);
   Method bind=null;
   for(Method m:cell.getDeclaredMethods())if(m.getName().equals("onBindItemView")&&m.getParameterTypes().length==1&&!m.isBridge()){bind=m;break;}
   if(bind==null){android.util.Log.w("AISkip","Profile views: bind not found");return;}
   final Class<?> infoClass=info;
   Pine.hook(bind,new MethodHook(){@Override public void afterCall(Pine.CallFrame frame){
    try{onBind(frame.thisObject,frame.args[0],infoClass);}catch(Throwable t){android.util.Log.w("AISkip","Profile views bind: "+t.getClass().getSimpleName());}
   }});
   installed=true;android.util.Log.i("AISkip","Profile view counter installed");
  }catch(Throwable t){android.util.Log.w("AISkip","Profile views unavailable: "+t.getClass().getSimpleName());}
 }

 private static Field infoField(Class<?> item,Class<?> info){
  Field f=infoField;
  if(f!=null&&f.getDeclaringClass().isAssignableFrom(item))return f;
  for(Class<?> c=item;c!=null&&c!=Object.class;c=c.getSuperclass())for(Field x:c.getDeclaredFields())if(x.getType()==info){x.setAccessible(true);infoField=x;return x;}
  return null;
 }

 private static void onBind(Object cell,Object item,Class<?> infoClass)throws Exception{
  if(item==null)return;
  Field f=infoField(item.getClass(),infoClass);if(f==null)return;
  Object info=f.get(item);if(info==null)return;
  long time=timeField.getLong(info);Object user=userField.get(info);if(user==null||time<=0)return;
  String uid=call(user,"getUid");if(uid==null||uid.isEmpty())return;
  View row=itemView(cell);if(row==null)return;
  int visits=record(row.getContext(),uid,time);
  label(row,call(user,"getNickname"),call(user,"getUniqueId"),visits);
 }

 private static View itemView(Object holder){for(Class<?> c=holder.getClass();c!=null;c=c.getSuperclass())try{Field f=c.getDeclaredField("itemView");f.setAccessible(true);Object v=f.get(holder);return v instanceof View?(View)v:null;}catch(NoSuchFieldException ignored){}catch(Throwable t){return null;}return null;}

 private static String call(Object o,String name){try{Object v=o.getClass().getMethod(name).invoke(o);return v==null?null:v.toString();}catch(Throwable t){return null;}}

 /** Stores the visit time if it is new for this viewer and returns how many distinct visits are known. */
 static synchronized int record(Context c,String uid,long time){
  SharedPreferences p=c.getSharedPreferences(PREFS,0);
  try{
   JSONArray a=new JSONArray(p.getString(uid,"[]"));
   for(int i=0;i<a.length();i++)if(a.optLong(i)==time)return a.length();
   a.put(time);
   if(a.length()>MAX_VISITS){JSONArray b=new JSONArray();for(int i=a.length()-MAX_VISITS;i<a.length();i++)b.put(a.optLong(i));a=b;}
   p.edit().putString(uid,a.toString()).apply();
   return a.length();
  }catch(Exception e){p.edit().putString(uid,"["+time+"]").apply();return 1;}
 }

 static int visits(Context c,String uid){try{return new JSONArray(c.getSharedPreferences(PREFS,0).getString(uid,"[]")).length();}catch(Exception e){return 0;}}

 /** Appends the visit count to the row's name text (it is set again on every bind, so this stays idempotent). */
 private static void label(View row,String nickname,String unique,int visits){
  TextView name=find(row,nickname,unique);if(name==null)return;
  CharSequence base=name.getText();String s=base.toString();
  int cut=s.indexOf("  ·  ");if(cut>=0)base=base.subSequence(0,cut);
  SpannableStringBuilder b=new SpannableStringBuilder(base);
  String tail="  ·  "+visitsText(visits);int start=b.length();b.append(tail);
  b.setSpan(new ForegroundColorSpan(visits>=3?0xFF7DBB00:0xFF8A8B91),start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  if(visits>=3)b.setSpan(new StyleSpan(Typeface.BOLD),start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  name.setText(b);name.setTag(TAG);
 }

 static String visitsText(int n){
  if(I18n.ru()){int m10=n%10,m100=n%100;String w=m10==1&&m100!=11?"раз":m10>=2&&m10<=4&&(m100<12||m100>14)?"раза":"раз";return n+" "+w;}
  return n==1?"1 visit":n+" visits";
 }

 private static TextView find(View v,String nickname,String unique){
  if(v instanceof TextView){
   String s=((TextView)v).getText().toString();if(s.isEmpty())return null;
   if(TAG.equals(v.getTag())&&s.contains("  ·  "))return (TextView)v;
   if(nickname!=null&&s.equals(nickname)||unique!=null&&s.equals(unique))return (TextView)v;
   return null;
  }
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextView t=find(g.getChildAt(i),nickname,unique);if(t!=null)return t;}}
  return null;
 }
}

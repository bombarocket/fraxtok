package dev.aiskip;

import java.lang.reflect.Field;
import java.util.*;

/**
 * FraxTok's own feed filters, applied after the base mod's filter on every feed page:
 * hide videos TikTok marks as AI-generated, hide videos shorter or longer than a chosen length,
 * and hide authors from a local list (no block on TikTok, nothing is sent anywhere).
 */
final class FeedFilters {
 private FeedFilters(){}
 static final String HIDE_AI="feed_hide_ai",MIN="feed_min_sec",MAX="feed_max_sec",AUTHORS="feed_hidden_authors";

 static boolean active(){
  if(Bridge.prefs==null)return false;
  return Bridge.prefs.getBoolean(HIDE_AI,false)||Bridge.prefs.getInt(MIN,0)>0||Bridge.prefs.getInt(MAX,0)>0||!authors().isEmpty();
 }

 static Set<String> authors(){
  if(Bridge.prefs==null)return Collections.emptySet();
  return new HashSet<>(Bridge.prefs.getStringSet(AUTHORS,Collections.emptySet()));
 }

 static void hideAuthor(String handle,boolean hide){
  String h=Badges.handleOf(handle==null?null:(handle.startsWith("@")?handle:"@"+handle));if(h==null||Bridge.prefs==null)return;
  Set<String> s=authors();if(hide)s.add(h);else s.remove(h);Bridge.prefs.edit().putStringSet(AUTHORS,s).apply();
 }

 /** Returns the same list when nothing is removed, so callers can compare by identity. */
 static List<?> apply(List<?> items){
  if(items==null||items.isEmpty()||!active())return items;
  boolean ai=Bridge.prefs.getBoolean(HIDE_AI,false);int min=Bridge.prefs.getInt(MIN,0),max=Bridge.prefs.getInt(MAX,0);Set<String> hidden=authors();
  if(ai&&Bridge.prefs.getBoolean("debug_feed",false)){int n=0;for(Object x:items)if(x!=null&&aiGenerated(x))n++;android.util.Log.i("AISkip","Feed page items="+items.size()+" aiLabel="+n);}
  List<Object> out=new ArrayList<>(items.size());
  for(Object aweme:items){
   try{if(keep(aweme,ai,min,max,hidden)){out.add(aweme);continue;}}catch(Throwable error){out.add(aweme);continue;}
  }
  if(out.size()==items.size())return items;
  // Never empty a page completely: TikTok would ask for the next one at once and could loop.
  if(out.isEmpty())return items;
  android.util.Log.i("AISkip","Feed filters removed="+(items.size()-out.size()));
  return out;
 }

 static boolean inRange(long ms,int min,int max){
  return ms<=0||((min<=0||ms>=min*1000L)&&(max<=0||ms<=max*1000L));
 }

 static boolean keep(Object aweme,boolean ai,int min,int max,Set<String> hidden)throws Exception{
  if(aweme==null)return true;
  if(Engine.ownAuthor(aweme))return true;
  if(ai&&aiGenerated(aweme))return false;
  if(min>0||max>0){
   Object v=Bridge.call(aweme,"getVideo");Object d=v==null?null:Bridge.call(v,"getDuration");
   if(d instanceof Number){if(!inRange(((Number)d).longValue(),min,max))return false;}
  }
  if(!hidden.isEmpty()){
   Object user=Bridge.call(aweme,"getAuthor");Object handle=user==null?null:Bridge.call(user,"getUniqueId");
   if(handle!=null&&hidden.contains(String.valueOf(handle).toLowerCase(Locale.ROOT)))return false;
  }
  return true;
 }

 /** TikTok's own AI label (aigc_info: created_by_ai or aigc_label_type). The moderation label is not used: its values are unknown. */
 static boolean aiGenerated(Object aweme){
  Object info=null;try{info=Bridge.call(aweme,"getAigcInfo");}catch(Throwable ignored){}
  if(info!=null){
   if(Boolean.TRUE.equals(field(info,"createByAI")))return true;
   Object type=field(info,"AIGCLabelType");if(type instanceof Number&&((Number)type).intValue()>0)return true;
  }
  return false;
 }

 private static Object field(Object o,String name){
  for(Class<?> k=o.getClass();k!=null&&k!=Object.class;k=k.getSuperclass())
   try{Field f=k.getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(NoSuchFieldException ignored){}catch(Throwable t){return null;}
  return null;
 }
}

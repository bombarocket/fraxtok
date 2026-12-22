package dev.aiskip;

import java.util.Locale;

/** Runtime Russian/English UI localization matching system and base mod locale rules. */
public final class I18n {
 static volatile Boolean testOverride;

 public static boolean ru(){
  Boolean fixed=testOverride;
  if(fixed!=null)return fixed;
  String lang=systemLanguage();
  if(lang==null||lang.isEmpty())lang=Locale.getDefault().getLanguage();
  // The base mod has no Ukrainian or other CIS translations and shows Russian there, so match it.
  return lang!=null&&java.util.Arrays.asList("ru","uk","be","kk","ky","uz","tg","hy","az","ka").contains(lang.toLowerCase(Locale.ROOT));
 }

 public static String t(String ru,String en){
  return ru()?ru:en;
 }

 private static String systemLanguage(){
  try{
   Class<?> resources=Class.forName("android.content.res.Resources");
   Object sys=resources.getMethod("getSystem").invoke(null);
   Object cfg=resources.getMethod("getConfiguration").invoke(sys);
   try{
    Object list=cfg.getClass().getMethod("getLocales").invoke(cfg);
    int count=(Integer)list.getClass().getMethod("size").invoke(list);
    if(count>0){
     Locale first=(Locale)list.getClass().getMethod("get",int.class).invoke(list,0);
     if(first!=null&&!first.getLanguage().isEmpty())return first.getLanguage();
    }
   }catch(Throwable ignored){}
   Locale legacy=(Locale)cfg.getClass().getField("locale").get(cfg);
   return legacy==null?"":legacy.getLanguage();
  }catch(Throwable ignored){
   return "";
  }
 }
}

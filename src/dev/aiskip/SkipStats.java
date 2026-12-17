package dev.aiskip;

/** Local ad-skip counters (never sent anywhere): skips and time saved, with undo taken back. */
final class SkipStats {
 private SkipStats(){}

 static void skipped(long fromMs,long toMs){if(Bridge.prefs==null)return;long saved=Math.max(0,toMs-fromMs);Bridge.prefs.edit().putLong("skip_saved_ms",Bridge.prefs.getLong("skip_saved_ms",0)+saved).apply();}

 static void undone(long fromMs,long toMs){if(Bridge.prefs==null)return;long saved=Math.max(0,toMs-fromMs);Bridge.prefs.edit().putInt("skips",Math.max(0,Bridge.prefs.getInt("skips",0)-1)).putLong("skip_saved_ms",Math.max(0,Bridge.prefs.getLong("skip_saved_ms",0)-saved)).apply();}

 static int skips(){return Bridge.prefs==null?0:Bridge.prefs.getInt("skips",0);}
 static long savedMs(){return Bridge.prefs==null?0:Bridge.prefs.getLong("skip_saved_ms",0);}

 /** "2 ч 14 мин", "14 мин", "45 с" / "2 h 14 min", "14 min", "45 s". */
 static String duration(long ms,boolean ru){
  long s=Math.max(0,ms/1000),h=s/3600,m=(s%3600)/60;
  if(h>0)return ru?h+" ч "+m+" мин":h+" h "+m+" min";
  if(m>0)return ru?m+" мин":m+" min";
  return ru?s+" с":s+" s";
 }

 static String summary(){return I18n.t("Пропущено реклам: "+skips()+" · сэкономлено "+duration(savedMs(),true),"Ads skipped: "+skips()+" · saved "+duration(savedMs(),false));}

 static String shareText(){return I18n.t("FraxTok сэкономил мне "+duration(savedMs(),true)+" рекламы в TikTok ("+skips()+" вставок). github.com/bombarocket/fraxtok","FraxTok saved me "+duration(savedMs(),false)+" of TikTok ads ("+skips()+" skipped). github.com/bombarocket/fraxtok");}

 static void share(android.app.Activity a){try{android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,shareText());a.startActivity(android.content.Intent.createChooser(i,I18n.t("Поделиться","Share")));}catch(Throwable ignored){}}
}

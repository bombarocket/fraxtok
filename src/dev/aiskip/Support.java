package dev.aiskip;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;

/**
 * Voluntary support. FraxTok sells nothing: the link (a Telegram channel) comes from version.json, so it can be
 * set or changed without a new release, and the button stays hidden until there is one. At most once a month,
 * and only after the mod has saved at least 30 minutes, a short note says how much time it saved and asks for
 * support. It can be turned off and never appears during analysis or over a required update.
 */
final class Support {
 private Support(){}
 static final String URL="support_url",ASKED="support_asked_at",PROMPT="support_prompt";
 static final long MONTH=30L*24*3600*1000,MIN_SAVED=30L*60*1000;

 static void remember(String url){
  if(Bridge.prefs==null||url==null)return;
  if(!url.equals(Bridge.prefs.getString(URL,"")))Bridge.prefs.edit().putString(URL,url).apply();
 }

 static String url(){return Bridge.prefs==null?"":Bridge.prefs.getString(URL,"");}
 static boolean available(){return !url().isEmpty();}

 static void open(Activity a){
  String u=url();if(a==null||u.isEmpty())return;
  try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Throwable ignored){}
 }

 /** Whether the monthly note is due. Pure, for tests. */
 static boolean due(boolean enabled,boolean hasUrl,long savedMs,long askedAt,long now){
  if(!enabled||!hasUrl||savedMs<MIN_SAVED)return false;
  if(askedAt==0)return true;
  return now-askedAt>=MONTH;
 }

 static void maybeAsk(Activity a){
  if(a==null||a.isFinishing()||Bridge.prefs==null)return;
  if(Bridge.prefs.getBoolean("update_required",false))return;
  long now=System.currentTimeMillis();
  if(!due(Bridge.prefs.getBoolean(PROMPT,true),available(),SkipStats.savedMs(),Bridge.prefs.getLong(ASKED,0),now))return;
  // The first time the threshold is met, wait a week so a new user is not asked on day one.
  if(Bridge.prefs.getLong(ASKED,0)==0&&Bridge.prefs.getLong("support_first_seen",0)==0){Bridge.prefs.edit().putLong("support_first_seen",now).apply();return;}
  if(Bridge.prefs.getLong(ASKED,0)==0&&now-Bridge.prefs.getLong("support_first_seen",now)<7L*24*3600*1000)return;
  Bridge.prefs.edit().putLong(ASKED,now).apply();
  try{
   String saved=SkipStats.duration(SkipStats.savedMs(),I18n.ru());
   new AlertDialog.Builder(a)
    .setTitle(I18n.t("FraxTok сэкономил тебе "+saved,"FraxTok saved you "+saved))
    .setMessage(I18n.t("Столько времени ты не смотрел рекламу ("+SkipStats.skips()+" вставок). Мод бесплатный и таким останется. Если хочешь помочь его развитию, загляни в наш канал.",
      "That is how much ad time you skipped ("+SkipStats.skips()+" ads). The mod is free and will stay free. If you want to help it grow, visit our channel."))
    .setPositiveButton(I18n.t("Поддержать","Support"),(d,w)->open(a))
    .setNegativeButton(I18n.t("Не сейчас","Not now"),null)
    .setNeutralButton(I18n.t("Больше не спрашивать","Don't ask again"),(d,w)->Bridge.prefs.edit().putBoolean(PROMPT,false).apply())
    .show();
  }catch(Throwable ignored){}
 }
}

package dev.aiskip;

import android.app.Activity;
import android.os.SystemClock;
import android.view.View;
import java.util.*;

/** What can be done with a paused video. No playback tick for 1.3 s means it is paused; the bar leaves when it plays on. */
final class PauseBar {
 private PauseBar(){}
 static final String KEY="pause_tools";private static String asked="";
 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(KEY,true);}
 static final Runnable ASK=()->{try{ask();}catch(Throwable t){android.util.Log.w("AISkip","Pause bar: "+t.getClass().getSimpleName());}};
 private static void ask(){
  final String id=Bridge.currentId;if(id==null||id.isEmpty()||!Bridge.chipTag.isEmpty()||SystemClock.elapsedRealtime()-Bridge.lastPositionAt<1200)return;
  Activity on=Bridge.recoverActivity();if(on==null||!on.hasWindowFocus()||Recent.moved(on))return;View root=on.getWindow().getDecorView();if(!Bridge.videoShown(root,root.getWidth()))return;
  List<String> names=new ArrayList<>();List<Runnable> actions=new ArrayList<>();final long pos=Bridge.lastPosition;final Object aweme=Bridge.getAweme(Bridge.controller.get());
  boolean same=false;try{same=aweme!=null&&id.equals(String.valueOf(Bridge.call(aweme,"getAid")));}catch(Throwable ignored){}
  if(!same)return; // A live card or a photo post is on screen, the paused player belongs to the clip before it.
  if(enabled()){
   names.add(I18n.t("Текст","Text"));actions.add(()->VideoText.open(Bridge.recoverActivity(),aweme));
   int part=0;try{Object d=Bridge.call(aweme,"getDesc");part=Parts.number(d==null?"":d.toString());}catch(Throwable ignored){}
   if(part>0){names.add(I18n.t("Часть ","Part ")+(part+1));actions.add(()->Parts.open(aweme));}
   if(Cover.covers(id,pos)){names.add(I18n.t("Показать баннер","Show banner"));actions.add(()->Cover.reveal(id,true));}
   else if(Cover.hidden(id,pos)){names.add(I18n.t("Закрыть баннер","Cover banner"));actions.add(()->{Cover.reveal(id,false);Cover.tick(id,pos);});}
  }
  // The question about a missed ad is asked once per video when it is the only thing in the bar.
  if(Bridge.enabled()&&!Bridge.ownVideo&&Bridge.prefs.getBoolean("report_chip",true)&&(!names.isEmpty()||!id.equals(asked))){
   asked=id;names.add(names.isEmpty()?I18n.t("Тут реклама? Сообщить","Ad here? Report"):I18n.t("Тут реклама?","Ad here?"));actions.add(()->{Activity a=Bridge.recoverActivity();if(a!=null)AdReport.confirm(a,"missed_ad",id,pos);});}
  if(!names.isEmpty())Bridge.showBar("pause:"+id,names.toArray(new String[0]),actions.toArray(new Runnable[0]),enabled()?60000:5000);
 }
}

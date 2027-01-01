package dev.aiskip;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.File;
import java.util.*;
import static dev.aiskip.I18n.t;

/** Text of the paused video: what is written on the frame and what is said, ready to copy. Everything is read on the phone. */
final class VideoText {
 private static final int CARD=0xff16201c,WHITE=0xfff4efe2,MUTED=0xffa9b8b1,LIME=0xffcdf24a;
 private final Activity a;private Dialog dialog;private volatile boolean closed;private long position;private LinearLayout body;
 private VideoText(Activity a){this.a=a;}

 // ---- pure text work
 /** Drops OCR noise: lines without real words and single stray characters at the edges. */
 static String clean(String raw){
  StringBuilder out=new StringBuilder();
  for(String line:raw.split("\n")){
   String s=line.replaceAll("\\s+"," ").trim().replaceAll("^(?:[^\\p{L}\\p{N}«\"(@#]+\\s*)+","").replaceAll("[\\s|_~=\\\\/<>{}\\[\\]]+$","");
   int letters=0,all=0,words=0;boolean word=false;for(String w:s.split(" ")){int n=0,digits=0,big=0;for(int i=0;i<w.length();i++){char c=w.charAt(i);if(Character.isLetterOrDigit(c))n++;if(Character.isDigit(c))digits++;if(Character.isUpperCase(c))big++;}
    // Two or three small letters alone on a line are what OCR makes of a pattern.
    if(n>=4||digits>=2||big>=3)word=true;if(n>=2)words++;letters+=n;all+=w.length();}
   if(!word&&(words<2||letters<6)||letters<all*.6)continue;out.append(out.length()==0?"":"\n").append(s);
  }
  return out.toString();
 }
 /** Subtitles without times. Rolling captions repeat the previous line, each is kept once. */
 static String plain(String vtt){
  StringBuilder out=new StringBuilder();String last="";if(vtt==null)return "";
  for(String block:vtt.split("\\r?\\n\\r?\\n")){int at=block.indexOf("-->");if(at<0)continue;int line=block.indexOf('\n',at);if(line<0)continue;
   String s=block.substring(line+1).replaceAll("<[^>]*>","").replace("&amp;","&").replace("&nbsp;"," ").replaceAll("\\s+"," ").trim();if(s.isEmpty()||s.equals(last))continue;last=s;
   if(out.length()>0)out.append(out.charAt(out.length()-1)=='.'||out.charAt(out.length()-1)=='?'||out.charAt(out.length()-1)=='!'?"\n":" ");out.append(s);}
  return out.toString();
 }

 // ---- window
 static void open(Activity a,Object aweme){if(a==null||aweme==null)return;VideoText w=new VideoText(a);w.position=Bridge.lastPosition;View video=Screen.video(a);Screen.shot(video,900,b->w.show(aweme,b));}
 private int dp(float v){return Bridge.dp(a,v);}
 private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(a);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));v.setLineSpacing(dp(3),1);return v;}
 private static GradientDrawable round(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(radius);return g;}
 private final class Part{
  final TextView value,copy;String ready="";
  Part(String title){
   LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);head.addView(text(title,14,MUTED,false),new LinearLayout.LayoutParams(0,-2,1));
   copy=text(t("Копировать","Copy"),14,LIME,true);copy.setPadding(dp(12),dp(12),0,dp(12));copy.setVisibility(View.INVISIBLE);copy.setOnClickListener(v->copy(ready));head.addView(copy);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);body.addView(head,lp);
   value=text(t("Читаю…","Reading…"),16,MUTED,false);value.setTextIsSelectable(true);body.addView(value,new LinearLayout.LayoutParams(-1,-2));
  }
  void set(String s,String empty){ready=s;value.setText(s.isEmpty()?empty:s);value.setTextColor(s.isEmpty()?MUTED:WHITE);copy.setVisibility(s.isEmpty()?View.INVISIBLE:View.VISIBLE);}
 }
 private void copy(String s){try{((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("FraxTok",s));Toast.makeText(a,t("Скопировано","Copied"),Toast.LENGTH_SHORT).show();}catch(Throwable e){Toast.makeText(a,t("Не удалось скопировать","Could not copy"),Toast.LENGTH_SHORT).show();}}
 private void show(Object aweme,Bitmap frame){
  if(a.isFinishing()||a.isDestroyed())return;
  try{
   dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
   LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(20),dp(20),dp(12)+ModUi.inset(a));
   GradientDrawable bg=new GradientDrawable();bg.setColor(CARD);float r=dp(20);bg.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});root.setBackground(bg);
   root.addView(text(t("Текст из видео","Text from the video"),20,WHITE,true));
   ScrollView scroll=new ScrollView(a);body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
   Part screen=new Part(t("На экране","On screen")),speech=new Part(t("Речь","Speech"));
   String caption="";try{Object d=Bridge.call(aweme,"getDesc");if(d!=null)caption=d.toString().trim();}catch(Throwable ignored){}
   if(!caption.isEmpty())new Part(t("Описание","Caption")).set(caption,"");
   dialog.setContentView(root);dialog.setOnDismissListener(d->closed=true);Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(0));w.setGravity(Gravity.BOTTOM);w.setDimAmount(.5f);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
   dialog.show();w.setLayout(-1,Math.min(a.getResources().getDisplayMetrics().heightPixels*6/10,dp(560)));
   new Thread(()->screen(frame,aweme,screen),"FraxTok-text").start();
   new Thread(()->speech(aweme,speech),"FraxTok-subs").start();
  }catch(Throwable e){android.util.Log.w("AISkip","Text window: "+e.getClass().getSimpleName());}
 }
 private void done(Runnable r){Bridge.MAIN.post(()->{if(!closed&&!a.isFinishing())r.run();});}
 /** TikTok often draws the player past the view, and the screen cannot be copied. The same frame is taken from the video file. */
 private static Bitmap fromFile(Object aweme,long position){
  File media=null;
  try{
   Engine.Video v=Engine.video(aweme);if(v==null)return null;media=CacheMedia.copy(v.cacheKeys,v.duration,80L*1024*1024);
   android.util.Log.i("AISkip","Frame from "+(media!=null?"cache":"network")+" at "+position);
   return media!=null?OverlayScan.frame(media.getAbsolutePath(),position):v.urls.isEmpty()?null:OverlayScan.frame(v.urls.get(0),position);
  }catch(Throwable t){android.util.Log.w("AISkip","Frame from file: "+t.getClass().getSimpleName());return null;}
  finally{if(media!=null)media.delete();}
 }
 private void screen(Bitmap shot,Object aweme,Part part){
  long began=android.os.SystemClock.elapsedRealtime();final Bitmap frame=shot!=null?shot:fromFile(aweme,position);
  String found="";boolean failed=frame==null;TessBaseAPI tess=null;
  if(frame!=null)try{tess=LocalVisual.ocr(a.getApplicationContext());found=clean(Cover.join(Cover.read(tess,frame,45,true)));}catch(Throwable t){failed=true;android.util.Log.w("AISkip","Text: "+t.getClass().getSimpleName());}finally{if(tess!=null)tess.recycle();}
  android.util.Log.i("AISkip","Screen text chars="+found.length()+" ms="+(android.os.SystemClock.elapsedRealtime()-began));
  final String s=found;final boolean bad=failed;done(()->part.set(s,bad?t("Не удалось прочитать кадр","Could not read the frame"):t("Надписей в этом кадре не видно","No text in this frame")));
 }
 private void speech(Object aweme,Part part){
  String found="";try{found=plain(Captions.whole(Captions.urls(Bridge.call(aweme,"getVideo"))));}catch(Throwable t){android.util.Log.w("AISkip","Subtitles: "+t.getClass().getSimpleName());}
  final String s=found;
  done(()->{part.set(s,t("У этого ролика нет субтитров. Телефон может послушать сам, пока только русскую речь.","This video has no subtitles. The phone can listen to it, Russian speech only."));
   if(s.isEmpty()){part.copy.setText(t("Распознать","Recognize"));part.copy.setVisibility(View.VISIBLE);part.copy.setOnClickListener(v->{part.copy.setVisibility(View.INVISIBLE);part.copy.setText(t("Копировать","Copy"));part.copy.setOnClickListener(x->copy(part.ready));part.value.setText(t("Слушаю, это может занять до минуты…","Listening, this can take up to a minute…"));new Thread(()->listen(aweme,part),"FraxTok-listen").start();});}});
 }
 private void listen(Object aweme,Part part){
  android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);String found="";String empty=t("Русской речи не слышно","No Russian speech found");File media=null;
  try{
   Object video=Bridge.call(aweme,"getVideo");long duration=((Number)Bridge.call(video,"getDuration")).longValue();media=CacheMedia.copy(CacheMedia.keys(video),duration,80L*1024*1024);
   if(media==null||!DashSource.hasAudio(media))empty=t("Ролик ещё не загрузился целиком. Досмотри его и попробуй ещё раз","The video is not fully loaded yet. Watch it to the end and try again");
   else if(!OfflineSpeech.hasMemory(a,450L*1024*1024))empty=t("Сейчас мало свободной памяти, закрой другие приложения","Not enough free memory, close other apps");
   else found=plain(OfflineSpeech.transcribeVtt(a.getApplicationContext(),media,duration,new OfflineSpeech.Control(){public void check()throws Exception{if(closed||a.isDestroyed())throw new InterruptedException();}public void found(SkipPolicy.Segment[] m){}}));
  }catch(Throwable t){android.util.Log.w("AISkip","Listen: "+t.getClass().getSimpleName());}finally{if(media!=null)media.delete();}
  final String s=found,none=empty;done(()->part.set(s,none));
 }
}

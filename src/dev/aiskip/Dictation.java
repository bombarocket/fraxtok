package dev.aiskip;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.os.SystemClock;
import android.text.Editable;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/**
 * Dictation in chats: tap the microphone in the input, speak, and the words appear in TikTok's own input field.
 * Speech is read on the phone by the bundled Russian model. The sound is kept in memory only while it is being read:
 * no file, no network. Nothing is ever sent by itself, the user presses TikTok's send button.
 */
final class Dictation {
 static final String PREF="chat_dictation";
 static final int RATE=16000,MAX_MS=90000,ASK=7041;
 private static final String TAG="fraxtok-dictation";
 private static volatile Session active;
 private Dictation(){}

 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(PREF,true);}

 /** Called when a chat page is shown. The input is built a little later than the page. */
 static void attach(View root){
  if(root==null||!enabled())return;
  for(int delay:new int[]{500,1500,3500})root.postDelayed(()->{try{place(root);}catch(Throwable t){android.util.Log.w("AISkip","Dictation: "+t.getClass().getSimpleName());}},delay);
 }

 static EditText input(View v){
  if(v==null||v.getVisibility()!=View.VISIBLE)return null;
  if(v instanceof EditText&&v.isEnabled())return (EditText)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=g.getChildCount()-1;i>=0;i--){EditText e=input(g.getChildAt(i));if(e!=null)return e;}}
  return null;
 }

 private static void place(View root){
  if(!root.isAttachedToWindow()||!enabled())return;
  EditText field=input(root);if(field==null)return;
  Activity a=activity(root.getContext());if(a==null)return;
  FrameLayout content=a.findViewById(android.R.id.content);if(content==null)return;
  View old=content.findViewWithTag(TAG);
  if(old instanceof Button&&((Button)old).field==field)return;
  if(old!=null)((ViewGroup)old.getParent()).removeView(old);
  // Inside TikTok's own input bar, not over the whole screen: menus and sheets then cover the button like the rest of the bar.
  FrameLayout bar=bar(field,content);
  Button b=new Button(a,field);b.setTag(TAG);b.root=root;bar.addView(b,new FrameLayout.LayoutParams(-2,Bridge.dp(a,34),Gravity.TOP|Gravity.LEFT));
  android.util.Log.i("AISkip","Dictation button ready");
 }

 /** The nearest plain frame as wide as the screen around the input. */
 private static FrameLayout bar(View field,FrameLayout content){
  for(ViewParent p=field.getParent();p instanceof View&&p!=content;p=p.getParent())if(p.getClass()==FrameLayout.class&&((View)p).getWidth()>=content.getWidth()*9/10)return (FrameLayout)p;
  return content;
 }

 static Activity activity(Context c){while(c instanceof android.content.ContextWrapper){if(c instanceof Activity)return (Activity)c;c=((android.content.ContextWrapper)c).getBaseContext();}return null;}

 /** Sits at the right end of the input and follows it when the keyboard opens; the text wraps before it. */
 static final class Button extends TextView implements ViewTreeObserver.OnPreDrawListener {
  final EditText field;View root;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final int ownPadding;private boolean live;
  Button(Activity a,EditText f){
   super(a);field=f;ownPadding=f.getPaddingRight();setGravity(Gravity.CENTER_VERTICAL);setTextSize(13);setTextColor(0xFFFFFFFF);setMinWidth(Bridge.dp(a,34));setSingleLine();
   setContentDescription(I18n.t("Диктовка: говори, а мод напишет текст","Dictation: speak and the mod types the text"));state(false,"");setOnClickListener(v->tap(this));
  }
  void state(boolean on,String text){
   live=on;setText(text);int d=Bridge.dp(getContext(),1);setPadding(d*34,0,text.isEmpty()?0:d*13,0);
   GradientDrawable g=new GradientDrawable();g.setCornerRadius(d*17);g.setColor(on?0xFFFE2C55:0);setBackground(g);invalidate();
  }
  @Override protected void onAttachedToWindow(){super.onAttachedToWindow();getViewTreeObserver().addOnPreDrawListener(this);}
  @Override protected void onDetachedFromWindow(){getViewTreeObserver().removeOnPreDrawListener(this);pad(ownPadding);Session s=active;if(s!=null&&s.button==this)s.stop();super.onDetachedFromWindow();
   // TikTok can rebuild its input bar: put the button back if the input itself is still there.
   View page=root;if(page!=null)page.postDelayed(()->{if(getParent()==null&&page.isAttachedToWindow())try{place(page);}catch(Throwable ignored){}},300);}
  private void pad(int right){if(field.getPaddingRight()!=right)field.setPadding(field.getPaddingLeft(),field.getPaddingTop(),right,field.getPaddingBottom());}
  @Override public boolean onPreDraw(){
   if(!field.isAttachedToWindow()){post(()->{ViewParent p=getParent();if(p instanceof ViewGroup)((ViewGroup)p).removeView(this);});return true;}
   boolean show=field.isShown()&&field.getWidth()>0&&enabled();float alpha=show?1:0;if(getAlpha()!=alpha){setAlpha(alpha);setClickable(show);}
   if(!show||!(getParent() instanceof View)||getWidth()==0)return true;pad(ownPadding+getWidth());
   int[] at=new int[2],base=new int[2];field.getLocationInWindow(at);((View)getParent()).getLocationInWindow(base);int one=Bridge.dp(getContext(),60),tall=field.getHeight();
   float x=at[0]-base[0]+field.getWidth()-getWidth(),y=at[1]-base[1]+(tall<=one?(tall-getHeight())/2f:tall-getHeight()-Bridge.dp(getContext(),5));
   if(Math.abs(getTranslationX()-x)>.5f)setTranslationX(x);if(Math.abs(getTranslationY()-y)>.5f)setTranslationY(y);
   return true;
  }
  /** Microphone with lines of text, so it is not taken for TikTok's own voice message button next to it. */
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);float d=Bridge.dp(getContext(),1),x=17*d,y=getHeight()/2f;paint.setColor(live?0xFFFFFFFF:field.getCurrentTextColor()|0xFF000000);
   paint.setStyle(Paint.Style.FILL);
   if(live){c.drawRoundRect(x-5*d,y-5*d,x+5*d,y+5*d,2*d,2*d,paint);return;}
   x=11*d;c.drawRoundRect(x-3*d,y-8*d,x+3*d,y+2*d,3*d,3*d,paint);
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.6f*d);paint.setStrokeCap(Paint.Cap.ROUND);
   c.drawArc(x-6*d,y-7*d,x+6*d,y+5*d,0,180,false,paint);c.drawLine(x,y+5*d,x,y+8*d,paint);
   c.drawLine(21*d,y-6*d,30*d,y-6*d,paint);c.drawLine(21*d,y,30*d,y,paint);c.drawLine(21*d,y+6*d,26*d,y+6*d,paint);
  }
 }

 private static void tap(Button b){
  Session s=active;if(s!=null){s.stop();return;}
  Activity a=activity(b.getContext());if(a==null)return;
  if(!ImDb.test("dictation")&&a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
   a.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},ASK);
   say(a,I18n.t("Разреши микрофон и нажми ещё раз","Allow the microphone, then tap again"));return;
  }
  if(!OfflineSpeech.hasMemory(a,300L*1024*1024)){say(a,I18n.t("Мало свободной памяти для распознавания","Not enough free memory for speech recognition"));return;}
  s=new Session(b);active=s;s.start();
 }
 static void say(Context c,String text){Toast.makeText(c,text,Toast.LENGTH_LONG).show();}

 /** First letter in capitals at the start of a message or after a full stop; a space between old and new words. */
 static String fit(String before,String words){
  words=words==null?"":words.trim();if(words.isEmpty())return "";
  String b=before==null?"":before,t=b.trim();
  boolean fresh=t.isEmpty()||".!?…".indexOf(t.charAt(t.length()-1))>=0;
  if(fresh)words=words.substring(0,1).toUpperCase(java.util.Locale.ROOT)+words.substring(1);
  return b.isEmpty()||Character.isWhitespace(b.charAt(b.length()-1))?words:" "+words;
 }
 static String join(String a,String b){a=a.trim();b=b.trim();return a.isEmpty()?b:b.isEmpty()?a:a+" "+b;}

 static final class Session {
  final Button button;final EditText field;final Context app;final AtomicBoolean stopped=new AtomicBoolean();
  private final LinkedBlockingQueue<byte[]> sound=new LinkedBlockingQueue<>();private volatile boolean recorded;
  private int from;private String shown="";private boolean released;
  Session(Button b){button=b;field=b.field;app=b.getContext().getApplicationContext();}
  void start(){
   from=Math.max(0,field.getSelectionEnd());button.state(true,I18n.t("Говори…","Speak…"));
   thread("mic",this::record);thread("text",this::read);
  }
  private void thread(String name,Runnable r){Thread t=new Thread(r,"FraxTok-"+name);t.setDaemon(true);t.start();}
  void stop(){if(stopped.compareAndSet(false,true))Bridge.MAIN.post(()->{if(active==this)button.state(true,I18n.t("Дописываю…","Finishing…"));});}
  /** Starts at once, so the first words are not lost while the model is loading. */
  private void record(){
   if(ImDb.test("dictation")){fromFile();return;}
   AudioRecord mic=null;
   try{
    int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
    mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,RATE));
    if(mic.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("mic");
    mic.startRecording();long until=SystemClock.elapsedRealtime()+MAX_MS;byte[] b=new byte[6400];
    while(!stopped.get()&&!Bridge.inBackground()&&SystemClock.elapsedRealtime()<until){int n=mic.read(b,0,b.length);if(n<0)throw new IllegalStateException("read "+n);if(n>0)sound.add(java.util.Arrays.copyOf(b,n));}
   }catch(Throwable t){android.util.Log.w("AISkip","Dictation mic: "+t.getClass().getSimpleName());fail(I18n.t("Микрофон сейчас занят или недоступен","The microphone is busy or unavailable"));}
   finally{if(mic!=null){try{mic.stop();}catch(Throwable ignored){}mic.release();}recorded=true;stop();}
  }
  /** adb shell setprop debug.fraxtok.export dictation: reads dictation.pcm from TikTok's own folder instead of the microphone. */
  private void fromFile(){
   try(java.io.InputStream in=new java.io.FileInputStream(new java.io.File(app.getExternalFilesDir(null),"dictation.pcm"))){byte[] b=new byte[6400];int n;while(!stopped.get()&&(n=in.read(b))>0){sound.add(java.util.Arrays.copyOf(b,n));Thread.sleep(200);}}
   catch(Throwable t){android.util.Log.w("AISkip","Dictation file: "+t.getClass().getSimpleName());}
   finally{recorded=true;stop();}
  }
  private void read(){
   boolean locked=false;
   try{
    locked=OfflineSpeech.LOCK.tryLock(12,TimeUnit.SECONDS);
    if(!locked){fail(I18n.t("Сейчас разбирается видео, попробуй через минуту","A video is being checked, try again in a minute"));return;}
    java.io.File folder=OfflineSpeech.prepare(app,new OfflineSpeech.Control(){public void check(){}public void found(SkipPolicy.Segment[] marks){}});
    String done="",last="";
    try(org.vosk.Model model=new org.vosk.Model(folder.getAbsolutePath());org.vosk.Recognizer r=new org.vosk.Recognizer(model,RATE)){
     while(!recorded||!sound.isEmpty()){
      byte[] b=sound.poll(200,TimeUnit.MILLISECONDS);if(b==null)continue;
      String now;
      if(r.acceptWaveForm(b,b.length)){done=join(done,new JSONObject(r.getResult()).optString("text"));now=done;}
      else now=join(done,new JSONObject(r.getPartialResult()).optString("partial"));
      if(!now.equals(last)){last=now;show(now);}
     }
     done=join(done,new JSONObject(r.getFinalResult()).optString("text"));
    }
    String all=done;if(!all.equals(last))show(all);
    if(all.isEmpty())fail(I18n.t("Не расслышал слов. Распознаётся только русская речь","No words heard. Only Russian speech is recognised"));
   }catch(Throwable t){android.util.Log.w("AISkip","Dictation: "+t.getClass().getSimpleName());fail(I18n.t("Не получилось распознать речь","Could not recognise the speech"));}
   finally{if(locked)OfflineSpeech.LOCK.unlock();stopped.set(true);sound.clear();Bridge.MAIN.post(()->{if(active==this)active=null;button.state(false,"");});}
  }
  /** Replaces only the words this session wrote. If the user edited or sent the text meanwhile, the session ends. */
  private void show(String words){Bridge.MAIN.post(()->{
   if(released||active!=this||!field.isAttachedToWindow())return;
   try{
    Editable e=field.getText();int end=from+shown.length();
    if(end>e.length()||!e.subSequence(from,end).toString().equals(shown)){released=true;stop();return;}
    String next=fit(e.subSequence(0,from).toString(),words);e.replace(from,end,next);shown=e.subSequence(from,Math.min(e.length(),from+next.length())).toString();field.setSelection(Math.min(e.length(),from+shown.length()));
   }catch(Throwable t){released=true;stop();}
  });}
  private void fail(String text){stopped.set(true);Bridge.MAIN.post(()->say(button.getContext(),text));}
 }
}

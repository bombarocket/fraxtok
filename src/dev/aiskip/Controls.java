package dev.aiskip;

import android.app.Activity;
import android.graphics.Rect;
import android.media.session.*;
import android.os.SystemClock;
import android.view.*;
import java.lang.reflect.*;

/** Hands-free scrolling: volume keys and headset buttons. Both are off until the user turns them on. */
final class Controls {
 private Controls(){}
 static final String VOLUME="scroll_volume",HEADSET="scroll_headset";
 static boolean on(String key){return Bridge.prefs!=null&&Bridge.prefs.getBoolean(key,false);}
 private static MediaSession session;

 static void resumed(Activity a){
  if(Bridge.prefs==null)return;
  if(on(VOLUME))keys(a);
  if(on(HEADSET))listen(a);else stop();
 }
 static void paused(){if(session!=null)try{session.setActive(false);}catch(Throwable ignored){}}

 // ---- volume keys: a short press turns the page, holding the key changes the volume as usual
 static final int PASS=0,EAT=1,NEXT=2,BACK=3;
 static final class Press{private boolean waiting;
  /** What to do with a volume key event; `down` is ACTION_DOWN, `repeat` its repeat count. */
  int take(boolean louder,boolean down,int repeat,boolean feed){
   if(down){if(repeat==0){waiting=feed;return feed?EAT:PASS;}waiting=false;return PASS;}
   if(!waiting)return PASS;waiting=false;return louder?BACK:NEXT;
  }}
 private static void keys(Activity a){
  final Window w=a.getWindow();final Window.Callback old=w.getCallback();if(old==null||Proxy.isProxyClass(old.getClass())&&Proxy.getInvocationHandler(old) instanceof Keys)return;
  w.setCallback((Window.Callback)Proxy.newProxyInstance(Window.Callback.class.getClassLoader(),new Class<?>[]{Window.Callback.class},new Keys(a,old)));
 }
 private static final class Keys implements InvocationHandler{
  private final java.lang.ref.WeakReference<Activity> activity;private final Window.Callback old;private final Press press=new Press();
  Keys(Activity a,Window.Callback old){activity=new java.lang.ref.WeakReference<>(a);this.old=old;}
  public Object invoke(Object p,Method m,Object[] args)throws Throwable{
   if(m.getName().equals("dispatchKeyEvent")&&args!=null&&args.length==1&&on(VOLUME))try{
    KeyEvent e=(KeyEvent)args[0];int code=e.getKeyCode();
    if(code==KeyEvent.KEYCODE_VOLUME_UP||code==KeyEvent.KEYCODE_VOLUME_DOWN){Activity a=activity.get();
     int todo=press.take(code==KeyEvent.KEYCODE_VOLUME_UP,e.getAction()==KeyEvent.ACTION_DOWN,e.getRepeatCount(),e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0&&feed(a));
     if(todo==NEXT||todo==BACK)turn(a,todo==NEXT?1:-1);if(todo!=PASS)return true;}
   }catch(Throwable t){android.util.Log.w("AISkip","Keys: "+t.getClass().getSimpleName());}
   try{return m.invoke(old,args);}catch(InvocationTargetException e){throw e.getCause();}
  }
 }
 private static boolean feed(Activity a){if(a==null||!a.hasWindowFocus())return false;View f=a.getCurrentFocus();return !(f instanceof android.widget.EditText)&&Screen.pager(a)!=null;}

 // ---- headset: next and previous turn the page, play and pause work on the video
 private static void listen(Activity a){
  try{
   if(Screen.pager(a)==null&&session==null){Bridge.MAIN.postDelayed(()->{if(Bridge.activity.get()==a&&on(HEADSET)&&session==null)open(a);},2500);return;}
   open(a);
  }catch(Throwable t){android.util.Log.w("AISkip","Headset: "+t.getClass().getSimpleName());}
 }
 private static void open(Activity a){
  try{
   if(session==null){
    session=new MediaSession(a.getApplicationContext(),"FraxTok");session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
    session.setCallback(new MediaSession.Callback(){
     @Override public void onSkipToNext(){turn(Bridge.recoverActivity(),1);}
     @Override public void onSkipToPrevious(){turn(Bridge.recoverActivity(),-1);}
     @Override public void onPlay(){tap();}
     @Override public void onPause(){tap();}
    },Bridge.MAIN);
    session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE).setState(PlaybackState.STATE_PLAYING,0,1).build());
   }
   session.setActive(true);
  }catch(Throwable t){android.util.Log.w("AISkip","Headset: "+t.getClass().getSimpleName());}
 }
 static void stop(){if(session!=null)try{session.release();}catch(Throwable ignored){}session=null;}

 static void turn(Activity a,int by){
  try{View pager=Screen.pager(a);if(pager==null)return;int page=((Number)Bridge.call(pager,"getCurrentItem")).intValue()+by;if(page<0)return;
   pager.getClass().getMethod("setCurrentItemWithDefaultVelocity",int.class).invoke(pager,page);android.util.Log.i("AISkip","Page turned to "+page);
  }catch(Throwable t){android.util.Log.w("AISkip","Page turn: "+t.getClass().getSimpleName());}
 }
 /** The player's own pause is a tap on the video. */
 private static void tap(){
  try{Activity a=Bridge.recoverActivity();View v=Screen.pager(a);if(v==null||!a.hasWindowFocus())return;Rect r=new Rect();v.getGlobalVisibleRect(r);float x=r.exactCenterX(),y=r.top+r.height()*.45f;long t=SystemClock.uptimeMillis();
   touch(a,t,MotionEvent.ACTION_DOWN,x,y);Bridge.MAIN.postDelayed(()->touch(a,t,MotionEvent.ACTION_UP,x,y),50);
  }catch(Throwable t){android.util.Log.w("AISkip","Play key: "+t.getClass().getSimpleName());}
 }
 private static void touch(Activity a,long down,int action,float x,float y){MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);try{a.dispatchTouchEvent(e);}finally{e.recycle();}}
}

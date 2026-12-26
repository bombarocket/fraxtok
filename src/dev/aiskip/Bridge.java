package dev.aiskip;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.*;

public final class Bridge {
 static final Handler MAIN=new Handler(Looper.getMainLooper());
 static volatile Context context; static volatile SharedPreferences prefs;
 static volatile String status="";static String statusText(){return status.isEmpty()?I18n.t("Готов к проверке","Ready to scan"):status;}
 static volatile WeakReference<Activity> activity=new WeakReference<>(null);
 static volatile List<?> feed=Collections.emptyList(); static Object lastFeed;
 static final SkipPolicy POLICY=new SkipPolicy(); static volatile String currentId="";
 static WeakReference<Object> controller=new WeakReference<>(null);
 static String chipTag="";static TextView chip;static volatile boolean ownVideo;static long lastTick;static long lastDuration,lastLocalRetry;static volatile long lastPosition,lastPositionAt;
 static boolean initialized,initQueued,lifecycleRegistered;
 static void registerLifecycle(Application app){
  if(lifecycleRegistered||app==null)return;
  lifecycleRegistered=true;
  app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
   public void onActivityCreated(Activity a,Bundle b){if(activity.get()==null)activity=new WeakReference<>(a);}
   public void onActivityStarted(Activity a){started++;backgroundSince=0;if(activity.get()==null)activity=new WeakReference<>(a);}
   public void onActivityResumed(Activity a){backgroundSince=0;activity=new WeakReference<>(a);MAIN.post(()->{ModUi.attach(a);Updater.onResume(a);});}
   public void onActivityPaused(Activity a){if(activity.get()==a){activity=new WeakReference<>(null);hideChip();}}
   public void onActivityStopped(Activity a){if(activity.get()==a)activity=new WeakReference<>(null);if(--started<=0){started=0;backgroundSince=System.currentTimeMillis();}} public void onActivitySaveInstanceState(Activity a,Bundle b){} public void onActivityDestroyed(Activity a){}
  });
 }
 static Activity recoverActivity(){
  Activity current=activity.get();
  if(current!=null&&!current.isFinishing())return current;
  try{
   Class<?> at=Class.forName("android.app.ActivityThread");
   Object thread=at.getMethod("currentActivityThread").invoke(null);
   Object map=thread==null?null:field(thread,"mActivities");
   if(map instanceof Map){
    for(Object rec:((Map<?,?>)map).values()){
     if(rec==null)continue;
     Object paused=field(rec,"paused");
     Object act=field(rec,"activity");
     if(act instanceof Activity&&!((Activity)act).isFinishing()&&Boolean.FALSE.equals(paused)){
      activity=new WeakReference<>((Activity)act);
      return (Activity)act;
     }
    }
   }
  }catch(Throwable ignored){}
  return activity.get();
 }
 public static synchronized void init(Application app,Context base){
  releaseColdBootSpin(app);
  registerLifecycle(app);
  if(!initQueued&&base!=null)Brand.skipOriginalOnboarding(base);
  if(initialized||initQueued)return;
  initQueued=true;MAIN.post(()->initialize(app,base));
 }
 /**
  * TikTok 47.9.3 starts an AsyncTask (PreloaderInAppInit.LJIIZILJ) that busy-waits on a plain static long
  * (X.02mk.LJIIL) which AwemeHostApplication.attachBaseContext sets right after the mod bootstrap returns.
  * The mod bootstrap is long enough for the JIT to compile that loop with the read hoisted out of it, so the
  * thread then spins forever at 100% of a core (seen on device: 121 s CPU, PreloaderInAppInit.LJIIZILJ).
  * We are called first thing in the bootstrap; setting the value here lets the loop end as quickly as in stock
  * TikTok. attachBaseContext overwrites it with its own timestamp afterwards.
  */
 static void releaseColdBootSpin(Application app){
  try{
   java.lang.reflect.Field f=Class.forName("X.02mk",true,app.getClassLoader()).getDeclaredField("LJIIL");f.setAccessible(true);
   if(f.getType()==long.class&&f.getLong(null)==0L)f.setLong(null,android.os.SystemClock.uptimeMillis());
  }catch(Throwable ignored){}
 }
 private static synchronized void initialize(Application app,Context base){
  if(initialized)return;
  try{context=base.getApplicationContext();if(context==null)context=base;prefs=context.getSharedPreferences("ttmod_ai_skip",0);Core.prefs=prefs;initialized=true;Updater.initNotes();TempFiles.startSweep(context);
   if(!prefs.getBoolean("data_saver_v1",false))prefs.edit().putInt("ahead",0).putBoolean("cloud_on_metered",false).putBoolean("data_saver_v1",true).apply();
   if(!prefs.getBoolean("network_auto_v7",false))prefs.edit().putInt("ahead",Math.max(1,prefs.getInt("ahead",0))).putBoolean("cloud_on_metered",true).putBoolean("economy",true).putBoolean("network_auto_v7",true).apply();
   if(!prefs.getBoolean("quota_policy_v10",false)){android.content.SharedPreferences.Editor edit=prefs.edit().putBoolean("quota_policy_v10",true).putBoolean("save_requests",true);if(!FreeModels.google(prefs.getString("model","gemini-3.1-flash-lite")))edit.putString("model","gemini-3.1-flash-lite");edit.apply();}
   if(!prefs.getBoolean("speech_mode_v14",false))prefs.edit().putBoolean("local_speech",false).putBoolean("local_on_quota",true).putBoolean("speech_mode_v14",true).apply();
   if(!prefs.getBoolean("local_v24",false))prefs.edit().putBoolean("local_visual",true).putBoolean("local_auto",true).putBoolean("local_on_quota",true).putBoolean("local_v24",true).apply();
   status=OfflineSpeech.selected()?I18n.t("Без API: готов к локальной речи","Offline mode: ready for local speech"):prefs.getBoolean("local_visual",true)?I18n.t("Готов к локальной проверке","Ready for local banner check"):Providers.key().isEmpty()?I18n.t("Добавь ключ выбранного сервиса","Add API key for selected provider"):I18n.t("Готов к анализу","Ready to analyze");
   registerLifecycle(app);
   Activity resumed=recoverActivity();if(resumed!=null)MAIN.post(()->Updater.onResume(resumed));
   if(prefs.getBoolean("debug_native_checks",false)){MAIN.postDelayed(NativeDiagnostics::run,1500);MAIN.postDelayed(PineNativeChecks::run,12000);}
   MAIN.postDelayed(()->Updater.check(false),4000);
   MAIN.postDelayed(Stats::maybePing,20000);MAIN.postDelayed(CrashReport::reportShown,30000);AdBase.boot();MAIN.postDelayed(OverlayProbe::maybeStart,8000);ClassLoader cl=app.getClassLoader();CrashReport.installHandler();Experiments.boot();
   // Feature hooks look up TikTok classes from split dex files, which took ~2.5 s of the main thread on cold start.
   // They are not needed for the first screen, so they install on one low-priority thread once TikTok has drawn.
   MAIN.postDelayed(()->{Thread t=new Thread(()->{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);timed("active",()->ActiveTime.install(cl));timed("chat-store",()->ImDb.install(cl));timed("streak",()->StreakPacer.install(cl));timed("streak-timer",()->Streaks.install(cl));timed("like",()->LikeGuard.install(cl));timed("chat",()->ChatLock.install(cl));timed("export",()->ChatExport.install(cl));timed("views",()->ProfileViews.install(cl));timed("badges",()->Badges.install(cl));if(ExactDisplay.enabled())timed("display",()->ExactDisplay.install(cl));},"FraxTok-init");t.setDaemon(true);t.start();},3000);
   if(prefs.getBoolean("debug_local_probe",false))MAIN.postDelayed(LocalProbe::start,5000);
   if(!OfflineSpeech.selected()&&!prefs.getBoolean("debug_speech_probe",false)&&(!prefs.getBoolean("local_visual",true)||prefs.getBoolean("cloud_fallback",true)))ModelCatalog.refresh(false);
   if(prefs.getBoolean("debug_speech_probe",false))MAIN.postDelayed(SpeechProbe::start,3000);
  }catch(Throwable t){initialized=false;android.util.Log.e("AISkip","Initialization failed: "+t.getClass().getSimpleName());for(StackTraceElement frame:t.getStackTrace())android.util.Log.e("AISkip","  at "+frame);}
 }
 static void timed(String n,Runnable r){long t=android.os.SystemClock.uptimeMillis();try{r.run();}catch(Throwable e){android.util.Log.w("AISkip","init "+n+" failed");}android.util.Log.i("AISkip","init "+n+" "+(android.os.SystemClock.uptimeMillis()-t)+"ms");}
 static boolean enabled(){return prefs!=null&&prefs.getBoolean("enabled",true)&&(OfflineSpeech.selected()||prefs.getBoolean("local_visual",true)||!Providers.key().isEmpty());}
 static volatile int started;static volatile long backgroundSince;
 /** TikTok is hidden (app switcher or home) for over 3 s: stop analysis so the system does not kill it for CPU use in background. */
 static boolean inBackground(){long b=backgroundSince;return b>0&&activity.get()==null&&System.currentTimeMillis()-b>3000;}
 static void reportFailure(String id,String message){
  prefs.edit().putString("last_error",message).putLong("last_error_time",System.currentTimeMillis()).apply();
  if(!id.equals(currentId))return;status=message;
  if(prefs.getBoolean("error_messages",true))MAIN.post(()->{if(id.equals(currentId)&&recoverActivity()!=null)showChip("error:"+id,I18n.t("Анализ: ","Analysis: ")+message,()->{Activity a=recoverActivity();if(a!=null)Toast.makeText(a,message,Toast.LENGTH_LONG).show();},6500);});
 }
 public static void onFeed(Object response){
  if(NativeDiagnostics.probing)return;
  NativeFeed.prepare(response);
  try{Object value=field(response,"items");if(value instanceof List&&lastFeed!=value){lastFeed=value;feed=new ArrayList<>((List<?>)value);}}catch(Throwable ignored){}
 }
 public static void onProgress(Object player,String source,long position,long duration){
  if(LocalProbe.busy)return;
  if(activity.get()==null)MAIN.post(()->{Activity a=recoverActivity();if(a!=null)Updater.onResume(a);});
  try{
   if(prefs==null||duration<=0)return;
   boolean analyzing=enabled();
   if(!analyzing&&!ExactDisplay.enabled()&&!WatchHistory.enabled())return;
   Object aweme=getAweme(player);if(aweme==null)return;
   String id=String.valueOf(call(aweme,"getAid"));if(id.isEmpty()||id.equals("null"))return;
   Object video=call(aweme,"getVideo");if(video==null)return;
   long modelDuration=((Number)call(video,"getDuration")).longValue();
   if(Math.abs(duration-modelDuration)>1500)return;
   if(source!=null&&!source.isEmpty()&&!id.equals(source)){
    Object address=call(video,"getProperPlayAddr");Object sid=address==null?null:call(address,"getSourceId");if(!source.equals(sid))return;
   }
   long now=SystemClock.elapsedRealtime();boolean changed=!id.equals(currentId);
   boolean networkChanged=analyzing&&Engine.position(id,position);
   if(changed){ownVideo=Engine.ownAuthor(aweme);if(prefs.getBoolean("debug_feed",false))android.util.Log.i("AISkip","Focus "+id+" aiLabel="+FeedFilters.aiGenerated(aweme));currentId=id;lastLocalRetry=now;POLICY.reset(id);controller=new WeakReference<>(player);android.util.Log.i("AISkip","Focus "+id+" duration="+duration);if(analyzing)Engine.focus(aweme,feed);ExactDisplay.focus(aweme,id);MAIN.post(Bridge::hideChip);Timeline.invalidateAll();}
   WatchHistory.seen(aweme,id,position);
   if(!changed&&now-lastTick<85)return;lastTick=now;lastDuration=duration;lastPosition=position;lastPositionAt=now;
   if(ownVideo||!analyzing)return;
   MAIN.removeCallbacks(PAUSE);MAIN.postDelayed(PAUSE,1600);
   if(!changed&&networkChanged)Engine.focus(aweme,feed);
   if(!changed&&now-lastLocalRetry>15000){lastLocalRetry=now;Engine.focus(aweme,feed);}
   Engine.Result result=Engine.get(id);
   if(result==null){if(prefs.getBoolean("local_visual",true)&&(!prefs.getBoolean("cloud_fallback",true)||Providers.key().isEmpty())&&now-lastLocalRetry>5000){lastLocalRetry=now;Engine.focus(aweme,feed);}POLICY.update(id,position,duration,now,new SkipPolicy.Segment[0],false);return;}
   int off=AdCategory.off();
   SkipPolicy.Segment segment=POLICY.update(id,position,duration,now,AdCategory.gate(prefs.getBoolean("skip_all",true)?SkipPolicy.aggressive(result.segments):result.segments,off),prefs.getBoolean("auto",true));
   if(segment!=null){MAIN.post(()->seek(player,id,segment.end,duration,segment,position,true));return;}
   SkipPolicy.Segment manual=POLICY.manual(position,duration,AdCategory.gate(result.segments,off));
   if(manual!=null&&(!manual.clear||manual.confidence<.9||position>manual.start+650||!prefs.getBoolean("auto",true))){
    MAIN.post(()->{if(id.equals(currentId)&&lastPosition>=manual.start&&lastPosition<manual.end-300)showChip(id+":"+manual.start,off!=0&&manual.kind().off(off)?manual.kind().title()+I18n.t(" · Пропустить"," · Skip"):I18n.t("Пропустить рекламу","Skip ad"),()->seek(player,id,manual.end,duration,manual,lastPosition,true),2000);});
   }else if(chipTag.startsWith(id+":"))MAIN.post(Bridge::hideChip);
  }catch(Throwable t){android.util.Log.w("AISkip","Playback hook: "+t.getClass().getSimpleName());}
 }
 static void seek(Object player,String id,long target,long duration,SkipPolicy.Segment segment,long from,boolean allowUndo){
  try{
   if(!id.equals(currentId)||recoverActivity()==null)return;
   if(allowUndo&&ownVideo)return;
   if(allowUndo&&(SystemClock.elapsedRealtime()-lastPositionAt>1500||!SkipPolicy.canSeek(segment,lastPosition,duration))){hideChip();return;}
   Object aweme=getAweme(player);if(aweme==null||!id.equals(String.valueOf(call(aweme,"getAid"))))return;
   Object manager=call(player,"getPlayerManager");long clampedTarget=Math.max(0,Math.min(target,duration-100));float percentage=(float)(clampedTarget*100.0/duration);
   if(allowUndo)POLICY.noteAutoSeek(clampedTarget,SystemClock.elapsedRealtime());
   Method method=manager.getClass().getMethod("seek",float.class);method.setAccessible(true);method.invoke(manager,percentage);
   android.util.Log.i("AISkip","Seek "+id+" from="+from+" target="+target+" undo="+!allowUndo);
   if(allowUndo)POLICY.skipped(segment.start);else POLICY.suppress(segment.start);hideChip();
   if(allowUndo){prefs.edit().putInt("skips",prefs.getInt("skips",0)+1).apply();SkipStats.skipped(from,clampedTarget);MAIN.postDelayed(()->AdBase.skipped(id,duration),6000);showChip("undo:"+id,I18n.t("Реклама пропущена · Вернуть","Ad skipped · Undo"),()->{
    if(!id.equals(currentId))return;
    POLICY.suppress(segment.start);SkipStats.undone(from,clampedTarget);AdBase.undone(id);
    seek(player,id,Math.max(0,from-100),duration,segment,from,false);
    showChip("report:"+id,I18n.t("Это не реклама · Сообщить","Not an ad · Report"),
     ()->AdReport.confirm(recoverActivity(),"false_ad",id,from),5500);
   },4000);}
  }catch(Throwable t){status=I18n.t("Не удалось перемотать этот ролик","Could not seek this video");android.util.Log.w("AISkip","Seek failed: "+t.getClass().getSimpleName());}
 }
 static void showChip(String tag,String text,Runnable action,long timeout){
  Activity a=recoverActivity();if(a==null||a.isFinishing())return;if(tag.equals(chipTag))return;hideChip();
  try{FrameLayout root=a.findViewById(android.R.id.content);if(root==null)return;TextView v=new TextView(a);chip=v;chipTag=tag;v.setText(text);v.setTextColor(Color.WHITE);v.setTextSize(14);v.setGravity(Gravity.CENTER);v.setPadding(dp(a,16),dp(a,10),dp(a,16),dp(a,10));GradientDrawable bg=new GradientDrawable();bg.setColor(0xED242424);bg.setCornerRadius(dp(a,18));v.setBackground(bg);v.setElevation(dp(a,8));v.setOnClickListener(x->{hideChip();action.run();});FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);lp.topMargin=dp(a,100);root.addView(v,lp);MAIN.postDelayed(()->{if(chip==v)hideChip();},timeout);}catch(Throwable ignored){}
 }
 static String pauseAsked="";
 /** No progress tick for 1.6 s means the video is paused: offer a one-tap missed-ad report, once per video. */
 static final Runnable PAUSE=()->{try{String id=currentId;if(id==null||id.equals(pauseAsked)||!chipTag.isEmpty()||!prefs.getBoolean("report_chip",true))return;if(SystemClock.elapsedRealtime()-lastPositionAt<1500)return;Activity on=recoverActivity();if(on==null||!on.hasWindowFocus()||!videoShown(on.getWindow().getDecorView(),on.getWindow().getDecorView().getWidth()))return;pauseAsked=id;long pos=lastPosition;
  showChip("report:"+id,I18n.t("Тут реклама? Сообщить","Ad here? Report"),()->{Activity a=recoverActivity();if(a!=null)AdReport.confirm(a,"missed_ad",id,pos);},5000);}catch(Throwable ignored){}};
 /** Leaving the feed (inbox, profile) also stops the ticks. The question only makes sense with the video on screen. */
 static boolean videoShown(View v,int width){
  if(v==null||!v.isShown())return false;
  if(v instanceof android.view.TextureView||v instanceof android.view.SurfaceView){android.graphics.Rect r=new android.graphics.Rect();return v.getGlobalVisibleRect(r)&&r.width()>=width*.5f&&r.height()>width*.3f;}
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(videoShown(g.getChildAt(i),width))return true;}
  return false;
 }
 static void hideChip(){if(chip!=null&&chip.getParent() instanceof ViewGroup)((ViewGroup)chip.getParent()).removeView(chip);chip=null;chipTag="";}
 static int dp(Context c,float n){return (int)(n*c.getResources().getDisplayMetrics().density+.5f);}
 static Object getAweme(Object player){
  if(player==null)return null;
  for(String name:new String[]{"LLJJLIIIJLLLLLLLZ","LLJJIJI","LJJIJ"})try{Object a=call(player,name);if(a!=null)return a;}catch(Exception ignored){}
  return null;
 }
 // Class.getMethods() builds and sorts a large array on ART. Never do that on each progress tick.
 private static final java.util.concurrent.ConcurrentHashMap<Class<?>,java.util.concurrent.ConcurrentHashMap<String,Method>> getters=new java.util.concurrent.ConcurrentHashMap<>();
 static Object call(Object o,String name)throws Exception{
  if(o==null)return null;
  Class<?> type=o.getClass();
  java.util.concurrent.ConcurrentHashMap<String,Method> methods=getters.get(type);
  if(methods==null){
   methods=new java.util.concurrent.ConcurrentHashMap<>();
   java.util.concurrent.ConcurrentHashMap<String,Method> prior=getters.putIfAbsent(type,methods);
   if(prior!=null)methods=prior;
  }
  Method m=methods.get(name);
  if(m==null){m=type.getMethod(name);m.setAccessible(true);methods.put(name,m);}
  return m.invoke(o);
 }
 static Object call(Object o,String name,Object...args)throws Exception{if(o==null)return null;for(Method m:o.getClass().getMethods())if(m.getName().equals(name)&&m.getParameterTypes().length==args.length){m.setAccessible(true);return m.invoke(o,args);}throw new NoSuchMethodException(name);}
 static Object field(Object o,String name)throws Exception{for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(NoSuchFieldException ignored){}throw new NoSuchFieldException(name);}
 static Method method(Class<?> cls,String name,Class<?>...types)throws Exception{Method m=cls.getDeclaredMethod(name,types);m.setAccessible(true);return m;}
 static void changed(){Engine.clear();currentId="";Timeline.invalidateAll();status=enabled()?I18n.t("Настройки сохранены","Settings saved"):I18n.t("Автопропуск выключен","Auto-skip disabled");}
}

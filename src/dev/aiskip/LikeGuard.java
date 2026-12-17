package dev.aiskip;
import android.app.*;import java.lang.reflect.*;import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/**
 * Asks "Like it?" before liking an old video of someone you know (you follow them, they follow you, or you are on
 * their profile). Random videos from recommendations are liked without a question. Hooks the two short UI entry
 * points of the like button (tap and double tap); the network request itself is never touched.
 */
final class LikeGuard {
 private LikeGuard(){}
 static final String TAG="AISkipHooks";
 static volatile boolean bypass;

 static void install(ClassLoader cl){
  try{
   Class<?> vm=Class.forName("com.ss.android.ugc.aweme.feed.assem.digg.VideoDiggVM",false,cl);
   Class<?> aweme=Class.forName("com.ss.android.ugc.aweme.feed.model.Aweme",false,cl);
   Method tap=vm.getDeclaredMethod("I93",aweme,String.class,Class.forName("kotlin.jvm.functions.Function1",false,cl));
   Method doubleTap=vm.getDeclaredMethod("lt",aweme);
   MethodHook hook=new MethodHook(){@Override public void beforeCall(Pine.CallFrame frame){
    try{
     if(bypass||Bridge.prefs==null||!Bridge.prefs.getBoolean("like_guard",false))return;
     Object a=frame.args[0];if(a==null||((Number)call(a,"getUserDigg")).intValue()!=0)return;
     Field et=findField(vm,"eventType");String page=et==null?null:(String)et.get(frame.thisObject);
     long created=((Number)call(a,"getCreateTime")).longValue();
     Object author=call(a,"getAuthor");
     int follow=author==null?0:((Number)call(author,"getFollowStatus")).intValue();
     int follower=author==null?0:((Number)call(author,"getFollowerStatus")).intValue();
     int days=Bridge.prefs.getInt("like_guard_days",30);
     if(!ask(follow,follower,"others_homepage".equals(page),created,System.currentTimeMillis()/1000,days))return;
     Activity act=Bridge.recoverActivity();if(act==null)return;
     Method m=(Method)frame.method;Object self=frame.thisObject;Object[] args=frame.args.clone();
     frame.setResult(null);
     try{
      Object s=ModUi.sheet(act,I18n.t("Точно лайкнуть?","Like this video?"),I18n.t("Видео старше "+days+" дн. Лайк покажет автору, что ты листал его профиль далеко вниз.","This video is older than "+days+" days. A like shows the author you scrolled far down their profile."));
      Bridge.method(s.getClass(),"a",CharSequence.class,Runnable.class).invoke(s,I18n.t("Лайкнуть","Like"),(Runnable)()->{try{ModUi.sheetDialog(s).dismiss();}catch(Exception ignored){}try{bypass=true;m.setAccessible(true);m.invoke(self,args);}catch(Throwable ignored){}finally{bypass=false;}});
      ModUi.showSheet(s);
     }catch(Throwable sheetError){
      new AlertDialog.Builder(act).setTitle(I18n.t("Точно лайкнуть?","Like it?")).setPositiveButton(I18n.t("Лайкнуть","Like"),(d,w)->{try{bypass=true;m.setAccessible(true);m.invoke(self,args);}catch(Throwable ignored){}finally{bypass=false;}}).setNegativeButton(I18n.t("Отмена","Cancel"),null).show();
     }
    }catch(Throwable error){android.util.Log.w(TAG,"Like guard skipped",error);}
   }};
   Pine.hook(tap,hook);Pine.hook(doubleTap,hook);
   android.util.Log.i(TAG,"Like guard installed");
  }catch(Throwable error){android.util.Log.w(TAG,"Like guard unavailable",error);}
 }

 /** Pure rule: someone you know (or you are on their profile) and the video is older than the threshold. */
 static boolean ask(int followStatus,int followerStatus,boolean onTheirProfile,long createdSec,long nowSec,int days){
  boolean known=followStatus!=0||followerStatus!=0||onTheirProfile;
  return known&&createdSec>0&&nowSec-createdSec>days*86400L;
 }

 static Object call(Object o,String name)throws Exception{Method m=o.getClass().getMethod(name);return m.invoke(o);}
 static Field findField(Class<?> c,String n){for(;c!=null;c=c.getSuperclass())try{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}catch(NoSuchFieldException ignored){}return null;}
}

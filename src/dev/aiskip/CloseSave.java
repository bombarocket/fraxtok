package dev.aiskip;

import java.lang.reflect.*;
import java.util.*;
import top.canyie.pine.*;
import top.canyie.pine.callback.MethodHook;

/** "Save" in the share menu of other people's stories and close-friends posts. TikTok leaves it out of other people's stories and marks it hidden there and for close friends; the button and the download behind it are TikTok's own. */
final class CloseSave {
 private CloseSave(){}
 static void install(ClassLoader cl){
  try{
   Class<?> menu=Class.forName("X.0HiL",false,cl);Method build=menu.getDeclaredMethod("LJJJJJ"),save=menu.getDeclaredMethod("LJIJJLI");save.setAccessible(true);
   Pine.hook(build,new MethodHook(){
    @Override public void beforeCall(Pine.CallFrame f){try{Object v=Followers.field(f.thisObject,"LIZIZ");if(close(v)||story(v))unlock(v);}catch(Throwable t){warn("unlock",t);}}
    @Override public void afterCall(Pine.CallFrame f){
     try{Object v=Followers.field(f.thisObject,"LIZIZ");if(!close(v)&&!story(v))return;boolean had=has(f.thisObject);if(!had)save.invoke(f.thisObject);
      android.util.Log.i("AISkip","Close friends menu close="+close(v)+" type="+Bridge.call(v,"getAwemeType")+" had="+had+" save="+has(f.thisObject));
     }catch(Throwable t){warn("menu",t);}
    }
   });
   android.util.Log.i("AISkip","Close friends save installed");
  }catch(Throwable t){warn("install",t);}
 }
 private static void warn(String what,Throwable t){Throwable c=t.getCause()==null?t:t.getCause();android.util.Log.w("AISkip","Close friends "+what+": "+c.getClass().getSimpleName());}
 private static boolean close(Object v)throws Exception{return v!=null&&Boolean.TRUE.equals(Bridge.call(v,"isInnerCircle"));}
 private static boolean story(Object v)throws Exception{if(v==null||!Boolean.TRUE.equals(Bridge.call(v,"getIsTikTokStory")))return false;Object user=Bridge.call(v,"getAuthor");return user!=null&&!String.valueOf(Bridge.call(user,"getUid")).equals(Streaks.me(Bridge.context.getClassLoader()));}
 private static void unlock(Object v)throws Exception{
  Object acl=Bridge.call(v,"getAwemeACLShareInfo");if(acl==null)return;
  for(String name:new String[]{"getDownloadGeneral","getDownloadMaskPanel"}){Object one=Bridge.call(acl,name);if(one==null)continue;
   android.util.Log.i("AISkip","Close friends "+name+" code="+Followers.field(one,"code")+" show="+Followers.field(one,"showType"));set(one,"code",0);set(one,"showType",2);}
 }
 private static void set(Object o,String name,Object v)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 private static boolean has(Object menu)throws Exception{Object list=Followers.field(Followers.field(menu,"LJFF"),"LJFF");if(list instanceof List)for(Object one:(List<?>)list){Object key=Bridge.call(one,"key");if("save".equals(key)||"save_photo".equals(key))return true;}return false;}
}

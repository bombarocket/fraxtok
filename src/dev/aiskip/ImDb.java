package dev.aiskip;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Read access to TikTok's own chat database. On some phones TikTok keeps chats in an encrypted WCDB file
 * (encrypted_<uid>_im.db) whose key only TikTok holds, so the mod reads through the database object TikTok
 * already opened. The object comes from WCDB's own static list of open databases. There are no hooks here on purpose:
 * TikTok queries this class from many threads during start, and a call that lands while Pine is still installing the
 * hook aborts the whole app (syncMethodInfo, obj == null). Nothing is written and the key is never read or stored.
 */
final class ImDb {
 private static final String WCDB="com.tencent.wcdb.database.SQLiteDatabase";
 private static final Map<String,Object> open=new ConcurrentHashMap<>();
 private static volatile Method query;
 private static volatile boolean installed;
 private ImDb(){}

 static synchronized void install(ClassLoader cl){
  if(installed)return;installed=true;
  try{
   Class<?> db=Class.forName(WCDB,false,cl);
   for(Method m:db.getDeclaredMethods()){
    Class<?>[] p=m.getParameterTypes();
    // Names are obfuscated and change between builds: match by signature. rawQuery(String sql, Object[] args, String table) -> cursor.
    if(!java.lang.reflect.Modifier.isStatic(m.getModifiers())&&p.length==3&&p[0]==String.class&&p[1]==Object[].class&&p[2]==String.class&&!m.getReturnType().isPrimitive()&&m.getReturnType()!=String.class){m.setAccessible(true);query=m;}
   }
   android.util.Log.i("AISkip","Chat db reader ready query="+(query!=null));
  }catch(Throwable t){android.util.Log.w("AISkip","Chat db tap: "+t.getClass().getSimpleName());}
 }

 private static void remember(Object db,String file){
  if(db==null||file==null)return;
  String name=new java.io.File(file).getName();
  if(name.endsWith("_im.db")&&open.put(name,db)==null)android.util.Log.i("AISkip","Chat db open "+name.replaceAll("\\d{6,}","<id>"));
 }

 /** TikTok's open database for this account, or null when TikTok has not opened it yet in this process. */
 static Object of(String me){
  Object db=usable("encrypted_"+me+"_im.db");if(db==null)db=usable(me+"_im.db");
  if(db!=null)return db;
  scan();
  db=usable("encrypted_"+me+"_im.db");return db!=null?db:usable(me+"_im.db");
 }

 /** adb shell setprop debug.fraxtok.export screen: skips the database to check the on-screen fallback. */
 static boolean test(String mode){
  try{return mode.equals(Class.forName("android.os.SystemProperties").getMethod("get",String.class).invoke(null,"debug.fraxtok.export"));}
  catch(Throwable t){return false;}
 }

 /** A database TikTok closed (account switch, reopened chat) must not be used again. */
 private static Object usable(String name){
  Object db=open.get(name);if(db==null)return null;
  try{if(!(Boolean)db.getClass().getMethod("isOpen").invoke(db)){open.remove(name,db);return null;}}catch(Throwable ignored){}
  return db;
 }

 /** WCDB keeps every open database as a key of a static WeakHashMap, like Android's SQLiteDatabase.sActiveDatabases. */
 private static void scan(){
  Method q=query;if(q==null)return;int before=open.size();
  try{
   for(java.lang.reflect.Field f:q.getDeclaringClass().getDeclaredFields()){
    if(!java.lang.reflect.Modifier.isStatic(f.getModifiers())||f.getType()!=java.util.WeakHashMap.class)continue;
    f.setAccessible(true);Map<?,?> all=(Map<?,?>)f.get(null);if(all==null)continue;
    List<Object> dbs;synchronized(all){dbs=new ArrayList<>(all.keySet());}
    for(Object db:dbs){
     if(db==null||!q.getDeclaringClass().isInstance(db)||!(Boolean)db.getClass().getMethod("isOpen").invoke(db))continue;
     String t=String.valueOf(db);int i=t.indexOf(": ");remember(db,i<0?t:t.substring(i+2));
    }
   }
   android.util.Log.i("AISkip","Chat db scan found="+(open.size()-before));
  }catch(Throwable t){android.util.Log.w("AISkip","Chat db scan: "+t.getClass().getSimpleName());}
 }

 static boolean ready(String me){return of(me)!=null&&query!=null;}

 static List<String[]> query(String me,String sql,String[] args)throws Exception{
  Object db=of(me);if(db==null||query==null)throw new java.io.IOException("chat database not open");
  Object c=query.invoke(db,sql,args,null);List<String[]> out=new ArrayList<>();if(c==null)return out;
  Class<?> k=c.getClass();
  Method next=k.getMethod("moveToNext"),count=k.getMethod("getColumnCount"),str=k.getMethod("getString",int.class),close=k.getMethod("close");
  try{int n=(Integer)count.invoke(c);while((Boolean)next.invoke(c)){String[] r=new String[n];for(int i=0;i<n;i++)r[i]=(String)str.invoke(c,i);out.add(r);}}
  finally{close.invoke(c);}
  return out;
 }
}

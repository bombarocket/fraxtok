package dev.aiskip;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/**
 * Read access to TikTok's own chat database. On some phones TikTok keeps chats in an encrypted WCDB file
 * (encrypted_<uid>_im.db) whose key only TikTok holds, so the mod reads through the database object TikTok
 * already opened. Two hooks on com.tencent.wcdb.database.SQLiteDatabase (TikTok 47.9.3):
 * LJJLIIIJ(path, key, cipherSpec, factory, flags, handler) opens a database, LJJLIL(sql, args, table) runs a
 * query and returns a cursor. The first catches the database when it is opened, the second when the hook came
 * after the open. Nothing is written and the key is never read or stored.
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
   for(Method m:db.getDeclaredMethods()){
    Class<?>[] p=m.getParameterTypes();
    if(java.lang.reflect.Modifier.isStatic(m.getModifiers())&&p.length==6&&p[0]==String.class&&p[1]==byte[].class&&m.getReturnType()==db)
     Pine.hook(m,new MethodHook(){@Override public void afterCall(Pine.CallFrame f){remember(f.getResult(),(String)f.args[0]);}});
   }
   if(query!=null)Pine.hook(query,new MethodHook(){@Override public void beforeCall(Pine.CallFrame f){
    Object self=f.thisObject;if(self==null||open.containsValue(self))return;
    // WCDB's toString() is "SQLiteDatabase: <path>".
    try{String t=String.valueOf(self);int i=t.indexOf(": ");remember(self,i<0?t:t.substring(i+2));}catch(Throwable ignored){}
   }});
   android.util.Log.i("AISkip","Chat db tap installed query="+(query!=null));
  }catch(Throwable t){android.util.Log.w("AISkip","Chat db tap: "+t.getClass().getSimpleName());}
 }

 private static void remember(Object db,String file){
  if(db==null||file==null)return;
  String name=new java.io.File(file).getName();
  if(name.endsWith("_im.db")&&open.put(name,db)==null)android.util.Log.i("AISkip","Chat db open "+name.replaceAll("\\d{6,}","<id>"));
 }

 /** TikTok's open database for this account, or null when TikTok has not opened it yet in this process. */
 static Object of(String me){
  Object db=open.get("encrypted_"+me+"_im.db");
  return db!=null?db:open.get(me+"_im.db");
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

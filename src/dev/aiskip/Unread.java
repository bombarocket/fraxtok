package dev.aiskip;

import android.os.SystemClock;
import java.util.*;

/** How many new messages wait in each chat. Reads the number TikTok keeps in its local chat list, nothing is marked as read. */
final class Unread {
 private static volatile Map<String,Integer> counts=Collections.emptyMap();
 private static volatile long at;private static volatile boolean busy;
 private Unread(){}

 /** A chat id "0:1:a:b" or, for a person without a chat id, their user id. */
 static int of(String key){return find(counts,key);}
 static int find(Map<String,Integer> all,String key){
  if(key==null||key.isEmpty())return 0;Integer n=all.get(key);if(n!=null)return n;
  if(!key.contains(":"))for(Map.Entry<String,Integer> e:all.entrySet()){String[] p=e.getKey().split(":");if(p.length==4&&p[1].equals("1")&&(p[2].equals(key)||p[3].equals(key)))return e.getValue();}
  return 0;
 }
 static String label(int n){return n<=0?"":n>99?"+99":"+"+n;}

 /** Reads again when the numbers are older than two seconds; calls back on the main thread if they changed. */
 static void refresh(Runnable changed){
  if(busy||SystemClock.elapsedRealtime()-at<2000&&at>0)return;busy=true;
  Thread t=new Thread(()->{Map<String,Integer> next=null;
   try{next=load();}catch(Throwable e){android.util.Log.w("AISkip","Unread: "+e.getClass().getSimpleName());}
   at=SystemClock.elapsedRealtime();busy=false;
   if(next!=null&&!next.equals(counts)){counts=next;Bridge.MAIN.post(changed);}
  },"FraxTok-unread");t.setDaemon(true);t.start();
 }
 private static Map<String,Integer> load()throws Exception{
  Map<String,Integer> out=new HashMap<>();String me=Streaks.me(Bridge.context.getClassLoader());if(me.isEmpty())return out;
  for(String[] r:ChatExport.msgQuery(me,"select conversation_id,unread_count from conversation_list where unread_count>0",new String[0]))if(r[0]!=null&&r[1]!=null)out.put(r[0],Integer.parseInt(r[1]));
  return out;
 }
}

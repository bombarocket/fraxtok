package dev.aiskip;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;import java.io.File;import java.util.*;

/**
 * Per-chat statistics from TikTok's own local message database, opened read-only. Nothing leaves the phone.
 * A new conversation starts after a pause longer than GAP_MS; reply time counts only answers within GAP_MS.
 */
final class ChatStats {
 private ChatStats(){}
 static final long GAP_MS=6*3600000L;

 static final class Result{String who;int mine,theirs,startedByMe,starts;long myReplySum,theirReplySum;int myReplies,theirReplies;}

 /** messages: {sender, createdMs}, sorted by time. */
 static Result compute(List<long[]> messages,long me){
  Result r=new Result();long prevSender=0,prevTime=-1;
  for(long[] m:messages){
   boolean mine=m[0]==me;if(mine)r.mine++;else r.theirs++;
   if(prevTime<0||m[1]-prevTime>GAP_MS){r.starts++;if(mine)r.startedByMe++;}
   else if(m[0]!=prevSender){long d=m[1]-prevTime;if(mine){r.myReplySum+=d;r.myReplies++;}else{r.theirReplySum+=d;r.theirReplies++;}}
   prevSender=m[0];prevTime=m[1];
  }
  return r;
 }

 static String line(Result r,boolean ru){
  String first=r.starts==0?"—":Math.round(100.0*r.startedByMe/r.starts)+"%";
  String my=r.myReplies==0?"—":SkipStats.duration(Math.max(1000,r.myReplySum/r.myReplies),ru),their=r.theirReplies==0?"—":SkipStats.duration(Math.max(1000,r.theirReplySum/r.theirReplies),ru);
  return ru?"сообщений: ты "+r.mine+" · собеседник "+r.theirs+"\nпервым пишешь ты: "+first+"\nсреднее время ответа: ты "+my+" · собеседник "+their
          :"messages: you "+r.mine+" · them "+r.theirs+"\nyou start: "+first+"\naverage reply: you "+my+" · them "+their;
 }

 /** Top chats by message count. Empty when the database is not found. */
 static List<Result> load(int limit){
  List<Result> out=new ArrayList<>();
  try{
   File dir=Bridge.context.getDatabasePath("x").getParentFile();String me=null;
   for(String f:dir.list())if(f.endsWith("_im.db")){me=f.substring(0,f.length()-6);break;}
   if(me==null)return out;long uid=Long.parseLong(me);
   Map<Long,String> names=new HashMap<>();
   File contacts=new File(dir,"db_im_contact-"+me);
   if(contacts.exists())try(SQLiteDatabase c=SQLiteDatabase.openDatabase(contacts.getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor q=c.rawQuery("select UID,UNIQUE_ID,NICK_NAME from IM_USER_BASE_INFO",null)){
    while(q.moveToNext()){String h=q.getString(1);names.put(q.getLong(0),h!=null&&!h.isEmpty()?"@"+h:q.getString(2));}}
   try(SQLiteDatabase db=SQLiteDatabase.openDatabase(new File(dir,me+"_im.db").getPath(),null,SQLiteDatabase.OPEN_READONLY)){
    List<String> convs=new ArrayList<>();
    try(Cursor q=db.rawQuery("select conversation_id from msg where conversation_type=1 and deleted=0 group by conversation_id order by count(*) desc limit "+limit,null)){while(q.moveToNext())convs.add(q.getString(0));}
    for(String conv:convs){
     List<long[]> msgs=new ArrayList<>();
     try(Cursor q=db.rawQuery("select sender,created_time from msg where conversation_id=? and deleted=0 order by created_time",new String[]{conv})){while(q.moveToNext())msgs.add(new long[]{q.getLong(0),q.getLong(1)});}
     Result r=compute(msgs,uid);r.who=partner(conv,uid,names);out.add(r);
    }
   }
  }catch(Throwable error){android.util.Log.w("AISkip","Chat stats unavailable",error);}
  return out;
 }

 static String partner(String conv,long me,Map<Long,String> names){
  for(String p:conv.split(":"))try{long id=Long.parseLong(p);if(id>1000&&id!=me){String n=names.get(id);return n!=null?n:"id "+id;}}catch(NumberFormatException ignored){}
  return "?";
 }
}

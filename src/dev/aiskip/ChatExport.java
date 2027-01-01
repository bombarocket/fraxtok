package dev.aiskip;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/** Tap for this conversation. A long press keeps the optional file import accessible. */
final class ChatExport {
 private static final String TAG="fraxtok-export";
 static final Pattern CONV=Pattern.compile("\\d+:\\d+:\\d+:\\d+");
 private static boolean installed;
 private static WeakReference<Object> chatRoot=new WeakReference<>(null);
 private ChatExport(){}

 static synchronized void install(ClassLoader loader){
  if(installed)return;
  try{
   // The "..." page (SingleDetailFragment) lives in a split module under an obfuscated package, so the hook goes on
   // the base Fragment.onResume (found from the chat root fragment) and the page is recognised by its simple name.
   Class<?> c0=Class.forName("com.ss.android.ugc.aweme.im.sdk.chat.ui.singleactivity.BaseChatRootFragment",false,loader);
   Method created=null;
   for(Class<?> k=c0;k!=null&&k!=Object.class;k=k.getSuperclass())try{created=k.getDeclaredMethod("onResume");}catch(NoSuchMethodException ignored){}
   if(created==null){android.util.Log.w("AISkip","Chat export: base onResume not found");return;}
   Pine.hook(created,new MethodHook(){@Override public void afterCall(Pine.CallFrame f){
    try{
     Class<?> k=f.thisObject.getClass();
     if(c0.isInstance(f.thisObject)){chatRoot=new WeakReference<>(f.thisObject);Dictation.attach((View)k.getMethod("getView").invoke(f.thisObject));}
     if(k.getSimpleName().equals("SingleDetailFragment")){
      // The page's own arguments name the chat it was opened from. Fields are a guess and come last.
      String conv=convArgs(f.thisObject);if(conv==null)conv=convArgs(chatRoot.get());if(conv==null)conv=convOf(f.thisObject);
      final String id=conv;
      View root=(View)k.getMethod("getView").invoke(f.thisObject);
      WeakReference<Object> target=chatRoot;
      if(root!=null)root.postDelayed(()->{if(root.isAttachedToWindow())addRow(root,id,target);},400);
     }
    }catch(Throwable t){android.util.Log.w("AISkip","Export hook: "+t.getClass().getSimpleName());}
   }});
   installed=true;android.util.Log.i("AISkip","Chat export installed");
  }catch(Throwable t){android.util.Log.w("AISkip","Chat export unavailable: "+t.getClass().getSimpleName());}
 }

 static String convOf(Object fragment){
  String conv=convArgs(fragment);
  return conv!=null?conv:fields(fragment,2);
 }

 static String convArgs(Object fragment){
  if(fragment==null)return null;
  try{Bundle b=(Bundle)fragment.getClass().getMethod("getArguments").invoke(fragment);if(b!=null)
   for(String k:b.keySet()){Object v=b.get(k);if(v==null)continue;Matcher m=CONV.matcher(String.valueOf(v));if(m.find())return m.group();
    if(v instanceof Bundle)for(String k2:((Bundle)v).keySet()){Matcher m2=CONV.matcher(String.valueOf(((Bundle)v).get(k2)));if(m2.find())return m2.group();}}
  }catch(Throwable ignored){}
  return null;
 }

 /** Looks for a conversation id in String fields of the object and, one level down, of the objects it holds. */
 static String fields(Object o,int depth){
  if(o==null||depth<=0)return null;
  for(Class<?> k=o.getClass();k!=null&&k!=Object.class&&!k.getName().startsWith("android.")&&!k.getName().startsWith("androidx.");k=k.getSuperclass())
   for(java.lang.reflect.Field f:k.getDeclaredFields()){
    if(java.lang.reflect.Modifier.isStatic(f.getModifiers())||f.getType().isPrimitive())continue;
    try{f.setAccessible(true);Object v=f.get(o);if(v==null)continue;
     if(v instanceof String){Matcher m=CONV.matcher((String)v);if(m.matches())return m.group();}
     else if(depth>1&&!(v instanceof View)&&!(v instanceof android.content.Context)&&!v.getClass().isArray()&&!(v instanceof java.util.Collection)&&!(v instanceof Map)){String r=fields(v,depth-1);if(r!=null)return r;}
    }catch(Throwable ignored){}
   }
  return null;
 }

 static boolean current(Object fragment){return fragment!=null&&chatRoot.get()==fragment;}

 private static void bind(View row,String nick,String conv,WeakReference<Object> target){
  row.setOnClickListener(v->ChatArchivePicker.start(v,nick,conv,target.get()));
  row.setOnLongClickListener(v->{ChatArchivePicker.manual(v);return true;});
 }

 private static void addRow(View root,String conv,WeakReference<Object> target){
  View existing=root.findViewWithTag(TAG);
  int id=root.getResources().getIdentifier("title_tv","id",root.getContext().getPackageName());
  List<View> titles=new ArrayList<>();collect(root,id,titles);for(int i=titles.size()-1;i>=0;i--)if(findIcon((ViewGroup)titles.get(i).getParent())==null||inPager(titles.get(i)))titles.remove(i);
  if(titles.size()<2)return;
  View a=titles.get(0),last=titles.get(titles.size()-1);
  if(existing!=null){bind(existing,title(root,a),conv,target);return;}
  // The rows' list: the nearest vertical LinearLayout above the last label that holds several rows.
  ViewGroup box=null;
  for(Object x=last.getParent();x instanceof ViewGroup;x=((ViewGroup)x).getParent()){ViewGroup g=(ViewGroup)x;
   if(!(g instanceof android.widget.LinearLayout)||((android.widget.LinearLayout)g).getOrientation()!=android.widget.LinearLayout.VERTICAL)continue;
   int rows=g.getChildCount();
   if(rows>=4){box=g;break;}}
  if(box==null)return;
  View lastRow=last;while(lastRow.getParent()!=box)lastRow=(View)lastRow.getParent();
  TextView proto=(TextView)last;
  // Same layout as TikTok's rows: icon column, then the label. The icon is a "download" arrow drawn in the label's color,
  // at the size and position of the row icon next to the last label.
  android.widget.ImageView protoIcon=findIcon((ViewGroup)last.getParent());
  int[] p=new int[2],r=new int[2],ic=new int[2];proto.getLocationInWindow(p);lastRow.getLocationInWindow(r);
  android.widget.LinearLayout row=new android.widget.LinearLayout(root.getContext());row.setTag(TAG);
  row.setOrientation(android.widget.LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(lastRow.getHeight());
  int color=proto.getCurrentTextColor();
  if(protoIcon!=null){
   protoIcon.getLocationInWindow(ic);int size=protoIcon.getWidth();
   android.widget.ImageView icon=new android.widget.ImageView(root.getContext());icon.setImageDrawable(new DownloadIcon(color));
   android.widget.LinearLayout.LayoutParams lp=new android.widget.LinearLayout.LayoutParams(size,protoIcon.getHeight());lp.leftMargin=ic[0]-r[0];lp.rightMargin=p[0]-(ic[0]+size);
   row.addView(icon,lp);
  }else row.setPadding(p[0]-r[0],0,0,0);
  TextView label=new TextView(root.getContext());label.setText(I18n.t("Экспорт переписки","Export chat"));
  label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,proto.getTextSize());label.setTextColor(proto.getTextColors());label.setTypeface(proto.getTypeface());
  row.addView(label);
  android.util.TypedValue tv=new android.util.TypedValue();
  if(root.getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,tv,true))row.setBackgroundResource(tv.resourceId);
  final String nick=title(root,a);
  bind(row,nick,conv,target);
  box.addView(row,box.indexOfChild(lastRow)+1,new ViewGroup.LayoutParams(-1,-2));
 }

 private static boolean inPager(View v){for(Object x=v.getParent();x instanceof View;x=((View)x).getParent())if(x.getClass().getName().contains("ViewPager"))return true;return false;}

 private static android.widget.ImageView findIcon(ViewGroup g){
  for(int i=0;i<g.getChildCount();i++){View c=g.getChildAt(i);if(c instanceof android.widget.ImageView&&c.getVisibility()==View.VISIBLE&&c.getWidth()>0)return (android.widget.ImageView)c;}
  return null;
 }

 /** The chat partner's name: the biggest text above the first menu row (the bold name under the avatar). */
 private static String title(View root,View firstRow){
  List<TextView> all=new ArrayList<>();collectText(root,all);int[] f=new int[2];firstRow.getLocationInWindow(f);
  TextView best=null;for(TextView t:all){int[] l=new int[2];t.getLocationInWindow(l);if(l[1]<f[1]&&t.getText().length()>0&&(best==null||t.getTextSize()>best.getTextSize()))best=t;}
  return best==null?null:best.getText().toString();
 }

 private static void collectText(View v,List<TextView> out){
  if(v instanceof TextView&&v.getVisibility()==View.VISIBLE)out.add((TextView)v);
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collectText(g.getChildAt(i),out);}
 }

 /** Line icon: an arrow down onto a tray, stroke like TikTok's outline icons. */
 static final class DownloadIcon extends android.graphics.drawable.Drawable{
  final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  DownloadIcon(int color){paint.setColor(color);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);}
  @Override public void draw(android.graphics.Canvas c){
   android.graphics.Rect b=getBounds();float s=Math.min(b.width(),b.height()),x=b.exactCenterX(),y=b.exactCenterY(),u=s/24f;paint.setStrokeWidth(2f*u);
   android.graphics.Path p=new android.graphics.Path();
   p.moveTo(x,y-8*u);p.lineTo(x,y+4*u);p.moveTo(x-5*u,y-1*u);p.lineTo(x,y+4*u);p.lineTo(x+5*u,y-1*u);
   p.moveTo(x-8*u,y+3*u);p.lineTo(x-8*u,y+8*u);p.lineTo(x+8*u,y+8*u);p.lineTo(x+8*u,y+3*u);
   c.drawPath(p,paint);
  }
  @Override public void setAlpha(int a){paint.setAlpha(a);}
  @Override public void setColorFilter(android.graphics.ColorFilter f){paint.setColorFilter(f);}
  @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
 }

 private static void collect(View v,int id,List<View> out){
  if(v.getId()==id&&v instanceof TextView&&v.getVisibility()==View.VISIBLE)out.add(v);
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collect(g.getChildAt(i),id,out);}
 }

 static final class Local {
  final ChatFiles.Chat chat;
  final String reason;
  Local(ChatFiles.Chat c,String message){chat=c;reason=message;}
 }
 private static Local failed(String why){
  android.util.Log.w("AISkip","Chat export local: "+why);
  return new Local(null,why);
 }
 static Local local(String nick,String conv,int count){
  if(count<0||count>ScreenHistory.LIMIT)return failed("count");
  if(ImDb.test("screen"))return failed("test");
  try{
   List<String> known=accounts();
   // The last screen, the most recent account and the current conversation can all differ.
   // Never substitute a previous chat when the current one cannot be identified.
   if(known.isEmpty())return failed("no-db");
   if(conv==null){
    String only=null;
    for(String a:known)if(!encrypted(a)||ImDb.ready(a)){
     String c=findConv(nick,a);if(c==null)continue;
     if(only!=null&&!only.equals(c))return failed("nick-ambiguous");
     only=c;
    }
    conv=only;
   }
   if(conv==null)return failed("no-chat-id");
   List<String> mine=owners(known,conv);
   if(mine.isEmpty())return failed(conv.split(":")[1].equals("1")?"other-account":"group");
   // Both people may be accounts of this phone. TikTok keeps the current account's database open, so it goes first.
   java.util.Collections.sort(mine,(x,y)->Boolean.compare(ImDb.ready(y),ImDb.ready(x)));
   String why="empty";
   for(String me:mine){
    if(encrypted(me)&&!ImDb.ready(me)){why="db-not-open";continue;}
    ChatFiles.Chat chat=loadPlain(conv,me,count);
    if(chat!=null)return new Local(chat,null);
   }
   return failed(why);
  }catch(Throwable e){
   Throwable c=e instanceof java.lang.reflect.InvocationTargetException&&e.getCause()!=null?e.getCause():e;
   return failed("db-"+c.getClass().getSimpleName());
  }
 }

 /** Accounts of this phone that take part in the one-to-one chat, most recently used first. */
 static List<String> owners(List<String> accounts,String conv){
  List<String> out=new ArrayList<>();
  if(conv==null||!CONV.matcher(conv).matches())return out;
  String[] p=conv.split(":");
  if(p[1].equals("1"))for(String a:accounts)if(a.equals(p[2])||a.equals(p[3]))out.add(a);
  return out;
 }

 static String owner(List<String> accounts,String conv){
  if(conv==null||!CONV.matcher(conv).matches())return null;
  String[] parts=conv.split(":");
  if(!parts[1].equals("1"))return null;
  boolean left=accounts.contains(parts[2]),right=accounts.contains(parts[3]);
  return left==right?null:left?parts[2]:parts[3];
 }

 /** Finds the one-to-one conversation with the person whose nick or @handle is shown on the page. */
 static String findConv(String nick,String me)throws Exception{
  if(nick==null)return null;
  String n=nick.trim(),h=n.startsWith("@")?n.substring(1):n;
  File dir=Bridge.context.getDatabasePath("x").getParentFile();
   long uid=0;File contacts=new File(dir,"db_im_contact-"+me);
   if(contacts.exists())try(SQLiteDatabase c=SQLiteDatabase.openDatabase(contacts.getPath(),null,SQLiteDatabase.OPEN_READONLY);
       Cursor q=c.rawQuery("select UID from IM_USER_BASE_INFO where trim(NICK_NAME)=? collate nocase or UNIQUE_ID=? collate nocase limit 2",new String[]{n,h})){if(q.moveToNext())uid=q.getLong(0);if(q.moveToNext())return null;}
   if(uid==0)return null;
   List<String[]> found=msgQuery(me,"select distinct conversation_id from msg where conversation_type=1 and (conversation_id like ? or conversation_id like ?) limit 2",new String[]{"%:"+uid,"%:"+uid+":%"});
   return found.size()==1?found.get(0)[0]:null;
 }

 static boolean encrypted(String me){return Bridge.context.getDatabasePath("encrypted_"+me+"_im.db").exists();}

 static List<String[]> msgQuery(String me,String sql,String[] args)throws Exception{
  List<String[]> out=new ArrayList<>();
  if(encrypted(me)||ImDb.ready(me))return ImDb.query(me,sql,args);
  if(!Bridge.context.getDatabasePath(me+"_im.db").isFile())throw new java.io.IOException();
  try(SQLiteDatabase db=SQLiteDatabase.openDatabase(Bridge.context.getDatabasePath(me+"_im.db").getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor q=db.rawQuery(sql,args)){
   int n=q.getColumnCount();while(q.moveToNext()){String[] r=new String[n];for(int i=0;i<n;i++)r[i]=q.getString(i);out.add(r);}}
  return out;
 }

 /** uids of the accounts whose chat databases are on this phone, most recently used first. */
 static List<String> accounts(){
  File dir=Bridge.context.getDatabasePath("x").getParentFile();List<File> dbs=new ArrayList<>();
  String[] names=dir.list();if(names!=null)for(String f:names){String b=f.startsWith("encrypted_")?f.substring(10):f;if(b.endsWith("_im.db")&&b.substring(0,b.length()-6).matches("\\d+"))dbs.add(new File(dir,f));}
  java.util.Collections.sort(dbs,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
  List<String> out=new ArrayList<>();for(File f:dbs){String b=f.getName().startsWith("encrypted_")?f.getName().substring(10):f.getName();b=b.substring(0,b.length()-6);if(!out.contains(b))out.add(b);}
  return out;
 }

 static ChatFiles.Chat loadPlain(String conv,String me,int count)throws Exception{
  File dir=Bridge.context.getDatabasePath("x").getParentFile();
  long myUid=Long.parseLong(me);
  Map<Long,String> names=new HashMap<>();
  File contacts=new File(dir,"db_im_contact-"+me);
  if(contacts.exists())try(SQLiteDatabase c=SQLiteDatabase.openDatabase(contacts.getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor q=c.rawQuery("select UID,UNIQUE_ID,NICK_NAME from IM_USER_BASE_INFO where UID in (?,?)",new String[]{conv.split(":")[2],conv.split(":")[3]})){
   while(q.moveToNext()){String h=q.getString(1);names.put(q.getLong(0),h!=null&&!h.isEmpty()?"@"+h:q.getString(2));}}
  // Newer messages keep their body in content_pb; it is read only when there is no text to avoid loading every blob.
  List<String[]> raw=msgQuery(me,"select sender,created_time,type,content,msg_uuid,msg_server_id,scene,case when length(ifnull(content,''))<12 then hex(content_pb) end from msg where conversation_id=? and ifnull(deleted,0)=0 order by created_time desc, rowid desc limit ?",new String[]{conv,count==0?"-1":Integer.toString(count)});
  Map<String,List<ChatRich.Reaction>> reactions=new HashMap<>();Map<String,String[]> quotes=new HashMap<>();
  try{for(String[] r:msgQuery(me,"select msg_uuid,key,sender,create_time from msg_property_new where conversation_id=? and ifnull(deleted,0)=0 order by create_time",new String[]{conv})){
   String e=ChatRich.emoji(r[1]);if(e==null)continue;List<ChatRich.Reaction> l=reactions.get(r[0]);if(l==null)reactions.put(r[0],l=new ArrayList<>());l.add(new ChatRich.Reaction(e,name(names,r[2],me),number(r[3])*1000));}
  }catch(Exception e){android.util.Log.w("AISkip","Chat export reactions: "+e.getClass().getSimpleName());}
  try{for(String[] r:msgQuery(me,"select uuid,value from message_kv where conversation_id=? and key like 'ref\\_%' escape '\\'",new String[]{conv})){String[] q=ChatRich.quote(r[1]);if(q!=null)quotes.put(r[0],q);}
  }catch(Exception e){android.util.Log.w("AISkip","Chat export quotes: "+e.getClass().getSimpleName());}
  List<ChatArchive.Row> msgs=new ArrayList<>();
  for(String[] r:raw){
   long sender=number(r[0]);int type=(int)number(r[2]);
   if(ChatRich.hidden(type,r[3]))continue;
   ChatRich.Extra x=new ChatRich.Extra();String text;
   try{text=ChatRich.read(type,r[6],r[3],ChatRich.hex(r[7]),x);}catch(RuntimeException e){text=label(type,r[3]);}
   String[] q=quotes.get(r[4]);if(q!=null){x.replyFrom=q[0]==null?null:name(names,q[0],me);x.replyText=q[1];}
   List<ChatRich.Reaction> l=reactions.get(r[4]);if(l!=null)x.reactions.addAll(l);
   msgs.add(new ChatArchive.Row(number(r[1]),name(names,r[0],null),text,sender==myUid,null,x));
  }
  if(msgs.isEmpty())return null;
  java.util.Collections.reverse(msgs);
  String[] parts=conv.split(":");
  String other=parts[2].equals(me)?parts[3]:parts[2];
  String partner=names.get(Long.parseLong(other));
  return new ChatFiles.Chat(partner==null||partner.isEmpty()?other:partner,msgs,false,0,false);
 }

 private static long number(String s){try{return Long.parseLong(s);}catch(RuntimeException e){return 0;}}
 /** "me" stands for the owner of the phone, as in the JSON file. */
 private static String name(Map<Long,String> names,String uid,String me){if(uid.equals(me))return "me";String n=names.get(number(uid));return n==null||n.isEmpty()?uid:n;}

 /** Text for one message: plain text when there is some, otherwise a short label for the kind of message. */
 static String label(int type,String content){
  String text=null;int awe=-1;
  if(content!=null){
   Matcher t=TEXT.matcher(content);if(t.find())text=unescape(t.group(1));
   Matcher w=AWE.matcher(content);if(w.find())try{awe=Integer.parseInt(w.group(1));}catch(Exception ignored){}
  }
  if(text!=null&&!text.trim().isEmpty())return text;
  if(type==7)return "";
  if(awe==800||awe==801||type==8)return I18n.t("[видео]","[video]");
  if(type==2||type==27)return I18n.t("[фото]","[photo]");
  if(type==17||type==1813)return I18n.t("[голосовое]","[voice]");
  if(type==5||type==51)return I18n.t("[стикер]","[sticker]");
  return I18n.t("[вложение]","[attachment]");
 }

 static final Pattern TEXT=Pattern.compile("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""),AWE=Pattern.compile("\"aweType\"\\s*:\\s*(\\d+)");

 static String unescape(String s){
  StringBuilder b=new StringBuilder();
  for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c!='\\'||i+1>=s.length()){b.append(c);continue;}char n=s.charAt(++i);
   switch(n){case 'n':b.append('\n');break;case 't':b.append('\t');break;case 'r':break;
    case 'u':if(i+4<s.length()){try{b.append((char)Integer.parseInt(s.substring(i+1,i+5),16));i+=4;}catch(Exception e){b.append(n);}}break;
    default:b.append(n);}}
  return b.toString();
 }
}

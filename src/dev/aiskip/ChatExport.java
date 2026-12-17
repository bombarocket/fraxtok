package dev.aiskip;

import android.app.Activity;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import top.canyie.pine.Pine;
import top.canyie.pine.callback.MethodHook;

/**
 * Chat export, like Telegram's: the "..." page of a chat gets a row "Экспорт переписки". It reads the messages TikTok
 * keeps on the phone (databases/<uid>_im.db, read-only) and writes an HTML page and a JSON file to Download/FraxTok.
 * Nothing leaves the phone. Only messages already synced to this phone are included.
 */
final class ChatExport {
 private static final String TAG="fraxtok-export";
 static final Pattern CONV=Pattern.compile("\\d+:\\d+:\\d+:\\d+");
 static volatile String lastConv;
 private static boolean installed;
 private ChatExport(){}

 static final class Msg{final long sender,time;final String text;Msg(long s,long t,String x){sender=s;time=t;text=x;}}

 static synchronized void install(ClassLoader loader){
  if(installed)return;
  try{
   // The "..." page (SingleDetailFragment) lives in a split module under an obfuscated package, so the hook goes on
   // the base Fragment.onViewCreated (found from the chat root fragment) and the page is recognised by its simple name.
   Class<?> c0=Class.forName("com.ss.android.ugc.aweme.im.sdk.chat.ui.singleactivity.BaseChatRootFragment",false,loader);
   Method created=null;
   for(Class<?> k=c0;k!=null&&k!=Object.class;k=k.getSuperclass())try{created=k.getDeclaredMethod("onResume");}catch(NoSuchMethodException ignored){}
   if(created==null){android.util.Log.w("AISkip","Chat export: base onViewCreated not found");return;}
   Pine.hook(created,new MethodHook(){@Override public void afterCall(Pine.CallFrame f){
    try{
     Class<?> k=f.thisObject.getClass();String n=k.getName();
     if(k.getSimpleName().equals("SingleDetailFragment")){String c=convOf(f.thisObject);if(c!=null)lastConv=c;android.util.Log.i("AISkip","Export page "+n+" conv="+(c!=null)+" last="+(lastConv!=null));View root=(View)k.getMethod("getView").invoke(f.thisObject);if(root==null)return;root.postDelayed(()->addRow(root),400);}
     else if(n.contains(".chat.")&&n.endsWith("Fragment")){String c=convOf(f.thisObject);if(c!=null){lastConv=c;android.util.Log.i("AISkip","Export chat seen "+k.getSimpleName());}}
    }catch(Throwable t){android.util.Log.w("AISkip","Export hook: "+t.getClass().getSimpleName());}
   }});
   installed=true;android.util.Log.i("AISkip","Chat export installed");
  }catch(Throwable t){android.util.Log.w("AISkip","Chat export unavailable: "+t.getClass().getSimpleName());}
 }

 static String convOf(Object fragment){
  try{Bundle b=(Bundle)fragment.getClass().getMethod("getArguments").invoke(fragment);if(b!=null)
   for(String k:b.keySet()){Object v=b.get(k);if(v==null)continue;Matcher m=CONV.matcher(String.valueOf(v));if(m.find())return m.group();
    if(v instanceof Bundle)for(String k2:((Bundle)v).keySet()){Matcher m2=CONV.matcher(String.valueOf(((Bundle)v).get(k2)));if(m2.find())return m2.group();}}
  }catch(Throwable ignored){}
  return fields(fragment,2);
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

 private static void addRow(View root){
  if(root.findViewWithTag(TAG)!=null)return;
  int id=root.getResources().getIdentifier("title_tv","id",root.getContext().getPackageName());
  List<View> titles=new ArrayList<>();collect(root,id,titles);for(int i=titles.size()-1;i>=0;i--)if(findIcon((ViewGroup)titles.get(i).getParent())==null||inPager(titles.get(i)))titles.remove(i);
  if(titles.size()<2)return;
  View a=titles.get(0),last=titles.get(titles.size()-1);
  // The rows' list: the nearest vertical LinearLayout above the last label that holds several rows.
  ViewGroup box=null;
  for(Object x=last.getParent();x instanceof ViewGroup;x=((ViewGroup)x).getParent()){ViewGroup g=(ViewGroup)x;
   if(!(g instanceof android.widget.LinearLayout)||((android.widget.LinearLayout)g).getOrientation()!=android.widget.LinearLayout.VERTICAL)continue;
   int rows=g.getChildCount();
   if(rows>=4){box=g;break;}}
  if(box==null){StringBuilder dbg=new StringBuilder("Export: rows list not found, last=").append(((TextView)last).getText());for(Object x=last.getParent();x instanceof ViewGroup;x=((ViewGroup)x).getParent()){ViewGroup g=(ViewGroup)x;dbg.append(" / ").append(g.getClass().getName()).append(g instanceof android.widget.LinearLayout?(((android.widget.LinearLayout)g).getOrientation()==1?" V":" H"):"").append(g.getChildCount());}android.util.Log.w("AISkip",dbg.toString());return;}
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
  row.setOnClickListener(v->start(v,nick));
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

 private static ViewGroup common(View a,View b){
  for(Object x=a.getParent();x instanceof ViewGroup;x=((ViewGroup)x).getParent()){
   for(Object y=b.getParent();y instanceof ViewGroup;y=((ViewGroup)y).getParent())if(x==y)return (ViewGroup)x;}
  return null;
 }

 private static void start(View v,String nick){
  Toast.makeText(v.getContext(),I18n.t("Сохраняю переписку…","Saving chat…"),Toast.LENGTH_SHORT).show();
  new Thread(()->{String res;
   try{String conv=findConv(nick);if(conv==null)conv=lastConv;
    if(conv==null)res=I18n.t("Не нашёл этот чат на телефоне. Открой переписку, пролистай её и попробуй снова","Chat not found on this phone. Open it, scroll it and try again");
    else{String saved=export(conv);res=saved==null?I18n.t("В этом чате нет сообщений на телефоне","No messages of this chat on the phone"):I18n.t("Сохранено: ","Saved: ")+saved;}
   }catch(Throwable t){android.util.Log.w("AISkip","Export: "+t);res=I18n.t("Не получилось сохранить: ","Export failed: ")+t.getClass().getSimpleName();}
   final String done=res;Bridge.MAIN.post(()->Toast.makeText(v.getContext(),done,Toast.LENGTH_LONG).show());
  },"fraxtok-export").start();
 }

 /** Finds the one-to-one conversation with the person whose nick or @handle is shown on the page. */
 static String findConv(String nick){
  if(nick==null)return null;
  String n=nick.trim(),h=n.startsWith("@")?n.substring(1):n;
  File dir=Bridge.context.getDatabasePath("x").getParentFile();
  // Every account logged in on this phone has its own pair of databases: try them all.
  for(String me:accounts()){
   long uid=0;File contacts=new File(dir,"db_im_contact-"+me);
   if(contacts.exists())try(SQLiteDatabase c=SQLiteDatabase.openDatabase(contacts.getPath(),null,SQLiteDatabase.OPEN_READONLY);
       Cursor q=c.rawQuery("select UID from IM_USER_BASE_INFO where trim(NICK_NAME)=? collate nocase or UNIQUE_ID=? collate nocase limit 1",new String[]{n,h})){if(q.moveToNext())uid=q.getLong(0);}
   if(uid==0)continue;
   try(SQLiteDatabase db=SQLiteDatabase.openDatabase(new File(dir,me+"_im.db").getPath(),null,SQLiteDatabase.OPEN_READONLY);
       Cursor q=db.rawQuery("select conversation_id from msg where conversation_type=1 and (conversation_id like ? or conversation_id like ?) group by conversation_id order by count(*) desc limit 1",new String[]{"%:"+uid,"%:"+uid+":%"})){
    if(q.moveToNext())return q.getString(0);}
  }
  return null;
 }

 /** uids of the accounts whose chat databases are on this phone, most recently used first. */
 static List<String> accounts(){
  File dir=Bridge.context.getDatabasePath("x").getParentFile();List<File> dbs=new ArrayList<>();
  String[] names=dir.list();if(names!=null)for(String f:names)if(f.endsWith("_im.db")&&f.substring(0,f.length()-6).matches("\\d+"))dbs.add(new File(dir,f));
  java.util.Collections.sort(dbs,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
  List<String> out=new ArrayList<>();for(File f:dbs)out.add(f.getName().substring(0,f.getName().length()-6));
  return out;
 }

 /** Writes HTML and JSON, returns the folder shown to the user. */
 static String export(String conv)throws Exception{
  File dir=Bridge.context.getDatabasePath("x").getParentFile();String me=null;
  // The account whose uid is part of the conversation id ("0:1:A:B") owns this chat.
  for(String a:accounts())if((":"+conv+":").contains(":"+a+":")){me=a;break;}
  if(me==null){List<String> all=accounts();if(all.isEmpty())return null;me=all.get(0);}
  long myUid=Long.parseLong(me);
  Map<Long,String> names=new HashMap<>();
  File contacts=new File(dir,"db_im_contact-"+me);
  if(contacts.exists())try(SQLiteDatabase c=SQLiteDatabase.openDatabase(contacts.getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor q=c.rawQuery("select UID,UNIQUE_ID,NICK_NAME from IM_USER_BASE_INFO",null)){
   while(q.moveToNext()){String h=q.getString(1);names.put(q.getLong(0),h!=null&&!h.isEmpty()?"@"+h:q.getString(2));}}
  List<Msg> msgs=new ArrayList<>();
  try(SQLiteDatabase db=SQLiteDatabase.openDatabase(new File(dir,me+"_im.db").getPath(),null,SQLiteDatabase.OPEN_READONLY);
      Cursor q=db.rawQuery("select sender,created_time,type,content from msg where conversation_id=? and deleted=0 order by created_time",new String[]{conv})){
   while(q.moveToNext())msgs.add(new Msg(q.getLong(0),q.getLong(1),label(q.getInt(2),q.getString(3))));
  }
  if(msgs.isEmpty())return null;
  long other=0;for(String s:conv.split(":"))try{long u=Long.parseLong(s);if(u>1000&&u!=myUid)other=u;}catch(Exception ignored){}
  String partner=names.containsKey(other)?names.get(other):String.valueOf(other);
  String me2=names.containsKey(myUid)?names.get(myUid):I18n.t("Я","Me");
  String base="chat_"+partner.replaceAll("[^A-Za-z0-9_.@-]","_")+"_"+new SimpleDateFormat("yyyyMMdd_HHmm",Locale.US).format(new Date());
  write(base+".html",html(partner,myUid,me2,names,msgs).getBytes("UTF-8"),"text/html");
  write(base+".json",json(partner,myUid,names,msgs).getBytes("UTF-8"),"application/json");
  return "Download/FraxTok/"+base+".html ("+msgs.size()+")";
 }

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
  if(type==17)return I18n.t("[голосовое]","[voice]");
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

 static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}

 static String html(String partner,long me,String myName,Map<Long,String> names,List<Msg> msgs){
  StringBuilder s=new StringBuilder("<!DOCTYPE html><html lang=\"ru\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>")
   .append(esc(partner)).append("</title><style>body{margin:0;background:#f2f2f2;font:15px/1.4 system-ui,sans-serif;color:#161823}header{position:sticky;top:0;background:#fff;padding:14px 16px;border-bottom:1px solid #e3e3e4;font-weight:600}main{max-width:720px;margin:0 auto;padding:12px}.d{text-align:center;color:#8a8b91;font-size:12px;margin:16px 0 8px}.m{max-width:75%;margin:4px 0;padding:8px 12px;border-radius:16px;background:#fff;white-space:pre-wrap;word-wrap:break-word}.me{margin-left:auto;background:#fe2c55;color:#fff}.t{display:block;font-size:11px;opacity:.6;margin-top:2px;text-align:right}</style></head><body><header>")
   .append(esc(partner)).append(" · ").append(msgs.size()).append("</header><main>");
  SimpleDateFormat day=new SimpleDateFormat("d MMMM yyyy",new Locale("ru")),time=new SimpleDateFormat("HH:mm",Locale.US);String prev="";
  for(Msg m:msgs){String d=day.format(new Date(m.time));if(!d.equals(prev)){s.append("<div class=\"d\">").append(d).append("</div>");prev=d;}
   s.append("<div class=\"m").append(m.sender==me?" me":"").append("\">").append(esc(m.text)).append("<span class=\"t\">").append(time.format(new Date(m.time))).append("</span></div>");}
  return s.append("</main></body></html>").toString();
 }

 static String json(String partner,long me,Map<Long,String> names,List<Msg> msgs){
  try{JSONObject o=new JSONObject();o.put("chat",partner);JSONArray a=new JSONArray();
   for(Msg m:msgs){JSONObject x=new JSONObject();x.put("from",m.sender==me?"me":(names.containsKey(m.sender)?names.get(m.sender):String.valueOf(m.sender)));x.put("time",m.time);x.put("text",m.text);a.put(x);}
   o.put("messages",a);return o.toString(1);}catch(Exception e){return "{}";}
 }

 private static void write(String name,byte[] data,String mime)throws Exception{
  if(Build.VERSION.SDK_INT>=29){
   ContentValues v=new ContentValues();v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,mime);
   v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,"Download/FraxTok");
   android.net.Uri u=Bridge.context.getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
   try(OutputStream o=Bridge.context.getContentResolver().openOutputStream(u)){o.write(data);}
  }else{File d=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),"FraxTok");d.mkdirs();try(FileOutputStream o=new FileOutputStream(new File(d,name))){o.write(data);}}
 }
}

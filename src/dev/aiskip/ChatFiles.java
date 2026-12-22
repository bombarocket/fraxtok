package dev.aiskip;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.JsonWriter;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import static dev.aiskip.ChatArchive.Row;

/** One explicit selection, one pair of local files. No archive paths or message text in filenames. */
final class ChatFiles {
 private ChatFiles(){}
 static final String FOLDER="Download/FraxTok";
 static final java.util.regex.Pattern VIDEO=java.util.regex.Pattern.compile(
  "(?i)https://(?:(?:www\\.|m\\.)?tiktok\\.com/(?:@[\\w.]+/video/\\d+|t/[A-Za-z0-9_-]+)|(?:vm|vt)\\.tiktok\\.com/[A-Za-z0-9_-]+)/?(?=$|[?&#\\s<>\"'.,!)])");
 static String linkedText(String text){
  java.util.regex.Matcher m=VIDEO.matcher(text);
  StringBuilder out=new StringBuilder();int start=0;
  while(m.find()){
   out.append(esc(text.substring(start,m.start())));
   out.append("<a rel=\"noreferrer noopener\" target=\"_blank\" href=\"").append(esc(m.group()))
     .append("\">▶ ").append(I18n.t("Открыть видео в TikTok","Open video in TikTok")).append("</a>");
   start=m.end();
  }
  return out.append(esc(text.substring(start))).toString();
 }
 static final class Chat {
  final String name;
  final List<Row> rows;
  final boolean archive;
  final int invalid;
  final boolean txt;
  final String screenEnd;
  Chat(String name,List<Row> rows,boolean archive,int invalid,boolean txt){
   this(name,rows,archive,invalid,txt,null);
  }
  Chat(String name,List<Row> rows,boolean archive,int invalid,boolean txt,String screenEnd){
   this.name=name;this.rows=rows;this.archive=archive;this.invalid=invalid;this.txt=txt;this.screenEnd=screenEnd;
  }
  String screenNote(){
   if("gap".equals(screenEnd))return I18n.t("Частичный экспорт. Не удалось сопоставить сообщения после прокрутки.","Partial export. Couldn't match messages after scrolling.");
   if("stalled".equals(screenEnd))return I18n.t("Частичный экспорт. Список перестал двигаться.","Partial export. The list stopped moving.");
   if("loading".equals(screenEnd))return I18n.t("Частичный экспорт. Истекло время ожидания загрузки.","Partial export. Loading timed out.");
   if("limit".equals(screenEnd))return I18n.t("Частичный экспорт. Достигнут предел времени или объёма.","Partial export. Time or size limit reached.");
   if("requested".equals(screenEnd))return I18n.t("Сохранено выбранное число распознанных сообщений.","Saved the requested number of readable messages.");
   return "edge".equals(screenEnd)?I18n.t("Текст с экрана. Более ранние строки не загрузились. Полнота не подтверждена.",
    "On-screen text. No older rows loaded. Completeness unverified."):
    I18n.t("Частичный экспорт с экрана. Прокрутка прервалась.","Partial screen export. Scrolling was interrupted.");
  }
 }

 static String save(Context context,Chat chat)throws IOException{
  if(chat.rows.isEmpty())throw new IOException();
  String who=chat.name.replaceAll("[^\\p{L}0-9_.@-]","_");
  if(who.length()>48)who=who.substring(0,48);
  String base="chat_"+who+"_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());
  Target html=new Target(context),json=new Target(context);
  boolean done=false;
  try{
   try(Writer out=html.open(base+".html","text/html")){writeHtml(out,chat);}
   try(Writer out=json.open(base+".json","application/json")){writeJson(out,chat);}
   html.publish();json.publish();done=true;
   return FOLDER+"/"+base+".html\n"+FOLDER+"/"+base+".json";
  }finally{
   if(!done){html.discard();json.discard();}
  }
 }

 private static final class Target {
  final ContentResolver resolver;
  Uri uri;
  File file;
  Target(Context c){resolver=c.getContentResolver();}
  Writer open(String name,String mime)throws IOException{
   OutputStream out;
   if(Build.VERSION.SDK_INT>=29){
    ContentValues values=new ContentValues();
    values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
    values.put(MediaStore.MediaColumns.MIME_TYPE,mime);
    values.put(MediaStore.MediaColumns.RELATIVE_PATH,FOLDER);
    values.put(MediaStore.MediaColumns.IS_PENDING,1);
    uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
    if(uri==null)throw new IOException();
    out=resolver.openOutputStream(uri);
    if(out==null)throw new IOException();
   }else{
    File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"FraxTok");
    if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
    File fresh=new File(dir,name);
    if(!fresh.createNewFile())throw new IOException();
    file=fresh;out=new FileOutputStream(file);
   }
   return new BufferedWriter(new OutputStreamWriter(out,StandardCharsets.UTF_8),32768);
  }
  void publish()throws IOException{
   if(uri==null)return;
   ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.IS_PENDING,0);
   if(resolver.update(uri,values,null,null)!=1)throw new IOException();
  }
  void discard(){
   try{if(uri!=null)resolver.delete(uri,null,null);if(file!=null)file.delete();}catch(RuntimeException ignored){}
  }
 }

 static void writeJson(Writer out,Chat chat)throws IOException{
  JsonWriter j=new JsonWriter(out);j.setIndent(" ");
  j.beginObject().name("chat").value(chat.name);
  if(chat.archive)j.name("source").value("tiktok_archive").name("skipped").value(chat.invalid);
  if(chat.screenEnd!=null)j.name("source").value("visible_chat").name("complete").nullValue()
    .name("stop_reason").value(chat.screenEnd).name("unreadable_rows").value(chat.invalid);
  j.name("messages").beginArray();
  for(Row row:chat.rows){
   j.beginObject();
   if(chat.screenEnd!=null)j.name("from").nullValue().name("time").nullValue().name("side").value(row.from);
   else j.name("from").value(row.mine?"me":row.from).name("time").value(row.time);
   if(row.displayDate!=null)j.name("display_date").value(row.displayDate);
   j.name("text").value(row.text).endObject();
  }
  j.endArray().endObject();j.flush();
 }

 static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
 static void writeHtml(Writer out,Chat chat)throws IOException{
  boolean ru=I18n.ru();
  String name=esc(chat.name);
  out.write("<!doctype html><html lang=\""+(ru?"ru":"en")+"\"><head><meta charset=\"utf-8\">"+
   "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'\">"+
   "<title>"+name+"</title><style>"+
   "*{box-sizing:border-box}body{margin:0;background:#f0f2f6;color:#171921;font:15px/1.46 system-ui,sans-serif}"+
   "header{position:sticky;top:0;background:#fff;border-bottom:1px solid #d8dce6;text-align:center;padding:14px;overflow-wrap:anywhere;z-index:1}"+
   "header b{display:block;font-size:17px}small,time{font-size:12px;opacity:.74}main{max-width:760px;margin:auto;padding:10px 14px 48px}"+
   ".day{text-align:center;color:#646a77;font-size:13px;margin:18px 0 10px}article{background:white;border-radius:16px 16px 16px 4px;"+
   "width:fit-content;max-width:85%;padding:9px 13px 6px;margin:6px 0;overflow-wrap:anywhere;white-space:pre-wrap}"+
   "article b{display:block;font-size:12px;color:#007576;margin-bottom:3px}.mine{margin-left:auto;background:#bcefe8;border-radius:16px 16px 4px 16px}"+
   "time{display:block;text-align:right;margin-top:2px}@media(prefers-color-scheme:dark){body{background:#101218;color:#f1f3f5}"+
   "header,article{background:#20242d}header{border-color:#31333c}.mine{background:#174844}article b{color:#80dfd5}.day{color:#b1b8c3}}"+
   ".center{margin:6px auto;color:#717b8c;background:transparent;font-size:13px;text-align:center}"+
   "article a{display:inline-block;color:inherit;font-weight:600;text-decoration:underline;padding:5px 0}"+
   "</style></head><body><header><b>"+name+"</b><small>"+(chat.screenEnd!=null?esc(chat.screenNote())+"<br>":"")+(ru?"Сообщений — ":"Messages · ")+chat.rows.size()+
   (chat.archive?(ru?" · Архив TikTok":" · TikTok archive"):"")+
   (chat.invalid>0?(chat.screenEnd!=null?(ru?" · Не распознано — ":" · Unreadable items skipped · "):(ru?" · Пропущено — ":" · Skipped · "))+chat.invalid:"")+"</small></header><main>");
  SimpleDateFormat day=new SimpleDateFormat("d MMMM yyyy",ru?new Locale("ru"):Locale.US);
  SimpleDateFormat time=new SimpleDateFormat("HH:mm",Locale.US);
  String previous="";
  for(Row row:chat.rows){
   if(chat.screenEnd!=null){
    if(row.displayDate!=null)out.write("<div class=\"day\">"+esc(row.displayDate)+"</div>");
    String style="right".equals(row.from)?"mine":"left".equals(row.from)?"":"center";
    out.write("<article class=\""+style+"\" dir=\"auto\">"+linkedText(row.text)+"</article>");
    continue;
   }
   Date date=new Date(row.time);
   String d=day.format(date);
   if(!d.equals(previous)){out.write("<div class=\"day\">"+d+"</div>");previous=d;}
   boolean right=row.mine||chat.archive&&otherAuthor(chat.name,row.from);
   out.write(right?"<article class=\"mine\">":"<article>");
   if(chat.archive)out.write("<b dir=\"auto\">"+esc(row.from)+"</b>");
   out.write(esc(row.text));out.write("<time>"+time.format(date)+"</time></article>");
  }
  out.write("</main></body></html>");
 }
 private static boolean otherAuthor(String partner,String author){
  String p=partner.startsWith("@")?partner.substring(1):partner;
  String a=author.startsWith("@")?author.substring(1):author;
  return !p.equalsIgnoreCase(a);
 }
}

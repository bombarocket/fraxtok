package dev.aiskip;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Reads a user-selected TikTok export twice. The first pass retains only named chat headers.
 * No ZIP paths are resolved on disk, and no other chat is kept when reading the selection. */
final class ChatArchive {
 private ChatArchive(){}
 static final class Limit extends IOException {}
 static final class Unsupported extends IOException {}
 static final class Changed extends IOException {}
 static final class Choice {
  final int index;
  final String name,source;
  Choice(int i,String n,String s){index=i;name=n;source=s;}
  public String toString(){return name;}
 }
 static final class Row {
  final long time;
  final String from,text;
  final boolean mine;
  final String displayDate;
  final ChatRich.Extra extra;
  Row(long t,String f,String x,boolean m){this(t,f,x,m,null,null);}
  Row(long t,String f,String x,boolean m,String d){this(t,f,x,m,d,null);}
  Row(long t,String f,String x,boolean m,String d,ChatRich.Extra e){time=t;from=f;text=x;mine=m;displayDate=d;extra=e;}
 }
 static final class Result {
  final List<Choice> chats=new ArrayList<>();
  final List<Row> rows=new ArrayList<>();
  int invalid;
  boolean textFormat;
 }

 static List<Choice> list(InputStream in)throws IOException{return parse(in,null).chats;}
 static Result read(InputStream in,Choice which)throws IOException{
  if(which==null)throw new IllegalArgumentException();
  Result r=parse(in,which);
  if(which.index>=r.chats.size())throw new Changed();
  Collections.sort(r.rows,(a,b)->Long.compare(a.time,b.time));
  return r;
 }

 private static final int MIB=1024*1024;
 private static final class Bounded extends FilterInputStream {
  long remaining=256L*MIB;
  Bounded(InputStream in){super(in);}
  private void used(int n)throws IOException{
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   if(n>0&&(remaining-=n)<0)throw new Limit();
  }
  @Override public int read()throws IOException{int b=in.read();used(b<0?0:1);return b;}
  @Override public int read(byte[] b,int off,int n)throws IOException{
   int got=in.read(b,off,(int)Math.min(n,remaining+1));used(got);return got;
  }
 }
 private static Result parse(InputStream raw,Choice which)throws IOException{
  Parser p=new Parser(which);
  BufferedInputStream in=new BufferedInputStream(new Bounded(raw),32768);
  in.mark(4);int a=in.read(),b=in.read();in.reset();
  if(a=='P'&&b=='K'){
   try(ZipInputStream zip=new ZipInputStream(in)){
    Bounded unpacked=new Bounded(zip);
    byte[] discard=new byte[16384];
    int count=0;
    for(ZipEntry e;(e=zip.getNextEntry())!=null;){
     if(++count>2048)throw new Limit();
     String path=e.getName().replace('\\','/');
     String file=path.substring(path.lastIndexOf('/')+1).toLowerCase(Locale.US);
     if(!e.isDirectory()&&!file.startsWith(".")&&!path.startsWith("__MACOSX/")){
      if(file.endsWith(".json")||file.endsWith(".txt")&&dmKey(key(file.substring(0,file.length()-4))))
       p.document(unpacked,path,file.endsWith(".json"));
     }
     // Bound skipped entries too. ZipInputStream.closeEntry alone can inflate an arbitrary amount.
     while(unpacked.read(discard)!=-1){}
     zip.closeEntry();
    }
   }
  }else p.document(in,"",false);
  return p.result;
 }

 private static String key(String s){return s.toLowerCase(Locale.ROOT).replace(" ","").replace("_","").replace("-","");}
 private static boolean dmKey(String k){
  return k.equals("directmessage")||k.equals("directmessages")||k.equals("chathistory")||
   k.equals("личныесообщения")||k.equals("историячатов")||k.equals("историяпереписки");
 }
 private static final Pattern HEADER=Pattern.compile("^(?:>>>\\s*)?(?:Chat History with|Chat with|История чата с|История переписки с|Чат с)\\s+(.+?)\\s*:*\\s*$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 private static final Pattern LINE=Pattern.compile("^(\\d{4}-\\d\\d-\\d\\d[ T]\\d\\d:\\d\\d:\\d\\d(?: UTC|Z)?)\\s+([^:\\r\\n]{1,160}): ?(.*)$");
 private static final Pattern DATE=Pattern.compile("^(\\d{4}-\\d\\d-\\d\\d)[ T](\\d\\d:\\d\\d:\\d\\d)(?:\\.(\\d{1,9}))?(?: ?(Z|UTC|[+-]\\d\\d:?\\d\\d))?$");
 private static final class Parser {
  final Result result=new Result();
  final Choice wanted;
  final SimpleDateFormat clock=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSSZ",Locale.US);
  String source;
  int chars;
  Parser(Choice wanted){this.wanted=wanted;clock.setLenient(false);clock.setTimeZone(TimeZone.getTimeZone("UTC"));}

  boolean select(String name)throws IOException{
   name=name.trim();
   if(name.isEmpty())return false;
   if(name.length()>256||result.chats.size()>=20000)throw new Limit();
   int index=result.chats.size();
   result.chats.add(new Choice(index,name,source));
   if(wanted==null||index!=wanted.index)return false;
   if(!source.equals(wanted.source)||!name.equals(wanted.name))throw new Changed();
   return true;
  }

  void document(InputStream bytes,String path,boolean expectJson)throws IOException{
   source=path;
   BufferedReader r=new BufferedReader(new InputStreamReader(bytes,StandardCharsets.UTF_8.newDecoder()),16384);
   int c;
   do{r.mark(2);c=r.read();}while(c==0xfeff||c>=0&&Character.isWhitespace(c));
   if(c<0)return;
   r.reset();
   if(c=='{'){
    JsonReader j=new JsonReader(r);
    object(j,0,false);
    if(j.peek()!=JsonToken.END_DOCUMENT)throw new Unsupported();
   }else if(!expectJson)text(r);
  }

  void object(JsonReader j,int depth,boolean inHistory)throws IOException{
   if(depth>10)throw new Limit();
   j.beginObject();
   while(j.hasNext()){
    String raw=j.nextName().trim();
    String k=key(raw);
    if(j.peek()==JsonToken.BEGIN_OBJECT&&(dmKey(k)||k.equals("youractivity")||k.equals("activity")||k.equals("вашидействия"))){
     object(j,depth+1,inHistory||dmKey(k));
    }else if(j.peek()==JsonToken.BEGIN_ARRAY){
     Matcher m=HEADER.matcher(raw);
     String name=m.matches()?m.group(1):inHistory&&raw.matches("@?[\\p{L}0-9_.]{1,64}")?raw:null;
     if(name!=null&&select(name)){
      j.beginArray();
      while(j.hasNext()){
       if(j.peek()!=JsonToken.BEGIN_OBJECT){result.invalid++;j.skipValue();continue;}
       String date=null,from=null,body=null,link=null;
       j.beginObject();
       while(j.hasNext()){
        String field=key(j.nextName());
        if(j.peek()!=JsonToken.STRING){j.skipValue();continue;}
        switch(field){
         case "date":case "дата":date=j.nextString();break;
         case "from":case "от":case "отправитель":from=j.nextString();break;
         case "content":case "содержание":case "содержимое":body=j.nextString();break;
         case "link":case "ссылка":link=j.nextString();break;
         default:j.skipValue();
        }
       }
       j.endObject();
       if(link!=null&&!link.trim().isEmpty()&&(body==null||!body.contains(link)))body=body==null||body.isEmpty()?link:body+"\n"+link;
       add(date,from,body);
      }
      j.endArray();
     }else j.skipValue();
    }else j.skipValue();
   }
   j.endObject();
  }

  // A TXT record starts with "YYYY-MM-DD HH:mm:ss UTC username: " or a Date/From/Content block.
  void text(BufferedReader r)throws IOException{
   boolean selected=false;
   String date=null,from=null,line;
   StringBuilder body=null;
   while((line=r.readLine())!=null){
    if(line.length()>MIB)throw new Limit();
    Matcher h=HEADER.matcher(line.trim());
    if(h.matches()){
     if(date!=null)add(date,from,finish(body));
     date=from=null;body=null;
     selected=select(h.group(1));
     if(selected)result.textFormat=true;
     continue;
    }
    if(!selected)continue;
    Matcher m=LINE.matcher(line);
    if(m.matches()||line.startsWith("Date: ")&&DATE.matcher(line.substring(6).trim()).matches()){
     if(date!=null)add(date,from,finish(body));
     if(line.startsWith("Date: ")){date=line.substring(6).trim();from=null;body=null;}
     else{date=m.group(1);from=m.group(2);body=new StringBuilder(m.group(3));}
    }else if(date!=null&&body==null&&line.startsWith("From:"))from=line.substring(5).trim();
    else if(date!=null&&body==null&&line.startsWith("Content:"))body=new StringBuilder(line.substring(8).replaceFirst("^ ",""));
    else if(body!=null){if(body.length()+line.length()>MIB)throw new Limit();body.append('\n').append(line);}
    else if(!line.trim().isEmpty())result.invalid++;
   }
   if(date!=null)add(date,from,finish(body));
  }
  String finish(StringBuilder body){
   if(body==null)return null;
   int n=body.length();while(n>0&&body.charAt(n-1)=='\n')n--;
   return body.substring(0,n);
  }
  void add(String stamp,String sender,String text)throws IOException{
   if(sender==null||sender.trim().isEmpty()||stamp==null||text==null){result.invalid++;return;}
   if(sender.length()>256||stamp.length()>64||text.length()>MIB||result.rows.size()>=150000||(chars+=text.length()+sender.length())>12*MIB)throw new Limit();
   Matcher m=DATE.matcher(stamp.trim());
   if(!m.matches()){result.invalid++;return;}
   String zone=m.group(4);
   if(zone==null||zone.equals("UTC")||zone.equals("Z"))zone="+0000";
   String ms=m.group(3)==null?"000":(m.group(3)+"000").substring(0,3);
   String date=m.group(1)+" "+m.group(2)+"."+ms+zone.replace(":","");
   ParsePosition pos=new ParsePosition(0);
   Date when=clock.parse(date,pos);
   if(when==null||pos.getIndex()!=date.length()){result.invalid++;return;}
   // Keep the actual author. The archive may belong to a different account than the active profile.
   result.rows.add(new Row(when.getTime(),sender.trim(),text,false));
  }
 }
}

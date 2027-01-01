package dev.aiskip;

import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static dev.aiskip.I18n.t;

/** What a chat message holds besides its text: kind, shared post, sticker picture, quoted message, reactions.
 * Everything comes from TikTok's local database. Only sticker pictures are loaded from TikTok's own servers. */
final class ChatRich {
 private ChatRich(){}
 static final class Reaction {
  final String emoji,from;final long time;
  Reaction(String e,String f,long t){emoji=e;from=f;time=t;}
 }
 static final class Extra {
  String kind="text",author,caption,link,imageKey,imageUrl,replyFrom,replyText;
  final List<Reaction> reactions=new ArrayList<>();
 }

 /** TikTok stores its own reaction pictures by name. Same pairs as in TikTok 47.9.3. */
 private static final Map<String,String> NAMES=new HashMap<>();
 static{
  String all="smiley01_heartwarm 🥰 heart01_red_heart ❤️ smiley01_tears_of_joy 😂 gesture01_pray 🙏 smiley01_starstruck 🤩 smiley01_lol 😁 "+
   "smiley01_heart_eyes 😍 smiley01_innocent 😳 smiley01_embarrassed 😅 thing01_party_popper 🎉 gesture01_like 👍 gesture01_applause 👏 "+
   "flower01_rose 🌹 smiley01_laugh_approved 🤣 smiley01_crying 😭 heart01_twin_hearts 💕 thing01_fire 🔥 gesture01_hands_open 🤲 "+
   "thing01_red_lips 💋 gesture01_power 💪 smiley01_kiss_drop 😘 gesture01_ok 👌 heart01_broken_heart 💔 heart01_starry_hearts 💖 "+
   "smiley01_teary_eyed 🥺 gesture01_victory ✌️ heart01_exclaim_heart ❣️ heart01_pink_heart 💗 thing01_perfect_score 💯 smiley01_snicker 😏 "+
   "heart01_bow_heart 💝 flower01_wilted_rose 🥀 smiley01_cool 😎 thing01_crown 👑 smiley01_happy 🤗 animal01_monkey_angry 😡 "+
   "smiley01_thinking 🤔 smiley01_astonished 😱 animal01_see_no_monkey 🙈 smiley01_naughty 🤪 smiley01_smile 😬 text01_1 1️⃣";
  String[] p=all.split(" ");for(int i=0;i+1<p.length;i+=2)NAMES.put(p[i],p[i+1]);
 }
 /** Emoji of a message property, or null when the property is not a reaction. */
 static String emoji(String key){
  if(key==null)return null;
  if(key.startsWith("oe:")&&key.length()>3){String e=NAMES.get(key.substring(3));return e!=null?e:"["+key.substring(3).replaceFirst("^[a-z]+\\d+_","").replace('_',' ')+"]";}
  if(key.equals("e:love"))return "❤️";
  if(key.startsWith("e:")&&key.length()>2)return key.substring(2);
  if(key.startsWith("3:")&&key.length()>2)return t("[стикер]","[sticker]");
  return null;
 }

 /** Top-level string or number of a JSON object, without a parser: message content is often cut or not strict JSON. */
 static String field(String json,String name){
  if(json==null)return null;
  String q="\""+name+"\"";int i=-1;
  while((i=json.indexOf(q,i+1))>=0){
   int p=i+q.length();while(p<json.length()&&Character.isWhitespace(json.charAt(p)))p++;
   if(p>=json.length()||json.charAt(p)!=':')continue;
   p++;while(p<json.length()&&Character.isWhitespace(json.charAt(p)))p++;
   if(p>=json.length())return null;
   int start=p;
   if(json.charAt(p)=='"'){
    for(p++;p<json.length();p++){char c=json.charAt(p);if(c=='\\')p++;else if(c=='"')return ChatExport.unescape(json.substring(start+1,p));}
    return null;
   }
   while(p<json.length()&&",}] \n".indexOf(json.charAt(p))<0)p++;
   String v=json.substring(start,p);return v.startsWith("{")||v.startsWith("[")||v.equals("null")?null:v;
  }
  return null;
 }

 /** First value at a path of protobuf field numbers, or null. Only length-delimited fields are followed. */
 static byte[] at(byte[] b,int...path){
  for(int want:path){b=b==null?null:first(b,want);}
  return b;
 }
 private static byte[] first(byte[] b,int want){
  int[] i={0};
  while(i[0]<b.length){
   long tag=varint(b,i);if(tag<=0)return null;
   int wire=(int)(tag&7);long field=tag>>>3;
   if(wire==0){if(varint(b,i)==-1&&i[0]>=b.length)return null;}
   else if(wire==1)i[0]+=8;else if(wire==5)i[0]+=4;
   else if(wire==2){long n=varint(b,i);if(n<0||n>b.length-i[0])return null;if(field==want||want==0)return Arrays.copyOfRange(b,i[0],i[0]+(int)n);i[0]+=(int)n;}
   else return null;
  }
  return null;
 }
 private static long varint(byte[] b,int[] i){long n=0;for(int s=0;s<64;s+=7){if(i[0]>=b.length)return -1;int x=b[i[0]++];n|=(long)(x&127)<<s;if(x>=0)return n;}return -1;}
 private static String text(byte[] b,int...path){byte[] v=at(b,path);if(v==null||v.length==0)return null;String s=new String(v,StandardCharsets.UTF_8).trim();return s.isEmpty()?null:s;}
 static byte[] hex(String s){
  if(s==null||s.isEmpty()||s.length()%2!=0)return null;
  byte[] b=new byte[s.length()/2];
  for(int i=0;i<b.length;i++){int h=Character.digit(s.charAt(i*2),16),l=Character.digit(s.charAt(i*2+1),16);if(h<0||l<0)return null;b[i]=(byte)(h<<4|l);}
  return b;
 }
 static boolean digits(String s){return s!=null&&s.matches("\\d{6,24}");}
 private static String post(String id){return digits(id)?"https://www.tiktok.com/@tiktok/video/"+id:null;}

 /** Service rows TikTok never shows. */
 static boolean hidden(int type,String content){return type>=50000||type==15&&"placeholder".equals(content);}

 /** Fills the extra and returns the visible text. content is JSON, pb is the newer template format. */
 static String read(int type,String scene,String content,byte[] pb,Extra x){
  String s=scene==null?"":scene;
  byte[] card=pb==null?null:at(pb,0);
  if(type==7||field(content,"text")!=null){
   String video=field(content,"reference_video_id");
   if(digits(video)&&!video.matches("0+")){
    x.link=post(video);x.kind="reply_to_post";
    x.replyText="true".equals(field(content,"reference_video_is_story"))?t("История","Story"):t("Видео","Video");
   }
   return ChatExport.label(type,content);
  }
  if(type==1805||s.equals("sticker")||type==5||type==51||type==10002){
   x.kind="sticker";x.imageKey=text(card,1,1);x.imageUrl=text(card,1,2);
   return t("[стикер]","[sticker]");
  }
  if(type==1809||s.startsWith("share_video")){
   boolean photo=s.contains("photo"),story=s.contains("story");
   x.kind=story?"story":photo?"photo_post":"video";
   String id=text(card,1,1);if(!digits(id))id=field(content,"itemId");
   x.link=post(id);x.author=text(card,5,2,1);x.caption=text(card,5,3,1);
   if(x.caption==null)x.caption=field(content,"content_title");
   return story?t("[история]","[story]"):photo?t("[фото из TikTok]","[TikTok photos]"):t("[видео]","[video]");
  }
  if(type==25){
   x.kind="profile";x.author=field(content,"name");String h=field(content,"desc");
   if(h!=null&&h.matches("[\\w.]{1,64}")){x.caption="@"+h;x.link="https://www.tiktok.com/@"+h;}
   return t("[профиль]","[profile]");
  }
  if(type==1){x.kind="system";String tip=field(content,"tips");return tip!=null&&!tip.contains("{")&&!tip.trim().isEmpty()?tip:t("[уведомление TikTok]","[TikTok notice]");}
  String item=field(content,"itemId");if(digits(item))x.link=post(item);
  x.caption=field(content,"content_title");
  String shown=card==null?null:text(card,2,3,1);
  String old=ChatExport.label(type,content);
  x.kind=type==17||type==1813||type==3||type==10006||s.contains("voice")?"voice":type==2||type==27||type==10003?"photo":type==8||type==4||type==10004?"video":"other";
  if(x.kind.equals("voice"))return t("[голосовое]","[voice]");
  return shown!=null&&shown.length()<=120?shown:old;
 }

 /** Quoted message of a reply: {sender uid, text}. The quote is JSON inside JSON inside JSON. */
 static String[] quote(String value){
  String hint=field(value,"hint");
  String sender=field(value,"sender");if(sender==null)sender=field(hint,"refmsg_uid");
  String type=field(hint,"refmsg_type"),body=field(hint,"refmsg_content");
  int n=7;try{n=Integer.parseInt(type);}catch(RuntimeException ignored){}
  String text=body==null?null:n==1805?t("[стикер]","[sticker]"):n==1809?t("[видео]","[video]"):ChatExport.label(n,body);
  return sender==null&&text==null?null:new String[]{sender,text==null||text.isEmpty()?t("[сообщение]","[message]"):text};
 }

 static final int MAX_IMAGE=600*1024,MAX_TOTAL=12*1024*1024,MAX_COUNT=150;
 static boolean host(String url){try{URL u=new URL(url);String h=u.getHost();return "https".equals(u.getProtocol())&&(h.endsWith(".ibyteimg.com")||h.endsWith(".tiktokcdn.com")||h.endsWith(".byteimg.com")||h.endsWith(".tiktokcdn-us.com")||h.endsWith(".tiktokcdn-eu.com"));}catch(Exception e){return false;}}
 static String mime(byte[] b){
  if(b==null||b.length<12)return null;
  if(b[0]=='R'&&b[1]=='I'&&b[2]=='F'&&b[8]=='W'&&b[9]=='E')return "image/webp";
  if((b[0]&255)==0x89&&b[1]=='P')return "image/png";
  if(b[0]=='G'&&b[1]=='I'&&b[2]=='F')return "image/gif";
  return (b[0]&255)==0xff&&(b[1]&255)==0xd8?"image/jpeg":null;
 }
 /** Sticker pictures by key. Newest first, each one once; old links expire on TikTok's side and are left as a label. */
 static Map<String,byte[]> images(List<ChatArchive.Row> rows,long budgetMs){
  LinkedHashMap<String,String> want=new LinkedHashMap<>();
  for(int i=rows.size()-1;i>=0&&want.size()<MAX_COUNT;i--){Extra x=rows.get(i).extra;if(x!=null&&x.imageKey!=null&&x.imageUrl!=null&&host(x.imageUrl)&&!want.containsKey(x.imageKey))want.put(x.imageKey,x.imageUrl);}
  Map<String,byte[]> out=new LinkedHashMap<>();if(want.isEmpty())return out;
  ExecutorService pool=Executors.newFixedThreadPool(4);Map<String,Future<byte[]>> jobs=new LinkedHashMap<>();
  for(Map.Entry<String,String> e:want.entrySet())jobs.put(e.getKey(),pool.submit(()->load(e.getValue())));
  long end=System.nanoTime()+budgetMs*1000000L;int total=0;
  for(Map.Entry<String,Future<byte[]>> e:jobs.entrySet())try{
   byte[] b=e.getValue().get(Math.max(1,end-System.nanoTime()),TimeUnit.NANOSECONDS);
   if(mime(b)!=null&&total+b.length<=MAX_TOTAL){total+=b.length;out.put(e.getKey(),b);}
  }catch(InterruptedException stop){Thread.currentThread().interrupt();break;}catch(Exception ignored){}
  pool.shutdownNow();return out;
 }
 private static byte[] load(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  try{
   c.setConnectTimeout(5000);c.setReadTimeout(7000);c.setInstanceFollowRedirects(false);
   if(c.getResponseCode()!=200)return null;
   java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[16384];
   try(java.io.InputStream in=c.getInputStream()){for(int n;(n=in.read(b))>0;){out.write(b,0,n);if(out.size()>MAX_IMAGE||Thread.currentThread().isInterrupted())return null;}}
   return out.toByteArray();
  }finally{c.disconnect();}
 }

 /** Numbers for the top of the page. */
 static final class Totals {
  final Map<String,Integer> people=new LinkedHashMap<>(),kinds=new LinkedHashMap<>(),emoji=new HashMap<>();
  int replies,reactions;
  List<Map.Entry<String,Integer>> top(int n){
   List<Map.Entry<String,Integer>> l=new ArrayList<>(emoji.entrySet());
   Collections.sort(l,(a,b)->b.getValue()!=a.getValue().intValue()?b.getValue()-a.getValue():a.getKey().compareTo(b.getKey()));
   return l.subList(0,Math.min(n,l.size()));
  }
 }
 static void plus(Map<String,Integer> m,String k){Integer n=m.get(k);m.put(k,n==null?1:n+1);}
 static Totals totals(List<ChatArchive.Row> rows,String me){
  Totals s=new Totals();
  for(ChatArchive.Row r:rows){
   Extra x=r.extra;if(x!=null&&x.kind.equals("system"))continue;
   plus(s.people,r.mine?me:r.from);emojis(r.text,s.emoji);
   if(x==null)continue;
   if(!x.kind.equals("text")&&!x.kind.equals("other")&&!x.kind.equals("reply_to_post"))plus(s.kinds,x.kind);
   if(x.replyText!=null)s.replies++;
   for(Reaction q:x.reactions){s.reactions++;if(!q.emoji.startsWith("["))plus(s.emoji,q.emoji);}
  }
  return s;
 }
 /** Counts emoji. Skin tone, flags and joined emoji stay one picture. */
 static void emojis(String s,Map<String,Integer> out){
  for(int i=0;i<s.length();){
   int c=s.codePointAt(i),start=i;i+=Character.charCount(c);
   if(!pictograph(c))continue;
   if(c>=0x1F1E6&&c<=0x1F1FF){if(i<s.length()){int d=s.codePointAt(i);if(d>=0x1F1E6&&d<=0x1F1FF)i+=Character.charCount(d);}}
   else while(i<s.length()){
    int d=s.codePointAt(i);
    if(d==0xFE0F||d>=0x1F3FB&&d<=0x1F3FF)i+=Character.charCount(d);
    else if(d==0x200D&&i+1<s.length()){int z=s.codePointAt(i+1);if(!pictograph(z))break;i+=1+Character.charCount(z);}
    else break;
   }
   String e=s.substring(start,i);plus(out,e.equals("❤")?"❤️":e);
  }
 }
 private static boolean pictograph(int c){return c>=0x1F300&&c<=0x1FAFF||c>=0x2600&&c<=0x27BF||c>=0x1F1E6&&c<=0x1F1FF||c==0x2B50||c==0x2B55;}
 static String kind(String k){
  switch(k){
   case "sticker":return t("Стикеры","Stickers");case "video":return t("Видео","Videos");case "photo_post":return t("Фото из TikTok","TikTok photos");
   case "story":return t("Истории","Stories");case "photo":return t("Фото","Photos");case "voice":return t("Голосовые","Voice messages");case "profile":return t("Профили","Profiles");default:return k;
  }
 }
}

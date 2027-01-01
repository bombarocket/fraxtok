package dev.aiskip;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class V471Test {
 static int n;
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);n++;}
 static byte[] f(int field,byte[] v){ByteArrayOutputStream o=new ByteArrayOutputStream();var(o,field<<3|2);var(o,v.length);o.write(v,0,v.length);return o.toByteArray();}
 static void var(ByteArrayOutputStream o,int v){while(v>127){o.write(v&127|128);v>>>=7;}o.write(v);}
 static byte[] s(int field,String v){return f(field,v.getBytes(StandardCharsets.UTF_8));}
 static byte[] j(byte[]...a){ByteArrayOutputStream o=new ByteArrayOutputStream();for(byte[] b:a)o.write(b,0,b.length);return o.toByteArray();}
 static String hex(byte[] b){StringBuilder x=new StringBuilder();for(byte c:b)x.append(String.format("%02X",c));return x.toString();}
 public static void main(String[] args){
  check("😂".equals(ChatRich.emoji("oe:smiley01_tears_of_joy"))&&"❤️".equals(ChatRich.emoji("oe:heart01_red_heart"))&&"1️⃣".equals(ChatRich.emoji("oe:text01_1")),"named reactions");
  check("🐸".equals(ChatRich.emoji("e:🐸"))&&"❤️".equals(ChatRich.emoji("e:love"))&&"[new face]".equals(ChatRich.emoji("oe:smiley02_new_face")),"other reactions");
  check(ChatRich.emoji("s:pinned")==null&&ChatRich.emoji("e:")==null&&ChatRich.emoji(null)==null,"not reactions");

  String quoted="{\"hint\":\"{\\\"content\\\":\\\"x\\\",\\\"refmsg_uid\\\":\\\"77\\\",\\\"refmsg_type\\\":7,\\\"refmsg_content\\\":\\\"{\\\\\\\"aweType\\\\\\\":700,\\\\\\\"text\\\\\\\":\\\\\\\"say \\\\\\\\\\\\\\\"hi\\\\\\\\\\\\\\\"\\\\\\\"}\\\"}\",\"ref_message_type\":7,\"sender\":77}";
  String[] q=ChatRich.quote(quoted);
  check(q[0].equals("77")&&q[1].equals("say \"hi\""),"quote "+Arrays.toString(q));
  check(ChatRich.quote("{}")==null&&ChatRich.quote(null)==null&&ChatRich.quote("{\"hint\":\"{\\\"refm")==null,"broken quote");

  byte[] sticker=f(7,j(f(1,j(s(1,"tos/abc"),s(2,"https://p16-a.ibyteimg.com/x.awebp"))),f(2,j(f(1,s(1,"a")),f(2,s(1,"b")),f(3,s(1,"[стикер]"))))));
  ChatRich.Extra x=new ChatRich.Extra();
  check(ChatRich.read(1805,"sticker","",ChatRich.hex(hex(sticker)),x).startsWith("[")&&x.kind.equals("sticker")&&x.imageKey.equals("tos/abc")&&ChatRich.host(x.imageUrl),"sticker");
  byte[] post=f(5,j(f(1,s(1,"7402973600954731781")),f(5,j(f(2,s(1,"автор")),f(3,s(1,"описание #tag"))))));
  x=new ChatRich.Extra();ChatRich.read(1809,"share_video",null,post,x);
  check(x.kind.equals("video")&&x.author.equals("автор")&&x.caption.equals("описание #tag")&&x.link.endsWith("/video/7402973600954731781"),"shared video");
  x=new ChatRich.Extra();ChatRich.read(1809,"share_video_story",null,post,x);check(x.kind.equals("story"),"shared story");
  x=new ChatRich.Extra();ChatRich.read(1809,"share_video_photo",null,null,x);check(x.kind.equals("photo_post")&&x.link==null&&x.author==null,"no card");
  x=new ChatRich.Extra();
  check("😂".equals(ChatRich.read(7,"","{\"aweType\":700,\"reference_video\":{\"reference_video_id\":\"7451192976350465285\",\"reference_video_is_story\":true},\"text\":\"😂\"}",null,x))&&x.replyText!=null&&x.link.contains("7451192976350465285"),"reply to a story");
  x=new ChatRich.Extra();ChatRich.read(25,null,"{\"name\":\"N\",\"desc\":\"some.one\"}",null,x);check(x.link.equals("https://www.tiktok.com/@some.one")&&x.author.equals("N"),"profile");
  x=new ChatRich.Extra();ChatRich.read(25,null,"{\"name\":\"N\",\"desc\":\"a\\\" onclick=\"}",null,x);check(x.link==null,"bad handle");
  check(ChatRich.hidden(15,"placeholder")&&ChatRich.hidden(50001,"")&&!ChatRich.hidden(15,"x")&&!ChatRich.hidden(7,"placeholder"),"service rows");

  Random r=new Random(5);
  for(int i=0;i<20000;i++){byte[] b=new byte[r.nextInt(40)];r.nextBytes(b);ChatRich.at(b,0,r.nextInt(6),1+r.nextInt(6));}
  for(int i=0;i<sticker.length;i++)ChatRich.read(1805,"sticker",null,Arrays.copyOf(sticker,i),new ChatRich.Extra());
  check(ChatRich.hex("0G")==null&&ChatRich.hex("ABC")==null&&ChatRich.hex("FF")[0]==-1,"hex");

  Map<String,Integer> e=new HashMap<>();ChatRich.emojis("а👍🏽👍🏽 ❤ ❤️ 👩‍👩‍👧 🇺🇦 1 ‍",e);
  check(e.get("👍🏽")==2&&e.get("❤️")==2&&e.get("👩‍👩‍👧")==1&&e.get("🇺🇦")==1&&e.size()==4,"emoji "+e);
  check(!ChatRich.host("http://p16.tiktokcdn.com/x")&&!ChatRich.host("https://tiktokcdn.com.evil.net/x")&&!ChatRich.host("https://eviltiktokcdn.com/x")&&ChatRich.mime("<html>abcdefgh".getBytes())==null,"image source");

  ChatRich.Extra a=new ChatRich.Extra();a.replyText="q";a.reactions.add(new ChatRich.Reaction("😂","me",1));ChatRich.Extra b=new ChatRich.Extra();b.kind="sticker";
  ChatRich.Totals t=ChatRich.totals(Arrays.asList(new ChatArchive.Row(1,"@a","😂",false,null,a),new ChatArchive.Row(2,"x","[стикер]",true,null,b),new ChatArchive.Row(3,"@a","old",false)),"me");
  check(t.people.get("@a")==2&&t.people.get("me")==1&&t.kinds.get("sticker")==1&&t.replies==1&&t.reactions==1&&t.top(8).get(0).getValue()==2,"totals");
  check(SaveRescue.links(null).isEmpty(),"no video");
  System.out.println("v47.1 checks passed: "+n);
 }
}

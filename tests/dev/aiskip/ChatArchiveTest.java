package dev.aiskip;

import android.util.JsonReader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Synthetic data only. No network, accounts, phone storage or real chat history. */
public final class ChatArchiveTest {
 static int checks;
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
 static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
 static ByteArrayInputStream input(byte[] b){return new ByteArrayInputStream(b);}
 static byte[] zip(String... files)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(out)){
   for(int i=0;i<files.length;i+=2){z.putNextEntry(new ZipEntry(files[i]));z.write(bytes(files[i+1]));z.closeEntry();}
  }
  return out.toByteArray();
 }
 static ChatArchive.Result read(byte[] doc,int index)throws IOException{
  List<ChatArchive.Choice> choices=ChatArchive.list(input(doc));
  return ChatArchive.read(input(doc),choices.get(index));
 }
 static String sample(){
  return "\ufeff {\"Likes\":[{\"From\":\"outside\"}],\"Direct Message\":{\"Direct Messages\":{\"ChatHistory\":{"+
   "\"Chat History with alex:\":[{\"Date\":\"2024-01-02 03:04:05\",\"From\":\"alex\",\"Content\":\"unselected-chat\"}],"+
   "\"Chat History with котик::\":["+
   "{\"Date\":\"1970-01-01 03:00:04 UTC\",\"From\":\"mock\",\"Content\":\"текст\\n🦉 <script> & \\\"\"},"+
   "{\"From\":\"котик\",\"Content\":\"a\",\"Date\":\"1970-01-01T05:00:02.750+02:00\"},"+
   "{\"Date\":\"1970-01-01 03:00:02.750\",\"From\":\"котик\",\"Content\":\"b\"},"+
   "{\"Date\":\"1970-01-01 03:00:01\",\"From\":\"котик\",\"Link\":\"https://example.invalid/\"},"+
   "{\"Date\":\"2026-02-31 10:00:00\",\"From\":\"invalid\",\"Content\":\"bad\"},null,{}]}}}}";
 }
 public static void main(String[] args)throws Exception{
  TimeZone.setDefault(TimeZone.getTimeZone("GMT-05:00"));
  I18n.testOverride=true;
  byte[] raw=bytes(sample());
  byte[] packed=zip("ignore.jpg","irrelevant","export/user_data_tiktok.json",sample(),"ignore.txt","Chat History with no:");
  for(byte[] doc:new byte[][]{raw,packed}){
   List<ChatArchive.Choice> index=ChatArchive.list(input(doc));
   check(index.size()==2&&index.get(1).name.equals("котик"),"BOM, Unicode, chat header and scope");
   ChatArchive.Result r=read(doc,1);
   check(r.rows.size()==4&&r.invalid==3,"malformed rows counted");
   check(r.rows.get(0).time==10801000&&r.rows.get(0).text.equals("https://example.invalid/"),"UTC and link only");
   check(r.rows.get(1).time==10802750&&r.rows.get(2).time==10802750,"offset and milliseconds");
   check(r.rows.get(1).text.equals("a")&&r.rows.get(2).text.equals("b"),"stable equal times");
   check(r.rows.get(3).time==10804000&&r.rows.get(3).text.contains("\n🦉"),"UTC suffix and multiline");
   ChatFiles.Chat chat=new ChatFiles.Chat("котик <img>",r.rows,true,r.invalid,false);
   StringWriter html=new StringWriter(),json=new StringWriter();
   ChatFiles.writeHtml(html,chat);ChatFiles.writeJson(json,chat);
   String h=html.toString(),j=json.toString();
   check(!h.contains("<script>")&&h.contains("&lt;script&gt;")&&h.contains("&lt;img&gt;")&&h.contains("&amp;"),"HTML escape");
   check(h.contains("default-src 'none'")&&h.contains("котик"),"offline HTML");
   check(!j.contains("unselected-chat")&&!h.contains("unselected-chat")&&!j.contains("outside"),"no cross-chat rows");
   check(j.contains("котик")&&j.contains("mock")&&j.contains("\\n"),"archive sender names, newlines");
   try(JsonReader jr=new JsonReader(new StringReader(j))){
    jr.beginObject();int count=0;
    while(jr.hasNext()){
     if(!jr.nextName().equals("messages")){jr.skipValue();continue;}
     jr.beginArray();while(jr.hasNext()){jr.skipValue();count++;}jr.endArray();
    }
    jr.endObject();check(count==4,"valid JSON with four messages");
   }
  }
  String txt=">>> Chat History with bob::\r\n2025-05-01 08:30:00 UTC bob: first\r\nsecond line\r\n\r\n"+
    "2025-05-01 08:35:00 UTC user: third\r\n>>> Chat History with alex::\r\nDate: 2025-05-02 10:15:23\r\nFrom: alex\r\nContent: test\r\nabc";
  for(byte[] doc:new byte[][]{bytes(txt),zip("Direct Messages/Direct Messages.txt",txt)}){
   ChatArchive.Result r=read(doc,0);
   check(r.rows.size()==2&&r.rows.get(0).text.equals("first\nsecond line")&&r.textFormat,"TXT selection and multiline");
   check(read(doc,1).rows.get(0).text.equals("test\nabc"),"TXT labelled fields");
  }
  String alt="{\"Direct Messages\":{\"Chat History\":{\"@bob\":[{\"Content\":\"ok\",\"From\":\"x\",\"Date\":\"1970-01-01T00:00:00Z\"}]}}}";
  check(read(bytes(alt),0).rows.get(0).time==0,"alternate fields and date");
  check(ChatArchive.list(input(bytes("{\"Profile\":{\"data\":[]}}"))).isEmpty(),"missing messages section");
  check(read(bytes("{\"Chat History with alice:\":[]}"),0).rows.isEmpty(),"empty chat");
  try{ChatArchive.list(input(bytes("{\"ChatHistory\":{")));throw new AssertionError("truncated file");}catch(IOException expected){checks++;}
  try{ChatArchive.read(input(bytes(alt)),ChatArchive.list(input(raw)).get(0));throw new AssertionError("changed selection");}catch(ChatArchive.Changed expected){checks++;}
  try{ChatArchive.list(input(bytes("{\"Chat History with "+new String(new char[257]).replace('\0','x')+":\":[]}")));throw new AssertionError("long title");}catch(ChatArchive.Limit expected){checks++;}
  check("100".equals(ChatExport.owner(Arrays.asList("100"),"0:1:200:100")),"owner");
  check(ChatExport.owner(Arrays.asList("100","200"),"0:1:200:100")==null,"two accounts ambiguous");
  check(ChatExport.owner(Arrays.asList("100"),"0:1:300:400")==null,"unrelated account");
  check(ChatExport.owners(Arrays.asList("200","100"),"0:1:200:100").equals(Arrays.asList("200","100")),"chat between two accounts of one phone");
  check(ChatExport.owners(Arrays.asList("100"),"0:1:300:400").isEmpty()&&ChatExport.owners(Arrays.asList("100"),"0:2:100:300").isEmpty(),"owners of other chats");
  check(ChatExport.owner(Arrays.asList("100"),null)==null,"no previous chat");
  check(ChatExport.owner(Arrays.asList("100"),"0:2:100:300")==null,"no group fallback");
  check(ChatExport.label(7,"{\"text\":\"a\\nb\"}").equals("a\nb"),"local text");
  ChatFiles.Chat local=new ChatFiles.Chat("other",Arrays.asList(new ChatArchive.Row(50,"account","plain",true)),false,0,false);
  StringWriter plain=new StringWriter();ChatFiles.writeJson(plain,local);
  check(plain.toString().contains("\"me\"")&&!plain.toString().contains("tiktok_archive"),"local JSON compatible");
  checkScreen();
  if(args.length==1)demo(new File(args[0]));
  System.out.println("Chat export checks passed: "+checks);
 }

 static void checkScreen()throws Exception{
  ScreenHistory withDates=new ScreenHistory();
  check(withDates.append(Arrays.asList(
   new ScreenHistory.Cell(new Object(),0,0,"11 дек, 16:51","center"),
   new ScreenHistory.Cell(new Object(),1,100,"ok","left"),
   new ScreenHistory.Cell(new Object(),2,200,"","unreadable"),
   new ScreenHistory.Cell(new Object(),3,300,"Пятница 18:54","center"),
   new ScreenHistory.Cell(new Object(),4,400,"12:55","right")),3)==ScreenHistory.Step.MOVED,"do not count dates or empty cells");
  check(withDates.size()==2&&withDates.unreadable==1&&"Пятница 18:54".equals(withDates.ordered().get(1).displayDate),"date carried to message");
  check(ChatFiles.linkedText("https://www.tiktok.com/@demo/video/123").contains("href="),"video link");
  check(!ChatFiles.linkedText("<script> https://vm.tiktok.com.fake.invalid/test/").contains("href=")&&!ChatFiles.linkedText("<script>").contains("<script>"),"reject unrelated domain & markup");
  check(ExportCount.parse(" 37 ")==37&&ExportCount.parse("100000")==100000,"custom count");
  for(String raw:new String[]{"","0","-1","3.5","100001","9999999999999"})check(ExportCount.parse(raw)==-1,"reject invalid count");
  List<Integer> archive=Arrays.asList(1,2,3,4);
  check(ExportCount.newest(archive,2).equals(Arrays.asList(3,4))&&ExportCount.newest(archive,10).size()==4&&ExportCount.newest(archive,0).size()==4,"latest archive rows");
  ScreenHistory.Edge edge=new ScreenHistory.Edge();
  check(edge.poll(0,75,false,true)==null&&edge.poll(7000,75,false,false)==null,"7 s without a spinner is not the end");
  check(edge.poll(7500,103,false,false)==null&&edge.poll(15000,103,false,false)==null,"row count change restarts quiet time");
  check("edge".equals(edge.poll(17500,103,false,false)),"bounded quiet time");
  edge.reset();
  check(edge.poll(0,75,true,false)==null&&edge.poll(12500,75,true,false)==null,"custom loader delays completion");
  check(edge.poll(13000,75,false,false)==null&&edge.poll(14000,75,false,false)==null,"after loading allow layout to settle");
  edge.reset();
  check(edge.poll(0,-1,true,false)==null&&"loading".equals(edge.poll(30000,-1,true,false)),"stalled loader is partial");
  edge.reset();
  check(edge.poll(0,-1,false,true)==null&&edge.poll(9000,-1,false,true)==null&&edge.poll(11000,-1,false,false)==null,"a tall row keeps moving");
  Object a=new Object(),b=new Object(),c=new Object(),d=new Object();
  ScreenHistory h=new ScreenHistory();
  List<ScreenHistory.Cell> first=Arrays.asList(
    new ScreenHistory.Cell(b,11,0,"hi","left"),new ScreenHistory.Cell(c,12,100,"hi","left"),
    new ScreenHistory.Cell(d,13,200,"last","right"));
  check(h.append(first)==ScreenHistory.Step.MOVED&&h.size()==3,"screen initial page");
  ScreenHistory changed=new ScreenHistory();changed.append(first);
  check(changed.append(Arrays.asList(new ScreenHistory.Cell(a,10,0,"older","left"),
    new ScreenHistory.Cell(b,11,100,"updated","left"),new ScreenHistory.Cell(c,12,200,"hi","left")))==ScreenHistory.Step.MOVED&&changed.size()==4,"changed preview with stable neighbour");
  check(changed.append(Arrays.asList(new ScreenHistory.Cell(a,10,0,"another","left"),
    new ScreenHistory.Cell(b,11,100,"different","left")))==ScreenHistory.Step.GAP,"reject changed neighbours");
  ScreenHistory single=new ScreenHistory();
  check(single.append(first,1)==ScreenHistory.Step.ENOUGH&&single.size()==1&&single.ordered().get(0).text.equals("last"),"one newest row only");
  ScreenHistory limited=new ScreenHistory();limited.append(first,4);
  check(limited.append(Arrays.asList(new ScreenHistory.Cell(new Object(),9,0,"too old","left"),new ScreenHistory.Cell(a,10,100,"wanted","left"),new ScreenHistory.Cell(b,11,200,"hi","left")),4)==ScreenHistory.Step.ENOUGH&&limited.size()==4&&limited.ordered().get(0).text.equals("wanted"),"cut inside overlapping page");
  check(h.append(first)==ScreenHistory.Step.STILL&&h.size()==3,"stationary screen");
  check(h.append(Arrays.asList(new ScreenHistory.Cell(a,10,0,"hi","left"),
    new ScreenHistory.Cell(b,11,100,"hi","left"),new ScreenHistory.Cell(c,12,200,"hi","left")))==ScreenHistory.Step.MOVED&&h.size()==4,"identical consecutive bubbles on same side");
  check(h.append(Arrays.asList(new ScreenHistory.Cell(new Object(),0,0,"unknown","left")))==ScreenHistory.Step.GAP&&h.size()==4,"never join unrelated pages");
  ChatFiles.Chat screen=new ChatFiles.Chat("synthetic",h.ordered(),false,0,false,"gap");
  StringWriter json=new StringWriter(),html=new StringWriter();
  ChatFiles.writeJson(json,screen);ChatFiles.writeHtml(html,screen);
  check(json.toString().contains("\"time\": null")&&json.toString().contains("\"from\": null")&&json.toString().contains("\"stop_reason\": \"gap\""),"no invented times or senders");
  check(!html.toString().contains("1970")&&html.toString().contains("Частичный экспорт"),"partial screen label");
 }

 static void demo(File out)throws Exception{
  String data="{\"Direct Message\":{\"Direct Messages\":{\"ChatHistory\":{"+
   "\"Chat History with demo_alex:\":["+
   "{\"Date\":\"2026-12-17 12:06:01\",\"From\":\"demo_alex\",\"Content\":\"Да, вижу три сообщения. 🐾\"},"+
   "{\"Date\":\"2026-12-17 12:05:32\",\"From\":\"demo_user\",\"Content\":\"Проверь перенос строки.\\nИ символы < > &.\"},"+
   "{\"Date\":\"2026-12-17 12:05:01\",\"From\":\"demo_alex\",\"Content\":\"Это тестовая переписка FraxTok.\"}],"+
   "\"Chat History with demo_anna:\":[{\"Date\":\"2026-12-17 12:00:00\",\"From\":\"demo_anna\",\"Content\":\"Это другой чат.\"}]}}}}";
  byte[] demo=zip("user_data_tiktok.json",data);
  ChatArchive.Result r=read(demo,0);
  check(r.rows.size()==3&&r.invalid==0&&read(demo,1).rows.size()==1,"demo archive");
  ChatFiles.Chat chat=new ChatFiles.Chat("demo_alex",r.rows,true,0,false);
  StringWriter html=new StringWriter(),json=new StringWriter();
  TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
  ChatFiles.writeHtml(html,chat);ChatFiles.writeJson(json,chat);
  check(!html.toString().contains("demo_anna")&&!json.toString().contains("demo_anna"),"demo isolation");
  if(!out.isDirectory()&&!out.mkdirs())throw new IOException();
  java.nio.file.Files.write(new File(out,"FraxTok-demo.zip").toPath(),demo);
  java.nio.file.Files.write(new File(out,"demo_alex.html").toPath(),bytes(html.toString()));
  java.nio.file.Files.write(new File(out,"demo_alex.json").toPath(),bytes(json.toString()));
 }
}

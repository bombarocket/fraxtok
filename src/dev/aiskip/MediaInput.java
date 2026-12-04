package dev.aiskip;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import org.json.*;
import android.util.Base64;
import java.util.concurrent.*;

/** Upload large videos once and reuse the temporary Google file for boundary checks. */
final class MediaInput implements AutoCloseable {
 private static final ThreadPoolExecutor cleanup=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(8),r->{Thread t=new Thread(r,"AI-delete-upload");t.setDaemon(true);return t;},new ThreadPoolExecutor.DiscardPolicy());
 JSONObject part;volatile String name;volatile int cleanupCode=-1;
 static MediaInput open(File file)throws Exception{return open(file,false);}
 static MediaInput open(File file,boolean verification)throws Exception{
  long started=android.os.SystemClock.elapsedRealtime();
  TrafficGuard.check();
  MediaInput input=new MediaInput();
  Bridge.prefs.edit().putBoolean("last_compact_used",false).apply();
  if(!Providers.external()&&CompactInput.enabled()&&file.length()>=128*1024){try{JSONObject compact=CompactInput.build(file,verification);if(CompactInput.hevc(file)||compact.toString().getBytes(StandardCharsets.UTF_8).length<file.length()){input.part=compact;Bridge.prefs.edit().putBoolean("last_compact_used",true).apply();return input;}}catch(CompactInput.Unavailable unavailable){if(!TrafficGuard.unmeteredWifi&&CompactInput.hevc(file))throw unavailable;Bridge.prefs.edit().putString("last_compact_error",I18n.t("Экономный формат недоступен: используется исходный поток","Compact mode unavailable: using direct stream")).apply();}}
  int inlineLimit=Providers.external()?8*1024*1024:SpeedPlan.inlineLimit(TrafficGuard.unmeteredWifi,Bridge.prefs.getBoolean("save_traffic",true),Bridge.prefs.getBoolean("fast_analysis",true));
  if(Providers.external()&&file.length()>inlineLimit)throw new Providers.Failure(I18n.t("Фрагмент превышает 8 МиБ для OpenRouter; выбери Gemini или более лёгкое видео","Clip exceeds 8 MiB OpenRouter limit; switch to Gemini or smaller video"));
  if(file.length()<=inlineLimit){input.part=new JSONObject().put("inlineData",new JSONObject().put("mimeType","video/mp4").put("data",Base64.encodeToString(Engine.readBytes(new FileInputStream(file),inlineLimit),Base64.NO_WRAP)));Bridge.prefs.edit().putLong("last_input_ms",android.os.SystemClock.elapsedRealtime()-started).apply();return input;}
  try{
   Bridge.status=I18n.t("Отправляем длинный ролик на анализ","Uploading long video for analysis");
   HttpURLConnection begin=connection("https://generativelanguage.googleapis.com/upload/v1beta/files","POST",true);
   String upload;
   try{
    begin.setRequestProperty("X-Goog-Upload-Protocol","resumable");begin.setRequestProperty("X-Goog-Upload-Command","start");begin.setRequestProperty("X-Goog-Upload-Header-Content-Length",String.valueOf(file.length()));begin.setRequestProperty("X-Goog-Upload-Header-Content-Type","video/mp4");
    byte[] body="{\"file\":{\"display_name\":\"AI skip analysis\"}}".getBytes(StandardCharsets.UTF_8);begin.setDoOutput(true);begin.setRequestProperty("Content-Type","application/json");begin.setFixedLengthStreamingMode(body.length);try(OutputStream out=begin.getOutputStream()){out.write(body);}int code=begin.getResponseCode();if(code!=200&&code!=201)throw new IOException("File upload start HTTP "+code);upload=begin.getHeaderField("X-Goog-Upload-URL");
   }finally{Engine.untrack(begin);begin.disconnect();}
   URL uploadUrl=new URL(upload);if(!"https".equals(uploadUrl.getProtocol())||!"generativelanguage.googleapis.com".equals(uploadUrl.getHost()))throw new IOException("Invalid file upload host");
   HttpURLConnection send=connection(upload,"POST",false);JSONObject info;
   try{
    send.setDoOutput(true);send.setRequestProperty("X-Goog-Upload-Offset","0");send.setRequestProperty("X-Goog-Upload-Command","upload, finalize");send.setFixedLengthStreamingMode(file.length());
    TrafficGuard.requireMedia(file.length());try(InputStream in=new FileInputStream(file);OutputStream out=send.getOutputStream()){byte[] bytes=new byte[65536];int n;while(true){TrafficGuard.check();n=in.read(bytes,0,TrafficGuard.allowance(bytes.length));if(n==-1)break;out.write(bytes,0,n);TrafficGuard.add(n);}}
    int code=send.getResponseCode();if(code!=200&&code!=201)throw new IOException("File upload HTTP "+code);info=new JSONObject(Engine.read(send.getInputStream(),256*1024)).getJSONObject("file");
   }finally{Engine.untrack(send);send.disconnect();}
   input.name=info.getString("name");if(!input.name.matches("files/[a-zA-Z0-9_-]+")){input.name=null;throw new IOException("Invalid uploaded file name");}
   long deadline=System.currentTimeMillis()+120000;int transientErrors=0,polls=0;
   while(!"ACTIVE".equals(info.optString("state"))){
    if("FAILED".equals(info.optString("state"))){JSONObject error=info.optJSONObject("error");android.util.Log.w("AISkip","File processing failed code="+(error==null?0:error.optInt("code")));throw new IOException("Video processing failed");}
    if(System.currentTimeMillis()>=deadline)throw new java.net.SocketTimeoutException("Video processing timed out");
    TrafficGuard.check();if(!Bridge.enabled())throw new IOException("Analysis disabled");
    Bridge.status=I18n.t("Подготавливаем длинный ролик","Processing long video");Thread.sleep(++polls<=3?1000:3000);
    HttpURLConnection poll=connection("https://generativelanguage.googleapis.com/v1beta/"+input.name,"GET",true);try{int code=poll.getResponseCode();if(code!=200){if((code==429||code==503||code==500||code==502||code==504)&&++transientErrors<=5){android.util.Log.i("AISkip","Retry processing status HTTP="+code);continue;}throw new IOException("File processing status HTTP "+code);}transientErrors=0;info=new JSONObject(Engine.read(poll.getInputStream(),256*1024));}finally{Engine.untrack(poll);poll.disconnect();}
   }
   input.part=new JSONObject().put("fileData",new JSONObject().put("mimeType","video/mp4").put("fileUri",info.getString("uri")));Bridge.prefs.edit().putLong("last_input_ms",android.os.SystemClock.elapsedRealtime()-started).apply();return input;
  }catch(Exception e){input.close();TrafficGuard.check();throw e;}
 }
 static HttpURLConnection connection(String address,String method,boolean auth)throws IOException{
  HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(45000);c.setRequestMethod(method);c.setRequestProperty("Connection","close");if(auth)c.setRequestProperty("x-goog-api-key",Bridge.prefs.getString("key",""));Engine.track(c);return c;
 }
 public void close(){
  String file=name;if(file==null)return;if(Engine.running.get()!=null){name=null;cleanup.execute(()->delete(file));}else delete(file);
 }
 private void delete(String file){
  HttpURLConnection c=null;try{c=connection("https://generativelanguage.googleapis.com/v1beta/"+file,"DELETE",true);c.setConnectTimeout(2000);c.setReadTimeout(2000);cleanupCode=c.getResponseCode();if((cleanupCode>=200&&cleanupCode<300)||cleanupCode==404)name=null;}catch(Exception ignored){}finally{if(c!=null){Engine.untrack(c);c.disconnect();}}
 }
}

package dev.aiskip;
import java.text.SimpleDateFormat;import java.util.*;import org.json.*;
/** Internet limits and API quotas are separate, including on Wi-Fi. */
final class Budget {
 static final class Entry {final long time;final int tokens;Entry(long t,int n){time=t;tokens=n;}}
 static final Map<String,Deque<Entry>> windows=new HashMap<>();static final Map<String,Long> cooldowns=new HashMap<>();
 static String day(){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setTimeZone(TimeZone.getTimeZone("America/Los_Angeles"));return f.format(new Date());}
 static int count(){return Bridge.prefs.getInt("requests_"+day(),0);}static int mobileCount(){return Bridge.prefs.getInt("mobile_requests_"+day(),0);}
 static int remaining(String model){int cap=FreeModels.google(model)?FreeModels.rpd(model):50;return Math.max(0,cap-Bridge.prefs.getInt("requests_"+day()+"_"+model,0));}
 static synchronized void preflight(String model)throws LimitException{
  if(remaining(model)==0)throw new LimitException(I18n.t("Дневная квота "+model+" израсходована этим устройством","Daily quota for "+model+" exhausted on this device"));
  if(!TrafficGuard.unmeteredWifi&&mobileCount()>=Bridge.prefs.getInt("daily_cap",200))throw new LimitException(I18n.t("Достигнут дневной лимит приложения для мобильной сети","Daily mobile API limit reached"),true);
 }
 private static Deque<Entry> window(String model,long now){
  Deque<Entry> q=windows.get(model);if(q==null){q=new ArrayDeque<>();try{JSONArray saved=new JSONArray(Bridge.prefs.getString("api_window_"+model,"[]"));for(int i=0;i<saved.length();i++){JSONArray row=saved.getJSONArray(i);if(row.getLong(0)>now-60000&&row.getLong(0)<=now)q.add(new Entry(row.getLong(0),row.getInt(1)));}}catch(Exception ignored){}windows.put(model,q);}
  while(!q.isEmpty()&&now-q.peekFirst().time>=60000)q.removeFirst();return q;
 }
 static synchronized long waitMillis(String model,int tokens)throws LimitException{
  preflight(model);long now=System.currentTimeMillis(),wait=Math.max(0,cooldowns.getOrDefault(model,0L)-now);Deque<Entry> q=window(model,now);int rpm=FreeModels.google(model)?FreeModels.rpm(model):5;long total=tokens;for(Entry entry:q)total+=entry.tokens;
  if(tokens>225000)throw new LimitException(I18n.t("Фрагмент превышает безопасный минутный бюджет токенов","Clip exceeds safe per-minute token budget"),true);
  if(q.size()>=rpm)wait=Math.max(wait,q.peekFirst().time+60000-now);
  for(Entry entry:q){if(total<=225000)break;total-=entry.tokens;wait=Math.max(wait,entry.time+60000-now);}return wait;
 }
 static synchronized void reserve(String model,int tokens)throws LimitException{
  if(waitMillis(model,tokens)>0)throw new LimitException(I18n.t("Минутная квота модели: ожидаем свободный запрос","Model per-minute quota: waiting for free slot"),true);
  long now=System.currentTimeMillis();String d=day();Deque<Entry> q=window(model,now);q.addLast(new Entry(now,tokens));JSONArray saved=new JSONArray();for(Entry e:q)saved.put(new JSONArray().put(e.time).put(e.tokens));
  Bridge.prefs.edit().putString("api_window_"+model,saved.toString()).putInt("requests_"+d,count()+1).putInt("requests_"+d+"_"+model,Bridge.prefs.getInt("requests_"+d+"_"+model,0)+1).putInt("mobile_requests_"+d,mobileCount()+(TrafficGuard.unmeteredWifi?0:1)).apply();
 }
 static void await(String model,int tokens)throws Exception{for(;;){TrafficGuard.check();long wait; synchronized(Budget.class){wait=waitMillis(model,tokens);if(wait==0){reserve(model,tokens);return;}}Bridge.status=I18n.t("Ожидаем минутную квоту API · "+(wait/1000+1)+" с","Waiting for API minute quota · "+(wait/1000+1)+"s");Thread.sleep(Math.min(500,wait));}}
 static synchronized void usage(long tokens){String k="tokens_"+day();Bridge.prefs.edit().putLong(k,Bridge.prefs.getLong(k,0)+Math.max(0,tokens)).apply();}
 static synchronized void cooldown(String model){cooldowns.put(model,System.currentTimeMillis()+60000);}
 static final class LimitException extends ModelFallback.Failure {LimitException(String m){this(m,false);}LimitException(String m,boolean global){super(-1,m,!global);}}
}

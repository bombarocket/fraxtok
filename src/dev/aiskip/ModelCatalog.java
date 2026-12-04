package dev.aiskip;
import org.json.*;
import java.net.*;
import java.util.*;

final class ModelCatalog {
 static volatile boolean refreshing;static volatile String connection="";
 static String connectionText(){return connection.isEmpty()?I18n.t("Модели ещё не проверены","Models not checked yet"):connection;}
 static String available(String selected)throws Exception{if(Providers.external()){OpenRouter.assertAvailable(selected);return selected;}return ModelFallback.run(selected,Bridge.prefs.getBoolean("fallback",true),model->{assertAvailable(model);return model;}).model;}
 static void assertAvailable(String model)throws Engine.ApiException,Budget.LimitException{
  if(!FreeModels.google(model))throw new Engine.ApiException(404);Budget.preflight(model);
  long now=System.currentTimeMillis();
  if(Bridge.prefs.getLong("model_pause_"+model,0)>now)throw new Engine.ApiException(429);
  String key=Bridge.prefs.getString("key","");
  if(Bridge.prefs.getInt("catalog_key_hash",0)==key.hashCode()&&now-Bridge.prefs.getLong("catalog_time",0)<6*3600000L){Set<String> available=Bridge.prefs.getStringSet("catalog_models",null);if(available!=null&&!available.contains(model))throw new Engine.ApiException(404);}
 }
 static synchronized void refresh(boolean force){
  if(Providers.external()){OpenRouter.refresh();return;}
  if(Bridge.prefs==null||refreshing||Bridge.prefs.getString("key","").isEmpty())return;
  String key=Bridge.prefs.getString("key","");
  if(!force&&Bridge.prefs.getInt("catalog_key_hash",0)==key.hashCode()&&System.currentTimeMillis()-Bridge.prefs.getLong("catalog_time",0)<6*3600000L){connection=I18n.t("Ключ принят · список моделей сохранён","Key accepted · model list cached");return;}
  refreshing=true;connection=I18n.t("Проверяем ключ и доступность моделей","Checking API key and available models");
  new Thread(()->{
   HttpURLConnection c=null;
   try{c=(HttpURLConnection)new URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000").openConnection();c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("x-goog-api-key",key);int code=c.getResponseCode();
    if(code!=200){if(c.getErrorStream()!=null)c.getErrorStream().close();connection=code==401||code==403?I18n.t("Ключ не принят — проверь его","Key rejected — please check it"):I18n.t("Проверка моделей: HTTP "+code,"Model check: HTTP "+code);return;}
    JSONArray a=new JSONObject(Engine.read(c.getInputStream(),2*1024*1024)).optJSONArray("models");if(a==null)throw new java.io.IOException("Missing models");Set<String> models=new HashSet<>();
    for(int i=0;i<a.length();i++){JSONObject m=a.getJSONObject(i);JSONArray methods=m.optJSONArray("supportedGenerationMethods");boolean usable=false;if(methods!=null)for(int j=0;j<methods.length();j++)if(methods.optString(j).equals("generateContent"))usable=true;if(usable)models.add(m.getString("name").replace("models/",""));}
    if(!key.equals(Bridge.prefs.getString("key","")))return;
    Bridge.prefs.edit().putStringSet("catalog_models",models).putInt("catalog_key_hash",key.hashCode()).putLong("catalog_time",System.currentTimeMillis()).apply();connection=I18n.t("Ключ принят · модели проверены","Key accepted · models verified");
   }catch(Exception e){connection=I18n.t("Список моделей пока не обновился","Could not refresh model list yet");}finally{if(c!=null)c.disconnect();refreshing=false;}
  },"AI-model-check").start();
 }
 static void failed(String model,int code,String raw){
  if(code!=429&&code!=503&&code!=404)return;
  long pause=code==404?6*3600000L:code==503?60000:90000;
  if(code==429){String message=raw==null?"":raw.toLowerCase(Locale.US);if(message.contains("per day")||message.contains("per_day")||message.contains("perday")||message.contains("limit: 0")){Calendar cal=Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"));cal.add(Calendar.DAY_OF_MONTH,1);cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,1);cal.set(Calendar.SECOND,0);pause=cal.getTimeInMillis()-System.currentTimeMillis();}
   try{JSONArray details=new JSONObject(raw).getJSONObject("error").optJSONArray("details");if(details!=null)for(int i=0;i<details.length();i++){String delay=details.getJSONObject(i).optString("retryDelay");if(delay.endsWith("s"))pause=Math.max(pause,(long)(Double.parseDouble(delay.substring(0,delay.length()-1))*1000));}}catch(Exception ignored){}
  }
  Bridge.prefs.edit().putLong("model_pause_"+model,System.currentTimeMillis()+pause).apply();
 }
 static String summary(){if(Providers.external())return OpenRouter.statusText()+I18n.t("\nОстаток лимита этого устройства: ","\nDevice daily remaining: ")+Budget.remaining("or:free")+I18n.t("\nПлатный резерв выключен","\nPaid fallback disabled");StringBuilder text=new StringBuilder(connectionText());for(String model:FreeModels.GOOGLE)text.append("\n").append(ModUi.modelLabel(model)).append(I18n.t(": осталось до ",": up to ")).append(Budget.remaining(model)).append(" / ").append(FreeModels.rpd(model)).append(I18n.t(""," left"));return text.append(I18n.t("\nОценка только этого устройства; общая квота проекта может быть меньше\nПоследняя модель: ","\nEstimate for this device only; shared Google project quota may be lower\nLast model: ")).append(ModUi.modelLabel(Bridge.prefs.getString("last_model","gemini-3.1-flash-lite"))).toString();}
}

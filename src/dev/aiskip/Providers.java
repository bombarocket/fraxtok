package dev.aiskip;
import java.io.IOException;
final class Providers {
 static boolean external(){return Bridge.prefs!=null&&"openrouter".equals(Bridge.prefs.getString("provider","gemini"));}
 static String label(){return external()?I18n.t("OpenRouter · бесплатно","OpenRouter · Free"):"Google Gemini · Free tier";}
 static String keyName(){return external()?"openrouter_key":"key";}static String modelName(){return external()?"openrouter_model":"model";}
 static String key(){return Bridge.prefs.getString(keyName(),"");}
 static String model(){return Bridge.prefs.getString(modelName(),external()?"nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free":"gemini-3.1-flash-lite");}
 static String cacheScope(){return external()?"openrouter-free-v10":"google-free-v10";}
 static <T> ModelFallback.Outcome<T> run(String preferred,ModelFallback.Client<T> client)throws Exception{return external()?new ModelFallback.Outcome<T>(preferred,client.call(preferred)):ModelFallback.run(preferred,Bridge.prefs.getBoolean("fallback",true),client);}
 static final class Failure extends IOException{Failure(String message){super(message);}}
}

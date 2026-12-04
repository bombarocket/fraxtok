package dev.aiskip;
import java.io.IOException;
import java.util.*;

/** Bounded failover: a successful empty result never causes another model call. */
public final class ModelFallback {
 public interface Client<T>{T call(String model)throws Exception;}
 public static final class Outcome<T>{public final String model;public final T value;Outcome(String m,T v){model=m;value=v;}}
 public static class Failure extends IOException{public final int code;public final boolean retryable;public Failure(int c,String message,boolean retry){super(message);code=c;retryable=retry;}}
 public static <T> Outcome<T> run(String preferred,boolean automatic,Client<T> client)throws Exception{
  List<String> order=FreeModels.order(preferred,automatic);
  Failure last=null;
  for(String model:order)try{return new Outcome<T>(model,client.call(model));}catch(Failure e){last=e;if(!e.retryable)throw e;}
  throw last==null?new Failure(503,I18n.t("Нет доступной модели","No available model"),false):last;
 }
}

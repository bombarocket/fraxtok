package dev.aiskip;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Drop-in body for the original mod's AesFog.decrypt (patched in at build time).
 * The original derived the key with SHA-256 and looked up a new Cipher for every
 * obfuscated string. At startup it decrypts the same field names for every entry of
 * its supporter cache (5900+ entries), which took 11+ s on the main thread and caused
 * launch ANRs. Same algorithm and output, with the key, cipher and results cached.
 */
public final class FastFog {
 private static final int MAX_CACHED=8192;
 private static final ConcurrentHashMap<String,SecretKeySpec> KEYS=new ConcurrentHashMap<>();
 private static final ConcurrentHashMap<String,byte[]> PLAIN=new ConcurrentHashMap<>();
 private static final ThreadLocal<Cipher> CIPHER=new ThreadLocal<>();

 private static final int MAX_TEXTS=32768;
 private static final ConcurrentHashMap<String,String> TEXTS=new ConcurrentHashMap<>();
 /** Keyed by the encrypted text alone: a literal keeps its hash, so a hit builds no strings. Key and algorithm are compared. */
 private static final ConcurrentHashMap<String,Text3> TEXTS3=new ConcurrentHashMap<>();
 static final class Text3{
  final String key,algorithm,out;
  Text3(String key,String algorithm,String out){this.key=key;this.algorithm=algorithm;this.out=out;}
  boolean is(String k,String a){return java.util.Objects.equals(key,k)&&java.util.Objects.equals(algorithm,a);}
 }
 private static volatile java.lang.reflect.Method original1,original3;

 private FastFog(){}

 private static java.lang.reflect.Method original(int arity)throws Exception{
  java.lang.reflect.Method m=arity==1?original1:original3;
  if(m!=null)return m;
  Class<?> runtime=Class.forName("com.vapro.vae.stringfog.StringFogRuntime",false,FastFog.class.getClassLoader());
  m=arity==1?runtime.getDeclaredMethod("fogOriginal1",String.class):runtime.getDeclaredMethod("fogOriginal3",String.class,String.class,String.class);
  m.setAccessible(true);
  if(arity==1)original1=m;else original3=m;
  return m;
 }

 private static String call(int arity,Object... args){
  try{return (String)original(arity).invoke(null,args);}
  catch(java.lang.reflect.InvocationTargetException e){Throwable t=e.getCause();if(t instanceof RuntimeException)throw (RuntimeException)t;if(t instanceof Error)throw (Error)t;throw new IllegalStateException(t);}
  catch(Exception e){throw new IllegalStateException(e);}
 }

 /** Cached StringFogRuntime.decrypt(String). Strings are immutable, so sharing results is safe. */
 public static String text1(String data){
  if(data==null||data.isEmpty())return call(1,data);
  String k="1\u0000"+data,hit=TEXTS.get(k);
  if(hit!=null)return hit;
  String out=Brand.rewrite(call(1,data));
  if(out!=null&&TEXTS.size()<MAX_TEXTS)TEXTS.put(k,out);
  return out;
 }

 /** Cached StringFogRuntime.decrypt(String data,String key,String algorithm). */
 public static String text3(String data,String key,String algorithm){
  if(data==null||data.isEmpty())return call(3,data,key,algorithm);
  Text3 hit=TEXTS3.get(data);
  if(hit!=null&&hit.is(key,algorithm))return hit.out;
  String out=Brand.rewrite(call(3,data,key,algorithm));
  if(out!=null&&TEXTS3.size()<MAX_TEXTS)TEXTS3.put(data,new Text3(key,algorithm,out));
  return out;
 }

 private static String id(byte[] b){return new String(b,StandardCharsets.ISO_8859_1);}

 public static byte[] decrypt(byte[] data,byte[] key){
  if(data==null||data.length<16)return data;
  try{
   byte[] k=key==null?new byte[0]:key;
   String kid=id(k),did=kid.length()+":"+kid+id(data);
   byte[] hit=PLAIN.get(did);
   if(hit!=null)return hit.clone();
   SecretKeySpec spec=KEYS.get(kid);
   if(spec==null){
    byte[] digest=MessageDigest.getInstance("SHA-256").digest(k),raw=new byte[16];
    System.arraycopy(digest,0,raw,0,16);
    spec=new SecretKeySpec(raw,"AES");
    KEYS.put(kid,spec);
   }
   Cipher c=CIPHER.get();
   if(c==null){c=Cipher.getInstance("AES/CBC/PKCS5Padding");CIPHER.set(c);}
   c.init(Cipher.DECRYPT_MODE,spec,new IvParameterSpec(data,0,16));
   byte[] out=c.doFinal(data,16,data.length-16);
   if(PLAIN.size()<MAX_CACHED)PLAIN.put(did,out.clone());
   return out;
  }catch(Exception e){
   throw new IllegalStateException("AesFog decrypt failed",e);
  }
 }
}

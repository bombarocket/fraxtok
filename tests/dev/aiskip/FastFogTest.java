package dev.aiskip;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class FastFogTest {
 static int checks;
 static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}

 /** Byte-for-byte copy of the original AesFog algorithm. */
 static SecretKeySpec key(byte[] k)throws Exception{byte[] d=MessageDigest.getInstance("SHA-256").digest(k==null?new byte[0]:k),r=new byte[16];System.arraycopy(d,0,r,0,16);return new SecretKeySpec(r,"AES");}
 static byte[] encrypt(byte[] plain,byte[] k,SecureRandom rnd)throws Exception{byte[] iv=new byte[16];rnd.nextBytes(iv);Cipher c=Cipher.getInstance("AES/CBC/PKCS5Padding");c.init(1,key(k),new IvParameterSpec(iv));byte[] e=c.doFinal(plain),out=new byte[e.length+16];System.arraycopy(iv,0,out,0,16);System.arraycopy(e,0,out,16,e.length);return out;}
 static byte[] original(byte[] data,byte[] k)throws Exception{if(data==null||data.length<16)return data;byte[] iv=Arrays.copyOf(data,16),body=Arrays.copyOfRange(data,16,data.length);Cipher c=Cipher.getInstance("AES/CBC/PKCS5Padding");c.init(2,key(k),new IvParameterSpec(iv));return c.doFinal(body);}

 public static void main(String[] args)throws Exception{
  SecureRandom rnd=new SecureRandom(new byte[]{7});
  for(int i=0;i<300;i++){
   byte[] k=new byte[1+i%40];rnd.nextBytes(k);byte[] plain=new byte[i%97];rnd.nextBytes(plain);
   byte[] enc=encrypt(plain,k,rnd);
   check(Arrays.equals(FastFog.decrypt(enc,k),original(enc,k)),"same output as original #"+i);
   check(Arrays.equals(FastFog.decrypt(enc,k),plain),"cached result stays correct #"+i);
  }
  byte[] k="key".getBytes("UTF-8"),enc=encrypt("supporter".getBytes("UTF-8"),k,rnd);
  byte[] a=FastFog.decrypt(enc,k);a[0]='X';
  check(new String(FastFog.decrypt(enc,k),"UTF-8").equals("supporter"),"caller cannot corrupt the cache");
  check(new String(FastFog.decrypt(encrypt("x".getBytes("UTF-8"),null,rnd),null),"UTF-8").equals("x"),"null key matches empty key");
  check(FastFog.decrypt(null,k)==null,"null passes through");
  byte[] tiny={1,2,3};check(FastFog.decrypt(tiny,k)==tiny,"short input passes through");
  byte[] other="other".getBytes("UTF-8");
  try{FastFog.decrypt(enc,other);check(false,"wrong key must fail");}catch(IllegalStateException expected){check(expected.getMessage().equals("AesFog decrypt failed"),"same failure as original");}
  long t0=System.nanoTime();for(int i=0;i<60000;i++)FastFog.decrypt(enc,k);long fast=System.nanoTime()-t0;
  t0=System.nanoTime();for(int i=0;i<6000;i++)original(enc,k);long slow=(System.nanoTime()-t0)*10;
  check(fast*5<slow,"repeated strings are at least 5x faster ("+fast/1000000+" ms vs "+slow/1000000+" ms per 60k)");
  System.out.println("FastFogTest: "+checks+" checks passed; 60k repeated decrypts "+fast/1000000+" ms vs original ~"+slow/1000000+" ms");
 }
}

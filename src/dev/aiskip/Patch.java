package dev.aiskip;

import java.io.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;

/**
 * A light update: the module's own dex, about 1 MB instead of the whole APK. It is used only if it is signed with the
 * project's key, which is not in the repository or the APK. The phone checks the signature after the download and
 * again on every start.
 */
final class Patch {
 static final String DIR="fraxtok_patch",DEX="module.dex",INFO="module.txt",BOOTS="boots",BAD="bad";
 static final int MAX_SIZE=12*1024*1024,MAX_BOOTS=3;
 static final String KEY="3059301306072a8648ce3d020106082a8648ce3d03010703420004d9e7653834dba68a2499c26df97dd2efa9124a848a72055bd8f7471cc85f9ca82d80081f5657c1a262858a59cde633e9742c4b1fefd6cc82a850a6a6de9635d2";
 final int abi,build;final String sha,sig;
 Patch(int abi,int build,String sha,String sig){this.abi=abi;this.build=build;this.sha=sha;this.sig=sig;}

 static String message(int abi,int build,String sha){return "fraxtok-patch|"+abi+"|"+build+"|"+sha;}
 String text(){return abi+"\n"+build+"\n"+sha+"\n"+sig;}

 static Patch parse(String text){
  if(text==null)return null;String[] p=text.trim().split("\n");
  if(p.length!=4||!p[0].matches("[0-9]{1,6}")||!p[1].matches("[0-9]{1,6}")||!p[2].matches("[0-9a-f]{64}")||!p[3].matches("([0-9a-f]{2}){60,80}"))return null;
  return new Patch(Integer.parseInt(p[0]),Integer.parseInt(p[1]),p[2],p[3]);
 }

 boolean signed(){return signed(KEY);}
 boolean signed(String key){
  try{
   Signature s=Signature.getInstance("SHA256withECDSA");
   s.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(unhex(key))));
   s.update(message(abi,build,sha).getBytes(StandardCharsets.US_ASCII));return s.verify(unhex(sig));
  }catch(Exception e){return false;}
 }

 /** Fits this APK and is newer than the module inside it. */
 boolean fits(int apkAbi,int apkBuild){return abi==apkAbi&&build>apkBuild;}

 static boolean matches(File f,String sha){
  if(!f.isFile()||f.length()<=0||f.length()>MAX_SIZE)return false;
  try(InputStream in=new FileInputStream(f)){return hash(in,null).equals(sha);}catch(Exception e){return false;}
 }

 /** Copies in to out (may be null) and returns the SHA-256; stops at MAX_SIZE. */
 static String hash(InputStream in,OutputStream out)throws IOException{
  MessageDigest d;try{d=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IOException(e);}
  byte[] b=new byte[65536];int n;long all=0;
  while((n=in.read(b))>0){all+=n;if(all>MAX_SIZE)throw new IOException("too big");d.update(b,0,n);if(out!=null)out.write(b,0,n);}
  return hex(d.digest());
 }
 static String hex(byte[] b){return String.format("%0"+b.length*2+"x",new BigInteger(1,b));}
 static byte[] unhex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}

 static String read(File f){
  try(InputStream in=new FileInputStream(f)){byte[] b=new byte[4096];int n=0,r;while(n<b.length&&(r=in.read(b,n,b.length-n))>0)n+=r;return new String(b,0,n,StandardCharsets.US_ASCII);}
  catch(IOException e){return null;}
 }
 static void write(File f,String text)throws IOException{
  File tmp=new File(f.getPath()+".tmp");
  try(FileOutputStream o=new FileOutputStream(tmp)){o.write(text.getBytes(StandardCharsets.US_ASCII));o.getFD().sync();}
  if(!tmp.renameTo(f)){f.delete();if(!tmp.renameTo(f))throw new IOException("rename");}
 }
 static int number(File f){String s=read(f);try{return s==null?0:Integer.parseInt(s.trim());}catch(NumberFormatException e){return 0;}}
 static File dir(File files){return new File(files,DIR);}
 static void remove(File dir){for(String n:new String[]{INFO,DEX,BOOTS})new File(dir,n).delete();}

 /**
  * The update to start with, or null for the module from the APK. In the main process it also counts starts: the count
  * is cleared once TikTok has run for a while, so three starts in a row that died early turn the update off.
  */
 static Patch choose(File dir,int apkAbi,int apkBuild,boolean mainProcess){return choose(dir,apkAbi,apkBuild,mainProcess,KEY);}
 static Patch choose(File dir,int apkAbi,int apkBuild,boolean mainProcess,String key){
  File info=new File(dir,INFO);if(!info.isFile())return null;
  Patch p=parse(read(info));
  if(p==null||!p.fits(apkAbi,apkBuild)||!p.signed(key)||!matches(new File(dir,DEX),p.sha)){if(mainProcess)remove(dir);return null;}
  if(!mainProcess)return p;
  try{
   int boots=number(new File(dir,BOOTS));
   if(boots>=MAX_BOOTS){write(new File(dir,BAD),String.valueOf(p.build));remove(dir);return null;}
   write(new File(dir,BOOTS),String.valueOf(boots+1));return p;
  }catch(IOException e){return null;}
 }
 static int bad(File dir){return number(new File(dir,BAD));}

 /** Puts a checked download in place. The info file goes last: without it the dex is ignored. */
 static void install(File dir,File dex,Patch p)throws IOException{
  if(!p.signed()||!matches(dex,p.sha))throw new IOException("bad patch");
  File target=new File(dir,DEX);new File(dir,INFO).delete();new File(dir,BOOTS).delete();target.delete();
  if(!dex.renameTo(target))throw new IOException("rename");
  // Android 14 refuses to load code from a writable file.
  target.setReadOnly();write(new File(dir,INFO),p.text());
 }
}

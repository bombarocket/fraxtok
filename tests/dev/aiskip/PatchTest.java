package dev.aiskip;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.security.*;import java.security.spec.ECGenParameterSpec;
public final class PatchTest {
 static int checks;static void check(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 static String key;static PrivateKey secret;
 static Patch make(int abi,int build,byte[] dex)throws Exception{
  String sha=Patch.hash(new ByteArrayInputStream(dex),null);Signature s=Signature.getInstance("SHA256withECDSA");s.initSign(secret);
  s.update(Patch.message(abi,build,sha).getBytes(StandardCharsets.US_ASCII));return new Patch(abi,build,sha,Patch.hex(s.sign()));
 }
 static File put(File dir,Patch p,byte[] dex)throws Exception{Patch.remove(dir);Files.write(new File(dir,Patch.DEX).toPath(),dex);Patch.write(new File(dir,Patch.INFO),p.text());return dir;}
 public static void main(String[] args)throws Exception{
  KeyPairGenerator g=KeyPairGenerator.getInstance("EC");g.initialize(new ECGenParameterSpec("secp256r1"));KeyPair pair=g.generateKeyPair();secret=pair.getPrivate();key=Patch.hex(pair.getPublic().getEncoded());
  byte[] dex="module".getBytes("UTF-8");Patch p=make(1,43,dex);
  for(int i=0;i<200;i++){Patch q=make(1,43+i,dex);Patch back=Patch.parse(q.text());check(back!=null&&back.signed(key),"signature survives text form");}
  check(!p.signed(),"another key is rejected by the built-in one");
  check(!new Patch(1,44,p.sha,p.sig).signed(key),"build is covered by the signature");
  check(!new Patch(2,43,p.sha,p.sig).signed(key),"abi is covered by the signature");
  check(!new Patch(1,43,Patch.hash(new ByteArrayInputStream("other".getBytes()),null),p.sig).signed(key),"dex is covered by the signature");
  check(Patch.parse(null)==null&&Patch.parse("")==null&&Patch.parse("0\n43\n\n")==null&&Patch.parse(p.text()+"\nx")==null,"broken info rejected");
  check(p.fits(1,42)&&!p.fits(1,43)&&!p.fits(1,44)&&!p.fits(2,42),"fits only a newer build with the same abi");
  File dir=Files.createTempDirectory("patch").toFile();
  check(Patch.choose(dir,1,42,true,key)==null,"no update, module from the APK");
  put(dir,p,dex);
  for(int i=1;i<=3;i++){check(Patch.choose(dir,1,42,true,key)!=null&&Patch.number(new File(dir,Patch.BOOTS))==i,"start "+i+" uses the update");check(Patch.choose(dir,1,42,false,key)!=null&&Patch.number(new File(dir,Patch.BOOTS))==i,"other processes do not count");}
  check(Patch.choose(dir,1,42,true,key)==null&&Patch.bad(dir)==43&&!new File(dir,Patch.INFO).exists(),"after three failed starts the update is off");
  put(dir,p,dex);for(int i=0;i<9;i++){check(Patch.choose(dir,1,42,true,key)!=null,"good starts keep the update");new File(dir,Patch.BOOTS).delete();}
  put(dir,p,"changed".getBytes());check(Patch.choose(dir,1,42,true,key)==null&&!new File(dir,Patch.DEX).exists(),"changed dex is refused and removed");
  put(dir,p,dex);check(Patch.choose(dir,1,43,true,key)==null&&!new File(dir,Patch.INFO).exists(),"a newer APK drops the old update");
  put(dir,p,dex);check(Patch.choose(dir,2,42,true,key)==null,"another abi is refused");
  put(dir,p,dex);check(Patch.choose(dir,1,42,true)==null,"built-in key refuses a foreign signature");
  boolean threw=false;File tmp=new File(dir,"d.tmp");Files.write(tmp.toPath(),dex);try{Patch.install(dir,tmp,p);}catch(IOException e){threw=true;}check(threw&&!new File(dir,Patch.INFO).exists(),"unsigned download is not installed");
  threw=false;try{Patch.hash(new InputStream(){public int read(){return 0;}public int read(byte[] b,int o,int n){return n;}},null);}catch(IOException e){threw=true;}check(threw,"endless download is stopped");
  String base="{\"build\":43,\"version\":\"v43\",\"apkUrl\":\"https://example.com/a.apk\"",more=",\"patchAbi\":1,\"patchSha256\":\""+p.sha+"\",\"patchSig\":\""+p.sig+"\",\"patchSize\":700000,\"patchUrl\":";
  Updater.Info i=Updater.parse(base+more+"\"https://github.com/bombarocket/fraxtok/releases/download/v43/module.gz\"}",42);
  check(i.patch!=null&&i.patch.build==43&&i.patch.signed(key)&&i.patchSize==700000,"light update read from version.json");
  check(Updater.parse(base+more+"\"https://example.com/module.gz\"}",42).patch==null,"other addresses ignored");
  check(Updater.parse(base+"}",42).patch==null,"old version.json still works");
  File[] left=dir.listFiles();if(left!=null)for(File f:left)f.delete();dir.delete();
  System.out.println("PASS: "+checks+" light update checks");
 }
}

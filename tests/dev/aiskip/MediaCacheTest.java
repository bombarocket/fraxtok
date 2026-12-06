package dev.aiskip;
import java.io.*;import java.nio.file.*;
public class MediaCacheTest {
 static int checks;static void check(boolean x,String why){checks++;if(!x)throw new AssertionError(why);}static File source(File root,int bytes)throws Exception{File f=File.createTempFile("complete-",".mp4",root);try(FileOutputStream out=new FileOutputStream(f)){out.write(new byte[bytes]);}return f;}
 public static void main(String[] args)throws Exception{File root=Files.createTempDirectory("aiskip-cache-test-").toFile();File dir=new File(root,"cache");MediaCache cache=new MediaCache(dir,100,2,60000);long now=System.currentTimeMillis();
  try{check(cache.acquire("missing",now)==null,"partial or missing download is never reused");MediaCache.Lease a=cache.keep("a",source(root,60),now);File first=a.file;a.close();MediaCache.Lease reused=cache.acquire("a",now+1);check(reused!=null&&reused.file.equals(first),"same video is reused after retry without another download");
   MediaCache.Lease b=cache.keep("b",source(root,60),now+2);check(first.isFile(),"active source cannot be evicted while a second video is added");b.close();check(!b.file.exists(),"overflow speculative file is deleted after use");reused.close();
   MediaCache.Lease c=cache.keep("c",source(root,30),now+3);c.close();MediaCache.Lease d=cache.keep("d",source(root,30),now+4);d.close();check(cache.acquire("a",now+5)==null,"oldest unpinned source is evicted at capacity");
   MediaCache.Lease active=cache.acquire("c",now+6);check(active!=null,"recent cache file remains available");cache.clear();check(active.file.isFile(),"clearing cache does not delete an active input");active.close();check(!active.file.exists(),"cleared active file is removed when released");
   MediaCache.Lease huge=cache.keep("huge",source(root,101),now+7);huge.close();check(!huge.file.exists(),"oversized input stays temporary");MediaCache.Lease exp=cache.keep("expired",source(root,10),now+8);exp.close();check(cache.acquire("expired",now+70000)==null,"expired sources are not reused");
  }finally{cache.clear();File[] temporary=root.listFiles();if(temporary!=null)for(File f:temporary)if(f.isFile())f.delete();dir.delete();root.delete();}System.out.println("PASS: "+checks+" media reuse checks");
 }
}

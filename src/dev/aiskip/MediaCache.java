package dev.aiskip;
import java.io.*;import java.security.MessageDigest;import java.util.*;
/** Only complete, validated files enter this bounded on-disk cache. Active files are pinned. */
public final class MediaCache {
 private final File directory;private final long maxBytes,ttl;private final int maxFiles;private final Map<File,Integer> pins=new HashMap<>();private final Set<File> discarded=new HashSet<>();
 public MediaCache(File dir,long bytes,int files,long lifetime)throws IOException{directory=dir;maxBytes=bytes;maxFiles=files;ttl=lifetime;if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Media cache directory unavailable");}
 private File path(String key)throws Exception{StringBuilder name=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(key.getBytes("UTF-8")))name.append(String.format(Locale.US,"%02x",b));return new File(directory,name+".mp4");}
 private List<File> entries(){List<File> files=new ArrayList<>();File[] all=directory.listFiles();if(all!=null)for(File f:all)if(f.isFile()&&f.getName().matches("[a-f0-9]{64}\\.mp4"))files.add(f);return files;}
 private void prune(long now){List<File> files=entries();for(Iterator<File> it=files.iterator();it.hasNext();){File f=it.next();if(!pins.containsKey(f)&&(discarded.contains(f)||now-f.lastModified()>ttl)){f.delete();discarded.remove(f);it.remove();}}
  Collections.sort(files,Comparator.comparingLong(File::lastModified));long size=0;for(File f:files)size+=f.length();int count=files.size();for(File f:files)if((size>maxBytes||count>maxFiles)&&!pins.containsKey(f)){long length=f.length();if(f.delete()){size-=length;count--;}}
 }
 private Lease pin(File file){pins.put(file,pins.getOrDefault(file,0)+1);return new Lease(file,true);}
 public synchronized Lease acquire(String key,long now)throws Exception{prune(now);File f=path(key);if(discarded.contains(f)||!f.isFile()||f.length()==0||f.length()>maxBytes||now-f.lastModified()>ttl)return null;f.setLastModified(now);return pin(f);}
 public synchronized Lease keep(String key,File source,long now)throws Exception{
  prune(now);File destination=path(key);if(source.length()==0||source.length()>maxBytes||pins.containsKey(destination))return new Lease(source,false);
  if(destination.isFile()&&!destination.delete())return new Lease(source,false);
  if(!source.renameTo(destination))return new Lease(source,false);destination.setLastModified(now);discarded.remove(destination);Lease lease=pin(destination);prune(now);
  long total=0;for(File f:entries())total+=f.length();if(total>maxBytes||entries().size()>maxFiles)discarded.add(destination);return lease;
 }
 public synchronized void clear(){for(File f:entries())if(pins.containsKey(f))discarded.add(f);else f.delete();}
 public final class Lease implements AutoCloseable {
  public final File file;private final boolean retained;private boolean closed;
  private Lease(File f,boolean keep){file=f;retained=keep;}
  public void close(){synchronized(MediaCache.this){if(closed)return;closed=true;if(!retained){file.delete();return;}int count=pins.getOrDefault(file,1)-1;if(count>0)pins.put(file,count);else pins.remove(file);prune(System.currentTimeMillis());}}
 }
}

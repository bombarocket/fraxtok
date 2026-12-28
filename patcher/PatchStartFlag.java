import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.zip.Adler32;

/**
 * Two background tasks of TikTok wait at start in an empty loop for the static long X.02mk.LJIIL. The field is not
 * volatile, so compiled code may read it once and then loop forever, using up to two cores until the app is killed.
 * This marks the field volatile. One byte changes, then the checksums; nothing in the file moves.
 */
public final class PatchStartFlag {
 private static final String CLASS="LX/02mk;",FIELD="LJIIL";
 private static ByteBuffer d;private static int p;
 private static int uleb(){int r=0,s=0,b;do{b=d.get(p++)&255;r|=(b&127)<<s;s+=7;}while(b>127);return r;}
 private static String string(int i){p=d.getInt(d.getInt(0x3c)+4*i);uleb();int from=p;while(d.get(p)!=0)p++;return new String(d.array(),from,p-from,StandardCharsets.UTF_8);}
 private static String type(int i){return string(d.getInt(d.getInt(0x44)+4*i));}
 public static void main(String[] a)throws Exception{
  byte[] file=Files.readAllBytes(Paths.get(a[0]));d=ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
  int fields=d.getInt(0x54),count=d.getInt(0x60),classes=d.getInt(0x64),hits=0;
  for(int i=0;i<count;i++){
   if(!type(d.getInt(classes+32*i)).equals(CLASS))continue;
   p=d.getInt(classes+32*i+24);int statics=uleb();uleb();uleb();uleb();
   for(int k=0,index=0;k<statics;k++){
    index+=uleb();int at=p,flags=uleb(),next=p,item=fields+8*index;
    if(string(d.getInt(item+4)).equals(FIELD)&&type(d.getShort(item+2)&0xffff).equals("J")){
     if(flags!=9||next!=at+1)throw new IllegalStateException("Unexpected flags "+flags);
     file[at]=0x49;hits++;
    }
    p=next;
   }
  }
  if(hits!=1)throw new IllegalStateException("Start flag not found: "+hits);
  MessageDigest sha=MessageDigest.getInstance("SHA-1");sha.update(file,32,file.length-32);System.arraycopy(sha.digest(),0,file,12,20);
  Adler32 sum=new Adler32();sum.update(file,12,file.length-12);d.putInt(8,(int)sum.getValue());
  Files.write(Paths.get(a[1]),file);System.out.println("Start flag is volatile");
 }
}

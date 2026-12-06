package dev.aiskip;
import java.io.IOException;import java.nio.ByteBuffer;import java.nio.channels.*;
import dev.aiskip.mp4parser.BoxParser;import dev.aiskip.mp4parser.ParsableBox;

/**
 * Replaces the parser's MediaDataBox, which copied the whole mdat payload into a cache-dir temp file
 * that was only removed by deleteOnExit (never on Android: 50+ MB leaked per analysed clip).
 * Samples are read from the source file through RandomAccessSource, so the payload is simply skipped.
 */
public final class SkipMediaDataBox implements ParsableBox {
 private long headerSize,contentSize;
 public SkipMediaDataBox(){}
 public String getType(){return "mdat";}
 public long getSize(){return headerSize+contentSize;}
 public void getBox(WritableByteChannel out)throws IOException{throw new IOException("Skipped mdat payload cannot be rewritten");}
 public void parse(ReadableByteChannel source,ByteBuffer header,long size,BoxParser parser)throws IOException{
  headerSize=header.limit();contentSize=size;
  if(source instanceof FileChannel){FileChannel file=(FileChannel)source;file.position(file.position()+size);return;}
  ByteBuffer discard=ByteBuffer.allocate(64*1024);long left=size;
  while(left>0){discard.clear();if(left<discard.capacity())discard.limit((int)left);int n=source.read(discard);if(n<0)throw new IOException("Truncated mdat");left-=n;}
 }
}

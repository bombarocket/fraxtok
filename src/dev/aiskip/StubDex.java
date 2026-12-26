package dev.aiskip;
import java.io.*;import java.nio.*;import java.util.*;

/**
 * Writes a small dex with typed hook stubs for one method shape that stubs.dex does not have (see HookStubs).
 * Class dev.aiskip.stub.S_shape: fields C (HookCall[]) and mark (Object); hN packs its arguments into Object[] and
 * calls C[N]; bN is the slot for the original method.
 */
final class StubDex {
 static final int MAX=9;
 private static final String OBJECT="Ljava/lang/Object;",ARRAY="[Ljava/lang/Object;",CALL="Ldev/aiskip/HookCall;",CALLS="[Ldev/aiskip/HookCall;";
 private final TreeSet<String> strings=new TreeSet<>();private final List<String> string=new ArrayList<>(),type=new ArrayList<>();
 private final TreeSet<String> types=new TreeSet<>();
 private final TreeMap<String,String[]> protos=new TreeMap<>();private final List<String> proto=new ArrayList<>();
 private final TreeMap<String,String[]> methods=new TreeMap<>();private final List<String> method=new ArrayList<>();
 private StubDex(){}

 private static String type(char c){return c=='L'?OBJECT:String.valueOf(c);}
 private static String box(char c){return c=='I'?"Ljava/lang/Integer;":c=='J'?"Ljava/lang/Long;":c=='F'?"Ljava/lang/Float;":"Ljava/lang/Double;";}
 private static boolean wide(char c){return c=='J'||c=='D';}
 private static String key(int... order){StringBuilder s=new StringBuilder();for(int i:order)s.append((char)(i+1));return s.toString();}
 private void type(String t){types.add(t);strings.add(t);}
 /** ret, then parameters. */
 private static String[] sig(String ret,String... params){String[] s=new String[params.length+1];s[0]=ret;System.arraycopy(params,0,s,1,params.length);return s;}
 private static String shorty(String[] sig){StringBuilder s=new StringBuilder();for(String t:sig)s.append(t.length()>1?'L':t.charAt(0));return s.toString();}
 private String protoKey(String[] sig){int[] o=new int[sig.length];for(int i=0;i<o.length;i++)o[i]=type.indexOf(sig[i]);return key(o);}
 private String methodKey(String owner,String name,String[] sig){return key(type.indexOf(owner),string.indexOf(name),proto.indexOf(protoKey(sig)));}

 static byte[] build(String shape,int count){
  if(!shape.matches("[VLIJFD]_[LIJFD]*")||count<1||count>MAX)throw new IllegalArgumentException(shape+" "+count);
  return new StubDex().write(shape,count);
 }
 private byte[] write(String shape,int count){
  char ret=shape.charAt(0);char[] params=shape.substring(2).toCharArray();int ins=0;for(char c:params)ins+=wide(c)?2:1;
  if(ins>240)throw new IllegalArgumentException(shape);
  String self="Ldev/aiskip/stub/S_"+shape+";",run=String.valueOf(Character.toLowerCase(ret));
  String[] stub=new String[params.length+1];stub[0]=type(ret);for(int i=0;i<params.length;i++)stub[i+1]=type(params[i]);
  String[] call=sig(type(ret),ARRAY);
  List<Object[]> used=new ArrayList<>();used.add(new Object[]{CALL,run,call});
  for(char c:new char[]{'I','J','F','D'})if(shape.indexOf(c,2)>0)used.add(new Object[]{box(c),"valueOf",sig(box(c),type(c))});
  for(int n=0;n<count;n++){used.add(new Object[]{self,"b"+n,stub});used.add(new Object[]{self,"h"+n,stub});}
  type(self);type(OBJECT);type(ARRAY);type(CALL);type(CALLS);strings.add("C");strings.add("mark");
  for(Object[] m:used){type((String)m[0]);strings.add((String)m[1]);String[] s=(String[])m[2];strings.add(shorty(s));for(String t:s)type(t);}
  string.addAll(strings);type.addAll(types);// Everything is ASCII, so the natural order is the dex order.
  for(Object[] m:used)protos.put(protoKey((String[])m[2]),(String[])m[2]);proto.addAll(protos.keySet());
  for(Object[] m:used)methods.put(methodKey((String)m[0],(String)m[1],(String[])m[2]),new String[]{(String)m[0],(String)m[1],protoKey((String[])m[2])});method.addAll(methods.keySet());

  int stringAt=0x70,typeAt=stringAt+4*string.size(),protoAt=typeAt+4*type.size(),fieldAt=protoAt+12*proto.size(),methodAt=fieldAt+16,classAt=methodAt+8*method.size(),dataAt=classAt+32;
  ByteBuffer out=ByteBuffer.allocate(dataAt+4096+count*(256+32*params.length)).order(ByteOrder.LITTLE_ENDIAN);
  // Data section: code, parameter lists, strings, class data, map.
  out.position(dataAt);int[] hooks=new int[count],slots=new int[count];
  for(int n=0;n<count;n++){hooks[n]=code(out,4+ins,ins,2,stubCode(n,ret,params,self,run,call));slots[n]=code(out,1+ins,ins,0,new int[]{0x0012,0x0027});}
  Map<String,Integer> lists=new HashMap<>();int listsAt=0;
  for(Map.Entry<String,String[]> p:protos.entrySet()){String[] s=p.getValue();if(s.length<2)continue;align(out);if(lists.isEmpty())listsAt=out.position();lists.put(p.getKey(),out.position());out.putInt(s.length-1);for(int i=1;i<s.length;i++)out.putShort((short)type.indexOf(s[i]));}
  int[] text=new int[string.size()];int textAt=out.position();
  for(int i=0;i<text.length;i++){text[i]=out.position();String s=string.get(i);leb(out,s.length());for(int k=0;k<s.length();k++)out.put((byte)s.charAt(k));out.put((byte)0);}
  int classData=out.position();leb(out,2);leb(out,0);leb(out,2*count);leb(out,0);leb(out,0);leb(out,9);leb(out,1);leb(out,9);
  int last=0;for(int k=0;k<2;k++)for(int n=0;n<count;n++){int id=method.indexOf(methodKey(self,(k==0?"b":"h")+n,stub));leb(out,id-last);last=id;leb(out,9);leb(out,(k==0?slots:hooks)[n]);}
  align(out);int mapAt=out.position();
  int[][] map={{0,1,0},{1,string.size(),stringAt},{2,type.size(),typeAt},{3,proto.size(),protoAt},{4,2,fieldAt},{5,method.size(),methodAt},{6,1,classAt},{0x2001,2*count,hooks[0]},{0x1001,lists.size(),listsAt},{0x2002,string.size(),textAt},{0x2000,1,classData},{0x1000,1,mapAt}};
  out.putInt(map.length);for(int[] m:map){out.putShort((short)m[0]);out.putShort((short)0);out.putInt(m[1]);out.putInt(m[2]);}
  int size=out.position();
  // Tables.
  out.position(stringAt);for(int at:text)out.putInt(at);
  for(String t:type)out.putInt(string.indexOf(t));
  for(Map.Entry<String,String[]> p:protos.entrySet()){String[] s=p.getValue();out.putInt(string.indexOf(shorty(s)));out.putInt(type.indexOf(s[0]));Integer at=lists.get(p.getKey());out.putInt(at==null?0:at);}
  for(String[] f:new String[][]{{"C",CALLS},{"mark",OBJECT}}){out.putShort((short)type.indexOf(self));out.putShort((short)type.indexOf(f[1]));out.putInt(string.indexOf(f[0]));}
  for(String[] m:methods.values()){out.putShort((short)type.indexOf(m[0]));out.putShort((short)proto.indexOf(m[2]));out.putInt(string.indexOf(m[1]));}
  for(int v:new int[]{type.indexOf(self),0x11,type.indexOf(OBJECT),0,-1,0,classData,0})out.putInt(v);
  // Header.
  out.position(0);out.put(new byte[]{'d','e','x','\n','0','3','5',0});out.position(32);
  for(int v:new int[]{size,0x70,0x12345678,0,0,mapAt,string.size(),stringAt,type.size(),typeAt,proto.size(),protoAt,2,fieldAt,method.size(),methodAt,1,classAt,size-dataAt,dataAt})out.putInt(v);
  byte[] dex=Arrays.copyOf(out.array(),size);
  try{java.security.MessageDigest sha=java.security.MessageDigest.getInstance("SHA-1");sha.update(dex,32,size-32);System.arraycopy(sha.digest(),0,dex,12,20);}catch(java.security.GeneralSecurityException e){throw new IllegalStateException(e);}
  java.util.zip.Adler32 sum=new java.util.zip.Adler32();sum.update(dex,12,size-12);ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN).putInt(8,(int)sum.getValue());
  return dex;
 }
 private int[] stubCode(int n,char ret,char[] params,String self,String run,String[] call){
  List<Integer> c=new ArrayList<>();int p=4;
  add(c,0x0062,0);                                             // sget-object v0, C (field 0)
  add(c,0x0213,n);add(c,0x0046,0x0200);                        // v0 = v0[n]
  add(c,0x0213,params.length);add(c,0x2123,type.indexOf(ARRAY));// v1 = new Object[count]
  for(int i=0;i<params.length;i++){char t=params[i];
   if(t=='L')add(c,0x0308,p);                                  // move-object/from16 v3, vP
   else{add(c,0x0077|(wide(t)?2:1)<<8,method.indexOf(methodKey(box(t),"valueOf",sig(box(t),type(t)))),p);add(c,0x030c);}
   add(c,0x0213,i);add(c,0x034d,0x0201);                       // v1[i] = v3
   p+=wide(t)?2:1;
  }
  add(c,0x206e,method.indexOf(methodKey(CALL,run,call)),0x0010);// v0.run(v1)
  if(ret=='V')add(c,0x000e);else if(ret=='L')add(c,0x000c,0x0011);else if(wide(ret))add(c,0x000b,0x0010);else add(c,0x000a,0x000f);
  int[] out=new int[c.size()];for(int i=0;i<out.length;i++)out[i]=c.get(i);return out;
 }
 private static void add(List<Integer> c,int... units){for(int u:units)c.add(u);}
 private static int code(ByteBuffer out,int regs,int ins,int outs,int[] units){
  align(out);int at=out.position();out.putShort((short)regs);out.putShort((short)ins);out.putShort((short)outs);out.putShort((short)0);out.putInt(0);out.putInt(units.length);for(int u:units)out.putShort((short)u);return at;
 }
 private static void align(ByteBuffer out){while((out.position()&3)!=0)out.put((byte)0);}
 private static void leb(ByteBuffer out,int v){while(v>>>7!=0){out.put((byte)(v&0x7f|0x80));v>>>=7;}out.put((byte)v);}
}

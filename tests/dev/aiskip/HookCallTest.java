package dev.aiskip;
import java.lang.reflect.*;import java.util.*;
public final class HookCallTest {
 static int n;static void check(boolean ok,String what){n++;if(!ok)throw new AssertionError(what);}
 static class T {T(String s,int i){} static long a(boolean z,byte b,char c,short s,int i,long j,float f,double d,Object o){return 0;} Object[] b(int[] x){return null;} void c(){} boolean d(){return true;}}
 static Method m(String name){for(Method x:T.class.getDeclaredMethods())if(x.getName().equals(name))return x;throw new AssertionError(name);}
 public static void main(String[] x)throws Exception{
  check(HookCall.shape(m("a")).equals("J_IIIIIJFDL"),"static with every kind");check(HookCall.shape(m("b")).equals("L_LL"),"arrays are references");
  check(HookCall.shape(m("c")).equals("V_L"),"this is the first argument");check(HookCall.shape(m("d")).equals("I_L"),"boolean returns as int");
  check(HookCall.shape(T.class.getDeclaredConstructor(String.class,int.class)).equals("V_LLI"),"constructor");
  Object[] args={1,-3,(int)'я',-300,7,5L,1f,2d,"o"};char[] k=HookCall.kinds(HookCall.types(m("a")),0);HookCall.rebox(k,args);
  check(Arrays.equals(args,new Object[]{true,(byte)-3,'я',(short)-300,7,5L,1f,2d,"o"}),"small types boxed back "+Arrays.toString(args));
  check(HookCall.kinds(new Class<?>[]{int.class,Object.class},1)==null,"nothing to box back");
  char[] shifted=HookCall.kinds(new Class<?>[]{boolean.class},1);check(shifted.length==2&&shifted[0]==0&&shifted[1]=='Z',"this shifts arguments");
  check(HookCall.toInt(true)==1&&HookCall.toInt(false)==0&&HookCall.toInt('a')==97&&HookCall.toInt((byte)-5)==-5&&HookCall.toInt(null)==0,"small results");
  Set<String> seen=new HashSet<>();for(String line:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("work/native-runtime/stubs/shapes.txt"))){if(line.isEmpty())continue;check(line.matches("[VLIJFD]_[LIJFD]*:\\d+")&&seen.add(line.split(":")[0]),"shapes.txt "+line);}
  // The runtime writer: dexlib2 is not on this classpath, so check the layout basics here and the rest on a device.
  for(String shape:new String[]{"V_","L_LLLIIIIILLILLL","D_LDILI","J_LIJLI","F_LFIILI"})for(int count:new int[]{1,StubDex.MAX}){
   byte[] dex=StubDex.build(shape,count);java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(dex).order(java.nio.ByteOrder.LITTLE_ENDIAN);
   check(b.getInt(32)==dex.length&&b.getInt(104)+b.getInt(108)==dex.length,"dex size "+shape);java.util.zip.Adler32 sum=new java.util.zip.Adler32();sum.update(dex,12,dex.length-12);check(b.getInt(8)==(int)sum.getValue(),"dex checksum "+shape);
  }
  try{StubDex.build("X_L",1);check(false,"bad shape accepted");}catch(IllegalArgumentException expected){n++;}
  System.out.println("HookCall: "+n+" checks passed");
 }
}

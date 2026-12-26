package dev.aiskip;
import java.lang.reflect.*;import java.util.*;import top.canyie.pine.Pine;

/** One hooked method. The typed stubs call it with all arguments, "this" first for instance methods. */
public final class HookCall {
 private final Pine.HookRecord record;private final boolean fixed;private final char[] kinds;
 HookCall(Pine.HookRecord record){
  this.record=record;fixed=Modifier.isStatic(record.target.getModifiers());kinds=kinds(types(record.target),fixed?0:1);
 }
 static Class<?>[] types(Member m){return m instanceof Method?((Method)m).getParameterTypes():((Constructor<?>)m).getParameterTypes();}
 /** Stubs carry boolean, byte, char and short as int: which arguments have to be boxed back, or null. */
 static char[] kinds(Class<?>[] types,int shift){
  char[] k=new char[types.length+shift];boolean any=false;
  for(int i=0;i<types.length;i++){Class<?> t=types[i];char c=t==boolean.class?'Z':t==byte.class?'B':t==char.class?'C':t==short.class?'S':0;k[i+shift]=c;any|=c!=0;}
  return any?k:null;
 }
 static void rebox(char[] k,Object[] args){
  if(k!=null)for(int i=0;i<k.length;i++){char c=k[i];if(c==0)continue;int v=(Integer)args[i];args[i]=c=='Z'?(Object)(v!=0):c=='B'?(Object)(byte)v:c=='C'?(Object)(char)v:(Object)(short)v;}
 }
 private Object call(Object[] args)throws Throwable{
  rebox(kinds,args);
  // Another thread can get here a moment before the hook is fully set up and the original method is known.
  for(int i=0;record.backup==null&&i<2000;i++)Thread.sleep(1);
  return fixed?Pine.handleCall(record,null,args):Pine.handleCall(record,args[0],Arrays.copyOfRange(args,1,args.length));
 }
 public void v(Object[] args)throws Throwable{call(args);}
 public Object l(Object[] args)throws Throwable{return call(args);}
 public int i(Object[] args)throws Throwable{return toInt(call(args));}
 public long j(Object[] args)throws Throwable{Object r=call(args);return r==null?0:((Number)r).longValue();}
 public float f(Object[] args)throws Throwable{Object r=call(args);return r==null?0:((Number)r).floatValue();}
 public double d(Object[] args)throws Throwable{Object r=call(args);return r==null?0:((Number)r).doubleValue();}
 static int toInt(Object r){return r==null?0:r instanceof Boolean?((Boolean)r?1:0):r instanceof Character?(Character)r:((Number)r).intValue();}

 /** Same shape names as in work/native-runtime/stubs/gen_stubs.py. */
 static String shape(Member m){
  StringBuilder s=new StringBuilder();s.append(letter(m instanceof Method?((Method)m).getReturnType():void.class)).append('_');
  if(!Modifier.isStatic(m.getModifiers()))s.append('L');for(Class<?> t:types(m))s.append(letter(t));return s.toString();
 }
 private static char letter(Class<?> t){return !t.isPrimitive()?'L':t==void.class?'V':t==long.class?'J':t==float.class?'F':t==double.class?'D':'I';}
}

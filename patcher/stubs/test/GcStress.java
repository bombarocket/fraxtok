package dev.aiskip;
import java.lang.reflect.*;import java.nio.file.*;import java.util.concurrent.atomic.*;import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;
/** On a device: app_process with old|new, seconds. Hooked calls while the collector moves everything. */
public final class GcStress {
 static final class Box {final int tag;Box(int t){tag=t;}}
 public static class Target {
  int base=7;
  public static long stat(Box a,Box b,boolean on,long w,double d,char c,byte neg,float f,Box late,String s){return a.tag*3L+b.tag+(on?1:0)+w+(long)d+c+neg+(long)f+late.tag+s.length();}
  public Box inst(Box a,Box b){return a.tag+base==b.tag?a:null;}
  public boolean flag(Object o){return ((Box)o).tag%2==0;}
  public static double odd(double a,Box x,int b,Box y,long c,float d,Box z,Object[] w,boolean e,Box u,double g,Box v){return a+x.tag+b+y.tag+c+d+z.tag+w.length+(e?1:0)+u.tag+g+v.tag;}
  public static Box pick1(Box a){return a;} public static Box pick2(Box a){return a;} public static Box pick3(Box a){return a;} public static Box pick4(Box a){return a;}
  public float half(float a,Box b,byte c){return a+b.tag%100+c;}
  int made;public Target(){}
  public Target(Box a,int n){made=a.tag+n;}
 }
 static final AtomicLong calls=new AtomicLong(),bad=new AtomicLong(),hooked=new AtomicLong();static volatile Object sink;static volatile boolean stop;
 static void hook(final Member m)throws Exception{
  Pine.hook(m,new MethodHook(){@Override public void beforeCall(Pine.CallFrame fr){hooked.incrementAndGet();sink=new byte[256];
    try{fr.setResult(Pine.invokeOriginalMethod(m,fr.thisObject,fr.args));}catch(InvocationTargetException e){fr.setThrowable(e.getCause());}catch(Throwable e){fr.setThrowable(e);}}});
 }
 public static void main(String[] a)throws Exception{
  boolean typed=a[0].equals("new");int seconds=Integer.parseInt(a[1]);
  PineConfig.debug=false;PineConfig.debuggable=false;PineConfig.libLoader=()->System.load(a[2]+"/libpine.so");
  top.canyie.pine.enhances.PineEnhances.libLoader=()->System.load(a[2]+"/libpine-enhances.so");
  Pine.ensureInitialized();if(typed)HookStubs.install(Files.readAllBytes(Paths.get(a[2],"stubs.dex")));System.out.println("delay hooks "+top.canyie.pine.enhances.PineEnhances.enableDelayHook());
  Method stat=null,inst=null,flag=null;for(Method m:Target.class.getDeclaredMethods()){if(m.getName().equals("stat"))stat=m;if(m.getName().equals("inst"))inst=m;if(m.getName().equals("flag"))flag=m;}
  hook(stat);hook(inst);hook(flag);for(Method m:Target.class.getDeclaredMethods())if(m.getName().startsWith("pick")||m.getName().equals("odd")||m.getName().equals("half"))hook(m);
  hook(Target.class.getConstructor(Box.class,int.class));
  Thread[] t=new Thread[5];
  for(int i=0;i<3;i++){final int id=i;t[i]=new Thread(()->{int n=id*1000;java.util.ArrayList<Object> keep=new java.util.ArrayList<>();while(!stop){n=(n+1)&0xfffff;
    try{Box x=new Box(n),y=new Box(n+7),z=new Box(n+1);keep.add(x);if(keep.size()>4000)keep.clear();
     long want=n*3L+(n+7)+1+(1L<<33)+5+'q'-9+2+(n+1)+3;long got=Target.stat(x,y,true,1L<<33,5.5,'q',(byte)-9,2.5f,z,"abc");if(got!=want){bad.incrementAndGet();System.out.println("stat "+got+" want "+want);}
     Target q=new Target(x,5);if(q.made!=n+5){bad.incrementAndGet();System.out.println("ctor "+q.made);}q.base=7;if(q.inst(x,y)!=x){bad.incrementAndGet();System.out.println("inst");}
     double od=Target.odd(1.5,x,-4,y,6L,2.5f,z,new Object[3],true,x,.5,y);if(od!=1.5+n-4+(n+7)+6+2.5+(n+1)+3+1+n+.5+(n+7)){bad.incrementAndGet();System.out.println("odd "+od);}
     if(Target.pick1(x)!=x||Target.pick2(y)!=y||Target.pick3(z)!=z||Target.pick4(x)!=x){bad.incrementAndGet();System.out.println("pick");}
     if(q.half(1.5f,x,(byte)-3)!=n%100-1.5f){bad.incrementAndGet();System.out.println("half");}
     if(q.flag(x)!=(n%2==0)){bad.incrementAndGet();System.out.println("flag");}calls.addAndGet(10);
    }catch(Throwable e){if(bad.incrementAndGet()<4)e.printStackTrace(System.out);}}});}
  t[3]=new Thread(()->{while(!stop)Runtime.getRuntime().gc();});
  t[4]=new Thread(()->{Object[] junk=new Object[2000];int n=0;while(!stop){junk[n++%junk.length]=new byte[(n%64)*32];}});
  for(Thread x:t)x.start();Thread.sleep(seconds*1000L);stop=true;for(Thread x:t)x.join(5000);
  System.out.println((typed?"new":"old")+" ("+HookStubs.counts()+"): calls "+calls+" hooked "+hooked+" bad "+bad+(calls.get()==hooked.get()?"":" (some calls passed without the hook)"));System.exit(bad.get()==0?0:1);
 }
}

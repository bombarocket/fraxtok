import java.io.*;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.reference.*;
import org.jf.dexlib2.builder.*;
import org.jf.dexlib2.builder.instruction.*;
import org.jf.dexlib2.dexbacked.*;
import org.jf.dexlib2.writer.pool.*;
public final class PatchDex {
 public static void main(String[] args) throws Exception {
  DexBackedDexFile dex;
  try(InputStream in=new BufferedInputStream(new FileInputStream(args[0]))){dex=DexBackedDexFile.fromInputStream(Opcodes.forApi(30),in);}
  List<ClassDef> classes=new ArrayList<>(); int changed=0;
  for(ClassDef c:dex.getClasses()){
   List<Method> methods=new ArrayList<>(); boolean touched=false;
   for(Method m:c.getMethods()){
    String hook=null; List<String> types=null; int words=0;String owner="Ldev/aiskip/Bridge;";boolean atReturn=false;
    if(c.getType().equals("Lcom/windukk/stable/StableBootstrap;")&&m.getName().equals("start")&&m.getParameterTypes().size()==2){hook="init";types=Arrays.asList("Landroid/app/Application;","Landroid/content/Context;");words=2;}
    if(c.getType().equals("Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;")&&m.getName().equals("getItems")&&m.getParameterTypes().size()==0){hook="onFeed";types=Arrays.asList("Ljava/lang/Object;");words=1;}
    if(c.getType().equals("Lcom/ss/android/ugc/aweme/feed/controller/PlayerController;")&&m.getName().equals("onPlayProgressChange")&&m.getParameterTypes().toString().equals("[Ljava/lang/String;, J, J]")){hook="onProgress";types=Arrays.asList("Ljava/lang/Object;","Ljava/lang/String;","J","J");words=6;}
    if(c.getType().equals("Lcom/ss/android/ugc/aweme/feed/assem/progressbar/VideoProgressBarAssem;")&&m.getName().equals("onViewCreated")&&m.getParameterTypes().toString().equals("[Landroid/view/View;]")){owner="Ldev/aiskip/Timeline;";hook="attach";types=Arrays.asList("Ljava/lang/Object;","Landroid/view/View;");words=2;}
    if(c.getType().equals("Lcom/ss/android/ugc/aweme/feed/assem/progressbar/VideoProgressBarAssem;")&&(m.getName().equals("A4")||m.getName().equals("l4"))&&m.getParameterTypes().toString().equals("[Ljava/lang/Object;]")){owner="Ldev/aiskip/Timeline;";hook="bind";types=Arrays.asList("Ljava/lang/Object;","Ljava/lang/Object;");words=2;}
    if(hook!=null){
     MutableMethodImplementation impl=new MutableMethodImplementation(m.getImplementation());
     int start=impl.getRegisterCount()-words;
     ImmutableMethodReference ref=new ImmutableMethodReference(owner,hook,types,"V");
     if(atReturn){for(int i=impl.getInstructions().size()-1;i>=0;i--)if(impl.getInstructions().get(i).getOpcode()==Opcode.RETURN_VOID){impl.replaceInstruction(i,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,start,words,ref));impl.addInstruction(i+1,new BuilderInstruction10x(Opcode.RETURN_VOID));}}
     else impl.addInstruction(0,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,start,words,ref));
     methods.add(new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),impl));
     changed++;touched=true;System.out.println(c.getType()+"->"+m.getName()+" -> "+hook+" registers "+impl.getRegisterCount());
    }else methods.add(m);
   }
   classes.add(touched?new ImmutableClassDef(c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),methods):c);
  }
  int expected=(args[0].endsWith("classes5.dex")||args[0].endsWith("classes3.dex"))?2:1;
  if(changed!=expected)throw new IllegalStateException("Expected "+expected+" hooks for "+args[0]+", got "+changed);
  DexPool.writeTo(args[1],new ImmutableDexFile(dex.getOpcodes(),classes));
 }
}

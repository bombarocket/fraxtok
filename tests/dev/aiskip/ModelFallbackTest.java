package dev.aiskip;
import java.util.*;
public class ModelFallbackTest {
 static int checks;static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args)throws Exception{
  List<String> called=new ArrayList<>();
  ModelFallback.Outcome<String> empty=ModelFallback.run("gemini-3.1-flash-lite",true,m->{called.add(m);return "[]";});
  check(empty.value.equals("[]")&&called.size()==1,"no-ad result costs one call");called.clear();
  ModelFallback.Outcome<String> backup=ModelFallback.run("gemini-3.1-flash-lite",true,m->{called.add(m);if(m.contains("lite"))throw new ModelFallback.Failure(429,"limit",true);return "ok";});
  check(backup.model.equals("gemini-3.5-flash")&&called.size()==3,"quota failure selects Flash 3.5");called.clear();
  ModelFallback.Outcome<String> third=ModelFallback.run("gemini-3.1-flash-lite",true,m->{called.add(m);if(!m.equals("gemini-3-flash-preview"))throw new ModelFallback.Failure(503,"busy",true);return "ok";});
  check(third.model.equals("gemini-3-flash-preview")&&called.size()==7,"second backup is bounded");called.clear();
  try{ModelFallback.run("gemini-3.1-flash-lite",true,m->{called.add(m);throw new ModelFallback.Failure(401,"key",false);});throw new AssertionError();}catch(ModelFallback.Failure e){check(called.size()==1,"invalid key is not sent to all models");}called.clear();
  try{ModelFallback.run("gemini-3.1-flash-lite",true,m->{called.add(m);throw new ModelFallback.Failure(-1,"daily app cap",false);});throw new AssertionError();}catch(ModelFallback.Failure e){check(called.size()==1,"fallback cannot bypass global app budget");}called.clear();
  try{ModelFallback.run("gemini-3.1-flash-lite",false,m->{called.add(m);throw new ModelFallback.Failure(503,"busy",true);});throw new AssertionError();}catch(ModelFallback.Failure e){check(called.size()==1,"manual mode never rotates models");}
  called.clear();try{ModelFallback.run("gemini-3.1-flash-lite",true,m->{called.add(m);throw new java.net.SocketException("Socket closed");});throw new AssertionError();}catch(java.net.SocketException e){check(called.size()==1,"unknown network outcome must not spend another model quota");}
  check(FreeModels.order("gemini-3.1-pro-preview",false).isEmpty(),"paid or zero-quota choice is rejected");
  check(FreeModels.order("unknown",true).size()==7,"automatic list contains only approved free choices");
  System.out.println("PASS: "+checks+" automatic model checks (no API requests)");
 }
}

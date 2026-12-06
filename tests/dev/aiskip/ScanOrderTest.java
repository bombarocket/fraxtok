package dev.aiskip;
import java.util.*;
public class ScanOrderTest {
 static int checks;static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  check(ScanOrder.count(148.24,36,32)==5,"all windows cover long video");check(ScanOrder.count(36,36,32)==1,"exact short video has one window");check(ScanOrder.count(68,36,32)==2,"overlap does not create redundant trailing request");
  Set<Integer> done=new HashSet<>();check(ScanOrder.next(5,32,100000,done)==3,"seek prefers current neighborhood");done.add(3);check(ScanOrder.next(5,32,100000,done)==4,"future window follows playback");done.add(4);check(ScanOrder.next(5,32,100000,done)==0,"earlier unchecked windows remain pending");
  done.clear();done.add(0);check(ScanOrder.next(5,32,140000,done)==4,"new seek jumps ahead of old sequential queue");done.add(4);check(ScanOrder.next(5,32,40000,done)==1,"backward seek gets its own neighborhood");
  for(int i=0;i<5;i++)done.add(i);check(ScanOrder.next(5,32,0,done)==-1,"finished windows are never requested again");check(ScanOrder.next(5,32,-1000,new HashSet<Integer>())==0,"negative position is clamped");System.out.println("PASS: "+checks+" seek scheduling checks");
 }
}

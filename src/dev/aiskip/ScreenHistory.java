package dev.aiskip;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Merge consecutive bottom-to-top viewports. Equal message text is never a unique id.
 * View references are kept only for the immediately preceding viewport. */
final class ScreenHistory {
 static final int LIMIT=100000, MAX_CHARS=10000000;
 /** No visible spinner is not evidence of a finished request. Allow a quiet interval
  * after the last list change, but bound a stalled or continuously animating header. */
 static final class Edge {
  static final long QUIET_MS=10000, MAX_MS=30000;
  private long since=-1,changed;
  private int count=-1;
  private boolean loading;
  void reset(){since=-1;count=-1;loading=false;}
  String poll(long now,int rows,boolean busy,boolean moved){
   if(since<0||moved)since=changed=now;
   if((rows>=0&&rows!=count)||busy!=loading)changed=now;
   if(rows>=0)count=rows;
   loading=busy;
   if(!busy&&now-changed>=QUIET_MS)return "edge";
   if(now-since>=MAX_MS)return "loading";
   return null;
  }
 }
 static final class Cell {
  final Object view;
  final int pos,top;
  final String text,side;
  Cell(Object v,int p,int y,String message,String edge){view=v;pos=p;top=y;text=message;side=edge;}
  boolean same(Cell c){return side.equals(c.side)&&text.equals(c.text);}
  boolean date(){return "center".equals(side)&&DATE.matcher(text.trim()).matches();}
 }
 private static final java.util.regex.Pattern DATE=java.util.regex.Pattern.compile(
   "(?iu)(?:(?:[\\p{L}.'’]+|\\d{1,2}[./ -][\\p{L}\\d.]+(?:[./ -]\\d{2,4}(?:\\s+г\\.?)?)?|\\p{L}+ \\d{1,2}),?\\s+)?[0-2]?\\d:[0-5]\\d(?:\\s?[AP]M)?");
 private final ArrayDeque<ChatArchive.Row> rows=new ArrayDeque<>();
 private List<Cell> previous;
 int unreadable,chars,messages;
 enum Step { MOVED, STILL, GAP, LIMIT, ENOUGH }
 int size(){return messages;}
 List<ChatArchive.Row> ordered(){
  List<ChatArchive.Row> out=new ArrayList<>(messages);
  String stamp=null;
  for(ChatArchive.Row r:rows){
   if("date".equals(r.from)){stamp=r.text;continue;}
   out.add(stamp==null?r:new ChatArchive.Row(0,r.from,r.text,false,stamp));
   stamp=null;
  }
  return out;
 }

 Step append(List<Cell> page){return append(page,0);}
 Step append(List<Cell> page,int requested){
  if(page.isEmpty())return Step.GAP;
  int added=page.size();
  if(previous!=null){
   Cell anchor=previous.get(0);
   int best=0;
   added=-1;
   for(int i=0;i<page.size();i++){
    Cell c=page.get(i);
    // A preview, reaction or caption can change while a row stays on screen.
    // Require the same view and position plus an unchanged neighbour.
    if(!anchor.same(c)){
     if(anchor.view==null||anchor.view!=c.view||anchor.pos<0||anchor.pos!=c.pos||
        previous.size()<2||i+1>=page.size())continue;
     Cell before=previous.get(1),after=page.get(i+1);
     if(before.view==null||before.view!=after.view||before.pos<0||before.pos!=after.pos||
        !before.same(after)||c.top<anchor.top-2)continue;
     if(best<20000){best=20000;added=i;}
     continue;
    }
    // During an upwards scroll the same content moves towards the bottom of the screen.
    if(c.top<anchor.top-2)continue;
    int run=0,identical=0,positions=0;
    boolean varied=false;
    for(int j=0;j<previous.size()&&i+j<page.size();j++){
     Cell x=previous.get(j),y=page.get(i+j);
     if(!x.same(y))break;
     if(x.view!=null&&x.view==y.view)identical++;
     if(x.pos>=0&&x.pos==y.pos)positions++;
     if(!x.same(anchor))varied=true;
     run++;
    }
    // A re-bound list may have new views and shifted positions. Require distinct
    // consecutive rows for a text-only match, or stop instead of dropping a page.
    if(identical==0&&positions==0&&!(varied&&run>=2))continue;
    int score=identical*10000+positions*100+run;
    if(score>best){best=score;added=i;}
    else if(score==best)added=-1;
   }
   if(added<0)return Step.GAP;
  }
  boolean moved=added>0||previous!=null&&page.get(0).top!=previous.get(0).top;
  for(int i=added-1;i>=0;i--){
   Cell c=page.get(i);
   if(c.text.trim().isEmpty()){unreadable++;continue;}
   if(messages>=LIMIT||rows.size()>=2*LIMIT||chars+c.text.length()>MAX_CHARS)return Step.LIMIT;
   chars+=c.text.length();
   if(c.date()){rows.addFirst(new ChatArchive.Row(0,"date",c.text,false));continue;}
   // Neither an exact timestamp nor a verified author can be inferred from bubble alignment.
   rows.addFirst(new ChatArchive.Row(0,c.side,c.text,false));
   if(++messages==requested){
    if(i>0&&page.get(i-1).date())rows.addFirst(new ChatArchive.Row(0,"date",page.get(i-1).text,false));
    return Step.ENOUGH;
   }
  }
  previous=page;
  return moved?Step.MOVED:Step.STILL;
 }
}

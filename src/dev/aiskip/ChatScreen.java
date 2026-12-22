package dev.aiskip;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.lang.reflect.Method;
import java.util.*;
import static dev.aiskip.I18n.t;

/** Foreground only. Read rendered rows belonging to one open chat, without using model
 * objects, private adapters, an accessibility service, network calls or storage access. */
final class ChatScreen implements Runnable {
 interface Host {
  boolean active();
  void saved(ChatFiles.Chat chat);
  void stopped(String reason);
 }
 private final View root;
 private final Activity activity;
 private final Host host;
 private final String name;
 private final int requested;
 private final ScreenHistory history=new ScreenHistory();
 private final ScreenHistory.Edge top=new ScreenHistory.Edge();
 private final FrameLayout cover;
 private final TextView progress;
 private ViewGroup list;
 private boolean scanning,closed;
 private int failures,still,steps,lastBottom=Integer.MIN_VALUE;
 private long edgeSince,waitSince,started,stalledSince;
 private int recoveries,slowSteps;
 private static final String UNREADABLE="unreadable";

 ChatScreen(Activity activity,View root,String name,Host host,int requested){
  this.requested=requested;
  this.root=root;this.activity=activity;this.host=host;this.name=name;
  cover=new FrameLayout(activity);
  cover.setClickable(true);cover.setKeepScreenOn(true);
  LinearLayout bar=new LinearLayout(activity);
  bar.setOrientation(LinearLayout.HORIZONTAL);bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.setBackgroundColor(Color.rgb(30,33,42));
  bar.setPadding(dp(14),dp(6),dp(8),dp(6));
  progress=new TextView(activity);progress.setTextColor(Color.WHITE);progress.setTextSize(14);
  progress.setText(t("Ищу конец чата…","Finding the newest messages…"));
  bar.addView(progress,new LinearLayout.LayoutParams(0,-2,1));
  Button cancel=new Button(activity);
  cancel.setText(t("Отмена","Cancel"));cancel.setAllCaps(false);
  cancel.setOnClickListener(v->stop(t("Экспорт отменён","Export cancelled")));
  bar.addView(cancel,new LinearLayout.LayoutParams(-2,-2));
  FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);
  Rect visible=new Rect();root.getWindowVisibleDisplayFrame(visible);p.topMargin=Math.max(0,visible.top);
  cover.addView(bar,p);
 }
 private int dp(int n){return Math.round(n*root.getResources().getDisplayMetrics().density);}

 void start(){
  started=SystemClock.elapsedRealtime();
  ((ViewGroup)activity.getWindow().getDecorView()).addView(cover,new ViewGroup.LayoutParams(-1,-1));
  cover.post(this);
 }
 private void close(){
  closed=true;cover.removeCallbacks(this);
  if(cover.getParent() instanceof ViewGroup)((ViewGroup)cover.getParent()).removeView(cover);
 }
 private void stop(String why){if(!closed){close();host.stopped(why);}}
 private void finish(String reason){
  if(history.size()==0){
   stop(t("В чате не удалось распознать текст. Файлы не созданы.","No readable text was found. No files were written."));return;
  }
  close();
  host.saved(new ChatFiles.Chat(name,history.ordered(),false,history.unreadable,false,reason));
 }
 private void later(long delay){if(!closed)cover.postDelayed(this,delay);}
 @Override public void run(){
  if(closed)return;
  try{
   if(!host.active()||!root.isShown()||!root.isAttachedToWindow()||!activity.hasWindowFocus()||activity.isFinishing()||activity.isDestroyed()){
    stop(t("Чат закрыт или заблокирован. Экспорт отменён.","Chat closed or locked. Export cancelled."));return;
   }
   long now=SystemClock.elapsedRealtime();
   if(now-started>12*60*1000L||steps>12000){finish("limit");return;}
   if(list==null){
    score=-1;tie=false;findList(root,false,0);
    if(tie||list==null){
     list=null;
     if(now-started<3200){later(160);return;}
     stop(t("Не удалось определить список сообщений. Файлы не созданы.","Could not identify the message list. No files were written."));return;
    }
   }
   if(!list.isShown()||!descendant(list,root)){stop(t("Экран чата изменился. Экспорт отменён.","Chat screen changed. Export cancelled."));return;}
   if(list.getChildCount()==0||list.isLayoutRequested()){
    if(waitSince==0)waitSince=now;
    if(now-waitSince>ScreenHistory.Edge.MAX_MS){finish("loading");return;}
    later(125);return;
   }
   waitSince=0;
   if(!scanning){
    if(list.canScrollVertically(1)){
     int last=bottomMarker();
     still=last==lastBottom?still+1:0;lastBottom=last;
     if(still>=8){stop(t("Не удалось перейти к последним сообщениям.","Could not reach the newest messages."));return;}
     edgeSince=0;scroll(1);later(80);return;
    }
    if(edgeSince==0)edgeSince=now;
    if(now-edgeSince<650){later(120);return;}
    edgeSince=0;still=0;scanning=true;
   }
   List<ScreenHistory.Cell> batch=visibleRows();
   ScreenHistory.Step step=history.append(batch,requested);
   if(step==ScreenHistory.Step.ENOUGH){finish("requested");return;}
   if(step==ScreenHistory.Step.LIMIT){finish("limit");return;}
   if(step==ScreenHistory.Step.GAP){
    if(++failures>18||(failures==4&&recoveries>=4)){finish("gap");return;}
    progress.setText(t("Восстанавливаю позицию…","Recovering position…")+" · "+history.size());
    // Let animations settle first. Backtrack in small steps until the last
    // accepted page overlaps again. Never append an unverified page.
    if(failures>=4&&failures%2==0&&list.canScrollVertically(1)){
     if(failures==4)recoveries++;
     slowSteps=6;scroll(1,10);
    }
    later(180);return;
   }
   failures=0;
   if(step==ScreenHistory.Step.MOVED){still=0;stalledSince=0;recoveries=0;}
   if(list.canScrollVertically(-1)){
    progress.setText(t("Читаю чат · ","Reading chat · ")+history.size()+(requested>0?" / "+requested:"")+t(" строк\nСохраню в Download/FraxTok"," rows\nSaving to Download/FraxTok"));
    if(step==ScreenHistory.Step.STILL){
     if(stalledSince==0)stalledSince=now;
     if(now-stalledSince>=(loadingAtTop()?ScreenHistory.Edge.MAX_MS:ScreenHistory.Edge.QUIET_MS)){finish("stalled");return;}
     ++still;
    }
    top.reset();scroll(-1);later(still>3?280:120);return;
   }
   still=0;stalledSince=0;
   String waiting=t("Жду более ранние сообщения…","Waiting for earlier messages…")+" · "+history.size();
   if(!waiting.contentEquals(progress.getText()))progress.setText(waiting);
   String reason=top.poll(now,rowCount(),loadingAtTop(),step==ScreenHistory.Step.MOVED);
   if(reason!=null){finish(reason);return;}
   later(225);
  }catch(RuntimeException e){stop(t("Не удалось прочитать экран чата.","Could not read the chat screen."));}
 }

 private int score;
 private boolean tie;
 private void findList(View v,boolean container,int depth){
  if(!(v instanceof ViewGroup)||!v.isShown()||depth>36||v==cover)return;
  ViewGroup g=(ViewGroup)v;
  String id=id(v);
  if(id.equals("message_list_container")||id.equals("msg_list_container"))container=true;
  boolean candidate=v instanceof ListView||recycler(g)||container&&(g.canScrollVertically(-1)||g.canScrollVertically(1));
  if(candidate&&g.getWidth()>=root.getWidth()*.65&&g.getHeight()>=root.getHeight()*.25&&g.getChildCount()>0){
   int s=(container?1000:0)+(int)(100f*g.getHeight()/Math.max(1,root.getHeight()));
   if(s>score){score=s;list=g;tie=false;}
   else if(s==score&&list!=g)tie=true;
   return;
  }
  for(int i=0;i<g.getChildCount();i++)findList(g.getChildAt(i),container,depth+1);
 }
 private static boolean recycler(ViewGroup v){
  for(Class<?> k=v.getClass();k!=null;k=k.getSuperclass())
   if(k.getName().equals("androidx.recyclerview.widget.RecyclerView")||k.getSimpleName().endsWith("RecyclerView"))return true;
  return false;
 }
 private static boolean descendant(View child,View parent){
  for(View v=child;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null)if(v==parent)return true;
  return false;
 }
 private static String id(View v){
  if(v.getId()==View.NO_ID)return "";
  try{return v.getResources().getResourceEntryName(v.getId());}catch(RuntimeException e){return "";}
 }
 private int rowCount(){
  AccessibilityNodeInfo info=null;
  try{
   if(list instanceof ListView)return ((ListView)list).getCount();
   info=list.createAccessibilityNodeInfo();
   AccessibilityNodeInfo.CollectionInfo c=info.getCollectionInfo();
   return c==null?-1:c.getRowCount();
  }catch(RuntimeException ignored){return -1;}
  finally{if(info!=null)info.recycle();}
 }
 private boolean loadingAtTop(){
  int edge=list.getPaddingTop()+dp(100);
  for(int i=0;i<list.getChildCount();i++){
   View child=list.getChildAt(i);
   if(child.getBottom()>0&&child.getTop()<edge&&loading(child,0))return true;
  }
  return false;
 }
 private static boolean loading(View v,int depth){
  if(!v.isShown()||v.getAlpha()<=0||depth>10)return false;
  if(v instanceof ProgressBar&&((ProgressBar)v).isIndeterminate())return true;
  String key=id(v),type=v.getClass().getSimpleName().toLowerCase(Locale.ROOT);
  if(key.equals("view_load_more_loading")||key.endsWith("loading_spinner")||
     type.contains("loading")||type.contains("spinner")||
     (type.contains("lottie")&&(key.contains("load")||key.contains("progress"))))return true;
  if(v instanceof ViewGroup){
   ViewGroup g=(ViewGroup)v;
   for(int i=0;i<g.getChildCount();i++)if(loading(g.getChildAt(i),depth+1))return true;
  }
  return false;
 }

 private void scroll(int direction){
  int percent=direction>0?65:34;
  if(direction<0&&slowSteps>0){slowSteps--;percent=15;}
  scroll(direction,percent);
 }
 private void scroll(int direction,int percent){
  int dy=Math.max(1,(list.getHeight()-list.getPaddingTop()-list.getPaddingBottom())*percent/100);
  steps++;
  if(list instanceof ListView)((ListView)list).scrollListBy(dy*direction);
  else list.scrollBy(0,dy*direction);
 }
 private int bottomMarker(){
  int hash=list.getChildCount();
  for(int i=0;i<list.getChildCount();i++){
   View child=list.getChildAt(i);
   hash=31*hash+child.getTop()+System.identityHashCode(child);
  }
  return hash;
 }

 private Method position;
 private boolean looked;
 private int positionOf(View child,int index){
  if(list instanceof ListView)return ((ListView)list).getFirstVisiblePosition()+index;
  if(!looked){
   looked=true;
   try{position=list.getClass().getMethod("getChildAdapterPosition",View.class);}catch(Exception ignored){}
  }
  if(position!=null)try{return ((Number)position.invoke(list,child)).intValue();}catch(Exception ignored){position=null;}
  AccessibilityNodeInfo info=null;
  try{
   info=child.createAccessibilityNodeInfo();
   AccessibilityNodeInfo.CollectionItemInfo item=info.getCollectionItemInfo();
   if(item!=null)return item.getRowIndex();
  }catch(RuntimeException ignored){}finally{if(info!=null)info.recycle();}
  return -1;
 }

 private List<ScreenHistory.Cell> visibleRows(){
  List<ScreenHistory.Cell> page=new ArrayList<>();
  for(int i=0;i<list.getChildCount();i++){
   View v=list.getChildAt(i);
   if(v.getVisibility()!=View.VISIBLE||v.getHeight()<=dp(3)||v.getBottom()<=list.getPaddingTop()||
       v.getTop()>=list.getHeight()-list.getPaddingBottom()||v.getAlpha()<.2f)continue;
   Line line=new Line();collect(v,line,0);
   String body=line.body();
   if(body.isEmpty()&&(line.status||v.getHeight()<dp(28)||loading(v,0)))continue;
   String side=line.side;
   if("center".equals(side)&&line.edge!=null)side=line.edge;
   if(body.isEmpty())side=UNREADABLE;
   page.add(new ScreenHistory.Cell(v,positionOf(v,i),v.getTop(),body,side));
  }
  Collections.sort(page,(a,b)->Integer.compare(a.top,b.top));
  return page;
 }

 private static final class Line {
  final StringBuilder text=new StringBuilder();
  final Set<String> hints=new LinkedHashSet<>(),links=new LinkedHashSet<>();
  String edge;
  void hint(CharSequence raw){
   if(raw==null||raw.length()>16000||hints.size()>20)return;
   String s=raw.toString().trim();
   if(!s.isEmpty()&&!s.matches("(?iu)^(avatar|profile picture|аватар|кнопка|button|like|нравится|more|ещё)$"))hints.add(s);
  }
  String body(){
   String s=text.toString().trim();
   if(s.isEmpty())for(String hint:hints){
    if(!s.contains(hint))s+=s.isEmpty()?hint:"\n"+hint;
   }
   for(String hint:hints)if(ChatFiles.VIDEO.matcher(hint).find())links.add(hint);
   for(String link:links){
    java.util.regex.Matcher m=ChatFiles.VIDEO.matcher(link);
    while(m.find())if(!s.contains(m.group()))s+=s.isEmpty()?m.group():"\n"+m.group();
   }
   return s;
  }
  int longest;
  boolean status;
  String side="center";
 }
 private void collect(View v,Line line,int depth){
  if(v.getVisibility()!=View.VISIBLE||v.getAlpha()<.2f||depth>24||v instanceof EditText||v instanceof Button||v instanceof ProgressBar)return;
  // A real message may literally say "Seen" and may use small type. Filter the
  // status component from this APK by its resource name, never by the user's text.
  if("msg_send_status".equals(id(v))){line.status=true;return;}
  if(v instanceof TextView&&((TextView)v).getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod)return;
  if(v.getWidth()<=0||v.getHeight()<=0)return;
  line.hint(v.getContentDescription());
  if(v instanceof TextView){
   TextView tv=(TextView)v;
   if(tv.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod)return;
   CharSequence text=tv.getText();
   if(text instanceof android.text.Spanned){
    for(android.text.style.URLSpan span:((android.text.Spanned)text).getSpans(0,text.length(),android.text.style.URLSpan.class))
     if(span.getURL()!=null)line.links.add(span.getURL());
   }
   if(text==null||text.toString().trim().isEmpty())return;
   if(line.text.length()>0)line.text.append('\n');
   line.text.append(text);
   if(text.length()>line.longest){
    Rect r=new Rect();tv.getDrawingRect(r);list.offsetDescendantRectToMyCoords(tv,r);
    int delta=r.left-(list.getWidth()-r.right);
    line.side=Math.abs(delta)<dp(12)?"center":delta>0?"right":"left";
    line.longest=text.length();
   }
  }else{
   if(v.getWidth()>dp(58)&&v.getWidth()<list.getWidth()*.88&&v.getHeight()>dp(46)){
    Rect area=new Rect();v.getDrawingRect(area);list.offsetDescendantRectToMyCoords(v,area);
    if(line.edge==null&&Math.abs(area.centerX()-list.getWidth()/2)>dp(14))line.edge=area.centerX()>list.getWidth()/2?"right":"left";
   }
   if(!(v instanceof ViewGroup)||((ViewGroup)v).getChildCount()==0){
    AccessibilityNodeInfo info=null;
    try{
     info=v.createAccessibilityNodeInfo();
     if(info!=null&&!info.isPassword()&&!info.isEditable()){line.hint(info.getText());line.hint(info.getContentDescription());}
    }catch(RuntimeException ignored){}finally{if(info!=null)info.recycle();}
    return;
   }
   ViewGroup g=(ViewGroup)v;
   for(int i=0;i<g.getChildCount();i++)collect(g.getChildAt(i),line,depth+1);
  }
 }
}

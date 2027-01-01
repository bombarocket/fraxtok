package dev.aiskip;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.*;

/** New Year: snow and lights on the mod's own pages, and one reminder about streaks that go out during the night. */
final class Season {
 static final String SNOW="season_snow",NIGHT="season_streaks";
 private static final String TAG="fraxtok-season";
 private static boolean asking;
 private Season(){}

 /** From December 20 to January 14 by the phone's calendar. */
 static boolean on(Calendar c){int m=c.get(Calendar.MONTH),d=c.get(Calendar.DAY_OF_MONTH);return m==Calendar.DECEMBER&&d>=20||m==Calendar.JANUARY&&d<=14;}
 static boolean on(){return on(Calendar.getInstance());}
 /** The year the recap is about: in January it is still the last one. */
 static int year(Calendar c){return c.get(Calendar.YEAR)-(c.get(Calendar.MONTH)==Calendar.JANUARY?1:0);}
 static boolean snow(){return on()&&Bridge.prefs!=null&&Bridge.prefs.getBoolean(SNOW,true);}

 static void decorate(FrameLayout root,int top){decorate(root,top,true);}
 static void decorate(FrameLayout root,int top,boolean lights){
  if(root==null)return;View old=root.findViewWithTag(TAG);
  if(!snow()){if(old!=null)((ViewGroup)old.getParent()).removeView(old);return;}
  if(old!=null)return;
  View v=new Snow(root.getContext(),top,lights);v.setTag(TAG);
  // Only the header of the main page, behind the logo and the title. Pages with lists stay clean.
  View backdrop=find(root,"Z.z6");if(backdrop==null||!(backdrop.getParent() instanceof FrameLayout))return;
  FrameLayout host=(FrameLayout)backdrop.getParent();host.addView(v,host.indexOfChild(backdrop)+1,new FrameLayout.LayoutParams(-1,-1));
 }
 private static View find(View v,String name){
  if(v.getClass().getName().equals(name))return v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),name);if(r!=null)return r;}}
  return null;
 }

 // ---- streaks on New Year's Eve ----
 /** Milliseconds until noon on January 1, or -1 when it is not the evening of December 31. */
 static long night(Calendar now){
  if(now.get(Calendar.MONTH)!=Calendar.DECEMBER||now.get(Calendar.DAY_OF_MONTH)!=31||now.get(Calendar.HOUR_OF_DAY)<16)return -1;
  Calendar noon=(Calendar)now.clone();noon.add(Calendar.DAY_OF_MONTH,1);noon.set(Calendar.HOUR_OF_DAY,12);noon.set(Calendar.MINUTE,0);noon.set(Calendar.SECOND,0);noon.set(Calendar.MILLISECOND,0);
  return noon.getTimeInMillis()-now.getTimeInMillis();
 }
 /** TikTok may not have opened its chat list yet, so this tries a few times. Once a year. */
 static void streaks(int attempt){
  if(Bridge.prefs==null||asking&&attempt==0)return;Calendar now=Calendar.getInstance();long left=night(now);
  boolean test=ImDb.test("streak");if(left<0&&test)left=12*3600000L;
  asking=false;
  if(left<0||!Streaks.enabled()||!test&&Bridge.prefs.getInt(NIGHT,0)==now.get(Calendar.YEAR))return;
  asking=true;final long until=left;final Context app=Bridge.context;
  Thread t=new Thread(()->{
   List<Streaks.Item> items=null;try{items=Streaks.load(app.getClassLoader());}catch(Throwable e){android.util.Log.w("AISkip","Night streaks: "+e.getClass().getSimpleName());}
   final List<Streaks.Item> got=items;
   Bridge.MAIN.post(()->{
    Activity a=Bridge.recoverActivity();
    if(got==null||a==null||a.isFinishing()||!a.hasWindowFocus()){if(attempt<8)Bridge.MAIN.postDelayed(()->streaks(attempt+1),20000);else asking=false;return;}
    asking=false;List<Streaks.Item> out=soon(got,until/1000);
    Bridge.prefs.edit().putInt(NIGHT,now.get(Calendar.YEAR)).apply();if(!out.isEmpty())show(a,out);
   });
  },"FraxTok-night");t.setDaemon(true);t.start();
 }
 static List<Streaks.Item> soon(List<Streaks.Item> all,long seconds){List<Streaks.Item> out=new ArrayList<>();for(Streaks.Item i:all)if(i.kind!=Streaks.OUT&&i.left<=seconds)out.add(i);return out;}
 private static void show(Activity a,List<Streaks.Item> items){
  try{
   int d=Bridge.dp(a,1);Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
   Window w=dialog.getWindow();w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.65f);
   LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(20*d,52*d,20*d,20*d);
   android.graphics.drawable.GradientDrawable bg=round(0xFF16201C,20*d);
   card.addView(text(a,I18n.t("Спаси огоньки","Save your streaks"),24,0xFFF4EFE2,true));
   TextView sub=text(a,I18n.t("Потухнут этой ночью, если не написать","They end tonight if you don't write"),14,0xFFA9B8B1,false);sub.setPadding(0,4*d,0,16*d);card.addView(sub);
   LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
   for(int i=0;i<items.size();i++){Streaks.Item s=items.get(i);
    LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(12*d,0,12*d,0);row.setBackground(round(0xFF232F2A,12*d));
    row.addView(new Winter.Flame(a),new LinearLayout.LayoutParams(20*d,20*d));
    TextView days=text(a,Integer.toString(s.streak),16,0xFFF4EFE2,true);days.setFontFeatureSettings("tnum");days.setMinWidth(36*d);days.setPadding(8*d,0,0,0);row.addView(days);
    TextView name=text(a,s.name,16,0xFFF4EFE2,false);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1);np.leftMargin=12*d;np.rightMargin=8*d;row.addView(name,np);
    TextView left=text(a,Streaks.left(s.left),14,s.left<3*3600?0xFFFF8A3C:0xFFA9B8B1,false);left.setFontFeatureSettings("tnum");row.addView(left);
    if(Badges.handleOf("@"+s.handle)!=null)row.setOnClickListener(v->{try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.tiktok.com/@"+s.handle)).setPackage(a.getPackageName()));dialog.dismiss();}catch(Throwable ignored){}});
    LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,48*d);if(i>0)rp.topMargin=8*d;list.addView(row,rp);
   }
   ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);scroll.addView(list);int most=a.getResources().getDisplayMetrics().heightPixels*4/10;card.addView(scroll,new LinearLayout.LayoutParams(-1,items.size()*56*d>most?most:-2));
   TextView ok=text(a,I18n.t("Понятно","Got it"),16,0xFF14211D,true);ok.setGravity(Gravity.CENTER);ok.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3314211D),round(0xFFCDF24A,12*d),null));ok.setOnClickListener(v->dialog.dismiss());
   LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,48*d);op.topMargin=20*d;card.addView(ok,op);
   // Only the lights: flakes between the letters make the text hard to read.
   FrameLayout frame=new FrameLayout(a);frame.setBackground(bg);frame.setClipToOutline(true);if(snow())frame.addView(new Snow(a,12*d,true,true,false),new FrameLayout.LayoutParams(-1,-1));frame.addView(card,new FrameLayout.LayoutParams(-1,-2));
   dialog.setContentView(frame,new ViewGroup.LayoutParams(-1,-2));w.setLayout(Math.min(400*d,a.getResources().getDisplayMetrics().widthPixels-32*d),-2);dialog.show();
  }catch(Throwable e){android.util.Log.w("AISkip","Night streaks: "+e.getClass().getSimpleName());}
 }
 private static android.graphics.drawable.GradientDrawable round(int color,int radius){android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setColor(color);g.setCornerRadius(radius);return g;}
 private static TextView text(Context c,String s,int size,int color,boolean bold){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return t;}

 /** Drawn behind the content, never takes touches. Stops by itself when the page is hidden. */
 static final class Snow extends View {
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);private final float[] x,y,r,v,turn;private final int top;private final float d;private final long step;private final boolean lights,dark;private final Bitmap[] flakes=new Bitmap[3];private long last;
  Snow(Context c,int top,boolean lights){this(c,top,lights,(c.getResources().getConfiguration().uiMode&48)==32,true);}
  Snow(Context c,int top,boolean lights,boolean dark,boolean falling){
   super(c);this.top=top;this.lights=lights;this.dark=dark;d=Bridge.dp(c,1);setClickable(false);setFocusable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
   boolean weak=OfflineSpeech.weak(c)||Power.saving();int n=!falling?0:weak?30:55;step=weak?50:33;x=new float[n];y=new float[n];r=new float[n];v=new float[n];turn=new float[n];Random k=new Random();
   int color=dark?0xFFFFFFFF:0xFF9CC3EA;for(int i=0;i<3;i++)flakes[i]=Winter.flakeBitmap(i%2,Math.round((5+i*2.5f)*d),color);
   // Far flakes are small dots and fall slowly, near ones are real snowflakes that turn.
   for(int i=0;i<n;i++){x[i]=k.nextFloat();y[i]=k.nextFloat();boolean near=i%5<2;r[i]=near?k.nextInt(3):1f+k.nextFloat()*1.5f;v[i]=near?.05f+r[i]*.014f+k.nextFloat()*.02f:.02f+r[i]*.01f;turn[i]=k.nextFloat()*360;}
  }
  /** Takes the size of the page, never makes a window bigger. */
  @Override protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getMode(w)==MeasureSpec.EXACTLY?MeasureSpec.getSize(w):0,MeasureSpec.getMode(h)==MeasureSpec.EXACTLY?MeasureSpec.getSize(h):0);}
  @Override protected void onDraw(Canvas c){
   long now=SystemClock.uptimeMillis();float dt=last==0?0:Math.min(100,now-last)/1000f;last=now;int w=getWidth(),h=getHeight();
   for(int i=0;i<x.length;i++){
    y[i]+=v[i]*dt;if(y[i]>1.04f)y[i]=-.04f;float px=x[i]*w+(float)Math.sin(now/1700.0+i*1.3)*10*d,py=y[i]*h;
    if(i%5<2){Bitmap b=flakes[(int)r[i]];p.setAlpha(dark?150:170);c.save();c.rotate(turn[i]+now/45f*(i%2==0?1:-1)%360,px,py);c.drawBitmap(b,px-b.getWidth()/2f,py-b.getHeight()/2f,p);c.restore();}
    else{p.setStyle(Paint.Style.FILL);p.setColor(dark?0x70FFFFFF:0x80A9CBEC);c.drawCircle(px,py,r[i]*d,p);}
   }
   if(lights)Winter.garland(c,p,w,Math.max(0,top-7*d),6*d,Math.max(3,Math.round(w/(120*d))),now,dark?0xFF4F6358:0xFF5E7567);
   if(isShown()&&getWindowVisibility()==VISIBLE)postInvalidateDelayed(step);
  }
  @Override protected void onWindowVisibilityChanged(int s){super.onWindowVisibilityChanged(s);if(s==VISIBLE){last=0;invalidate();}}
 }
}

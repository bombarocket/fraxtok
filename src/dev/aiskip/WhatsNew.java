package dev.aiskip;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import static dev.aiskip.I18n.t;

/** Standalone release notes with a scrollable body and a fixed action. */
final class WhatsNew {
 private final Activity a;
 private static final int WHITE=0xfffafafd, MUTED=0xffb9bac5, PINK=0xffff5476, AQUA=0xff47e6df;
 private static final int FULL=-1,AUTO=-2;
 private WhatsNew(Activity activity){a=activity;}
 static Dialog create(Activity a){return new WhatsNew(a).build();}
 private int dp(float v){return Bridge.dp(a,v);}
 private LinearLayout column(){
  LinearLayout layout=new LinearLayout(a);layout.setOrientation(LinearLayout.VERTICAL);return layout;
 }
 private TextView text(String value,int size,int color,boolean bold){
  TextView v=new TextView(a);v.setText(value);v.setTextColor(color);v.setTextSize(size);v.setIncludeFontPadding(false);
  v.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
  v.setLineSpacing(dp(2),1f);return v;
 }
 private GradientDrawable round(int color,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
 }
 private Dialog build(){
  Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);
  dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  dialog.setCanceledOnTouchOutside(true);
  Window w=dialog.getWindow();
  w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(.65f);
  w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
  w.setTitle(t("Что нового в FraxTok ","What's new in FraxTok ")+Updater.MOD_VERSION);
  LinearLayout root=column();
  GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TR_BL,new int[]{0xff27212f,0xff19191f,0xff15161b});
  bg.setCornerRadius(dp(26));bg.setStroke(dp(1),0xff37373f);root.setBackground(bg);
  root.setClipToOutline(true);
  ScrollView scroll=new ScrollView(a);scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
  LinearLayout body=column();scroll.addView(body,FULL,AUTO);
  root.addView(scroll,new LinearLayout.LayoutParams(FULL,AUTO,1));
  FrameLayout header=new FrameLayout(a);
  if(a.getResources().getConfiguration().fontScale<=1.25f&&a.getResources().getConfiguration().screenWidthDp>=350)
   header.addView(new Art(-1),new FrameLayout.LayoutParams(dp(124),dp(99),Gravity.END|Gravity.TOP));
  LinearLayout intro=column();intro.setPadding(dp(24),dp(23),dp(18),dp(12));
  LinearLayout brand=new LinearLayout(a);brand.setGravity(Gravity.CENTER_VERTICAL);
  TextView word=text("FraxTok",16,WHITE,true);word.setLetterSpacing(-.03f);brand.addView(word);
  TextView version=text(Updater.MOD_VERSION,12,AQUA,true);version.setBackground(round(0xff183a3e,9));
  version.setPadding(dp(9),dp(3),dp(9),dp(3));
  LinearLayout.LayoutParams tag=new LinearLayout.LayoutParams(AUTO,AUTO);tag.leftMargin=dp(9);
  brand.addView(version,tag);intro.addView(brand);
  TextView title=text(t("Что нового","What’s new"),29,WHITE,true);
  title.setLetterSpacing(-.035f);title.setPadding(0,dp(10),0,0);
  if(android.os.Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
  intro.addView(title);header.addView(intro,FULL,AUTO);body.addView(header,FULL,AUTO);
  item(body,2,0xff7fd6a0,t("Меньше вылетов","Fewer crashes"),
   t("Нашли и убрали ошибку, из-за которой TikTok мог закрыться сам. Это случалось в любой момент, без видимой причины.","We found and fixed a bug that could close TikTok at any moment, for no visible reason."));
  item(body,4,0xffffc378,t("Лёгкие обновления","Light updates"),
   t("Следующие версии скачиваются за секунды, переустанавливать APK не нужно. Большой файл понадобится редко.","The next versions download in seconds, with no APK to reinstall. The big file is rarely needed."));
  item(body,1,PINK,t("Общая база рекламы","Shared ad list"),
   t("Если рекламу в видео уже нашёл кто-то другой, у тебя она пропустится сразу. Делиться своими находками или нет, решаешь сам.","If someone has already found the ad in a video, yours is skipped at once. Sharing your own finds is up to you."));
  item(body,5,AQUA,t("Новый значок","New icon"),
   t("У приложения теперь свой логотип.","The app now has its own logo."));
  LinearLayout actions=column();actions.setPadding(dp(22),dp(14),dp(22),dp(21));
  Button ok=new Button(a);ok.setAllCaps(false);ok.setText(t("Понятно","Got it"));ok.setTextSize(16);
  ok.setTextColor(Color.WHITE);ok.setTypeface(Typeface.DEFAULT_BOLD);ok.setStateListAnimator(null);
  ok.setBackgroundTintList(null);ok.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44ffffff),round(0xffee244f,15),null));
  ok.setMinHeight(dp(50));ok.setOnClickListener(v->dialog.dismiss());actions.addView(ok,FULL,AUTO);
  root.addView(actions,FULL,AUTO);
  int width=Math.min(dp(412),a.getResources().getDisplayMetrics().widthPixels-dp(32));
  dialog.setContentView(root,new ViewGroup.LayoutParams(FULL,AUTO));w.setLayout(width,AUTO);
  return dialog;
 }
 private void item(LinearLayout parent,int index,int color,String title,String description){
  LinearLayout line=new LinearLayout(a);line.setPadding(dp(22),dp(11),dp(22),dp(11));
  Art icon=new Art(index);icon.paint.setColor(color);icon.setBackground(round((color&0xffffff)|0x1d000000,13));
  line.addView(icon,dp(42),dp(42));
  LinearLayout content=column();content.setPadding(dp(14),0,0,0);
  content.addView(text(title,16,WHITE,true));
  TextView summary=text(description,14,MUTED,false);summary.setPadding(0,dp(4),0,0);content.addView(summary);
  line.addView(content,new LinearLayout.LayoutParams(0,AUTO,1));parent.addView(line,FULL,AUTO);
 }
 private final class Art extends View {
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path path=new Path();
  final int kind;
  Art(int id){super(a);kind=id;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);}
  @Override protected void onDraw(Canvas c){
   c.scale(getResources().getDisplayMetrics().density,getResources().getDisplayMetrics().density);
   Paint p=paint;path.reset();
   if(kind<0){
    c.rotate(-12,65,48);
    for(int i=0;i<3;i++){
     p.setColor(i==0?AQUA:i==1?WHITE:PINK);p.setStrokeWidth(12);
     float x=27+i*27;
     path.reset();path.moveTo(x,26);path.lineTo(x+19,47);path.lineTo(x,68);c.drawPath(path,p);
    }
    p.setColor(PINK);p.setStrokeWidth(2);c.drawCircle(21,79,2,p);
    p.setColor(AQUA);c.drawLine(60,12,60,20,p);c.drawLine(56,16,64,16,p);return;
   }
   p.setStrokeWidth(2);
   if(kind==0){
    for(int i=0;i<3;i++){
     float y=14+i*7,x=i==1?25:17;c.drawLine(11,y,x-2.5f,y,p);c.drawLine(x+2.5f,y,31,y,p);c.drawCircle(x,y,2.5f,p);
    }
   }else if(kind==1){
    path.moveTo(12,13);path.lineTo(24,21);path.lineTo(12,29);path.close();c.drawPath(path,p);c.drawLine(29,13,29,29,p);
   }else if(kind==2){
    path.moveTo(11,15);path.quadTo(11,12,14,12);path.lineTo(28,12);path.quadTo(31,12,31,15);
    path.lineTo(31,24);path.quadTo(31,27,28,27);path.lineTo(19,27);path.lineTo(13,31);path.lineTo(13,27);
    path.quadTo(11,27,11,24);path.close();c.drawPath(path,p);c.drawLine(17,18,25,18,p);c.drawLine(17,22,22,22,p);
   }else if(kind==4){
    c.drawLine(21,11,21,25,p);path.moveTo(15,19);path.lineTo(21,25);path.lineTo(27,19);c.drawPath(path,p);c.drawLine(13,31,29,31,p);
   }else if(kind==5){
    c.drawRoundRect(11,11,31,31,6,6,p);path.moveTo(17,16);path.lineTo(23,21);path.lineTo(17,26);path.close();c.drawPath(path,p);c.drawLine(26,16,26,26,p);
   }else{
    c.drawRoundRect(11,13,31,31,4,4,p);c.drawLine(11,19,31,19,p);
    c.drawLine(16,11,16,15,p);c.drawLine(26,11,26,15,p);c.drawLine(17,25,20,28,p);c.drawLine(20,28,25,23,p);
   }
  }
 }
}

package dev.aiskip;

import android.graphics.*;
import android.view.View;

/** New Year drawings shared by the mod's pages and the recap picture. Everything is drawn in code, no image files. */
final class Winter {
 static final int[] LIGHTS={0xFFFF3B62,0xFFFFC04A,0xFF2BE0CE,0xFF7C93FF};
 private Winter(){}

 /** Six-armed snowflake with side branches, centre 0,0 and radius 1. */
 static Path flake(int kind){
  Path p=new Path();
  for(int i=0;i<6;i++){
   double a=Math.PI/3*i;line(p,a,0,1);
   float at=kind==0?.55f:.42f,len=kind==0?.34f:.26f;branch(p,a,at,len);if(kind!=0)branch(p,a,.72f,.2f);
  }
  return p;
 }
 private static void line(Path p,double a,float from,float to){p.moveTo((float)Math.cos(a)*from,(float)Math.sin(a)*from);p.lineTo((float)Math.cos(a)*to,(float)Math.sin(a)*to);}
 private static void branch(Path p,double a,float at,float len){
  float x=(float)Math.cos(a)*at,y=(float)Math.sin(a)*at;
  for(int s=-1;s<=1;s+=2){p.moveTo(x,y);p.lineTo(x+(float)Math.cos(a+s*Math.PI/3)*len,y+(float)Math.sin(a+s*Math.PI/3)*len);}
 }
 /** A snowflake picture: drawing a small bitmap is much cheaper than a path on every frame. */
 static Bitmap flakeBitmap(int kind,int radius,int color){
  int s=radius*2+4;Bitmap b=Bitmap.createBitmap(s,s,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.translate(s/2f,s/2f);c.scale(radius,radius);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(kind==0?.17f:.13f);p.setColor(color);c.drawPath(flake(kind),p);return b;
 }

 /** One bulb hanging from x,y. Unit is the bulb's width. lit is 0..1. */
 static void bulb(Canvas c,Paint p,float x,float y,float unit,int color,float lit,float tilt){
  int rgb=color&0xFFFFFF;c.save();c.rotate(tilt,x,y);p.setStyle(Paint.Style.FILL);
  p.setColor(0xFF3C5247);c.drawRect(x-unit*.24f,y-unit*.12f,x+unit*.24f,y+unit*.32f,p);
  Path b=new Path();b.moveTo(x-unit*.24f,y+unit*.28f);b.cubicTo(x-unit*.8f,y+unit*.8f,x-unit*.42f,y+unit*1.5f,x,y+unit*1.75f);b.cubicTo(x+unit*.42f,y+unit*1.5f,x+unit*.8f,y+unit*.8f,x+unit*.24f,y+unit*.28f);b.close();
  p.setColor(rgb|((int)(150+105*lit)<<24));c.drawPath(b,p);
  p.setColor((int)(70+120*lit)<<24|0xFFFFFF);c.drawOval(new RectF(x-unit*.3f,y+unit*.5f,x-unit*.08f,y+unit*.95f),p);c.restore();
 }
 /** Wire and bulbs across the width. time makes the bulbs blink in turn, 0 keeps them all lit. */
 static void garland(Canvas c,Paint p,float width,float top,float unit,int spans,long time,int wire){
  float part=width/spans,sag=unit*2.1f;Path w=new Path();w.moveTo(0,top);for(int i=0;i<spans;i++)w.quadTo((i+.5f)*part,top+sag*2,(i+1)*part,top);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1.5f,unit*.2f));p.setColor(wire);c.drawPath(w,p);
  for(int i=0;i<spans*4;i++){float at=(i%4+.5f)/4,x=(i/4+at)*part,y=top+4*sag*at*(1-at);float lit=time==0?1:.25f+.75f*(float)Math.pow(.5+.5*Math.sin(time/620.0+i*1.9),1.4);bulb(c,p,x,y,unit,LIGHTS[i%4],lit,(at-.5f)*-26);}
 }

 /** Flat flame, 1 unit high, standing on 0,0. */
 static void flame(Canvas c,Paint p){
  p.setStyle(Paint.Style.FILL);Path f=new Path();f.moveTo(.02f,-1);f.cubicTo(.08f,-.74f,.4f,-.62f,.4f,-.3f);f.cubicTo(.4f,-.1f,.22f,0,0,0);f.cubicTo(-.22f,0,-.4f,-.12f,-.4f,-.33f);f.cubicTo(-.4f,-.48f,-.31f,-.58f,-.24f,-.66f);f.cubicTo(-.22f,-.56f,-.17f,-.5f,-.1f,-.48f);f.cubicTo(-.13f,-.68f,-.09f,-.88f,.02f,-1);f.close();p.setColor(0xFFFF8A3C);c.drawPath(f,p);
  f.reset();f.moveTo(.03f,-.46f);f.cubicTo(.06f,-.34f,.19f,-.3f,.19f,-.16f);f.cubicTo(.19f,-.06f,.1f,0,0,0);f.cubicTo(-.1f,0,-.19f,-.06f,-.19f,-.16f);f.cubicTo(-.19f,-.3f,-.03f,-.32f,.03f,-.46f);f.close();p.setColor(0xFFFFD98A);c.drawPath(f,p);
 }
 static final class Flame extends View {
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);Flame(android.content.Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(Canvas c){c.translate(getWidth()/2f,getHeight());c.scale(getHeight(),getHeight());flame(c,p);}
 }

 static void tree(Canvas c,Paint p,float x,float base,float h,int color,int snow){
  p.setStyle(Paint.Style.FILL);
  for(int i=0;i<3;i++){float top=base-h+i*h*.25f,bottom=base-h*.5f+i*h*.25f,half=h*(.16f+i*.075f);Path t=new Path();t.moveTo(x,top);t.lineTo(x+half,bottom);t.lineTo(x-half,bottom);t.close();p.setColor(color);c.drawPath(t,p);
   Path s=new Path();s.moveTo(x,top);s.lineTo(x+half*.42f,top+(bottom-top)*.42f);s.quadTo(x+half*.15f,top+(bottom-top)*.3f,x,top+(bottom-top)*.45f);s.quadTo(x-half*.18f,top+(bottom-top)*.32f,x-half*.42f,top+(bottom-top)*.42f);s.close();p.setColor(snow);c.drawPath(s,p);}
 }
}

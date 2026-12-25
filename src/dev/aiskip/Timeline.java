package dev.aiskip;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import java.lang.ref.WeakReference;
import java.util.*;

/** Draw on the existing progress bar overlay; preserve its touch handling and thumb. */
public final class Timeline {
 static final Map<Object,Binding> bindings=Collections.synchronizedMap(new WeakHashMap<Object,Binding>());
 static final class Binding {
  WeakReference<View> view=new WeakReference<>(null);String id="";long duration;MarkDrawable drawable;
 }
 public static void attach(Object assem,View view){
  try{
   Binding b=bindings.get(assem);if(b==null){b=new Binding();bindings.put(assem,b);}
   View old=b.view.get();if(old!=null&&b.drawable!=null)old.getOverlay().remove(b.drawable);
   b.view=new WeakReference<>(view);b.drawable=new MarkDrawable(b);view.getOverlay().add(b.drawable);
   final Binding bound=b;view.addOnLayoutChangeListener((v,l,t,r,bottom,ol,ot,or,ob)->{if(bound.drawable!=null){bound.drawable.setBounds(0,0,v.getWidth(),v.getHeight());v.invalidate();}});
   b.drawable.setBounds(0,0,view.getWidth(),view.getHeight());
   Object vm=viewModel(assem);Object item=vm==null?null:Bridge.call(vm,"getItem");if(item!=null)bind(assem,item);
   Bridge.MAIN.post(()->{try{Object m=viewModel(assem);Object ready=m==null?null:Bridge.call(m,"getItem");if(ready!=null)bind(assem,ready);}catch(Throwable ignored){}});
  }catch(Throwable ignored){}
 }
 public static void bind(Object assem,Object item){
  try{
   Binding b=bindings.get(assem);if(b==null){b=new Binding();bindings.put(assem,b);}
   Object aweme=Bridge.call(item,"getAweme");if(aweme==null){b.id="";return;}
   b.id=String.valueOf(Bridge.call(aweme,"getAid"));Object video=Bridge.call(aweme,"getVideo");b.duration=video==null?0:((Number)Bridge.call(video,"getDuration")).longValue();View v=b.view.get();if(v!=null)v.invalidate();
  }catch(Throwable ignored){}
 }
 static Object viewModel(Object assem){
  for(String name:new String[]{"lr","jq"})try{Object v=Bridge.call(assem,name);if(v!=null)return v;}catch(Exception ignored){}
  return null;
 }
 static void invalidateAll(){Bridge.MAIN.post(()->{synchronized(bindings){for(Binding b:bindings.values()){View v=b.view.get();if(v!=null)v.invalidate();}}});}
 static final class MarkDrawable extends Drawable {
  final Binding binding;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  MarkDrawable(Binding b){binding=b;}
  public void draw(Canvas canvas){
   if(Bridge.prefs==null||!Bridge.enabled()||!Bridge.prefs.getBoolean("marks",true)||!binding.id.equals(Bridge.currentId)||binding.duration<=0)return;
   Engine.Result result=Engine.get(binding.id);View v=binding.view.get();if(result==null||v==null)return;
   Rect bounds=getBounds();float trackLeft=v.getPaddingLeft(),trackRight=bounds.width()-v.getPaddingRight();
   View track=v.findViewById(2131402507);if(track==null)track=v.findViewById(2131401885);
   if(track!=null&&track!=v&&track.getVisibility()==View.VISIBLE&&track.getWidth()>0&&v instanceof ViewGroup){Rect area=new Rect(track.getPaddingLeft(),0,track.getWidth()-track.getPaddingRight(),track.getHeight());((ViewGroup)v).offsetDescendantRectToMyCoords(track,area);trackLeft=area.left;trackRight=area.right;}
   float width=trackRight-trackLeft;if(width<=0||bounds.height()<=0)return;
   float height=Math.min(bounds.height(),Math.max(2,Bridge.dp(v.getContext(),3))),top=(bounds.height()-height)/2;
   View bar=v.findViewById(2131380396);
   if(bar!=null&&bar!=v&&bar.getVisibility()==View.VISIBLE&&bar.getWidth()>0&&bar.getHeight()>0&&v instanceof ViewGroup){Rect ba=new Rect(bar.getPaddingLeft(),0,bar.getWidth()-bar.getPaddingRight(),bar.getHeight());((ViewGroup)v).offsetDescendantRectToMyCoords(bar,ba);top=ba.bottom-height;if(track==null||track.getVisibility()!=View.VISIBLE){trackLeft=ba.left;trackRight=ba.right;width=trackRight-trackLeft;}}else if(track!=null&&track!=v&&track.getVisibility()==View.VISIBLE&&track.getHeight()>0&&v instanceof ViewGroup){Rect ta=new Rect(0,0,track.getWidth(),track.getHeight());((ViewGroup)v).offsetDescendantRectToMyCoords(track,ta);top=ta.bottom-height;}
   if(width<=0)return;
   boolean rtl=v.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
   float minWidth=Math.max(1.5f,Bridge.dp(v.getContext(),2.5f));
   int off=AdCategory.off();
   for(SkipPolicy.Segment s:result.segments){if(!s.valid(binding.duration))continue;float left=trackLeft+width*s.start/binding.duration,right=trackLeft+width*s.end/binding.duration;
    if(rtl){float a=trackLeft+trackRight-right;right=trackLeft+trackRight-left;left=a;}
    paint.setColor(off!=0&&s.kind().off(off)?0xFF5AA9FF:s.clear&&s.confidence>=.9?0xFF00D66F:0xFFFFB300);canvas.drawRect(left,top,Math.max(left+minWidth,right),top+height,paint);
   }
  }
  public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
  public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
  public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}

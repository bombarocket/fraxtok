package dev.aiskip;

import android.app.Activity;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import java.util.function.Consumer;

/** What is on the screen right now: the playing video's view, the feed's pager and a picture of the frame. */
final class Screen {
 private Screen(){}
 private static boolean large(View v,int width,int height){Rect r=new Rect();return v.getGlobalVisibleRect(r)&&r.width()>=width*.5f&&r.height()>=height*.25f;}
 /** The view the player draws to. Neighbouring pages are attached too, but lie outside the window. */
 static View video(Activity a){if(a==null)return null;View root=a.getWindow().getDecorView();return find(root,root.getWidth(),root.getHeight(),true);}
 static View pager(Activity a){if(a==null)return null;View root=a.getWindow().getDecorView();return find(root,root.getWidth(),root.getHeight(),false);}
 private static View find(View v,int width,int height,boolean video){
  if(v==null||v.getVisibility()!=View.VISIBLE)return null;
  if(video?v instanceof TextureView||v instanceof SurfaceView:v.getClass().getName().endsWith(".VerticalViewPager"))return large(v,width,video?height:height*2)?v:null;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=g.getChildCount()-1;i>=0;i--){View f=find(g.getChildAt(i),width,height,video);if(f!=null)return f;}}
  return null;
 }
 /** The whole video frame scaled to the given width, or null. The answer comes on the main thread. */
 static void shot(View v,int width,Consumer<Bitmap> done){
  try{
   if(v==null||v.getWidth()<=0||v.getHeight()<=0){done.accept(null);return;}
   Bitmap b=Bitmap.createBitmap(width,Math.max(1,Math.round(width*(float)v.getHeight()/v.getWidth())),Bitmap.Config.ARGB_8888);
   if(v instanceof TextureView){done.accept(((TextureView)v).getBitmap(b));return;}
   if(Build.VERSION.SDK_INT<24){done.accept(null);return;}
   PixelCopy.request((SurfaceView)v,b,r->{if(r!=PixelCopy.SUCCESS)android.util.Log.i("AISkip","Frame copy code "+r);done.accept(r==PixelCopy.SUCCESS?b:null);},Bridge.MAIN);
  }catch(Throwable t){android.util.Log.w("AISkip","Frame: "+t.getClass().getSimpleName());done.accept(null);}
 }
}

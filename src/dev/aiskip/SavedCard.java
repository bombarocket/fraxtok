package dev.aiskip;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import java.io.OutputStream;

/** "FraxTok saved me 2 h 14 min" as a 1080x1920 picture for stories. Drawn on the phone, shared only by the user. */
final class SavedCard {
 private SavedCard(){}
 static final int W=1080,H=1920;
 private static final int INK=0xFF14211D,PAPER=0xFFF4EFE2,LIME=0xFFCDF24A;

 /** Splits "2 ч 14 мин" into lines of one number and its unit, so the number can be drawn large. */
 static String[][] lines(String duration){
  String[] p=duration.trim().split(" ");String[][] out=new String[p.length/2][];
  for(int i=0;i<out.length;i++)out[i]=new String[]{p[i*2],p[i*2+1]};
  return out;
 }
 /** Russian plural for "вставка": 1 вставка, 2 вставки, 5 вставок. */
 /** Skips were counted long before saved time was: an old counter next to a few seconds would look wrong, so it is left out. */
 static boolean countFits(long ms,int skips){return skips>0&&ms/skips>=2000;}
 static String inserts(int n){int a=n%10,b=n%100;return n+(a==1&&b!=11?" вставка":a>=2&&a<=4&&(b<12||b>14)?" вставки":" вставок");}

 private static void text(Canvas c,Paint p,String s,float x,float y,float size,int color,float max){
  p.setTextSize(size);float w=p.measureText(s);if(w>max)p.setTextSize(size*max/w);p.setColor(color);c.drawText(s,x,y,p);
 }
 static Bitmap draw(long savedMs,int skips){
  Bitmap b=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(INK);
  Paint bold=new Paint(Paint.ANTI_ALIAS_FLAG);bold.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));
  Paint plain=new Paint(Paint.ANTI_ALIAS_FLAG);plain.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
  text(c,plain,I18n.t("FraxTok сэкономил мне","FraxTok saved me"),90,400,76,PAPER,900);
  String[][] rows=lines(SkipStats.duration(savedMs,I18n.ru()));float y=690;
  for(String[] r:rows){text(c,bold,r[0],80,y,330,LIME,640);float x=80+bold.measureText(r[0])+36;text(c,bold,r[1],x,y,130,LIME,W-90-x);y+=300;}
  y-=160;text(c,plain,I18n.t("рекламы в TikTok","of TikTok ads"),90,y,76,PAPER,900);
  // A video timeline with the cut-out ad pieces: this is what the mod does.
  float top=1370;fill.setColor(0xFF2C3D37);c.drawRoundRect(90,top,990,top+34,17,17,fill);fill.setColor(PAPER);c.drawRoundRect(90,top,590,top+34,17,17,fill);
  fill.setColor(LIME);for(float x:new float[]{250,440,720}){c.drawRect(x,top-14,x+64,top+48,fill);}
  fill.setColor(PAPER);c.drawCircle(590,top+17,34,fill);
  if(countFits(savedMs,skips))text(c,plain,I18n.t("Пропущено: "+inserts(skips),"Skipped: "+skips),90,1520,56,PAPER,900);
  text(c,bold,"FraxTok",90,1720,92,PAPER,500);text(c,plain,"t.me/fraxtok",90,1790,46,0xFFA9B8B1,900);
  return b;
 }
 static void share(Activity a){
  long ms=SkipStats.savedMs();int skips=SkipStats.skips();
  if(skips<1){SkipStats.share(a);return;}
  send(a,()->draw(ms,skips),()->SkipStats.share(a));
 }
 interface Picture{Bitmap draw();}
 /** Saves the picture to Pictures/FraxTok and opens the share window. */
 static void send(Activity a,Picture picture,Runnable failed){
  if(Build.VERSION.SDK_INT<29){failed.run();return;}
  new Thread(()->{Uri uri=null;try{
    ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,"FraxTok-"+System.currentTimeMillis()+".png");v.put(MediaStore.MediaColumns.MIME_TYPE,"image/png");v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Pictures/FraxTok");v.put(MediaStore.MediaColumns.IS_PENDING,1);
    uri=a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new java.io.IOException("insert");
    Bitmap b=picture.draw();try(OutputStream out=a.getContentResolver().openOutputStream(uri)){if(out==null||!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException("write");}finally{b.recycle();}
    v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);a.getContentResolver().update(uri,v,null,null);
    final Uri ready=uri;a.runOnUiThread(()->{try{Intent i=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,ready).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(android.content.ClipData.newRawUri("",ready));a.startActivity(Intent.createChooser(i,I18n.t("Поделиться","Share")));}catch(Throwable t){failed.run();}});
   }catch(Throwable t){android.util.Log.w("AISkip","Saved card: "+t.getClass().getSimpleName());if(uri!=null)try{a.getContentResolver().delete(uri,null,null);}catch(Throwable ignored){}a.runOnUiThread(failed);}
  },"FraxTok-card").start();
 }
}

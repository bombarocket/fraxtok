package dev.aiskip;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * FraxTok branding on top of the bundled base mod (TikTok You 5.2).
 *
 * The base mod decrypts its UI strings and server URLs through StringFogRuntime, which is routed
 * through FastFog at build time; {@link #rewrite} adjusts those strings once, at decryption:
 * the product name becomes FraxTok, and the base mod's own servers (updates, badges, OTA sync,
 * device ping with SSAID) point to a closed local port, so nothing is sent to them and their
 * update prompts never appear. Strings that credit the original project's supporters or its
 * terms are left as they are. {@link #cleanSettings} removes the base mod's links (Telegram,
 * FAQ, donations, terms footer, its own update and statistics switches) from its settings screen
 * and points "Check for updates" at FraxTok's updater. Every feature switch stays.
 */
final class Brand {
 static final String NAME="FraxTok";
 static final String ORIGINAL="TikTok You";
 static final String DEAD="https://127.0.0.1:9/";
 /** The base mod's pink accent; FraxTok uses its own lime-green one (logo colour is #D7FF3A, darker here so white text and the lime logo both stand out). */
 static final String ORIGINAL_ACCENT="#FE2B54",ACCENT="#4E8A00";
 private static final String[] SERVERS={"https://api.ttyou.app/","https://tiktokyou.yzewe.ru/","https://tiktokyou-fb.yzewe.ru/"};
 private static final String[] LINKS={"https://t.me/tikyoutok","https://ttyou.app/","https://tiktokyou.ru/","https://t.me/tt_ubot"};

 private Brand(){}

 static String rewrite(String s){
  if(s==null||s.isEmpty())return s;
  if(s.equals(ORIGINAL_ACCENT))return ACCENT;
  for(String server:SERVERS)if(s.startsWith(server))return DEAD+s.substring(server.length());
  for(String link:LINKS)if(s.startsWith(link))return DEAD;
  if(s.indexOf(ORIGINAL)<0)return s;
  String low=s.toLowerCase(java.util.Locale.ROOT);
  // supporters of the original project and its terms keep the original name
  if(low.contains("разработ")||low.contains("develop")||low.contains("поддерж")||low.contains("support")||low.contains("соглаш")||low.contains("agree"))return s;
  return s.replace(ORIGINAL,NAME);
 }

 /** First launch: the base mod's consent sheet only links to the original project's site. */
 static void skipOriginalOnboarding(Context c){
  try{
   android.content.SharedPreferences p=c.getSharedPreferences("ttmod_settings",0);
   if(!p.getBoolean("startup_consent_accepted",false))p.edit().putBoolean("startup_consent_accepted",true).putBoolean("auto_updates_enable",false).commit();
  }catch(Throwable ignored){}
 }

 private static final String[] HIDE={
  "Поддержать разработку","Support development","Support the developers",
  "Сообщество","Community","Мы в Telegram","Telegram","Частые вопросы","FAQ",
  "Автоматические обновления","Automatic updates","Делиться анонимной статистикой","Share anonymous statistics",
  "Прочее","Other"}; // header of a section that only held the two switches above

 private static boolean pulled;
 /** Pulling the settings page down asks the base mod's old server, which answers with an error. Ask FraxTok's own updater instead. */
 static void pullToUpdate(ClassLoader cl){
  if(pulled)return;pulled=true;
  try{
   Class<?> back=Class.forName("Z.bd",true,cl),state=Class.forName("Z.cd",true,cl);Object quiet=null;for(Object s:state.getEnumConstants())if(((Enum<?>)s).ordinal()==1)quiet=s;final Object none=quiet;
   java.lang.reflect.Method done=back.getMethod("a",state),check=Class.forName("Z.dd",true,cl).getDeclaredMethod("a",boolean.class,back);
   top.canyie.pine.Pine.hook(check,new top.canyie.pine.callback.MethodHook(){@Override public void beforeCall(top.canyie.pine.Pine.CallFrame f){
    f.setResult(null);final Object answer=f.args[1];if(answer==null)return;
    Bridge.MAIN.postDelayed(()->{try{done.setAccessible(true);done.invoke(answer,none);}catch(Throwable t){android.util.Log.w("AISkip","Pull: "+t.getClass().getSimpleName());}},500);Updater.check(true);
   }});
  }catch(Throwable t){android.util.Log.w("AISkip","Pull to update: "+t.getClass().getSimpleName());}
 }

 static void cleanSettings(Activity a){
  try{View root=a.getWindow().getDecorView();walk(root,a);}catch(Throwable t){android.util.Log.w("AISkip","Brand clean: "+t.getClass().getSimpleName());}
 }

 private static void walk(View v,Activity a){
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)walk(g.getChildAt(i),a);return;}
  if(v instanceof android.widget.ImageView){tint((android.widget.ImageView)v);return;}
  if(!(v instanceof TextView))return;
  TextView t=(TextView)v;CharSequence cs=t.getText();if(cs==null)return;String s=cs.toString().trim();
  if(s.equals(ORIGINAL)){t.setText(NAME);return;}
  if(s.startsWith("Используя "+ORIGINAL)||s.startsWith("By using "+ORIGINAL)){hide(t);return;}
  if(s.matches("v\\d+\\.\\d+ \\(\\d+\\)")){t.setText(Updater.MOD_VERSION+" · "+I18n.t("на основе ","based on ")+ORIGINAL+" "+s.substring(1,s.indexOf(' ')));return;}
  if(s.equals("Проверить обновления")||s.equals("Check for updates")){
   View button=clickable(t);if(button!=null&&!"fraxtok-update".equals(button.getTag())){button.setTag("fraxtok-update");button.setOnClickListener(x->Updater.check(true));}
   return;
  }
  for(String h:HIDE)if(s.equals(h)){hide(t);return;}
 }

 /** Settings icons are one-colour glyphs (black in the base mod): FraxTok draws them in its accent. Colour icons (flags, avatars) stay. */
 private static void tint(android.widget.ImageView v){
  if("fraxtok-tint".equals(v.getTag()))return;
  android.graphics.drawable.Drawable d=v.getDrawable();if(!(d instanceof android.graphics.drawable.BitmapDrawable))return;
  android.graphics.Bitmap b=((android.graphics.drawable.BitmapDrawable)d).getBitmap();if(b==null||b.getWidth()>200||b.getHeight()>200)return;
  int opaque=0;float[] hsv=new float[3];
  for(int y=0;y<b.getHeight();y+=3)for(int x=0;x<b.getWidth();x+=3){int c=b.getPixel(x,y);if((c>>>24)<128)continue;android.graphics.Color.colorToHSV(c,hsv);if(hsv[1]>.25f&&hsv[2]>.2f)return;opaque++;}
  if(opaque<4)return;
  v.setColorFilter(android.graphics.Color.parseColor(ACCENT),android.graphics.PorterDuff.Mode.SRC_IN);v.setTag("fraxtok-tint");
 }

 /** Nearest clickable view among the text and its three closest parents (a settings row). */
 private static View clickable(View v){int depth=0;for(View x=v;x!=null&&depth<4;x=x.getParent() instanceof View?(View)x.getParent():null,depth++)if(x.isClickable())return x;return null;}

 private static void hide(View t){
  View row=clickable(t);if(row==null)row=t;
  row.setVisibility(View.GONE);
  // collapse a card that no longer shows anything
  for(View p=row.getParent() instanceof View?(View)row.getParent():null;p instanceof ViewGroup;p=p.getParent() instanceof View?(View)p.getParent():null){
   ViewGroup g=(ViewGroup)p;boolean any=false;for(int i=0;i<g.getChildCount();i++)if(g.getChildAt(i).getVisibility()==View.VISIBLE){any=true;break;}
   if(any||g.getChildCount()>12)break;g.setVisibility(View.GONE);
  }
 }
}

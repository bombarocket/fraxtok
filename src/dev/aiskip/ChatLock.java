package dev.aiskip;
import android.app.*;import android.os.SystemClock;import android.text.InputType;import android.view.*;import android.widget.*;import java.lang.reflect.*;import java.security.*;import top.canyie.pine.*;import top.canyie.pine.callback.MethodHook;

/**
 * PIN on chats. When a chat screen is created and the lock is on, a dialog asks for the PIN; cancel closes the chat.
 * The PIN is stored only as a salted SHA-256 hash. After a correct PIN, chats stay open for UNLOCK_MS.
 */
final class ChatLock {
 private ChatLock(){}
 static final String TAG="AISkipHooks";
 static final long UNLOCK_MS=5*60000L;
 static volatile long unlockedAt;

 static void install(ClassLoader cl){
  try{
   Class<?> root=Class.forName("com.ss.android.ugc.aweme.im.sdk.chat.ui.singleactivity.BaseChatRootFragment",false,cl);
   Method created=root.getDeclaredMethod("onViewCreated",View.class,android.os.Bundle.class);
   Pine.hook(created,new MethodHook(){@Override public void afterCall(Pine.CallFrame frame){
    try{if(enabled()&&locked(SystemClock.elapsedRealtime())){Activity a=(Activity)frame.thisObject.getClass().getMethod("getActivity").invoke(frame.thisObject);if(a!=null)ask(a);}}
    catch(Throwable error){android.util.Log.w(TAG,"Chat lock skipped",error);}
   }});
   android.util.Log.i(TAG,"Chat lock installed");
  }catch(Throwable error){android.util.Log.w(TAG,"Chat lock unavailable",error);}
 }

 static boolean enabled(){return Bridge.prefs!=null&&Bridge.prefs.getBoolean("chat_lock",false)&&!Bridge.prefs.getString("chat_lock_hash","").isEmpty();}
 static boolean locked(long now){return unlockedAt==0||now-unlockedAt>UNLOCK_MS;}

 static void ask(Activity a){
  EditText pin=new EditText(a);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);pin.setHint("• • • •");
  pin.setGravity(android.view.Gravity.CENTER);pin.setTextSize(28);pin.setLetterSpacing(0.4f);pin.setBackground(null);pin.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
  boolean dark=(a.getResources().getConfiguration().uiMode&48)==32;pin.setTextColor(dark?0xFFFFFFFF:0xFF161823);pin.setHintTextColor(0xFF8A8B91);
  android.graphics.drawable.GradientDrawable box=new android.graphics.drawable.GradientDrawable();box.setColor(dark?0xFF2F2F34:0xFFF1F1F2);box.setCornerRadius(Bridge.dp(a,12));
  FrameLayout wrap=new FrameLayout(a);int p=Bridge.dp(a,16);wrap.setPadding(p,Bridge.dp(a,4),p,Bridge.dp(a,8));pin.setBackground(box);pin.setPadding(p,Bridge.dp(a,12),p,Bridge.dp(a,12));wrap.addView(pin,new FrameLayout.LayoutParams(-1,-2));
  TextView error=new TextView(a);error.setTextColor(0xFFFE2C55);error.setTextSize(13);error.setGravity(android.view.Gravity.CENTER);
  final boolean[] ok={false};
  ViewGroup content=a.findViewById(android.R.id.content);if(content!=null&&content.findViewWithTag("fraxtok-chat-cover")!=null)return;View cover=new View(a);cover.setTag("fraxtok-chat-cover");cover.setBackgroundColor(dark?0xFF000000:0xFFFFFFFF);cover.setClickable(true);if(content!=null)content.addView(cover,new ViewGroup.LayoutParams(-1,-1));
  Runnable uncover=()->{if(content!=null)for(View v;(v=content.findViewWithTag("fraxtok-chat-cover"))!=null;)((ViewGroup)v.getParent()).removeView(v);};
  try{
   Object s=ModUi.sheet(a,I18n.t("Чат защищён","Chat locked"),I18n.t("Введи PIN, чтобы открыть переписку","Enter your PIN to open this chat"));
   LinearLayout body=ModUi.sheetContent(s);body.addView(wrap,new LinearLayout.LayoutParams(-1,-2));body.addView(error,new LinearLayout.LayoutParams(-1,-2));
   Dialog d=ModUi.sheetDialog(s);
   Runnable submit=()->{if(check(pin.getText().toString())){ok[0]=true;unlockedAt=SystemClock.elapsedRealtime();uncover.run();try{d.dismiss();}catch(Exception ignored){}}else{pin.setText("");error.setText(I18n.t("Неверный PIN","Wrong PIN"));}};
   Bridge.method(s.getClass(),"a",CharSequence.class,Runnable.class).invoke(s,I18n.t("Открыть","Open"),submit);
   pin.setOnEditorActionListener((v,id,e)->{submit.run();return true;});
   d.setOnDismissListener(x->{if(!ok[0]){uncover.run();a.onBackPressed();}});
   if(d.getWindow()!=null)d.getWindow().setDimAmount(0.95f);
   ModUi.showSheet(s);
   pin.requestFocus();if(d.getWindow()!=null)d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
  }catch(Throwable sheetError){
   android.util.Log.w(TAG,"Chat lock sheet fallback",sheetError);
   AlertDialog d=new AlertDialog.Builder(a).setTitle(I18n.t("Чат защищён","Chat locked")).setView(wrap).setCancelable(false).setPositiveButton(I18n.t("Открыть","Open"),null).setNegativeButton(I18n.t("Закрыть","Close"),(x,w)->{uncover.run();a.onBackPressed();}).create();
   d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{if(check(pin.getText().toString())){unlockedAt=SystemClock.elapsedRealtime();uncover.run();d.dismiss();}else{pin.setText("");pin.setError(I18n.t("Неверный PIN","Wrong PIN"));}}));
   d.show();
  }
 }

 static boolean check(String pin){
  String salt=Bridge.prefs.getString("chat_lock_salt",""),hash=Bridge.prefs.getString("chat_lock_hash","");
  return !hash.isEmpty()&&MessageDigest.isEqual(hash.getBytes(),hash(salt,pin).getBytes());
 }

 /** 4..8 digits. Returns false when the PIN is not valid. */
 static boolean setPin(String pin){
  if(!valid(pin))return false;
  byte[] b=new byte[16];new SecureRandom().nextBytes(b);String salt=hex(b);
  Bridge.prefs.edit().putString("chat_lock_salt",salt).putString("chat_lock_hash",hash(salt,pin)).putBoolean("chat_lock",true).apply();
  return true;
 }
 static boolean valid(String pin){return pin!=null&&pin.matches("[0-9]{4,8}");}

 static String hash(String salt,String pin){
  try{return hex(MessageDigest.getInstance("SHA-256").digest((salt+":"+pin).getBytes("UTF-8")));}catch(Exception e){throw new RuntimeException(e);}
 }
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format("%02x",x));return s.toString();}
}

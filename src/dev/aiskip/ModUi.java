package dev.aiskip;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.lang.reflect.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

final class ModUi {
 static final String TAG="ai-skip-settings-entry";
 static Activity rebuilt;
 static void attach(Activity a){
  if(a.getClass().getName().equals("com.ss.android.ugc.aweme.setting.ui.SettingContainerActivity")){settingsEntry(a);return;}
  if(a.getClass().getName().equals("Z.t5")){Brand.cleanSettings(a);return;}
  if(!a.getClass().getName().equals("Z.sf"))return;
  Brand.cleanSettings(a);Bridge.MAIN.postDelayed(()->Brand.cleanSettings(a),600);
  try{
   Object wf=Bridge.field(a,"f");if(wf==null||!wf.getClass().getName().equals("Z.wf"))return;
   Object theme=Bridge.field(wf,"b");LinearLayout root=(LinearLayout)Bridge.field(wf,"i");
   LinearLayout body=(LinearLayout)((ViewGroup)root.getChildAt(1)).getChildAt(1);
   if(body.findViewWithTag(TAG)!=null)return;
   QuietSave.ghostPage(a,theme);Brand.pullToUpdate(theme.getClass().getClassLoader());
   LinearLayout card=card(theme);card.setTag(TAG);
   if(Season.on())card.addView(row(theme,"ic_star",I18n.t("Итоги ","My ")+Season.year(java.util.Calendar.getInstance()),null,()->openPage(a,theme,I18n.t("Итоги года","My year"),b->{try{Recap.page(a,theme,b);}catch(Exception e){throw new RuntimeException(e);}})));
   TextView value=new TextView(a);value.setText(Bridge.enabled()?I18n.t("Включён","Enabled"):I18n.t("Настроить","Set up"));
   card.addView(row(theme,"ic_live",I18n.t("Автопропуск рекламы","AI Ad Skipper"),value,()->page(a,theme)));
   TextView privValue=new TextView(a);privValue.setText(ChatLock.enabled()?I18n.t("PIN включён","PIN on"):"");
   card.addView(row(theme,"ic_hideonline",I18n.t("Приватность и чаты","Privacy & chats"),privValue,()->privacyPage(a,theme)));
   TextView feedValue=new TextView(a);feedValue.setText(FeedFilters.active()?I18n.t("Фильтры включены","Filters on"):"");
   card.addView(row(theme,"ic_viewers_off",I18n.t("Фильтры ленты","Feed filters"),feedValue,()->feedPage(a,theme)));
   card.addView(row(theme,"ic_clock",I18n.t("История просмотров","Watch history"),value(a,WatchHistory.enabled()?I18n.t("Включена","On"):""),()->openPage(a,theme,I18n.t("История просмотров","Watch history"),b->{try{WatchHistory.page(a,theme,b);}catch(Exception e){throw new RuntimeException(e);}})));
   card.addView(row(theme,"ic_eye_closed",I18n.t("Подписчики","Followers"),null,()->openPage(a,theme,I18n.t("Подписчики","Followers"),b->{try{Followers.page(a,theme,b);}catch(Exception e){throw new RuntimeException(e);}})));
   card.addView(row(theme,"ic_star",I18n.t("Что нового","What’s new"),value(a,Updater.MOD_VERSION),()->Updater.showNotes(a,true)));
   if(Support.available())card.addView(row(theme,"ic_like",I18n.t("Поддержать FraxTok","Support FraxTok"),null,()->Support.open(a)));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=Bridge.dp(a,8);body.addView(card,1,lp);
   Season.decorate(a.findViewById(android.R.id.content),inset(a));
   // The base mod tints its icons once its theme has loaded; a card built before that keeps grey icons. Rebuild once.
   if(rebuilt!=a){rebuilt=a;Bridge.MAIN.postDelayed(()->{try{View old=body.findViewWithTag(TAG);if(old!=null&&!a.isFinishing()){body.removeView(old);attach(a);}}catch(Throwable ignored){}},700);}
  }catch(Throwable t){android.util.Log.w("AISkip","Settings attach: "+t.getClass().getSimpleName());}
 }
 static void settingsEntry(Activity a){
  try{
   FrameLayout root=a.findViewById(android.R.id.content);if(root==null||root.findViewWithTag("tt-you-settings-dock")!=null)return;
   int bottom=0;if(android.os.Build.VERSION.SDK_INT>=23&&root.getRootWindowInsets()!=null)bottom=root.getRootWindowInsets().getSystemWindowInsetBottom();
   int reserve=Bridge.dp(a,68)+bottom;
   for(int i=0;i<root.getChildCount();i++){View child=root.getChildAt(i);if(child.getLayoutParams() instanceof FrameLayout.LayoutParams){FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams((FrameLayout.LayoutParams)child.getLayoutParams());lp.bottomMargin+=reserve;child.setLayoutParams(lp);}}
   boolean dark=(a.getResources().getConfiguration().uiMode&48)==32;
   FrameLayout dock=new FrameLayout(a);dock.setTag("tt-you-settings-dock");dock.setBackgroundColor(dark?0xFF000000:0xFFF5F5F5);
   FrameLayout.LayoutParams dockLp=new FrameLayout.LayoutParams(-1,reserve,Gravity.BOTTOM);root.addView(dock,dockLp);
   TextView button=new TextView(a);button.setText(I18n.t("Настройки мода  ›","Mod Settings  ›"));button.setTextSize(16);button.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));button.setTextColor(0xFFFFFFFF);button.setGravity(Gravity.CENTER);button.setContentDescription(I18n.t("Открыть настройки "+Brand.NAME,"Open "+Brand.NAME+" Settings"));button.setClickable(true);button.setFocusable(true);
   GradientDrawable bg=new GradientDrawable();bg.setColor(0xFFFE2B54);bg.setCornerRadius(Bridge.dp(a,14));button.setBackground(bg);
   FrameLayout.LayoutParams buttonLp=new FrameLayout.LayoutParams(-1,Bridge.dp(a,48),Gravity.TOP);buttonLp.leftMargin=Bridge.dp(a,12);buttonLp.rightMargin=Bridge.dp(a,12);buttonLp.topMargin=Bridge.dp(a,8);dock.addView(button,buttonLp);
   button.setOnClickListener(v->{try{a.startActivity(new Intent().setClassName(a.getPackageName(),"Z.sf"));}catch(Exception e){Toast.makeText(a,I18n.t("Не удалось открыть настройки "+Brand.NAME,"Could not open "+Brand.NAME+" settings"),Toast.LENGTH_SHORT).show();}});
  }catch(Throwable t){android.util.Log.w("AISkip","Settings entry: "+t.getClass().getSimpleName());}
 }
 static LinearLayout card(Object theme)throws Exception{return (LinearLayout)Bridge.method(theme.getClass(),"c").invoke(theme);}
 static View row(Object theme,String icon,String text,TextView value,Runnable action)throws Exception{return (View)Bridge.method(theme.getClass(),"a",String.class,String.class,TextView.class,Runnable.class).invoke(theme,icon,text,value,action);}
 static int textColor(Object theme){try{return (Integer)Bridge.method(theme.getClass(),"e").invoke(theme);}catch(Exception ignored){return 0xFF161823;}}
 static View toggle(Activity a,Object theme,String text,String key,boolean defaultValue)throws Exception{return toggle(a,theme,text,key,defaultValue,"ic_live");}
 static View toggle(Activity a,Object theme,String text,String key,boolean defaultValue,String icon)throws Exception{
  Class<?> listener=Class.forName("Z.gi",true,theme.getClass().getClassLoader());
  Object proxy=java.lang.reflect.Proxy.newProxyInstance(listener.getClassLoader(),new Class<?>[]{listener},(p,m,args)->{
   if(m.getName().equals("a")){Bridge.prefs.edit().putBoolean(key,(Boolean)args[0]).apply();
    if((ExactDisplay.DATES.equals(key)||ExactDisplay.COUNTS.equals(key))&&(Boolean)args[0]){
     ClassLoader cl=a.getClassLoader();new Thread(()->ExactDisplay.install(cl),"FraxTok-display").start();
    }
    Bridge.changed();return null;}
   if(m.getName().equals("hashCode"))return System.identityHashCode(p);if(m.getName().equals("equals"))return p==args[0];return "AI skip option";
  });
  return (View)Bridge.method(theme.getClass(),"a",String.class,String.class,boolean.class,listener).invoke(theme,text,icon,Bridge.prefs.getBoolean(key,defaultValue),proxy);
 }
 /** A checkbox that only changes what playback does with ready marks: unlike toggle() it must not drop the analysis. */
 static View kindToggle(Activity a,Object theme,AdCategory kind,TextView summary)throws Exception{
  Class<?> listener=Class.forName("Z.gi",true,theme.getClass().getClassLoader());
  Object proxy=java.lang.reflect.Proxy.newProxyInstance(listener.getClassLoader(),new Class<?>[]{listener},(p,m,args)->{
   if(m.getName().equals("a")){int off=AdCategory.off();Bridge.prefs.edit().putInt(AdCategory.PREF,(Boolean)args[0]?off&~kind.bit():off|kind.bit()).apply();summary.setText(kindSummary());Timeline.invalidateAll();return null;}
   if(m.getName().equals("hashCode"))return System.identityHashCode(p);if(m.getName().equals("equals"))return p==args[0];return "Ad kind option";
  });
  return (View)Bridge.method(theme.getClass(),"a",String.class,String.class,boolean.class,listener).invoke(theme,kind.title(),kind.icon,!kind.off(AdCategory.off()),proxy);
 }
 /** A switch that does not touch the ad analysis. */
 static View quiet(Object theme,String text,String icon,String key,boolean defaultValue,Runnable after)throws Exception{
  Class<?> listener=Class.forName("Z.gi",true,theme.getClass().getClassLoader());
  Object proxy=java.lang.reflect.Proxy.newProxyInstance(listener.getClassLoader(),new Class<?>[]{listener},(p,m,args)->{
   if(m.getName().equals("a")){Bridge.prefs.edit().putBoolean(key,(Boolean)args[0]).apply();if(after!=null)after.run();return null;}
   if(m.getName().equals("hashCode"))return System.identityHashCode(p);if(m.getName().equals("equals"))return p==args[0];return "FraxTok option";
  });
  return (View)Bridge.method(theme.getClass(),"a",String.class,String.class,boolean.class,listener).invoke(theme,text,icon,Bridge.prefs.getBoolean(key,defaultValue),proxy);
 }
 static int inset(Activity a){try{return (Integer)Bridge.field(a,"b");}catch(Throwable t){return 0;}}
 static View shareToggle(Activity a,Object theme)throws Exception{
  Class<?> listener=Class.forName("Z.gi",true,theme.getClass().getClassLoader());
  Object proxy=java.lang.reflect.Proxy.newProxyInstance(listener.getClassLoader(),new Class<?>[]{listener},(p,m,args)->{
   if(m.getName().equals("a")){Bridge.prefs.edit().putInt(AdBase.SHARE,(Boolean)args[0]?1:2).apply();return null;}
   switch(m.getName()){case "hashCode":return System.identityHashCode(p);case "equals":return p==args[0];case "toString":return "FraxTok share";default:return null;}
  });
  return (View)Bridge.method(theme.getClass(),"a",String.class,String.class,boolean.class,listener).invoke(theme,I18n.t("Делиться найденной рекламой","Share ads I find"),"ic_share",Bridge.prefs.getInt(AdBase.SHARE,0)==1,proxy);
 }
 static String kindSummary(){int n=AdCategory.count(AdCategory.off()),all=AdCategory.values().length;return n==all?I18n.t("Все","All"):n+I18n.t(" из "," of ")+all;}
 static void kinds(Activity a,Object theme,LinearLayout body,TextView summary){try{
  heading(a,theme,body,I18n.t("Пропускать автоматически","Skip automatically"));LinearLayout card=card(theme);body.addView(card);
  for(AdCategory kind:AdCategory.values())card.addView(kindToggle(a,theme,kind,summary));
  note(a,theme,body,I18n.t("Снятая галочка не прячет рекламу: на шкале останется голубая отметка, а на видео кнопка «Пропустить». Вид определяется по тексту самой рекламы, без запросов.","Unticked ads keep a blue mark on the timeline and a Skip button. The kind is read from the ad's own text, with no requests."));
 }catch(Throwable t){android.util.Log.w("AISkip","Kinds page: "+t.getClass().getSimpleName());}}
 static void heading(Activity a,Object theme,LinearLayout body,String text){TextView t=new TextView(a);t.setText(text);t.setTextColor(0xFF888888);t.setTextSize(14);t.setPadding(Bridge.dp(a,16),Bridge.dp(a,18),Bridge.dp(a,16),Bridge.dp(a,8));body.addView(t);}
 static void note(Activity a,Object theme,LinearLayout body,String text){TextView t=new TextView(a);t.setText(text);t.setTextSize(13);t.setTextColor(0xFF858585);t.setPadding(Bridge.dp(a,16),Bridge.dp(a,8),Bridge.dp(a,16),Bridge.dp(a,8));t.setLineSpacing(Bridge.dp(a,2),1);body.addView(t);}
 static TextView value(Activity a,String text){TextView v=new TextView(a);v.setText(text);return v;}
 static void page(Activity a,Object theme){openPage(a,theme,I18n.t("Автопропуск рекламы","AI Ad Skipper"),body->adSkip(a,theme,body));}
 static void feedPage(Activity a,Object theme){openPage(a,theme,I18n.t("Лента","Feed"),body->feed(a,theme,body));}
 static void feed(Activity a,Object theme,LinearLayout body){try{
  heading(a,theme,body,I18n.t("Что скрывать","Hide from feed"));LinearLayout card=card(theme);body.addView(card);
  card.addView(toggle(a,theme,I18n.t("Видео «Сгенерировано ИИ»","AI-generated videos"),FeedFilters.HIDE_AI,false,"ic_viewers_off"));
  TextView min=value(a,seconds(Bridge.prefs.getInt(FeedFilters.MIN,0)));
  card.addView(row(theme,"ic_clock",I18n.t("Короче чем","Shorter than"),min,()->lengthSheet(a,theme,FeedFilters.MIN,new int[]{0,5,10,15,30},min)));
  TextView max=value(a,seconds(Bridge.prefs.getInt(FeedFilters.MAX,0)));
  card.addView(row(theme,"ic_clock",I18n.t("Длиннее чем","Longer than"),max,()->lengthSheet(a,theme,FeedFilters.MAX,new int[]{0,60,180,300,600},max)));
  TextView count=value(a,String.valueOf(FeedFilters.authors().size()));
  card.addView(row(theme,"ic_eye_closed",I18n.t("Скрытые авторы","Hidden authors"),count,()->authorsSheet(a,theme,count)));
  heading(a,theme,body,I18n.t("Управление","Controls"));LinearLayout control=card(theme);body.addView(control);
  control.addView(quiet(theme,I18n.t("Листать кнопками громкости","Scroll with volume keys"),"ic_settings",Controls.VOLUME,false,null));
  control.addView(quiet(theme,I18n.t("Листать с наушников","Scroll with headset buttons"),"ic_live",Controls.HEADSET,false,()->{if(!Controls.on(Controls.HEADSET))Controls.stop();}));
  control.addView(quiet(theme,I18n.t("Кнопки на паузе: текст, часть 2","Pause buttons: text, part 2"),"ic_star",PauseBar.KEY,true,null));
  control.addView(quiet(theme,I18n.t("Вернуть ролик после обновления ленты","Offer the last video after a refresh"),"ic_restart",Recent.KEY,true,null));
  note(a,theme,body,I18n.t("Громкость меняется, если кнопку держать. На наушниках листают кнопки «вперёд» и «назад», пауза ставит видео на паузу. Последние 30 роликов лежат в «Истории просмотров», даже если она выключена.","Hold a volume key to change the volume. On a headset, next and previous scroll and pause pauses the video. The last 30 videos are listed in Watch history even when it is off."));
  heading(a,theme,body,I18n.t("Отображение","Display"));LinearLayout display=card(theme);body.addView(display);
  display.addView(toggle(a,theme,I18n.t("Точные числа","Full counts"),ExactDisplay.COUNTS,false,"ic_settings"));
  display.addView(toggle(a,theme,I18n.t("Дата и время публикации","Publication date and time"),ExactDisplay.DATES,false,"ic_clock"));
  TextView friends=value(a,Friends.modeName(Friends.mode()));
  display.addView(row(theme,"ic_viewers_off",I18n.t("Кнопка «Друзья»","Friends button"),friends,()->Friends.choose(a,()->friends.setText(Friends.modeName(Friends.mode())))));
  note(a,theme,body,I18n.t("Числа и даты изменятся при следующей загрузке роликов и комментариев. Время местное.","Counts and dates update when videos and comments reload. Times are local."));
  note(a,theme,body,I18n.t("ИИ-видео скрываются по пометке самого TikTok: если автор её не поставил и TikTok не распознал, видео останется. Скрытый автор не блокируется и ничего не узнаёт. Видео FraxTok не скрываются.","AI videos are hidden by TikTok's own label. A hidden author is not blocked and is not notified."));
 }catch(Throwable t){android.util.Log.w("AISkip","Feed page: "+t.getClass().getSimpleName());}}
 static String seconds(int s){return s<=0?I18n.t("Не скрывать","Off"):s<60?s+I18n.t(" с"," s"):(s/60)+I18n.t(" мин"," min");}
 static void lengthSheet(Activity a,Object theme,String key,int[] options,TextView value){try{Object s=sheet(a,I18n.t("Длина видео","Video length"),I18n.t("Видео за этой границей не попадут в ленту.","Videos past this limit are dropped from the feed."));
  for(int n:options)sheetContent(s).addView(row(theme,"ic_clock",seconds(n),null,()->{Bridge.prefs.edit().putInt(key,n).apply();value.setText(seconds(n));try{sheetDialog(s).dismiss();}catch(Exception ignored){}}));showSheet(s);}catch(Throwable ignored){}}
 static void authorsSheet(Activity a,Object theme,TextView count){
  try{Object s=sheet(a,I18n.t("Скрытые авторы","Hidden authors"),I18n.t("Нажми на автора, чтобы вернуть его в ленту.","Tap an author to show them again."));LinearLayout body=sheetContent(s);
   EditText handle=new EditText(a);handle.setSingleLine(true);handle.setTextColor(textColor(theme));handle.setHint("@nick");body.addView(handle,new LinearLayout.LayoutParams(-1,-2));
   for(String h:new java.util.TreeSet<>(FeedFilters.authors()))body.addView(row(theme,"ic_eye_closed","@"+h,null,()->{FeedFilters.hideAuthor(h,false);count.setText(String.valueOf(FeedFilters.authors().size()));try{sheetDialog(s).dismiss();}catch(Exception ignored){}}));
   Bridge.method(s.getClass(),"a",CharSequence.class,Runnable.class).invoke(s,I18n.t("Скрыть","Hide"),(Runnable)()->{String h=handle.getText().toString().trim();if(Badges.handleOf(h.startsWith("@")?h:"@"+h)==null){Toast.makeText(a,I18n.t("Неверный @ник","Invalid @handle"),Toast.LENGTH_SHORT).show();return;}FeedFilters.hideAuthor(h,true);count.setText(String.valueOf(FeedFilters.authors().size()));try{sheetDialog(s).dismiss();}catch(Exception ignored){}});showSheet(s);
  }catch(Throwable ignored){}
 }
 static void privacyPage(Activity a,Object theme){openPage(a,theme,I18n.t("Приватность и чаты","Privacy & chats"),body->privacy(a,theme,body));}
 static Dialog current;
 static void openPage(Activity a,Object theme,String title,Consumer<LinearLayout> content){
  try{
   Dialog dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);current=dialog;
   ClassLoader cl=theme.getClass().getClassLoader();Class<?> sf=Class.forName("Z.sf",true,cl),hi=theme.getClass(),ag=Class.forName("Z.ag",true,cl);
   int top=(Integer)Bridge.field(a,"b"),bottom=(Integer)Bridge.field(a,"c");
   Object builder=ag.getConstructor(sf,hi,int.class,int.class,Consumer.class).newInstance(a,theme,top,bottom,(Consumer<Object>)x->{});
   View frame=(View)Bridge.method(ag,"a",String.class,Consumer.class).invoke(builder,title,(Consumer<LinearLayout>)body->{
    try{
     content.accept(body);
    }catch(Throwable t){note(a,theme,body,I18n.t("Не удалось открыть настройки: ","Could not load settings: ")+t.getClass().getSimpleName());}
   });
   if(frame instanceof ViewGroup){ViewGroup g=(ViewGroup)frame;for(int i=0;i<g.getChildCount();i++)if(g.getChildAt(i) instanceof ImageView)g.getChildAt(i).setOnClickListener(v->dialog.dismiss());}
   dialog.setContentView(frame);Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);w.setStatusBarColor(0);w.setNavigationBarColor(0);w.getDecorView().setSystemUiVisibility(a.getWindow().getDecorView().getSystemUiVisibility());}
   dialog.show();if(w!=null){w.setLayout(-1,-1);boolean dark=(Boolean)Bridge.field(theme,"b");w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));}
  }catch(Throwable t){Toast.makeText(a,I18n.t("Не удалось открыть раздел AI","Could not open AI section"),Toast.LENGTH_SHORT).show();android.util.Log.w("AISkip","Settings page: "+t.getClass().getSimpleName());}
 }
 static Object sheet(Activity a,String title,String subtitle)throws Exception{
  Class<?> cls=Class.forName("Z.fc",true,a.getClassLoader());Object fc=cls.getConstructor(Activity.class).newInstance(a);Bridge.method(cls,"b",CharSequence.class).invoke(fc,title);if(subtitle!=null)Bridge.method(cls,"a",CharSequence.class).invoke(fc,subtitle);return fc;
 }
 static LinearLayout sheetContent(Object sheet)throws Exception{return (LinearLayout)Bridge.method(sheet.getClass(),"a").invoke(sheet);}
 static Dialog sheetDialog(Object sheet)throws Exception{return (Dialog)Bridge.field(sheet,"b");}
 static void showSheet(Object sheet)throws Exception{Bridge.method(sheet.getClass(),"g").invoke(sheet);}
 static String modelLabel(String id){return id.replace("gemini-", "Gemini ").replace("-preview", "");}
 static void providers(Activity a,Object theme,Dialog parent){try{Object sheet=sheet(a,I18n.t("Сервис анализа","AI Provider"),I18n.t("Отдельный ключ для каждого сервиса. Платные модели и автоматический переход между сервисами отключены.","Each provider uses its own key. Paid models and automatic cross-provider switching are disabled."));for(String id:new String[]{"gemini","openrouter"})sheetContent(sheet).addView(row(theme,"ic_live",id.equals("gemini")?"Google Gemini":I18n.t("OpenRouter · эксперимент","OpenRouter · experimental"),null,()->{Bridge.prefs.edit().putString("provider",id).apply();Bridge.changed();ModelCatalog.refresh(true);try{sheetDialog(sheet).dismiss();parent.dismiss();page(a,theme);}catch(Exception ignored){}}));showSheet(sheet);}catch(Throwable ignored){}}
 static void models(Activity a,Object theme,TextView value){
  try{Object s=sheet(a,I18n.t("Бесплатная модель","Free Model"),Providers.external()?I18n.t("Только подтверждённые модели :free с видео, звуком и нулевой ценой. Сначала обнови список моделей.","Strictly verified :free multimodal models with zero cost. Refresh models first."):I18n.t("Только модели с ненулевой бесплатной квотой на твоём скриншоте. Остаток квоты проекта проверяется по ответам API.","Free-tier Gemini models only. Live project quota is tracked from API responses."));LinearLayout body=sheetContent(s);
   java.util.List<String> ids=new java.util.ArrayList<>();if(Providers.external())ids.addAll(Bridge.prefs.getStringSet("or_free_video_models",java.util.Collections.emptySet()));else ids.addAll(java.util.Arrays.asList(FreeModels.GOOGLE));
   for(String id:ids){TextView checked=value(a,id.equals(Providers.model())?"✓":"");body.addView(row(theme,"ic_live",modelLabel(id),checked,()->{Bridge.prefs.edit().putString(Providers.modelName(),id).apply();Bridge.changed();value.setText(modelLabel(id));try{sheetDialog(s).dismiss();}catch(Exception ignored){}}));}if(ids.isEmpty())note(a,theme,body,I18n.t("Список пуст. Нажми «Проверить модели и подключение».","List is empty. Tap \"Test key & refresh models\"."));showSheet(s);
  }catch(Throwable ignored){}
 }
 static void ahead(Activity a,Object theme,TextView value){try{Object s=sheet(a,I18n.t("Роликов наперёд","Prefetch ahead"),I18n.t("0 — только текущий. 1 — следующий готовится одновременно на Wi-Fi. На мобильной сети подготовка наперёд выключена автоматически.","0 — active video only. 1 — prefetch next video on Wi-Fi. Prefetch is off on mobile data."));for(int n:new int[]{0,1})sheetContent(s).addView(row(theme,"ic_autotease",String.valueOf(n),null,()->{Bridge.prefs.edit().putInt("ahead",n).apply();Bridge.changed();value.setText(String.valueOf(n));try{sheetDialog(s).dismiss();}catch(Exception ignored){}}));showSheet(s);}catch(Throwable ignored){}}
 static void mediaCap(Activity a,Object theme,TextView value){try{Object s=sheet(a,I18n.t("Медиатрафик анализа в сутки","Daily analysis traffic cap"),I18n.t("При достижении лимита новые видео не загружаются. Сохранённые результаты остаются доступны.","Stops new media downloads once reached; cached ad marks still work."));for(int n:new int[]{25,50,100,250,500})sheetContent(s).addView(row(theme,"ic_settings",n+I18n.t(" МиБ"," MiB"),null,()->{Bridge.prefs.edit().putInt("media_cap_mib",n).apply();Bridge.changed();value.setText(n+I18n.t(" МиБ"," MiB"));try{sheetDialog(s).dismiss();}catch(Exception ignored){}}));showSheet(s);}catch(Throwable ignored){}}
 static void batteryLevel(Activity a,Object theme,TextView value){try{Object s=sheet(a,I18n.t("Порог экономии заряда","Battery saver threshold"),I18n.t("Ниже этого заряда без зарядки тяжёлая проверка на паузе.","Below this level, when not charging, heavy checks pause."));for(int n:new int[]{10,15,20,30,50})sheetContent(s).addView(row(theme,"ic_settings",n+"%",null,()->{Bridge.prefs.edit().putInt("battery_saver_level",n).apply();Bridge.changed();value.setText(n+"%");try{sheetDialog(s).dismiss();}catch(Exception ignored){}}));showSheet(s);}catch(Throwable ignored){}}
 static void dailyCap(Activity a,Object theme,TextView value){try{Object s=sheet(a,I18n.t("Запросов API в сутки","Daily mobile API limit"),I18n.t("Счётчик этого устройства. Google также учитывает обращения с других устройств проекта.","Device counter; Google also enforces shared project limits across devices."));for(int n:new int[]{50,100,200,400,500})sheetContent(s).addView(row(theme,"ic_settings",String.valueOf(n),null,()->{Bridge.prefs.edit().putInt("daily_cap",n).apply();Bridge.changed();value.setText(String.valueOf(n));try{sheetDialog(s).dismiss();}catch(Exception ignored){}}));showSheet(s);}catch(Throwable ignored){}}
 static void notes(Activity a,Object theme,TextView count){
  try{Object s=sheet(a,I18n.t("Заметки о людях","Notes about people"),I18n.t("Видна только тебе, рядом с @ником в профиле. Пустая заметка удаляет её.","Only you see it, next to the @handle on their profile. Empty text deletes it."));LinearLayout body=sheetContent(s);
   EditText handle=new EditText(a);handle.setSingleLine(true);handle.setTextColor(textColor(theme));handle.setHint("@nick");body.addView(handle,new LinearLayout.LayoutParams(-1,-2));
   EditText note=new EditText(a);note.setSingleLine(true);note.setTextColor(textColor(theme));note.setHint(I18n.t("Заметка","Note"));note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(Notes.MAX)});body.addView(note,new LinearLayout.LayoutParams(-1,-2));
   for(String h:Notes.handles())body.addView(row(theme,"ic_settings","@"+h+" · "+Notes.get(h),null,()->{handle.setText("@"+h);note.setText(Notes.get(h));}));
   Bridge.method(s.getClass(),"a",CharSequence.class,Runnable.class).invoke(s,I18n.t("Сохранить","Save"),(Runnable)()->{if(!Notes.set(handle.getText().toString(),note.getText().toString()))Toast.makeText(a,I18n.t("Неверный @ник","Invalid @handle"),Toast.LENGTH_SHORT).show();else{count.setText(String.valueOf(Notes.handles().size()));try{sheetDialog(s).dismiss();}catch(Exception ignored){}}});showSheet(s);
  }catch(Throwable ignored){}
 }
 static void chatPin(Activity a,Object theme,TextView value){
  try{Object s=sheet(a,I18n.t("PIN на чаты","PIN for chats"),I18n.t("4–8 цифр. Хранится только хэш. Пустое поле выключает защиту.","4–8 digits. Only a hash is stored. Leave empty to turn it off."));LinearLayout body=sheetContent(s);
   EditText input=new EditText(a);input.setSingleLine(true);input.setTextColor(textColor(theme));input.setHint("PIN");input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);body.addView(input,new LinearLayout.LayoutParams(-1,-2));
   Bridge.method(s.getClass(),"a",CharSequence.class,Runnable.class).invoke(s,I18n.t("Сохранить","Save"),(Runnable)()->{String p=input.getText().toString().trim();
    if(p.isEmpty())Bridge.prefs.edit().putBoolean("chat_lock",false).remove("chat_lock_hash").remove("chat_lock_salt").apply();
    else if(!ChatLock.setPin(p)){Toast.makeText(a,I18n.t("Нужно 4–8 цифр","Use 4–8 digits"),Toast.LENGTH_SHORT).show();return;}
    value.setText(ChatLock.enabled()?I18n.t("Включён","On"):I18n.t("Выключен","Off"));try{sheetDialog(s).dismiss();}catch(Exception ignored){}});showSheet(s);
  }catch(Throwable ignored){}
 }
 static void chatStats(Activity a){
  new Thread(()->{java.util.List<ChatStats.Result> list=ChatStats.load(15);StringBuilder s=new StringBuilder();
   for(ChatStats.Result r:list)s.append(r.who).append('\n').append(ChatStats.line(r,I18n.ru())).append("\n\n");
   String text=s.length()==0?I18n.t("Переписок пока нет.","No chats yet."):s.toString().trim();
   a.runOnUiThread(()->{ScrollView sv=new ScrollView(a);TextView t=new TextView(a);t.setText(text);t.setTextIsSelectable(true);int p=(int)(20*a.getResources().getDisplayMetrics().density);t.setPadding(p,p/2,p,p/2);sv.addView(t);
    try{Object sh=sheet(a,I18n.t("Статистика переписки","Chat statistics"),I18n.t("Считается на телефоне, никуда не отправляется","Computed on this phone, never sent anywhere"));t.setTextSize(15);t.setLineSpacing(0,1.2f);sheetContent(sh).addView(sv,new LinearLayout.LayoutParams(-1,Math.min(Bridge.dp(a,420),a.getResources().getDisplayMetrics().heightPixels*2/3)));showSheet(sh);}catch(Throwable e){new AlertDialog.Builder(a).setView(sv).setPositiveButton("OK",null).show();}});
  },"fraxtok-chat-stats").start();
 }
 static void key(Activity a,Object theme,TextView value){
  try{Object s=sheet(a,I18n.t("Ключ ","API Key · ")+Providers.label(),I18n.t("Сохраняется только на этом устройстве.","Stored locally on this device only."));LinearLayout body=sheetContent(s);EditText input=new EditText(a);input.setSingleLine(true);input.setTextColor(textColor(theme));input.setHint(I18n.t("Вставь ключ API","Paste API key"));input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);input.setText(Providers.key());body.addView(input,new LinearLayout.LayoutParams(-1,-2));
   Bridge.method(s.getClass(),"a",CharSequence.class,Runnable.class).invoke(s,I18n.t("Сохранить","Save"),(Runnable)()->{Bridge.prefs.edit().putString(Providers.keyName(),input.getText().toString().trim()).apply();Bridge.changed();ModelCatalog.refresh(true);value.setText(input.getText().length()>0?I18n.t("Настроен","Configured"):I18n.t("Не задан","Not set"));try{sheetDialog(s).dismiss();}catch(Exception ignored){}});showSheet(s);
  }catch(Throwable ignored){}
 }
 static void ping(Activity a){
  if(!Providers.external()&&Providers.key().isEmpty()){Toast.makeText(a,I18n.t("Сначала добавь ключ API","Add an API key first"),Toast.LENGTH_SHORT).show();return;}
  ModelCatalog.refresh(true);Toast.makeText(a,I18n.t("Проверяем ключ и модели без пробной генерации","Testing key & refreshing model list"),Toast.LENGTH_SHORT).show();
 }
 static void adSkip(Activity a,Object theme,LinearLayout body){adSkip(a,theme,body,false);}
 static void adSkip(Activity a,Object theme,LinearLayout body,boolean adv){Dialog dialog=current;try{
     LinearLayout sink=adv?body:new LinearLayout(a);
     if(!adv){
      LinearLayout top=card(theme);body.addView(top);
      top.addView(toggle(a,theme,I18n.t("Включить анализ рекламы","Enable ad analysis"),"enabled",true));
      top.addView(toggle(a,theme,I18n.t("Пропускать автоматически","Auto-skip ads"),"auto",true));
      TextView kinds=value(a,kindSummary());
      top.addView(row(theme,"ic_ads",I18n.t("Какую рекламу пропускать","Which ads to skip"),kinds,()->openPage(a,theme,I18n.t("Какую рекламу пропускать","Which ads to skip"),b->kinds(a,theme,b,kinds))));
      top.addView(toggle(a,theme,I18n.t("Отмечать рекламу на шкале","Show ad markers on timeline"),"marks",true));
      top.addView(quiet(theme,I18n.t("Закрывать баннеры, которые висят весь ролик","Cover banners that stay for the whole video"),"ic_viewers_off",Cover.KEY,true,null));
      top.addView(toggle(a,theme,I18n.t("Кнопка «Сообщить» на паузе","«Report» button on pause"),"report_chip",true));
      top.addView(toggle(a,theme,I18n.t("Общая база рекламы","Shared ad list"),"ad_base",true));
      top.addView(shareToggle(a,theme));
      top.addView(row(theme,"ic_settings",I18n.t("Все настройки","All settings"),null,()->openPage(a,theme,I18n.t("Все настройки","All settings"),b->adSkip(a,theme,b,true))));
      note(a,theme,body,I18n.t("Мод не нашёл рекламу? Поставь видео на паузу на рекламе и нажми сверху «Тут реклама?».","Missed an ad? Pause the video on it and tap “Ad here?” at the top."));
      heading(a,theme,body,I18n.t("Статистика","Statistics"));LinearLayout st=card(theme);body.addView(st);
      st.addView(row(theme,"ic_ads",I18n.t("Пропущено реклам","Ads skipped"),value(a,String.valueOf(SkipStats.skips())),()->{}));
      st.addView(row(theme,"ic_clock",I18n.t("Сэкономлено времени","Time saved"),value(a,SkipStats.duration(SkipStats.savedMs(),I18n.ru())),()->{}));
      st.addView(row(theme,"ic_share",I18n.t("Поделиться","Share"),null,()->SavedCard.share(a)));
     }
     LinearLayout main=card(theme);sink.addView(main);
     main.addView(toggle(a,theme,I18n.t("Включить анализ рекламы","Enable ad analysis"),"enabled",true));
     main.addView(row(theme,"ic_live",I18n.t("Тут реклама, мод не нашёл","Report a missed ad"),null,()->AdReport.missed(a)));
     main.addView(toggle(a,theme,I18n.t("Пропускать автоматически","Auto-skip verified ads"),"auto",true));
     main.addView(toggle(a,theme,I18n.t("Пропускать всю найденную рекламу (агрессивно)","Skip every detected ad (aggressive)"),"skip_all",true));
     main.addView(toggle(a,theme,I18n.t("Уточнять границы вставок","Refine banner & pitch boundaries"),"precise",true));
     main.addView(toggle(a,theme,I18n.t("Отмечать рекламу на шкале","Show ad markers on timeline"),"marks",true));
     main.addView(toggle(a,theme,I18n.t("Расширенный поиск рекламных вставок","Extended sponsor & banner recall"),"high_recall",true));
     main.addView(toggle(a,theme,I18n.t("Быстрый анализ","Fast analysis"),"fast_analysis",true));
     main.addView(toggle(a,theme,I18n.t("Экономить токены на мобильной сети","Save tokens on mobile data"),"economy",true));
     main.addView(toggle(a,theme,I18n.t("Показывать ошибки анализа","Show analysis error chips"),"error_messages",true));
     main.addView(toggle(a,theme,I18n.t("Проверять обновления мода","Check for mod updates"),"auto_update_check",true));
     main.addView(toggle(a,theme,I18n.t("Анонимная статистика (раз в день, без данных)","Anonymous usage count (once a day, no data)"),"anon_stats",true));
     note(a,theme,sink,I18n.t(
      "Для коротких рекламных баннеров уточняется появление и исчезновение картинки, включая её анимацию. Название бренда или логотип на одежде сами по себе больше не считаются рекламным предложением. Старые отметки с неподтверждёнными границами остаются ручными до новой проверки.",
      "Short animated sponsor banners are aligned to their exact entrance and exit frames. Bare brand names or clothing logos alone are ignored. Older unverified markers stay manual until re-scanned."
     ));
     heading(a,theme,sink,I18n.t("Батарея","Battery"));LinearLayout battery=card(theme);sink.addView(battery);
     battery.addView(toggle(a,theme,I18n.t("Экономия заряда","Battery saver"),"battery_saver",true,"ic_cp_battery"));
     TextView batteryLevel=value(a,Bridge.prefs.getInt("battery_saver_level",20)+"%");
     battery.addView(row(theme,"ic_settings",I18n.t("Включать при заряде","Turn on at"),batteryLevel,()->batteryLevel(a,theme,batteryLevel)));
     note(a,theme,sink,I18n.t("Когда заряд ниже порога и телефон не заряжается, мод ставит на паузу тяжёлую локальную проверку: распознавание баннеров, речь и анализ следующих видео. Уже найденная реклама пропускается как обычно. На зарядке всё включается само.","Below the threshold and not charging, heavy local checks pause: banner OCR, speech and analysing upcoming videos. Ads already found still skip. Everything resumes on its own while charging."));
     heading(a,theme,sink,I18n.t("Локальная проверка · эксперимент","On-device mode · experimental"));LinearLayout local=card(theme);sink.addView(local);
     local.addView(toggle(a,theme,I18n.t("Только локально: без API","Offline only: no API"),"local_speech",false));
     local.addView(toggle(a,theme,I18n.t("Локальный резерв при лимите облака","Offline fallback when quota limited"),"local_on_quota",true));
     local.addView(toggle(a,theme,I18n.t("Скрытые субтитры (Vosk) без авторских","Local speech captions (Vosk)"),"hidden_captions",true));
     note(a,theme,sink,I18n.t(
      "По умолчанию основной режим — Gemini. При исчерпании квоты или недоступности облака включается локальный резерв для текущего ролика, без новых запросов ИИ. Ранее подтверждённые вставки берутся из кеша с автопропуском. Новые речевые отметки требуют кнопки: лёгкая модель пропускает часть рекламы. Резерв можно выключить.",
      "Gemini is the default engine. When cloud quota runs out or is unreachable, local fallback scans the current video without API requests. Previously verified breaks from cache auto-skip; new offline speech marks show a manual Skip button."
     ));
     note(a,theme,sink,I18n.t(
      "В режиме «Только локально» Gemini и другие API не используются, облачных квот нет. Русская модель встроена. На мобильной сети сначала кеш, затем только связанный звук, если TikTok его предоставил; иначе загрузка видео с лимитом трафика. Локальный разбор расходует память и батарею. Ищет явные предложения, промокоды и призывы перейти/скачать. Названия и немые баннеры может пропустить. Жёлтые отметки и кнопка пропуска: точные границы речи автоматически не подтверждаются. Выключи этот режим, чтобы вернуть Gemini.",
      "In Offline-only mode, cloud APIs are disabled and no API quota is used. Uses the built-in Vosk Russian speech model directly on device (uses RAM/battery). Finds spoken offers, promo codes and CTAs, but may miss silent overlays or non-Russian speech. Turn off to return to Gemini."
     ));
     local.addView(toggle(a,theme,I18n.t("Проверять баннеры без API (OCR)","Scan banners offline (OCR)"),"local_visual",true));
     local.addView(toggle(a,theme,I18n.t("Автопропуск в локальном режиме","Auto-skip confident local ads"),"local_auto",true));
     local.addView(toggle(a,theme,I18n.t("Gemini после баннеров (при выключенной локальной речи)","Fallback to Gemini after banner scan"),"cloud_fallback",true));
     note(a,theme,sink,I18n.t(
      "Баннерный поиск отдельно экспериментальный: надёжность подтверждена только на знакомом баннере MUMU VPN. Остальные виды рекламы ещё требуют проверки. Используется только полный кеш плеера до 20 МиБ. Для рекламы в звуке служит режим речи выше; баннеры неизвестного вида могут быть пропущены. По умолчанию локальные отметки требуют ручного пропуска; автоматический режим экспериментальный. Неизвестные границы не расширяются на сюжет.",
      "Offline banner scan is experimental (verified on known MUMU/Natria templates) using player cache up to 20 MiB. Unknown overlays may be missed and default to manual Skip."
     ));
     note(a,theme,sink,I18n.t(
      "На Wi-Fi включена полная проверка короткими фрагментами и подготовка следующего ролика. Это сокращает ожидание, но облачный ответ всё ещё может опоздать. На мобильной сети экономия включается автоматически, проверяется только текущий ролик. После пропуска можно нажать «Вернуть».",
      "On Wi-Fi, full multi-window scanning and 1-video prefetching run automatically. On mobile data, data-saver reduces payload and scans only the active video. Tap Undo anytime after a skip."
     ));
     note(a,theme,sink,I18n.t(
      "Быстрый анализ уменьшает время рассуждений модели. На Wi-Fi фрагменты до 8 МиБ отправляются прямо в запросе, без ожидания отдельной обработки файла; это увеличивает передаваемый объём примерно на треть. Уточнение границ и защита квоты сохраняются. Следующий ролик может готовиться после первого ответа Lite при достаточной квоте. Быстрый режим можно выключить для прежней экономии трафика.",
      "Fast analysis lowers model thinking latency and sends Wi-Fi clips up to 8 MiB inline to skip file upload polling (~33% more wire size, same quota protection). Disable if you prefer smaller uploads."
     ));
     note(a,theme,sink,I18n.t(
      "Расширенный поиск включён по умолчанию: ищет также короткие баннеры поверх сюжета и повторные вставки. Жёлтая отметка — вероятная реклама или ещё не подтверждённые границы; пропуск вручную. Зелёная — уверенно подтверждённая вставка с проверенными границами. При опровержении кандидата отметка убирается. Сам по себе расширенный поиск не запускает повторную проверку каждого пустого ролика; больше найденных кандидатов может потребовать больше уточнений и токенов.",
      "Extended recall is enabled by default to catch brief overlay banners and multiple ads per video. Amber marker = probable/unverified (manual skip); Green marker = verified boundaries (auto-skip)."
     ));
     note(a,theme,sink,I18n.t(
      "Для отметки требуется явное коммерческое предложение. Эдиты, логотипы и упоминания товаров сами по себе не считаются рекламой. Результат на большую часть ролика требует ручного пропуска. Доступные субтитры помогают сверять таймкоды со звуком и изображением.",
      "Requires an explicit commercial call-to-action or destination. Edits, bare logos and incidental brand mentions are ignored. Captions are used when available to align audio & frames."
     ));
     note(a,theme,sink,I18n.t(
      "Проверяются предложения любых сервисов, в том числе незнакомых: приложения, магазины, дропы, кейсы, апгрейдеры скинов, бонусы за регистрацию или депозит, подписки и реферальные предложения. Бренд не обязан быть в известном списке. Хештеги лишь усиливают внимание; для отметки требуется коммерческое предложение в самом ролике.",
      "Detects both major and unfamiliar sponsors: VPNs, apps, marketplaces, case/drop/skin sites, deposit bonuses, promo codes, Telegram bots and referrals."
     ));
     heading(a,theme,sink,I18n.t("Анализ","AI Provider"));LinearLayout config=card(theme);sink.addView(config);
     config.addView(row(theme,"ic_live",I18n.t("Сервис AI","AI provider"),value(a,Providers.label()),()->providers(a,theme,dialog)));
     TextView model=value(a,modelLabel(Providers.model()));
     config.addView(row(theme,"ic_live",I18n.t("Бесплатная модель","Free model"),model,()->models(a,theme,model)));
     TextView ahead=value(a,String.valueOf(Math.min(1,Bridge.prefs.getInt("ahead",1))));
     config.addView(row(theme,"ic_autotease",I18n.t("Роликов наперёд","Prefetch ahead"),ahead,()->ahead(a,theme,ahead)));
     TextView key=value(a,Providers.key().isEmpty()?I18n.t("Без ключа","None"):I18n.t("Настроен","Configured"));
     config.addView(row(theme,"ic_settings",I18n.t("Ключ API — точнее, не обязателен","API key — optional, more accurate"),key,()->key(a,theme,key)));
     config.addView(row(theme,"ic_restart",I18n.t("Проверить модели и подключение","Test key & refresh models"),null,()->ping(a)));
     config.addView(toggle(a,theme,I18n.t("Автоматически выбирать модель","Auto-rotate free models"),"fallback",true));
     config.addView(toggle(a,theme,I18n.t("Беречь квоту: меньше проверок наперёд","Save quota: reduce prefetching"),"save_requests",true));
     TextView cap=value(a,String.valueOf(Bridge.prefs.getInt("daily_cap",200)));
     config.addView(row(theme,"ic_settings",I18n.t("Запросов в сутки на мобильной сети","Daily mobile API limit"),cap,()->dailyCap(a,theme,cap)));
     note(a,theme,sink,I18n.t(
      "Gemini: только Lite и Flash с ненулевой бесплатной квотой на твоём скриншоте. Pro, Image и TTS исключены. Минутную квоту ожидаем, при исчерпании дневной выбираем доступный резерв. Пустой результат не перепроверяется. При экономии квоты подготовка наперёд допускается только для основной Lite: в быстром режиме после первого ответа при остатке больше 100 запросов, в обычном — после завершения текущего при остатке больше 50. Резервные модели с квотой 20 запросов не расходуются на подготовку наперёд.",
      "Gemini rotates strictly across free-tier Lite & Flash models. Per-minute limits wait; daily exhaustion fails over to fallback models automatically. Low-RPD fallback models never spend requests on prefetch."
     ));
     note(a,theme,sink,I18n.t(
      "Счётчики показывают расход этого устройства. Остаток общей квоты проекта Google через этот ключ не доступен; реальные ограничения учитываются по ответам сервера. Live использует другой интерфейс и не входит в автоматическое переключение.",
      "Counters reflect usage on this device only; actual Google project quota enforcement is tracked from server responses."
     ));
     heading(a,theme,sink,I18n.t("Трафик","Network & Traffic"));LinearLayout traffic=card(theme);sink.addView(traffic);
     traffic.addView(toggle(a,theme,I18n.t("Уменьшать расход трафика проверки","Reduce analysis traffic"),"save_traffic",true));
     traffic.addView(toggle(a,theme,I18n.t("Экономный формат на мобильной сети","Compact format on mobile data"),"mobile_compact",true));
     traffic.addView(toggle(a,theme,I18n.t("Экономный формат также на Wi-Fi","Compact format on Wi-Fi too"),"compact_wifi",false));
     traffic.addView(toggle(a,theme,I18n.t("Разрешить облачный анализ на мобильной сети","Allow cloud analysis on mobile data"),"cloud_on_metered",true));
     TextView mediaCap=value(a,Bridge.prefs.getInt("media_cap_mib",100)+I18n.t(" МиБ"," MiB"));
     traffic.addView(row(theme,"ic_settings",I18n.t("Мобильный трафик за сутки","Daily mobile traffic cap"),mediaCap,()->mediaCap(a,theme,mediaCap)));
     note(a,theme,sink,I18n.t(
      "На Wi-Fi нет лимита медиатрафика. Защита минутной и дневной квоты API действует в любой сети. На мобильной сети автоматически снижаются частота кадров и трафик, отключается проверка наперёд и применяются выбранные лимиты.",
      "Wi-Fi has no media traffic cap; API rate & daily limits apply everywhere. Mobile data automatically lowers frame rate, disables prefetching and respects the caps above."
     ));
     note(a,theme,sink,I18n.t(
      "Экономный формат отправляет непрерывную звуковую дорожку и выбранные кадры вместо полного видео. На мобильной сети включён автоматически; Wi-Fi можно включить отдельно. Для источника используются связанные видео- и аудиопотоки того же ролика, когда они доступны; музыка из профиля не подставляется. Готовый кеш плеера повторно используется. Сам звук копируется без перекодирования.",
      "Compact mode extracts original audio + sampled frames instead of uploading raw video. Enabled on mobile data by default; reuses player cache when available."
     ));
     note(a,theme,sink,I18n.t(
      "Подготовка кадров требует времени устройства. На слабом декодере выборка может быть реже и пропустить очень короткий визуальный баннер; экономный формат можно отключить. Границы проверяются отдельно более частыми кадрами. При недостаточной точности остаётся ручная отметка. Лимит мобильного трафика действует: после его достижения новые проверки приостанавливаются, готовые отметки берутся из кеша.",
      "Frame sampling takes CPU time; disable Compact mode if brief visual banners are missed on slower decoders. Cached results continue to work even after reaching the mobile traffic limit."
     ));
     note(a,theme,sink,I18n.t(
      "Следующий ролик готовится после 3 секунд просмотра: сначала только начало; длинные ролики без готового кеша заранее не скачиваются. Скачанное хранится до 30 минут и 80 МиБ. При известной паузе всех моделей новая загрузка не начинается.",
      "Prefetch starts after 3s of watch time (max 80 MiB / 30 min cache). No media downloads start if every model is paused."
     ));
     note(a,theme,sink,I18n.t(
      "Лимит учитывает загрузку видео для анализа и отправляемые данные этого модуля. Трафик воспроизведения TikTok, заголовки соединений и небольшие служебные ответы сюда не входят. После пролистывания ненужная передача прекращается при следующем чтении или записи.",
      "Data cap tracks media fetched and uploaded by this skipper (excluding normal TikTok playback). In-flight transfers abort immediately on swipe."
     ));
     note(a,theme,sink,I18n.t(
      "Звук и изображение отправляются выбранному сервису. У каждого сервиса отдельный ключ в закрытых настройках приложения. Переключение между сервисами только вручную. OpenRouter экспериментальный: нужен свой ключ; допускаются лишь модели :free с нулевой ценой, видео и звуком. Список не подтверждает качество распознавания.",
      "Media is sent only to your chosen provider using your private local key. OpenRouter is experimental: strictly allows :free multimodal models with zero pricing."
     ));
     heading(a,theme,sink,I18n.t("Статистика","Statistics"));LinearLayout skipStats=card(theme);sink.addView(skipStats);
     skipStats.addView(row(theme,"ic_ads",I18n.t("Пропущено реклам","Ads skipped"),value(a,String.valueOf(SkipStats.skips())),()->{}));
     skipStats.addView(row(theme,"ic_clock",I18n.t("Сэкономлено времени","Time saved"),value(a,SkipStats.duration(SkipStats.savedMs(),I18n.ru())),()->{}));
     skipStats.addView(row(theme,"ic_share",I18n.t("Поделиться","Share"),null,()->SavedCard.share(a)));
     heading(a,theme,sink,I18n.t("Состояние","Status"));LinearLayout state=card(theme);sink.addView(state);
     TextView status=new TextView(a);status.setTextSize(14);status.setTextColor(textColor(theme));status.setPadding(Bridge.dp(a,16),Bridge.dp(a,14),Bridge.dp(a,16),Bridge.dp(a,14));state.addView(status);
     Runnable updater=new Runnable(){public void run(){status.setText(Bridge.statusText()+"\n"+TrafficGuard.summary()+"\n"+I18n.t("Проверено: ","Analyzed: ")+Bridge.prefs.getInt("analyzed",0)+I18n.t(" · Пропущено: "," · Skipped: ")+Bridge.prefs.getInt("skips",0)+"\n"+I18n.t("Запросы API: ","API requests: ")+Budget.count()+(TrafficGuard.unmeteredWifi?I18n.t(" · Wi-Fi: без лимита медиатрафика"," · Wi-Fi: unlimited media traffic"):I18n.t(" · мобильных "," · mobile ")+Budget.mobileCount()+" / "+Bridge.prefs.getInt("daily_cap",200))+"\n"+ModelCatalog.summary()+"\n"+Engine.timingSummary()+(Experiments.lastExit().isEmpty()?"":"\n"+Experiments.lastExit())+(Bridge.prefs.getString("last_error","").isEmpty()?"":I18n.t("\nПоследняя ошибка: ","\nLast error: ")+Bridge.prefs.getString("last_error","")));if(dialog.isShowing())Bridge.MAIN.postDelayed(this,1000);}};Bridge.MAIN.postDelayed(updater,100);
     state.addView(row(theme,"ic_restart",I18n.t("Проверить обновления ("+Updater.MOD_VERSION+")","Check for updates ("+Updater.MOD_VERSION+")"),null,()->Updater.check(true)));
     state.addView(row(theme,"ic_restart",I18n.t("Повторить текущий ролик","Re-analyze current video"),null,()->{Engine.completed.remove(Bridge.currentId);Engine.results.remove(Bridge.currentId);Engine.retryAfter.remove(Bridge.currentId);Engine.failures.remove(Bridge.currentId);Engine.forceRetry.add(Bridge.currentId);Object player=Bridge.controller.get();try{if(player!=null)Engine.focus(Bridge.getAweme(player),Bridge.feed);}catch(Throwable ignored){}Toast.makeText(a,I18n.t("Повторная проверка запрошена","Re-analysis requested"),Toast.LENGTH_SHORT).show();}));
     state.addView(row(theme,"ic_restart",I18n.t("Очистить результаты анализа","Clear analysis cache"),null,()->{Engine.clear();File dir=new File(Bridge.context.getCacheDir(),"ai-skip");File[] files=dir.listFiles();if(files!=null)for(File f:files)if(f.isFile()&&f.getName().endsWith(".json"))f.delete();try{Engine.mediaCache().clear();}catch(Exception ignored){}TempFiles.sweep(Bridge.context.getCacheDir(),System.currentTimeMillis(),2L*60000);Bridge.changed();Toast.makeText(a,I18n.t("Результаты очищены","Analysis cache cleared"),Toast.LENGTH_SHORT).show();}));
     state.addView(row(theme,"ic_restart",I18n.t("Очистить временные видео","Clear temp videos"),null,()->{Engine.clear();if(Engine.retainedMedia!=null)Engine.retainedMedia.clear();Bridge.changed();Toast.makeText(a,I18n.t("Временные видео очищены","Temp videos cleared"),Toast.LENGTH_SHORT).show();}));
 }catch(Throwable t){note(a,theme,body,I18n.t("Не удалось открыть настройки: ","Could not load settings: ")+t.getClass().getSimpleName());}}
 static void privacy(Activity a,Object theme,LinearLayout body){try{
     heading(a,theme,body,I18n.t("Профиль","Profile"));LinearLayout profile=card(theme);body.addView(profile);
     profile.addView(toggle(a,theme,I18n.t("Точное время «в сети»","Exact last active time"),"exact_active",true,"ic_clock"));
     profile.addView(toggle(a,theme,I18n.t("Значки FraxTok","FraxTok badges"),"fraxtok_badges",true,"ic_star"));
     TextView notesCount=value(a,String.valueOf(Notes.handles().size()));
     profile.addView(row(theme,"ic_pencil",I18n.t("Заметки о людях","Notes about people"),notesCount,()->notes(a,theme,notesCount)));
     note(a,theme,body,I18n.t("Заметка видна только тебе, рядом с @ником в профиле человека.","A note is shown only to you, next to the person's @handle."));
     heading(a,theme,body,I18n.t("Чаты","Chats"));LinearLayout chats=card(theme);body.addView(chats);
     TextView lockValue=value(a,ChatLock.enabled()?I18n.t("Включён","On"):I18n.t("Выключен","Off"));
     chats.addView(row(theme,"ic_eye_closed",I18n.t("PIN на чаты","PIN for chats"),lockValue,()->chatPin(a,theme,lockValue)));
     chats.addView(row(theme,"ic_startup_stats",I18n.t("Статистика переписки","Chat statistics"),null,()->chatStats(a)));
     chats.addView(row(theme,"ic_fire",I18n.t("Календарь огоньков","Streak calendar"),null,()->openPage(a,theme,I18n.t("Календарь огоньков","Streak calendar"),b->{try{Streaks.page(a,theme,b);}catch(Exception e){throw new IllegalStateException(e);}})));
     chats.addView(toggle(a,theme,I18n.t("Сколько осталось огоньку","Time left next to the flame"),"streak_timer",true,"ic_clock"));
     chats.addView(quiet(theme,I18n.t("Новые сообщения в «Поделиться»","New messages in the share panel"),"ic_like",Streaks.SHARE,true,null));
     chats.addView(toggle(a,theme,I18n.t("Диктовка в чате","Dictation in chats"),"chat_dictation",true,"ic_pencil"));
     note(a,theme,body,I18n.t("Диктовка: кнопка с микрофоном в поле ввода, мод пишет то, что ты говоришь. Понимает русскую речь. Статистика и диктовка работают на телефоне и никуда ничего не отправляют.","Dictation: a microphone button in the input types what you say. It understands Russian speech. Statistics and dictation run on the phone and send nothing."));
     heading(a,theme,body,I18n.t("Лайки","Likes"));LinearLayout likes=card(theme);body.addView(likes);
     likes.addView(toggle(a,theme,I18n.t("Спрашивать перед лайком","Ask before liking"),"like_guard",false,"ic_like"));
     note(a,theme,body,I18n.t("Только для старых видео знакомых или когда листаешь чужой профиль. Лайки в рекомендациях без вопросов.","Only for old videos of people you know or while browsing someone's profile. Recommendations are liked without a question."));
     heading(a,theme,body,I18n.t("Аналитика","Analytics"));LinearLayout experiments=card(theme);body.addView(experiments);
     experiments.addView(toggle(a,theme,I18n.t("Блокировать аналитику TikTok","Block TikTok analytics"),"exp_block_analytics",false,"ic_viewers_off"));
     note(a,theme,body,I18n.t("Мод не даёт TikTok отправлять журнал событий, замеры производительности и экранное время. Лента, чаты и видео работают как обычно.","Stops TikTok sending its event log, performance reports and screen time. Feed, chats and videos work as usual."));
 }catch(Throwable t){note(a,theme,body,I18n.t("Не удалось открыть настройки: ","Could not load settings: ")+t.getClass().getSimpleName());}}
}

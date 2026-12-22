package dev.aiskip;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static dev.aiskip.I18n.t;

/** The result belongs only to this framework fragment. No manifest entry, broad file access,
 * global onActivityResult hook or persisted URI permission is needed. */
@SuppressWarnings("deprecation")
public final class ChatArchivePicker extends Fragment {
 private static final String TAG="fraxtok.archive.picker";
 private static final int OPEN=241;
 public ChatArchivePicker(){}

 static void manual(View row){Activity a=activity(row);if(ready(a))pick(a);}

 static void start(View row,String nick,String conv,Object target){
  Activity a=activity(row);
  if(!ready(a))return;
  ExportCount.show(a,n->startSelected(a,row,nick,conv,target,n));
 }

 private static void startSelected(Activity a,View row,String nick,String conv,Object target,int n){
  if(!ready(a)||!row.isAttachedToWindow()||!row.isShown())return;
  run(a,t("Проверяю доступность чата…","Checking chat…"),()->ChatExport.local(nick,conv,n),local->{
   if(!row.isShown()||!row.isAttachedToWindow())return;
   if(local.chat!=null){
    if(!ready(a))return;
    String actual=target==null?null:ChatExport.convOf(target);
    if(target!=null&&(!ChatExport.current(target)||(conv!=null&&actual!=null&&!conv.equals(actual)))){
     message(a,t("Чат изменился. Начни экспорт заново.","The chat changed. Restart export."));return;
    }
    save(a,local.chat);
   }
   else openScreen(a,row,nick,conv,target,n);
  });
 }

 private static void openScreen(Activity details,View menuRow,String nick,String conv,Object target,int n){
  String problem=t("Не удалось подтвердить открытый чат. Заново открой переписку и нажми экспорт.",
    "Could not verify the current chat. Reopen the conversation and tap export again.");
  if(!ChatExport.current(target)){message(details,problem);return;}
  String original=ChatExport.convOf(target);
  if(original!=null&&conv!=null&&!original.equals(conv)){message(details,problem);return;}
  String expected=original!=null?original:conv;
  try{details.onBackPressed();}catch(RuntimeException ex){message(details,problem);return;}
  final long deadline=SystemClock.elapsedRealtime()+5000;
  Bridge.MAIN.postDelayed(new Runnable(){
   @Override public void run(){
    try{
     Activity a=(Activity)target.getClass().getMethod("getActivity").invoke(target);
     View root=(View)target.getClass().getMethod("getView").invoke(target);
     boolean menuGone=!menuRow.isAttachedToWindow()||!menuRow.isShown()||!menuRow.hasWindowFocus();
     if(ChatExport.current(target)&&alive(a)&&a.hasWindowFocus()&&root!=null&&root.isAttachedToWindow()&&root.isShown()
         &&menuGone&&root.hasWindowFocus()){
      if(!ready(a))return;
      String actual=ChatExport.convOf(target);
      if(expected!=null&&actual!=null&&!expected.equals(actual)){message(a,problem);return;}
      ChatScreen.Host host=new ChatScreen.Host(){
       public boolean active(){
        return ChatExport.current(target)&&!(ChatLock.enabled()&&ChatLock.locked(SystemClock.elapsedRealtime()));
       }
       public void saved(ChatFiles.Chat chat){
        String after=ChatExport.convOf(target);
        if(!active()||(actual!=null&&!actual.equals(after))){message(a,problem);return;}
        save(a,chat);
       }
       public void stopped(String why){Toast.makeText(a,why,Toast.LENGTH_LONG).show();}
      };
      new ChatScreen(a,root,nick==null||nick.trim().isEmpty()?"chat":nick,host,n).start();
      return;
     }
     if(SystemClock.elapsedRealtime()<deadline&&ChatExport.current(target)){Bridge.MAIN.postDelayed(this,150);return;}
    }catch(Exception ignored){}
    Toast.makeText(details.getApplicationContext(),problem,Toast.LENGTH_LONG).show();
   }
  },500);
 }

 private static void save(Activity a,ChatFiles.Chat chat){
  if(!ready(a))return;
  run(a,t("Сохраняю…","Saving…"),()->ChatFiles.save(a,chat),files->{
   String info=chat.screenEnd==null?t("Сообщений — ","Messages · ")+chat.rows.size():
    chat.screenNote()+"\n"+t("Сообщений — ","Messages · ")+chat.rows.size()+t(", пропущено без текста — ",", unreadable items skipped · ")+chat.invalid;
   message(a,t("Сохранено без PIN","Saved without PIN")+"\n"+info+"\n\n"+files);
  },true);
 }

 private static Activity activity(View row){
  Context c=row.getContext();
  for(int i=0;i<12&&c instanceof ContextWrapper;i++){
   if(c instanceof Activity)return (Activity)c;
   c=((ContextWrapper)c).getBaseContext();
  }
  return Bridge.activity.get();
 }

 private static boolean alive(Activity a){return a!=null&&!a.isFinishing()&&!a.isDestroyed();}
 private static boolean ready(Activity a){
  if(!alive(a))return false;
  if(ChatLock.enabled()&&ChatLock.locked(SystemClock.elapsedRealtime())){
   Toast.makeText(a,t("Снова открой чат и введи PIN","Reopen the chat and enter the PIN"),Toast.LENGTH_LONG).show();
   return false;
  }
  return true;
 }

 private static void source(Activity a,String reason){
  if(!ready(a))return;
  new AlertDialog.Builder(a).setTitle(t("Экспорт переписки","Export chat"))
   .setMessage(reason+"\n\n"+t("Выбери архив своих данных TikTok с личными сообщениями (ZIP, JSON или TXT). Дальше выберешь один чат. Обработка идёт на устройстве.",
     "Pick your TikTok data archive with direct messages (ZIP, JSON or TXT), then choose a chat. Processing stays on this device."))
   .setPositiveButton(t("Выбрать архив","Choose file"),(d,i)->pick(a))
   .setNegativeButton(android.R.string.cancel,null).show();
 }

 private static void pick(Activity a){
  if(!ready(a))return;
  try{
   FragmentManager manager=a.getFragmentManager();
   ChatArchivePicker receiver=(ChatArchivePicker)manager.findFragmentByTag(TAG);
   if(receiver==null){
    receiver=new ChatArchivePicker();
    manager.beginTransaction().add(receiver,TAG).commit();
    manager.executePendingTransactions();
   }
   Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
    .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   receiver.startActivityForResult(intent,OPEN);
  }catch(RuntimeException ex){message(a,t("Не удалось открыть выбор файла","Cannot open the file picker"));}
 }

 @Override public void onActivityResult(int request,int result,Intent data){
  if(request!=OPEN){super.onActivityResult(request,result,data);return;}
  Activity a=getActivity();
  if(result!=Activity.RESULT_OK||!ready(a))return;
  Uri uri=data==null?null:data.getData();
  if(uri==null||!"content".equals(uri.getScheme())){message(a,t("Файл недоступен","File unavailable"));return;}
  run(a,t("Читаю список чатов…","Reading the chat list…"),()->{
   try(InputStream in=open(a,uri)){return ChatArchive.list(in);}
  },chats->choose(a,uri,chats));
 }

 private static InputStream open(Activity a,Uri uri)throws IOException{
  InputStream in=a.getContentResolver().openInputStream(uri);
  if(in==null)throw new FileNotFoundException();
  return in;
 }

 private static void choose(Activity a,Uri uri,List<ChatArchive.Choice> chats){
  if(chats.isEmpty()){
   source(a,t("Не нашла раздел с чатами. Проверь, есть ли в архиве личные сообщения. Лучше выбрать формат JSON.",
    "No chats found. Check that the archive contains direct messages. JSON is recommended."));return;
  }
  LinearLayout content=new LinearLayout(a);content.setOrientation(LinearLayout.VERTICAL);
  EditText search=new EditText(a);search.setHint(t("Поиск по имени","Search by name"));search.setSingleLine(true);
  int pad=Bridge.dp(a,20);content.setPadding(pad,0,pad,0);
  ListView list=new ListView(a);
  ArrayAdapter<ChatArchive.Choice> adapter=new ArrayAdapter<>(a,android.R.layout.simple_list_item_1,chats);
  list.setAdapter(adapter);
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){adapter.getFilter().filter(s);}
   public void afterTextChanged(Editable s){}
  });
  content.addView(search,new LinearLayout.LayoutParams(-1,-2));
  content.addView(list,new LinearLayout.LayoutParams(-1,Math.min(Bridge.dp(a,380),a.getResources().getDisplayMetrics().heightPixels/2)));
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(t("Чаты в архиве","Chats in archive")+" · "+chats.size())
   .setView(content).setNegativeButton(android.R.string.cancel,null).create();
  list.setOnItemClickListener((parent,view,pos,id)->{
   ChatArchive.Choice chosen=adapter.getItem(pos);
   dialog.dismiss();
   if(chosen==null||!ready(a))return;
   run(a,t("Читаю переписку…","Reading messages…"),()->{
    try(InputStream in=open(a,uri)){return ChatArchive.read(in,chosen);}
   },r->{
    if(r.rows.isEmpty()){
     source(a,r.invalid>0?t("Не удалось разобрать сообщения этого чата. Выбери архив в формате JSON.",
       "Could not parse this chat. Select a JSON archive."):t("В этом чате в архиве нет сообщений.","The archive contains no messages for this chat."));return;
    }
    ExportCount.show(a,n->confirm(a,new ChatFiles.Chat(chosen.name,ExportCount.newest(r.rows,n),true,r.invalid,r.textFormat)));
   });
  });
  dialog.show();
 }

 private static void confirm(Activity a,ChatFiles.Chat chat){
  if(!ready(a))return;
  String summary=t("Сообщений — ","Messages · ")+chat.rows.size()+
   (chat.invalid>0?t("\nНе удалось прочитать — ","\nCould not read · ")+chat.invalid:"")+
   (chat.txt?t("\nВ TXT границы многострочных сообщений могут быть неточными.","\nTXT can have ambiguous multiline messages."):"")+
   "\n\n"+t("HTML и JSON будут доступны без PIN в папке ","HTML and JSON will be readable without a PIN in ")+ChatFiles.FOLDER+".";
  AlertDialog.Builder builder=new AlertDialog.Builder(a).setTitle(chat.name).setMessage(summary)
   .setPositiveButton(t("Сохранить","Save"),(d,i)->{
    if(ready(a))run(a,t("Сохраняю…","Saving…"),()->ChatFiles.save(a,chat),
      files->message(a,t("Сохранено","Saved")+"\n\n"+files),true);
   }).setNegativeButton(android.R.string.cancel,null);
  if(!chat.archive)builder.setNeutralButton(t("Из архива","From archive"),(d,i)->pick(a));
  builder.show();
 }

 private static void message(Activity a,String body){
  if(alive(a))new AlertDialog.Builder(a).setTitle(t("Экспорт переписки","Export chat")).setMessage(body).setPositiveButton(android.R.string.ok,null).show();
 }
 private interface Work<T>{T execute()throws Exception;}
 private interface Success<T>{void done(T value);}
 private static <T> void run(Activity a,String label,Work<T> work,Success<T> onDone){run(a,label,work,onDone,false);}
 private static <T> void run(Activity a,String label,Work<T> work,Success<T> onDone,boolean writing){
  ProgressDialog busy=new ProgressDialog(a);
  busy.setMessage(label);busy.setIndeterminate(true);busy.setCancelable(!writing);busy.setCanceledOnTouchOutside(false);
  Thread task=new Thread(()->{
   try{
    T value=work.execute();
    Bridge.MAIN.post(()->{
     if(!alive(a)||!busy.isShowing())return;
     busy.dismiss();
     if(writing||ready(a))onDone.done(value);
    });
   }catch(Exception|OutOfMemoryError e){
    Bridge.MAIN.post(()->{
     if(!alive(a)||!busy.isShowing())return;
     busy.dismiss();
     if(writing)message(a,t("Не удалось записать файлы. Проверь свободное место и доступ к загрузкам.",
       "Could not save the files. Check available storage and access to Downloads."));
     else if(e instanceof ChatArchive.Limit||e instanceof OutOfMemoryError)
      message(a,t("Слишком большой файл. Выбери выгрузку только личных сообщений.","File too large. Pick an export of direct messages only."));
     else if(e instanceof ChatArchive.Changed)
      message(a,t("Архив изменился. Выбери его заново.","Archive changed. Select the file again."));
     else source(a,t("Не удалось прочитать файл. Выбери доступный архив TikTok без пароля или распакованный JSON.",
       "Could not read the file. Choose an accessible TikTok archive without a password or an extracted JSON file."));
    });
   }
  },"FraxTok-export");
  busy.setOnCancelListener(d->task.interrupt());
  busy.show();task.start();
 }
}

package dev.aiskip;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;
import java.util.List;
import static dev.aiskip.I18n.t;

/** Zero is reserved for the explicit All option. */
final class ExportCount {
 private ExportCount(){}
 interface Choice {void select(int count);}
 static int parse(String raw){
  String s=raw.trim();
  if(!s.matches("[0-9]{1,6}"))return -1;
  int n=Integer.parseInt(s);
  return n>=1&&n<=ScreenHistory.LIMIT?n:-1;
 }
 static <T> List<T> newest(List<T> rows,int n){
  return n==0||n>=rows.size()?rows:rows.subList(rows.size()-n,rows.size());
 }
 static void show(Activity a,Choice action){
  String[] labels={t("Последние 50","Last 50"),t("Последние 100","Last 100"),t("Последние 500","Last 500"),
   t("Своё количество…","Custom count…"),t("Вся переписка","All messages")};
  new AlertDialog.Builder(a).setTitle(t("Сколько сообщений сохранить?","How many messages?"))
   .setItems(labels,(dialog,i)->{
    if(i==3){custom(a,action);return;}
    action.select(new int[]{50,100,500,-1,0}[i]);
   }).setNegativeButton(android.R.string.cancel,null).show();
 }
 private static void custom(Activity a,Choice action){
  EditText field=new EditText(a);
  field.setInputType(InputType.TYPE_CLASS_NUMBER);field.setSingleLine(true);
  field.setHint("1 – 100 000");
  FrameLayout frame=new FrameLayout(a);int pad=Math.round(22*a.getResources().getDisplayMetrics().density);
  frame.setPadding(pad,pad/2,pad,0);frame.addView(field,new FrameLayout.LayoutParams(-1,-2));
  AlertDialog d=new AlertDialog.Builder(a).setTitle(t("Последние сообщения","Latest messages"))
   .setView(frame).setNegativeButton(android.R.string.cancel,null)
   .setPositiveButton(t("Экспорт","Export"),null).create();
  d.setOnShowListener(x->{
   Runnable submit=()->{
    if(!d.isShowing())return;
    int n=parse(field.getText().toString());
    if(n<0){field.setError(t("Введи число от 1 до 100 000","Enter 1 to 100,000"));return;}
    d.dismiss();action.select(n);
   };
   d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->submit.run());
   field.setOnEditorActionListener((v,id,event)->{submit.run();return true;});
   field.requestFocus();
  });
  d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
  d.show();
 }
}

package dev.aiskip;

import java.util.Locale;

public final class I18nTest {
 static int checks;
 static void check(boolean v,String name){checks++;if(!v)throw new AssertionError(name);}

 public static void main(String[] args){
  Locale prev=Locale.getDefault();
  try{
   I18n.testOverride=null;
   Locale.setDefault(new Locale("ru","RU"));
   check(I18n.ru(),"ru locale selects Russian");
   check("Да".equals(I18n.t("Да","Yes")),"t returns Russian when ru");

   Locale.setDefault(Locale.ENGLISH);
   check(!I18n.ru(),"en locale selects English");
   check("Yes".equals(I18n.t("Да","Yes")),"t returns English when en");

   Locale.setDefault(Locale.GERMAN);
   check(!I18n.ru(),"non-ru fallback selects English matching base mod");

   I18n.testOverride=Boolean.TRUE;
   check(I18n.ru(),"override true forces Russian");
   I18n.testOverride=Boolean.FALSE;
   check(!I18n.ru(),"override false forces English");
   System.out.println("PASS: "+checks+" i18n locale checks");
  }finally{
   I18n.testOverride=null;
   Locale.setDefault(prev);
  }
 }
}

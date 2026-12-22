package dev.aiskip;

public final class SupportTest {
 static int n;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+n);n++;}
 public static void main(String[] args){
  long saved=Support.MIN_SAVED, now=4*Support.MONTH;
  check(Support.due(true,true,saved,0,now));
  check(!Support.due(false,true,saved,0,now));
  check(!Support.due(true,false,saved,0,now));
  check(!Support.due(true,true,saved-1,0,now));
  check(!Support.due(true,true,saved,now-Support.MONTH+1,now));
  check(Support.due(true,true,saved,now-Support.MONTH,now));
  check(!Support.due(true,true,saved,now+1,now));
  check(Updater.supportUrl(null).isEmpty());
  for(String url:new String[]{"https://t.me/fraxtok","https://t.me/fraxtok/10"})
   check(url.equals(Updater.supportUrl("{\"supportUrl\":\""+url+"\"}")));
  for(String url:new String[]{"http://t.me/fraxtok","https://t.me.example.org/abcd","https://t.me@x.com/abcd","https://example.org/test","https://t.me/frag?u=test","javascript:alert(1)","https://t.me/../foo",""})
   check(Updater.supportUrl("{\"supportUrl\":\""+url+"\"}").isEmpty());
  System.out.println("PASS: "+n+" support checks");
 }
}

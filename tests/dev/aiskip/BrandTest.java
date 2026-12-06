package dev.aiskip;

public class BrandTest {
 static int checks;
 static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  check(Brand.rewrite("TikTok You").equals("FraxTok"),"title renamed");
  check(Brand.rewrite("TikTok You crash report").equals("FraxTok crash report"),"crash title renamed");
  check(Brand.rewrite("Доступна новая версия TikTok You").equals("Доступна новая версия FraxTok"),"notice renamed");
  check(Brand.rewrite("%s поддержал(а) разработку TikTok You").contains("TikTok You"),"supporter credit kept");
  check(Brand.rewrite("By using TikTok You, you agree to our ").contains("TikTok You"),"terms text kept");
  check(Brand.rewrite("https://api.ttyou.app/api/v1/ping").equals(Brand.DEAD+"api/v1/ping"),"ping server closed");
  check(Brand.rewrite("https://tiktokyou.yzewe.ru/api/v1/updates").startsWith(Brand.DEAD),"update server closed");
  check(Brand.rewrite("https://tiktokyou-fb.yzewe.ru/x").startsWith(Brand.DEAD),"fallback server closed");
  check(Brand.rewrite("https://t.me/tikyoutok").equals(Brand.DEAD),"telegram link closed");
  check(Brand.rewrite("https://ttyou.app/account/#buy").equals(Brand.DEAD),"purchase link closed");
  check(Brand.rewrite("https://www.tiktok.com/").equals("https://www.tiktok.com/"),"tiktok untouched");
  check(Brand.rewrite("ghost_mode").equals("ghost_mode"),"keys untouched");
  check(Brand.rewrite("Download/TikTokYou").equals("Download/TikTokYou"),"folders untouched");
  check(Brand.rewrite(null)==null&&Brand.rewrite("").isEmpty(),"empty passes");
  System.out.println("BrandTest: "+checks+" checks passed");
 }
}

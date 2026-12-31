package dev.aiskip;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import java.io.IOException;
import java.util.Locale;

/** Bounds this module's media payload; excludes playback, protocol overhead and other apps. */
final class TrafficGuard {
 static final long MIB=1024L*1024;
 private static String day="";private static long used,limitedUsed,flushed;private static long checkedAt;static volatile boolean unmeteredWifi;private static volatile boolean connected,metered;
 // Retain the field name for diagnostics; all active Wi-Fi now uses the home policy.
 static synchronized void refreshNetwork(){
  long now=android.os.SystemClock.elapsedRealtime();if(checkedAt!=0&&now-checkedAt<500)return;
  checkedAt=now;boolean up=false,paid=true,free=false; // published together below: other threads read the fields while this runs
  try{
   ConnectivityManager manager=(ConnectivityManager)Bridge.context.getSystemService(Context.CONNECTIVITY_SERVICE);if(manager!=null){
   NetworkInfo info=manager.getActiveNetworkInfo();Network active=manager.getActiveNetwork();NetworkCapabilities caps=active==null?null:manager.getNetworkCapabilities(active);
   up=info!=null&&info.isConnected();if(caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))up=true;
   boolean wifi=info!=null&&info.getType()==ConnectivityManager.TYPE_WIFI||caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
   if(!wifi&&caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))for(Network network:manager.getAllNetworks()){
    NetworkCapabilities underlying=manager.getNetworkCapabilities(network);
    if(underlying!=null&&underlying.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&underlying.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)){wifi=true;break;}
   }
   free=up&&wifi;paid=manager.isActiveNetworkMetered();}
  }catch(Exception ignored){}
  connected=up;metered=paid;unmeteredWifi=free;
 }
 static boolean saving(){refreshNetwork();return !unmeteredWifi;}
 static final class Cancelled extends IOException {}
 static void check()throws Budget.LimitException,Cancelled{
  Engine.Task task=Engine.running.get();
  if(task!=null&&(task.cancelled||task.version!=Engine.epoch||!Bridge.enabled()||Bridge.inBackground()||!Engine.wantedIds.contains(task.id)))throw new Cancelled();
  refreshNetwork();
  if(task!=null&&!unmeteredWifi&&!Engine.focusedId.isEmpty()&&!task.id.equals(Engine.focusedId))throw new Cancelled();
  if(!connected)throw new Budget.LimitException(OfflineSpeech.selected()?I18n.t("Нет сети для загрузки звука; готовый кеш проверяется без сети","Offline: no network to fetch audio; cached ads still work"):I18n.t("Нет сети для облачного анализа","No internet connection for cloud analysis"),true);
  if(!OfflineSpeech.selected()&&!unmeteredWifi&&metered&&!Bridge.prefs.getBoolean("cloud_on_metered",true))throw new Budget.LimitException(I18n.t("Gemini на паузе: мобильная сеть отключена в настройках","Gemini paused: mobile data analysis disabled in settings"),true);
  allowance(1);
 }
 private static synchronized void load(){String today=Budget.day();if(!today.equals(day)){day=today;used=Bridge.prefs.getLong("media_bytes_"+day,0);limitedUsed=Bridge.prefs.getLong("media_limited_bytes_"+day,used);flushed=used;}}
 static synchronized int allowance(int requested)throws Budget.LimitException{
  load();if(unmeteredWifi)return requested;long cap=Bridge.prefs.getInt("media_cap_mib",100)*MIB,remaining=cap-limitedUsed;
  if(remaining<=0)throw new Budget.LimitException(I18n.t("Достигнут лимит трафика анализа: "+Bridge.prefs.getInt("media_cap_mib",100)+" МиБ в сутки","Daily analysis traffic cap reached: "+Bridge.prefs.getInt("media_cap_mib",100)+" MiB"),true);
  return (int)Math.min(requested,remaining);
 }
 static synchronized void requireMedia(long bytes)throws Budget.LimitException{
  load();if(!unmeteredWifi&&bytes>Bridge.prefs.getInt("media_cap_mib",100)*MIB-limitedUsed)throw new Budget.LimitException(I18n.t("Ролик не помещается в оставшийся лимит трафика анализа","Video exceeds remaining daily analysis traffic cap"),true);
 }
 static synchronized void add(long bytes){load();used+=Math.max(0,bytes);if(!unmeteredWifi)limitedUsed+=Math.max(0,bytes);if(used-flushed>=MIB)flush();}
 static synchronized void flush(){load();Bridge.prefs.edit().putLong("media_bytes_"+day,used).putLong("media_limited_bytes_"+day,limitedUsed).apply();flushed=used;}
 static synchronized void reused(long bytes){Bridge.prefs.edit().putInt("media_cache_hits",Bridge.prefs.getInt("media_cache_hits",0)+1).putLong("media_cache_read_bytes",Bridge.prefs.getLong("media_cache_read_bytes",0)+bytes).apply();}
 static synchronized String summary(){refreshNetwork();load();return String.format(Locale.US,I18n.t("Сейчас: %s\nМедиатрафик анализа: %.1f МиБ\nМобильная сеть: %.1f / %d МиБ\nИз временного кеша: %d раз\nWi-Fi: без лимита медиатрафика; защита квоты API включена","Network: %s\nAnalysis media traffic: %.1f MiB\nMobile data: %.1f / %d MiB\nTemp cache hits: %d\nWi-Fi: unlimited media traffic; API quota guard active"),unmeteredWifi?I18n.t("Wi-Fi · полная проверка","Wi-Fi · full check"):I18n.t("экономия трафика","data saver"),used/(double)MIB,limitedUsed/(double)MIB,Bridge.prefs.getInt("media_cap_mib",100),Bridge.prefs.getInt("media_cache_hits",0))+(Bridge.prefs.getBoolean("last_compact_used",false)?String.format(Locale.US,I18n.t("\nПоследний экономный пакет: %.0f КиБ","\nLast compact payload: %.0f KiB"),Bridge.prefs.getLong("last_compact_wire",0)/1024.0):"");}
}

package dev.aiskip;

import java.lang.reflect.*;
import java.util.*;

/** Uses the supplied mod's own metadata filter even when an ART hook is bypassed. */
final class NativeFeed {
 private static volatile Method filter;
 private static boolean reported;
 static void prepare(Object response){
  if(response==null||NativeDiagnostics.probing)return;
  try{
   ClassLoader loader=response.getClass().getClassLoader();
   Method method=filter;
   if(method==null){method=Class.forName("Z.a",true,loader).getMethod("a",List.class);filter=method;}
   Field items=response.getClass().getField("items");Object original=items.get(response);
   if(original instanceof List){Object clean=method.invoke(null,original);if(clean instanceof List)clean=FeedFilters.apply((List<?>)clean);if(clean!=original){items.set(response,clean);android.util.Log.i("AISkipNative","Original feed filter removed="+(((List<?>)original).size()-((List<?>)clean).size()));}}
   Object settings=Class.forName("Z.ac",true,loader).getMethod("e").invoke(null);
   if(settings.getClass().getField("d").getBoolean(settings)){
    response.getClass().getField("preloadAds").set(response,Collections.emptyList());
    response.getClass().getField("hasAd").setBoolean(response,false);
   }
  }catch(Throwable failure){if(!reported){reported=true;android.util.Log.w("AISkipNative","Direct feed filter unavailable="+failure.getClass().getSimpleName());}}
 }
}

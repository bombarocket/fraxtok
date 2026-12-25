package dev.aiskip;

import android.app.Application;
import android.content.Context;
import android.view.View;

/** The module's side of Entry. Loaded either from the APK or from a light update. */
public final class Main implements Entry {
 public Main(){}
 public void init(Application app,Context base){Bridge.init(app,base);}
 public void feed(Object response){Bridge.onFeed(response);}
 public void progress(Object player,String source,long position,long duration){Bridge.onProgress(player,source,position,duration);}
 public void attach(Object assem,View view){Timeline.attach(assem,view);}
 public void bind(Object assem,Object item){Timeline.bind(assem,item);}
}

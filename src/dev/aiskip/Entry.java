package dev.aiskip;

import android.app.Application;
import android.content.Context;
import android.view.View;

/** What TikTok's patched methods can call in the module. Stays in the APK: changing it needs a new Core.ABI. */
public interface Entry {
 void init(Application app,Context base);
 void feed(Object response);
 void progress(Object player,String source,long position,long duration);
 void attach(Object assem,View view);
 void bind(Object assem,Object item);
}

package dev.aiskip;

import android.content.SharedPreferences;

/**
 * State shared by the fixed part of the mod (hook engine, ghost mode) and the updatable module. There is always one
 * copy of this class, from the APK. The numbers are methods on purpose: a constant would be copied into the caller.
 */
public final class Core {
 /** Raise when Entry, Core, Gate, PineBridge, HookStubs, HookCall, StubDex, GhostNet, FastFog, bundled libraries or assets change: older APKs then get the full APK. */
 private static final int ABI=1;
 public static volatile SharedPreferences prefs;
 private Core(){}
 public static int abi(){return ABI;}
 public static int apkBuild(){return Updater.MOD_BUILD;}
}

#!/bin/bash
# Builds the GC stress check into $1 (an empty temp folder) and pushes it to the device.
set -e; cd "$(dirname "$0")/../../.."; O=$1; J="$JAVA_HOME/bin"; SDK=${ANDROID_HOME:?set ANDROID_HOME}
A=$SDK/platforms/android-36/android.jar; D=${PINE_DEPS:?folder with the unpacked pine core and enhances AARs}; mkdir -p $O/src $O/c $O/s $O/dexh $O/dexs
py -3 patcher/stubs/gen_stubs.py $O/src J_LLIJDIIFLL:2 L_LLL:2 I_LL:2 V_LLI:2 L_L:1
"$J/javac.exe" --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp "$A;$D/core/classes.jar;$D/enhances/classes.jar" -d $O/c src/dev/aiskip/HookCall.java src/dev/aiskip/HookStubs.java src/dev/aiskip/StubDex.java patcher/stubs/test/GcStress.java
"$J/javac.exe" --release 8 -Xlint:-options -nowarn -cp "$A;$O/c" -d $O/s $O/src/*.java
"$J/jar.exe" cf $O/h.jar -C $O/c . ; "$J/jar.exe" cf $O/s.jar -C $O/s .
cmd //c "$(cygpath -w $SDK/build-tools/36.1.0/d8.bat)" --min-api 26 --lib $A --output $O/dexh $O/h.jar $D/core/classes.jar $D/enhances/classes.jar &
cmd //c "$(cygpath -w $SDK/build-tools/36.1.0/d8.bat)" --min-api 26 --lib $A --classpath $O/h.jar --output $O/dexs $O/s.jar & wait
export MSYS_NO_PATHCONV=1; ADB="$SDK/platform-tools/adb.exe"; T=/data/local/tmp/gcs; $ADB shell mkdir -p $T
$ADB push $O/dexh/classes.dex $T/h.dex >/dev/null; $ADB push $O/dexs/classes.dex $T/stubs.dex >/dev/null
$ADB push $D/core/jni/arm64-v8a/libpine.so $T/ >/dev/null; $ADB push $D/enhances/jni/arm64-v8a/libpine-enhances.so $T/ >/dev/null; echo pushed

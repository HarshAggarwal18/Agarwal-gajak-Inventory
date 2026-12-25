#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
BT=${BT:-"$ANDROID_HOME/build-tools/35.0.0"}
API=${API:-"$ANDROID_HOME/platforms/android-35/android.jar"}
OUT=$(mktemp -d "$PWD/build.XXXXXX")
KOTLIN_LIB=${KOTLIN_LIB:-"$KOTLIN_HOME/lib"}
"$BT/aapt" package -f -M android/AndroidManifest.xml -S android/res -A android/assets -I "$API" -F "$OUT/app.apk"
java -cp "$KOTLIN_LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 1.8 \
  -cp "$API:$KOTLIN_LIB/kotlin-stdlib.jar" -d "$OUT/native.jar" android/*.kt
"$BT/d8" --lib "$API" --min-api 26 --output "$OUT" "$OUT/native.jar" "$KOTLIN_LIB/kotlin-stdlib.jar"
(cd "$OUT"; zip -q app.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/app.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "${KEYSTORE:?Set KEYSTORE}" --ks-pass env:KS_PASS --out Agarwal-Gajak.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose Agarwal-Gajak.apk

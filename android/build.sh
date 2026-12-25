#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
BT=${BT:-"$ANDROID_HOME/build-tools/35.0.0"}
API=${API:-"$ANDROID_HOME/platforms/android-35/android.jar"}
OUT=$(mktemp -d "$PWD/build.XXXXXX")
mkdir "$OUT/assets" "$OUT/classes"
cp index.html "$OUT/assets/"
"$BT/aapt" package -f -M android/AndroidManifest.xml -S android/res -A "$OUT/assets" -I "$API" -F "$OUT/app.apk"
if [[ -n ${ECJ:-} ]]; then
 java -jar "$ECJ" -1.8 -bootclasspath "$API:$BT/core-lambda-stubs.jar" -d "$OUT/classes" android/MainActivity.java
else
 javac -source 8 -target 8 -bootclasspath "$API:$BT/core-lambda-stubs.jar" -d "$OUT/classes" android/MainActivity.java
fi
"$BT/d8" --lib "$API" --min-api 26 --output "$OUT" "$OUT"/classes/in/agarwalgajak/stock/*.class
(cd "$OUT"; zip -q app.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/app.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "${KEYSTORE:?Set KEYSTORE}" --ks-pass env:KS_PASS --out Agarwal-Gajak.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose Agarwal-Gajak.apk

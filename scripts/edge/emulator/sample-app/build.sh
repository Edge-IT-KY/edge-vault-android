#!/usr/bin/env bash
# Builds sample-app into the APK named in $1. Needs ANDROID_HOME and Java.
set -euo pipefail
cd "$(dirname "$0")"
OUT="$(mktemp -d)"
TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)"
JAR="$(ls -d "$ANDROID_HOME"/platforms/android-3[0-9]*/android.jar | sort -V | tail -1)"
javac -source 11 -target 11 -nowarn -classpath "$JAR" -d "$OUT" MainActivity.java
"$TOOLS/d8" --min-api 29 --lib "$JAR" --output "$OUT" $(find "$OUT" -name '*.class')
"$TOOLS/aapt2" compile --dir res -o "$OUT/res.zip"
"$TOOLS/aapt2" link "$OUT/res.zip" --manifest AndroidManifest.xml -I "$JAR" -o "$OUT/app.apk"
(cd "$OUT" && zip -q app.apk classes.dex)
"$TOOLS/zipalign" 4 "$OUT/app.apk" "$OUT/aligned.apk"
keytool -genkeypair -keystore "$OUT/key.jks" -storepass throwaway -alias t -dname CN=test -keyalg RSA -validity 30 2> /dev/null
"$TOOLS/apksigner" sign --ks "$OUT/key.jks" --ks-pass pass:throwaway --out "$1" "$OUT/aligned.apk"

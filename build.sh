#!/usr/bin/env bash
# Builds app.apk without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
set -euo pipefail
cd "$(dirname "$0")"
VERSION="$(tr -d ' \n' < VERSION)"
IFS=. read -r V_MAJOR V_MINOR V_PATCH <<< "$VERSION"
V_PATCH="${V_PATCH:-0}"
CODE=$((V_MAJOR * 10000 + V_MINOR * 100 + V_PATCH))
KEYSTORE="${KEYSTORE:-debug.keystore}"
SDK="${ANDROID_SDK:-${ANDROID_HOME:-}}"
if [ -z "$SDK" ]; then # no variable set: try the usual places
    for d in ../android-sdk "$HOME/Android/Sdk"; do
        if [ -d "$d/build-tools/35.0.0" ]; then SDK="$(cd "$d" && pwd)"; break; fi
    done
fi
[ -n "$SDK" ] || { echo "Android SDK not found: set ANDROID_SDK" >&2; exit 1; }
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"

rm -rf out && mkdir -p out/gen out/classes out/dex
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk -I "$JAR" --manifest AndroidManifest.xml --java out/gen \
    --min-sdk-version 30 --target-sdk-version 35 --version-code "$CODE" --version-name "$VERSION" out/res.zip
javac -source 17 -target 17 -Xlint:-options -cp "$JAR" -d out/classes $(find src out/gen -name '*.java')
"$BT/d8" --lib "$JAR" --min-api 30 --output out/dex $(find out/classes -name '*.class')
(cd out/dex && zip -q ../base.apk classes.dex)
"$BT/zipalign" -f 4 out/base.apk out/aligned.apk
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=LockClock Debug" >/dev/null 2>&1
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --out app.apk out/aligned.apk
ls -la app.apk

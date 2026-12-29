#!/usr/bin/env bash
# build.sh <package> <out.apk>
set -euo pipefail
D="$(cd "$(dirname "$0")" && pwd)"; W=$(mktemp -d); BT=$ANDROID_HOME/build-tools/35.0.0; JAR=$ANDROID_HOME/platforms/android-36/android.jar
sed "s/PKG/$1/" "$D/AndroidManifest.xml" > "$W/AndroidManifest.xml"
"$BT/aapt2" link -o "$W/b.apk" -I "$JAR" --manifest "$W/AndroidManifest.xml" --min-sdk-version 30 --target-sdk-version 34
mkdir "$W/c" "$W/d"; javac -source 17 -target 17 -Xlint:-options -cp "$JAR" -d "$W/c" "$D"/src/stand/*.java
"$BT/d8" --lib "$JAR" --min-api 30 --output "$W/d" $(find "$W/c" -name '*.class')
(cd "$W/d" && zip -q ../b.apk classes.dex); "$BT/zipalign" -f 4 "$W/b.apk" "$W/a.apk"
[ -f /tmp/stand.ks ] || keytool -genkeypair -keystore /tmp/stand.ks -storepass android -keypass android -alias k -keyalg RSA -validity 1000 -dname CN=Stand >/dev/null 2>&1
"$BT/apksigner" sign --ks /tmp/stand.ks --ks-pass pass:android --out "$2" "$W/a.apk"

#!/bin/bash
set -eu
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:?Set ANDROID_HOME}
tools=${BUILD_TOOLS:-$sdk/build-tools/35.0.0}
api=${ANDROID_JAR:-$sdk/platforms/android-35/android.jar}
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
mkdir "$temp/classes" "$temp/dex"
java com.sun.tools.javac.Main -source 8 -target 8 -classpath "$api" -d "$temp/classes" src/*.java
"$tools/d8" --min-api 26 --lib "$api" --output "$temp/dex" "$temp"/classes/offline/kings/*.class
"$tools/aapt2" compile --dir res -o "$temp/res.zip"
"$tools/aapt2" link -I "$api" -A assets --manifest AndroidManifest.xml -o "$temp/raw.apk" "$temp/res.zip"
(cd "$temp/dex"; zip -q "$temp/raw.apk" classes.dex)
"$tools/zipalign" -f -p 4 "$temp/raw.apk" "$temp/aligned.apk"
cp "$temp/aligned.apk" KingsParser-unsigned.apk
"$tools/aapt" dump badging KingsParser-unsigned.apk | head -10
echo 'Unsigned build complete. Run ./sign.sh only on the key owner’s machine.'

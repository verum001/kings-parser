#!/bin/bash
set -eu
cd "$(dirname "$0")"
root=$PWD
deps=${ROBO_DEPS:-$root/.robo}
mkdir -p "$deps"
if [ ! -f "$deps/robolectric-4.14.1.jar" ]; then
 (cd "$deps"; python3 "$root/tests/dependencies.py")
fi
(cd "$deps"; sha256sum --quiet -c "$root/tests/jars.sha256")
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir -p "$out/com/android/tools"
cat > "$out/com/android/tools/test_config.properties" <<END
android_merged_manifest=$root/AndroidManifest.xml
android_merged_assets=$root/assets
android_resource_apk=$root/KingsParser-unsigned.apk
android_custom_package=offline.kings
android_merged_resources=$root/res
END
api=${ANDROID_JAR:-$ANDROID_HOME/platforms/android-35/android.jar}
cp=$(printf '%s:' "$deps"/*.jar)
java com.sun.tools.javac.Main -cp "$api:$cp" -d "$out" src/*.java tests/Flow.java
java --add-opens=java.base/java.io=ALL-UNNAMED -Drobolectric.dependency.dir="$deps" -cp "$out:$deps/*" org.junit.runner.JUnitCore offline.kings.Flow

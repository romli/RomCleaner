#!/usr/bin/env bash
# Build the RomCleaner read-only scanner prototype without Gradle/AndroidX.
# Requires JDK 17, Android platform 34, and build-tools 34.0.0.
set -euo pipefail
cd "$(dirname "$0")"

export _JAVA_OPTIONS="${_JAVA_OPTIONS:--Xmx512m}"

SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
BUILD_TOOLS="$SDK/build-tools/34.0.0"
AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER_JAR="$BUILD_TOOLS/lib/apksigner.jar"

for file in "$ANDROID_JAR" "$AAPT2" "$D8" "$ZIPALIGN" "$APKSIGNER_JAR"; do
  if [ ! -e "$file" ]; then
    echo "Missing: $file" >&2
    echo "Install Android platform 34 + build-tools 34.0.0, or set ANDROID_SDK_ROOT." >&2
    exit 1
  fi
done

OUT_APK="${1:-$PWD/dist/RomCleaner-0.1.0.apk}"
mkdir -p "$(dirname "$OUT_APK")" build/classes build/dex build/res

echo "== javac =="
find app/src/main/java -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -cp "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

echo "== d8 =="
rm -rf build/dex
mkdir -p build/dex
"$D8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')

echo "== aapt2 compile =="
"$AAPT2" compile --dir app/src/main/res -o build/res.zip

echo "== aapt2 link =="
"$AAPT2" link -o build/unsigned.apk -I "$ANDROID_JAR" \
  --manifest app/src/main/AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 1 --version-name 0.1.0 \
  build/res.zip

echo "== add classes.dex =="
(cd build/dex && zip -q ../unsigned.apk classes.dex)

echo "== zipalign =="
"$ZIPALIGN" -f -p 4 build/unsigned.apk build/aligned.apk

if [ ! -e debug.keystore ]; then
  echo "== create debug keystore =="
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

echo "== apksigner (debug) =="
java -jar "$APKSIGNER_JAR" sign --ks debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --out "$OUT_APK" build/aligned.apk

echo "== verify signature =="
java -jar "$APKSIGNER_JAR" verify --verbose "$OUT_APK"

echo "APK ready: $OUT_APK"
ls -lh "$OUT_APK"
sha256sum "$OUT_APK"

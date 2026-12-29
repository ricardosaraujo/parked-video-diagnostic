#!/usr/bin/env bash
# Builds a debug-signed diagnostic APK with the Android SDK build tools
# directly (no Gradle, no third-party dependencies).
set -euo pipefail

APP_NAME="parked-video-diagnostic"
EXPECTED_CATEGORY="video"
MIN_SDK=26
TARGET_SDK=35
BUILD_TOOLS_VERSION="35.0.0"

SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [ -z "$SDK" ]; then
  echo "ANDROID_SDK_ROOT / ANDROID_HOME is not set" >&2
  exit 1
fi
BT="$SDK/build-tools/$BUILD_TOOLS_VERSION"
PLATFORM="$SDK/platforms/android-$TARGET_SDK/android.jar"
for tool in aapt2 d8 zipalign apksigner; do
  test -x "$BT/$tool" || { echo "Missing $BT/$tool" >&2; exit 1; }
done
test -f "$PLATFORM" || { echo "Missing $PLATFORM" >&2; exit 1; }

# Honesty checks on the source manifest before building.
grep -q "android:appCategory=\"$EXPECTED_CATEGORY\"" app/src/main/AndroidManifest.xml
grep -q 'android.intent.category.CAR_LAUNCHER' app/src/main/AndroidManifest.xml
if grep -q 'android:name="distractionOptimized"' app/src/main/AndroidManifest.xml; then
  echo "distractionOptimized must NOT be declared for a parked app" >&2
  exit 1
fi

rm -rf build dist
mkdir -p build/gen build/classes build/dex dist

"$BT/aapt2" link \
  -o build/unsigned.apk \
  -I "$PLATFORM" \
  --manifest app/src/main/AndroidManifest.xml \
  --java build/gen \
  --min-sdk-version "$MIN_SDK" \
  --target-sdk-version "$TARGET_SDK" \
  --version-code 1 \
  --version-name 1.0

find app/src/main/java build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 17 -target 17 \
  -classpath "$PLATFORM" -d build/classes @build/sources.txt

# shellcheck disable=SC2046
"$BT/d8" --min-api "$MIN_SDK" --lib "$PLATFORM" \
  --output build/dex $(find build/classes -name '*.class')

zip -q -j build/unsigned.apk build/dex/classes.dex
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

keytool -genkeypair -keystore build/debug.keystore \
  -storepass android -keypass android -alias androiddebugkey \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1

APK="dist/$APP_NAME-debug.apk"
"$BT/apksigner" sign --ks build/debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --out "$APK" build/aligned.apk
"$BT/apksigner" verify --verbose "$APK" | tee dist/apksigner-verify.txt
"$BT/aapt2" dump badging "$APK" | tee dist/badging.txt
"$BT/aapt2" dump xmltree "$APK" --file AndroidManifest.xml > dist/manifest-xmltree.txt
grep -q 'CAR_LAUNCHER' dist/manifest-xmltree.txt
sha256sum "$APK" | tee dist/sha256.txt
ls -lh dist/

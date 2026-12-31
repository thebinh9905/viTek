#!/usr/bin/env bash
set -euo pipefail

# Runs the Smart edition's JVM tests against the real typing engine, builds both debug APKs, and checks
# that the offline edition has no INTERNET permission. Needs ANDROID_HOME, a JDK, and the libraries from
# Apps/android/scripts/build_rust_android.sh.
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
JAVA_HOME_PATH="${JAVA_HOME:-$(cd "$(dirname "$(readlink -f "$(command -v javac)")")/.." && pwd)}"

cargo build --release --manifest-path "$ROOT/CoreRust/Cargo.toml" -p vitek-core
LIB_DIR="$ROOT/CoreRust/target/release"
TMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/vitek-android-app.XXXXXX")"
trap 'rm -rf "$TMP_DIR"' EXIT

case "$(uname -s)" in
  Darwin) MD=darwin; LIB=libvitek_jni.dylib; SHARED=(-dynamiclib) ;;
  *) MD=linux; LIB=libvitek_jni.so; SHARED=(-shared -fPIC) ;;
esac
cc -std=c11 -Wall -Wextra -Werror -O2 "${SHARED[@]}" \
  -I "$JAVA_HOME_PATH/include" -I "$JAVA_HOME_PATH/include/$MD" \
  -I "$ROOT/Sources/CVitekCoreHeaders/include" \
  "$ROOT/Apps/android/core-jni/vitek_jni.c" \
  -L "$LIB_DIR" -lvitek_core -Wl,-rpath,"$LIB_DIR" -o "$TMP_DIR/$LIB"

VITEK_JNI_LIB_DIR="$TMP_DIR" gradle -p "$ROOT/Apps/android" \
  testSmartDebugUnitTest assembleOfflineDebug assembleSmartDebug

APK_DIR="$ROOT/Apps/android/app/build/outputs/apk"
AAPT2="$ANDROID_HOME/build-tools/35.0.0/aapt2"
offline="$("$AAPT2" dump permissions "$APK_DIR/offline/debug/app-offline-debug.apk")"
smart="$("$AAPT2" dump permissions "$APK_DIR/smart/debug/app-smart-debug.apk")"
if grep -q 'android.permission.INTERNET' <<< "$offline"; then
  echo "ERROR: the offline edition must not request INTERNET" >&2
  exit 1
fi
grep -q 'android.permission.INTERNET' <<< "$smart" || { echo "ERROR: the smart edition needs INTERNET" >&2; exit 1; }
# A path here means the library was linked by its location on this machine and cannot load on a phone.
for edition in offline smart; do
  for abi in arm64-v8a armeabi-v7a x86_64; do
    if unzip -p "$APK_DIR/$edition/debug/app-$edition-debug.apk" "lib/$abi/libvitek_jni.so" | grep -aq '/libvitek_core.so'; then
      echo "ERROR: $edition/$abi libvitek_jni.so links libvitek_core.so by path; rebuild with build_rust_android.sh" >&2
      exit 1
    fi
  done
done
echo "Android app: both editions OK"

#!/bin/sh
# Builds Mortal1-SystemTweaks.apk (framework overlay) with aapt2. Same signing env as settingsoverlay/build.sh.
set -e
cd "$(dirname "$0")"
OUT=${1:-../out/Mortal1-SystemTweaks.apk}
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
JAR=$(ls -d "$ANDROID_HOME"/platforms/android-3[4-9]/android.jar | sort -V | head -1)
W=build; rm -rf $W; mkdir -p $W
"$BT/aapt2" compile --dir res -o $W/res.zip
"$BT/aapt2" link -o $W/unsigned.apk -I "$JAR" --manifest AndroidManifest.xml --no-resource-removal \
  --version-code "${VERSION_CODE:-1}" --version-name "0.1.${VERSION_CODE:-dev}" $W/res.zip
"$BT/zipalign" -f -p 4 $W/unsigned.apk $W/aligned.apk
if [ -n "$SIGNING_KEYSTORE_PATH" ]; then
  "$BT/apksigner" sign --ks "$SIGNING_KEYSTORE_PATH" --ks-pass env:SIGNING_STORE_PASSWORD \
    --ks-key-alias "$SIGNING_KEY_ALIAS" --key-pass env:SIGNING_KEY_PASSWORD --out "$OUT" $W/aligned.apk
else
  keytool -genkeypair -keystore $W/debug.jks -storepass android -keypass android -alias debug -keyalg RSA \
    -validity 10000 -dname "CN=debug" >/dev/null 2>&1
  "$BT/apksigner" sign --ks $W/debug.jks --ks-pass pass:android --out "$OUT" $W/aligned.apk
fi
"$BT/aapt2" dump resources "$OUT" | grep -E "config_|audio_assets" | head

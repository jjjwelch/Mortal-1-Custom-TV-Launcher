#!/bin/sh
# Builds Mortal1-SettingsTheme.apk with aapt2 directly (Gradle can't link an overlay against another
# app's resources). The stub gives Settings' style names their real IDs (from the box's TvSettings
# build) so the overlay's window theme can point back at them; the overlay itself uses package ID 0x7e
# so it doesn't clash with the stub's 0x7f.
# Env: ANDROID_HOME, VERSION_CODE; optional SIGNING_KEYSTORE_PATH, SIGNING_STORE_PASSWORD,
# SIGNING_KEY_ALIAS, SIGNING_KEY_PASSWORD. Output: $1 (default out/Mortal1-SettingsTheme.apk)
set -e
cd "$(dirname "$0")"
OUT=${1:-../out/Mortal1-SettingsTheme.apk}
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
JAR=$(ls -d "$ANDROID_HOME"/platforms/android-3[4-9]/android.jar | sort -V | head -1)
W=build; rm -rf $W; mkdir -p $W/stub $W/ov
"$BT/aapt2" compile --dir stub/res -o $W/stub/res.zip
"$BT/aapt2" link -o $W/stub.apk -I "$JAR" --manifest stub/AndroidManifest.xml --stable-ids stub/ids.txt $W/stub/res.zip
"$BT/aapt2" compile --dir res -o $W/ov/res.zip
"$BT/aapt2" link -o $W/unsigned.apk -I "$JAR" -I $W/stub.apk --manifest AndroidManifest.xml \
  --package-id 0x7e --allow-reserved-package-id --no-resource-removal \
  --min-sdk-version 28 --target-sdk-version 34 \
  --version-code "${VERSION_CODE:-1}" --version-name "0.1.${VERSION_CODE:-dev}" $W/ov/res.zip
"$BT/zipalign" -f -p 4 $W/unsigned.apk $W/aligned.apk
if [ -n "$SIGNING_KEYSTORE_PATH" ]; then
  "$BT/apksigner" sign --ks "$SIGNING_KEYSTORE_PATH" --ks-pass env:SIGNING_STORE_PASSWORD \
    --ks-key-alias "$SIGNING_KEY_ALIAS" --key-pass env:SIGNING_KEY_PASSWORD --out "$OUT" $W/aligned.apk
else
  [ -f "$W/debug.jks" ] || keytool -genkeypair -keystore $W/debug.jks -storepass android -keypass android \
    -alias debug -keyalg RSA -validity 10000 -dname "CN=debug" >/dev/null 2>&1
  "$BT/apksigner" sign --ks $W/debug.jks --ks-pass pass:android --out "$OUT" $W/aligned.apk
fi
"$BT/aapt2" dump resources "$OUT" | grep -E "Theme.Settings.TwoPanel|font|tp_fragment" | head

#!/usr/bin/env bash
# Builds Serpentia.apk with the raw Android SDK toolchain (no Gradle needed).
set -euo pipefail
cd "$(dirname "$0")"

SDK=${ANDROID_HOME:-/opt/android-sdk}
BT=$SDK/build-tools/35.0.0
PLAT=$SDK/platforms/android-35/android.jar
OUT=build

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes"

echo "▸ Compilando recursos"
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$PLAT" --manifest AndroidManifest.xml \
  -R "$OUT/res.zip" --java "$OUT/gen" --auto-add-overlay \
  --min-sdk-version 26 --target-sdk-version 35 --version-code 1 --version-name 1.0

echo "▸ Compilando Java"
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 \
  -bootclasspath "$PLAT" -d "$OUT/classes" $(find src "$OUT/gen" -name '*.java')

echo "▸ Dexando"
"$BT/d8" --release --min-api 26 --lib "$PLAT" --output "$OUT" $(find "$OUT/classes" -name '*.class')

echo "▸ Empaquetando"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT" && zip -q -j unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

if [ ! -f serpentia.jks ]; then
  keytool -genkeypair -keystore serpentia.jks -storepass serpentia -keypass serpentia \
    -alias serpentia -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Serpentia, O=Serpentia Games, C=ES" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks serpentia.jks --ks-pass pass:serpentia --key-pass pass:serpentia \
  --out Serpentia.apk "$OUT/aligned.apk"
"$BT/apksigner" verify Serpentia.apk
echo "✔ Serpentia.apk listo ($(du -h Serpentia.apk | cut -f1))"

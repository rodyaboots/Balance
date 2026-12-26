#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Specify ANDROID_HOME for Android SDK 35}"
platform="${ANDROID_JAR:-$ANDROID_HOME/platforms/android-35/android.jar}"
bt="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
out="$PWD/out"
src="$PWD/app/src/main"
mkdir -p "$out"
tmp=$(mktemp -d "$out/temp.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp"/{classes,dex,generated}
"$bt/aapt2" compile --dir "$src/res" -o "$tmp/res.zip"
"$bt/aapt2" link -I "$platform" --manifest "$src/AndroidManifest.xml" -0 wav --java "$tmp/generated" -o "$tmp/unsigned.apk" "$tmp/res.zip"
find "$src/java" "$tmp/generated" -name '*.java' -print0 >"$tmp/list"
if [ -n "${ECJ:-}" ]; then
  xargs -0 java -jar "$ECJ" -proc:none -encoding UTF-8 -1.8 -bootclasspath "$platform:$bt/core-lambda-stubs.jar" -d "$tmp/classes" < "$tmp/list"
else
  xargs -0 javac -proc:none -encoding UTF-8 -source 8 -target 8 -bootclasspath "$platform:$bt/core-lambda-stubs.jar" -d "$tmp/classes" < "$tmp/list"
fi
(cd "$tmp/classes" && zip -q -r "$tmp/classes.jar" .)
"$bt/d8" --release --min-api 28 --lib "$platform" --output "$tmp/dex" "$tmp/classes.jar"
(cd "$tmp/dex" && zip -q "$tmp/unsigned.apk" classes.dex)
"$bt/zipalign" -f 4 "$tmp/unsigned.apk" "$tmp/aligned.apk"
key="${KEYSTORE:-$out/local.p12}"
if [ ! -f "$key" ]; then
  if [ -z "${KEY_PASS:-}" ]; then
    umask 077
    openssl rand -hex 24 > "$out/key-password"
    export KEY_PASS=$(cat "$out/key-password")
  fi
  keytool -genkeypair -storetype PKCS12 -keystore "$key" -storepass:env KEY_PASS -alias balance -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Balance, O=Stereo Balance"
fi
if [ -z "${KEY_PASS:-}" ]; then export KEY_PASS=$(cat "$out/key-password"); fi
"$bt/apksigner" sign --ks "$key" --ks-pass env:KEY_PASS --v4-signing-enabled false --out "$out/Balance.apk" "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose "$out/Balance.apk"
"$bt/zipalign" -c 4 "$out/Balance.apk"

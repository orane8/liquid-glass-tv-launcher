#!/usr/bin/env bash
# Sign only on the machine holding the original Lumen key. Passwords are prompted.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
tools="$ANDROID_HOME/build-tools/34.0.0"
input=app/build/outputs/apk/release/app-release-unsigned.apk
out=app/build/outputs/apk/release/Lumen-v3.0.0.apk
expected=611e21a0438ee04b106520251be2857c7efcdf6af4b7ef81369730d3d068fa7a
if [[ $# != 2 || ! -f "$1" || ! -f "$input" ]]; then
  echo "Run ./gradlew :app:assembleRelease first, then tools/sign-reel.sh /absolute/path/to/original-keystore alias" >&2
  exit 1
fi
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"$tools/aapt" dump badging "$input" > "$tmp/manifest"
grep -Fq "package: name='com.liquidglass.tvlauncher' versionCode='19' versionName='3.0.0'" "$tmp/manifest"
"$tools/zipalign" -c 4 "$input"
"$tools/apksigner" sign --ks "$1" --ks-key-alias "$2" --out "$tmp/signed.apk" "$input"
"$tools/apksigner" verify --print-certs "$tmp/signed.apk" > "$tmp/certs"
digest=$(awk '/certificate SHA-256 digest:/ {print $NF}' "$tmp/certs")
if [[ "$digest" != "$expected" ]]; then
  echo "Signing certificate differs from v2.1.2. Stopping before export." >&2
  exit 1
fi
mv "$tmp/signed.apk" "$out"
echo "Verified $out"

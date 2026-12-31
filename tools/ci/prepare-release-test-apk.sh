#!/usr/bin/env bash
set -euo pipefail
# Ephemeral, isolated CI-only certificate. No production signing key or repo
# secrets are loaded, no release/draft is made, and the temporary key is not uploaded.
source_apk="${1:?unsigned release APK path}"
tools="${ANDROID_HOME:?}/build-tools/36.0.0"
out=".ci-inputs"
keydir="$(mktemp -d "${RUNNER_TEMP:?}/clock-test-key.XXXXXXXX")"
trap 'rm -rf -- "$keydir"' EXIT
test -s "$source_apk"
if "$tools/apksigner" verify "$source_apk" >/dev/null 2>&1; then
  echo "Expected unsigned production-flavor input, not a signed APK" >&2
  exit 1
fi
mkdir -p "$out"
unsigned="$out/clock-release-aligned-unsigned.apk"
test_apk="$out/clock-release-test-signed.apk"
"$tools/zipalign" -p -f 4 "$source_apk" "$unsigned"
"$tools/zipalign" -c -p 4 "$unsigned"
python3 tools/ci/verify-apk-payload.py "$source_apk" "$unsigned" --write-manifest "$out/release-payload-sha256.json"
keytool -genkeypair -alias clock-ci-test -keyalg RSA -keysize 2048 -validity 7 \
  -dname 'CN=Clock CI Test Only' -storetype PKCS12 -keystore "$keydir/test.p12" \
  -storepass android -keypass android >/dev/null
"$tools/apksigner" sign --ks "$keydir/test.p12" --ks-key-alias clock-ci-test \
  --ks-pass pass:android --key-pass pass:android --v1-signing-enabled false \
  --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --out "$test_apk" "$unsigned"
"$tools/apksigner" verify --min-sdk-version 26 --print-certs "$test_apk" > "$out/test-signature.txt"
"$tools/zipalign" -c -p 4 "$test_apk"
python3 tools/ci/verify-apk-payload.py "$unsigned" "$test_apk" --compare-manifest "$out/release-payload-sha256.json"
# This is the file that may subsequently be signed offline with the production
# certificate, never the CI test-signed file.
echo "Verified unsigned release prepared: $unsigned"

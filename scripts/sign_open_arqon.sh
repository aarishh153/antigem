#!/usr/bin/env bash
# Run from the project root. Keep the PKCS12 store and password file outside the checkout.
# Usage: ANDROID_BUILD_TOOLS=/path/to/build-tools/37.0.0 bash scripts/sign_open_arqon.sh INPUT OUTPUT STORE PASSWORD_FILE
set -euo pipefail
umask 077
[[ $# == 4 ]] || { echo "Expected input, output, PKCS12 and password file" >&2; exit 2; }
input=$1
output=$2
store=$3
password=$4
tools=${ANDROID_BUILD_TOOLS:?Set ANDROID_BUILD_TOOLS}
expected=58a6b4a92588c8cdeb0486c96a6b124b6563638e344a1e5d76d82ead99ded33b
[[ -s "$input" && -s "$store" && -s "$password" && ! -e "$output" ]] || {
  echo "Missing inputs or output already exists" >&2
  exit 1
}
work=$(mktemp -d "$(dirname "$output")/.arqon-sign.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
"$tools/aapt2" dump badging "$input" > "$work/badging"
grep -Fq "package: name='open.arqon' versionCode='$(python3 scripts/release_version.py code)' versionName='$(python3 scripts/release_version.py name)'" "$work/badging"
grep -Eq "^native-code:.*'arm64-v8a'" "$work/badging"
"$tools/zipalign" -c -P 16 4 "$input"
actual=$(keytool -exportcert -keystore "$store" -storetype PKCS12 -alias open-arqon -storepass:file "$password" | sha256sum | cut -d' ' -f1)
[[ "$actual" == "$expected" ]] || { echo "Unexpected release certificate" >&2; exit 1; }
"$tools/apksigner" sign --ks "$store" --ks-type PKCS12 --ks-key-alias open-arqon \
  --ks-pass "file:$password" --v2-signing-enabled true --v3-signing-enabled true \
  --v4-signing-enabled false --out "$work/release.apk" "$input"
"$tools/apksigner" verify --verbose --print-certs "$work/release.apk" | tee "$work/verify"
grep -Fqx "Number of signers: 1" "$work/verify"
grep -Fq "certificate SHA-256 digest: $expected" "$work/verify"
grep -Eq '^Verified using v2 scheme .*: true$' "$work/verify"
grep -Eq '^Verified using v3 scheme .*: true$' "$work/verify"
"$tools/zipalign" -c -P 16 4 "$work/release.apk"
unzip -tq "$work/release.apk"
mv -T "$work/release.apk" "$output"

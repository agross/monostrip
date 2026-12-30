#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_KEYSTORE_BASE64:?Missing ANDROID_KEYSTORE_BASE64}"
: "${ANDROID_STORE_PASSWORD:?Missing ANDROID_STORE_PASSWORD}"
: "${ANDROID_KEY_ALIAS:?Missing ANDROID_KEY_ALIAS}"
: "${ANDROID_KEY_PASSWORD:?Missing ANDROID_KEY_PASSWORD}"

tools="$ANDROID_HOME/build-tools/35.0.0"
keystore=$(mktemp)
trap 'rm -f "$keystore"' EXIT
printf '%s' "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$keystore"
unset ANDROID_KEYSTORE_BASE64

apk="monostrip-${RELEASE_VERSION}${2:-}.apk"
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias "$ANDROID_KEY_ALIAS" \
    --ks-pass env:ANDROID_STORE_PASSWORD --key-pass env:ANDROID_KEY_PASSWORD \
    --out "$apk" "$1"
"$tools/apksigner" verify --verbose "$apk"
"$tools/apksigner" verify --print-certs "$apk" |
    grep -Fx 'Signer #1 certificate SHA-256 digest: 78cbf017ab211b992050be2132da2f322459d7520fa0328782247cc5dd084ad3'
sha256sum "$apk" > "$apk.sha256"

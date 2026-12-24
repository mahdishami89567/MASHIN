#!/usr/bin/env bash
set -euo pipefail
: "${MAKOOS_PASSWORD:?Supply the private keystore password in MAKOOS_PASSWORD}"
dir="$(cd "$(dirname "$0")" && pwd)"
signer="${APKSIGNER:-${ANDROID_HOME:-}/build-tools/36.0.0/apksigner}"
"$signer" sign --ks "${MAKOOS_KEYSTORE:?Provide the path to the private PKCS12 file}" --ks-key-alias upload --ks-pass env:MAKOOS_PASSWORD \
    --v4-signing-enabled false --out "$2" "$1"
info=$("$signer" verify --verbose --print-certs "$2")
echo "$info"
expected=$(openssl x509 -in "$dir/makoos.pem" -outform der | sha256sum | cut -d' ' -f1)
grep -Fqi "Signer #1 certificate SHA-256 digest: $expected" <<< "$info"

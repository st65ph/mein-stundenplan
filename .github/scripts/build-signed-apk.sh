#!/usr/bin/env bash
set -euo pipefail

# Secrets are provided only through environment variables and never written to logs.
: "${ANDROID_KEYSTORE_BASE64:?Missing ANDROID_KEYSTORE_BASE64}"
: "${ANDROID_KEYSTORE_PASSWORD:?Missing ANDROID_KEYSTORE_PASSWORD}"
: "${ANDROID_KEY_ALIAS:?Missing ANDROID_KEY_ALIAS}"
: "${ANDROID_HOME:?Android SDK not found}"
umask 077
keystore=$(mktemp "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/signing-XXXXXXXX.p12")
trap 'rm -f "$keystore"' EXIT
printf '%s' "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$keystore"
export ANDROID_KEYSTORE_PATH="$keystore"

# PKCS#12 created by the documented keytool command uses the same password for both.
expected=$(keytool -exportcert -keystore "$keystore" -storetype PKCS12 -storepass:env ANDROID_KEYSTORE_PASSWORD -alias "$ANDROID_KEY_ALIAS" | sha256sum | cut -d' ' -f1)
[[ "$expected" =~ ^[a-f0-9]{64}$ ]]
VERSION_CODE=$(( $(date +%s) - 1577836800 )) ./gradlew assembleRelease --no-daemon
apk=app/build/outputs/apk/release/app-release.apk
[[ -f "$apk" ]] || { echo 'Signed release APK missing.' >&2; exit 1; }
build_tools=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d -printf '%f\n' | sort -V | tail -n 1)
apksigner="$ANDROID_HOME/build-tools/$build_tools/apksigner"
verified=$("$apksigner" verify --verbose --print-certs "$apk")
printf '%s\n' "$verified"
[[ "$verified" == *"Number of signers: 1"* ]] || { echo 'Unexpected APK signer count.' >&2; exit 1; }
actual=$(printf '%s\n' "$verified" | sed -nE 's/^(Signer #[0-9]+|V[0-9.]+ Signer): certificate SHA-256 digest: //p' | tr '[:upper:]' '[:lower:]' | sort -u)
[[ "$actual" == "$expected" ]] || { echo 'APK signing certificate does not match the configured key.' >&2; exit 1; }

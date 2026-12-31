#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")"
tools=${BUILD_TOOLS:-${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/35.0.0}
dir=${KINGS_KEY_DIR:-"$HOME/.kings-parser-signing"}
input=KingsParser-unsigned.apk
[[ -s "$input" && -x "$tools/apksigner" ]] || { echo 'Build the unsigned APK and install Android build tools first.' >&2; exit 1; }
mkdir -p "$dir"
dir=$(cd "$dir" && pwd -P)
case "$dir/" in "$(pwd -P)/"*) echo 'Keep signing material outside the project.' >&2; exit 1;; esac
key="$dir/owner.p12"
pin="$dir/certificate.sha256"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mode=${1:-sign}
if [[ "$mode" == --init ]]; then
  [[ ! -e "$key" && ! -e "$pin" && ! -e owner-cert.sha256 ]] || { echo 'Signing identity already exists. Restore it or run ./sign.sh.' >&2; exit 1; }
  echo 'Create a strong, unique password in your password manager. Keep it private.'
  keytool -genkeypair -keystore "$key" -storetype PKCS12 -alias kings-parser -keyalg RSA -keysize 3072 -validity 15000 -dname "CN=Kings Parser"
elif [[ "$mode" != sign ]]; then
  echo 'Usage: ./sign.sh [--init]' >&2; exit 1
fi
[[ -s "$key" ]] || { echo 'Restore your owner.p12 backup. First use only: ./sign.sh --init' >&2; exit 1; }
sign_one() {
  "$tools/apksigner" sign --ks "$key" --ks-key-alias kings-parser --v4-signing-enabled false --out "$work/signed.apk" "$input"
  "$tools/apksigner" verify --print-certs --verbose "$work/signed.apk" > "$work/report"
  awk '/^Signer #1 certificate SHA-256 digest:/ {print $NF}' "$work/report" > "$work/digest"
  grep -Eq '^[a-f0-9]{64}$' "$work/digest"
  if [[ -f owner-cert.sha256 ]]; then cmp owner-cert.sha256 "$work/digest"; fi
  if [[ -e "$pin" ]]; then cmp "$pin" "$work/digest"; else cp "$work/digest" "$pin"; fi
}
sign_one
if [[ "$mode" == --init ]]; then
  echo 'Re-enter the same password to verify signing continuity.'
  sign_one
fi
cp "$work/signed.apk" KingsParser.apk
cat "$work/report"
echo 'Keep owner.p12 and certificate.sha256 backed up privately. Share only KingsParser.apk.'

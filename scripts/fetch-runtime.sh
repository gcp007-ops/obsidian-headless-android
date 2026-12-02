#!/usr/bin/env bash
# Monta o runtime Node (pacotes Termux) dentro do APK: jniLibs + cert.pem.
# Os binários não vão para o git; este script os reconstrói a partir de runtime.lock.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MIRROR="${TERMUX_MIRROR:-https://packages-cf.termux.dev/apt/termux-main}"
CACHE="${CACHE:-${XDG_CACHE_HOME:-$HOME/.cache}/obsidian-headless-android/debs}"
WORK="$(mktemp -d "${CACHE%/}/../stage.XXXXXX" 2>/dev/null || mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$CACHE"
JNI="$ROOT/app/src/main/jniLibs/arm64-v8a"; ASSETS="$ROOT/app/src/main/assets/runtime"
mkdir -p "$JNI" "$ASSETS"
grep -v '^#' "$ROOT/runtime.lock" | while read -r name pool sha; do
  [ -z "$name" ] && continue
  deb="$CACHE/$(basename "$pool")"
  if [ ! -f "$deb" ]; then curl -fsSL -o "$deb.part" "$MIRROR/$pool" && mv "$deb.part" "$deb"; fi
  got="$(shasum -a 256 "$deb" | cut -d' ' -f1)"
  [ "$got" = "$sha" ] || { echo "SHA-256 divergente em $name: $got" >&2; exit 1; }
  mkdir -p "$WORK/$name" && (cd "$WORK/$name" && tar xf "$deb" && tar xf data.tar.*)
done
P=data/data/com.termux/files/usr
cp_lib() { cp -L "$WORK/$1/$P/$2" "$JNI/$3"; }
cp -L "$WORK/nodejs-lts/$P/bin/node" "$JNI/libnode_exec.so"
cp_lib zlib lib/libz.so.1 libz_1.so
cp_lib c-ares lib/libcares.so libcares.so
cp_lib libsqlite lib/libsqlite3.so libsqlite3.so
cp_lib openssl lib/libcrypto.so.3 libcrypto_3.so
cp_lib openssl lib/libssl.so.3 libssl_3.so
cp_lib libicu lib/libicui18n.so.79 libicui18n_79.so
cp_lib libicu lib/libicuuc.so.79 libicuuc_79.so
cp_lib libicu lib/libicudata.so.79 libicudata_79.so
cp_lib libc++ lib/libc++_shared.so libc++_shared.so
cp -L "$WORK/ca-certificates/$P/etc/tls/cert.pem" "$ASSETS/cert.pem"
echo "runtime pronto: $(ls "$JNI" | wc -l | tr -d ' ') libs em $JNI"

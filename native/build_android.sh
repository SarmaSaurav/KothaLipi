#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-${NDK_HOME:-}}}"
if [[ -z "$NDK" ]]; then
  for candidate in \
    "$HOME/Android/Sdk/ndk/28.2.13676358" \
    "${ANDROID_HOME:-}/ndk/28.2.13676358" \
    "${ANDROID_SDK_ROOT:-}/ndk/28.2.13676358"; do
    if [[ -d "$candidate" ]]; then
      NDK="$candidate"
      break
    fi
  done
fi

if [[ -z "$NDK" || ! -d "$NDK" ]]; then
  echo "Error: Android NDK not found. Set ANDROID_NDK_HOME." >&2
  exit 1
fi

HOST_OS="$(uname -s | tr '[:upper:]' '[:lower:]')"
case "$HOST_OS" in
  linux*) HOST_TAG="linux-x86_64" ;;
  darwin*)
    if [[ "$(uname -m)" == "arm64" ]]; then HOST_TAG="darwin-arm64"; else HOST_TAG="darwin-x86_64"; fi
    ;;
  *)
    echo "Unsupported host OS: $HOST_OS" >&2
    exit 1
    ;;
esac

BIN="$NDK/toolchains/llvm/prebuilt/$HOST_TAG/bin"
AR="$BIN/llvm-ar"
TINYASR_DIR="$ROOT/native/tinyasr"
JNI_C="$ROOT/native/jni/tinyasr_jni.c"
INCLUDE_DIR="$TINYASR_DIR/include"

if [[ ! -d "$TINYASR_DIR/src" ]]; then
  echo "Error: $TINYASR_DIR not found. Run scripts/fetch_tinyasr.sh first." >&2
  exit 1
fi

build_target() {
  local rust_target="$1"
  local abi="$2"
  local clang="$3"
  local linker_env="$4"
  local ar_env="$5"
  local cc_env="$6"

  echo "=== Building tinyasr staticlib for $abi ($rust_target) ==="
  env "$linker_env=$clang" "$ar_env=$AR" "$cc_env=$clang" \
    cargo build --manifest-path "$TINYASR_DIR/Cargo.toml" --release --target "$rust_target" --features c-api

  local static_lib="$TINYASR_DIR/target/$rust_target/release/libtinyasr.a"
  local out_dir="$ROOT/app/src/main/jniLibs/$abi"
  local out_so="$out_dir/libtinyasr_jni.so"
  mkdir -p "$out_dir"

  echo "=== Linking $out_so (16 KB page aligned) ==="
  "$clang" -shared -fPIC -O2 \
    "-I$INCLUDE_DIR" \
    "$JNI_C" \
    "$static_lib" \
    -Wl,-z,max-page-size=16384 \
    -Wl,--gc-sections \
    -llog -ldl -lm \
    -o "$out_so"

  ls -lh "$out_so"
}

build_target "aarch64-linux-android" "arm64-v8a" "$BIN/aarch64-linux-android26-clang" \
  "CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER" "AR_aarch64_linux_android" "CC_aarch64_linux_android"

build_target "x86_64-linux-android" "x86_64" "$BIN/x86_64-linux-android26-clang" \
  "CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER" "AR_x86_64_linux_android" "CC_x86_64_linux_android"

echo "=== All Android native libraries ready ==="

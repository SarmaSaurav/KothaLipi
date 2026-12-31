#!/usr/bin/env bash
set -euo pipefail

DEST="app/src/main/assets/models"
BASE="https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models"
mkdir -p "$DEST"

fetch_and_verify() {
  local name="$1"
  local expected="$2"
  local out="$DEST/$name"
  if [[ -f "$out" ]]; then
    local existing
    existing="$(sha256sum "$out" | awk '{print $1}')"
    if [[ "$existing" == "$expected" ]]; then
      echo "OK (cached): $name"
      return
    fi
  fi
  echo "Downloading $name..."
  curl -fL "$BASE/$name" -o "$out.tmp"
  local actual
  actual="$(sha256sum "$out.tmp" | awk '{print $1}')"
  if [[ "$actual" != "$expected" ]]; then
    rm -f "$out.tmp"
    echo "SHA-256 mismatch for $name: expected $expected, got $actual" >&2
    exit 1
  fi
  mv "$out.tmp" "$out"
  echo "Verified: $name"
}

fetch_and_verify "gu-bn-pa-si-or-as.tzf.gz" "5199fb8981ed019731d7baa1b078043607814b9c10ee76f0ef741a4583d9c83d"
fetch_and_verify "silero_vad.onnx.gz"       "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13"
fetch_and_verify "tinypar.tpar.gz"          "cc84c450dd4e4fd84932e09f1e4154cced22ce2026a2e949d26ceeca072a4d50"

#!/usr/bin/env bash
set -euo pipefail

PINNED_COMMIT="c2e03f26442ab2e4b9e14c3919a85eede2f86d84"
DEST="native/tinyasr"

if [[ -d "$DEST/.git" ]]; then
  CURRENT="$(git -C "$DEST" rev-parse HEAD || true)"
  if [[ "$CURRENT" == "$PINNED_COMMIT" ]]; then
    echo "OK (cached): tinyasr at $PINNED_COMMIT"
    exit 0
  fi
  rm -rf "$DEST"
fi

mkdir -p native
git clone --filter=blob:none --no-checkout https://github.com/dkaraush/tinyasr.git "$DEST"
git -C "$DEST" sparse-checkout set --no-cone Cargo.toml LICENSE README.md include src
git -C "$DEST" checkout "$PINNED_COMMIT"
echo "Checked out tinyasr at $PINNED_COMMIT"

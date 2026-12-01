#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/libs
file=app/libs/sherpa-onnx-static-link-onnxruntime-2.0.3.aar
sha=7744a3a8f08f017d59c2d8ed8d9b700345561f5abe9f4e06dc6eaef3a0b977b4
if [[ -f "$file" ]] && echo "$sha  $file" | sha256sum -c -; then exit 0; fi
tmp="$file.part"
trap 'rm -f "$tmp"' EXIT
curl --fail --location --proto '=https' --proto-redir '=https' --retry 3 --connect-timeout 20 --max-time 300 \
  https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-static-link-onnxruntime-2.0.3.aar -o "$tmp"
echo "$sha  $tmp" | sha256sum -c -
mv "$tmp" "$file"
unzip -tq "$file"

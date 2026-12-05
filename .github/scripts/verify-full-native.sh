#!/usr/bin/env bash
# The pinned Sherpa AAR statically links ONNX Runtime. Verify the actual ELF
# dependencies and provenance rather than requiring a nonexistent shared object.
set -euo pipefail
apk="${1:?APK required}"
aar="${2:?Verified Sherpa AAR required}"
abi="${3:-arm64-v8a}"
case "$abi" in arm64-v8a) machine='AArch64';; x86_64) machine='Advanced Micro Devices X86-64';; *) exit 2;; esac
expected=7744a3a8f08f017d59c2d8ed8d9b700345561f5abe9f4e06dc6eaef3a0b977b4
echo "$expected  $aar" | sha256sum -c -
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
unzip -Z1 "$apk" > "$tmp/entries"
unzip -Z1 "$aar" > "$tmp/aar-entries"
for lib in liblitertlm_jni.so libsherpa-onnx-jni.so; do
  [[ $(grep -Fxc "lib/$abi/$lib" "$tmp/entries") == 1 ]]
  unzip -p "$apk" "lib/$abi/$lib" > "$tmp/$lib"
  readelf -h "$tmp/$lib" > "$tmp/$lib.header"
  grep -E "Machine:[[:space:]]+$machine$" "$tmp/$lib.header"
  readelf -d "$tmp/$lib" > "$tmp/$lib.dynamic"
  readelf -Ws "$tmp/$lib" > "$tmp/$lib.symbols"
  while IFS= read -r dependency; do
    case "$dependency" in
      libc.so|libm.so|libdl.so|liblog.so|libandroid.so|libz.so|libEGL.so|libGLESv2.so|libGLESv3.so|libjnigraphics.so|libmediandk.so|libOpenSLES.so|libvulkan.so) ;;
      *) grep -Fx "lib/$abi/$dependency" "$tmp/entries" ;;
    esac
  done < <(sed -n 's/.*(NEEDED).*\[\([^]]*\)\].*/\1/p' "$tmp/$lib.dynamic")
done
# This exact pinned artifact is already stripped; reject unexpected substitutions.
[[ $(grep -Fxc "jni/$abi/libsherpa-onnx-jni.so" "$tmp/aar-entries") == 1 ]]
unzip -p "$aar" "jni/$abi/libsherpa-onnx-jni.so" > "$tmp/source-sherpa.so"
cmp "$tmp/source-sherpa.so" "$tmp/libsherpa-onnx-jni.so"
grep -q 'Java_com_k2fsa_sherpa_onnx_OfflineRecognizer_' "$tmp/libsherpa-onnx-jni.so.symbols"
if ! grep -q 'libonnxruntime.so' "$tmp/libsherpa-onnx-jni.so.dynamic"; then
  LC_ALL=C strings "$tmp/libsherpa-onnx-jni.so" > "$tmp/sherpa-strings"
  grep -q 'onnxruntime/core/session/' "$tmp/sherpa-strings"
  echo 'ONNX Runtime: static linkage, verified pinned Sherpa binary'
else
  echo 'ONNX Runtime: shared linkage, dependency present in APK'
fi
sha256sum "$tmp/liblitertlm_jni.so" "$tmp/libsherpa-onnx-jni.so"
echo "Verified native runtime inventory and ELF dependencies: $abi"

#!/usr/bin/env bash
# Preserve each suite's generated reports even when another suite fails.
set -euo pipefail
[[ $# -gt 0 ]] || exit 2
for suite in "$@"; do
  [[ "$suite" =~ ^[a-z][a-z0-9_]*$ ]] || exit 2
done
root=app/build/qa-device-audit
mkdir -p "$root"
status=0
for suite in "$@"; do
  dest="$root/$suite"
  # Refuse to overwrite a previously captured suite.
  [[ ! -e "$dest" ]] || { echo "Duplicate audit destination: $suite" >&2; exit 2; }
  mkdir -p "$dest"
  rm -rf app/build/outputs/androidTest-results app/build/reports/androidTests app/build/ui-audit
  result=0
  bash .github/scripts/integrated-viewer-audit.sh "$suite" || result=$?
  for entry in outputs/androidTest-results reports/androidTests ui-audit; do
    if [[ -d "app/build/$entry" ]]; then
      mkdir -p "$dest/$(dirname "$entry")"
      mv "app/build/$entry" "$dest/$entry"
    fi
  done
  printf '%s\n' "$result" > "$dest/exit-code.txt"
  if [[ "$result" != 0 && "$status" == 0 ]]; then status="$result"; fi
done
exit "$status"

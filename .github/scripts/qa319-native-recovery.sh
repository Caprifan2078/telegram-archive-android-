#!/usr/bin/env bash
set -euo pipefail
model="$1"
case "$model" in
  gigaam) bash .github/scripts/qa292-native-ui.sh ;;
  gigaam_v4) ;;
  *) exit 2 ;;
esac
# QA292 native UI gate includes the corrected explicit save-and-return.
# Exercise once; retain its separate XML before the recovery benchmark replaces it.
bash .github/scripts/qa288-bundle-inline-recovery.sh "$model"

#!/usr/bin/env bash
set -euo pipefail
out="$PWD/app/build/qa211-evidence"
mkdir -p "$out"
failed=0
for suite in fresh_import_queue reading touch_controls; do
  # Preserve separate XML, logs and images for every suite, even on failure.
  rm -rf app/build/ui-audit app/build/outputs/androidTest-results
  rc=0
  bash .github/scripts/integrated-viewer-audit.sh "$suite" || rc=$?
  mkdir -p "$out/$suite"
  if [[ -d app/build/ui-audit ]]; then cp -a app/build/ui-audit "$out/$suite/"; fi
  if [[ -d app/build/outputs/androidTest-results ]]; then cp -a app/build/outputs/androidTest-results "$out/$suite/"; fi
  if [[ "$suite" == fresh_import_queue ]]; then
    adb logcat -d -s ImportQueueQA:I ZipImportQA:I ImportPerf:I '*:S' | tee "$out/$suite/import-timings.txt"
  fi
  if [[ "$suite" == reading ]]; then
    adb pull /sdcard/Download/qa211-chat-rail.png "$out/$suite/qa211-chat-rail.png" || true
    if [[ ! -s "$out/$suite/qa211-chat-rail.png" ]]; then rc=4; fi
  fi
  if [[ "$suite" == touch_controls ]]; then
    adb pull /sdcard/Download/qa211-voice-controls.png "$out/$suite/qa211-voice-controls.png" || true
    if [[ ! -s "$out/$suite/qa211-voice-controls.png" ]]; then rc=4; fi
  fi
  echo "$suite: exit=$rc" | tee -a "$out/suite-status.txt"
  if [[ "$rc" != 0 ]]; then failed=1; fi
done
exit "$failed"

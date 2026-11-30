#!/usr/bin/env bash
# Run only before instrumentation on a disposable Android emulator.
set -euo pipefail
out="${1:?diagnostic directory required}"
mkdir -p "$out"
if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then
  echo "Preflight refuses to restart a launcher on a physical device" >&2
  exit 20
fi
snapshot(){
  adb shell dumpsys window | tr -d '\r' > "$1"
}
snapshot "$out/preflight-window-initial.txt"
focus="$(grep -m1 'mCurrentFocus=' "$out/preflight-window-initial.txt" || true)"
# This specific overlay was already present BEFORE tests in two QA130 jobs.
# Restart only that launcher, at most once, before the app is installed/tested.
# Never force-stop our own package or hide arbitrary application ANRs.
if [[ "$focus" == *"Application Not Responding: com.google.android.apps.nexuslauncher"* ]]; then
  adb shell dumpsys activity lastanr > "$out/preflight-launcher-anr.txt" || true
  echo "Recovering pre-existing NexusLauncher ANR (one attempt)"
  adb shell am force-stop --user 0 com.google.android.apps.nexuslauncher
  timeout 25s adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME > "$out/preflight-launcher-restart.txt" 2>&1 || true
fi
for attempt in $(seq 1 12); do
  snapshot "$out/preflight-window-final.txt"
  focus="$(grep -m1 'mCurrentFocus=' "$out/preflight-window-final.txt" || true)"
  if [[ "$focus" == *"Application Not Responding:"* || "$focus" == *"Application Error:"* ]]; then
    # Another package's error is not recoverable by this script.
    if [[ "$focus" != *"Application Not Responding: com.google.android.apps.nexuslauncher"* ]]; then
      echo "Unexpected foreground error: $focus" >&2
      exit 21
    fi
  elif [[ "$focus" == *"Window{"* ]]; then
    echo "Emulator preflight passed: $focus"
    exit 0
  fi
  sleep 2
done
echo "Emulator is not ready: $focus" >&2
exit 22

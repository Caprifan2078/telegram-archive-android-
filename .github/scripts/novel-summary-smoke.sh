#!/usr/bin/env bash
set -euo pipefail
model="$1"
case "$model" in qwen06|qwen17|gemma4community|qwen3508|qwen352|lfm2526|huihui352|gemma4skillsafe|qwen06q4|qwen2515|gemmae2baltprobe|lfm350q4probe|lfm700q4probe) ;; *) exit 2;; esac
mkdir -p app/build/ui-audit
adb logcat -c
# Stream the public-domain-only benchmark tag, so completed results survive later native failures.
adb logcat -v threadtime -s NovelSummaryQA:I '*:S' > app/build/ui-audit/novel-summary-stream.txt &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
result=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true \
  -Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.WarAndPeaceSummaryRegressionTest \
  "-Pandroid.testInstrumentationRunnerArguments.analystModel=$model" || result=$?
printf '%s\n' "$result" > app/build/ui-audit/benchmark-exit-code.txt
adb logcat -d -t 20000 > app/build/ui-audit/novel-summary-logcat.txt || true
kill "$pid" 2>/dev/null || true
wait "$pid" 2>/dev/null || true
cat app/build/ui-audit/novel-summary-stream.txt
exit "$result"

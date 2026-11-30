#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/ui-audit
model=${1:?model required}
case "$model" in gemmae2baltprobe|gemma4community) ;; *) exit 2;; esac
result=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.RealLocalVisionSmokeTest,org.openarchive.telegram.MediaVisionInputTest -Pandroid.testInstrumentationRunnerArguments.analystModel="$model" || result=$?
adb logcat -d -t 10000 > app/build/ui-audit/vision-logcat.txt || true
grep -E 'VisionSmoke:|LiteRT|lowmemorykiller|Fatal signal' app/build/ui-audit/vision-logcat.txt | tail -n 100 || true
if [[ "$result" != 0 ]]; then exit "$result"; fi
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
cases=[]
for p in pathlib.Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    cases.extend(c for c in ET.parse(p).getroot().iter("testcase") if c.get("classname")=="org.openarchive.telegram.RealLocalVisionSmokeTest")
assert len(cases)==1, "Independent vision test did not execute exactly once"
assert not any(cases[0].find(t) is not None for t in ("failure","error","skipped")), "Native vision test did not pass"
print("Actual independent vision inference: PASS")
PY

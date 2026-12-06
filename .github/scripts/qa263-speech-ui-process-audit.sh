#!/usr/bin/env bash
set -euo pipefail
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
mkdir -p app/build/qa263-ui-evidence
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true
bash .github/scripts/emulator-preflight.sh app/build/qa263-ui-evidence
adb logcat -c
rc=0
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest \
  -PqaLocalModel=true -PqaLocalSpeech=true -PqaProtectedArchiveInstrumentation=true \
  "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.SpeechSettingsProcessUiTest" || rc=$?
adb logcat -d -t 4000 > app/build/qa263-ui-evidence/logcat.txt || true
adb shell dumpsys activity activities > app/build/qa263-ui-evidence/activities.txt || true
adb shell dumpsys window > app/build/qa263-ui-evidence/windows.txt || true
if (( rc != 0 )); then
  grep -E "Background activity|BackgroundActivityStart|BAL_BLOCK|FATAL EXCEPTION|AndroidRuntime|MediaTranscriptActivity|QA263SpeechUI" app/build/qa263-ui-evidence/logcat.txt | tail -n 100 || true
  exit "$rc"
fi
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
expected={"actualSpeechPickerPersistsBothDirectionsAcrossProcesses"}
found=[]
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        if case.get("classname") == "org.openarchive.telegram.SpeechSettingsProcessUiTest":
            assert not any(case.find(tag) is not None for tag in ("failure","error","skipped"))
            found.append(case.get("name"))
assert len(found)==len(expected) and set(found)==expected, found
print("PASS: actual two-process model and language picker test completed")
PY

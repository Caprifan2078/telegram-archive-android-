#!/usr/bin/env bash
set -euo pipefail
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest \
  -PqaLocalModel=true -PqaLocalSpeech=true -PqaProtectedArchiveInstrumentation=true \
  "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.SpeechSettingsStoreTest"
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
expected={"migratesLegacyOnceAndObservesWritesAcrossConnections",
          "concurrentIndependentFieldsAreNotLost","invalidLegacyValuesFallBackSafely"}
found=[]
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        if case.get("classname") == "org.openarchive.telegram.SpeechSettingsStoreTest":
            assert not any(case.find(tag) is not None for tag in ("failure","error","skipped"))
            found.append(case.get("name"))
assert len(found)==len(expected) and set(found)==expected, found
print("PASS: all three settings migration and concurrency tests completed")
PY

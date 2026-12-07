#!/usr/bin/env bash
set -euo pipefail
out=app/build/qa278-native-inline
mkdir -p "$out"
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c
rc=0
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest \
  -PqaLocalModel=true -PqaLocalSpeech=true -PqaProtectedArchiveInstrumentation=true \
  "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.InlineSpeechCancellationTest,org.openarchive.telegram.InlineNativeSpeechE2eTest" || rc=$?
adb logcat -d -s QA278InlineNative:I '*:S' | tee "$out/metrics.txt"
(( rc == 0 )) || exit "$rc"
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
expected={
 ("org.openarchive.telegram.InlineSpeechCancellationTest","cancelAndDetachClearDeadlineAndIgnoreLateResolverCallbacks"),
 ("org.openarchive.telegram.InlineSpeechCancellationTest","downloadPromptOffersSettingsWithoutStartingRecognition"),
 ("org.openarchive.telegram.InlineNativeSpeechE2eTest","actualRussianSpeechIsSavedAndReopenedWithoutSource"),
}
seen=set()
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        identity=(case.get("classname"),case.get("name"))
        if identity in expected:
            assert identity not in seen, identity
            assert not any(case.find(tag) is not None for tag in ("failure","error","skipped")), identity
            seen.add(identity)
assert seen == expected, expected-seen
log=Path("app/build/qa278-native-inline/metrics.txt").read_text()
assert log.count("PASS native inline, persisted text, source-free reopen;")==1
print("PASS: native inline recognition, cancellation, settings and cache reopen")
PY

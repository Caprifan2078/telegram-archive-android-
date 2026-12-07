#!/usr/bin/env bash
set -euo pipefail
model="$1"
case "$model" in
  gigaam|gigaam_v4) ;;
  *) exit 2 ;;
esac
# Exercise the UI/protocol suite once, on a fresh native-enabled emulator.
if [[ "$model" == gigaam ]]; then
  bash .github/scripts/qa263-speech-ui-process-audit.sh
  cp -a app/build/outputs/androidTest-results app/build/qa263-ui-evidence/first-test-xml
  rc=0
  bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest \
    -PqaLocalModel=true -PqaLocalSpeech=true -PqaProtectedArchiveInstrumentation=true \
    "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.InlineTranscriptRegressionTest,org.openarchive.telegram.InlineSpeechProtocolTest,org.openarchive.telegram.SpeechModelRepairUiTest,org.openarchive.telegram.InlineSpeechCancellationTest" || rc=$?
  cp -a app/build/outputs/androidTest-results app/build/qa263-ui-evidence/repair-protocol-test-xml
  (( rc == 0 )) || exit "$rc"
  python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
expected = {
    "org.openarchive.telegram.InlineTranscriptRegressionTest": 2,
    "org.openarchive.telegram.InlineSpeechProtocolTest": 1,
    "org.openarchive.telegram.SpeechModelRepairUiTest": 1,
    "org.openarchive.telegram.InlineSpeechCancellationTest": 2,
}
seen = set()
counts = dict.fromkeys(expected, 0)
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        cls = case.get("classname")
        if cls in expected:
            identity = (cls, case.get("name"))
            assert identity not in seen, identity
            seen.add(identity)
            assert not any(case.find(tag) is not None for tag in ("failure", "error", "skipped")), identity
            counts[cls] += 1
assert counts == expected, counts
print("PASS: six inline, cancellation, service protocol and repair dialog tests")
PY
fi
# Both models must recover real weights twice and decode all 12 pinned clips.
bash .github/scripts/qa288-bundle-inline-recovery.sh "$model"

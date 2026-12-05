#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/ui-audit
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c
rc=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaLocalSpeech=true '-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.SpeechTranscriptionIntegrationTest#baseRecognizesExplicitEnglish,org.openarchive.telegram.SpeechTranscriptionIntegrationTest#baseRecognizesSyntheticEnglish,org.openarchive.telegram.TranscriptWorkspaceRegressionTest' || rc=$?
adb logcat -d -s SpeechBenchmark:I '*:S' | tee app/build/ui-audit/english-metrics.txt
(( rc == 0 )) || exit "$rc"
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
expected={'baseRecognizesExplicitEnglish','baseRecognizesSyntheticEnglish'}
passed=set()
for path in Path('app/build/outputs/androidTest-results').rglob('TEST-*.xml'):
    for case in ET.parse(path).getroot().iter('testcase'):
        if case.get('classname')=='org.openarchive.telegram.SpeechTranscriptionIntegrationTest' and not any(case.find(tag) is not None for tag in ('failure','error','skipped')):
            passed.add(case.get('name'))
assert expected<=passed, 'Missing English mode test evidence: '+str(expected-passed)
PY

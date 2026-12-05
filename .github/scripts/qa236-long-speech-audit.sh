#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/long-speech-audit
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c
rc=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaLocalSpeech=true '-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.LongSpeechBoundaryBenchmarkTest' || rc=$?
adb logcat -d -s LongSpeechQA:I '*:S' | tee app/build/long-speech-audit/metrics.txt
(( rc == 0 )) || exit "$rc"
python3 - <<'PY'
from pathlib import Path
import re
import xml.etree.ElementTree as ET
passed=False
for path in Path('app/build/outputs/androidTest-results').rglob('TEST-*.xml'):
    for case in ET.parse(path).getroot().iter('testcase'):
        if case.get('classname')=='org.openarchive.telegram.LongSpeechBoundaryBenchmarkTest' and case.get('name')=='compareFixedAndAdaptiveGigaAm' and not any(case.find(tag) is not None for tag in ('failure','error','skipped')):
            passed=True
assert passed, 'Missing actual A/B instrumentation result'
log=Path('app/build/long-speech-audit/metrics.txt').read_text()
for mode in ('fixed','adaptive'):
    ids=re.findall(r'mode='+mode+r' sample=(\d+) failed=',log)
    assert sorted(map(int,ids))==[0,1,2], 'Incomplete A/B attempts'
    assert len(re.findall(r'summary mode='+mode+r' attempted=3\b',log))==1, 'Missing aggregate metrics'
print('Verified six native long-speech inference attempts on three paired recordings.')
PY

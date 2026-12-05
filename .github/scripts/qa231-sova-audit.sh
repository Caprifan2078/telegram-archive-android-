#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/sova-speech-audit
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c
rc=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaLocalSpeech=true '-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.SovaHumanSpeechBenchmarkTest' || rc=$?
adb logcat -d -s SovaSpeechQA:I '*:S' | tee app/build/sova-speech-audit/metrics.txt
(( rc == 0 )) || exit "$rc"
python3 - <<'PY'
from pathlib import Path
import re
import xml.etree.ElementTree as ET
expected={'tinyHumanRussian','baseHumanRussian','gigaAmHumanRussian'}
passed=set()
for path in Path('app/build/outputs/androidTest-results').rglob('TEST-*.xml'):
    for case in ET.parse(path).getroot().iter('testcase'):
        if case.get('classname')=='org.openarchive.telegram.SovaHumanSpeechBenchmarkTest' and not any(case.find(tag) is not None for tag in ('failure','error','skipped')):
            passed.add(case.get('name'))
assert passed==expected, 'Missing benchmark methods: '+str(expected-passed)
log=Path('app/build/sova-speech-audit/metrics.txt').read_text()
for model in ('tiny','base','gigaam'):
    sample_ids=re.findall(r'model='+model+r' sample=(\d+) failed=',log)
    assert sorted(map(int,sample_ids))==list(range(12)), 'Incomplete corpus evidence: '+model
    assert len(re.findall(r'summary model='+model+r' attempted=12\b',log))==1, 'Missing summary: '+model
print('Verified all 36 inference attempts; this diagnostic does not certify release accuracy.')
PY

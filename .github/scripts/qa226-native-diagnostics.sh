#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/ui-audit
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c
rc=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaLocalSpeech=true '-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.SpeechCodecDiagnosticTest,org.openarchive.telegram.GigaAmSpeechIntegrationTest,org.openarchive.telegram.NativeRuntimeLoadAuditTest,org.openarchive.telegram.SpeechTranscriptionIntegrationTest#tinyRecognizesSyntheticRussian,org.openarchive.telegram.SpeechTranscriptionIntegrationTest#baseRecognizesSyntheticRussian,org.openarchive.telegram.SpeechTranscriptionIntegrationTest#baseRecognizesSyntheticEnglish,org.openarchive.telegram.PersonalImagesSafetyTest,org.openarchive.telegram.PersonalizationAndMediaAuditTest' || rc=$?
adb logcat -d -s SpeechBenchmark:I NativeUiQA:I '*:S' | tee app/build/ui-audit/native-benchmarks.txt
adb logcat -d -t 5000 > app/build/ui-audit/logcat.txt || true
(( rc == 0 )) || exit "$rc"
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
expected={
    ('org.openarchive.telegram.SpeechCodecDiagnosticTest','actualCodecGeometryAndSignal'),
    ('org.openarchive.telegram.SpeechCodecDiagnosticTest','whisperBaseCodecMatrix'),
    ('org.openarchive.telegram.SpeechCodecDiagnosticTest','whisperTinyCodecMatrix'),
    ('org.openarchive.telegram.SpeechCodecDiagnosticTest','gigaAmCodecMatrix'),
    ('org.openarchive.telegram.GigaAmSpeechIntegrationTest','gigaAmRecognizesSameRussianFixture'),
    ('org.openarchive.telegram.NativeRuntimeLoadAuditTest','actualLiteRtNativeLogCallAndSamplerAbi'),
    ('org.openarchive.telegram.SpeechTranscriptionIntegrationTest','tinyRecognizesSyntheticRussian'),
    ('org.openarchive.telegram.SpeechTranscriptionIntegrationTest','baseRecognizesSyntheticRussian'),
    ('org.openarchive.telegram.SpeechTranscriptionIntegrationTest','baseRecognizesSyntheticEnglish'),
    ('org.openarchive.telegram.PersonalImagesSafetyTest','extremeAspectRatioAndDeletedCacheNeverReturnStaleImage'),
    ('org.openarchive.telegram.PersonalImagesSafetyTest','invalidNamesCorruptSourcesAndConcurrentCollisionLeaveNoOverwrites'),
    ('org.openarchive.telegram.PersonalizationAndMediaAuditTest','widePhotoAndVideoKeepProportionsAndGalleryStaysCompact'),
    ('org.openarchive.telegram.PersonalizationAndMediaAuditTest','cancelledPickerCannotLeakTargetAndAssetsAreStoredUnderOriginalArchive'),
}
passed=set()
for path in Path('app/build/outputs/androidTest-results').rglob('TEST-*.xml'):
    for case in ET.parse(path).getroot().iter('testcase'):
        key=(case.get('classname'),case.get('name'))
        if key in expected and not any(case.find(tag) is not None for tag in ('failure','error','skipped')):
            passed.add(key)
assert passed==expected, 'Missing real native test evidence: '+str(expected-passed)
print('All thirteen native, codec, speech and image safety test methods passed')
PY

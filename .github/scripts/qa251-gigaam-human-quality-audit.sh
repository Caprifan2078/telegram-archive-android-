#!/usr/bin/env bash
set -euo pipefail

mkdir -p app/build/qa251-speech-audit
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c

rc=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest \
  -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaLocalSpeech=true \
  '-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.SovaHumanSpeechBenchmarkTest#gigaAmHumanRussianQualityGate,org.openarchive.telegram.LongSpeechBoundaryBenchmarkTest#compareFixedAndAdaptiveGigaAm' || rc=$?

adb logcat -d -s SovaSpeechQA:I LongSpeechQA:I '*:S' | tee app/build/qa251-speech-audit/metrics.txt
(( rc == 0 )) || exit "$rc"

python3 .github/scripts/verify_speech_evidence.py app/build/qa251-speech-audit/metrics.txt

python3 - <<'PY'
from pathlib import Path
import re
import xml.etree.ElementTree as ET

expected = {
    ("org.openarchive.telegram.SovaHumanSpeechBenchmarkTest", "gigaAmHumanRussianQualityGate"),
    ("org.openarchive.telegram.LongSpeechBoundaryBenchmarkTest", "compareFixedAndAdaptiveGigaAm"),
}
found = {}
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        key = (case.get("classname"), case.get("name"))
        if key in expected:
            assert key not in found, "Duplicate instrumentation result: " + str(key)
            assert not any(case.find(tag) is not None for tag in ("failure", "error", "skipped")), "Failed test: " + str(key)
            found[key] = path
assert set(found) == expected, "Missing passing native test results: " + str(expected - set(found))

log = Path("app/build/qa251-speech-audit/metrics.txt").read_text(encoding="utf-8")
sample_ids = sorted(map(int, re.findall(r"model=gigaam sample=(\d+) failed=", log)))
assert sample_ids == list(range(12)), "Expected all 12 unique GigaAM human-speech clips"
assert len(re.findall(r"model=gigaam sample=\d+ failed=true", log)) == 0, "A GigaAM inference failed"

summary = re.search(
    r"summary model=gigaam attempted=12 completed=(\d+) failed=(\d+) quality_pass=(\d+) "
    r"micro_wer=([0-9.]+) [(][0-9]+/[0-9]+[)] micro_cer=([0-9.]+) [(][0-9]+/[0-9]+[)] rtf=([0-9.]+)",
    log,
)
assert summary, "Missing GigaAM aggregate metrics"
completed, failures, per_clip_pass, wer, cer, rtf = summary.groups()
completed, failures, per_clip_pass = int(completed), int(failures), int(per_clip_pass)
wer, cer, rtf = float(wer), float(cer), float(rtf)
assert completed == 12 and failures == 0, "GigaAM must complete all 12 clips"
assert per_clip_pass >= 10, "Fewer than 10/12 clips met per-clip WER/CER limits"
assert wer <= 0.20, "Aggregate WER exceeded 20%: " + str(wer)
assert cer <= 0.08, "Aggregate CER exceeded 8%: " + str(cer)
assert rtf <= 2.0, "GigaAM exceeded 2x real time: " + str(rtf)

for mode in ("fixed", "adaptive"):
    ids = sorted(map(int, re.findall(r"mode=" + mode + r" sample=(\d+) failed=", log)))
    assert ids == [0, 1, 2], "Incomplete long-speech A/B attempts for " + mode
    assert len(re.findall(r"summary mode=" + mode + r" attempted=3 failed=0 ", log)) == 1, "Missing successful summary for " + mode

assert "changed_fixtures=3" in log, "Long-speech benchmark did not exercise all three adaptive boundaries"
print("QA251 PASS: pinned 12-clip GigaAM human Russian pilot gate; 6 paired long-speech A/B attempts completed.")
print("This is a small reproducible pilot, not a universal Russian ASR accuracy certificate or ARM64 hardware certification.")
PY

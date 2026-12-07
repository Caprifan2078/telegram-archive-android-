#!/usr/bin/env bash
set -euo pipefail
model="$1"
case "$model" in
  gigaam) method=gigaAmV3RecoveredRussian ;;
  gigaam_v4) method=gigaAmV4RecoveredRussian ;;
  *) exit 2 ;;
esac
out=app/build/qa272-recovery-audit
mkdir -p "$out"
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c
selector="org.openarchive.telegram.SovaHumanSpeechBenchmarkTest#$method"
if [[ "$model" == gigaam ]]; then selector+=",org.openarchive.telegram.InlineNativeSpeechE2eTest"; fi
rc=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest \
  -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaLocalSpeech=true \
  "-Pandroid.testInstrumentationRunnerArguments.class=$selector" || rc=$?
adb logcat -d -s SovaSpeechQA:I QA278InlineNative:I '*:S' | tee "$out/metrics.txt"
sha256sum app/src/androidTest/assets/qa-human-speech/manifest.json >> "$out/metrics.txt"
(( rc == 0 )) || exit "$rc"
python3 - "$model" "$method" "$out/metrics.txt" <<'PY'
import re, sys
from pathlib import Path
from fractions import Fraction
import xml.etree.ElementTree as ET

model, method, file = sys.argv[1:]
log = Path(file).read_text(encoding="utf-8")
found = []
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        if case.get("classname") == "org.openarchive.telegram.SovaHumanSpeechBenchmarkTest" and case.get("name") == method:
            assert not any(case.find(tag) is not None for tag in ("failure", "error", "skipped"))
            found.append(case)
assert len(found) == 1, "Missing or duplicate instrumentation result"
inline=[]
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        if case.get("classname") == "org.openarchive.telegram.InlineNativeSpeechE2eTest":
            assert case.get("name") == "actualRussianSpeechIsSavedAndReopenedWithoutSource"
            assert not any(case.find(tag) is not None for tag in ("failure","error","skipped"))
            inline.append(case)
assert len(inline)==(1 if model=="gigaam" else 0)
assert log.count("PASS native inline, persisted text, source-free reopen;")==(1 if model=="gigaam" else 0)
score = r"wer=(\d+\.\d{4}) \((\d+)/(\d+)\) cer=(\d+\.\d{4}) \((\d+)/(\d+)\)"
def counts(parts):
    w, we, wn, c, ce, cn = parts
    v = tuple(map(int, (we, wn, ce, cn)))
    for rate, e, n in ((w,v[0],v[1]),(c,v[2],v[3])):
        assert n > 0 and abs(Fraction(rate)-Fraction(e,n)) <= Fraction(1,20000)
    return v
rows = {}
for m in re.finditer(r"model="+re.escape(model)+r" sample=(\d+) failed=(true|false) "+score+r"\s*$",log,re.M):
    idx, failed, *fields = m.groups()
    assert int(idx) not in rows
    rows[int(idx)] = (failed, counts(fields))
assert sorted(rows) == list(range(12))
failed = sum(f == "true" for f,_ in rows.values())
passed = sum(f == "false" and Fraction(v[0],v[1]) <= Fraction(35,100) and Fraction(v[2],v[3]) <= Fraction(25,100) for f,v in rows.values())
totals = tuple(sum(v[i] for _,v in rows.values()) for i in range(4))
summary = re.findall(r"summary model="+re.escape(model)+r" attempted=12 completed=(\d+) failed=(\d+) quality_pass=(\d+) micro_"+score.replace(" cer=", " micro_cer=")+r" rtf=(\d+\.\d{4})\s*$",log,re.M)
assert len(summary) == 1
completed, failures, passes = map(int,summary[0][:3])
assert (completed,failures,passes) == (12-failed,failed,passed)
assert completed == 12 and failures == 0, "Restored model must decode every clip"
recovered = re.findall(r"model="+re.escape(model)+r" recovered=(stage|old) verified=true\s*$",log,re.M)
assert recovered == ["stage","old"], recovered
assert counts(summary[0][3:9]) == totals
assert Fraction(summary[0][9]) > 0
memory = re.findall(r"model="+re.escape(model)+r" pid=\d+ peak_pss_mib=(\d+\.\d+) peak_native_mib=(\d+\.\d+) min_system_available_mib=(-?\d+\.\d+)",log)
assert len(memory) == 1 and float(memory[0][0]) > 0 and float(memory[0][2]) >= 0
sizes = re.findall(r"model="+re.escape(model)+r" installed_bytes=(\d+)",log)
assert len(sizes) == 1 and int(sizes[0]) > 0
print("PASS: both interrupted-install states restored and verified; 12/12 native decodes completed.")
PY

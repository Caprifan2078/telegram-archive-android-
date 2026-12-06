#!/usr/bin/env bash
set -euo pipefail
model="$1"
case "$model" in
  gigaam) method=compareFixedAndAdaptiveGigaAm ;;
  gigaam_v4) method=compareFixedAndAdaptiveGigaAmV4 ;;
  *) exit 2 ;;
esac
out=app/build/qa256-speech-audit
mkdir -p "$out"
adb shell svc power stayon true
adb shell wm dismiss-keyguard || true
adb logcat -c
rc=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest \
  -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaLocalSpeech=true \
  "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.LongSpeechBoundaryBenchmarkTest#$method" || rc=$?
adb logcat -d -s LongSpeechQA:I '*:S' | tee "$out/metrics.txt"
sha256sum app/src/androidTest/assets/qa-human-long/manifest.json >> "$out/metrics.txt"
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
        if case.get("classname") == "org.openarchive.telegram.LongSpeechBoundaryBenchmarkTest" and case.get("name") == method:
            assert not any(case.find(tag) is not None for tag in ("failure","error","skipped"))
            found.append(case)
assert len(found) == 1
score = r"wer=(\d+\.\d{4}) \((\d+)/(\d+)\) cer=(\d+\.\d{4}) \((\d+)/(\d+)\)"
def counts(parts):
    w,we,wn,c,ce,cn = parts
    v = tuple(map(int,(we,wn,ce,cn)))
    for rate,e,n in ((w,v[0],v[1]),(c,v[2],v[3])):
        assert n > 0 and abs(Fraction(rate)-Fraction(e,n)) <= Fraction(1,20000)
    return v
modes = {}
for mode in ("fixed","adaptive"):
    rows = {}
    for m in re.finditer(r"mode="+mode+r" sample=(\d+) failed=(true|false) "+score+r"\s*$",log,re.M):
        idx,failed,*fields = m.groups()
        assert int(idx) not in rows and failed == "false"
        rows[int(idx)] = counts(fields)
    assert sorted(rows) == [0,1,2]
    totals = tuple(sum(v[i] for v in rows.values()) for i in range(4))
    summaries = re.findall(r"summary mode="+mode+r" attempted=3 failed=0 micro_"+score.replace(" cer=", " micro_cer=")+r" rtf=(\d+\.\d{4}) changed_fixtures=(\d+)\s*$",log,re.M)
    assert len(summaries) == 1
    assert counts(summaries[0][:6]) == totals
    assert Fraction(summaries[0][6]) > 0 and int(summaries[0][7]) == 3
    modes[mode] = rows
for i in range(3):
    assert modes["fixed"][i][1::2] == modes["adaptive"][i][1::2]
memory = re.findall(r"model="+re.escape(model)+r" pid=\d+ peak_pss_mib=(\d+\.\d+) peak_native_mib=(\d+\.\d+) min_system_available_mib=(-?\d+\.\d+)",log)
assert len(memory) == 1 and float(memory[0][0]) > 0 and float(memory[0][2]) >= 0
print("Six long-audio attempts reconciled; diagnostic only, not a promotion gate.")
PY

#!/usr/bin/env bash
set -euo pipefail
out=app/build/qa283-pdf-performance
mkdir -p "$out"
adb logcat -c
rc=0
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true \
  "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.ConversationPdfExporterTest,org.openarchive.telegram.MediaVisionInputTest,org.openarchive.telegram.PdfPreviewPerformanceTest" || rc=$?
adb logcat -d -s QA283PdfPerf:I '*:S' | tee "$out/metrics.txt"
(( rc == 0 )) || exit "$rc"
python3 - <<'PY'
from pathlib import Path
import statistics
import re
import xml.etree.ElementTree as ET
seen=set()
for path in Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        assert not any(case.find(tag) is not None for tag in ("failure","error","skipped")), case.attrib
        seen.add((case.get("classname"),case.get("name")))
for method in ("pairedPhotoPreviewLatency","pairedCompletePdfLatency"):
    assert ("org.openarchive.telegram.PdfPreviewPerformanceTest",method) in seen, method
for method in ("exportsLongConversationIntoReadablePages","exportsAllPhotoAttachmentsAndMissingMediaWithoutChangingSources","videoAndRoundPreviewsActuallyEnterPdf","emptyConversationStillCreatesPdf","exportsOverOneThousandPagesAndReopens"):
    assert ("org.openarchive.telegram.ConversationPdfExporterTest",method) in seen, method
log=Path("app/build/qa283-pdf-performance/metrics.txt").read_text()
assert len(re.findall(r"photos=8 repetitions=5 old_median_ms=",log))==1
groups={"legacy":[],"direct":[]}
for mode,attempt,pages,previews,layout,preview,write,total,size in re.findall(r"pdf mode=(legacy|direct) attempt=(\d+) pages=(\d+) previews=(\d+) layout_ms=([\d.]+) preview_ms=([\d.]+) write_ms=([\d.]+) total_ms=([\d.]+) bytes=(\d+)",log):
    assert int(previews)==30 and int(pages)>0 and int(size)>100
    groups[mode].append((int(attempt),float(layout),float(preview),float(write),float(total),int(size)))
for mode,rows in groups.items():
    assert sorted(row[0] for row in rows)==[0,1,2]
    print(mode,dict(zip(("layout_ms","preview_ms","write_ms","total_ms","bytes"),(statistics.median(r[i] for r in rows) for i in range(1,6)))))
print("PASS: measured paired PDF exports and checked actual rendered output")
PY

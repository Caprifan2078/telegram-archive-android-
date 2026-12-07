#!/usr/bin/env bash
set -euo pipefail
out=app/build/qa319-pdf-performance
mkdir -p "$out"
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true
bash .github/scripts/emulator-preflight.sh "$out"
adb logcat -c
rc=0
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true \
  "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.ConversationPdfExporterTest,org.openarchive.telegram.MediaVisionInputTest,org.openarchive.telegram.PdfPreviewPerformanceTest,org.openarchive.telegram.PdfRoundReusePerformanceTest,org.openarchive.telegram.PdfExportCancellationUiTest,org.openarchive.telegram.PdfExportSourceGuardTest" || rc=$?
adb logcat -d -s QA283PdfPerf:I QA284PdfPerf:I '*:S' | tee "$out/metrics.txt"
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
for method in ("exportsLongConversationIntoReadablePages","exportsAllPhotoAttachmentsAndMissingMediaWithoutChangingSources","videoAndRoundPreviewsActuallyEnterPdf","emptyConversationStillCreatesPdf","exportsOverOneThousandPagesAndReopens","cancelledPreparationDoesNotSerializePdfOrChangeMessages"):
    assert ("org.openarchive.telegram.ConversationPdfExporterTest",method) in seen, method
assert ("org.openarchive.telegram.PdfExportCancellationUiTest","actualCancelButtonPreservesExistingDestinationAndSource") in seen
assert sum(cls=="org.openarchive.telegram.MediaVisionInputTest" for cls,_ in seen)==2
for method in ("recreatedActivityCannotStartSecondExportWhileFirstIsQueued","missingSourceDoesNotRecreateDeletedArchiveOrOverwriteDestination","completedExportReplacesLongDestinationAndRenders"):
    assert ("org.openarchive.telegram.PdfExportCancellationUiTest",method) in seen, method
for method in ("concurrentMessageAppendRefusesMixedExport","attachmentOnlyAppendAlsoRefusesMixedExport"):
    assert ("org.openarchive.telegram.PdfExportSourceGuardTest",method) in seen, method
assert len(seen)==19, len(seen)
log=Path("app/build/qa319-pdf-performance/metrics.txt").read_text()
assert len(re.findall(r"photos=8 repetitions=5 old_median_ms=",log))==1
groups={"legacy":[],"direct":[]}
for mode,attempt,pages,previews,layout,preview,write,total,size in re.findall(r"pdf mode=(legacy|direct) attempt=(\d+) pages=(\d+) previews=(\d+) layout_ms=([\d.]+) preview_ms=([\d.]+) write_ms=([\d.]+) total_ms=([\d.]+) bytes=(\d+)",log):
    assert int(previews)==30 and int(pages)>0 and int(size)>100
    groups[mode].append((int(attempt),float(layout),float(preview),float(write),float(total),int(size)))
for mode,rows in groups.items():
    assert sorted(row[0] for row in rows)==[0,1,2]
    print(mode,dict(zip(("layout_ms","preview_ms","write_ms","total_ms","bytes"),(statistics.median(r[i] for r in rows) for i in range(1,6)))))
for method in ("centralFrameMatchesExistingContactSheet","compareRepeatedPaths","compareUniquePaths"):
    assert ("org.openarchive.telegram.PdfRoundReusePerformanceTest",method) in seen, method
pattern=r"fixture=(unique|repeated) mode=(legacy|direct|optimized) attempt=(\d+) pages=(\d+) previews=(\d+) hits=(\d+) reads=(\d+) layout_ms=([\d.]+) preview_ms=([\d.]+) write_ms=([\d.]+) total_ms=([\d.]+) bytes=(\d+)"
new={}
for fixture,mode,attempt,pages,previews,hits,reads,layout,preview,write,total,size in re.findall(pattern,log):
    expected=27 if fixture=="repeated" and mode=="optimized" else 0
    assert int(hits)==expected and int(reads)==30-expected and int(previews)==30
    assert int(pages)>0 and int(size)>100
    new.setdefault((fixture,mode),[]).append((int(attempt),float(layout),float(preview),float(write),float(total),int(size)))
for fixture in ("unique","repeated"):
    for mode in ("legacy","direct","optimized"):
        rows=new[(fixture,mode)]
        assert sorted(row[0] for row in rows)==[0,1,2]
        print("QA284",fixture,mode,dict(zip(("layout_ms","preview_ms","write_ms","total_ms","bytes"),(statistics.median(r[i] for r in rows) for i in range(1,6)))))
print("PASS: measured all 18 comparative PDF exports, cache counters, central frame and existing render regressions")
PY

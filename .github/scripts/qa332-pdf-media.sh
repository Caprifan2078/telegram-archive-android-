#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/qa332-pdf
rc=0
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.PdfLargeMediaBudgetTest,org.openarchive.telegram.PdfStickerRoundPixelsTest,org.openarchive.telegram.TgsRenderingIntegrationTest,org.openarchive.telegram.TgsPreviewSourceRegressionTest" || rc=$?
adb pull /sdcard/Download/qa-pdf-stickers-round.pdf app/build/qa332-pdf/ || true
((rc==0)) || exit "$rc"
test -s app/build/qa332-pdf/qa-pdf-stickers-round.pdf
cp -a app/build/outputs/androidTest-results app/build/qa332-pdf/media-test-results
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
seen=set()
for path in Path("app/build/qa332-pdf/media-test-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        assert not any(case.find(tag) is not None for tag in ("failure","error","skipped")), case.attrib
        seen.add((case.get("classname"),case.get("name")))
for cls,method in (
    ("PdfLargeMediaBudgetTest","fairBudgetRetainsLatePhotoAndLegacyAttachment"),
    ("PdfStickerRoundPixelsTest","actualStickerAndRoundPixelsInPdf"),
    ("TgsRenderingIntegrationTest","rejectsDeepJsonBeforeAndroidParser"),
    ("TgsRenderingIntegrationTest","rejectsLenientJsonSyntaxBeforeAndroidParser"),
    ("TgsRenderingIntegrationTest","compressedStickerRendersVisiblePixelsOffline"),
):
    assert ("org.openarchive.telegram."+cls,method) in seen, (cls,method)
print("PASS: verified all",len(seen),"unique PDF and TGS media cases; no skipped/error/failure")
PY
bash .github/scripts/qa319-pdf-audit.sh

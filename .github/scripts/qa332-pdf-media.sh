#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/qa332-pdf
rc=0
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true "-Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.PdfStickerRoundPixelsTest,org.openarchive.telegram.TgsRenderingIntegrationTest,org.openarchive.telegram.TgsPreviewSourceRegressionTest" || rc=$?
adb pull /sdcard/Download/qa-pdf-stickers-round.pdf app/build/qa332-pdf/ || true
((rc==0)) || exit "$rc"
test -s app/build/qa332-pdf/qa-pdf-stickers-round.pdf
cp -a app/build/outputs/androidTest-results app/build/qa332-pdf/media-test-results
bash .github/scripts/qa319-pdf-audit.sh

#!/usr/bin/env bash
set -euo pipefail
version=${1:?QA version required}
apk=app/build/outputs/apk/protectedArchiveQa/app-protectedArchiveQa.apk
published=handoff/Telegram-Archive-Viewer-full-audit-QA.apk
bash .github/scripts/combined-exact-apk-smoke.sh "$version"
mkdir -p handoff/combined-test-results
cp -a app/build/outputs/androidTest-results/. handoff/combined-test-results/
QA_VERIFIED_HANDOFF=true QA_VERSION_CODE="$version" EXTENDED_QUALITY=true DEEP_ALL_MODELS=true ADVANCED_QUALITY=true bash .github/scripts/real-model-smoke.sh gemmae2baltprobe
cmp "$published" "$apk"
mkdir -p handoff/gemma-test-results
cp -a app/build/outputs/androidTest-results/. handoff/gemma-test-results/
cp app/build/ui-audit/real-model-logcat.txt handoff/gemma-test-logcat.txt
(cd handoff && sha256sum -c SHA256SUMS.txt)
# Leave the exact, verified APK installed and verify launch after native test.
adb install -r "$published"
adb shell am start -W -n org.openarchive.telegram.qa.polish20261127/org.openarchive.telegram.MainActivity | tee handoff/final-launch.txt
grep -q 'Status: ok' handoff/final-launch.txt
adb shell pidof org.openarchive.telegram.qa.polish20261127
adb exec-out screencap -p > handoff/final-launch.png

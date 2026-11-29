#!/usr/bin/env bash
set -euo pipefail
version=${1:?QA version required}
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true -PqaLocalModel=true -PqaVerifiedHandoff=true "-PqaVersionCode=$version" -Pandroid.testInstrumentationRunnerArguments.class=org.openarchive.telegram.FullChatModelScanIntegrationTest,org.openarchive.telegram.ConversationPdfExporterTest,org.openarchive.telegram.MediaVisionInputTest,org.openarchive.telegram.AnalystBackgroundSearchUiTest
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
names = {f"org.openarchive.telegram.{n}" for n in ("FullChatModelScanIntegrationTest", "ConversationPdfExporterTest", "MediaVisionInputTest", "AnalystBackgroundSearchUiTest")}
seen=set()
for path in pathlib.Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        name=case.get("classname")
        if name in names:
            assert all(case.find(t) is None for t in ("failure","error","skipped")), name
            seen.add(name)
assert seen == names, f"Missing exact APK smoke tests: {names-seen}"
PY
cmp handoff/Telegram-Archive-Viewer-full-audit-QA.apk app/build/outputs/apk/protectedArchiveQa/app-protectedArchiveQa.apk
adb install -r handoff/Telegram-Archive-Viewer-full-audit-QA.apk
adb shell am start -W -n org.openarchive.telegram.qa.polish20261127/org.openarchive.telegram.MainActivity | tee handoff/launch.txt
grep -q 'Status: ok' handoff/launch.txt
adb shell pidof org.openarchive.telegram.qa.polish20261127
adb exec-out screencap -p > handoff/launch.png

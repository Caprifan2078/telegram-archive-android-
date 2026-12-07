#!/usr/bin/env bash
# Measure cold process startup on a disposable CI emulator, never on a phone.
set -euo pipefail
out="${1:?output directory required}"
mkdir -p "$out"
[[ "${GITHUB_ACTIONS:-}" == true ]] || { echo 'CI only' >&2; exit 20; }
[[ "$(adb get-serialno)" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 21
mapfile -t apks < <(find app/build/outputs/apk/protectedArchiveQa -type f -name '*.apk')
[[ "${#apks[@]}" == 1 ]]
"$ANDROID_HOME/build-tools/35.0.0/aapt" dump badging "${apks[0]}" > "$out/badging.txt"
package="$(sed -n "s/^package: name='\([^']*\)'.*/\1/p" "$out/badging.txt")"
activity="$(sed -n "s/^launchable-activity: name='\([^']*\)'.*/\1/p" "$out/badging.txt")"
[[ "$package" == org.openarchive.telegram.qa.premium20261126 && "$activity" == org.openarchive.telegram.MainActivity ]]
# Never replace or clear an existing installation, even on an emulator.
existing="$(adb shell pm path "$package" 2>/dev/null || true)"
[[ -z "$existing" ]] || { echo 'Benchmark refuses existing installation' >&2; exit 22; }
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true
bash .github/scripts/emulator-preflight.sh "$out"
installed=0
cleanup(){
  if [[ "$installed" == 1 ]]; then adb uninstall "$package" >/dev/null || true; fi
}
trap cleanup EXIT
adb install "${apks[0]}"
installed=1
for n in 1 2 3 4 5; do
  adb shell am force-stop "$package"
  [[ -z "$(adb shell pidof "$package" 2>/dev/null || true)" ]]
  adb shell am start -W -n "$package/$activity" | tr -d '\r' | tee "$out/launch-$n.txt"
  adb shell pidof "$package" | tr -d '\r' | grep -Eq '^[0-9]+$'
done
adb shell uiautomator dump /sdcard/qa-viewer-startup.xml
adb exec-out cat /sdcard/qa-viewer-startup.xml > "$out/home.xml"
adb shell rm /sdcard/qa-viewer-startup.xml
adb exec-out screencap -p > "$out/home.png"
adb shell dumpsys meminfo "$package" > "$out/memory.txt"
adb shell dumpsys gfxinfo "$package" > "$out/gfxinfo.txt"
python3 - "$out" <<'PY'
import json, re, statistics, sys, xml.etree.ElementTree as ET
from pathlib import Path
out=Path(sys.argv[1]); samples=[]
for i in range(1,6):
    log=(out/f'launch-{i}.txt').read_text()
    assert re.search(r'^Status: ok\s*$',log,re.M), log
    assert re.search(r'^LaunchState: COLD\s*$',log,re.M), log
    fields={k:int(v) for k,v in re.findall(r'^(TotalTime|WaitTime): (\d+)\s*$',log,re.M)}
    assert set(fields)=={'TotalTime','WaitTime'} and min(fields.values())>0, log
    samples.append(fields)
root=ET.parse(out/'home.xml').getroot()
assert any(n.get('text')=='Мои переписки' for n in root.iter('node')), 'Actual home title not found'
assert (out/'home.png').read_bytes().startswith(b'\x89PNG\r\n\x1a\n')
report={'condition':'fresh install first cold process + 4 cold process relaunches; OS caches not cleared',
        'samples_ms':samples,'first_install_total_ms':samples[0]['TotalTime'],
        'relaunch_median_total_ms':statistics.median(v['TotalTime'] for v in samples[1:]),
        'max_total_ms':max(v['TotalTime'] for v in samples)}
(out/'startup.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print('VIEWER_STARTUP '+json.dumps(report,ensure_ascii=False))
PY
# Fail if uninstall fails: the later audit must get its own fresh installation.
adb uninstall "$package"
installed=0

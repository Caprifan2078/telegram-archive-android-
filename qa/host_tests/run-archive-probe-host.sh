#!/usr/bin/env bash
# Reproduce the host checks on the exact production classes, no Android or dependencies.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
base="app/src/main/java/org/openarchive/telegram"
# Fetch the old blob from the repository's existing history, never from the network.
git show 09a508deac045e0283ca40eedb83cf9c5a362f04:"$base/TemporaryArchiveCopy.java" | sed 's/TemporaryArchiveCopy/OldTemporaryArchiveCopy/g' > "$tmp/OldTemporaryArchiveCopy.java"
javac --release 17 -encoding UTF-8 -d "$tmp/classes" "$base/ArchiveMagicProbe.java" "$base/TemporaryArchiveCopy.java" "$tmp/OldTemporaryArchiveCopy.java" qa/host_tests/ProbeHostCheck.java
java -cp "$tmp/classes" org.openarchive.telegram.ProbeHostCheck

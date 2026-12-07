#!/usr/bin/env bash
# android-emulator-runner executes each input line as a separate /bin/sh command.
# Keep the entire conditional and audit in this one Bash entrypoint.
set -euo pipefail
case "${AUDIT_SHARD:-}" in
  0) bash .github/scripts/viewer-cold-start.sh app/build/ui-audit/startup ;;
  1|2|3) ;;
  *) echo "Invalid integrated audit shard" >&2; exit 2 ;;
esac
exec bash .github/scripts/integrated-viewer-audit.sh integrated_release

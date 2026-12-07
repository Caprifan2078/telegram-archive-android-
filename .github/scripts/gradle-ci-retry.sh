#!/usr/bin/env bash
# Retry only Maven Central dependency-resolution HTTP 429; never retry failing tests.
set -euo pipefail
log=$(mktemp)
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
  set +e
  gradle "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  set -e
  if [[ "$status" == 0 ]]; then exit 0; fi
  if [[ "$attempt" == 3 ]] ||
      ! python3 "$(dirname "${BASH_SOURCE[0]}")/gradle-maven-429.py" "$log"; then
    exit "$status"
  fi
  delay=$((attempt * 60))
  echo "Maven Central dependency resolution was rate-limited (HTTP 429); retrying after ${delay} seconds."
  sleep "$delay"
done

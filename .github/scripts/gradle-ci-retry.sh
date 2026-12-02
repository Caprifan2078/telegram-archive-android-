#!/usr/bin/env bash
# Retry once only for a dependency-resolution HTTP 429, never a test failure.
set -euo pipefail
log=$(mktemp)
trap 'rm -f "$log"' EXIT
for attempt in 1 2; do
  set +e
  gradle "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  set -e
  if [[ "$status" == 0 ]]; then exit 0; fi
  if [[ "$attempt" == 2 ]] ||
      ! grep -Fq 'Could not resolve all artifacts for configuration' "$log" ||
      ! grep -Eq "Could not GET 'https://repo\.maven\.apache\.org/.*Received status code 429" "$log" ||
      grep -Eq 'tests completed, [1-9][0-9]* failed|> Task .* FAILED' "$log"; then
    exit "$status"
  fi
  echo 'Maven Central dependency resolution was rate-limited (HTTP 429); retrying once after 45 seconds.'
  sleep 45
done

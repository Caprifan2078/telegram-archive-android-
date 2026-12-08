#!/usr/bin/env python3
"""Fail closed: only retry pre-test Gradle dependency resolution Maven 429s."""
import re
import sys
from pathlib import Path

ANSI = re.compile(r"\x1b\[[0-?]*[ -/]*[@-~]")
RESOLUTION = re.compile(r"Could not resolve all (?:files|artifacts|dependencies) for configuration")
RATE_LIMIT = re.compile(r"Could not GET 'https://repo\.maven\.apache\.org/[^'\n]+'.*Received status code 429\b")
# A connectedAndroidTest task can fail resolving UTP before any instrumentation runs.
# Require the exact dependency failure below; do not treat its task name as test evidence.
TEST_STARTED = re.compile(r"Starting \d+ tests? on|Finished \d+ tests? on|tests? completed[.,]|Tests \d+/\d+ completed|> Task \S*UnitTest\s+FAILED|AssertionError|FAILURES!!!", re.I)
TEST_FAILURE = re.compile(r"There (?:was|were) (?:failing tests|\d+ failures?)|Tests on .* failed|Instrumentation (?:failed|run failed)|No tests found|Process crashed|INSTRUMENTATION_FAILED", re.I)
OTHER_STATUS = re.compile(r"Received status code (?!429\b)\d{3}\b")
COMPILER_ERROR = re.compile(r"(?m)^\s*(?:e:|error:)|\.java:\d+: error:")

def may_retry(raw):
    log = ANSI.sub("", raw)
    # A test invocation that has begun (including passing tests) is never replayed.
    if TEST_STARTED.search(log) or TEST_FAILURE.search(log) or OTHER_STATUS.search(log) or COMPILER_ERROR.search(log):
        return False
    # A multi-failure Gradle report must consist entirely of the same network failure.
    sections = re.findall(r"(?ms)^\* What went wrong:\s*\n(.*?)(?=^\* Try:|^\* What went wrong:|\Z)", log)
    return bool(sections) and all(RESOLUTION.search(s) and RATE_LIMIT.search(s) for s in sections)

if __name__ == "__main__":
    sys.exit(0 if may_retry(Path(sys.argv[1]).read_text(errors="replace")) else 1)

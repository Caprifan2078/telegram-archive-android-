#!/usr/bin/env python3
"""Exercise the exact dependency failure before Android instrumentation starts."""
import importlib.util
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPTS = Path(__file__).resolve().parents[2] / ".github/scripts"
spec = importlib.util.spec_from_file_location("rate_limit", SCRIPTS / "gradle-maven-429.py")
policy = importlib.util.module_from_spec(spec)
spec.loader.exec_module(policy)

# Representative excerpt from QA334 shard 1; task failure is NOT a failed test.
UTP_429 = """> Task :app:connectedProtectedArchiveQaAndroidTest FAILED
FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:connectedProtectedArchiveQaAndroidTest'.
> Could not resolve all files for configuration ':app:_internal-unified-test-platform-android-test-plugin-host-additional-test-output'.
   > Could not resolve com.google.auto.service:auto-service:1.1.1.
      > Could not get resource 'https://repo.maven.apache.org/maven2/com/google/auto/service/auto-service/1.1.1/auto-service-1.1.1.pom'.
         > Could not GET 'https://repo.maven.apache.org/maven2/com/google/auto/service/auto-service/1.1.1/auto-service-1.1.1.pom'. Received status code 429 from server: Too Many Requests

* Try:
> Run with --stacktrace option.
BUILD FAILED
"""

class ConnectedRetry(unittest.TestCase):
    def test_pre_instrumentation_dependency(self):
        self.assertTrue(policy.may_retry(UTP_429))
    def test_never_retry_actual_test_or_unrelated_error(self):
        for marker in (
            "Starting 68 tests on emulator-5554 - 15",
            "Finished 68 tests on emulator-5554 - 15",
            "emulator-5554 - 15 Tests 12/68 completed. (0 skipped) (0 failed)",
            "Tests on emulator-5554 - 15 failed: There was 1 failure(s).",
            "There were failing tests. See the report at:",
            "org.junit.Assert.fail: AssertionError",
            "No tests found",
            "INSTRUMENTATION_FAILED",
            "Instrumentation run failed",
            "Process crashed",
            "Thing.java:12: error: invalid",
        ):
            self.assertFalse(policy.may_retry(marker + "\n" + UTP_429), marker)
        self.assertFalse(policy.may_retry(UTP_429.replace("status code 429", "status code 503")))
        self.assertFalse(policy.may_retry(UTP_429.replace("repo.maven.apache.org", "example.org")))
        self.assertFalse(policy.may_retry(UTP_429 + "\n* What went wrong:\nCompilation failed\n* Try:\n"))
    def test_actual_wrapper(self):
        with tempfile.TemporaryDirectory() as td:
            p = Path(td)
            (p / "sleep").write_text("#!/bin/sh\nexit 0\n")
            (p / "gradle").write_text(
                '#!/bin/sh\nn=$(cat "$COUNTER" 2>/dev/null || echo 0)\n'
                'n=$((n+1))\necho "$n" > "$COUNTER"\n'
                'if [ "$MODE" = transient ] && [ "$n" -eq 2 ]; then exit 0; fi\n'
                'cat "$LOGFILE"\nexit 17\n')
            for name in ("gradle", "sleep"):
                (p / name).chmod(0o755)
            for mode, log, count, rc in (
                ("transient", UTP_429, 2, 0),
                ("persistent", UTP_429, 3, 17),
                ("assertion", "Starting 68 tests on emulator\n" + UTP_429, 1, 17),
                ("crash", "Instrumentation run failed\n" + UTP_429, 1, 17),
            ):
                (p / "counter").unlink(missing_ok=True)
                (p / "log").write_text(log)
                env = dict(os.environ, PATH=str(p) + ":" + os.environ["PATH"],
                           COUNTER=str(p / "counter"), LOGFILE=str(p / "log"), MODE=mode)
                result = subprocess.run(["bash", str(SCRIPTS / "gradle-ci-retry.sh"),
                                         "connectedProtectedArchiveQaAndroidTest"],
                                        env=env, capture_output=True, text=True)
                self.assertEqual((result.returncode, int((p / "counter").read_text())),
                                 (rc, count), result.stdout + result.stderr)

if __name__ == "__main__":
    unittest.main()

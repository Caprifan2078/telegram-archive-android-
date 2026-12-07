#!/usr/bin/env python3
"""Regression checks for exact CI shell entrypoint and rate-limit classifier."""
import importlib.util
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[2]
SCRIPTS=ROOT/".github/scripts"
spec=importlib.util.spec_from_file_location("rate_limit",SCRIPTS/"gradle-maven-429.py")
rate_limit=importlib.util.module_from_spec(spec)
spec.loader.exec_module(rate_limit)

def report(kind="files",code=429,host="repo.maven.apache.org"):
    return f"""FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:mergeProtectedArchiveQaNativeLibs'.
> Could not resolve all {kind} for configuration ':app:protectedArchiveQaRuntimeClasspath'.
   > Could not resolve org.jetbrains.kotlin:kotlin-stdlib:1.9.24.
      > Could not GET 'https://{host}/maven2/example.pom'. Received status code {code} from server: Too Many Requests

* Try:
> Run with --stacktrace option.
BUILD FAILED
"""

class RetryPolicy(unittest.TestCase):
    def test_exact_native_failure(self):
        for kind in ("files","artifacts","dependencies"):
            self.assertTrue(rate_limit.may_retry("> Task :app:mergeProtectedArchiveQaNativeLibs FAILED\n"+report(kind)))
    def test_only_maven_429(self):
        for code in (401,403,404,500,502,503):
            self.assertFalse(rate_limit.may_retry(report(code=code)))
        self.assertFalse(rate_limit.may_retry(report(host="example.org")))
        self.assertFalse(rate_limit.may_retry("HTTP 429"))
    def test_no_retry_after_test_or_other_failure(self):
        for line in ("Starting 15 tests on emulator-5554 - 15","Finished 15 tests on emulator-5554 - 15",
                     "15 tests completed, 1 failed","Tests 0/15 completed. (0 skipped) (0 failed)",
                     "> Task :app:testProtectedArchiveQaUnitTest FAILED","AssertionError","Thing.java:12: error: invalid"):
            self.assertFalse(rate_limit.may_retry(line+"\n"+report()),line)
        self.assertFalse(rate_limit.may_retry(report()+ "\n* What went wrong:\nCompilation failed\n* Try:\n"))
        self.assertFalse(rate_limit.may_retry(report()+report(code=503)))
        self.assertTrue(rate_limit.may_retry(report()+report()))
    def test_real_retry_wrapper_with_fake_gradle(self):
        with tempfile.TemporaryDirectory() as td:
            p=Path(td)
            (p/"sleep").write_text("#!/bin/sh\nexit 0\n")
            (p/"gradle").write_text("#!/bin/sh\nn=$(cat \"$COUNTER\" 2>/dev/null || echo 0)\nn=$((n+1))\necho \"$n\" > \"$COUNTER\"\nif [ \"$MODE\" = transient ] && [ \"$n\" -eq 2 ]; then exit 0; fi\ncat \"$LOGFILE\"\nexit 17\n")
            for name in ("gradle","sleep"):(p/name).chmod(0o755)
            for mode,log,count,rc in (("transient",report(),2,0),("persistent",report(),3,17),("tests","Starting 2 tests on emulator\n"+report(),1,17),("compile","* What went wrong:\nCompilation failed\n* Try:\n",1,17)):
                (p/"counter").unlink(missing_ok=True)
                (p/"log").write_text(log)
                env=dict(os.environ,PATH=str(p)+":"+os.environ["PATH"],COUNTER=str(p/"counter"),LOGFILE=str(p/"log"),MODE=mode)
                result=subprocess.run(["bash",str(SCRIPTS/"gradle-ci-retry.sh"),"--no-daemon"],env=env,capture_output=True,text=True)
                self.assertEqual((result.returncode,int((p/"counter").read_text())),(rc,count),result.stdout+result.stderr)

class Entrypoint(unittest.TestCase):
    def test_single_shell_entrypoint(self):
        with tempfile.TemporaryDirectory() as td:
            root=Path(td);d=root/".github/scripts";d.mkdir(parents=True)
            (d/"qa326-integrated-shard.sh").write_bytes((SCRIPTS/"qa326-integrated-shard.sh").read_bytes())
            for name,tag in (("viewer-cold-start.sh","startup"),("integrated-viewer-audit.sh","audit")):
                (d/name).write_text(f'#!/bin/bash\necho {tag} >> calls\nexit "${{MOCK_{tag.upper()}:-0}}"\n'.replace("\\$","$"))
            for shard,expected,rc in (("0",["startup","audit"],0),("1",["audit"],0),("2",["audit"],0),("3",["audit"],0),("4",[],2),("",[],2)):
                (root/"calls").unlink(missing_ok=True)
                result=subprocess.run(["sh","-c","bash .github/scripts/qa326-integrated-shard.sh"],cwd=root,env=dict(os.environ,AUDIT_SHARD=shard))
                calls=(root/"calls").read_text().splitlines() if (root/"calls").exists() else []
                self.assertEqual((result.returncode,calls),(rc,expected))
            (root/"calls").unlink(missing_ok=True)
            result=subprocess.run(["sh","-c","bash .github/scripts/qa326-integrated-shard.sh"],cwd=root,env=dict(os.environ,AUDIT_SHARD="0",MOCK_STARTUP="19"))
            self.assertEqual((result.returncode,(root/"calls").read_text().splitlines()),(19,["startup"]))
if __name__=="__main__":unittest.main()

#!/usr/bin/env python3
"""Independently verify per-clip ASR counts and reported aggregate metrics."""
import argparse
import re
from fractions import Fraction
from pathlib import Path
import unittest

SCORE = r"wer=(\d+\.\d{4}) \((\d+)/(\d+)\) cer=(\d+\.\d{4}) \((\d+)/(\d+)\)"
GROUPS = {"model=gigaam": 12, "mode=fixed": 3, "mode=adaptive": 3}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def counts(fields):
    w, we, wn, c, ce, cn = fields
    values = tuple(map(int, (we, wn, ce, cn)))
    for reported, errors, size in ((w, values[0], values[1]), (c, values[2], values[3])):
        require(size > 0, "Empty reference denominator")
        require(abs(Fraction(reported) - Fraction(errors, size)) <= Fraction(1, 20000), "Inconsistent rounded rate")
    return values


def verify(log):
    results = {}
    for group, n in GROUPS.items():
        sample_re = re.compile(re.escape(group) + r" sample=(\d+) failed=(true|false) " + SCORE + r"\s*$", re.M)
        samples = {}
        for match in sample_re.finditer(log):
            idx, failed, *fields = match.groups()
            idx = int(idx)
            require(idx not in samples, f"{group}: duplicate sample {idx}")
            samples[idx] = (failed, counts(fields))
        require(sorted(samples) == list(range(n)), f"{group}: missing or extra samples")
        require(all(f == "false" for f, _ in samples.values()), f"{group}: decoder failure")
        sums = tuple(sum(v[i] for _, v in samples.values()) for i in range(4))
        prefix = r"summary " + re.escape(group) + rf" attempted={n} "
        extras = r"completed=(\d+) failed=(\d+) quality_pass=(\d+) " if group.startswith("model=") else r"failed=(\d+) "
        suffix = r" rtf=(\d+\.\d{4})" + (r" changed_fixtures=(\d+)" if group.startswith("mode=") else "")
        summaries = re.findall(prefix + extras + "micro_" + SCORE.replace(" cer=", " micro_cer=") + suffix + r"\s*$", log, re.M)
        require(len(summaries) == 1, f"{group}: missing or duplicate summary")
        s = summaries[0]
        if group.startswith("model="):
            completed, failed, passed = map(int, s[:3]); fields = s[3:9]; rtf = Fraction(s[9])
            actual_pass = sum(Fraction(v[0], v[1]) <= Fraction(35,100) and Fraction(v[2], v[3]) <= Fraction(25,100) for _,v in samples.values())
            require(completed == n and failed == 0 and passed == actual_pass >= 10, "Incorrect pilot completion or per-clip pass count")
            require(Fraction(sums[0], sums[1]) <= Fraction(1,5) and Fraction(sums[2], sums[3]) <= Fraction(8,100) and rtf <= 2, "Pilot threshold exceeded")
        else:
            require(int(s[0]) == 0 and int(s[8]) == n, f"{group}: incorrect failure or boundary count")
            fields = s[1:7]; rtf = Fraction(s[7])
        require(rtf > 0, f"{group}: invalid RTF")
        require(counts(fields) == sums, f"{group}: aggregate disagrees with clip totals")
        results[group] = samples
    for i in range(3):
        fixed, adaptive = (results[g][i][1] for g in ("mode=fixed", "mode=adaptive"))
        require((fixed[1], fixed[3]) == (adaptive[1], adaptive[3]), f"A/B reference mismatch at sample {i}")
    return results


class EvidenceTests(unittest.TestCase):
    @staticmethod
    def fixture():
        lines = []
        for group, n in GROUPS.items():
            for i in range(n):
                lines.append(f"{group} sample={i} failed=false wer=0.1000 (1/10) cer=0.0200 (1/50)")
            extra = f"completed={n} failed=0 quality_pass={n}" if group.startswith("model=") else "failed=0"
            end = " changed_fixtures=3" if group.startswith("mode=") else ""
            lines.append(f"summary {group} attempted={n} {extra} micro_wer=0.1000 ({n}/{10*n}) micro_cer=0.0200 ({n}/{50*n}) rtf=0.5000{end}")
        return "\n".join(lines)

    def test_valid(self): self.assertEqual(len(verify(self.fixture())), 3)
    def test_duplicate_clip(self):
        log = self.fixture(); self.assertRaises(ValueError, verify, log + "\n" + log.splitlines()[0])
    def test_duplicate_summary(self):
        log = self.fixture(); self.assertRaises(ValueError, verify, log + "\n" + log.splitlines()[12])
    def test_missing_clip(self): self.assertRaises(ValueError, verify, "\n".join(self.fixture().splitlines()[1:]))
    def test_fake_aggregate(self): self.assertRaises(ValueError, verify, self.fixture().replace("0.1000 (12/120)", "0.0500 (6/120)"))
    def test_wrong_rounded_rate(self): self.assertRaises(ValueError, verify, self.fixture().replace("0.1000 (1/10)", "0.0000 (1/10)", 1))
    def test_wrong_pass_count(self): self.assertRaises(ValueError, verify, self.fixture().replace("quality_pass=12", "quality_pass=11"))
    def test_failure(self): self.assertRaises(ValueError, verify, self.fixture().replace("failed=false", "failed=true", 1))
    def test_missing_boundary(self): self.assertRaises(ValueError, verify, self.fixture().replace("changed_fixtures=3", "changed_fixtures=2", 1))
    def test_zero_denominator(self): self.assertRaises(ValueError, verify, self.fixture().replace("(1/10)", "(1/0)", 1))
    def test_rounding_tie(self): self.assertEqual(counts(("0.0313", "1", "32", "0.0200", "1", "50")), (1,32,1,50))
    def test_zero_rtf(self): self.assertRaises(ValueError, verify, self.fixture().replace("rtf=0.5000", "rtf=0.0000", 1))
    def test_ab_reference_mismatch(self):
        log = self.fixture().replace("mode=adaptive sample=0 failed=false wer=0.1000 (1/10)", "mode=adaptive sample=0 failed=false wer=0.0500 (1/20)").replace("summary mode=adaptive attempted=3 failed=0 micro_wer=0.1000 (3/30)", "summary mode=adaptive attempted=3 failed=0 micro_wer=0.0750 (3/40)")
        self.assertRaises(ValueError, verify, log)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", nargs="?", type=Path)
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        suite = unittest.defaultTestLoader.loadTestsFromTestCase(EvidenceTests)
        return 0 if unittest.TextTestRunner(verbosity=2).run(suite).wasSuccessful() else 1
    if args.log is None: parser.error("log file required")
    try:
        verify(args.log.read_text(encoding="utf-8"))
    except (OSError, ValueError) as error:
        parser.exit(1, f"FAIL: {error}\n")
    print("PASS: all 18 clip-level scores agree with summaries; pilot thresholds and paired reference denominators verified.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

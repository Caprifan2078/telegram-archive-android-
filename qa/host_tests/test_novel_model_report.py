import tempfile
from pathlib import Path
import unittest
import novel_model_report as report

SINGLE = "model=qwen06q4 SUMMARY completed=8/8 direct_units=9/9 direct_with_id=6/9 staged_units=6/9 staged_with_id=6/9 expanded_units=9/9 expanded_with_id=9/9 accessible_units=9/9 accessible_with_id=9/9 offline_verified=true NOTE=lexical_coverage_not_factuality_certification"
MIXED = "MIXED_SUMMARY rows=4 chars=2286 compact=3/9 expanded=7/9 accessible=8/9 expanded_correct_id=6/9 cited_sources=4/4 passes=10 ms=1234"


class ReportTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.model = "qwen06q4"
        self.dir = self.root / ("qa168-summary-" + self.model) / "ui-audit"

    def tearDown(self):
        self.tmp.cleanup()

    def make(self, payloads, code):
        self.dir.mkdir(parents=True)
        (self.dir / "novel-summary-stream.txt").write_text("\n".join("12-03 I NovelSummaryQA: " + x for x in payloads), encoding="utf-8")
        if code is not None:
            (self.dir / "benchmark-exit-code.txt").write_text(str(code), encoding="utf-8")
        return report.result_for(self.root, self.model)

    def test_complete(self):
        r = self.make([SINGLE, MIXED], 0)
        self.assertEqual("completed (lexical metrics)", r["status"])
        self.assertEqual([9, 9], r["single"]["accessible_units"])
        self.assertEqual([6, 9], r["mixed"]["expanded_correct_id"])

    def test_missing(self):
        r = report.result_for(self.root, self.model)
        self.assertEqual("no artifact", r["status"])
        self.assertIsNone(r["single"])
        self.assertNotIn("0/9", report.markdown([r]))

    def test_failure_after_output(self):
        r = self.make([SINGLE, MIXED], 1)
        self.assertEqual("execution failed", r["status"])
        self.assertEqual([9, 9], r["single"]["direct_units"])

    def test_no_exit(self):
        self.assertEqual("incomplete report", self.make([SINGLE, MIXED], None)["status"])

    def test_missing_mixed(self):
        self.assertEqual("incomplete report", self.make([SINGLE], 0)["status"])

    def test_not_offline(self):
        self.assertEqual("incomplete report", self.make([SINGLE.replace("offline_verified=true", "offline_verified=false"), MIXED], 0)["status"])

    def test_wrong_model(self):
        self.assertIsNone(self.make([SINGLE.replace("qwen06q4", "qwen06"), MIXED], 0)["single"])

    def test_invalid_ratio(self):
        self.assertEqual("invalid report", self.make([SINGLE.replace("direct_units=9/9", "direct_units=10/9"), MIXED], 0)["status"])

    def test_not_summary_in_generated_answer(self):
        self.assertIsNone(self.make(['model=qwen06q4 case=1:16 answer="' + SINGLE + '"'], 0)["single"])

    def test_catalog(self):
        self.assertEqual(["a", "b", *report.PROBES], report.keys('new Model("a",\nnew Model("b",'))
        with self.assertRaises(ValueError):
            report.keys('new Model("a", new Model("a",')

    def test_zero_is_score_only_when_reported(self):
        r = self.make([SINGLE.replace("direct_units=9/9", "direct_units=0/9"), MIXED], 0)
        self.assertIn("0/9", report.markdown([r]))


if __name__ == "__main__":
    unittest.main()

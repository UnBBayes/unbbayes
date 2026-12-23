"""Tests for tools/ci/class_timeouts.py, the class-timeout budget generator (UnBBayes#2611).

Run: python3 -m unittest tools/ci/test_class_timeouts.py
"""
import importlib.util
import pathlib
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("class_timeouts", HERE / "class_timeouts.py")
ct = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ct)

CSV = """class,module-job,runs,p50,p90,max
a.Fast,rest,20,1,2,3
a.Slow,rest,20,300,400,500
a.Split,learning-mebn-h9-1,20,100,150,160
a.Split,learning-mebn-h9-2,20,200,250,260
a.Rare,rest,2,900,1000,1000
a.Bad,rest,20,1,,3
"""


class ClassTimeoutsTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.csv = pathlib.Path(self.dir.name) / "times.csv"
        self.csv.write_text(CSV)

    def tearDown(self):
        self.dir.cleanup()

    def test_largest_p90_wins_and_bad_rows_are_skipped(self):
        b = ct.read_baseline(self.csv)
        self.assertEqual(b["a.Split"], (250.0, 20))
        self.assertNotIn("a.Bad", b)

    def test_a_shard_name_with_an_unquoted_comma_is_mended(self):
        # ci_baseline.py's --csv writes "newer-java (25, 27)" without quotes.
        path = pathlib.Path(self.dir.name) / "commas.csv"
        path.write_text("class,module,shard,runs,p50,p90,max\n"
                        "a.Gui,unbbayes,newer-java (25, 27),4,7.2,7.5,8.0\n"
                        "a.Plain,unbbayes,core,4,1,2,3\n")
        b = ct.read_baseline(path)
        self.assertEqual(b["a.Gui"], (7.5, 4))
        self.assertEqual(b["a.Plain"], (2.0, 4))

    def test_budget_is_the_floor_or_k_times_p90_and_rare_classes_are_left_out(self):
        t = ct.budgets(ct.read_baseline(self.csv), k=3, floor=900, min_runs=3)
        self.assertEqual(t["a.Fast"], 900)
        self.assertEqual(t["a.Slow"], 1200)
        self.assertEqual(t["a.Split"], 900)
        self.assertNotIn("a.Rare", t)

    def test_file_is_sorted_with_a_provenance_header_and_the_agent_can_read_it(self):
        out = pathlib.Path(self.dir.name) / "out.properties"
        self.assertEqual(ct.main([str(self.csv), "--k", "2", "--floor", "60", "-o", str(out), "--source", "20 main runs"]), 0)
        text = out.read_text()
        self.assertIn("# Source: 20 main runs", text)
        self.assertIn("k = 2, floor = 60 s", text)
        body = [line for line in text.splitlines() if not line.startswith("#")]
        self.assertEqual(body, ["class.a.Fast=60", "class.a.Slow=800", "class.a.Split=500"])

    def test_reads_the_baseline_column_names_of_org_tools(self):
        self.csv.write_text("class,job,samples,tests,p50_s,p90_s,max_s\na.B,modules shard (rest),18,1,0.4,0.6,0.7\n")
        self.assertEqual(ct.read_baseline(self.csv), {"a.B": (0.6, 18)})

    def test_a_stale_row_can_be_overridden_and_is_recorded(self):
        out = pathlib.Path(self.dir.name) / "o.properties"
        ct.main([str(self.csv), "--floor", "60", "--p90", "a.Slow=10", "--p90", "a.New=100", "-o", str(out)])
        text = out.read_text()
        self.assertIn("class.a.Slow=60", text)
        self.assertIn("class.a.New=300", text)
        self.assertIn("# p90 override (baseline row stale): a.Slow=10", text)
        with self.assertRaises(SystemExit):
            ct.main([str(self.csv), "--p90", "nonsense"])

    def test_bad_arguments_are_refused(self):
        with self.assertRaises(SystemExit):
            ct.main([str(self.csv), "--k", "0"])


if __name__ == "__main__":
    unittest.main()

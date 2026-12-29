"""Tests for what tools/web/migration_trial.py calls a difference (#3303). The trial itself needs Docker and is run by hand.

    python3 -m unittest discover -s tools/ci -p test_migration_trial.py
"""
import contextlib
import importlib.util
import io
import pathlib
import unittest

SCRIPT = pathlib.Path(__file__).resolve().parents[1] / "web" / "migration_trial.py"
spec = importlib.util.spec_from_file_location("migration_trial", SCRIPT)
trial = importlib.util.module_from_spec(spec)
spec.loader.exec_module(trial)


class MigrationTrialTest(unittest.TestCase):

    def test_equal_answers_have_no_difference(self):
        answer = {"version": 3, "data": {"nodes": [{"name": "A", "x": 40}]}, "beliefs": [[0.25, 0.75]]}
        self.assertEqual([], trial.differences(answer, {**answer}))

    def test_a_difference_says_where_it_is(self):
        was = {"n1": {"data": {"nodes": [{"x": 40}, {"x": 240}]}}}
        now = {"n1": {"data": {"nodes": [{"x": 40}, {"x": 300}]}}}
        self.assertEqual(["/n1/data/nodes/1/x: 240 -> 300"], trial.differences(was, now))

    def test_missing_and_extra_parts_are_differences(self):
        self.assertEqual(1, len(trial.differences({"a": 1, "b": 2}, {"a": 1})))
        self.assertEqual(1, len(trial.differences({"nodes": [1]}, {"nodes": [1, 2]})))

    def test_rows_that_a_job_removed_or_changed_are_lost(self):
        before = {"network": ["a|1", "b|2"], "op": ["a|1|x"]}
        self.assertEqual({}, trial.lost(before, {"network": ["a|1", "b|2", "c|3"], "op": ["a|1|x"]}))
        self.assertEqual({"network": ["b|2"]}, trial.lost(before, {"network": ["a|1", "b|3"], "op": ["a|1|x"]}))

    def test_one_wrong_check_is_counted(self):
        trial.check.wrong = 0
        with contextlib.redirect_stdout(io.StringIO()) as out:
            trial.same("beliefs", {"p": 1}, {"p": 1})
            trial.same("beliefs", {"p": 1}, {"p": 0})
        self.assertEqual(1, trial.check.wrong)
        self.assertIn("/p: 1 -> 0", out.getvalue())


if __name__ == "__main__":
    unittest.main()

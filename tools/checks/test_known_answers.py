"""Tests for tools/first-use/known_answers.py (#1850): a wrong answer must fail the first-use run."""
import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "first-use"))
import known_answers  # noqa: E402

LOG = [
    "edge Cance -> TbOrca\n",
    "edge Fumante -> Bronquite (dashed)\n",
    "marginals before: Cance Absent=94.11% Present=5.89%\n",
    "marginals given XRay = Abnormal: Cance Absent=53.83% Present=46.17%\n",
    "ssbn ObjectType__Obj1 Tracked=96.84\n",
]
EXPECTED = [
    "# a comment\n",
    "row edge Cance->TbOrca\n",
    "row edge Fumante->Bronquite\n",
    "row value before|Cance|Present 5.89 0.01\n",
    "row value given_XRay_=_Abnormal|Cance|Present 46.17 0.01\n",
    "row value ssbn|ObjectType__Obj1|Tracked 96.84 0.01\n",
    "other value ssbn|ObjectType__Obj1|Tracked 1.00 0.01\n",
]


class KnownAnswersTest(unittest.TestCase):
    def test_right_answers_pass(self):
        checked, failures = known_answers.check(EXPECTED, "row", LOG)
        self.assertEqual(5, checked)
        self.assertEqual([], failures)

    def test_a_wrong_probability_fails(self):
        wrong = [l.replace("Tracked=96.84", "Tracked=90.00") for l in LOG]
        _, failures = known_answers.check(EXPECTED, "row", wrong)
        self.assertEqual(1, len(failures))
        self.assertIn("90.00", failures[0])

    def test_tolerance_is_respected(self):
        near = [l.replace("Tracked=96.84", "Tracked=96.85") for l in LOG]
        self.assertEqual([], known_answers.check(EXPECTED, "row", near)[1])
        far = [l.replace("Tracked=96.84", "Tracked=96.90") for l in LOG]
        self.assertEqual(1, len(known_answers.check(EXPECTED, "row", far)[1]))

    def test_a_missing_arc_or_value_fails(self):
        _, failures = known_answers.check(EXPECTED, "row", [l for l in LOG if "TbOrca" not in l and "ssbn" not in l])
        self.assertEqual(2, len(failures))

    def test_a_row_without_expected_values_is_refused(self):
        checked, _ = known_answers.check(EXPECTED, "nothing", LOG)
        self.assertEqual(0, checked)


if __name__ == "__main__":
    unittest.main()

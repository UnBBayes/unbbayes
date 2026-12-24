"""Tests for the reference programs (#2853). Run: (cd mcp/eval/r1 && python3 -m unittest -v test_reference)

The programs run without the sandbox, like the other offline tests; pgmpy's and ProbLog's skip without them."""
import json
import os
import tempfile
import unittest
from unittest import mock

import arms
import reference
import t1_generate as t1
from test_arms import SPEC, TRUTH, python_with


class Programs(unittest.TestCase):

    def answer(self, arm):
        with tempfile.TemporaryDirectory() as d, mock.patch.dict(os.environ, {"R1_SANDBOX": "off"}):
            bif = os.path.join(d, "screen.bif")
            with open(bif, "w") as f:
                f.write(t1.bif_text(SPEC))
            return reference.answer(arm, arms.Item("i", SPEC, None, bif, {"target": "Disease", "evidence": {"Test": "pos"}},
                                                   ["yes", "no"], TRUTH))

    def test_stdlib(self):
        line = self.answer("stdlib-code")
        self.assertEqual((line["correct"], line["why"]), (True, None))

    @unittest.skipUnless(python_with("pgmpy"), "needs pgmpy (R1_PGMPY_PYTHON)")
    def test_pgmpy(self):
        self.assertTrue(self.answer("pgmpy-code")["correct"])

    @unittest.skipUnless(python_with("problog"), "needs problog (R1_PGMPY_PYTHON)")
    def test_problog(self):
        self.assertTrue(self.answer("problog")["correct"])

    def test_a_program_that_fails_says_why(self):
        with mock.patch.object(reference, "program", lambda arm, item: "```python\nprint(1)\n```"):
            self.assertEqual(self.answer("stdlib-code")["correct"], False)


if __name__ == "__main__":
    unittest.main()

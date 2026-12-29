"""Tests of equal_by_name.py (issue #37)."""

import contextlib
import io
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

import equal_by_name  # noqa: E402

TABLE = "ArrayList.indexOf\tunbbayes.prs.bn.PotentialTable#opTab:978 < unbbayes.prs.bn.Clique#a:1\n"


class EqualByNameTest(unittest.TestCase):

    def run_on(self, files):
        with tempfile.TemporaryDirectory() as folder:
            for name, text in files.items():
                (pathlib.Path(folder) / name).write_text(text, encoding="utf-8")
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                code = equal_by_name.main([folder])
            return code, out.getvalue()

    def test_an_empty_folder_is_not_zero_places(self):
        code, out = self.run_on({})
        self.assertEqual(1, code)
        self.assertIn("nobody counted", out)

    def test_no_place(self):
        code, out = self.run_on({"1.loaded": "", "2.loaded": ""})
        self.assertEqual(0, code)
        self.assertIn("counted in 2 program(s)", out)

    def test_a_place_fails_once_for_two_programs(self):
        code, out = self.run_on({"1.loaded": "", "1.txt": TABLE, "2.txt": TABLE})
        self.assertEqual(1, code)
        self.assertIn("1 place(s)", out)
        self.assertIn("PotentialTable#opTab:978 (ArrayList.indexOf)", out)

    def test_a_test_may_compare_but_not_what_it_calls(self):
        test = "equals\tunbbayes.prs.NodeEqualityContractTest#a:36\nequals\tunbbayes.prs.SameNameTest$1#run:3 < x.Y#z:1\n"
        self.assertEqual(0, self.run_on({"1.loaded": "", "1.txt": test})[0])
        called = "equals\tunbbayes.prs.Edge#equals:289 < unbbayes.prs.EdgeTest#a:3\n"
        self.assertEqual(1, self.run_on({"1.loaded": "", "1.txt": called})[0])

    def test_a_program_class_with_the_name_of_a_test_counts(self):
        name = "unbbayes.learning.constraint.ContingencyTest"
        self.assertTrue((equal_by_name.ROOT / "modules/unbbayes.learning/src/main/java" / (name.replace(".", "/") + ".java")).is_file())
        code, out = self.run_on({"1.loaded": "", "1.txt": f"equals\t{name}#a:1\n"})
        self.assertEqual(1, code)
        self.assertIn(name, out)


if __name__ == "__main__":
    unittest.main()

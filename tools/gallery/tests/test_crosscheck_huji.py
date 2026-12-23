# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Tests for tools/gallery/crosscheck_huji.py (issue #1894): both parsers and the comparison, on small inline files."""
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
import crosscheck_huji as xc  # noqa: E402

HUGIN = """net
{
}
node A
{
  states = ( "yes" "no" );
}
node B
{
  states = ( "lo" "mid" "hi" );
}
node C
{
  states = ( "on" "off" );
}
potential ( A )
{
  data = ( 0.3 0.7 );
}
potential ( B )
{
  data = ( 0.2 0.5 0.3 );
}
potential ( C | A B )
{
  data = (((0.9 0.1)(0.8 0.2)(0.7 0.3))((0.6 0.4)(0.5 0.5)(0.4 0.6))) ;
}
"""

# The same network in HUJI's style: quoted names, C's parents listed in the other order, rows keyed by name.
LISP = """(network 'test :probability)
(var 'A '(yes no))
(var 'B '(lo mid hi))
(var 'C '(on off))
(parents 'A '() '(0.3 0.7))
(parents 'B () ( 0.2 0.5 0.3 ))
(parents 'C '(B A) '(((lo yes) 0.9 0.1) ((lo no) 0.6 0.4) ((mid yes) 0.8 0.2)
  ((mid no) 0.5 0.5) ((hi yes) 0.7 0.3) ((hi no) 0.4 0.6)))
"""


class Parsers(unittest.TestCase):
    def test_hugin_reads_first_parent_slowest(self):
        n = xc.parse_hugin(HUGIN)
        self.assertEqual(n["C"]["parents"], ["A", "B"])
        self.assertEqual(n["C"]["cpt"][(0, 2)], [0.7, 0.3])
        self.assertEqual(n["C"]["cpt"][(1, 0)], [0.6, 0.4])

    def test_lisp_reads_quoted_names_and_keyed_rows(self):
        n = xc.parse_lisp(LISP)
        self.assertEqual(n["A"]["states"], ["yes", "no"])
        self.assertEqual(n["B"]["cpt"][()], [0.2, 0.5, 0.3])
        # Keys are in C's own parent order, (B, A).
        self.assertEqual(n["C"]["cpt"][(2, 0)], [0.7, 0.3])


class Compare(unittest.TestCase):
    def test_same_network_in_both_formats_is_the_same(self):
        fail, note = xc.compare(xc.parse_hugin(HUGIN), xc.parse_lisp(LISP), 1e-6)
        self.assertEqual(fail, [])
        self.assertIn("largest table difference: 0", note[-1])

    def test_a_changed_number_is_reported_with_its_row(self):
        fail, _ = xc.compare(xc.parse_hugin(HUGIN), xc.parse_lisp(LISP.replace("((hi no) 0.4 0.6)", "((hi no) 0.5 0.5)")), 1e-6)
        self.assertEqual(len(fail), 1)
        self.assertTrue(fail[0].startswith("C (1, 2): max difference 0.1"))

    def test_renamed_states_are_a_note_not_a_failure(self):
        lisp = LISP.replace("(var 'B '(lo mid hi))", "(var 'B '(low mid hi))").replace("(lo ", "(low ")
        fail, note = xc.compare(xc.parse_hugin(HUGIN), xc.parse_lisp(lisp), 1e-6)
        self.assertEqual(fail, [])
        self.assertTrue(any(n.startswith("B: state names") for n in note))

    def test_different_parents_fail(self):
        lisp = LISP.replace("'(B A)", "'(B)").replace(
            "'(((lo yes) 0.9 0.1) ((lo no) 0.6 0.4) ((mid yes) 0.8 0.2)\n  ((mid no) 0.5 0.5) ((hi yes) 0.7 0.3) ((hi no) 0.4 0.6))",
            "'(((lo) 0.9 0.1) ((mid) 0.8 0.2) ((hi) 0.7 0.3))")
        fail, _ = xc.compare(xc.parse_hugin(HUGIN), xc.parse_lisp(lisp), 1e-6)
        self.assertTrue(fail and fail[0].startswith("C: parents"))


if __name__ == "__main__":
    unittest.main()

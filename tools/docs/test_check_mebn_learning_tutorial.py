"""Tests for check_mebn_learning_tutorial.py (#2721): python3 -m unittest discover tools/docs

They run no tutorial: a small page and a run folder that agree, then one change at a time."""

import json
import re
import tempfile
import unittest
from pathlib import Path

import check_mebn_learning_tutorial as t

PAGE = """# T

```sh
make a
```

## 1. Run

```sh
run it
```

```text title="Output"
wrote 2 arcs
```

## 2. What

| step | what |
|---|---|
| sample | one world: 62 ground nodes, 44 of them drawn |

## 3. Read

| child | parent | status |
|---|---|---|
| B | A | in both |
| C | A | another path (2 steps, 1 in the original) |

The repair effort is 5 slots against 6.

| attribute | nodes | mean TV |
|---|---|---|
| A | 10 | 0.1667 |

| question | original | learned | TV |
|---|---|---|---|
| A(a1): x, y | 0.325, 0.675 | 0.21, 0.79 | 0.1150 |
| B(b1) | 0.70, 0.30 | CAP | - |

## 4. Ask

It gives x 21.21 %, y 66.67 %, z 12.12 %. Then y is 75.44 %, and x and z 12.28 % each.

## 5. More

99 %
"""


def page_pt() -> str:
    page = PAGE.replace("in both", "nos dois").replace("another path", "outro caminho")
    page = page.replace("The repair effort is", "O esforço de reparo é de")
    page = re.sub(r"(\d), (?=\d)", r"\1; ", page)
    return re.sub(r"(\d)\.(?=\d)", r"\1,", page)


class CheckPage(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.run_folder = Path(tmp.name)
        self.report = {
            "structure": {
                "arcs": [
                    {"child": "B", "parent": "A", "status": "in_both"},
                    {"child": "C", "parent": "A", "status": "other_path", "learned_path": "steps:2", "path": "steps:1"},
                ],
                "repair_effort": {"distance": 5, "reference_size": 6},
            },
            "parameters": {"A": {"ground_nodes": 10, "tv_mean": 0.16666667}, "D": {"tv_mean": None}},
            "queries": {
                "q1": {
                    "question": {"node": "A", "arguments": ["a1"]},
                    "original": {"states": ["x", "y"], "marginals": [0.325, 0.675]},
                    "learned": {"states": ["s0", "s1"], "marginals": [0.2100001, 0.7899999]},
                    "tv": 0.1149999,
                },
                "q2": {
                    "question": {"node": "B", "arguments": ["b1"]},
                    "original": {"states": ["x", "y"], "marginals": [0.7, 0.3]},
                    "learned": {"error": {"code": "CAP"}},
                },
            },
        }
        self.write("run.json", {"sample": {"ground_nodes": 62, "sampled_nodes": 44}})
        self.write("report.json", self.report)
        self.answer("terrain.json", [0.21212, 0.66667, 0.12121])
        self.answer("terrain-weather.json", [0.12281, 0.75439, 0.12281])

    def write(self, name, content):
        (self.run_folder / name).write_text(json.dumps(content), encoding="utf-8")

    def answer(self, name, probabilities):
        self.write(name, {"queries": [{"probabilities": probabilities}]})

    def problems(self, page=PAGE, language="en", printed=("", "wrote 2 arcs\n")):
        return t.check_page("page.md", language, page, list(printed), self.run_folder).problems

    def test_a_page_that_agrees_has_no_problem_in_either_language(self):
        self.assertEqual(self.problems(), [])
        self.assertEqual(self.problems(page_pt(), "pt"), [])

    def test_each_number_or_word_changed_on_the_page_is_found_and_named(self):
        for old, new, named in (
            ("wrote 2", "wrote 3", "command block 2"),
            ("62 ground", "63 ground", "ground nodes and how many"),
            ("44 of", "45 of", "ground nodes and how many"),
            ("| B | A | in both |", "| B | A | missing |", "the arc A -> B"),
            ("| B | A | in both |\n", "", "the arc A -> B"),
            ("(2 steps", "(5 steps", "the steps of A -> C"),
            (" 1 in the original", " 3 in the original", "the steps of A -> C"),
            ("5 slots", "4 slots", "repair effort"),
            ("| A | 10 |", "| A | 11 |", "ground nodes of A"),
            ("0.1667", "0.1668", "mean TV of A"),
            ("0.325", "0.326", "original answer of A(a1)"),
            ("0.79", "0.78", "learned answer of A(a1)"),
            ("0.1150", "0.1160", "TV of A(a1)"),
            ("CAP", "0.70, 0.30", "learned answer of B(b1)"),
            ("): x, y", "): y, x", "states of A(a1)"),
            ("21.21", "21.22", "terrain.json in %"),
            ("75.44", "75.45", "terrain-weather.json in %"),
            ("12.28", "12.38", "terrain-weather.json in %"),
        ):
            with self.subTest(old=old, new=new):
                self.assertEqual(PAGE.count(old), 1)
                found = self.problems(PAGE.replace(old, new))
                self.assertTrue(found)
                self.assertTrue(any(named in p for p in found), found)

    def test_a_portuguese_number_is_checked_too(self):
        found = self.problems(page_pt().replace("0,1667", "0,1767"), "pt")
        self.assertEqual(len(found), 1)
        self.assertIn("mean TV of A: the page shows 0.1767, the run gives 0.166667", found[0])

    def test_a_result_the_page_leaves_out_is_found(self):
        self.report["structure"]["arcs"].append({"child": "D", "parent": "A", "status": "added"})
        self.write("report.json", self.report)
        self.assertEqual(
            self.problems(), ["page.md: step 3, the arc A -> D: the page shows None, the run gives added"]
        )

    def test_a_page_without_its_numbers_is_not_a_good_page(self):
        found = self.problems("```sh\na\n```\n```sh\nb\n```\n")
        self.assertGreaterEqual(len(found), 5)


class Follow(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.work = Path(tmp.name).resolve()

    def test_the_blocks_share_a_shell_and_their_outputs_are_kept_apart(self):
        printed, run = t.follow(["mkdir sub\ncd sub\n", "echo one\necho aside >&2\n", "echo two\n"], self.work)
        self.assertEqual(printed, ["", "one\n", "two\n"])
        self.assertEqual(run, self.work / "reader" / "sub" / "vi-run")

    def test_a_command_that_fails_stops_the_check_and_is_named(self):
        with self.assertRaises(SystemExit) as e:
            t.follow(["true\n", "false\necho never\n", "true\n"], self.work)
        self.assertIn("command block 2", str(e.exception))
        self.assertIn("false", str(e.exception))


class ThePages(unittest.TestCase):
    def test_both_pages_have_the_same_commands(self):
        en, pt = ([b for b, _ in t.blocks(p.read_text(encoding="utf-8"))] for p in t.PAGES.values())
        self.assertGreaterEqual(len(en), 5)
        self.assertEqual(en, pt)


if __name__ == "__main__":
    unittest.main()

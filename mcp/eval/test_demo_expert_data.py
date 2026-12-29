"""Tests of demo_expert_data.py that need no server: python3 -m unittest test_demo_expert_data, in mcp/eval."""
import json
import unittest
from unittest import mock

import demo_expert_data as demo


class DemoExpertDataTest(unittest.TestCase):

    def test_the_same_seed_draws_the_same_deliveries(self):
        self.assertEqual(demo.draw(50, 3), demo.draw(50, 3))
        self.assertNotEqual(demo.draw(50, 3), demo.draw(50, 4))

    def test_the_deliveries_follow_the_tables(self):
        rows = [r for r in demo.draw(40000, 1) if r["Storm"] == "yes" and r["DriverShort"] == "no"]
        self.assertAlmostEqual(0.60, sum(r["RouteDelayed"] == "yes" for r in rows) / len(rows), delta=0.03)

    def test_by_hand(self):
        self.assertAlmostEqual(0.10, demo.by_hand("Storm", []))
        self.assertAlmostEqual(0.85, demo.by_hand("RouteDelayed", ["Storm", "DriverShort"]))

    def test_numbers_in_both_notations(self):
        self.assertEqual([1000, 7.5, 2.7], demo.numbers("| 1,000 | 7.5 | **2.7** <!-- checked -->|"))
        self.assertEqual([1000, 7.5, 2.7], demo.numbers("| 1.000 | 7,5 | **2,7** <!-- checked -->|"))
        self.assertEqual([9.4], demo.numbers("| Resposta certa | 9,4% <!-- checked -->|"))

    def test_a_wrong_number_call_or_row_is_found(self):
        page = "".join("[tool] %s %s\n" % (t, json.dumps(a)) for t, a in demo.CALLS) + "| a | 14.1% <!-- checked -->|\n"
        self.assertEqual([], demo.page_faults(page, [[14.14]]))
        self.assertEqual(1, len(demo.page_faults(page, [[14.3]])))
        self.assertEqual(1, len(demo.page_faults(page, [[14.1], [2.0]])))
        self.assertEqual(1, len(demo.page_faults(page.replace("10}", "100}"), [[14.1]])))

    def test_a_server_that_cannot_learn_gets_one_sentence(self):
        old = mock.Mock(tools=lambda: [{"name": "query"}])
        for start in (mock.Mock(side_effect=ValueError), mock.Mock(return_value=old)):      # no jar there; no Learning
            with mock.patch.object(demo.run_eval, "Mcp", start), mock.patch.object(demo.run_eval, "JAR", ""):
                with self.assertRaisesRegex(SystemExit, "folder/unbbayes-mcp.jar. Is .* 1.4.0 or later"):
                    demo.Tools("root", "folder")

    def test_questions_without_an_answer_are_left_out(self):
        self.assertAlmostEqual(10, demo.off([[None, 0.4], [None, 0.6]], [0.9, 0.5]))


if __name__ == "__main__":
    unittest.main()

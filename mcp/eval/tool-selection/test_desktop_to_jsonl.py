"""Tests of the comparison with the call log (#1981): python3 -m unittest test_desktop_to_jsonl, in this folder."""
import os
import tempfile
import unittest

import desktop_to_jsonl as d


def record(prompt, *tools, called=True):
    return {"prompt_id": prompt, "tools": list(tools), "tool_called": called}


class CallLogTest(unittest.TestCase):

    def test_reads_the_lines_the_server_writes(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "calls.jsonl")
            with open(path, "w") as f:
                f.write('{"time":"2026-12-24T16:20:05.123Z","tool":"query","status":"ok","ms":12,"args":["targets"]}\n')
            self.assertEqual(["query"], d.logged_tools(path))

    def test_the_same_calls(self):
        sheet = [record("u01", "bayes_update"), record("n01", called=False), record("u02", "create_network", "query")]
        self.assertEqual([], d.differences(sheet, ["bayes_update", "create_network", "query"]))

    def test_a_call_the_sheet_missed_and_one_the_log_has_not(self):
        sheet = [record("u01", "bayes_update"), record("u02", "create_network", "query")]
        self.assertEqual(["near u02: the sheet has nothing, the log has check_network"],
                         d.differences(sheet, ["bayes_update", "create_network", "check_network", "query"]))
        self.assertEqual(["near u01: the sheet has bayes_update, the log has nothing"],
                         d.differences(sheet, ["create_network", "query"]))

    def test_no_names_in_the_sheet(self):
        self.assertEqual(["u01: the sheet says a tool was called, but has no name", "near the start: the sheet has nothing, the log has query"],
                         d.differences([record("u01")], ["query"]))


if __name__ == "__main__":
    unittest.main()

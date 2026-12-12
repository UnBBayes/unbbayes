"""Tests for close_sf.py (no network). Run: python3 -m unittest discover tools/sourceforge-import"""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import close_sf  # noqa: E402


class FakeClient:
    """Stands in for close_sf.Client: tickets and posts from dicts, writes recorded."""

    def __init__(self, tickets, posts):
        self.tickets, self.posts_by_thread, self.calls = tickets, posts, []

    def ticket(self, mount, num):
        return self.tickets[f"{mount}/{num}"]

    def posts(self, mount, thread_id):
        return self.posts_by_thread.get(thread_id, [])

    def comment(self, mount, thread_id, text):
        self.calls.append(("comment", mount, thread_id, text))

    def close(self, mount, num):
        self.calls.append(("close", mount, num))


def ticket(status, thread="t1"):
    return {"status": status, "discussion_thread": {"_id": thread}}


class PlanTest(unittest.TestCase):
    def test_open_ticket_gets_comment_then_close(self):
        self.assertEqual(close_sf.plan(ticket("open"), [], 195), ["comment", "close"])

    def test_closed_ticket_with_pointer_needs_nothing(self):
        posts = [{"text": close_sf.pointer_text(195)}]
        self.assertEqual(close_sf.plan(ticket("closed"), posts, 195), [])

    def test_pointer_to_another_issue_does_not_count(self):
        posts = [{"text": close_sf.pointer_text(999)}]
        self.assertEqual(close_sf.plan(ticket("closed"), posts, 195), ["comment"])

    def test_pointer_text_names_the_issue_and_read_only(self):
        text = close_sf.pointer_text(195)
        self.assertIn("https://github.com/UnBBayes/unbbayes/issues/195", text)
        self.assertIn("read-only", text)


class RunTest(unittest.TestCase):
    def setUp(self):
        self.client = FakeClient(
            {"bugs/1": ticket("open", "a"), "feature-requests/2": ticket("closed", "b")},
            {"b": [{"text": close_sf.pointer_text(301)}]})
        self.mapping = {"bugs/1": 195, "feature-requests/2": 301}

    def test_dry_run_writes_nothing(self):
        lines = []
        counts = close_sf.run(self.client, self.mapping, apply=False, out=lines.append)
        self.assertEqual(self.client.calls, [])
        self.assertEqual(counts, {"comment": 1, "close": 1, "done": 1})
        self.assertIn("bugs/1 -> #195: would comment and close", lines)

    def test_apply_comments_before_closing(self):
        close_sf.run(self.client, self.mapping, apply=True, out=lambda _: None)
        self.assertEqual([c[0] for c in self.client.calls], ["comment", "close"])
        self.assertIn("issues/195", self.client.calls[0][3])

    def test_writes_without_token_refuse(self):
        with self.assertRaises(RuntimeError):
            close_sf.Client(token=None).comment("bugs", "a", "x")

    def test_map_file_covers_only_known_trackers(self):
        import json
        mapping = json.loads(close_sf.MAP_FILE.read_text())
        self.assertTrue(mapping)
        for key, number in mapping.items():
            mount, num = key.split("/")
            self.assertIn(mount, {"bugs", "feature-requests", "support-requests"})
            self.assertTrue(num.isdigit() and isinstance(number, int))


if __name__ == "__main__":
    unittest.main()

"""A checkout that stands still ends early and is tried again, in every workflow that the merge queue runs (#4098).

GitHub sometimes stops answering a fetch. Without a limit git waits until the job's time limit, and the queue drops a good pull request.
The two git settings end such a fetch, and actions/checkout (v4 to v7) tries a failed fetch again by itself, 3 tries in all.
Run: python3 -m unittest tools/ci/test_stalled_checkout.py
"""
import pathlib
import re
import unittest

WF = pathlib.Path(__file__).resolve().parents[2] / ".github" / "workflows"


def problems(text):
    """What is wrong in one workflow's text; empty when it isn't in the merge queue, fetches no code, or has both settings."""
    text = "\n".join(line for line in text.splitlines() if not line.lstrip().startswith("#"))
    if not re.search(r"^  merge_group:", text, re.M) or "uses: actions/checkout@" not in text:
        return []
    env = re.search(r"^env:\n((?:  .*\n|\n)*)", text, re.M)
    out = []
    for name, low, high in (("LIMIT", 1, 10000), ("TIME", 10, 60)):
        key = f"GIT_HTTP_LOW_SPEED_{name}"
        value = re.search(rf"^  {key}: '?(\d+)'?$", env.group(1), re.M) if env else None
        if not value:
            out.append(f"no {key} in the env at the top")
        elif not low <= int(value.group(1)) <= high:
            out.append(f"{key} is {value.group(1)}, not {low} to {high}")
        if len(re.findall(rf"\b{key}\b", text)) > 1:
            out.append(f"{key} is set again further down")
    return out


class StalledCheckoutTest(unittest.TestCase):
    def test_every_workflow_of_the_merge_queue_ends_a_stalled_fetch(self):
        found = {p.name: problems(p.read_text(encoding="utf-8")) for p in sorted(WF.glob("*.y*ml"))}
        self.assertEqual({}, {name: what for name, what in found.items() if what})

    def test_a_workflow_without_the_settings_is_found(self):
        text = (WF / "checks.yml").read_text(encoding="utf-8")
        self.assertEqual([], problems(text))
        for key in ("GIT_HTTP_LOW_SPEED_LIMIT", "GIT_HTTP_LOW_SPEED_TIME"):
            line = re.search(rf"^  {key}: .*\n", text, re.M).group(0)
            self.assertEqual([f"no {key} in the env at the top"], problems(text.replace(line, "")))
            self.assertEqual([f"{key} is 0, not " + ("1 to 10000" if key.endswith("LIMIT") else "10 to 60")],
                             problems(text.replace(line, f"  {key}: '0'\n")))
            self.assertEqual([f"{key} is set again further down"], problems(text + f"        env:\n          {key}: '0'\n"))


if __name__ == "__main__":
    unittest.main()

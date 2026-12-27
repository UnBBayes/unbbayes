"""A checkout that stands still is ended after 2 minutes and tried once more, in every workflow that the merge queue runs (#4098).

GitHub's fetches sometimes stand still for 16 to 21 minutes. The job then reached its time limit, and the queue dropped a good pull request.
So each checkout is three steps: the first try with a time limit, one that empties the folder, and a second try that may fail the job.
Run: python3 -m unittest tools/ci/test_stalled_checkout.py
"""
import pathlib
import re
import unittest

WF = pathlib.Path(__file__).resolve().parents[2] / ".github" / "workflows"
IF = "        if: steps.code.outcome == 'failure'\n"


def job_steps(text):
    """{job: [text of each step]} of a workflow; a step that is only an alias (`- *name`) gets the text of its anchor. No YAML library in CI."""
    text = "".join(line for line in text.splitlines(True) if not line.lstrip().startswith("#"))
    jobs = re.split(r"^  ([\w-]+):\n", text[text.index("\njobs:\n") + 7:], flags=re.M)
    split = {name: [re.sub(r"\n\s*\n", "\n", s) for s in re.split(r"^      - ", body, flags=re.M)[1:]] for name, body in zip(jobs[1::2], jobs[2::2])}
    anchors = {m.group(1): s for steps in split.values() for s in steps if (m := re.match(r"&([\w-]+)\n", s))}
    return {name: [anchors[s.strip()[1:]] if s.startswith("*") else s for s in steps] for name, steps in split.items()}


def problems(text):
    """What is wrong in one workflow's text; empty when it isn't in the merge queue or each of its checkouts has its second try."""
    if not re.search(r"^  merge_group:", text, re.M):
        return []
    out = []
    for job, steps in job_steps(text).items():
        at = [i for i, s in enumerate(steps) if "uses: actions/checkout@" in s]
        if not at:
            continue
        if len(at) != 2 or at[1] != at[0] + 2:
            out.append(f"{job}: not a first try, a step that clears the folder, and a second try")
            continue
        first, clear, second = steps[at[0]:at[1] + 1]
        version, anchor = (re.search(p, first) for p in (r"uses: (actions/checkout@\S+)", r"        with: &(\S+)\n"))
        for wrong, what in (
                ("        id: code\n" not in first or "        continue-on-error: true\n" not in first, "the first try doesn't lead to a second one"),
                (not re.search(r"^        timeout-minutes: 2$", first, re.M), "the first try isn't ended after 2 minutes"),
                (IF not in clear or "find \"${GITHUB_WORKSPACE:?}\" -mindepth 1 -delete" not in clear, "the folder isn't cleared"),
                (IF not in second or not re.search(r"^        timeout-minutes: 3$", second, re.M), "the second try isn't the one for a failed first try"),
                (not anchor or f"        with: *{anchor.group(1)}\n" not in second or version.group(1) not in second, "the second try fetches something else"),
                ("continue-on-error" in clear + second, "a failed second try passes")):
            if wrong:
                out.append(f"{job}: {what}")
    return out


class StalledCheckoutTest(unittest.TestCase):
    def test_every_checkout_of_the_merge_queue_has_a_second_try(self):
        found = {p.name: problems(p.read_text(encoding="utf-8")) for p in sorted(WF.glob("*.y*ml"))}
        self.assertEqual({}, {name: what for name, what in found.items() if what})

    def test_all_checkouts_are_seen(self):
        for name in ("approved-head.yml", "build.yml", "checks.yml", "web.yml"):
            text = (WF / name).read_text(encoding="utf-8")
            self.assertEqual(len(re.findall(r"^[^#\n]*uses: actions/checkout@", text, re.M)),
                             sum("uses: actions/checkout@" in s for steps in job_steps(text).values() for s in steps), name)

    def test_each_fault_is_found(self):
        text = (WF / "checks.yml").read_text(encoding="utf-8")
        for old, new, what in (
                ("        timeout-minutes: 2\n", "", "the first try isn't ended after 2 minutes"),
                ("        continue-on-error: true\n", "", "the first try doesn't lead to a second one"),
                (" -mindepth 1 -delete", " -name x", "the folder isn't cleared"),
                ("        timeout-minutes: 3\n", "        timeout-minutes: 3\n        continue-on-error: true\n", "a failed second try passes"),
                ("        with: *code\n", "", "the second try fetches something else")):
            self.assertEqual(1, text.count(old), old)
            self.assertEqual([f"checks: {what}"], problems(text.replace(old, new)))
        first = re.search(r"^      - uses: actions/checkout@.*?\n\n", text, re.M | re.S).group(0)
        plain = "      - uses: actions/checkout@v7\n        with:\n          fetch-depth: 2\n\n"
        self.assertEqual(["checks: not a first try, a step that clears the folder, and a second try"], problems(text.replace(first, plain)))


if __name__ == "__main__":
    unittest.main()

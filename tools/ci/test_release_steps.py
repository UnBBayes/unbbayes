"""Tests of the release-check steps in build.yml and checks.yml (#3279). Run: python3 -m unittest discover -s tools/ci -p 'test_*.py'"""
import re
import unittest
from pathlib import Path

WORKFLOWS = Path(__file__).resolve().parents[2] / ".github" / "workflows"
TARGET = "TARGET: ${{ github.event.merge_group.base_ref || github.base_ref || github.ref }}"


def jobs(text):
    """``{job id: its text}`` of a workflow (read as text, like test_ci_tools.py)."""
    parts = re.split(r"^  ([A-Za-z0-9_-]+):\s*\n", text[text.index("\njobs:\n"):], flags=re.M)
    return dict(zip(parts[1::2], parts[2::2]))


def step(text, name):
    """The step of ``text`` named ``name``, up to the next step."""
    return re.search(r"^      - name: %s\n.*?(?=^      - |^      #|\Z)" % re.escape(name), text, re.M | re.S).group(0)


class ReleaseCheckStepsTest(unittest.TestCase):
    BUILD = (WORKFLOWS / "build.yml").read_text(encoding="utf-8")
    CHECKS = (WORKFLOWS / "checks.yml").read_text(encoding="utf-8")

    def test_the_build_job_checks_the_tree_on_every_event(self):
        # release_checks.py decides by the target what a release is asked for, so the step has no condition (#2360)
        block = step(jobs(self.BUILD)["build"], "Release notes agree with versions.txt")
        self.assertIn('release_checks.py tree --target "$TARGET" --repo "$GITHUB_REPOSITORY" || status=1', block)
        self.assertIn(TARGET, block)
        self.assertNotRegex(block, r"(?m)^        (if|continue-on-error):")

    def test_the_checks_job_checks_the_pull_request(self):
        block = step(jobs(self.CHECKS)["checks"], "release-checks")
        self.assertIn('release_checks.py pull-request --target "$TARGET" --repo "$GITHUB_REPOSITORY" $PR_BASE $STEPS_BASE || status=1', block)
        self.assertIn(TARGET, block)
        self.assertIn("PR_BASE: ${{ github.event_name == 'pull_request' && '--base HEAD^1' || '' }}", block)

    def test_no_step_calls_a_release_check_directly(self):
        # a branch's own copy of these would be old, which is what #3279 ended
        for text in (self.BUILD, self.CHECKS):
            self.assertNotRegex(text, r"python3 tools/release/(set_versions|fragments|check_version_steps)\.py")

    def test_code_from_main_runs_only_in_jobs_with_a_read_only_token_and_no_secrets(self):
        found = []
        for path in sorted(WORKFLOWS.glob("*.yml")):
            text = path.read_text(encoding="utf-8")
            for job, body in jobs(text).items():
                body = re.sub(r"(?m)^\s*#.*$", "", body)
                if "release_checks.py " not in body:
                    continue
                found.append((path.name, job))
                self.assertIn("\npermissions:\n  contents: read\n\n", text, path.name)
                self.assertNotRegex(body, r"(?m)^    permissions:", f"{path.name}, {job}: widens the token")
                self.assertNotRegex(body, r"(?m)secrets\.|secrets: inherit|^    environment:", f"{path.name}, {job}: has a secret")
        self.assertEqual([("build.yml", "build"), ("checks.yml", "checks")], found)


if __name__ == "__main__":
    unittest.main()

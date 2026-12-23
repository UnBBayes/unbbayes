"""Tests the Web workflow's path decision and image gate (tools/ci/web_gate.py, #1733).

Run: python3 tools/ci/test_web_gate.py
"""
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import web_gate  # noqa: E402

SCRIPT = Path(__file__).resolve().parent / "web_gate.py"


class AffectedTest(unittest.TestCase):
    def setUp(self):
        self.patterns = web_gate.web_patterns()

    def test_docs_python_and_modules_only_do_not_affect_the_web_server(self):
        for files in (["docs/index.md"], ["README.md", "python/src/unbbayes/client.py"], ["modules/x/pom.xml"],
                      ["plugins/p/src/A.java", "testdata/parity/cases/a.json"]):
            with self.subTest(files=files):
                self.assertFalse(web_gate.affected(files, self.patterns))

    def test_web_core_workflows_and_unknown_paths_affect_it(self):
        for files in (["web/server/pom.xml"], ["src/main/java/unbbayes/A.java"], [".github/workflows/web.yml"],
                      ["something/new.txt"], ["docs/a.md", "pom.xml"]):
            with self.subTest(files=files):
                self.assertTrue(web_gate.affected(files, self.patterns))

    def test_a_rename_out_of_web_counts_at_its_old_path(self):
        # the changes job lists a renamed file at both paths (.previous_filename), as GitHub's paths
        # filter did: a move from web/ into docs/ still affects the web server (Web review of #1898)
        self.assertFalse(web_gate.affected(["docs/moved.md"], self.patterns))
        self.assertTrue(web_gate.affected(["docs/moved.md", "web/README-old.txt"], self.patterns))
        workflow = (Path(__file__).resolve().parents[2] / ".github" / "workflows" / "web.yml").read_text()
        self.assertIn(".previous_filename // empty", workflow)

    def test_no_list_or_a_list_at_the_api_limit_counts_as_affected(self):
        self.assertTrue(web_gate.affected([], self.patterns))
        self.assertTrue(web_gate.affected([""], self.patterns))
        self.assertTrue(web_gate.affected(["docs/a.md"] * web_gate.API_FILE_LIMIT, self.patterns))

    def test_the_command_prints_a_github_output_line(self):
        out = subprocess.run([sys.executable, str(SCRIPT), "affected"], input="docs/a.md\n*.md\n",
                             capture_output=True, text=True, check=True).stdout
        self.assertEqual("web=false\n", out)
        out = subprocess.run([sys.executable, str(SCRIPT), "affected"], input="docs/a.md\nweb/Dockerfile\n",
                             capture_output=True, text=True, check=True).stdout
        self.assertEqual("web=true\n", out)


class GateTest(unittest.TestCase):
    def test_passes_when_the_image_passed_or_was_not_needed(self):
        self.assertTrue(web_gate.gate("success", "true", "success", False)[0])
        self.assertTrue(web_gate.gate("success", "false", "skipped", False)[0])

    def test_fails_when_the_image_failed_was_cancelled_or_skipped_on_a_ready_pr(self):
        for image in ("failure", "cancelled", "skipped"):
            with self.subTest(image=image):
                self.assertFalse(web_gate.gate("success", "true", image, False)[0])

    def test_a_draft_passes_while_the_image_waits_for_ready_for_review(self):
        self.assertTrue(web_gate.gate("success", "true", "skipped", True)[0])
        self.assertFalse(web_gate.gate("success", "true", "failure", True)[0])

    def test_fails_when_the_changes_job_did_not_succeed(self):
        for changes in ("failure", "cancelled", "skipped", ""):
            with self.subTest(changes=changes):
                self.assertFalse(web_gate.gate(changes, "false", "skipped", False)[0])

    def test_the_command_reads_the_draft_flag_from_the_event_payload(self):
        with tempfile.TemporaryDirectory() as tmp:
            event = Path(tmp) / "event.json"

            def run(draft):
                event.write_text(json.dumps({"pull_request": {"draft": draft}}))
                env = dict(os.environ, CHANGES="success", WEB="true", IMAGE="skipped", GITHUB_EVENT_PATH=str(event),
                           SERVER="skipped", CLIENT="success", E2E="skipped", OPENAPI="success")
                return subprocess.run([sys.executable, str(SCRIPT), "gate"], env=env, capture_output=True, text=True)

            self.assertEqual(0, run(True).returncode)
            failed = run(False)
            self.assertEqual(1, failed.returncode)
            self.assertIn("fail: the image job did not succeed (skipped)", failed.stdout)


class OtherJobsTest(unittest.TestCase):
    """The gate reads every web job (#2839): #2821 merged with a failed `server` job under a green gate."""

    GREEN = {"server": "success", "client": "success", "e2e": "success", "openapi": "skipped"}

    def test_a_failed_or_cancelled_web_job_fails_the_gate_although_the_image_passed(self):
        for job in web_gate.OTHER_JOBS:
            for result in ("failure", "cancelled", ""):
                with self.subTest(job=job, result=result):
                    ok, why = web_gate.gate("success", "true", "success", False, dict(self.GREEN, **{job: result}))
                    self.assertFalse(ok)
                    self.assertIn(job, why)

    def test_the_case_of_2821_server_failed_in_the_queue(self):
        ok, why = web_gate.gate("success", "true", "success", False, dict(self.GREEN, server="failure"))
        self.assertEqual((False, "a web job did not succeed: server (failure)"), (ok, why))

    def test_green_and_skipped_jobs_pass(self):
        self.assertTrue(web_gate.gate("success", "true", "success", False, self.GREEN)[0])
        draft = {"server": "skipped", "client": "success", "e2e": "skipped", "openapi": "success"}
        self.assertTrue(web_gate.gate("success", "true", "skipped", True, draft)[0])

    def test_a_change_that_cannot_affect_the_web_server_passes_whatever_the_skipped_jobs_say(self):
        skipped = dict.fromkeys(web_gate.OTHER_JOBS, "skipped")
        self.assertTrue(web_gate.gate("success", "false", "skipped", False, skipped)[0])

    def test_the_image_rule_still_holds_when_the_other_jobs_are_green(self):
        self.assertFalse(web_gate.gate("success", "true", "failure", False, self.GREEN)[0])
        self.assertFalse(web_gate.gate("success", "true", "skipped", False, self.GREEN)[0])

    def test_the_command_fails_on_a_job_the_workflow_did_not_pass_in(self):
        env = {k: v for k, v in os.environ.items() if k not in ("SERVER", "CLIENT", "E2E", "OPENAPI", "GITHUB_EVENT_PATH")}
        env.update(CHANGES="success", WEB="true", IMAGE="success", SERVER="failure", CLIENT="success", E2E="success")
        out = subprocess.run([sys.executable, str(SCRIPT), "gate"], env=env, capture_output=True, text=True)
        self.assertEqual(1, out.returncode)
        self.assertIn("fail: a web job did not succeed: server (failure), openapi (no result)", out.stdout)

    def test_web_yml_hands_every_job_to_the_gate(self):
        text = web_gate.WEB_YML.read_text(encoding="utf-8")
        block = text[text.index("\n  image-gate:\n"):]
        self.assertIn("needs: [changes, server, client, e2e, openapi, image]", block)
        for job in web_gate.OTHER_JOBS:
            self.assertIn("%s: ${{ needs.%s.result }}" % (job.upper(), job), block)
            self.assertRegex(text, r"(?m)^  %s:\s*$" % job)          # the job exists under that name


if __name__ == "__main__":
    unittest.main()

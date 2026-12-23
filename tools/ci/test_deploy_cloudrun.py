"""Tests for deploy/cloudrun/deploy.sh (#1266, #1874).

The script runs in a throw-away git repository whose HEAD carries a web-v* tag, with stub ``gcloud``, ``gh`` and
``envsubst`` commands first on PATH. Each stub logs its arguments, so a test checks which Cloud commands a mode runs
and which it never runs (a preview must never replace the service or move traffic). Nothing here reaches Google
Cloud or GitHub.
"""
import os
import shutil
import stat
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "deploy" / "cloudrun" / "deploy.sh"
SERVICE_URL = "https://unbbayes-web-abc123-uk.a.run.app"

# gcloud stub: logs every call; answers the describe formats deploy.sh asks for; copies the build config it is
# given so a test can read it after the script's trap removed the temp file.
GCLOUD = r"""#!/usr/bin/env bash
echo "gcloud $*" >> "$STUB_LOG"
args="$*"
case "$args" in
  *"builds submit"*)
    cfg=""; prev=""
    for a in "$@"; do [ "$prev" = "--config" ] && cfg="$a"; prev="$a"; done
    cp "$cfg" "$STUB_DIR/build-config.yaml" ;;
  *"filter(tag="*) [ -n "$STUB_TAG_URL" ] && echo "$STUB_TAG_URL" ;;
  *"filter(percent=100)"*) echo "unbbayes-web-00012-old" ;;
  *"value(status.url)"*) echo "%s" ;;
esac
exit 0
""" % SERVICE_URL

GH = """#!/usr/bin/env bash
echo "gh $*" >> "$STUB_LOG"
echo "${STUB_DRAFT:-false}"
"""

ENVSUBST = """#!/usr/bin/env bash
cat
"""


class DeployScriptTest(unittest.TestCase):

    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.tmp)
        self.bin = self.tmp / "bin"
        self.bin.mkdir()
        for name, body in (("gcloud", GCLOUD), ("gh", GH), ("envsubst", ENVSUBST)):
            path = self.bin / name
            path.write_text(body)
            path.chmod(path.stat().st_mode | stat.S_IEXEC)
        self.repo = self.tmp / "repo"
        (self.repo / "deploy" / "cloudrun").mkdir(parents=True)
        shutil.copy(SCRIPT, self.repo / "deploy" / "cloudrun" / "deploy.sh")
        shutil.copy(ROOT / "deploy" / "cloudrun" / "service.yaml", self.repo / "deploy" / "cloudrun" / "service.yaml")
        git = ["git", "-C", str(self.repo)]
        subprocess.run(git[:2] + [str(self.repo)] + ["init", "-q"], check=True)
        subprocess.run(git + ["-c", "user.name=t", "-c", "user.email=t@example.org", "add", "."], check=True)
        subprocess.run(git + ["-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qm", "x"],
                       check=True)
        subprocess.run(git + ["tag", "web-v9.9.9"], check=True)
        self.log = self.tmp / "calls.log"
        self.log.touch()

    def run_script(self, **env):
        full = {"PATH": "%s:%s" % (self.bin, os.environ["PATH"]), "HOME": str(self.tmp), "PROJECT": "proj",
                "STUB_LOG": str(self.log), "STUB_DIR": str(self.tmp)}
        full.update(env)
        result = subprocess.run(["bash", "deploy/cloudrun/deploy.sh"], cwd=self.repo, env=full,
                                capture_output=True, text=True)
        return result, self.log.read_text()

    def test_the_build_step_turns_buildkit_on(self):
        # web/Dockerfile needs $BUILDPLATFORM, which only BuildKit sets (the web-v1.1.0 Cloud Build failed without it).
        result, _ = self.run_script(PREVIEW="v110")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn('env: ["DOCKER_BUILDKIT=1"]', (self.tmp / "build-config.yaml").read_text())

    def test_the_build_passes_the_commit_so_api_info_names_it(self):
        # The Cloud Build upload has no .git; without --build-arg COMMIT the image's /api/info says "unknown" (#1392).
        result, _ = self.run_script(PREVIEW="v110")
        self.assertEqual(result.returncode, 0, result.stderr)
        sha = subprocess.run(["git", "-C", str(self.repo), "rev-parse", "--short", "HEAD"], capture_output=True,
                             text=True, check=True).stdout.strip()
        self.assertIn('--build-arg, "COMMIT=%s"' % sha, (self.tmp / "build-config.yaml").read_text())

    def test_preview_deploys_with_no_traffic_and_never_replaces_or_moves_traffic(self):
        result, calls = self.run_script(PREVIEW="v110")
        self.assertEqual(result.returncode, 0, result.stderr)
        deploy = [c for c in calls.splitlines() if c.startswith("gcloud run deploy")]
        self.assertEqual(len(deploy), 1, calls)
        self.assertIn("--no-traffic", deploy[0])
        self.assertIn("--tag v110", deploy[0])
        self.assertIn("UNBBAYES_WEB_ALLOWED_ORIGINS=https://web.unbbayes.org,https://v110---unbbayes-web-abc123-uk.a.run.app",
                      deploy[0])
        self.assertNotIn("services replace", calls)
        self.assertNotIn("update-traffic", calls)
        self.assertNotIn("add-iam-policy-binding", calls)

    def test_preview_needs_no_database_values(self):
        result, _ = self.run_script(PREVIEW="v110")
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_promote_moves_traffic_to_the_tag_and_prints_the_rollback(self):
        result, calls = self.run_script(PROMOTE="v110", STUB_TAG_URL="https://v110---unbbayes-web-abc123-uk.a.run.app")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("update-traffic unbbayes-web --project proj --region us-east4 --to-tags v110=100", calls)
        self.assertNotIn("builds submit", calls)
        self.assertIn("--to-revisions unbbayes-web-00012-old=100", result.stdout)

    def test_promote_refuses_a_tag_the_service_does_not_have(self):
        result, calls = self.run_script(PROMOTE="v110", STUB_TAG_URL="")
        self.assertEqual(result.returncode, 1)
        self.assertIn("has no tag", result.stderr)
        self.assertNotIn("update-traffic", calls)

    def test_direct_mode_still_needs_the_database_values(self):
        result, calls = self.run_script()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("DATABASE_URL", result.stderr)
        self.assertNotIn("builds submit", calls)

    def test_direct_mode_replaces_the_service(self):
        result, calls = self.run_script(DATABASE_URL="jdbc:postgresql://h/db?sslmode=require", DATABASE_USER="u")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("services replace", calls)
        self.assertNotIn("--no-traffic", calls)

    def test_refuses_a_draft_release(self):
        result, calls = self.run_script(PREVIEW="v110", STUB_DRAFT="true")
        self.assertEqual(result.returncode, 1)
        self.assertIn("no published GitHub release", result.stderr)
        self.assertNotIn("builds submit", calls)

    def test_refuses_preview_and_promote_together_and_bad_tag_names(self):
        for env in ({"PREVIEW": "a", "PROMOTE": "a"}, {"PREVIEW": "V110"}, {"PROMOTE": "1x"}):
            result, calls = self.run_script(**env)
            self.assertEqual(result.returncode, 1, env)
            self.assertNotIn("gcloud run", calls, env)

    def test_refuses_a_dirty_tree(self):
        (self.repo / "stray.txt").write_text("x")
        result, calls = self.run_script(PREVIEW="v110")
        self.assertEqual(result.returncode, 1)
        self.assertIn("not clean", result.stderr)
        self.assertNotIn("builds submit", calls)


if __name__ == "__main__":
    unittest.main()

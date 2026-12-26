"""Tests for deploy/cloudrun/deploy.sh (#1266, #1874, #2247).

The script runs in a throw-away git repository whose HEAD carries a web-v* tag, with stub ``gcloud``, ``gh`` and
``envsubst`` commands first on PATH. Each stub logs its arguments, so a test checks which Cloud commands a mode runs
and which it never runs (a preview must never replace the service or move traffic). Nothing here reaches Google
Cloud or GitHub.
"""
import json
import os
import re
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
  *"services replace"*) cp "$4" "$STUB_DIR/service.yaml" ;;
  *"artifacts docker images describe"*) [ -n "$STUB_IMAGE" ] || exit 1; echo image ;;
  *"iam service-accounts describe"*) [ -z "$STUB_NO_ACCOUNT" ] || exit 1 ;;
  *"services describe unbbayes-web-gate"*) [ -n "$STUB_GATE" ] || exit 1; echo unbbayes-web-gate ;;
  *"value(projectNumber)"*) echo "${STUB_NUMBER-123456789012}" ;;
  # the real gcloud answers "Transform function expected": no field can follow filter(...) (#3557)
  *"filter("*")."*) echo "ERROR: Transform function expected" >&2; exit 1 ;;
  *"status.traffic[]"*) echo "100||unbbayes-web-00012-old|"; [ -z "$STUB_TAG_URL" ] || echo "|v110|unbbayes-web-00013-new|$STUB_TAG_URL" ;;
  *"revisions describe"*) printf '%%s\n' "SPRING_DATASOURCE_URL=jdbc:postgresql://live.example/db?sslmode=require" "SPRING_DATASOURCE_USERNAME=u" \
      "UNBBAYES_WEB_ALLOWED_ORIGINS=https://web.unbbayes.org" "UNBBAYES_WEB_ALLOW_DELETE=false" "UNBBAYES_WEB_API_V1_ENABLED=false" ;;
  *"value(status.url)"*) echo "%s" ;;
esac
exit 0
""" % SERVICE_URL

# curl stub: every server runs the commit that is checked out.
CURL = """#!/usr/bin/env bash
echo "{\\"service\\":\\"unbbayes-web-server\\",\\"version\\":\\"1.1.0\\",\\"coreVersion\\":\\"4.53.0\\",\\"commit\\":\\"$(git rev-parse --short HEAD)\\"}"
"""

GH = """#!/usr/bin/env bash
echo "gh $*" >> "$STUB_LOG"
echo "${STUB_DRAFT:-false}"
"""

# envsubst stub: replaces the variables named in its argument, as the real one does (not every CI image has it).
ENVSUBST = """#!/usr/bin/env python3
import os, re, sys
names = re.findall(r"[$][{](\\w+)[}]", sys.argv[1])
sys.stdout.write(re.sub(r"[$][{](%s)[}]" % "|".join(names), lambda m: os.environ[m[1]], sys.stdin.read()))
"""

LIVE = ROOT / "deploy" / "cloudrun" / "service.yaml"
GATE = ROOT / "deploy" / "cloudrun" / "service-gate.yaml"


def settings(text):
    """The environment of a service file's first container, name to value (or to the lines of its valueFrom)."""
    text = re.sub(r"(?m)^\s*#.*\n", "", text).split("- name: database\n")[0]
    found = re.findall(r"(?m)^            - name: (\w+)[^\n]*\n              (value: *[^\n]*|valueFrom:\n(?: {16,}.*\n)+)", text)
    return {name: value for name, value in found}


class DeployScriptTest(unittest.TestCase):

    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.tmp)
        self.bin = self.tmp / "bin"
        self.bin.mkdir()
        for name, body in (("gcloud", GCLOUD), ("gh", GH), ("envsubst", ENVSUBST), ("curl", CURL)):
            path = self.bin / name
            path.write_text(body)
            path.chmod(path.stat().st_mode | stat.S_IEXEC)
        self.repo = self.tmp / "repo"
        (self.repo / "deploy" / "cloudrun").mkdir(parents=True)
        shutil.copy(SCRIPT, self.repo / "deploy" / "cloudrun" / "deploy.sh")
        for file in (LIVE, GATE):
            shutil.copy(file, self.repo / "deploy" / "cloudrun" / file.name)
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
                "STUB_LOG": str(self.log), "STUB_DIR": str(self.tmp),
                # what starting on the live database asks for: tested in test_deploy_signin.py
                "LIVE_DATABASE": "1"}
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

    def test_the_preview_uses_an_image_that_is_already_built(self):
        result, calls = self.run_script(PREVIEW="v110", STUB_IMAGE="1")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertNotIn("builds submit", calls)
        self.assertIn("gcloud run deploy", calls)

    def test_build_only_builds(self):
        result, calls = self.run_script(BUILD="1", STUB_IMAGE="1")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("builds submit", calls)
        self.assertNotIn("gcloud run", calls)

    def test_the_gate_copy_knows_nothing_of_the_live_database(self):
        result, calls = self.run_script(GATE="1", STUB_IMAGE="1")
        self.assertEqual(result.returncode, 0, result.stderr)
        rendered = (self.tmp / "service.yaml").read_text()
        for word in ("unbbayes-db-password", "secretKeyRef", "neon", "DATABASE_", "${"):
            self.assertNotIn(word, re.sub(r"(?m)#.*$", "", rendered))
        self.assertIn("  name: unbbayes-web-gate\n", rendered)
        self.assertIn("serviceAccountName: unbbayes-web-gate@proj.iam.gserviceaccount.com\n", rendered)
        self.assertIn("value: jdbc:postgresql://127.0.0.1:5432/unbbayes\n", rendered)
        self.assertIn('"listen_addresses=127.0.0.1"', rendered)
        self.assertRegex(rendered, r"image: docker.io/library/postgres:17-alpine@sha256:[0-9a-f]{64}\n")
        url = "https://unbbayes-web-gate-123456789012.us-east4.run.app"
        self.assertIn("value: %s\n" % url, rendered)
        self.assertIn("gate copy: " + url, result.stdout)
        self.assertIn("GATE_DROP=1", result.stdout)
        # the live service is neither changed nor even looked at
        self.assertNotRegex(calls, r"unbbayes-web(?!-gate|:)\b")

    def test_each_gate_copy_has_a_password_of_its_own_and_never_shows_it(self):
        seen = set()
        for _ in range(2):
            result, calls = self.run_script(GATE="1", STUB_IMAGE="1")
            passwords = re.findall(r"_PASSWORD\n\s+value: (\w+)\n", (self.tmp / "service.yaml").read_text())
            self.assertEqual(len(passwords), 2, "the server's and the database's")
            self.assertEqual(passwords[0], passwords[1])
            self.assertRegex(passwords[0], r"^[0-9a-f]{48}$")
            self.assertNotIn(passwords[0], result.stdout + result.stderr + calls)
            seen.add(passwords[0])
        self.assertEqual(len(seen), 2)

    def test_the_gate_copy_refuses_the_live_databases_values(self):
        for name in ("DATABASE_URL", "DATABASE_USER"):
            result, calls = self.run_script(GATE="1", **{name: "x"})
            self.assertEqual(result.returncode, 1)
            self.assertIn("Unset DATABASE_URL", result.stderr)
            self.assertEqual("", calls)

    def test_the_gate_copy_refuses_to_run_as_the_live_services_account(self):
        result, calls = self.run_script(GATE="1", STUB_NO_ACCOUNT="1")
        self.assertEqual(result.returncode, 1)
        self.assertIn("no service account unbbayes-web-gate@proj", result.stderr)
        self.assertNotIn("services replace", calls)

    def test_the_gate_copy_needs_the_projects_number(self):
        result, calls = self.run_script(GATE="1", STUB_NUMBER="")
        self.assertEqual(result.returncode, 1)
        self.assertNotIn("services replace", calls)

    def test_dropping_deletes_the_gate_copy_only_and_needs_no_release(self):
        result, calls = self.run_script(GATE_DROP="1", STUB_DRAFT="true")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual("gcloud run services delete unbbayes-web-gate --project proj --region us-east4 --quiet\n", calls)

    def test_the_preview_and_the_promotion_say_that_a_gate_copy_is_left(self):
        tag = "https://v110---unbbayes-web-abc123-uk.a.run.app"
        for env in ({"PREVIEW": "v110"}, {"PROMOTE": "v110"}):
            for gate in ("", "1"):
                result, _ = self.run_script(STUB_TAG_URL=tag, STUB_GATE=gate, **env)
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual("still exists" in result.stderr, gate == "1", (env, gate))

    def test_a_tag_in_the_environment_does_not_choose_the_image(self):
        for env in ({"PREVIEW": "v110"}, {"GATE": "1"}):
            result, calls = self.run_script(TAG="other", STUB_IMAGE="1", **env)
            self.assertEqual(result.returncode, 0, result.stderr)
            sha = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=self.repo, capture_output=True, text=True).stdout.strip()
            deployed = calls if "PREVIEW" in env else (self.tmp / "service.yaml").read_text()
            self.assertIn("/unbbayes-web:%s\n" % sha, deployed.replace(" --", "\n--").replace(" \n", "\n"))
            self.assertNotIn("unbbayes-web:other", calls + deployed)

    def test_the_gate_copys_server_has_the_live_ones_limits_and_probes(self):
        def rest(path):
            """The server's part of a service file without comments, names, environment and the copy's own lines."""
            text = re.sub(r"(?m)\s*#.*$", "", path.read_text()).split("- name: database\n")[0]
            text = re.sub(r"(?ms)^          env:\n.*?(?=^          startupProbe:)", "", text)
            own = r"\s*(- name: server|(- )?image:.*|name: unbbayes-web.*|serviceAccountName:.*|run.googleapis.com/execution-environment:.*)"
            return [line for line in text.splitlines() if line.strip() and not re.fullmatch(own, line)]
        live = rest(LIVE)
        for word in ("memory: 1Gi", "timeoutSeconds: 3600", "startupProbe:", "livenessProbe:"):
            self.assertTrue(any(word in line for line in live), word)
        self.assertEqual(live, rest(GATE))

    def test_no_container_depends_on_one_without_a_startup_probe(self):
        # Cloud Run refuses such a service, and neither a dry run nor the gcloud stub notices it (#4035)
        for path in (LIVE, GATE):
            text = re.sub(r"(?m)\s*#.*$", "", path.read_text())
            containers = dict(re.findall(r"(?ms)^        - name: (\w+)\n(.*?)(?=^        - |\Z)", text))
            for found in re.findall(r"container-dependencies: '(.*)'", text):
                for needed in {name for names in json.loads(found).values() for name in names}:
                    self.assertIn("startupProbe:", containers[needed], "%s: %s" % (path.name, needed))
        self.assertEqual({"server", "database"}, set(containers))

    def test_cloud_run_checks_the_gate_copys_setup_before_it_starts(self):
        result, calls = self.run_script(GATE="1", STUB_IMAGE="1")
        self.assertEqual(result.returncode, 0, result.stderr)
        replaces = [line for line in calls.splitlines() if "services replace" in line]
        self.assertEqual(2, len(replaces), replaces)
        self.assertEqual(replaces[1] + " --dry-run", replaces[0])

    def test_the_gate_copys_server_is_set_up_like_the_live_one(self):
        live, gate = settings(LIVE.read_text()), settings(GATE.read_text())
        self.assertGreater(len(live), 12)
        own = {"UNBBAYES_WEB_ALLOWED_ORIGINS", "UNBBAYES_WEB_ANALYTICS_GOATCOUNTER", "SPRING_DATASOURCE_URL",
               "SPRING_DATASOURCE_USERNAME", "SPRING_DATASOURCE_PASSWORD", "SPRING_FLYWAY_CONNECT_RETRIES",
               "SPRING_FLYWAY_CONNECT_RETRIES_INTERVAL"}
        self.assertEqual({k: v for k, v in live.items() if k not in own}, {k: v for k, v in gate.items() if k not in own})
        self.assertNotIn("UNBBAYES_WEB_ANALYTICS_GOATCOUNTER", gate, "our own runs are not visits")

    def release(self, tag):
        git = ["git", "-C", str(self.repo)]
        subprocess.run(git + ["tag", "-d", "web-v9.9.9"], check=True, capture_output=True)
        subprocess.run(git + ["tag", tag], check=True)

    def test_refuses_a_release_from_before_these_limits(self):
        # service.yaml's limits are for Web 1.2.0 and later (#3592)
        self.release("web-v1.1.9")
        direct = {"DATABASE_URL": "jdbc:postgresql://h/db?sslmode=require", "DATABASE_USER": "u"}
        for env in ({"PREVIEW": "v119"}, {"PROMOTE": "v119"}, {"GATE": "1"}, direct):
            result, calls = self.run_script(**env)
            self.assertEqual(result.returncode, 1, env)
            self.assertEqual("", calls, env)
            self.assertRegex(result.stderr, r"^refusing: web-v1\.1\.9 is older than Web 1\.2\.0, [^\n]*#3592[^\n]*\n$")

    def test_takes_the_first_release_candidate_with_the_new_limits(self):
        self.release("web-v1.2.0-rc1")
        result, _ = self.run_script(PREVIEW="v120")
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_a_preview_takes_the_limits_from_the_release_and_not_from_the_live_service(self):
        text = LIVE.read_text()
        concurrency = re.search(r"containerConcurrency: (\d+)", text)[1]
        result, calls = self.run_script(PREVIEW="v120")
        self.assertEqual(result.returncode, 0, result.stderr)
        deploy = [c for c in calls.splitlines() if c.startswith("gcloud run deploy")][0]
        self.assertIn("--concurrency %s " % concurrency, deploy)
        for name in ("JAVA_TOOL_OPTIONS", "UNBBAYES_WEB_LIMITS_CONNECTIONS_PER_CLIENT", "UNBBAYES_WEB_LIMITS_NETWORKS"):
            value = settings(text)[name][len("value: "):].strip('"')
            self.assertRegex(deploy, r"[|^]%s=%s(\||\s)" % (name, re.escape(value)))

    def test_refuses_a_preview_when_a_limit_is_missing_from_the_file(self):
        file = self.repo / "deploy" / "cloudrun" / "service.yaml"
        file.write_text(file.read_text().replace("- name: JAVA_TOOL_OPTIONS", "- name: OTHER"))
        subprocess.run(["git", "-C", str(self.repo), "-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qam", "y"], check=True)
        self.release("web-v9.9.8")
        result, calls = self.run_script(PREVIEW="v120")
        self.assertEqual(result.returncode, 1)
        self.assertIn("no value for JAVA_TOOL_OPTIONS", result.stderr)
        self.assertNotIn("run deploy", calls)

    def test_pages_still_load_when_no_other_editor_gets_in(self):
        # each open editor is one of the requests that Cloud Run lets in at once (#3592)
        properties = (ROOT / "web" / "server" / "src" / "main" / "resources" / "application.properties").read_text()
        editors = int(re.search(r"(?m)^unbbayes\.web\.limits\.connections=(\d+)$", properties)[1])
        for file in (LIVE, GATE):
            self.assertNotIn("UNBBAYES_WEB_LIMITS_CONNECTIONS", settings(file.read_text()), "set it for all servers, or compare it here")
            self.assertGreaterEqual(int(re.search(r"containerConcurrency: (\d+)", file.read_text())[1]), editors + 20, file.name)

    def test_refuses_a_draft_release(self):
        result, calls = self.run_script(PREVIEW="v110", STUB_DRAFT="true")
        self.assertEqual(result.returncode, 1)
        self.assertIn("no published GitHub release", result.stderr)
        self.assertNotIn("builds submit", calls)

    def test_refuses_preview_and_promote_together_and_bad_tag_names(self):
        for env in ({"PREVIEW": "a", "PROMOTE": "a"}, {"PREVIEW": "V110"}, {"PROMOTE": "1x"},
                    {"GATE": "1", "PREVIEW": "a"}, {"GATE": "1", "GATE_DROP": "1"}, {"GATE": "v110"}, {"GATE_DROP": "yes"}):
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

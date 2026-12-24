"""Every image a required check pulls goes through pull-image.sh, which falls back to other registries (UnBBayes#1508)."""
import os
import pathlib
import re
import subprocess
import tempfile
import unittest

WORKFLOWS = pathlib.Path(__file__).resolve().parents[2] / ".github" / "workflows"
PIN = re.compile(r"public\.ecr\.aws/docker/library/[a-z0-9._-]+:[A-Za-z0-9._-]+@sha256:[0-9a-f]{64}")


class PullImageScriptTest(unittest.TestCase):
    """pull-image.sh with a stand-in `docker` that refuses the registries it is told to, and a `sleep` that only takes notes."""
    REST = "postgres:17-alpine@sha256:" + "a" * 64
    ECR, GOOGLE, HUB = "public.ecr.aws/docker/library/", "mirror.gcr.io/library/", "docker.io/library/"

    def pull(self, refused, refusals=99):
        """Runs the script; each prefix in `refused` refuses its first `refusals` pulls. Returns (result, pulls, sleeps)."""
        with tempfile.TemporaryDirectory() as d:
            log = os.path.join(d, "log")
            for name, text in (("docker", """#!/bin/bash
image="${@: -1}"; echo "docker $image" >> "$LOG"
for r in $REFUSED; do
  case "$image" in "$r"*) if [ "$(grep -c "docker $r" "$LOG")" -le "$REFUSALS" ]; then echo "toomanyrequests: Data limit exceeded" >&2; exit 1; fi ;; esac
done
echo pulled
"""), ("sleep", '#!/bin/bash\necho "sleep $1" >> "$LOG"\n')):
                path = os.path.join(d, name)
                with open(path, "w", encoding="utf-8") as f:
                    f.write(text)
                os.chmod(path, 0o755)
            env = {**os.environ, "PATH": d + os.pathsep + os.environ["PATH"], "LOG": log, "REFUSED": " ".join(refused), "REFUSALS": str(refusals)}
            r = subprocess.run(["bash", str(WORKFLOWS.parents[1] / "tools" / "ci" / "pull-image.sh"), self.ECR + self.REST],
                               env=env, capture_output=True, text=True)
            lines = pathlib.Path(log).read_text(encoding="utf-8").splitlines()
        return r, [ln[7:] for ln in lines if ln.startswith("docker ")], [ln for ln in lines if ln.startswith("sleep ")]

    def test_ecr_public_is_asked_first(self):
        r, pulls, sleeps = self.pull([])
        self.assertEqual((r.returncode, r.stdout.strip(), len(pulls), sleeps), (0, self.ECR + self.REST, 1, []))

    def test_a_refusal_moves_on_to_the_next_registry_without_waiting(self):
        r, pulls, sleeps = self.pull([self.ECR])
        self.assertEqual((r.returncode, r.stdout.strip()), (0, self.GOOGLE + self.REST))
        self.assertEqual((len(pulls), sleeps), (2, []))
        self.assertIn("Data limit exceeded", r.stderr)              # the log says why

    def test_when_all_refuse_it_pauses_and_asks_again(self):
        r, pulls, sleeps = self.pull([self.ECR, self.GOOGLE, self.HUB], refusals=1)
        self.assertEqual((r.returncode, r.stdout.strip()), (0, self.ECR + self.REST))
        self.assertEqual((len(pulls), sleeps), (4, ["sleep 10"]))

    def test_it_gives_up_after_three_rounds(self):
        r, pulls, sleeps = self.pull([self.ECR, self.GOOGLE, self.HUB])
        self.assertEqual((r.returncode, r.stdout, len(pulls), len(sleeps)), (1, "", 9, 2))
        self.assertIn("no registry served", r.stderr)


class HubPullsScriptTest(unittest.TestCase):
    """hub-pulls.sh with a stand-in `docker` that prints the pulls it is given, named as `docker events` names them."""
    DIGEST = "@sha256:" + "a" * 64
    ECR, HUB = "public.ecr.aws/docker/library/postgres", "docker.io/library/postgres"

    def check(self, pulls, *known):
        with tempfile.TemporaryDirectory() as d:
            docker = pathlib.Path(d, "docker")
            docker.write_text('#!/bin/bash\n[ "$1" = events ] && printf "%s" "$PULLS"\n', encoding="utf-8")
            docker.chmod(0o755)
            env = {**os.environ, "PATH": d + os.pathsep + os.environ["PATH"], "PULLS": "".join(p + "\n" for p in pulls)}
            return subprocess.run(["bash", str(WORKFLOWS.parents[1] / "tools" / "ci" / "hub-pulls.sh"), *known],
                                  env=env, capture_output=True, text=True)

    def test_images_from_other_registries_pass(self):
        r = self.check([self.ECR + self.DIGEST, "ghcr.io/a/b:1", "localhost:5000/c:1"], self.ECR + ":17-alpine" + self.DIGEST)
        self.assertEqual((0, ""), (r.returncode, r.stderr))

    def test_an_image_that_a_test_library_brings_in_fails(self):
        for image in ("testcontainers/ryuk:0.14.0", "postgres:17-alpine", "postgres" + self.DIGEST):
            r = self.check([self.ECR + self.DIGEST, image], self.ECR + ":17-alpine" + self.DIGEST)
            self.assertEqual(1, r.returncode, image)
            self.assertIn("(#3202): " + image, r.stderr)

    def test_the_fallback_of_pull_image_to_docker_hub_passes_but_only_for_that_image(self):
        known = self.HUB + ":17-alpine" + self.DIGEST
        self.assertEqual(0, self.check(["postgres" + self.DIGEST], known).returncode)
        self.assertEqual(0, self.check(["postgres:17-alpine" + self.DIGEST], known).returncode)     # should Docker keep the tag
        self.assertEqual(1, self.check(["postgres" + self.DIGEST, "postgres:17-alpine"], known).returncode)

    def test_it_fails_when_the_events_are_incomplete(self):
        for pulls in ([], ["ghcr.io/a/b:1"]):
            r = self.check(pulls, self.ECR + ":17-alpine" + self.DIGEST)
            self.assertEqual(1, r.returncode)
            self.assertIn("events don't list it", r.stderr)
        self.assertEqual(2, self.check([]).returncode)


class BuildxWebScriptTest(unittest.TestCase):
    """buildx-web.sh with a stand-in `docker` that answers each build with the next text of a list; "" is a success. The
    errors are what buildx printed on 2026-12-24, shortened."""
    ECR, GOOGLE, HUB = "public.ecr.aws/docker/library", "mirror.gcr.io/library", "docker.io/library"
    SOLVE = "ERROR: failed to build: failed to solve: "
    REFUSED = SOLVE + "public.ecr.aws/x: failed to resolve source metadata for public.ecr.aws/x: failed to copy: httpReadSeeker: 429"
    LAYER = SOLVE + "failed to compute cache key: failed to copy: httpReadSeeker: failed open: unexpected status 503"

    def build(self, answers, runs=1):
        """Runs the script `runs` times in one job. Returns (last result, the registry of each build, sleeps, first build)."""
        with tempfile.TemporaryDirectory() as d:
            for i, text in enumerate(answers, 1):
                pathlib.Path(d, "answer%d" % i).write_text(text, encoding="utf-8")
            for name, text in (("docker", """#!/bin/bash
echo "docker $*" >> "$D/log"
answer=$(cat "$D/answer$(grep -c '^docker ' "$D/log")")
[ -z "$answer" ] || { printf '%s\\n' "$answer" >&2; exit 1; }
"""), ("sleep", '#!/bin/bash\necho "sleep $1" >> "$D/log"\n')):
                pathlib.Path(d, name).write_text(text, encoding="utf-8")
                pathlib.Path(d, name).chmod(0o755)
            env = {**os.environ, "PATH": d + os.pathsep + os.environ["PATH"], "D": d, "RUNNER_TEMP": d}
            for _ in range(runs):
                r = subprocess.run(["bash", "tools/ci/buildx-web.sh", "--platform", "linux/amd64,linux/arm64", "."],
                                   cwd=WORKFLOWS.parents[1], env=env, capture_output=True, text=True)
            log = pathlib.Path(d, "log").read_text(encoding="utf-8").splitlines()
        builds = [ln for ln in log if ln.startswith("docker ")]
        return r, [re.search(r"BUILD_BASE=(\S+)/maven:", b).group(1) for b in builds], [ln for ln in log if ln.startswith("sleep ")], builds[0]

    def test_it_builds_with_the_pinned_digests_and_passes_the_arguments_on(self):
        r, registries, _, build = self.build([""])
        self.assertEqual((0, [self.ECR]), (r.returncode, registries))
        dockerfile = (WORKFLOWS.parents[1] / "web" / "Dockerfile").read_text(encoding="utf-8")
        for name in ("BUILD_BASE", "RUNTIME_BASE"):
            pin = re.search(r"(?m)^ARG (%s=%s)$" % (name, PIN.pattern), dockerfile).group(1)
            self.assertIn("--build-arg %s " % pin, build)
        self.assertTrue(build.endswith("--platform linux/amd64,linux/arm64 ."), build)

    def test_a_refusal_moves_on_to_the_next_registry(self):
        noise = "\nERROR: (*service).Write failed: rpc error: code = Unavailable desc = ingest ref is locked: unavailable"
        for refusal in (self.REFUSED, self.LAYER, self.REFUSED + noise):
            r, registries, sleeps, _ = self.build([refusal, ""])
            self.assertEqual((0, [self.ECR, self.GOOGLE], []), (r.returncode, registries, sleeps))

    def test_the_next_build_of_the_job_starts_with_the_registry_that_worked(self):
        r, registries, _, _ = self.build([self.REFUSED, "", ""], runs=2)
        self.assertEqual((0, [self.ECR, self.GOOGLE, self.GOOGLE]), (r.returncode, registries))

    def test_a_failure_of_the_build_itself_stops_at_once(self):
        for reason in ('process "/bin/sh -c mvn package" did not complete successfully: exit code: 1',
                       'process "/bin/sh -c echo toomanyrequests: failed to do request" did not complete successfully: exit code: 1',
                       'failed to compute cache key: failed to calculate checksum of ref a::b: "/nope": not found'):
            # a registry's name or a 429 earlier in the log doesn't count
            r, registries, _, _ = self.build(["#9 429 toomanyrequests\n" + self.SOLVE + reason, ""])
            self.assertEqual((1, [self.ECR]), (r.returncode, registries), reason)
            self.assertIn("the build itself failed", r.stderr)

    def test_it_gives_up_after_three_rounds(self):
        r, registries, sleeps, _ = self.build([self.REFUSED] * 9)
        self.assertEqual((1, [self.ECR, self.GOOGLE, self.HUB] * 3, ["sleep 10", "sleep 20"]), (r.returncode, registries, sleeps))
        self.assertIn("no registry served", r.stderr)


class ImagePullsTest(unittest.TestCase):

    def test_the_server_job_ends_with_the_check_for_docker_hub(self):
        web = (WORKFLOWS / "web.yml").read_text(encoding="utf-8")
        self.assertIn('run: tools/ci/hub-pulls.sh "$IMAGE"', web[web.index("run: mvn -B test -f web/server/pom.xml"):web.index("\n  client:\n")])

    def test_the_web_release_builds_its_image_with_a_fallback(self):
        """Its two-platform build has its own builder, which doesn't see pulled images (#3202)."""
        release = (WORKFLOWS / "web-release.yml").read_text(encoding="utf-8")
        self.assertNotIn("docker buildx build", release)
        self.assertEqual(2, release.count("tools/ci/buildx-web.sh "))
        self.assertNotIn("up -d --build", release)
        self.assertIn('--build-arg BUILD_BASE="$build" --build-arg RUNTIME_BASE="$runtime"', release)

    def test_steps_that_run_testcontainers_fetch_nothing_from_docker_hub(self):
        """Testcontainers asks Docker Hub for what isn't there, with no fallback (#3202): the tests' image is fetched and
        named first, and the clean-up container is off."""
        java = WORKFLOWS.parents[1] / "web" / "server" / "src" / "test" / "java"
        images = {i for p in java.rglob("*.java") if "PostgreSQLContainer(" in (text := p.read_text(encoding="utf-8"))
                  for i in re.findall(r'"(postgres:[^"]+)"', text)}
        self.assertEqual({"postgres:17-alpine"}, images)
        for name, command in (("web.yml", "mvn -B test -f web/server/pom.xml"), ("web-release.yml", "verify -f web/server/pom.xml")):
            before, _, _ = (WORKFLOWS / name).read_text(encoding="utf-8").partition(command)
            self.assertIn("TESTCONTAINERS_RYUK_DISABLED: 'true'", before[before.rindex("- name: "):], name)
            for image in images:
                self.assertIn('docker tag "$image" ' + image, before, name)

    def test_no_workflow_pulls_a_pinned_image_as_a_service_container(self):
        """A `services:` image is pulled from one registry with no fallback; "Data limit exceeded" then fails the job."""
        for path in sorted(WORKFLOWS.glob("*.yml")):
            for line in path.read_text(encoding="utf-8").splitlines():
                if PIN.search(line) and not line.lstrip().startswith("#"):
                    self.assertIn("tools/ci/pull-image.sh ", line, "%s: %s" % (path.name, line.strip()))

    def test_the_web_image_job_starts_postgres_in_a_step(self):
        web = (WORKFLOWS / "web.yml").read_text(encoding="utf-8")
        job = web[web.index("\n  image:\n"):]
        job = job[:job.index("\n  image-gate:\n")] if "\n  image-gate:\n" in job else job
        self.assertNotIn("\n    services:\n", job)
        self.assertIn("image=$(tools/ci/pull-image.sh public.ecr.aws/docker/library/postgres:", job)
        self.assertIn('docker run -d --name postgres -p 5432:5432', job)
        self.assertIn("pg_isready -U unbbayes -d unbbayes", job)

    def test_the_web_image_build_gets_its_base_images_from_pull_image(self):
        """`docker build` has no fallback for a FROM: every FROM is an argument that the image job pulled first (#2376)."""
        root = WORKFLOWS.parents[1]
        dockerfile = (root / "web" / "Dockerfile").read_text(encoding="utf-8")
        web = (WORKFLOWS / "web.yml").read_text(encoding="utf-8")
        froms = re.findall(r"^FROM (?:--\S+ )?(\S+)", dockerfile, re.M)
        self.assertEqual(["$BUILD_BASE", "$RUNTIME_BASE"], froms)
        for name in (f[1:] for f in froms):
            self.assertRegex(dockerfile, r"(?m)^ARG %s=%s$" % (name, PIN.pattern))
            self.assertIn("pull %s &" % name, web)
            self.assertIn('--build-arg %s="$%s"' % (name, name), web)


if __name__ == "__main__":
    unittest.main()

"""Every image a required check pulls goes through pull-image.sh, which falls back to other registries (UnBBayes#1508)."""
import pathlib
import re
import unittest

WORKFLOWS = pathlib.Path(__file__).resolve().parents[2] / ".github" / "workflows"
PIN = re.compile(r"public\.ecr\.aws/docker/library/[a-z0-9._-]+:[A-Za-z0-9._-]+@sha256:[0-9a-f]{64}")


class ImagePullsTest(unittest.TestCase):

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

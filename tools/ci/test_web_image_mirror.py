"""The CI check of the web image downloads from the Central mirror, and nobody else's build of it does (UnBBayes#1508)."""
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]


class WebImageMirrorTest(unittest.TestCase):

    def test_the_dockerfile_takes_maven_arguments_and_defaults_to_none(self):
        """Empty by default: a build you run yourself, and the release, still download from Central itself."""
        dockerfile = (ROOT / "web" / "Dockerfile").read_text(encoding="utf-8")
        self.assertIn('\nARG MAVEN_ARGS=""\nENV MAVEN_ARGS="$MAVEN_ARGS"\n', dockerfile)
        self.assertLess(dockerfile.index('ARG MAVEN_ARGS=""'), dockerfile.index("RUN tools/release/web/install-pinned.sh"))

    def test_the_ci_image_job_passes_the_mirror_settings_it_put_in_the_seed(self):
        web = (ROOT / ".github" / "workflows" / "web.yml").read_text(encoding="utf-8")
        self.assertIn("cp tools/ci/settings.xml web/m2-seed/.ci/settings.xml", web)
        self.assertIn("cp -a tools/ci/repo-filters web/m2-seed/.ci/repo-filters", web)
        self.assertIn('--build-arg MAVEN_ARGS="-s /m2/.ci/settings.xml -Daether.remoteRepositoryFilter.groupId=true '
                      '-Daether.remoteRepositoryFilter.groupId.basedir=/m2/.ci/repo-filters"', web)

    def test_the_release_builds_pass_no_maven_arguments(self):
        """What we publish never relies on a mirror's checksums (the maven-setup action's rule)."""
        for name in ("web-release.yml",):
            text = (ROOT / ".github" / "workflows" / name).read_text(encoding="utf-8")
            self.assertNotIn("MAVEN_ARGS", text, name)


if __name__ == "__main__":
    unittest.main()

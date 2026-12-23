"""main's own jars never reach a pull request's job through the Maven cache (UnBBayes#2743)."""
import os
import pathlib
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "tools" / "ci" / "drop-own-jars.sh"
ACTIONS = ROOT / ".github" / "actions"


class DropOwnJarsTest(unittest.TestCase):

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.repo = pathlib.Path(folder.name) / "a repository"      # a space, as a home folder can have
        self.repo.mkdir()

    def version(self, path, origin):
        """An artifact version as Maven leaves it: origin is '' for an installed one, 'central' for a download."""
        folder = self.repo / path
        folder.mkdir(parents=True)
        (folder / "a.jar").write_text("jar", encoding="utf-8")
        (folder / "_remote.repositories").write_text("#NOTE: internal\na.jar>%s=\n" % origin, encoding="utf-8")
        return folder

    def run_script(self, **env):
        clean = {k: v for k, v in os.environ.items() if k not in ("GITHUB_ACTIONS", "RUNNER_ENVIRONMENT")}
        return subprocess.run(["bash", str(SCRIPT), str(self.repo)], capture_output=True, text=True, check=True,
                              env={**clean, **env}).stdout

    def test_own_builds_go_and_downloads_stay(self):
        snapshot = self.version("org/unbbayes/unbbayes/4.51.0-SNAPSHOT", "")
        pinned = self.version("org/unbbayes/unbbayes-mcp/1.2.3", "")            # a release built here from its tag
        released = self.version("org/unbbayes/unbbayes.prs.mebn/1.22.0", "central")
        other = self.version("junit/junit/4.13.2", "central")
        other_snapshot = self.version("org/example/lib/1.0-SNAPSHOT", "")
        index = self.repo / "org/unbbayes/unbbayes/maven-metadata-local.xml"
        index.write_text("<metadata/>", encoding="utf-8")
        self.assertIn("Removed 2 ", self.run_script())
        self.assertEqual([p.exists() for p in (snapshot, pinned, index)], [False] * 3)
        self.assertEqual([p.exists() for p in (released, other, other_snapshot)], [True] * 3)

    def test_an_empty_cache_is_fine(self):
        self.assertIn("Removed 0 ", self.run_script())

    def test_a_self_hosted_runners_repository_is_left_alone(self):
        snapshot = self.version("org/unbbayes/unbbayes/4.51.0-SNAPSHOT", "")
        self.run_script(GITHUB_ACTIONS="true", RUNNER_ENVIRONMENT="self-hosted")
        self.assertTrue(snapshot.exists())
        self.run_script(GITHUB_ACTIONS="true", RUNNER_ENVIRONMENT="github-hosted")
        self.assertFalse(snapshot.exists())

    def test_the_actions_drop_them_after_a_restore_and_before_a_save(self):
        setup = (ACTIONS / "maven-setup" / "action.yml").read_text(encoding="utf-8")
        save = (ACTIONS / "maven-cache-save" / "action.yml").read_text(encoding="utf-8")
        self.assertLess(setup.index("actions/cache/restore@"), setup.index("tools/ci/drop-own-jars.sh"))
        self.assertLess(save.index("tools/ci/drop-own-jars.sh"), save.index("actions/cache/save@"))


if __name__ == "__main__":
    unittest.main()

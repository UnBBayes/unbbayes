"""Tests of tools/ci/release_reuse.py, the release fast path (#2612): only version lines may differ."""
import os
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import release_reuse as rr  # noqa: E402

POM = """<project>
\t<groupId>org.unbbayes</groupId>
\t<artifactId>unbbayes.learning</artifactId>
\t<version>{v}</version>
\t<properties>
\t\t<unbbayes.core.release>{core}</unbbayes.core.release>
\t\t<timeout>{timeout}</timeout>
\t</properties>
\t<dependencies>
\t\t<dependency>
\t\t\t<groupId>org.unbbayes</groupId>
\t\t\t<artifactId>unbbayes</artifactId>
\t\t\t<version>{v}</version>
\t\t</dependency>
\t\t<dependency>
\t\t\t<groupId>junit</groupId>
\t\t\t<artifactId>junit</artifactId>
\t\t\t<version>{junit}</version>
\t\t</dependency>
\t</dependencies>
\t<build>
\t\t<plugins>
\t\t\t<plugin>
\t\t\t\t<groupId>org.apache.maven.plugins</groupId>
\t\t\t\t<artifactId>maven-surefire-plugin</artifactId>
\t\t\t\t<version>{surefire}</version>
\t\t\t</plugin>
\t\t</plugins>
\t</build>
</project>
"""
PLUGIN = """<?xml version="1.0" ?>
<plugin id="unbbayes.learning" version="{v}">
    <runtime>
        <library id="unbbayes.learning" path="unbbayes.learning-{v}.jar" type="code" />
        <library id="weka" path="lib/weka-{weka}.jar" type="code" />
    </runtime>
</plugin>
"""
PROPS = "name=UnBBayes\nversion={v}\n"
JAVA = "class A {{ int x = {x}; }}\n"


VERSIONS = "# what set_versions writes (#475)\nunbbayes        4.51.0\nunbbayes.learning   1.16.0  # a comment\n"


def pom(v="1.16.0-SNAPSHOT", core="4.50.0", timeout="10", junit="4.13.2", surefire="3.5.2"):
    return POM.format(v=v, core=core, timeout=timeout, junit=junit, surefire=surefire)


def plugin(v="1.16.0-SNAPSHOT", weka="3.8.6"):
    return PLUGIN.format(v=v, weka=weka)


class Repo:
    """A throwaway git repository; commit() writes files and returns the new commit's sha."""

    def __init__(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = self.tmp.name
        self.git("init", "-q", "-b", "main")
        self.git("config", "user.email", "ci@example.invalid")
        self.git("config", "user.name", "ci")

    def git(self, *args):
        return subprocess.run(["git", *args], cwd=self.dir, check=True, capture_output=True, text=True).stdout.strip()

    def commit(self, files, remove=()):
        for path, text in files.items():
            full = os.path.join(self.dir, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w", newline="") as f:
                f.write(text)
        for path in remove:
            os.remove(os.path.join(self.dir, path))
        self.git("add", "-A")
        self.git("commit", "-q", "--allow-empty", "-m", "c")
        return self.git("rev-parse", "HEAD")


def base_files(v="1.16.0-SNAPSHOT"):
    return {
        "modules/unbbayes.learning/pom.xml": pom(v),
        "modules/unbbayes.learning/plugins/unbbayes.learning/plugin.xml": plugin(v),
        "tools/release/versions.txt": VERSIONS,
        "src/main/resources/application.properties": PROPS.format(v=v),
        "src/main/java/A.java": JAVA.format(x=1),
    }


def run(sha, branch="release/learning-1.16.0", rid=111):
    return {"headSha": sha, "headBranch": branch, "databaseId": rid, "url": "https://example.invalid/runs/%d" % rid}


class ReleaseReuseTest(unittest.TestCase):

    def setUp(self):
        self.repo = Repo()
        self.cwd = os.getcwd()
        os.chdir(self.repo.dir)
        self.green = self.repo.commit(base_files())

    def tearDown(self):
        os.chdir(self.cwd)
        self.repo.tmp.cleanup()

    def decide(self, runs, head="HEAD", **kw):
        return rr.decide(self.repo.git("rev-parse", head), runs, **kw)

    # -------------------------------------------------------------- what takes the fast path

    def test_the_release_commit_reuses_the_green_run(self):
        self.repo.commit(base_files("1.16.0"))  # set_versions: -SNAPSHOT off everywhere
        reused, report = self.decide([run(self.green)])
        self.assertEqual(111, reused["databaseId"], report)

    def test_a_tag_on_the_built_commit_reuses_its_run(self):
        # the tag run's HEAD is the very commit the release branch built (web-v1.1.0, v4.50.0)
        reused, report = self.decide([run(self.green)])
        self.assertEqual(111, reused["databaseId"], report)

    def test_a_revert_of_the_release_commit_reuses_too(self):
        self.repo.commit(base_files("1.16.0"))
        self.repo.commit(base_files("1.16.0-SNAPSHOT"))
        reused, report = self.decide([run(self.green)])
        self.assertEqual(111, reused["databaseId"], report)

    def test_the_nearest_green_ancestor_is_taken(self):
        newer = self.repo.commit(base_files("1.16.0"))
        self.repo.commit(base_files("1.16.1"))
        reused, _ = self.decide([run(self.green, rid=1), run(newer, rid=2)])
        self.assertEqual(2, reused["databaseId"])

    def test_crlf_files_keep_working(self):
        files = {k: v.replace("\n", "\r\n") for k, v in base_files().items()}
        green = self.repo.commit(files)
        self.repo.commit({k: v.replace("\n", "\r\n") for k, v in base_files("1.16.0").items()})
        reused, report = self.decide([run(green)])
        self.assertIsNotNone(reused, report)

    # -------------------------------------------------------------- what does not

    def assertRuns(self, runs, why=None):
        reused, report = self.decide(runs)
        self.assertIsNone(reused, report)
        if why:
            self.assertIn(why, "\n".join(report))

    def test_a_code_change_runs_everything(self):
        self.repo.commit(dict(base_files("1.16.0"), **{"src/main/java/A.java": JAVA.format(x=2)}))
        self.assertRuns([run(self.green)], "A.java changed")

    def test_a_property_that_changes_what_is_resolved_runs_everything(self):
        f = base_files()
        f["modules/unbbayes.learning/pom.xml"] = pom(core="4.51.0")
        self.repo.commit(f)
        self.assertRuns([run(self.green)], "changes more than a version")

    def test_another_number_in_a_pom_runs_everything(self):
        f = base_files()
        f["modules/unbbayes.learning/pom.xml"] = pom(timeout="20")
        self.repo.commit(f)
        self.assertRuns([run(self.green)], "changes more than a version")

    def test_a_third_party_dependency_bump_runs_everything(self):
        # a release branch may get a cherry-picked library bump: the green run never tested it (#2612 review)
        files = base_files("1.16.0")
        files["modules/unbbayes.learning/pom.xml"] = pom("1.16.0", junit="4.13.3")
        self.repo.commit(files)
        self.assertRuns([run(self.green)], "the version of dependency junit, which the release commit does not write")

    def test_a_third_party_maven_plugin_bump_runs_everything(self):
        files = base_files()
        files["modules/unbbayes.learning/pom.xml"] = pom(surefire="3.5.3")
        self.repo.commit(files)
        self.assertRuns([run(self.green)], "the version of plugin maven-surefire-plugin")

    def test_a_third_party_library_jar_rename_runs_everything(self):
        files = base_files("1.16.0")
        files["modules/unbbayes.learning/plugins/unbbayes.learning/plugin.xml"] = plugin("1.16.0", weka="3.8.7")
        self.repo.commit(files)
        self.assertRuns([run(self.green)], "renames a library that is not an UnBBayes module")

    def test_an_unbbayes_inter_module_bump_still_reuses(self):
        # the dependency on core (unbbayes, in versions.txt) moves with the release, as set_versions writes it
        files = base_files()
        old = "<artifactId>unbbayes</artifactId>\n\t\t\t<version>1.16.0-SNAPSHOT</version>"
        self.assertIn(old, files["modules/unbbayes.learning/pom.xml"])
        files["modules/unbbayes.learning/pom.xml"] = files["modules/unbbayes.learning/pom.xml"].replace(
            old, "<artifactId>unbbayes</artifactId>\n\t\t\t<version>4.51.0</version>")
        self.repo.commit(files)
        reused, report = self.decide([run(self.green)])
        self.assertEqual(111, reused["databaseId"], report)

    def test_without_a_versions_file_only_the_own_versions_may_differ(self):
        green = self.repo.commit({}, remove=["tools/release/versions.txt"])
        files = base_files("1.16.0")
        del files["tools/release/versions.txt"]
        self.repo.commit(files)
        self.assertRuns([run(green)], "not an UnBBayes module")  # fail safe: no module is known

    def test_a_line_added_to_a_pom_runs_everything(self):
        f = base_files()
        f["modules/unbbayes.learning/pom.xml"] = pom().replace("</project>", "\t<version>1.0</version>\n</project>")
        self.repo.commit(f)
        self.assertRuns([run(self.green)], "lines added or removed")

    def test_a_new_file_runs_everything(self):
        self.repo.commit({"modules/x/pom.xml": pom()})
        self.assertRuns([run(self.green)], "A\tmodules/x/pom.xml".replace("\t", " "))

    def test_a_removed_file_runs_everything(self):
        self.repo.commit({}, remove=["src/main/java/A.java"])
        self.assertRuns([run(self.green)], "D src/main/java/A.java")

    def test_a_version_like_change_in_another_file_runs_everything(self):
        self.repo.commit({"web/client/package.json": '{"version": "1.0.0"}\n'})
        green = self.repo.git("rev-parse", "HEAD")
        self.repo.commit({"web/client/package.json": '{"version": "1.1.0"}\n'})
        self.assertRuns([run(green)], "not a file whose version lines")

    def test_a_change_after_the_green_commit_is_seen_through_a_later_version_commit(self):
        self.repo.commit(dict(base_files(), **{"src/main/java/A.java": JAVA.format(x=3)}))
        self.repo.commit(dict(base_files("1.16.0"), **{"src/main/java/A.java": JAVA.format(x=3)}))
        self.assertRuns([run(self.green)])

    def test_a_run_on_main_or_a_pull_request_branch_is_not_reused(self):
        self.repo.commit(base_files("1.16.0"))
        self.assertRuns([run(self.green, branch="main"), run(self.green, branch="fix/2719-em-start-table")],
                        "no green Build on a release branch or tag")

    def test_merge_queue_and_main_runs_are_never_reused(self):
        self.repo.commit(base_files("1.16.0"))
        self.assertRuns([run(self.green, branch="gh-readonly-queue/main/pr-2760-abc123"), run(self.green, branch="main")],
                        "no green Build on a release branch or tag")

    def test_a_probe_reuses_only_probe_runs(self):
        self.repo.commit(base_files("1.16.0"))
        reused, report = self.decide([run(self.green, branch="ci-probe/2612-a")], pattern="^ci-probe/")
        self.assertIsNotNone(reused, report)
        reused, _ = self.decide([run(self.green, branch="release/learning-1.16.0")], pattern="^ci-probe/")
        self.assertIsNone(reused)

    def test_a_release_push_never_reuses_a_probe_run(self):
        self.repo.commit(base_files("1.16.0"))
        self.assertRuns([run(self.green, branch="ci-probe/2612-a")], "no green Build on a release branch or tag")

    def test_the_ref_pattern_may_only_name_probe_branches(self):
        for bad in ("^release/", ".*", "^main$", "ci-probe/"):
            with self.assertRaises(ValueError, msg=bad):
                self.decide([run(self.green)], pattern=bad)

    def test_release_tags_count(self):
        self.repo.commit(base_files("1.16.0"))
        for tag in ("v4.50.0", "learning-v1.16.0", "plugins-v4.49.0-p2", "mcp-v1.2.3", "web-v1.1.0"):
            reused, report = self.decide([run(self.green, branch=tag)])
            self.assertIsNotNone(reused, tag + ": " + "\n".join(report))

    def test_its_own_run_is_never_reused(self):
        reused, _ = self.decide([run(self.green, rid=999)], self_id="999")
        self.assertIsNone(reused)

    def test_a_green_commit_beyond_the_depth_is_not_reused(self):
        for i in range(3):
            self.repo.commit(base_files("1.16.%d" % i))
        reused, _ = self.decide([run(self.green)], depth=3)
        self.assertIsNone(reused)

    # -------------------------------------------------------------- the command line

    def test_the_command_line_writes_the_run_only_on_a_reuse(self):
        import io
        import json
        out = os.path.join(self.repo.dir, "out.txt")
        self.repo.commit(base_files("1.16.0"))
        for runs, expected in (([run(self.green)], "release_reuse=111\n"), ([], "")):
            open(out, "w").close()
            stdin, sys.stdin = sys.stdin, io.StringIO(json.dumps(runs))
            try:
                rr.main(["--github-output", out])
            finally:
                sys.stdin = stdin
            with open(out) as f:
                self.assertEqual(expected, f.read())

    def test_bad_input_runs_everything(self):
        import io
        out = os.path.join(self.repo.dir, "out.txt")
        open(out, "w").close()
        stdin, sys.stdin = sys.stdin, io.StringIO("not json")
        try:
            self.assertEqual(0, rr.main(["--github-output", out]))
        finally:
            sys.stdin = stdin
        with open(out) as f:
            self.assertEqual("", f.read())


class MaskTest(unittest.TestCase):

    def test_only_the_version_lines_set_versions_writes(self):
        self.assertEqual("\t<version><V></version>", rr.mask("\t<version>1.16.0-SNAPSHOT</version>", "pom.xml"))
        self.assertIsNone(rr.mask("\t<unbbayes.core.release>4.50.0</unbbayes.core.release>", "pom.xml"))
        self.assertIsNone(rr.mask("\t<version>${unbbayes.learning.release}</version>", "pom.xml"))
        self.assertIn("<V>", rr.mask('<plugin id="x" version="1.2.3">', "plugin.xml"))
        self.assertIn("<V>", rr.mask('<library id="x" path="x-1.2.3-SNAPSHOT.jar" type="code"/>', "plugin.xml"))
        self.assertIsNone(rr.mask('<import plugin-id="y" plugin-version="1.0.0"/>', "plugin.xml"))
        self.assertEqual("version=<V>", rr.mask("version=4.51.0", "application.properties"))
        self.assertIsNone(rr.mask("api.version=4.51.0", "application.properties"))

    def test_whose_version_a_pom_line_is(self):
        owners = rr.pom_version_owners(pom())
        self.assertEqual(sorted([("project", "unbbayes.learning"), ("dependency", "unbbayes"), ("dependency", "junit"),
                                 ("plugin", "maven-surefire-plugin")]), sorted(owners.values()))
        modules = rr.read_modules(VERSIONS)
        self.assertEqual({"unbbayes", "unbbayes.learning"}, modules)
        self.assertTrue(rr.written_by_release(("project", "x"), modules))
        self.assertTrue(rr.written_by_release(("parent", "unbbayes"), modules))
        self.assertFalse(rr.written_by_release(("parent", "spring-boot-starter-parent"), modules))
        self.assertFalse(rr.written_by_release(("plugin", "unbbayes"), modules))  # set_versions writes no plugin
        self.assertTrue(rr.library_written_by_release('<library path="unbbayes.learning-1.0.jar"/>', modules))
        self.assertFalse(rr.library_written_by_release('<library path="lib/weka-3.8.6.jar"/>', modules))

    def test_a_commented_out_version_is_no_owner(self):
        text = ("<project>\n<!-- <dependency><artifactId>junit</artifactId>\n<version>1.0</version></dependency> -->\n"
                "<version>2.0</version>\n</project>\n")
        self.assertEqual({3: ("project", None)}, rr.pom_version_owners(text))


class WorkflowTest(unittest.TestCase):
    """build.yml wires the fast path as release_reuse.py's docstring says (#2612)."""

    ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

    def setUp(self):
        with open(os.path.join(self.ROOT, ".github/workflows/build.yml"), encoding="utf-8") as f:
            self.build = f.read()

    def job(self, name):
        start = self.build.index("\n  %s:\n" % name)
        rest = self.build[start + 1:]
        import re
        nxt = re.search(r"\n  [a-z0-9_-]+:\n", rest)
        return rest[:nxt.start()] if nxt else rest

    def test_the_step_runs_only_on_release_pushes_with_a_rollback_switch_and_fails_safe(self):
        compat = self.job("compat")
        self.assertIn("startsWith(github.ref, 'refs/heads/release/') || startsWith(github.ref, 'refs/tags/')", compat)
        step = compat[compat.index("- name: Can this release push reuse a green Build"):]
        self.assertIn("if: github.ref != 'refs/heads/main' && vars.RELEASE_FAST_PATH != 'off'", step)
        self.assertIn("continue-on-error: true", step)
        self.assertIn("--self \"$GITHUB_RUN_ID\"", step)
        self.assertIn("release_reuse: ${{ steps.release.outputs.release_reuse }}", compat)

    def test_probe_branches_reuse_only_probe_runs_and_have_no_trigger_on_main(self):
        on = self.build[:self.build.index("\njobs:")]
        self.assertNotIn("- 'ci-probe/**'", on)  # added by the probe's own commit only (#1589: no double runs on PRs)
        compat = self.job("compat")
        self.assertIn("startsWith(github.ref, 'refs/heads/ci-probe/')", compat)
        self.assertIn("refs/heads/ci-probe/*) probe=(--ref-pattern '^ci-probe/')", compat)
        self.assertIn('"${probe[@]}"', compat)

    def test_the_test_jobs_skip_on_a_reuse(self):
        for name in ("headless", "newer-java", "route", "modules-shard", "modules-shard-mac", "modules", "launchers",
                     "learning-macos"):
            job = self.job(name)
            cond = job[job.index("    if: >-"):job.index("    runs-on:")]
            self.assertIn("needs.compat.outputs.release_reuse == ''", cond, name)
            self.assertIn("compat", job[:job.index("    if:")], name + " needs compat")

    def test_the_guards_and_the_packages_still_run(self):
        build = self.job("build")
        self.assertNotIn("release_reuse", build[build.index("    if:"):build.index("    runs-on:")])
        for step in ("Release notes agree with versions.txt", "Every shipped version has a RELEASE.txt section", "Build"):
            block = build[build.index("- name: %s\n" % step):]
            block = block[:block.index("- name:", 1)]
            self.assertNotIn("release_reuse", block, step)
        for step in ("Build the class-timeout agent", "Test"):
            block = build[build.index("- name: %s\n" % step):]
            self.assertIn("needs.compat.outputs.release_reuse == ''", block[:block.index("\n      - ", 1)], step)
        self.assertNotIn("release_reuse", self.job("plugins"))


if __name__ == "__main__":
    unittest.main()

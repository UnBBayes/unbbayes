"""Tests for release_checks.py (#3279): shallow checkouts of a small origin, as in CI, with a stand-in for ``gh``.

The branches here have an old copy of each check that always fails, so a green run used main's.
"""
import json
import os
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import release_checks as rc  # noqa: E402

SCRIPTS = ("release_checks.py", "set_versions.py", "check_version_steps.py", "fragments.py")
MEBN, LEARNING = "unbbayes.prs.mebn", "unbbayes.learning"
PIN = "tools/release/checks-commit.txt"
MEBN_NOTES = "modules/mebn/RELEASE.txt"

#: Every command line with which a release branch's own release_checks.py has started main's. A branch keeps its copy for
#: ever, so never change or remove one: add the new form.
STARTED_BY_BRANCHES = (
    "tree --here --root {root} --target {target} --repo UnBBayes/unbbayes",
    "pull-request --here --root {root} --target {target} --repo UnBBayes/unbbayes",
    "pull-request --here --root {root} --target {target} --repo UnBBayes/unbbayes --base HEAD^1",
)

#: answers what the checks ask of GitHub from $GH_DATA/releases.json ({tag: [published, asset ...]}) and from the origin
GH = """#!%s
import json, os, re, subprocess, sys
data, origin, args = os.environ["GH_DATA"], os.environ["GH_ORIGIN"], sys.argv[1:]
releases = json.load(open(data))
def git(*a):
    return subprocess.run(["git", "-C", origin, *a], capture_output=True, text=True)
if args[:2] == ["release", "view"]:
    if args[2] not in releases:
        sys.exit("release not found")
    print("\\n".join(releases[args[2]][1:]))
elif args[1] == "--paginate":
    for tag, (when, *assets) in releases.items():
        for asset in assets:
            print(tag, when, asset)
else:
    ref = re.fullmatch(r"repos/UnBBayes/unbbayes/compare/main\\.\\.\\.(.+)\\?per_page=1", args[1])[1]
    base = git("merge-base", "main", ref).stdout.strip()
    if not base:
        sys.exit("HTTP 404")
    head = git("rev-parse", ref + "^{commit}").stdout.strip()
    print(base if "merge_base" in args[-1] else "behind" if base == head else "diverged")
""" % sys.executable


def pom(artifact, version):
    return f"<project><artifactId>{artifact}</artifactId><version>{version}</version></project>\n"


def notes(title, *versions):
    return "\n".join(f"{title} VERSION {v}\n-----------------\nBUG LIST\n1\t8\t\tFixed in {v}.\n" for v in versions)


class ReleaseChecksTest(unittest.TestCase):

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.tmp = Path(tmp.name).resolve()
        self.origin, self.clock, self.releases = self.tmp / "origin", 1_700_000_000, {}
        self.origin.mkdir()
        (self.tmp / "bin").mkdir()
        (self.tmp / "bin" / "gh").write_text(GH)
        (self.tmp / "bin" / "gh").chmod(0o755)
        self.git("init", "-q", "-b", "main")
        # v4.50.0 with MEBN 1.23.1 and Learning 0.1.0, before there were fragments
        for script in SCRIPTS:
            self.write(f"tools/release/{script}", (HERE / script).read_text(encoding="utf-8"))
        self.versions("4.50.0", "1.23.1", "0.1.0")
        self.write("RELEASE.txt", notes("UNBBAYES", "4.50.0"))
        self.write(MEBN_NOTES, notes("UNBBAYES PLUGIN - MEBN", "1.23.1"))
        self.write("modules/learning/RELEASE.txt", notes("UNBBAYES PLUGIN - LEARNING", "0.1.0"))
        self.commit("4.50.0")
        self.release("v4.50.0", "unbbayes-4.50.0.zip", f"{MEBN}-1.23.1-dist.zip", f"{LEARNING}-0.1.0-dist.zip")

    # ---- helpers

    def git(self, *args, cwd=None):
        self.clock += 60
        env = dict(os.environ, GIT_AUTHOR_DATE=f"{self.clock} +0000", GIT_COMMITTER_DATE=f"{self.clock} +0000",
                   GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM="1")
        return subprocess.run(["git", "-C", str(cwd or self.origin), "-c", "user.name=t", "-c", "user.email=t@example.org", *args],
                              check=True, capture_output=True, text=True, env=env).stdout.strip()

    def write(self, path, text):
        (self.origin / path).parent.mkdir(parents=True, exist_ok=True)
        (self.origin / path).write_text(text, encoding="utf-8")

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-q", "--allow-empty", "-m", message)
        return self.git("rev-parse", "HEAD")

    def release(self, tag, *assets):
        self.git("tag", tag)
        self.releases[tag] = [f"2026-12-{10 + len(self.releases)}T00:00:00Z", *assets]

    def versions(self, core, mebn, learning, suffix=""):
        self.write("tools/release/versions.txt", f"unbbayes {core}\n{MEBN} {mebn}\n{LEARNING} {learning}\n")
        for path, artifact, version in (("pom.xml", "unbbayes", core), ("modules/mebn/pom.xml", MEBN, mebn),
                                        ("modules/learning/pom.xml", LEARNING, learning)):
            self.write(path, pom(artifact, version + suffix))

    def cut(self, branch):
        """Cut ``branch`` from main, with an old copy of each check."""
        self.git("checkout", "-q", "-b", branch)
        for script in SCRIPTS[1:]:
            self.write(f"tools/release/{script}", "raise SystemExit('the old copy ran')\n")
        self.commit("the scripts of the cut")

    def core_4_51(self):
        """Main gets fragments, and v4.51.0 with new notes."""
        self.git("checkout", "-q", "main")
        self.versions("4.51.0", "1.23.1", "0.1.0")
        self.write("RELEASE.txt", notes("UNBBAYES", "4.51.0", "4.50.0"))
        self.write("release-notes/names.tsv", f"{MEBN}\tMEBN\n{LEARNING}\tLearning\n")
        self.commit("4.51.0")
        self.release("v4.51.0", "unbbayes-4.51.0.zip")

    def checkout(self, ref, base=None):
        """A checkout like CI's: ``ref`` at depth 1, or with ``base`` a pull request's merge commit and its parent."""
        folder = self.tmp / f"checkout-{self.clock}"
        folder.mkdir()
        self.git("init", "-q", cwd=folder)
        self.git("remote", "add", "origin", self.origin.as_uri(), cwd=folder)
        self.git("fetch", "-q", "--no-tags", "--depth=2" if base else "--depth=1", "origin", ref, cwd=folder)
        self.git("checkout", "-q", "FETCH_HEAD", cwd=folder)
        return folder

    def run_checks(self, folder, *args, script=None, ci="true"):
        """``(exit code, output)`` of release_checks.py in ``folder``, with none of the variables of the CI run around it.
        ``ci``: GITHUB_ACTIONS, empty for a run by hand."""
        data = self.tmp / "releases.json"
        data.write_text(json.dumps(self.releases))
        env = {k: v for k, v in os.environ.items() if not k.startswith("GITHUB_")}
        env.update(GH_DATA=str(data), GH_ORIGIN=str(self.origin), PATH=f"{self.tmp / 'bin'}{os.pathsep}{env['PATH']}",
                   GITHUB_ACTIONS=ci, GITHUB_STEP_SUMMARY=str(self.tmp / "summary.md"))
        done = subprocess.run([sys.executable, str(script or folder / "tools/release/release_checks.py"), *args], cwd=str(folder),
                              env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        return done.returncode, done.stdout

    def both(self, branch):
        """The results of ``tree`` on a push to ``branch`` and of ``pull-request`` for its newest commit."""
        return (self.run_checks(self.checkout(branch), "tree", "--target", f"refs/heads/{branch}"),
                self.run_checks(self.checkout(branch, base=True), "pull-request", "--target", branch, "--base", "HEAD^1"))

    def assert_passes(self, *results):
        for code, out in results:
            self.assertEqual(0, code, out)
            self.assertNotIn("old copy", out)

    # ---- the two releases of #3279

    def test_mcp_1_3_0_cut_before_a_core_release_and_checked_after_it(self):
        self.cut("release/mcp-1.3.0")
        self.core_4_51()
        results = self.both("release/mcp-1.3.0")
        self.assert_passes(*results)
        for _, out in results:
            self.assertIn(f"Release checks from main at {self.git('rev-parse', 'main')}\n", out)
            self.assertIn("no fragments in this tree", out)
        self.assertIn("all 6 passed", results[0][1])
        self.assertIn("all 3 passed", results[1][1])
        # its tag, too
        self.git("tag", "mcp-v1.3.0", "release/mcp-1.3.0")
        self.assert_passes(self.run_checks(self.checkout("refs/tags/mcp-v1.3.0"), "tree", "--target", "refs/tags/mcp-v1.3.0"))

    def test_mebn_1_23_2_is_not_asked_for_the_notes_of_another_product(self):
        # versions.txt named Learning's next patch, which had no section yet when MEBN was cut
        self.versions("4.50.0", "1.23.2", "0.1.1")
        self.write(MEBN_NOTES, notes("UNBBAYES PLUGIN - MEBN", "1.23.2", "1.23.1"))
        self.commit("next versions")
        self.cut("release/mebn-1.23.2")
        self.core_4_51()
        self.assert_passes(*self.both("release/mebn-1.23.2"))
        # its own section is still asked for
        self.git("checkout", "-q", "release/mebn-1.23.2")
        self.write(MEBN_NOTES, notes("UNBBAYES PLUGIN - MEBN", "1.23.1"))
        self.commit("no section")
        code, out = self.both("release/mebn-1.23.2")[0]
        self.assertEqual(1, code)
        self.assertIn("modules/mebn/RELEASE.txt: no section for unbbayes.prs.mebn 1.23.2", out)
        self.assertNotIn("unbbayes.learning", out)

    def test_real_faults_on_the_branch_still_fail_and_each_is_named(self):
        self.cut("release/mebn-1.23.2")
        self.core_4_51()
        self.git("checkout", "-q", "release/mebn-1.23.2")
        self.versions("4.50.0", "1.24.1", "0.1.0")                                                        # two steps
        self.write(MEBN_NOTES, notes("UNBBAYES PLUGIN - MEBN", "1.23.1").replace("Fixed", "Repaired"))    # a released section
        self.write("modules/mebn/pom.xml", pom(MEBN, "1.23.2"))
        self.commit("faults")
        (code, tree), (pr_code, pull_request) = self.both("release/mebn-1.23.2")
        self.assertEqual((1, 1), (code, pr_code))
        self.assertIn("release checks (tree): failed: notes, poms, frozen notes, shipped notes\n", tree)
        self.assertIn("release checks (pull-request): failed: version steps, frozen notes\n", pull_request)

    def test_a_module_built_with_another_core_fails_a_core_release(self):
        # #4168: Maven's release profile replaces the property, so only this check sees it
        self.core_4_51()
        self.cut("release/4.51.0")
        learning = pom(LEARNING, "0.1.0").replace("</project>", "<properties><unbbayes.core.version>{}</unbbayes.core.version>"
                                                                "</properties></project>")
        for core, expected in (("4.51.0-SNAPSHOT", 1), ("4.50.0", 1), ("4.51.0", 0)):
            self.write("modules/learning/pom.xml", learning.format(core))
            self.commit(core)
            code, out = self.both("release/4.51.0")[0]
            self.assertEqual(expected, code, out)
            if expected:
                self.assertIn(f"modules/learning/pom.xml: unbbayes.core.version is {core}", out)
                self.assertIn("failed: core version\n", out)

    def test_a_fragment_without_names_fails_on_a_release_too(self):
        self.cut("release/mcp-1.3.0")
        self.write(f"release-notes/{MEBN}/12.fix.md", "A fix.\n")
        self.commit("a fragment")
        code, out = self.both("release/mcp-1.3.0")[0]
        self.assertEqual(1, code)
        self.assertIn("release-notes/names.tsv is missing", out)

    # ---- whose scripts run

    def test_main_and_pull_requests_into_it_run_the_checks_of_the_tree(self):
        self.core_4_51()
        self.git("checkout", "-q", "-b", "work")
        self.write("tools/release/fragments.py", "raise SystemExit('the copy of this change ran')\n")
        self.commit("a change to a check")
        for target in ("main", "refs/heads/main"):
            code, out = self.run_checks(self.checkout("work"), "tree", "--target", target)
            self.assertEqual(1, code)
            self.assertIn("the copy of this change ran", out)
            self.assertNotIn("from main at", out)
            self.assertNotIn("shipped notes", out)
        # a push to main has no base: only the version steps
        code, out = self.run_checks(self.checkout("work"), "pull-request", "--target", "refs/heads/main")
        self.assertEqual(0, code, out)
        self.assertIn("all 1 passed", out)

    def test_a_cut_stops_no_other_change_into_main(self):
        # #4110: the branch has MEBN 1.23.2, and main says 1.23.1 as before
        self.git("checkout", "-q", "-b", "release/mebn-1.23.2")
        self.write("modules/mebn/pom.xml", pom(MEBN, "1.23.2"))
        self.commit("1.23.2")
        self.git("checkout", "-q", "main")
        self.git("checkout", "-q", "-b", "work")
        self.commit("another change")
        folder = self.checkout("work", base=True)
        code, out = self.run_checks(folder, "pull-request", "--target", "main", "--steps-base", "HEAD^1")
        self.assertEqual(0, code, out)
        self.assertIn("::warning", out)
        self.assertEqual(1, self.run_checks(folder, "pull-request", "--target", "refs/heads/main")[0])

    def test_names_missing_on_main_fails(self):
        code, out = self.run_checks(self.checkout("main"), "tree", "--target", "refs/heads/main")
        self.assertEqual(1, code)
        self.assertIn("release-notes/names.tsv is missing", out)
        self.assertIn("failed: fragments\n", out)

    def test_running_it_again_fetches_main_again(self):
        self.cut("release/mcp-1.3.0")
        self.git("checkout", "-q", "main")
        good = (self.origin / "tools/release/fragments.py").read_text(encoding="utf-8")
        self.write("tools/release/fragments.py", "raise SystemExit('a mistake on main')\n")
        broken = self.commit("a mistake")
        folder = self.checkout("release/mcp-1.3.0")
        code, out = self.run_checks(folder, "tree", "--target", "refs/heads/release/mcp-1.3.0")
        self.assertEqual(1, code)
        self.assertIn(f"from main at {broken}", out)
        self.write("tools/release/fragments.py", good)
        fixed = self.commit("main is fixed")
        code, out = self.run_checks(folder, "tree", "--target", "refs/heads/release/mcp-1.3.0")
        self.assertEqual(0, code, out)
        self.assertIn(f"from main at {fixed}", out)

    def test_it_fails_when_main_cannot_be_fetched(self):
        self.cut("release/mcp-1.3.0")
        folder = self.checkout("release/mcp-1.3.0")
        self.git("remote", "set-url", "origin", (self.tmp / "gone").as_uri(), cwd=folder)
        for command in ("tree", "pull-request"):
            code, out = self.run_checks(folder, command, "--target", "release/mcp-1.3.0")
            self.assertEqual(1, code)
            self.assertIn("::error title=Release checks::git fetch", out)
            self.assertNotIn("---", out)       # no check ran, the old copies included

    def test_a_run_by_hand_cuts_no_history(self):
        # neither in a full clone nor in one where someone fetched a commit with --depth 1, which makes git call it shallow
        self.cut("release/mcp-1.3.0")
        self.git("tag", "mcp-v1.3.0")
        self.core_4_51()
        self.git("checkout", "-q", "--orphan", "other")
        self.commit("other")
        self.commit("other, again")
        folder = self.tmp / "clone"
        self.git("clone", "-q", "--branch", "release/mcp-1.3.0", self.origin.as_uri(), str(folder))
        refs = ("origin/main", "origin/release/mcp-1.3.0", "mcp-v1.3.0", "v4.51.0")
        before = [self.git("rev-list", "--count", ref, cwd=folder) for ref in refs]
        for shallow in ("false", "true"):
            self.assertEqual(shallow, self.git("rev-parse", "--is-shallow-repository", cwd=folder))
            for command in ("tree", "pull-request"):
                self.assert_passes(self.run_checks(folder, command, "--target", "release/mcp-1.3.0", ci=""))
            self.assertEqual(before, [self.git("rev-list", "--count", ref, cwd=folder) for ref in refs])
            self.git("update-ref", "-d", "refs/remotes/origin/other", cwd=folder)
            self.git("fetch", "-q", "--depth=1", "origin", self.git("rev-parse", "other~1"), cwd=folder)

    # ---- the pin

    def pinned(self, text):
        """The result of ``tree`` on a release branch with ``text`` as its pin."""
        self.git("checkout", "-q", "release/mcp-1.3.0")
        self.write(PIN, text)
        self.commit("pin")
        return self.run_checks(self.checkout("release/mcp-1.3.0"), "tree", "--target", "refs/heads/release/mcp-1.3.0")

    def test_a_pin_holds_the_branch_at_a_commit_of_main_and_says_so(self):
        self.cut("release/mcp-1.3.0")
        good = self.git("rev-parse", "main")
        self.git("checkout", "-q", "main")
        self.write("tools/release/fragments.py", "raise SystemExit('a mistake on main')\n")
        self.commit("a mistake")
        code, out = self.pinned(f"{good}\n#9999 refuses every release\n")
        self.assertEqual(0, code, out)
        line = f"The release checks are pinned to {good}: #9999 refuses every release"
        self.assertIn(f"Release checks from main at {good}\n", out)
        self.assertIn(f"::warning file={PIN}::{line}\n", out)
        self.assertIn(line, (self.tmp / "summary.md").read_text())

    def test_a_pin_must_be_on_main(self):
        self.cut("release/mcp-1.3.0")
        for commit, words in ((self.git("rev-parse", "release/mcp-1.3.0"), "isn't a commit of main"), ("0" * 40, "can't ask GitHub")):
            code, out = self.pinned(f"{commit}\nmy own checks\n")
            self.assertEqual(1, code)
            self.assertIn(words, out)
            self.assertNotIn("---", out)       # no check ran

    def test_a_pin_has_a_commit_and_a_reason(self):
        self.assertIsNone(rc.read_pin(self.origin))
        self.write(PIN, "a" * 40 + "\n\n  the reason \n")
        self.assertEqual(("a" * 40, "the reason"), rc.read_pin(self.origin))
        for text in ("", "a" * 40 + "\n", "main\nthe newest\n", "a" * 9 + "\ntoo short\n", "a" * 40 + "\none\ntwo\n"):
            self.write(PIN, text)
            with self.assertRaisesRegex(rc.Stop, "expected two lines"):
                rc.read_pin(self.origin)

    def test_a_pin_is_refused_outside_a_release(self):
        self.core_4_51()
        self.write(PIN, self.git("rev-parse", "main") + "\nit came with a merge\n")
        self.commit("a merge")
        code, out = self.run_checks(self.checkout("main"), "tree", "--target", "refs/heads/main")
        self.assertEqual(1, code)
        self.assertIn("belongs to a release branch only; delete it here", out)

    # ---- what branches rely on

    def test_main_accepts_every_command_line_that_branches_use(self):
        self.cut("release/mcp-1.3.0")
        self.core_4_51()
        for line in STARTED_BY_BRANCHES:
            folder = self.checkout("release/mcp-1.3.0", base=True)
            args = line.format(root=folder, target="release/mcp-1.3.0").split()
            self.assert_passes(self.run_checks(folder, *args, script=HERE / "release_checks.py"))

    def test_the_list_has_the_command_line_of_today(self):
        self.cut("release/mcp-1.3.0")
        self.git("checkout", "-q", "main")
        self.write("tools/release/release_checks.py", "import sys\nprint('started with', *sys.argv[1:])\n")
        self.commit("show the command line")
        for args in (["tree"], ["pull-request"], ["pull-request", "--base", "HEAD^1"]):
            folder = self.checkout("release/mcp-1.3.0")
            _, out = self.run_checks(folder, args[0], "--target", "release/mcp-1.3.0", *args[1:])
            used = re.search(r"started with (.*)", out)[1].replace(str(folder), "{root}").replace("release/mcp-1.3.0", "{target}")
            self.assertIn(used, STARTED_BY_BRANCHES, "a new command line: add it to STARTED_BY_BRANCHES, and keep the others")

    def test_targets(self):
        for target in ("release/4.52.0", "refs/heads/release/mebn-1.24.0", "refs/tags/v4.52.0", "refs/tags/learning-v0.3.0-rc1"):
            self.assertTrue(rc.on_release(target), target)
        for target in ("main", "refs/heads/main", "fix/release/x", "refs/heads/fix/release/x", "release/", ""):
            self.assertFalse(rc.on_release(target), target)


if __name__ == "__main__":
    unittest.main()

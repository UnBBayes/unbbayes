"""Pins the pull_request path filters of the Web, MCP tests and Python workflows (#1566).

Run: python3 tools/ci/test_workflow_paths.py

These three workflows are not required checks, so a PR may skip them when it cannot affect them. The
filters are written as "everything (**) except what is known to be unrelated" (a pattern with ! removes
files), so a file nobody classified still runs them. Here, GitHub's matching is re-implemented
(patterns in order, ``*`` stops at ``/``, ``**`` does not, a later ``!`` pattern removes) and the
decisions below are pinned. A workflow runs when ANY changed file of the PR matches.
"""
import re
import sys
import unittest
from pathlib import Path

WORKFLOWS = Path(__file__).resolve().parents[2] / ".github" / "workflows"


def section_items(text, header, key, indent):
    """The ``- 'x'`` items under ``<header>:`` ... ``<key>:`` of a workflow's ``on:`` block."""
    lines = text.splitlines()
    out, state = [], 0
    for line in lines:
        if state == 0 and re.match(r"^  %s:\s*$" % header, line):
            state = 1
        elif state == 1 and re.match(r"^  \S", line):
            break
        elif state == 1 and re.match(r"^    %s:\s*$" % key, line):
            state = 2
        elif state == 2:
            if re.match(r"^\s*#", line):
                continue
            m = re.match(r"^      - '([^']+)'\s*(#.*)?$", line)
            if not m:
                break
            out.append(m.group(1))
    return out


def on_section_lines(name):
    return (WORKFLOWS / name).read_text()


def glob_to_re(pattern):
    out, i = "", 0
    while i < len(pattern):
        if pattern.startswith("**/", i):
            out += "(?:.*/)?"
            i += 3
        elif pattern.startswith("**", i):
            out += ".*"
            i += 2
        elif pattern[i] == "*":
            out += "[^/]*"
            i += 1
        elif pattern[i] == "?":
            out += "[^/]"
            i += 1
        else:
            out += re.escape(pattern[i])
            i += 1
    return re.compile("^" + out + "$")


def matches(patterns, path):
    matched = False
    for p in patterns:
        negative = p.startswith("!")
        if glob_to_re(p[1:] if negative else p).match(path):
            matched = not negative
    return matched


def pr_patterns(workflow):
    """The list a PR is matched against. Web's PR trigger has no paths filter, so it always reports
    (#1733); its ``changes`` job applies the push list to the PR's files (tools/ci/web_gate.py)."""
    trigger = "push" if workflow == WEB else "pull_request"
    return section_items(on_section_lines(workflow), trigger, "paths", 6)


def runs(workflow, files):
    patterns = pr_patterns(workflow)
    assert patterns, workflow + " has no pull_request paths"
    return any(matches(patterns, f) for f in files)


WEB, MCP, PY = "web.yml", "mcp-tests.yml", "python.yml"
# python.yml is the full matrix (11 jobs); python-quick.yml is the same tests on one Python (#1583).
# "Python runs" below means either one does.
PY_FULL, PY_QUICK = PY, "python-quick.yml"


def python_runs(files):
    return runs(PY_FULL, files) or runs(PY_QUICK, files)


class PathFilterTest(unittest.TestCase):
    def check(self, files, web, mcp, py):
        got = (runs(WEB, files), runs(MCP, files), python_runs(files))
        self.assertEqual((web, mcp, py), got, "files %s: web, mcp, python" % files)

    def test_the_python_tutorial_runs_the_full_python_matrix_and_other_docs_do_not(self):
        # tests/test_tutorial.py runs the tutorial's code (#1965)
        for page in ("docs/tutorials/python.md", "docs/pt/tutorial-python.md"):
            self.assertTrue(runs(PY_FULL, [page]), page)
        self.assertFalse(runs(PY_FULL, ["docs/tutorials/mcp.md"]))

    def test_docs_only_runs_none_of_them(self):
        self.check(["docs/user-guide/index.md"], False, False, False)
        self.check(["docs/pt/editor-web.md", "README.md", "CHANGELOG.md"], False, False, False)

    def test_one_doc_the_mcp_tests_read_still_runs_them(self):
        self.check(["docs/design/mcp-server.md"], False, True, False)
        # LearningIT runs the calls of the tutorial's learning step (#736)
        self.check(["docs/tutorials/mcp.md"], False, True, False)
        self.check(["docs/pt/tutorial-mcp.md"], False, True, False)
        self.check(["docs/assets/mcp-tutorial/learning/trains.csv"], False, True, False)
        # demo_expert_data.py runs the calls of the worked example and compares its numbers (#1010)
        self.check(["docs/tutorials/mcp-expert-data.md"], False, True, False)
        self.check(["docs/pt/tutorial-mcp-especialista-dados.md"], False, True, False)
        self.check(["docs/assets/mcp-tutorial/expert-data/expert.net"], False, True, False)

    def test_core_source_runs_web_and_mcp_not_python(self):
        self.check(["src/main/java/unbbayes/prs/bn/ProbabilisticNetwork.java"], True, True, False)
        self.check(["src/main/resources/x.properties"], True, True, False)
        self.check(["src/test/java/unbbayes/prs/bn/FooTest.java"], True, True, False)

    def test_the_parity_runner_the_python_tests_read_runs_python(self):
        self.check(["src/test/java/unbbayes/parity/ParityCorpus.java"], True, True, True)

    def test_web_only_runs_web_only(self):
        self.check(["web/client/src/App.tsx"], True, False, False)
        self.check(["web/server/src/main/java/unbbayes/web/X.java"], True, False, False)

    def test_mcp_only_runs_mcp_and_web_which_embeds_it(self):
        self.check(["mcp/src/main/java/unbbayes/mcp/X.java"], True, True, False)

    def test_python_only_runs_python_only(self):
        self.check(["python/src/unbbayes/x.py"], False, False, True)
        self.check(["testdata/triangulation/a.txt"], False, False, True)

    def test_the_parity_cases_run_python_and_web_which_both_test_against_them(self):
        self.check(["testdata/parity/cases/a.json"], True, False, True)  # web: ParityCorpusRestTest

    def test_build_files_and_shared_actions_run_everything(self):
        for f in ["pom.xml", ".github/actions/maven-setup/action.yml",
                  "lib/repository/a/b.jar", "tools/ci/select_jobs.py"]:
            with self.subTest(f):
                got = (runs(WEB, [f]), runs(MCP, [f]), python_runs([f]))
                if f.startswith("lib/"):
                    self.assertEqual((True, True, False), got)  # the repo builds against lib/; python never
                else:
                    self.assertEqual((True, True, True), got)

    def test_a_project_pom_runs_its_own_workflow_and_what_embeds_it(self):
        self.check(["web/server/pom.xml"], True, False, False)
        self.check(["mcp/pom.xml"], True, True, False)

    def test_modules_and_plugins_are_not_read_by_these_three(self):
        self.check(["modules/x/pom.xml", "plugins/y/src/main/java/A.java"], False, False, False)

    def test_examples_run_all_three(self):
        self.check(["examples/bn/net/asia.net"], True, True, True)

    def test_an_unknown_path_runs_everything(self):
        self.check(["brand-new-folder/file.txt"], True, True, True)
        self.check(["Makefile"], True, True, True)

    def test_notes_mockups_and_docs_tools_run_none_of_them(self):
        # none of the three projects can read these (#3341); CannotReadTest below checks that it stays so
        for f in ("release-notes/unbbayes.prs.mebn/1.fixed.md", "RELEASE.txt", "mkdocs.yml", "src/changes/changes.xml",
                  "tools/checks/a.py", "tools/design-mockups/a.html", "tools/docs/a.py", "tools/docs-screenshots/A.java",
                  "tools/gallery/a.py", "tools/mkdocs/a.py", "tools/plugin-check/a.sh", "tools/release/versions.txt",
                  "tools/release/fragments.py", "tools/ci/test_select_jobs.py"):
            with self.subTest(f):
                self.check([f], False, False, False)

    def test_a_workflow_file_runs_its_own_workflow_only(self):
        self.check([".github/workflows/web.yml"], True, False, False)
        self.check([".github/workflows/mcp-tests.yml"], False, True, False)
        self.check([".github/workflows/python-quick.yml"], False, False, True)
        self.check([".github/workflows/python.yml"], False, False, True)
        self.check([".github/workflows/build.yml"], False, False, False)

    def test_the_release_scripts_these_workflows_call_still_run_them(self):
        self.check(["tools/release/web/install-pinned.sh"], True, True, True)
        self.check(["tools/release/central/pom-version.sh"], True, True, True)

    def test_files_outside_web_that_its_server_tests_read_run_web(self):
        self.assertTrue(runs(WEB, ["deploy/cloudrun/service.yaml"]))  # PublicInstanceApiV1OffTest
        self.assertTrue(runs(WEB, ["docs/design/rest-v1.md"]))  # ErrorCodesDocTest

    def test_a_mixed_pr_runs_what_any_file_needs(self):
        self.check(["docs/a.md", "web/client/src/App.tsx"], True, False, False)
        self.check(["docs/a.md", "python/src/x.py", "web/README.md"], True, False, True)

    def test_push_uses_the_same_list_as_a_pr_and_tags_are_unfiltered(self):
        for name in (WEB, MCP, PY_QUICK):
            text = on_section_lines(name)
            self.assertIn("    branches: [main, 'release/**', '!release/**-commit']\n    tags: ['**']\n", text, name)
            self.assertEqual(pr_patterns(name), section_items(text, "push", "paths", 6), name)

    def test_web_prs_always_start_the_workflow_and_its_changes_job_applies_the_push_list(self):
        # a required check must report on every PR (#1733): no paths filter on Web's PR trigger
        self.assertEqual([], section_items(on_section_lines(WEB), "pull_request", "paths", 6))
        sys.path.insert(0, str(Path(__file__).resolve().parent))
        import web_gate

        self.assertEqual(pr_patterns(WEB), web_gate.web_patterns())
        for files in (["docs/a.md"], ["web/client/src/App.tsx"], ["python/x.py", "README.md"], ["new/file"]):
            self.assertEqual(runs(WEB, files), web_gate.affected(files, web_gate.web_patterns()), files)

    def test_a_push_to_main_with_only_docs_skips_and_a_core_push_runs_web(self):
        for name, docs_runs in ((WEB, False), (MCP, False), (PY_FULL, False), (PY_QUICK, False)):
            patterns = section_items(on_section_lines(name), "push", "paths", 6)
            self.assertEqual(docs_runs, any(matches(patterns, f) for f in ["docs/a.md"]), name)
        web = section_items(on_section_lines(WEB), "push", "paths", 6)
        self.assertTrue(any(matches(web, f) for f in ["src/main/java/unbbayes/A.java"]))

    def test_release_pr_branches_are_not_push_branches(self):
        for name in (WEB, MCP, PY_FULL, PY_QUICK):
            self.assertIn("'!release/**-commit'", on_section_lines(name), name)

    def test_every_filter_starts_with_everything(self):
        for name in (WEB, MCP, PY_FULL, PY_QUICK):
            self.assertEqual("**", pr_patterns(name)[0], name)


class CannotReadTest(unittest.TestCase):
    """The files the lists leave out are not named by the code, tests and scripts of these workflows (#3341).

    A hit means that a change to such a file could break the workflow without starting it: take the file off the
    lists, or list the one file again after them (as docs/design/rest-v1.md).
    """

    REPO = Path(__file__).resolve().parents[2]
    LEFT_OUT = re.compile(
        r"release-notes/|RELEASE\.txt|mkdocs\.yml|src/changes|versions\.txt"
        r"|tools/(?:checks|design-mockups|docs|docs-screenshots|gallery|mkdocs|plugin-check)/|tools/release/[\w-]+\.\w+")
    READERS = ("web/server/src", "web/server/pom.xml", "web/client/src", "web/client/e2e", "web/client/package.json",
               "web/Dockerfile", "mcp/src", "mcp/pom.xml", "python/src", "python/tests", "python/pyproject.toml",
               "tools/release/web", "tools/release/central/pom-version.sh", "tools/ci/pull-image.sh",
               "tools/ci/hub-pulls.sh", "tools/ci/drop-own-jars.sh", ".github/actions")
    TEXT = {".java", ".ts", ".tsx", ".js", ".mjs", ".json", ".xml", ".py", ".toml", ".sh", ".yml", ".properties", ""}
    COMMENT = re.compile(r"^\s*(?:#|//|/?\*|<!--)")

    def test_no_reader_names_a_file_that_was_left_out(self):
        hits, seen = [], 0
        for reader in self.READERS:
            top = self.REPO / reader
            self.assertTrue(top.exists(), reader)
            for f in [top] if top.is_file() else sorted(top.rglob("*")):
                if not f.is_file() or f.suffix not in self.TEXT or "node_modules" in f.parts:
                    continue
                seen += 1
                for n, line in enumerate(f.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
                    if self.LEFT_OUT.search(line) and not self.COMMENT.match(line):
                        hits.append("%s:%d: %s" % (f.relative_to(self.REPO), n, line.strip()[:120]))
        self.assertGreater(seen, 300)
        self.assertEqual([], hits)

    def test_the_check_sees_a_path(self):
        self.assertTrue(self.LEFT_OUT.search('new File("../../release-notes/names.tsv")'))
        self.assertTrue(self.LEFT_OUT.search("sh tools/release/check_latest.py"))
        self.assertFalse(self.LEFT_OUT.search("sh tools/release/web/install-pinned.sh"))


def on_block(text):
    """The lines of a workflow's top-level ``on:`` block (comments dropped)."""
    out, inside = [], False
    for line in text.splitlines():
        if re.match(r"^on:\s*$", line):
            inside = True
        elif inside and re.match(r"^\S", line) and not line.startswith("#"):
            break
        elif inside and not line.lstrip().startswith("#"):
            out.append(line)
    return out


def trigger_lines(text, event):
    """The lines under ``  <event>:`` in the ``on:`` block, or None if the workflow has no such trigger."""
    lines, found, out = on_block(text), False, []
    for line in lines:
        if re.match(r"^  %s:\s*$" % event, line):
            found = True
        elif found and re.match(r"^  \S", line):
            break
        elif found:
            out.append(line)
    return out if found else None


def push_branches(push):
    """The ``branches:`` patterns of a push trigger, inline (``[a, b]``) or one ``- a`` per line."""
    out, inside = [], False
    for line in push:
        m = re.match(r"^    branches:\s*\[(.*)\]\s*$", line)
        if m:
            return [b.strip().strip("'\"") for b in m.group(1).split(",")]
        if re.match(r"^    branches:\s*$", line):
            inside = True
        elif inside:
            item = re.match(r"^      - (.+?)\s*$", line)
            if not item:
                break
            out.append(item.group(1).strip("'\""))
    return out


ALL_WORKFLOWS = sorted(p.name for p in WORKFLOWS.glob("*.yml"))


class NoDoubleRunTest(unittest.TestCase):
    """A push to a PR branch runs each workflow once, from its pull_request trigger (#1589).

    A ``push`` trigger without a branch filter (or with ``branches-ignore``) also fires on PR branches,
    so every push to a PR ran the workflow twice, and a branch with no PR ran it at all.
    """

    def test_a_workflow_with_a_pr_trigger_pushes_only_on_main_and_release_branches(self):
        for name in ALL_WORKFLOWS:
            text = on_section_lines(name)
            push = trigger_lines(text, "push")
            if trigger_lines(text, "pull_request") is None or push is None:
                continue
            body = "\n".join(push)
            self.assertNotIn("branches-ignore", body, name)
            branches = push_branches(push)
            self.assertTrue(branches, name + ": push has no branches filter, so it runs on PR branches too")
            for branch in branches:
                self.assertTrue(branch in ("main", "release/**") or branch.startswith("!"), name + ": " + branch)

    def test_no_job_skips_prs_from_this_repository(self):
        # That condition assumed a push run on the PR branch; without one, such a PR would run nothing.
        for name in ALL_WORKFLOWS:
            self.assertNotIn("head.repo.full_name != github.repository", on_section_lines(name), name)

    def test_the_job_selection_dry_run_runs_on_prs_only(self):
        text = on_section_lines("ci-select-dry-run.yml")
        self.assertIsNotNone(trigger_lines(text, "pull_request"))
        self.assertIsNone(trigger_lines(text, "push"))

    def test_tag_pushes_still_run_the_release_checks(self):
        # Tags were never path-filtered, so these ran on every tag push before; they still do.
        for name in ("docs.yml", "maven-central-dry-run.yml", "mcp-packages.yml"):
            self.assertIn("    tags: ['**']", trigger_lines(on_section_lines(name), "push"), name)


class PythonMatrixTest(unittest.TestCase):
    """Which Python workflow a change runs: the full matrix (11 jobs), the one-version job, or neither (#1583)."""

    def which(self, files):
        return (runs(PY_FULL, files), runs(PY_QUICK, files))

    def test_the_package_runs_the_full_matrix_only(self):
        self.assertEqual((True, False), self.which(["python/src/unbbayes/x.py"]))
        self.assertEqual((True, False), self.which(["python/pyproject.toml", "python/uv.lock"]))

    def test_the_python_workflows_run_the_full_matrix(self):
        self.assertEqual((True, False), self.which([".github/workflows/python.yml"]))
        # a change to the quick workflow runs it as well, so its own job is tested
        self.assertEqual((True, True), self.which([".github/workflows/python-quick.yml"]))

    def test_what_only_feeds_the_package_runs_one_version(self):
        for f in ("testdata/parity/cases/a.json", "examples/bn/net/asia.net",
                  "src/test/java/unbbayes/parity/ParityCorpus.java", "pom.xml",
                  "tools/ci/select_jobs.py", ".github/actions/maven-setup/action.yml"):
            with self.subTest(f):
                self.assertEqual((False, True), self.which([f]))

    def test_core_docs_web_mcp_and_lib_run_neither(self):
        for f in ("src/main/java/unbbayes/A.java", "docs/a.md", "web/client/src/App.tsx",
                  "mcp/src/main/java/X.java", "lib/repository/a/b.jar", "modules/x/pom.xml"):
            with self.subTest(f):
                self.assertEqual((False, False), self.which([f]))

    def test_an_unknown_path_runs_the_full_matrix(self):
        self.assertTrue(runs(PY_FULL, ["brand-new-folder/file.txt"]))
        self.assertTrue(runs(PY_FULL, ["Makefile"]))

    def test_push_uses_the_same_list_as_a_pr(self):
        text = on_section_lines(PY_FULL)
        self.assertEqual(section_items(text, "pull_request", "paths", 6), section_items(text, "push", "paths", 6))

    def test_tags_and_the_weekly_run_start_the_full_matrix(self):
        text = on_section_lines(PY_FULL)
        self.assertIn("    tags: ['python-v*']\n", text)
        self.assertRegex(text, r"\n  schedule:\n    - cron: '[^']+'\n")
        self.assertIn("\n  workflow_dispatch:\n", text)

    def test_the_quick_job_runs_the_same_tests_on_one_python(self):
        quick = on_section_lines(PY_QUICK)
        self.assertEqual(1, len(re.findall(r"^  [a-z][a-z-]*:\s*$", quick.split("\njobs:\n", 1)[1], re.M)))
        self.assertIn("uv run --python 3.13 --managed-python pytest", quick)
        self.assertIn("name: quick (ubuntu-latest, 3.13)", quick)  # not the matrix's name for its 3.13 cell
        self.assertIn("uv run --python \"${{ matrix.python }}\" --managed-python pytest", on_section_lines(PY_FULL))
        full_uv = re.search(r"UV_VERSION: '([^']+)'", on_section_lines(PY_FULL)).group(1)
        self.assertEqual(full_uv, re.search(r"UV_VERSION: '([^']+)'", quick).group(1))


if __name__ == "__main__":
    unittest.main()

"""Pins the pull_request path filters of the Web, MCP tests and Python workflows (#1566).

Run: python3 tools/ci/test_workflow_paths.py

These three workflows are not required checks, so a PR may skip them when it cannot affect them. The
filters are written as "everything (**) except what is known to be unrelated" (a pattern with ! removes
files), so a file nobody classified still runs them. Here, GitHub's matching is re-implemented
(patterns in order, ``*`` stops at ``/``, ``**`` does not, a later ``!`` pattern removes) and the
decisions below are pinned. A workflow runs when ANY changed file of the PR matches.
"""
import re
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
            m = re.match(r"^      - '(.+)'\s*$", line)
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


def runs(workflow, files):
    patterns = section_items(on_section_lines(workflow), "pull_request", "paths", 6)
    assert patterns, workflow + " has no pull_request paths"
    return any(matches(patterns, f) for f in files)


WEB, MCP, PY = "web.yml", "mcp-tests.yml", "python.yml"


class PathFilterTest(unittest.TestCase):
    def check(self, files, web, mcp, py):
        got = (runs(WEB, files), runs(MCP, files), runs(PY, files))
        self.assertEqual((web, mcp, py), got, "files %s: web, mcp, python" % files)

    def test_docs_only_runs_none_of_them(self):
        self.check(["docs/user-guide/index.md"], False, False, False)
        self.check(["docs/pt/editor-web.md", "README.md", "CHANGELOG.md"], False, False, False)

    def test_one_doc_the_mcp_tests_read_still_runs_them(self):
        self.check(["docs/design/mcp-server.md"], False, True, False)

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
        self.check(["testdata/parity/cases/a.json"], False, False, True)

    def test_build_files_and_workflows_run_everything(self):
        for f in ["pom.xml", ".github/workflows/build.yml",
                  "lib/repository/a/b.jar", "tools/ci/select_jobs.py"]:
            with self.subTest(f):
                got = (runs(WEB, [f]), runs(MCP, [f]), runs(PY, [f]))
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

    def test_a_mixed_pr_runs_what_any_file_needs(self):
        self.check(["docs/a.md", "web/client/src/App.tsx"], True, False, False)
        self.check(["docs/a.md", "python/src/x.py", "web/README.md"], True, False, True)

    def test_push_uses_the_same_list_as_a_pr_and_tags_are_unfiltered(self):
        for name in (WEB, MCP, PY):
            text = on_section_lines(name)
            self.assertIn("    branches: [main, 'release/**', '!release/**-commit']\n    tags: ['**']\n", text, name)
            self.assertEqual(section_items(text, "pull_request", "paths", 6),
                             section_items(text, "push", "paths", 6), name)

    def test_a_push_to_main_with_only_docs_skips_and_a_core_push_runs_web(self):
        for name, docs_runs in ((WEB, False), (MCP, False), (PY, False)):
            patterns = section_items(on_section_lines(name), "push", "paths", 6)
            self.assertEqual(docs_runs, any(matches(patterns, f) for f in ["docs/a.md"]), name)
        web = section_items(on_section_lines(WEB), "push", "paths", 6)
        self.assertTrue(any(matches(web, f) for f in ["src/main/java/unbbayes/A.java"]))

    def test_release_pr_branches_are_not_push_branches(self):
        for name in (WEB, MCP, PY):
            self.assertIn("'!release/**-commit'", on_section_lines(name), name)

    def test_every_filter_starts_with_everything(self):
        for name in (WEB, MCP, PY):
            patterns = section_items(on_section_lines(name), "pull_request", "paths", 6)
            self.assertEqual("**", patterns[0], name)


if __name__ == "__main__":
    unittest.main()

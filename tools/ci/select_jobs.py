#!/usr/bin/env python3
"""Select which jobs of the Build workflow a change needs (#1508, phase 3a).

This script only *decides*; it changes no CI behaviour. Phase 3b wires its answer into the jobs.

Rules (the Uber TL's review bar on #1508):

1. Fail safe. Anything not classified below runs everything, and so does any build file
   (any ``pom.xml``, ``.github/**`` and ``tools/**`` but for rule 2, ``mvnw``, ``.sdkmanrc``, ``.mvn/**``), any file of
   the core (``src/**``) and any failure to read the diff, which also prints a warning on the run's page:
   unseen, it made 23 of 28 merge-queue Builds of one evening run everything (#3341).
2. Docs-only means only ``docs/**`` and ``*.md`` outside a ``src`` folder. Docs-only changes still run
   ``build`` (the core's ``unbbayes.docs`` tests read the pages), ``headless`` and ``plugins`` (the
   modules' ``unbbayes.docs.*PageTest`` check the tutorial pages). A change under ``docs/`` also runs ``launchers``,
   which compares the launcher's output with ``docs/get-started/first-network.md``; the rest of the
   heavy jobs are skipped. A few module tests that are not page tests read a page too (``DOCS_READERS``); a
   change to such a page also runs that module's shard.
   Some files outside ``docs/`` count as docs, because only the jobs that always run and the Checks and Docs
   workflows use them (``AS_DOCS``, #3341): the site's settings and tools, the release scripts except
   ``versions.txt``, the core's release notes, the programs that draw screenshots and mock-ups, the deploy files,
   the tests of the CI scripts, every workflow but ``build.yml``, and the core's page tests, but not their
   helpers, which the modules' tests use.
3. ``mcp/**``, ``web/**`` and ``python/**`` have their own workflows; alone they need no Java job
   beyond the cheap ones that always run.
4. A module's tests are skipped only if neither it nor anything it depends on changed. The dependency
   graph is read from the POMs (``<parent>`` and ``<dependency>`` artifactIds), not kept by hand.
5. Pushes to ``release/*`` and tags, scheduled and manual runs always run the full suite. A push to ``main``
   does too, unless the caller gives ``--before`` (the commit main was at before the push, #1613): then the
   range ``before..head`` is classified like a pull request's diff, so the compatibility jobs
   (``newer-java``, ``launchers``, ``learning-macos``) run only when their inputs changed. A range that cannot
   be read (a force-push, the first push, a ``before`` that is not in the clone) runs everything.

Jobs: ``build``, ``headless`` and ``plugins`` always run (cheap, and ``plugins`` reads the docs);
``modules``, ``newer-java``, ``launchers`` and ``learning-macos`` are skipped for docs-only and
other-workflow-only changes, and ``modules`` is also skipped when no module is affected.

Per job (#1562): ``newer-java`` builds every module, so any code change needs it; ``launchers`` builds
only the core download, so a module-only change skips it (a docs change still runs it); ``learning-macos``
tests ``modules/unbbayes.learning``, so it runs only when that module or something it needs changed. The
``module_list`` output names the affected modules; build.yml's shards read it (modules-shard.py).

Usage::

    select_jobs.py [--root DIR] [--event push|pull_request|...] [--ref REF]
                   [--base REF [--expect-base SHA] --head REF | --before SHA | --files-from FILE|- | FILE ...]
                   [--format json|text] [--github-output FILE]

``--base`` and ``--before`` compare two trees (``git diff A B``), so neither needs the history between them: a
shallow clone has none, and the three-dot form failed there (#3341). For the changes of a branch that is behind
main, give their common ancestor as the base. ``--expect-base`` names the commit that ``--base`` must be; if it
is another one, everything runs.
"""

import argparse
import fnmatch
import json
import os
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ALL_JOBS = ["build", "headless", "plugins", "modules", "newer-java", "launchers", "learning-macos"]
ALWAYS = ["build", "headless", "plugins"]
HEAVY = ["newer-java", "launchers", "learning-macos"]
CORE_ARTIFACT = "unbbayes"
#: The module the macOS learning job tests.
LEARNING = "modules/unbbayes.learning"
OWN_WORKFLOW_DIRS = ("mcp", "web", "python")
BUILD_FILES = {"mvnw", "mvnw.cmd", ".sdkmanrc"}
BUILD_DIRS = (".github", "tools", ".mvn")
#: Files outside docs/ that no module, plug-in check or launcher step uses, so they need what a docs change needs
#: (#3341). test_select_jobs.py checks that this stays true.
AS_DOCS = ("mkdocs.yml", "tools/mkdocs/*", "tools/checks/*", "tools/release/*", "release-notes/*",
           "RELEASE.txt", "src/changes/*", "tools/docs/*", "tools/docs-screenshots/*", "tools/design-mockups/*",
           "tools/gallery/*", "deploy/*", "tools/ci/test_*.py", ".github/workflows/*", ".github/ISSUE_TEMPLATE/*",
           ".github/pull_request_template.md", ".github/lychee.toml",
           "src/test/java/unbbayes/docs/*PageTest.java", "src/test/java/unbbayes/docs/*PagesTest.java")
#: Exceptions to AS_DOCS: the build reads the versions from the first, and the second is the build.
NOT_AS_DOCS = ("tools/release/versions.txt", ".github/workflows/build.yml")
#: Module tests outside the ``unbbayes.docs.*PageTest`` classes (the ``plugins`` job runs those) that read files under docs/, and
#: the files they read (#3341). test_select_jobs.py fails when a new one is missing here.
DOCS_READERS = {
    "modules/unbbayes.learning/src/test/java/unbbayes/learning/bench/DefaultLearnerShdTest.java":
        ("docs/developer/learning-benchmark-results.csv",),
    "modules/unbbayes.learning.mebn/src/test/java/unbbayes/learning/mebn/gui/LearnMTheoryTest.java":
        ("docs/tutorials/mebn-learning-gui.md", "docs/pt/mebn-learning-na-janela.md",
         "docs/tutorials/mebn-learning-own-data-window.md", "docs/pt/mebn-learning-seus-dados-na-janela.md"),
    "modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/compiler/lpd/Lpd2ParserTest.java":
        ("docs/design/lpd2.md",),
    "modules/unbbayes.prs.mebn.editor/src/test/java/unbbayes/gui/mebn/editor/MebnEditorTutorialTest.java":
        ("docs/tutorials/mebn-editor.md", "docs/pt/mebn-editor.md"),
    "modules/unbbayes.prs.prm.ru/src/test/java/unbbayes/prm/controller/prm/BloodTypeQueryTest.java":
        ("docs/tutorials/prm.md", "docs/pt/prm.md"),
}
#: Folders that hold pinned copies of old artifacts; their POMs are not projects of the build.
SKIP_PROJECT_PARTS = {"mvn_lib", "target", "node_modules"}


class Project:
    """A Maven project of the repository: its folder, artifactId and the artifactIds it needs."""

    def __init__(self, folder, artifact, needs):
        self.folder = folder
        self.artifact = artifact
        self.needs = needs


def _local(tag):
    return tag.rsplit("}", 1)[-1]


def read_pom(path):
    """Return ``(artifactId, set of artifactIds named as parent or dependency)`` of a POM."""
    root = ET.parse(path).getroot()
    artifact = None
    needs = set()
    for child in root:
        name = _local(child.tag)
        if name == "artifactId":
            artifact = (child.text or "").strip()
        elif name == "parent":
            for sub in child:
                if _local(sub.tag) == "artifactId":
                    needs.add((sub.text or "").strip())
    for element in root.iter():
        if _local(element.tag) == "dependency":
            for sub in element:
                if _local(sub.tag) == "artifactId":
                    needs.add((sub.text or "").strip())
    return artifact, needs


def find_projects(root):
    """All projects under ``root``: ``{folder (posix, relative; '' for the core): Project}``."""
    projects = {}
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if d not in SKIP_PROJECT_PARTS and not d.startswith(".")]
        if "pom.xml" in filenames:
            folder = Path(dirpath).relative_to(root).as_posix()
            folder = "" if folder == "." else folder
            try:
                artifact, needs = read_pom(Path(dirpath) / "pom.xml")
            except ET.ParseError:
                continue
            if artifact:
                projects[folder] = Project(folder, artifact, needs)
    return projects


def affected_closure(projects, changed):
    """The changed project folders plus every project that depends on one of them, directly or not."""
    by_artifact = {}
    for p in projects.values():
        by_artifact.setdefault(p.artifact, []).append(p.folder)
    dependents = {folder: set() for folder in projects}
    for p in projects.values():
        for needed in p.needs:
            for target in by_artifact.get(needed, []):
                if target != p.folder:
                    dependents[target].add(p.folder)
    result = set(changed)
    queue = list(changed)
    while queue:
        for dependent in dependents.get(queue.pop(), ()):
            if dependent not in result:
                result.add(dependent)
                queue.append(dependent)
    return result


def owner(projects, path):
    """The folder of the closest project that holds ``path`` (not the core), or None."""
    parts = path.split("/")
    # at least two path parts (modules/<name>): the aggregator modules/pom.xml is a project too, and a
    # path under an unknown module folder must not be mistaken for a change of the aggregator
    for n in range(len(parts) - 1, 1, -1):
        folder = "/".join(parts[:n])
        if folder in projects and not SKIP_PROJECT_PARTS.intersection(parts[:n]):
            return folder
    return None


def classify(path, projects):
    """Classify one changed path: ``('full', why)``, ``('docs', None)``, ``('own', None)`` or ``('project', folder)``."""
    parts = path.split("/")
    name = parts[-1]
    if path not in NOT_AS_DOCS and any(fnmatch.fnmatchcase(path, p) for p in AS_DOCS):
        return "docs", "docs tooling"
    if name == "pom.xml" or name in BUILD_FILES or parts[0] in BUILD_DIRS:
        return "full", "build file " + path
    if parts[0] == "docs":
        return "docs", "docs"
    if name.endswith(".md") and "src" not in parts[:-1]:
        return "docs", "markdown"
    if parts[0] in OWN_WORKFLOW_DIRS:
        return "own", None
    if parts[0] == "src":
        return "full", "core file " + path
    if parts[0] in ("modules", "plugins"):
        folder = owner(projects, path)
        if folder:
            return "project", folder
        return "full", "unclassified path " + path
    return "full", "unclassified path " + path


def full_run(reason, projects):
    return {
        "full": True,
        "reason": reason,
        "jobs": {job: True for job in ALL_JOBS},
        "modules": sorted(f for f in projects if f.startswith("modules/")),
        "plugins": sorted(f for f in projects if f.startswith("plugins/")),
    }


def select(root, projects, files, event, ref, ranged=False):
    """The decision for one run, as a dict (see ``full_run``).

    ``ranged`` is for a push to main whose changed files are the pushed range (#1613); every other push to
    main, and every release branch and tag, runs everything.
    """
    if event not in ("pull_request", "push"):
        return full_run("event %s always runs everything" % event, projects)
    if ranged and (event != "push" or ref != "refs/heads/main"):
        ranged = False
    if (ref == "refs/heads/main" and not ranged) or ref.startswith("refs/heads/release/") or ref.startswith("refs/tags/"):
        return full_run("%s always runs everything" % ref, projects)
    if not files:
        return full_run("no changed files known", projects)
    changed = set()
    kinds = set()
    docs_pages = False  # a file under docs/: the launchers job compares its output with a tutorial page
    for path in files:
        kind, detail = classify(path, projects)
        if kind == "full":
            return full_run(detail, projects)
        kinds.add(kind)
        if kind == "project":
            changed.add(detail)
        elif kind == "docs" and detail == "docs":
            docs_pages = True
    affected = affected_closure(projects, changed)
    # the module whose test reads a changed page: only its own tests can break, not those of the modules that need it
    readers = {owner(projects, test) for test, pages in DOCS_READERS.items() if set(pages) & set(files)} - {None}
    modules = sorted(f for f in affected | readers if f.startswith("modules/"))
    plugins = sorted(f for f in affected if f.startswith("plugins/"))
    code = bool(changed)
    jobs = {job: True for job in ALWAYS}
    jobs["modules"] = bool(modules)
    # what each heavy job builds decides whether a change needs it (#1562):
    # - newer-java builds the core and, through tools/plugin-check/check-plugins.sh, every module and plug-in, so
    #   any code change needs it;
    # - launchers builds only the core download (the modules are not in it) and compares its output with a
    #   tutorial page, so it needs a change to the core's own dependencies in the repository or to the docs;
    # - learning-macos tests modules/unbbayes.learning after installing the core, so it needs that module
    #   (or what it depends on) or the core's own dependencies.
    core = projects.get("")
    core_deps = set()
    if core is not None:
        core_deps = {p.folder for p in projects.values() if p.artifact in core.needs and p.folder != ""}
    core_input_changed = bool(changed & core_deps)
    jobs["newer-java"] = code
    jobs["launchers"] = core is None or core_input_changed
    jobs["learning-macos"] = core is None or core_input_changed or LEARNING in affected
    # launchers checks the output of the first tutorial against docs/get-started/first-network.md, so a
    # change to the docs pages must run it (fail safe beats "docs-only skips the heavy jobs")
    if docs_pages:
        jobs["launchers"] = True
    what = ", ".join(sorted(kinds)) or "nothing"
    return {"full": False, "reason": "changed: " + what, "jobs": jobs, "modules": modules, "plugins": plugins}


def changed_files(root, base, head, expected=None):
    """The files that differ between two commits, or None if that can't be read.

    Two trees, so no history is needed. A moved file counts under both names: its old module lost it. With
    ``expected``, ``base`` must be that commit.
    """
    if not base or set(base) <= {"0"}:
        return None  # the first push of a branch: GitHub sends all zeros
    git = ["git", "-C", str(root)]
    if expected is not None:
        found = subprocess.run(git + ["rev-parse", "--verify", "--quiet", base + "^{commit}"], capture_output=True, text=True)
        if found.returncode != 0 or found.stdout.strip() != expected:
            return None
    out = subprocess.run(git + ["diff", "--name-only", "--no-renames", base, head], capture_output=True, text=True)
    if out.returncode != 0:
        return None
    return [line for line in out.stdout.splitlines() if line]


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--root", default=".")
    ap.add_argument("--event", default="pull_request")
    ap.add_argument("--ref", default="refs/heads/feature")
    ap.add_argument("--base")
    ap.add_argument("--expect-base", help="the commit --base must be, or everything runs (merge queue, #3341)")
    ap.add_argument("--head", default="HEAD")
    ap.add_argument("--before", help="push to main: the commit main was at before the push (#1613)")
    ap.add_argument("--files-from")
    ap.add_argument("--format", choices=["json", "text"], default="text")
    ap.add_argument("--github-output")
    ap.add_argument("files", nargs="*")
    args = ap.parse_args(argv)
    root = Path(args.root).resolve()
    projects = find_projects(root)
    if args.files_from:
        text = sys.stdin.read() if args.files_from == "-" else Path(args.files_from).read_text()
        files = [line.strip() for line in text.splitlines() if line.strip()]
    elif args.before:
        files = changed_files(root, args.before, args.head)  # None (fail safe: everything) when git fails
    elif args.base:
        files = changed_files(root, args.base, args.head, args.expect_base)  # None: the same
    else:
        files = args.files
    result = select(root, projects, files, args.event, args.ref, ranged=bool(args.before)) if files is not None else \
        full_run("could not read the diff", projects)
    if files is None:
        # on stderr: the workflow copies stdout to the summary, where the command would show as text
        print("::warning title=Job selection::Could not read what this change changed, so every job runs. "
              "If this repeats, tools/ci/select_jobs.py needs a repair (#3341).", file=sys.stderr)
    if args.format == "json":
        print(json.dumps(result, indent=2))
    else:
        print("%s: %s" % ("FULL" if result["full"] else "SCOPED", result["reason"]))
        for job in ALL_JOBS:
            print("  %-15s %s" % (job, "run" if result["jobs"][job] else "skip"))
        print("  modules to test: %d, plug-ins to check: %d" % (len(result["modules"]), len(result["plugins"])))
    if args.github_output:
        with open(args.github_output, "a") as f:
            for job in ALL_JOBS:
                f.write("%s=%s\n" % (job.replace("-", "_"), "true" if result["jobs"][job] else "false"))
            f.write("full=%s\n" % ("true" if result["full"] else "false"))
            # not "modules": that name is the job's on/off flag above, and a repeated key keeps the last value
            f.write("module_list=%s\n" % json.dumps(result["modules"]))
    return 0


if __name__ == "__main__":
    sys.exit(main())

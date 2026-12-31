"""Tests of select_jobs.py (#1508, phase 3a): one test per rule of the Uber TL's review bar.

Run: python3 tools/ci/test_select_jobs.py
The rules are checked against this repository's real module graph (read from its POMs) and, for the
graph itself, against a small synthetic tree.
"""
import importlib.util
import json
import subprocess
import sys
import tempfile
import contextlib
import fnmatch
import io
import re
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
spec = importlib.util.spec_from_file_location('select_jobs', HERE / 'select_jobs.py')
sj = importlib.util.module_from_spec(spec)
spec.loader.exec_module(sj)

PROJECTS = sj.find_projects(ROOT)
PR = ('pull_request', 'refs/pull/1/merge')
HEAVY_AND_MODULES = ['modules', 'newer-java', 'launchers', 'learning-macos']


def pick(files, event='pull_request', ref='refs/pull/1/merge', projects=None):
    return sj.select(ROOT, projects or PROJECTS, files, event, ref)


def ran(result):
    return sorted(job for job, on in result['jobs'].items() if on)


class FailSafeTest(unittest.TestCase):
    """Rule 1: what is not classified, and every build file and core source, runs everything."""

    def assertFull(self, files):
        result = pick(files)
        self.assertTrue(result['full'], files)
        self.assertEqual(sorted(sj.ALL_JOBS), ran(result), files)

    def test_unknown_paths_run_everything(self):
        for path in ('weird/file.xyz', 'README.txt', 'LICENSE', 'lib/repository/x/y.jar', 'CITATION.cff', 'plugins/unbbayes.core/plugin.xml'):
            self.assertFull([path])

    def test_a_module_folder_without_a_pom_is_unknown(self):
        self.assertFull(['modules/no.such.module/src/main/java/A.java'])

    def test_build_files_run_everything(self):
        for path in ('pom.xml', 'modules/pom.xml', 'modules/unbbayes.prs.mebn/pom.xml', '.github/workflows/build.yml',
                     '.github/actions/maven-setup/action.yml', 'tools/ci/select_jobs.py', 'tools/release/versions.txt',
                     'mvnw', '.sdkmanrc', '.mvn/wrapper/x.properties'):
            self.assertFull([path])

    def test_a_core_source_change_selects_every_module(self):
        result = pick(['src/main/java/unbbayes/prs/bn/ProbabilisticNetwork.java'])
        self.assertTrue(result['full'])
        every = sorted(f for f in PROJECTS if f.startswith('modules/'))
        self.assertGreater(len(every), 30)
        self.assertEqual(every, result['modules'])
        self.assertTrue(all(result['jobs'].values()))

    def test_core_test_and_resource_changes_run_everything(self):
        self.assertFull(['src/test/java/unbbayes/A.java'])
        self.assertFull(['src/main/resources/x.properties'])

    def test_no_known_files_run_everything(self):
        self.assertTrue(pick([])['full'])

    def test_one_unknown_path_among_docs_runs_everything(self):
        self.assertFull(['docs/a.md', 'weird/file.xyz'])


class DocsOnlyTest(unittest.TestCase):
    """Rule 2: only pure docs skip the heavy jobs; mixed changes run what the code needs."""

    def test_docs_skip_modules_and_the_slow_jobs_but_keep_the_cheap_ones_and_launchers(self):
        for path in ('docs/get-started/first-network.md', 'docs/assets/x.png', 'docs/pt/novidades/4.48.85.md'):
            result = pick([path])
            self.assertFalse(result['full'])
            self.assertEqual(['build', 'headless', 'launchers', 'plugins'], ran(result), path)
            self.assertEqual([], result['modules'])

    def test_markdown_outside_docs_skips_launchers_too(self):
        result = pick(['README.md', 'CONTRIBUTING.md', 'modules/unbbayes.prs.mebn/README.md'])
        self.assertEqual(['build', 'headless', 'plugins'], ran(result))

    def test_markdown_under_a_src_folder_is_not_docs(self):
        self.assertTrue(pick(['modules/unbbayes.prs.mebn/src/test/resources/notes.md'])['jobs']['modules'])

    def test_docs_and_code_together_select_what_the_code_needs(self):
        result = pick(['docs/a.md', 'modules/unbbayes.learning/src/main/java/A.java'])
        self.assertTrue(result['jobs']['modules'] and result['jobs']['newer-java'])
        self.assertIn('modules/unbbayes.learning', result['modules'])

    def test_docs_and_a_build_file_run_everything(self):
        self.assertTrue(pick(['docs/a.md', 'pom.xml'])['full'])


class OwnWorkflowTest(unittest.TestCase):
    """mcp, web and python have their own workflows: no Java job beyond the cheap ones."""

    def test_own_workflow_folders_skip_modules_and_the_slow_jobs(self):
        for path in ('mcp/src/main/java/X.java', 'web/server/src/Main.java', 'python/pkg/x.py'):
            result = pick([path])
            self.assertFalse(result['full'], path)
            self.assertEqual(['build', 'headless', 'plugins'], ran(result), path)


class GraphTest(unittest.TestCase):
    """Rule 3: a module is skipped only if neither it nor anything it needs changed (graph from the POMs)."""

    def test_a_leaf_module_selects_only_itself(self):
        result = pick(['modules/unbbayes.prs.prm.ru/src/main/java/A.java'])
        self.assertEqual(['modules/unbbayes.prs.prm.ru'], result['modules'])

    def test_a_module_selects_those_that_need_it_directly_or_not(self):
        result = pick(['modules/unbbayes.prs.mebn/src/main/java/A.java'])
        self.assertIn('modules/unbbayes.prs.mebn', result['modules'])
        # needs mebn directly, and through GibbsSampling
        for name in ('unbbayes.prs.mebn.ssbn.noisymax', 'unbbayes.prs.mebn.simulation.sampling.GibbsSampling',
                     'unbbayes.gui.mebn.ontology.protege', 'unbbayes.prs.medg'):
            self.assertIn('modules/' + name, result['modules'])
        self.assertNotIn('modules/unbbayes.learning', result['modules'])

    def test_a_mebn_change_runs_the_learned_models_golden_tests(self):
        """#1760: the golden tests of the learned models (unbbayes.learning.mebn, GoldenTheoriesTest) run with the MEBN golden
        tests (#1771) whenever the MEBN plug-in or its golden cases change."""
        for path in ('modules/unbbayes.prs.mebn/src/main/java/A.java',
                     'modules/unbbayes.prs.mebn/src/test/resources/golden/cases.json'):
            result = pick([path])
            self.assertTrue(result['jobs']['modules'], path)
            self.assertIn('modules/unbbayes.prs.mebn', result['modules'], path)
            self.assertIn('modules/unbbayes.learning.mebn', result['modules'], path)

    def test_the_graph_comes_from_poms_not_a_list(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            for folder, artifact, needs in (('modules/a', 'a', []), ('modules/b', 'b', ['a']), ('modules/c', 'c', ['b']),
                                            ('modules/d', 'd', [])):
                (root / folder).mkdir(parents=True)
                deps = ''.join('<dependency><artifactId>%s</artifactId></dependency>' % n for n in needs)
                (root / folder / 'pom.xml').write_text(
                    '<project xmlns="http://maven.apache.org/POM/4.0.0"><artifactId>%s</artifactId>'
                    '<dependencies>%s</dependencies></project>' % (artifact, deps))
            projects = sj.find_projects(root)
            result = pick(['modules/a/src/A.java'], projects=projects)
            self.assertEqual(['modules/a', 'modules/b', 'modules/c'], result['modules'])  # not d
            self.assertEqual(['modules/d'], pick(['modules/d/x/A.java'], projects=projects)['modules'])


class EventTest(unittest.TestCase):
    """Rule 4: main, release/* and tags, and runs that are not a push or PR, always run the full suite."""

    def test_main_release_branches_and_tags_run_everything_even_for_docs(self):
        for ref in ('refs/heads/main', 'refs/heads/release/4.49.0', 'refs/tags/v4.49.0', 'refs/tags/mcp-v1.0.0'):
            result = pick(['docs/a.md'], event='push', ref=ref)
            self.assertTrue(result['full'], ref)
            self.assertEqual(sorted(sj.ALL_JOBS), ran(result), ref)

    def test_scheduled_and_manual_runs_run_everything(self):
        for event in ('schedule', 'workflow_dispatch', 'release'):
            self.assertTrue(pick(['docs/a.md'], event=event, ref='refs/heads/topic')['full'], event)

    def test_a_feature_branch_push_is_filtered_like_a_pull_request(self):
        self.assertFalse(pick(['docs/a.md'], event='push', ref='refs/heads/topic')['full'])


class DryRunTest(unittest.TestCase):
    """The dry run prints the selected jobs for a diff; a failing diff falls back to everything."""

    def run_cli(self, *args):
        return subprocess.run([sys.executable, str(HERE / 'select_jobs.py'), '--root', str(ROOT)] + list(args),
                              capture_output=True, text=True)

    def test_text_output_names_the_jobs(self):
        out = self.run_cli('docs/a.md').stdout
        self.assertIn('SCOPED: changed: docs', out)
        self.assertIn('modules         skip', out)
        self.assertIn('launchers       run', out)

    def test_json_output_and_github_output_agree(self):
        with tempfile.TemporaryDirectory() as d:
            gh = Path(d) / 'out'
            data = json.loads(self.run_cli('--format', 'json', '--github-output', str(gh), 'docs/a.md').stdout)
            lines = gh.read_text().splitlines()
            self.assertFalse(data['jobs']['modules'])
            self.assertIn('full=false', lines)
            self.assertIn('modules=false', lines)
            self.assertIn('module_list=[]', lines)
            keys = [line.split('=')[0] for line in lines]
            self.assertEqual(len(keys), len(set(keys)), 'a repeated output key keeps only the last value')

    def test_an_unreadable_diff_runs_everything(self):
        out = self.run_cli('--base', 'no-such-ref-at-all', '--head', 'HEAD').stdout
        self.assertIn('FULL: could not read the diff', out)

    def test_files_can_come_from_stdin(self):
        proc = subprocess.run([sys.executable, str(HERE / 'select_jobs.py'), '--root', str(ROOT), '--files-from', '-'],
                              input='docs/a.md\n', capture_output=True, text=True)
        self.assertIn('SCOPED', proc.stdout)



class PerJobNeedsTest(unittest.TestCase):
    """#1562: each heavy job runs only for the changes it builds."""

    def test_a_module_only_change_skips_launchers_and_the_macos_learning_job(self):
        result = pick(['modules/unbbayes.gui.mebn.ontology.protege/src/main/java/X.java'])
        self.assertFalse(result['full'])
        self.assertEqual(['build', 'headless', 'modules', 'newer-java', 'plugins'], ran(result))

    def test_newer_java_builds_every_module_so_any_module_change_runs_it(self):
        self.assertTrue(pick(['modules/unbbayes.prs.mebn/src/main/java/X.java'])['jobs']['newer-java'])

    def test_the_learning_modules_run_the_macos_learning_job(self):
        result = pick(['modules/unbbayes.learning/src/main/java/X.java'])
        self.assertTrue(result['jobs']['learning-macos'])
        self.assertFalse(result['jobs']['launchers'])

    def test_what_the_learning_module_needs_runs_the_macos_learning_job(self):
        # a change below the learning module's dependencies reaches it through the POM graph
        needed = [p for p in PROJECTS.values() if p.artifact in PROJECTS['modules/unbbayes.learning'].needs
                  and p.folder.startswith('modules/')]
        for project in needed:
            self.assertTrue(pick([project.folder + '/src/main/java/X.java'])['jobs']['learning-macos'], project.folder)

    def test_a_module_that_the_learning_module_does_not_need_leaves_the_macos_job_out(self):
        self.assertFalse(pick(['modules/OptimizerUtils/src/main/java/X.java'])['jobs']['learning-macos'])

    def test_a_docs_page_change_still_runs_launchers(self):
        self.assertTrue(pick(['docs/get-started/first-network.md'])['jobs']['launchers'])

    def test_the_module_list_names_the_affected_modules_for_the_shards(self):
        result = pick(['modules/unbbayes.gui.mebn.ontology.protege/src/main/java/X.java'])
        self.assertIn('modules/unbbayes.gui.mebn.ontology.protege', result['modules'])
        self.assertLess(len(result['modules']), 10)

    def test_full_runs_still_run_every_job_and_list_every_module(self):
        result = pick(['src/main/java/unbbayes/X.java'])
        self.assertEqual(sorted(sj.ALL_JOBS), ran(result))
        self.assertGreater(len(result['modules']), 30)


def code_of(java):
    """The text of a Java file without its comments (strings that hold // or /* are not told apart: none of ours do that before a path)."""
    text = re.sub(r'/\*.*?\*/', '', java.read_text(encoding='utf-8', errors='replace'), flags=re.S)
    return re.sub(r'(?m)^\s*//.*$', '', text)


def module_tests():
    """Every Java test source of the modules and plug-ins."""
    for top in ('modules', 'plugins'):
        for path in sorted((ROOT / top).rglob('*.java')):
            rel = path.relative_to(ROOT).as_posix()
            if '/src/test/' in rel and not sj.SKIP_PROJECT_PARTS.intersection(rel.split('/')):
                yield rel, path


#: How a script, a workflow or a module's test would name a file of AS_DOCS. A module's own RELEASE.txt doesn't count.
HEAVY_MUST_NOT_USE = (r'tools/(release|checks|mkdocs|docs|docs-screenshots|design-mockups|gallery)/|tools/ci/test_|release-notes/|mkdocs\.yml|src/changes/'
                      r'|\bdeploy/|\.github/(workflows|ISSUE_TEMPLATE|pull_request|lychee)|(?<![\w}/.-])(\.\./\.\./|\./)?RELEASE\.txt')


class DocsToolingTest(unittest.TestCase):
    """#3341: files outside docs/ that only the always-run jobs and the Checks and Docs workflows use run what a docs change runs."""

    def test_the_sites_tools_the_release_scripts_and_the_cores_page_tests_skip_the_heavy_jobs(self):
        for path in ('mkdocs.yml', 'tools/mkdocs/hooks.py', 'tools/checks/x/y.py', 'tools/release/set_versions.py', 'release-notes/123.txt',
                     'RELEASE.txt', 'src/changes/changes.xml', 'tools/docs-screenshots/HelpMenuShots.java',
                     'tools/design-mockups/PlugInKit.java', 'tools/docs/check.py', 'tools/gallery/tests/data/x.json', 'deploy/cloudrun/deploy.sh',
                     'tools/ci/test_ci_tools.py', '.github/workflows/web.yml', '.github/ISSUE_TEMPLATE/bug.yml',
                     'src/test/java/unbbayes/docs/FirstNetworkPageTest.java', 'src/test/java/unbbayes/docs/TutorialPagesTest.java'):
            result = pick([path])
            self.assertFalse(result['full'], path)
            self.assertEqual(['build', 'headless', 'plugins'], ran(result), path)

    def test_the_exceptions_run_everything(self):
        for path in ('tools/release/versions.txt', 'src/test/java/unbbayes/docs/TutorialPage.java', 'src/test/java/unbbayes/docs/CitePage.java',
                     'src/test/java/unbbayes/gui/SomePageTest.java', 'tools/ci/modules-shard.py', '.github/workflows/build.yml', '.github/actions/maven-setup/action.yml',
                     'tools/ci/class-timeouts.properties', 'tools/plugin-check/x.sh', 'modules/RELEASE.txt', 'src/main/resources/RELEASE.txt'):
            self.assertTrue(pick([path])['full'], path)

    def test_no_heavy_job_uses_them(self):
        """What the heavy jobs and the scripts they call name; a new use must take the file off AS_DOCS."""
        build = (ROOT / '.github/workflows/build.yml').read_text(encoding='utf-8')
        texts = {}
        for job in ('newer-java', 'modules-shard', 'launchers', 'learning-macos'):
            texts['job ' + job] = re.search(r'(?ms)^  %s:\n(.*?)(?=^  [a-z][a-z-]*:\n|\Z)' % re.escape(job), build).group(1)
        for folder in ('tools/plugin-check', '.github/actions'):
            for path in (ROOT / folder).rglob('*'):
                if path.is_file() and path.suffix in ('.sh', '.py', '.yml', '.java', '.xml'):
                    texts[path.relative_to(ROOT).as_posix()] = path.read_text(encoding='utf-8', errors='replace')
        for where, text in texts.items():
            code = '\n'.join(line for line in text.splitlines() if not line.lstrip().startswith('#'))
            self.assertIsNone(re.search(HEAVY_MUST_NOT_USE, code), where)

    def test_no_module_test_uses_them(self):
        for rel, path in module_tests():
            self.assertIsNone(re.search(HEAVY_MUST_NOT_USE, code_of(path)), rel)

    def test_every_entry_is_checked_and_names_something(self):
        for pattern in sj.AS_DOCS:
            if not pattern.startswith('src/test/'):
                self.assertRegex(pattern.replace('*', 'x'), HEAVY_MUST_NOT_USE)
            self.assertTrue(list(ROOT.glob(pattern)), pattern)

    def test_no_module_test_uses_a_page_test_of_the_core(self):
        names = [p.stem for p in (ROOT / 'src/test/java/unbbayes/docs').glob('*.java')
                 if any(fnmatch.fnmatchcase(p.relative_to(ROOT).as_posix(), pattern) for pattern in sj.AS_DOCS)]
        self.assertIn('TutorialPagesTest', names)
        self.assertNotIn('TutorialPage', names)
        used = re.compile(r'\b(%s)\b' % '|'.join(names))
        for rel, path in module_tests():
            self.assertIsNone(used.search(code_of(path)), rel)


class DocsReadersTest(unittest.TestCase):
    """#3341: a module test that reads a page runs when the page changes, also when it is no *PageTest (those run in `plugins`)."""

    def test_a_page_selects_the_module_whose_test_reads_it_and_nothing_else(self):
        for page, module in (('docs/design/lpd2.md', 'modules/unbbayes.prs.mebn'), ('docs/pt/prm.md', 'modules/unbbayes.prs.prm.ru'),
                             ('docs/developer/learning-benchmark-results.csv', 'modules/unbbayes.learning'),
                             ('docs/tutorials/mebn-learning-gui.md', 'modules/unbbayes.learning.mebn')):
            result = pick([page])
            self.assertEqual([module], result['modules'], page)
            self.assertEqual(['build', 'headless', 'launchers', 'modules', 'plugins'], ran(result), page)
        self.assertEqual([], pick(['docs/a.md'])['modules'])

    def test_the_list_names_real_tests_and_real_pages(self):
        for test, pages in sj.DOCS_READERS.items():
            self.assertIsNotNone(sj.owner(PROJECTS, test), test)
            for page in (test, *pages):
                self.assertTrue((ROOT / page).is_file(), page)

    def test_no_reader_is_missing_and_each_page_it_names_is_listed(self):
        found = {}
        for rel, path in module_tests():
            if '/unbbayes/docs/' in rel and rel.endswith('PageTest.java'):
                continue
            code = code_of(path)
            paths = re.findall(r'"(?:\.\./)*(docs(?:/[^"]*)?)"', code)
            if paths and re.search(r'"(?:\.\./)+docs|projectFile\("docs|TutorialPage\.read\(|, "docs', code):
                found[rel] = {p for p in paths if '.' in p}
        self.assertEqual(sorted(sj.DOCS_READERS), sorted(found), 'a module test that reads docs/ belongs in DOCS_READERS (select_jobs.py)')
        for rel, pages in found.items():
            self.assertLessEqual(pages, set(sj.DOCS_READERS[rel]), rel)

    def test_the_pages_the_learning_plug_in_links_to_are_listed(self):
        """LearnMTheoryTest takes its pages from the plug-in's links, so the scan above cannot see them."""
        gui = ROOT / 'modules/unbbayes.learning.mebn/src/main/java/unbbayes/learning/mebn/gui/resources'
        linked = {'docs/%s.md' % m for name in ('Resources.java', 'Resources_pt.java')
                  for m in re.findall(r'"(?:tutorial|install)Url", "https://[^/"]+/unbbayes/([^"#]+?)/#', (gui / name).read_text(encoding='utf-8'))}
        self.assertEqual(4, len(linked))
        self.assertEqual(linked, {p for test, pages in sj.DOCS_READERS.items() if test.endswith('LearnMTheoryTest.java') for p in pages})


class QueueDiffTest(unittest.TestCase):
    """#3341: a queue entry's own change is read in every position, from the shallow clone the job has."""

    def git(self, folder, *args):
        return subprocess.run(['git', '-C', str(folder), '-c', 'user.name=t', '-c', 'user.email=t@t', *args],
                              capture_output=True, text=True, check=True).stdout.strip()

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.origin = Path(tmp.name) / 'origin'
        self.origin.mkdir()
        self.git(self.origin, 'init', '-q', '-b', 'main')
        self.shas = []
        for n, name in enumerate(('base.txt', 'first.txt', 'second.txt', 'third.txt')):   # main, then three entries, each on the one ahead
            (self.origin / name).write_text('%d a line long enough for git to see a move\n' % n)
            self.git(self.origin, 'add', '-A')
            self.git(self.origin, 'commit', '-q', '-m', name)
            self.shas.append(self.git(self.origin, 'rev-parse', 'HEAD'))
        self.tmp = Path(tmp.name)

    def clone(self, sha):
        """A checkout of one commit with fetch-depth 2, as actions/checkout makes it."""
        folder = self.tmp / ('clone-' + sha[:8])
        folder.mkdir()
        self.git(folder, 'init', '-q')
        self.git(self.origin, 'branch', '-f', 'entry', sha)
        self.git(folder, 'fetch', '-q', '--depth=2', 'file://%s' % self.origin, 'entry')
        self.git(folder, 'checkout', '-q', 'FETCH_HEAD')
        return folder

    def test_the_first_and_a_later_entry_show_their_own_file_only(self):
        for n, name in ((1, 'first.txt'), (3, 'third.txt')):
            folder = self.clone(self.shas[n])
            self.assertEqual([name], sj.changed_files(folder, 'HEAD^1', 'HEAD', self.shas[n - 1]))

    def test_another_base_than_the_one_named_is_not_read(self):
        folder = self.clone(self.shas[3])
        for expected in (self.shas[0], '', 'HEAD^1'):
            self.assertIsNone(sj.changed_files(folder, 'HEAD^1', 'HEAD', expected))
        self.assertIsNone(sj.changed_files(folder, 'HEAD^7', 'HEAD', self.shas[0]))

    def test_a_moved_file_counts_under_both_names(self):
        self.git(self.origin, 'mv', 'base.txt', 'moved.txt')
        self.git(self.origin, 'commit', '-q', '-m', 'move')
        self.assertEqual(['base.txt', 'moved.txt'], sj.changed_files(self.origin, 'HEAD^1', 'HEAD'))

    def test_a_move_between_modules_selects_both(self):
        old, new = 'modules/unbbayes.prs.msbn/src/main/java/A.java', 'modules/unbbayes.metaphor/src/main/java/A.java'
        self.assertLessEqual({'modules/unbbayes.prs.msbn', 'modules/unbbayes.metaphor'}, set(pick([old, new])['modules']))

    def test_an_unread_diff_shows_a_warning_on_the_run(self):
        run = lambda *args: subprocess.run([sys.executable, str(HERE / 'select_jobs.py'), '--root', str(ROOT), *args], capture_output=True, text=True)
        bad = run('--base', 'HEAD', '--expect-base', '0' * 40, '--head', 'HEAD')
        self.assertIn('FULL: could not read the diff', bad.stdout)
        self.assertRegex(bad.stderr, r'(?m)^::warning ')
        self.assertNotIn('::warning', bad.stdout)
        self.assertEqual('', run('docs/a.md').stderr)


class PushRangeTest(unittest.TestCase):
    """#1613: a push to main is classified like a diff when it brings its range; everything else runs all."""

    MAIN = ('push', 'refs/heads/main')

    def ranged(self, files, ref='refs/heads/main', event='push'):
        return sj.select(ROOT, PROJECTS, files, event, ref, ranged=True)

    def test_a_module_only_push_to_main_skips_the_compat_jobs_it_does_not_need(self):
        result = self.ranged(['modules/unbbayes.prs.mebn/src/main/java/X.java'])
        self.assertFalse(result['full'])
        self.assertFalse(result['jobs']['launchers'])
        self.assertFalse(result['jobs']['learning-macos'])

    def test_a_docs_only_push_to_main_runs_no_compat_job_but_the_launchers(self):
        result = self.ranged(['docs/get-started/first-network.md'])
        self.assertEqual(['build', 'headless', 'launchers', 'plugins'], ran(result))

    def test_a_learning_change_runs_learning_macos(self):
        result = self.ranged(['modules/unbbayes.learning/src/main/java/X.java'])
        self.assertTrue(result['jobs']['learning-macos'])

    def test_core_source_and_build_files_run_everything(self):
        for path in ('src/main/java/unbbayes/X.java', 'pom.xml', '.github/workflows/build.yml', 'tools/ci/select_jobs.py'):
            self.assertTrue(self.ranged([path])['full'], path)

    def test_no_range_runs_everything(self):
        # without ranged (no --before), main always runs everything, as before
        self.assertTrue(sj.select(ROOT, PROJECTS, ['docs/index.md'], 'push', 'refs/heads/main')['full'])
        self.assertTrue(self.ranged([])['full'])

    def test_release_branches_tags_and_other_events_ignore_the_range(self):
        for ref in ('refs/heads/release/4.49.0', 'refs/tags/v4.49.0'):
            self.assertTrue(self.ranged(['docs/index.md'], ref=ref)['full'], ref)
        self.assertTrue(self.ranged(['docs/index.md'], event='schedule')['full'])

    def test_an_unreadable_range_runs_everything(self):
        self.assertIsNone(sj.changed_files(ROOT, '0' * 40, 'HEAD'))
        self.assertIsNone(sj.changed_files(ROOT, '', 'HEAD'))
        self.assertIsNone(sj.changed_files(ROOT, 'deadbeef' * 5, 'HEAD'))
        with contextlib.redirect_stdout(io.StringIO()) as out:
            code = sj.main(['--root', str(ROOT), '--event', 'push', '--ref', 'refs/heads/main',
                            '--before', 'deadbeef' * 5, '--format', 'json'])
        self.assertEqual(0, code)
        self.assertTrue(json.loads(out.getvalue())['full'])

if __name__ == '__main__':
    unittest.main()

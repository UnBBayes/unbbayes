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
import io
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
                     '.github/actions/maven-setup/action.yml', 'tools/ci/select_jobs.py', 'tools/release/set_versions.py',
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
        self.assertIsNone(sj.pushed_files(ROOT, '0' * 40, 'HEAD'))
        self.assertIsNone(sj.pushed_files(ROOT, '', 'HEAD'))
        self.assertIsNone(sj.pushed_files(ROOT, 'deadbeef' * 5, 'HEAD'))
        with contextlib.redirect_stdout(io.StringIO()) as out:
            code = sj.main(['--root', str(ROOT), '--event', 'push', '--ref', 'refs/heads/main',
                            '--before', 'deadbeef' * 5, '--format', 'json'])
        self.assertEqual(0, code)
        self.assertTrue(json.loads(out.getvalue())['full'])

if __name__ == '__main__':
    unittest.main()

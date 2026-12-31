"""Report-only test selection (#2820): the rules, the map's download, and the step in the Build.

Run: python3 tools/ci/test_select_tests.py
"""
import io
import json
import re
import subprocess
import sys
import tempfile
import unittest
import zipfile
from datetime import datetime, timedelta, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import select_tests as st

BUILD = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
NOW = datetime(2026, 12, 24, 12, tzinfo=timezone.utc)

POM = '<project><artifactId>%s</artifactId><dependencies>%s</dependencies></project>'
NODE, SHAPE, OTHER = 'src/main/java/a/Node.java', 'src/main/java/a/Shape.java', 'src/main/java/a/Other.java'
PLUG, FAR = 'modules/m/src/main/java/m/Plug.java', 'modules/far/src/main/java/f/Far.java'
CORE = {'.|a.NodeTest', '.|a.OtherTest', '.|a.ReadsPagesTest', '.|unbbayes.docs.FirstPageTest', '.|a.StartsJavaTest'}
EVERY = CORE | {'modules/m|m.PlugTest', 'modules/m|unbbayes.docs.PlugPageTest', 'modules/user|u.UserTest', 'modules/far|f.FarTest'}


def source_of_test(name, body=''):
    package, stem = name.rsplit('.', 1)
    return 'package %s;\npublic class %s { @Test public void t() { %s } }\n' % (package, stem, body)


class Tree(unittest.TestCase):
    """A core, a module m, a module `user` that needs m, and a module `far` that needs neither."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        needs = '<dependency><artifactId>%s</artifactId></dependency>'
        self.write('pom.xml', POM % ('unbbayes', ''))
        for module, dependencies in (('m', needs % 'unbbayes'), ('user', needs % 'm'), ('far', needs % 'unbbayes')):
            self.write('modules/%s/pom.xml' % module, POM % (module, dependencies))
        for test_id in EVERY - {'.|a.ReadsPagesTest'}:
            self.add_test(test_id)
        self.add_test('.|a.ReadsPagesTest', 'read("docs/index.md");')
        self.coverage = {
            'format': 1, 'commit': 'c' * 40, 'built_at': '2026-12-24T10:00:00Z', 'run_url': 'https://example.org/1', 'missing_parts': [],
            'tests': [{'module': i.split('|')[0], 'class': i.split('|')[1], 'seconds': 2.0} for i in sorted(EVERY)],
            'always_run': [sorted(EVERY).index('.|a.StartsJavaTest')], 'sources': {}}
        self.ran(NODE, '.|a.NodeTest', 'modules/m|m.PlugTest')
        self.ran(OTHER, '.|a.OtherTest')
        self.ran(SHAPE)
        self.ran(PLUG, 'modules/m|m.PlugTest', 'modules/user|u.UserTest')
        self.ran(FAR, 'modules/far|f.FarTest')

    def write(self, name, text):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding='utf-8')

    def add_test(self, test_id, body=''):
        self.write(st.Selection.source_of(test_id), source_of_test(test_id.split('|')[1], body))

    def ran(self, source, *tests):
        self.coverage['sources'][source] = {'module': '.', 'tests': [sorted(EVERY).index(t) for t in tests]}

    def select(self, *paths, status='M', now=NOW):
        return st.Selection(self.root, self.coverage, {p: status for p in paths}, now).result()

    def chosen(self, *paths, **options):
        """The selection without the class that always runs."""
        r = self.select(*paths, **options)
        self.assertIn('.|a.StartsJavaTest', r['selected'])
        return set(r['selected']) - {'.|a.StartsJavaTest'}


class RulesTest(Tree):

    def test_a_production_file_selects_the_test_classes_that_ran_it(self):
        r = self.select(NODE)
        self.assertEqual(['.|a.NodeTest', '.|a.StartsJavaTest', 'modules/m|m.PlugTest'], r['selected'])
        self.assertEqual(['.|a.StartsJavaTest'], r['always_run'])
        self.assertEqual([], r['fallback'])
        self.assertEqual(EVERY - set(r['selected']), set(r['skipped']))
        self.assertEqual({'selected': 6.0, 'skipped': 12.0}, r['seconds'])

    def test_todays_rule_is_reported_beside_it(self):
        r = self.select(PLUG)
        # a module's change: the core's tests, the module and the module that needs it, and every page test; not `far`
        self.assertEqual({'full': False, 'reason': 'changed: project', 'tests': len(EVERY) - 1, 'seconds': 16.0}, r['today'])
        self.assertNotIn('modules/far|f.FarTest', r['selected'] + r['skipped'])

    def test_several_files_add_up(self):
        self.assertEqual({'.|a.NodeTest', '.|a.OtherTest', 'modules/m|m.PlugTest'}, self.chosen(NODE, OTHER))

    def test_a_changed_test_class_selects_itself(self):
        self.assertEqual({'modules/user|u.UserTest'}, self.chosen('modules/user/src/test/java/u/UserTest.java'))

    def test_a_test_class_other_tests_use_is_a_helper(self):
        self.add_test('.|a.OtherTest', 'new NodeTest();')
        r = self.select('src/test/java/a/NodeTest.java')
        self.assertEqual(EVERY, set(r['selected']))
        self.assertEqual('test helper', r['fallback'][0]['rule'])

    def test_a_helper_of_a_module_selects_the_module_and_the_ones_that_need_it(self):
        self.write('modules/m/src/test/java/m/Fixture.java', 'package m;\nclass Fixture {}\n')
        self.assertEqual({'modules/m|m.PlugTest', 'modules/m|unbbayes.docs.PlugPageTest', 'modules/user|u.UserTest'},
                         self.chosen('modules/m/src/test/java/m/Fixture.java'))

    def test_a_new_test_class_always_runs(self):
        self.add_test('modules/m|m.NewTest')
        r = self.select(PLUG)
        self.assertEqual(['modules/m|m.NewTest'], r['not_in_map'])
        self.assertIn('modules/m|m.NewTest', r['selected'])

    def test_a_file_without_tests_named_like_a_test_is_not_a_test_class(self):
        self.write('src/test/java/a/TestData.java', 'package a;\nclass TestData {}\n')
        self.write('src/test/java/a/BaseTest.java', 'package a;\npublic abstract class BaseTest { @Test public void t() {} }\n')
        self.assertEqual([], self.select(NODE)['not_in_map'])

    def test_a_modules_page_test_is_one_of_unbbayes_docs(self):
        self.assertTrue(st.is_page_test('modules/m|unbbayes.docs.PlugPageTest'))
        self.assertFalse(st.is_page_test('modules/m|m.gui.NewModelPageTest'))  # a window's page (#4747)

    def test_a_docs_page_selects_the_page_tests_and_the_tests_that_read_pages(self):
        pages = {'.|unbbayes.docs.FirstPageTest', 'modules/m|unbbayes.docs.PlugPageTest', '.|a.ReadsPagesTest'}
        self.assertEqual(pages, self.chosen('docs/index.md'))
        self.assertEqual(pages, self.chosen('docs/old.md', status='D'))

    def test_a_test_that_reads_pages_through_helpers_is_found(self):
        self.add_test('.|a.ReadsPagesTest', 'Pages.all();')
        self.write('src/test/java/a/Pages.java', 'package a;\nclass Pages { Object all() { return Folder.PAGES; } }\n')
        self.write('src/test/java/a/Folder.java', 'package a;\nclass Folder { static final String PAGES = "docs"; }\n')
        self.assertIn('.|a.ReadsPagesTest', self.chosen('docs/index.md'))

    def test_files_the_map_cannot_answer_run_what_todays_rule_runs(self):
        for path, status, rule in (('pom.xml', 'M', 'build file or unknown file'),
                                   ('src/main/resources/a/Resources.properties', 'M', 'data file or build file of a module or the core'),
                                   (SHAPE, 'M', 'no test class seen running it (an interface, for example)'),
                                   ('src/main/java/a/New.java', 'M', 'new or unknown Java file'),
                                   (NODE, 'D', 'deleted file')):
            with self.subTest(path=path, status=status):
                r = self.select(path, status=status)
                self.assertEqual(EVERY, set(r['selected']))
                self.assertEqual([{'rule': rule, 'file': path, 'tests': len(EVERY)}], r['fallback'])

    def test_a_data_file_of_a_module_selects_the_module_and_the_core_tests_that_read_modules(self):
        module = {'modules/m|m.PlugTest', 'modules/m|unbbayes.docs.PlugPageTest', 'modules/user|u.UserTest'}
        self.assertEqual(module, self.chosen('modules/m/plugins/m/plugin.xml'))
        for body in ('new File("modules").listFiles();', 'read("modules/far/pom.xml");', 'Paths.get("..", "m", "plugins");'):
            with self.subTest(body=body):   # like CoreDescriptorCopiesTest
                self.add_test('.|a.OtherTest', body)
                self.assertEqual(module | {'.|a.OtherTest'}, self.chosen('modules/m/plugins/m/plugin.xml'))

    def test_a_java_file_selects_the_tests_that_read_sources_as_text(self):
        for body in ('read("src/main/java/a");', 'new File(root, "src/main");', 'Paths.get("src", "main", "java");', 'walk("src");'):
            with self.subTest(body=body):   # like ActionNamesInTextTest
                self.add_test('.|unbbayes.docs.FirstPageTest', body)
                self.assertEqual({'.|a.NodeTest', 'modules/m|m.PlugTest', '.|unbbayes.docs.FirstPageTest'}, self.chosen(NODE))
        self.add_test('.|unbbayes.docs.FirstPageTest', 'read("src/main/resources/a.txt"); read("src/test/resources/b.txt");')
        self.assertEqual({'.|a.NodeTest', 'modules/m|m.PlugTest'}, self.chosen(NODE))

    def test_a_modules_own_tests_that_read_its_sources_are_selected(self):
        self.add_test('modules/m|unbbayes.docs.PlugPageTest', 'read("src/main/java/m");')
        self.assertEqual({'modules/m|m.PlugTest', 'modules/m|unbbayes.docs.PlugPageTest', 'modules/user|u.UserTest'}, self.chosen(PLUG))
        # another module's test reads its own src/main, not this one's
        self.add_test('modules/user|u.UserTest', 'read("src/main/java/u");')
        self.assertEqual({'modules/far|f.FarTest'}, self.chosen(FAR))

    def test_the_tests_of_a_deleted_test_class_are_gone(self):
        (self.root / 'modules/far/src/test/java/f/FarTest.java').unlink()
        r = self.select('modules/far/src/test/java/f/FarTest.java', status='D')
        self.assertNotIn('modules/far|f.FarTest', r['selected'] + r['skipped'])

    def test_no_map_or_an_old_one_selects_what_todays_rule_runs(self):
        for coverage, now, rule in ((None, NOW, 'no coverage map'), (self.coverage, NOW + timedelta(hours=47), 'the map is 49 hours old')):
            with self.subTest(rule=rule):
                self.coverage = coverage
                r = self.select(NODE, now=now)
                self.assertEqual(EVERY, set(r['selected']))
                self.assertEqual([], r['skipped'])
                self.assertEqual(rule, r['fallback'][0]['rule'])

    def test_a_change_git_could_not_read_runs_everything(self):
        r = self.select()
        self.assertEqual([], r['skipped'])
        self.assertEqual('no changed files known', r['fallback'][0]['rule'])

    def test_a_dependency_the_poms_lack_runs_everything_and_says_so(self):
        self.ran(PLUG, 'modules/far|f.FarTest')
        r = self.select(PLUG)
        self.assertEqual([], r['skipped'])
        self.assertIn('a POM lacks a dependency: modules/far|f.FarTest', r['fallback'][0]['rule'])

    def test_a_copy_of_a_class_in_another_module_is_not_a_missing_dependency(self):
        self.ran(PLUG, 'modules/m|m.PlugTest', 'modules/far|f.FarTest')
        self.ran('modules/far/src/main/java/m/Plug.java', 'modules/m|m.PlugTest', 'modules/far|f.FarTest')
        self.assertEqual({'modules/m|m.PlugTest'}, self.chosen(PLUG))
        self.assertEqual({'modules/far|f.FarTest'}, self.chosen('modules/far/src/main/java/m/Plug.java'))


class ReportTest(Tree):

    def test_the_report_names_the_sets_and_every_fallback(self):
        self.add_test('.|a.NewTest')
        text = st.summary(self.select(NODE))
        self.assertIn('report only: every test ran', text)
        for line in ("| Today's rule runs | 10 | 18 |", '| The selection would run | 4 | 6 |', '| The selection would skip | 6 | 12 |',
                     'Selected by the change (2)', 'Always run (1)', 'Not in the map (1)', '- **core:** `a.NewTest`'):
            self.assertIn(line, text)
        self.assertNotIn("Decided by today's rule", text)
        self.assertIn('- build file or unknown file: `pom.xml`', st.summary(self.select('pom.xml')))

    def test_without_a_map_the_report_says_so(self):
        self.coverage = None
        self.assertIn('No coverage map was found.', st.summary(self.select(NODE)))

    def test_the_command_reads_the_change_from_git(self):
        def git(*args):
            subprocess.run(['git', '-C', str(self.root), '-c', 'user.name=t', '-c', 'user.email=t@example.org', *args], check=True, capture_output=True)
        self.write(NODE, 'package a;\nclass Node {}\n')
        self.write('docs/a page.md', 'text\n')
        git('init', '-q')
        git('add', '.')
        git('commit', '-qm', 'one')
        (self.root / 'docs/a page.md').rename(self.root / 'docs/moved.md')
        self.write(NODE, 'package a;\nclass Node { int x; }\n')
        git('add', '-A')
        git('commit', '-qm', 'two')
        self.assertEqual({'docs/a page.md': 'D', 'docs/moved.md': 'M', NODE: 'M'}, st.changed_files(self.root, 'HEAD^1', 'HEAD'))
        self.assertEqual({}, st.changed_files(self.root, 'no-such-commit', 'HEAD'))
        out = self.root / 'selection.json'
        run = subprocess.run([sys.executable, str(HERE / 'select_tests.py'), 'report', '--root', str(self.root), '--map', 'none.json',
                              '--base', 'HEAD^1', '-o', str(out)], capture_output=True, text=True)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual('no coverage map', json.loads(out.read_text(encoding='utf-8'))['fallback'][0]['rule'])


class FetchTest(unittest.TestCase):

    @staticmethod
    def artifact(number, created, branch='main', fork=False, expired=False):
        return {'id': number, 'created_at': created, 'expired': expired,
                'workflow_run': {'head_branch': branch, 'repository_id': 1, 'head_repository_id': 2 if fork else 1}}

    def test_only_a_map_of_this_repositorys_main_counts(self):
        found = [self.artifact(1, '2026-12-23T10:00:00Z'), self.artifact(2, '2026-12-24T10:00:00Z'), self.artifact(3, '2026-12-25T10:00:00Z', expired=True),
                 self.artifact(4, '2026-12-25T10:00:00Z', branch='trial'), self.artifact(5, '2026-12-25T10:00:00Z', fork=True)]
        self.assertEqual(2, st.newest(found)['id'])
        self.assertIsNone(st.newest(found[2:]))

    def test_it_reads_the_map_from_the_archive(self):
        archive = io.BytesIO()
        with zipfile.ZipFile(archive, 'w') as z:
            z.writestr('coverage-map.json', '{"format":1}')
        answers = {'repos/o/r/actions/artifacts?name=coverage-map&per_page=30': json.dumps({'artifacts': [self.artifact(7, '2026-12-24T10:00:00Z')]}).encode(),
                   'repos/o/r/actions/artifacts/7/zip': archive.getvalue()}
        self.assertEqual('{"format":1}', st.fetch('o/r', answers.__getitem__))
        self.assertIsNone(st.fetch('o/r', lambda path: b'{"artifacts": []}'))


class WiringTest(unittest.TestCase):
    """The report is a step at the end of the `headless` job, on pull requests, and can't fail or skip anything."""

    def setUp(self):
        self.job = re.search(r'^  headless:\n(.*?)^  \S', BUILD, re.S | re.M).group(1)
        self.steps = re.split(r'^      - ', self.job, flags=re.M)
        self.step = next(s for s in self.steps if 'select_tests.py' in s)

    def test_it_runs_on_pull_requests_after_the_tests_and_cannot_fail_the_job(self):
        self.assertIn("if: always() && github.event_name == 'pull_request'", self.step)
        self.assertIn('continue-on-error: true', self.step)
        self.assertIn('timeout-minutes: 2', self.step)
        tests = next(s for s in self.steps if s.startswith('name: Test headless'))
        self.assertLess(self.steps.index(tests), self.steps.index(self.step))

    def test_the_job_has_the_base_commit_and_may_read_artifacts(self):
        self.assertIn('fetch-depth: 2', self.job)
        self.assertRegex(self.job, r'actions: read')
        self.assertIn('--base HEAD^1', self.step)

    def test_the_report_is_kept_for_the_count_of_misses(self):
        self.assertIn('name: test-selection-a${{ github.run_attempt }}', self.job)

    def test_no_other_part_of_the_build_reads_it(self):
        self.assertEqual(2, BUILD.count('select_tests.py '), 'only fetch and report, in one step: this stage skips nothing')


if __name__ == '__main__':
    unittest.main()

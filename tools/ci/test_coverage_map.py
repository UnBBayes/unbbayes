"""The coverage map (#2819): the parts, the join, and its wiring in the nightly Build.

Run: python3 tools/ci/test_coverage_map.py
"""
import contextlib
import fnmatch
import importlib.util
import io
import json
import re
import tempfile
import unittest
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
spec = importlib.util.spec_from_file_location('coverage_map', HERE / 'coverage_map.py')
cm = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cm)
BUILD = (ROOT / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
NOW = datetime(2026, 12, 24, 3, 40, tzinfo=timezone.utc)


class PartTest(unittest.TestCase):

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.write('src/main/java/a/Node.java', 'package a;\npublic class Node { static class Inner {} }\nclass Helper {}\n')
        self.write('src/main/java/a/Unused.java', 'package a;\ninterface Unused {}\n')
        self.write('modules/m/src/main/java/m/Plug.java', 'package m;\npublic final class Plug {}\n')
        self.write('modules/m/src/test/java/m/PlugTest.java', 'package m;\npublic class PlugTest {}\n')
        self.write('modules/m/target/generated/m/Plug.java', 'package m;\nclass Plug {}\n')
        self.write('web/src/main/java/w/Page.java', 'package w;\nclass Page {}\n')

    def write(self, name, text):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding='utf-8')

    def ran(self, module, test, classes, seconds='1.5', tests=3):
        """What one test class leaves: its surefire report and, unless classes is None, its list."""
        self.write('%starget/surefire-reports/TEST-%s.xml' % (module, test), '<testsuite name="%s" tests="%d" time="%s"/>' % (test, tests, seconds))
        if classes is not None:
            self.write('%starget/coverage-map/%s.txt' % (module, test), '\n'.join(classes) + '\n')

    def test_a_part_names_the_source_files_each_test_class_ran(self):
        self.ran('', 'a.NodeTest', ['a.Node$Inner', 'a.NodeTest', 'org.other.Library'])
        self.ran('modules/m/', 'm.PlugTest', ['a.Helper', 'm.Plug', 'm.PlugTest'], seconds='1,002.5')
        p = cm.part(self.root, 'rest', 60)
        self.assertEqual({'seconds': 1.5, 'files': ['src/main/java/a/Node.java'], 'process': False}, p['tests']['.|a.NodeTest'])
        # Helper is a second class in Node.java; the copy under target/ is not a source
        self.assertEqual({'seconds': 1002.5, 'files': ['modules/m/src/main/java/m/Plug.java', 'src/main/java/a/Node.java'], 'process': False},
                         p['tests']['modules/m|m.PlugTest'])
        self.assertEqual(['modules/m/src/main/java/m/Plug.java', 'src/main/java/a/Node.java', 'src/main/java/a/Unused.java'], p['sources'])

    def test_a_class_two_modules_hold_counts_for_both_files(self):
        self.write('modules/m/src/main/java/a/Node.java', 'package a;\npublic class Node {}\n')
        self.ran('', 'a.NodeTest', ['a.Node'])
        self.assertEqual(['modules/m/src/main/java/a/Node.java', 'src/main/java/a/Node.java'], cm.part(self.root, 'x')['tests']['.|a.NodeTest']['files'])

    def test_what_always_runs(self):
        self.ran('', 'a.CoveredTest', ['a.Node'])
        self.ran('', 'a.NoListTest', None)                                  # the agent failed in its JVM
        self.ran('', 'a.OnlyLibrariesTest', ['org.other.Library'])          # it may read files: no change could select it
        self.ran('', 'a.SecondJavaTest', ['a.Node', cm.STARTED_PROCESS])    # what the second Java ran is not in the list
        self.ran('', 'a.EmptyTest', ['a.Node'], tests=0)
        self.ran('tools/ci/agent/', 'x.ToolTest', ['a.Node'])               # not one of the Build's tests
        m = cm.merge([cm.part(self.root, 'build')], 'abc', now=NOW)
        self.assertEqual(['a.CoveredTest', 'a.NoListTest', 'a.OnlyLibrariesTest', 'a.SecondJavaTest'], [t['class'] for t in m['tests']])
        self.assertEqual([1, 2, 3], m['always_run'])
        self.assertEqual([0, 3], m['sources']['src/main/java/a/Node.java']['tests'])


def a_part(name, tests, sources=('src/main/java/a/Node.java', 'modules/m/src/main/java/m/Plug.java')):
    full = {k: {'seconds': 2.0, 'files': v, 'process': False} for k, v in tests.items()}
    return {'format': cm.FORMAT, 'name': name, 'test_step_seconds': 90, 'sources': list(sources), 'tests': full}


class MergeTest(unittest.TestCase):

    def test_the_map_names_commit_time_modules_and_missing_parts(self):
        m = cm.merge([a_part('build', {'.|a.NodeTest': ['src/main/java/a/Node.java']})], 'abc', 'https://run', ['build', 'rest'], now=NOW)
        self.assertEqual(('abc', '2026-12-24T03:40:00Z', 'https://run', ['rest']), (m['commit'], m['built_at'], m['run_url'], m['missing_parts']))
        self.assertEqual({'module': '.', 'tests': [0]}, m['sources']['src/main/java/a/Node.java'])
        self.assertEqual({'module': 'modules/m', 'tests': []}, m['sources']['modules/m/src/main/java/m/Plug.java'])      # known, and no test runs it
        text = cm.summary(m)
        self.assertIn('**Incomplete:** no part from rest', text)
        self.assertIn('| Runner minutes of the test steps, with the coverage agent | 1.5 |', text)

    def test_a_test_class_in_two_parts_keeps_both_lists(self):
        node, plug = 'src/main/java/a/Node.java', 'modules/m/src/main/java/m/Plug.java'
        m = cm.merge([a_part('p', {'modules/m|m.T': [node]}), a_part('q', {'modules/m|m.T': [plug]})], 'abc', now=NOW)
        self.assertEqual(([0], [0], [], 4.0), (m['sources'][node]['tests'], m['sources'][plug]['tests'], m['always_run'], m['tests'][0]['seconds']))
        m = cm.merge([a_part('p', {'modules/m|m.T': [node]}), a_part('q', {'modules/m|m.T': None})], 'abc', now=NOW)
        self.assertEqual([0], m['always_run'])          # half a list is not enough to skip it

    def test_a_part_of_another_format_is_refused(self):
        with self.assertRaises(SystemExit):
            cm.merge([dict(a_part('p', {}), format=99)], 'abc')

    def test_the_command_joins_the_parts_of_every_artifact_folder(self):
        with tempfile.TemporaryDirectory() as d:
            for name in ('build', 'rest'):
                (Path(d) / name).mkdir()
                (Path(d) / name / ('part-%s.json' % name)).write_text(json.dumps(a_part(name, {'.|a.%sTest' % name: []})), encoding='utf-8')
            out, page = Path(d) / 'map.json', Path(d) / 'summary.md'
            with contextlib.redirect_stdout(io.StringIO()):
                cm.main(['merge', d, '--commit', 'abc', '--expect', 'build,rest', '--summary', str(page), '-o', str(out)])
            self.assertEqual([], json.loads(out.read_text(encoding='utf-8'))['missing_parts'])
            self.assertIn('### Coverage map', page.read_text(encoding='utf-8'))
            with self.assertRaises(SystemExit), tempfile.TemporaryDirectory() as empty:
                cm.main(['merge', empty, '--commit', 'abc', '-o', str(out)])


class WiringTest(unittest.TestCase):

    def test_the_agent_excludes_no_class_of_ours(self):
        """A production class in an excluded package would look as if no test ran it."""
        agent = (HERE / 'coverage-map-agent/src/main/java/unbbayes/ci/coverage/CoverageAgent.java').read_text(encoding='utf-8')
        patterns = ''.join(re.findall(r'"([^"]*)"', re.search(r'EXCLUDES = (.*?);', agent, re.S).group(1))).split(':')
        self.assertGreater(len(patterns), 5)
        ours = cm.production_sources(ROOT)
        self.assertGreater(len(ours), 2000)
        self.assertEqual([], [c for c in ours for p in patterns if fnmatch.fnmatchcase(c, p)])
        self.assertIn('STARTED_PROCESS = "%s"' % cm.STARTED_PROCESS, agent)

    def steps(self, job):
        body = re.search(r'\n  %s:\n(.*?)(?=\n  [\w-]+:\n|\Z)' % job, BUILD, re.S).group(1)
        return {s.split('\n', 1)[0]: s for s in re.split(r'\n      - name: ', body)[1:]}

    def test_only_the_nightly_measures_and_a_failure_stops_no_test(self):
        for job, test_step in (('build', 'Test'), ('modules-shard', "Test the shard's modules")):
            steps = self.steps(job)
            for name in ('Build the coverage-map agent (nightly)', 'Keep the coverage part (nightly)', 'Upload the coverage part (nightly)'):
                self.assertIn("github.event_name == 'schedule'", steps[name], (job, name))
                self.assertIn('continue-on-error: true', steps[name], (job, name))
            # empty unless the nightly's step built it, so every other run has the class-timeout agent alone
            self.assertRegex(steps[test_step], r'class-timeouts\.properties \$\{\{ env\.COVERAGE_AGENT \}\}\n')

    def test_the_map_job_runs_at_night_and_opens_no_failure_notice(self):
        job = re.search(r'\n  coverage-map:\n(.*?)\n  [\w-]+:\n', BUILD, re.S).group(1)
        self.assertIn("github.event_name == 'schedule'", job)
        self.assertIn('needs: [build, modules-shard]', job)
        self.assertIn('continue-on-error: true', job)
        report = re.search(r'\n  nightly-report:\n(.*)', BUILD, re.S).group(1)
        self.assertNotIn('coverage-map', re.search(r'needs: \[(.*?)\]', report).group(1))


if __name__ == '__main__':
    unittest.main()

"""The count of misses of the test selection (#2820), on made-up Builds.

Run: python3 tools/ci/test_count_misses.py
"""
import io
import json
import sys
import unittest
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import count_misses as cm

MEBN = 'modules/unbbayes.prs.mebn|m.MebnTest'
QUERY = 'modules/unbbayes.gui.mebn.ontology.protege|p.ProtegeGuiQueryPathTest'
PROTEGE = 'modules/unbbayes.gui.mebn.ontology.protege|p.OtherTest'
SECONDS = {'.|a.FastTest': 5.0, '.|a.SlowTest': 60.0, MEBN: 80.0, QUERY: 100.0, PROTEGE: 30.0}


def suite(name, failures=0, errors=0):
    return '<testsuite name="%s" tests="3" failures="%d" errors="%d"/>' % (name, failures, errors)


def job(name, start, end, conclusion='success'):
    at = '2026-12-25T10:%02d:%02dZ'
    return {'name': name, 'conclusion': conclusion, 'started_at': at % divmod(start, 60), 'completed_at': at % divmod(end, 60)}


class FakeGitHub:

    def __init__(self):
        self.prs, self.run_list, self.files, self.job_lists = [], [], {}, {}
        nightly = {'format': 1, 'tests': [{'module': k.split('|')[0], 'class': k.split('|')[1], 'seconds': v} for k, v in SECONDS.items()]}
        self.files[1] = {'coverage-map': {'coverage-map.json': json.dumps(nightly)}}

    def pull_request(self, number, merged='2026-12-25T12:00:00Z', branch=None):
        self.prs.append({'number': number, 'headRefName': branch or 'b%d' % number, 'mergedAt': merged, 'title': 't'})

    def build(self, run, event, branch, conclusion, created='2026-12-25T10:00:00Z', selected=None, skipped=(), jobs=(), mapped=True, attempt=1, **artifacts):
        self.run_list.insert(0, {'id': run, 'event': event, 'head_branch': branch, 'conclusion': conclusion, 'created_at': created, 'run_attempt': attempt})
        self.files[run] = {name.replace('_', '-'): files for name, files in artifacts.items()}
        if selected is not None:
            chosen = {'selected': sorted(selected), 'skipped': sorted(skipped), 'map': {'run_url': 'https://github.com/o/r/actions/runs/1'} if mapped else None}
            self.files[run]['test-selection-a1'] = {'selection.json': json.dumps(chosen)}
        self.job_lists[run] = list(jobs)

    def merged(self, since):
        return self.prs

    def runs(self, event, since, status=None, branch=None):
        return [r for r in self.run_list if r['event'] == event and status in (None, r['conclusion']) and branch in (None, r['head_branch'])]

    def artifacts(self, run):
        return [{'name': name, 'id': (run, name), 'expired': False, 'created_at': '1'} for name in self.files[run]]

    def jobs(self, run):
        return self.job_lists[run]

    def archive(self, artifact):
        run, name = artifact['id']
        data = io.BytesIO()
        with zipfile.ZipFile(data, 'w') as z:
            for path, text in self.files[run][name].items():
                z.writestr(path, text)
        return zipfile.ZipFile(data)


class MissesTest(unittest.TestCase):

    def setUp(self):
        self.github = FakeGitHub()
        self.github.pull_request(7)

    def rows(self):
        return [(n, where, test, verdict) for n, where, _, test, verdict in cm.collect(self.github, '2026-12-25T00:00:00Z')['failures']]

    def test_a_failed_test_class_is_selected_missed_or_outside_todays_rule(self):
        reports = {'surefire-reports/TEST-a.SlowTest.xml': suite('a.SlowTest', failures=1), 'surefire-reports/TEST-a.FastTest.xml': suite('a.FastTest', errors=1),
                   'surefire-reports/TEST-a.GoodTest.xml': suite('a.GoodTest'), 'surefire-reports/a.SlowTest.txt': 'text'}
        modules = {'unbbayes.prs.mebn/target/surefire-reports/TEST-m.MebnTest.xml': suite('m.MebnTest', failures=2)}
        self.github.build(20, 'pull_request', 'b7', 'failure', selected={'.|a.FastTest'}, skipped={'.|a.SlowTest'},
                          surefire_reports=reports, surefire_reports_modules_rest=modules)
        self.assertEqual([(7, 'pull request', '.|a.FastTest', 'selected'), (7, 'pull request', '.|a.SlowTest', 'MISSED'),
                          (7, 'pull request', MEBN, "not in today's rule")], self.rows())

    def test_a_nested_class_counts_as_its_outer_class(self):
        self.github.build(20, 'pull_request', 'b7', 'failure', selected=(), skipped={'.|a.SlowTest'},
                          surefire_reports={'TEST-a.SlowTest$Inner.xml': suite('a.SlowTest$Inner', failures=1)})
        self.assertEqual([(7, 'pull request', '.|a.SlowTest', 'MISSED')], self.rows())

    def test_a_failure_in_the_merge_queue_counts_against_the_pull_requests_last_selection(self):
        self.github.build(20, 'pull_request', 'b7', 'success', selected={'.|a.SlowTest'})
        self.github.build(21, 'pull_request', 'b7', 'success', created='2026-12-25T11:00:00Z', selected=(), skipped={'.|a.SlowTest'})
        failed = {'TEST-a.SlowTest.xml': suite('a.SlowTest', failures=1)}
        self.github.build(22, 'merge_group', 'gh-readonly-queue/main/pr-7-abc', 'failure', surefire_reports_headless=failed)
        self.github.build(23, 'merge_group', 'gh-readonly-queue/main/pr-8-abc', 'failure', surefire_reports_headless=failed)   # not merged, or no report
        self.assertEqual([(7, 'merge queue', '.|a.SlowTest', 'MISSED')], self.rows())

    def test_only_a_selection_from_a_map_counts(self):
        self.github.build(20, 'pull_request', 'b7', 'success', selected={'.|a.SlowTest'}, mapped=False)
        self.github.pull_request(8)
        self.github.build(21, 'pull_request', 'b8', 'success')
        self.assertEqual({}, cm.collect(self.github, '')['covered'])

    def test_a_branch_name_used_twice_goes_to_the_first_merge_after_the_build(self):
        self.github.prs.clear()
        self.github.pull_request(7, merged='2026-12-25T10:30:00Z', branch='same')
        self.github.pull_request(9, merged='2026-12-25T12:00:00Z', branch='same')
        self.github.build(20, 'pull_request', 'same', 'success', selected={'.|a.FastTest'})
        self.github.build(21, 'pull_request', 'same', 'success', created='2026-12-25T11:00:00Z', selected={'.|a.SlowTest'})
        covered = cm.collect(self.github, '')['covered']
        self.assertEqual({7: ['.|a.FastTest'], 9: ['.|a.SlowTest']}, {n: s['selected'] for n, s in covered.items()})

    def test_a_build_that_was_run_again_does_not_count_for_the_time(self):
        jobs = [job('build', 0, 100), job('plugins', 0, 90)]
        for run, attempt, saved in ((20, 1, [(7, (10, 60), (10, 60))]), (21, 2, [(7, (10, 60), (10, 60))])):
            self.github.build(run, 'pull_request', 'b7', 'success', selected={'.|a.FastTest'}, skipped={'.|a.SlowTest'}, jobs=jobs if attempt == 1 else [], attempt=attempt)
            self.assertEqual(saved, cm.collect(self.github, '')['savings'])

    def test_a_failure_on_main_names_the_pull_requests_since_the_last_green_nightly(self):
        self.github.pull_request(8, merged='2026-12-25T13:00:00Z')
        self.github.pull_request(9, merged='2026-12-26T09:00:00Z')
        for n, chosen in ((7, ()), (8, {'.|a.SlowTest'}), (9, ())):
            self.github.build(20 + n, 'pull_request', 'b%d' % n, 'success', selected=chosen, skipped={'.|a.SlowTest'} - set(chosen))
        self.github.build(1, 'schedule', 'main', 'success', created='2026-12-25T12:30:00Z', coverage_map=self.github.files[1]['coverage-map'])
        self.github.build(40, 'schedule', 'main', 'failure', created='2026-12-26T10:00:00Z', surefire_reports={'TEST-a.SlowTest.xml': suite('a.SlowTest', failures=1)})
        self.assertEqual([(40, '.|a.SlowTest', [8], [9])], cm.collect(self.github, '')['main'])

    def test_a_failed_job_without_a_failed_test_class_is_listed(self):
        self.github.build(20, 'pull_request', 'b7', 'failure', selected={'.|a.FastTest'}, jobs=[job('plugins', 0, 60, 'failure'), job('modules', 0, 9, 'failure')])
        r = cm.collect(self.github, '')
        self.assertEqual([(7, 'pull request', 20, 'plugins')], r['unread'])
        self.assertIn('- #7, pull request: `plugins` in [this Build](https://github.com/o/r/actions/runs/20)', cm.report(r, 'o/r', 'x'))


    def test_a_failed_job_without_a_failed_test_class_is_listed_beside_failed_tests_of_other_jobs(self):
        names = ('build', 'headless', 'newer-java (25, 27)', 'modules shard (rest)', 'modules shard (protege)', 'modules shard (protege-query)', 'plugins')
        self.github.build(20, 'pull_request', 'b7', 'failure', selected={'.|a.FastTest'}, jobs=[job(n, 0, 60, 'failure') for n in names] + [job('client', 0, 9)],
                          surefire_reports={'TEST-a.SlowTest.xml': suite('a.SlowTest', failures=1)},
                          surefire_reports_headless={'TEST-a.SlowTest.xml': suite('a.SlowTest')},
                          surefire_reports_java_27={'TEST-a.SlowTest.xml': suite('a.SlowTest', errors=1)},
                          surefire_reports_modules_protege={'x/target/TEST-p.OtherTest.xml': suite('p.OtherTest', failures=1)})
        self.assertEqual(['headless', 'modules shard (protege-query)', 'modules shard (rest)', 'plugins'], [u[3] for u in cm.collect(self.github, '')['unread']])

    def test_a_job_that_ran_into_its_time_limit_is_listed(self):
        self.github.build(20, 'pull_request', 'b7', 'failure', selected={'.|a.FastTest'}, jobs=[job(cm.NEWER_JAVA, 0, 2700, 'cancelled'), job('build', 0, 60)])
        self.assertEqual([(7, 'pull request', 20, cm.NEWER_JAVA)], cm.collect(self.github, '')['unread'])

    def test_the_artifacts_belong_to_the_jobs_of_the_build(self):
        for artifact, name in (('surefire-reports', 'build'), ('surefire-reports-headless', 'headless'), ('surefire-reports-java-25', cm.NEWER_JAVA),
                               ('surefire-reports-modules-rest', 'modules shard (rest)'), ('surefire-reports-modules-released-core', 'modules-released-core / test'),
                               ('surefire-reports-learning-macos', 'learning-macos'), ('plugin-check', 'plugins'), ('coverage-map', None)):
            self.assertEqual(name, cm.job_of(artifact))


class LimitsTest(unittest.TestCase):
    """GitHub lists at most 1000 of anything: none may be left out silently."""

    def github(self, builds):
        """A GitHub with these times of Builds, newest first, that answers like the real one."""
        found = [{'id': i, 'created_at': t} for i, t in enumerate(sorted(builds, reverse=True))]

        class Limited(cm.GitHub):
            def __init__(self):
                self.repo = 'o/r'

            def call(self, path):
                asked = dict(x.split('=') for x in path.split('?')[1].split('&'))
                since, until = asked['created'].split('..')
                hits = [r for r in found if since <= r['created_at'] and (until == '*' or r['created_at'] <= until)][:1000]
                start = 100 * (int(asked['page']) - 1)
                return json.dumps({'workflow_runs': hits[start:start + 100]})

        return Limited()

    def test_all_builds_are_found_above_the_limit(self):
        for number in (0, 99, 100, 1000, 1001, 2500):
            builds = ['2026-12-25T%02d:%02d:%02dZ' % (i // 2 // 3600, i // 2 // 60 % 60, i // 2 % 60) for i in range(number)]   # two in each second
            runs = self.github(builds).runs('pull_request', '2026-12-25T00:00:00Z')
            self.assertEqual(sorted(builds, reverse=True), [r['created_at'] for r in runs])

    def test_too_many_in_one_second_stops_with_a_message(self):
        with self.assertRaises(SystemExit):
            self.github(['2026-12-25T00:00:01Z'] * 1200).runs('pull_request', '2026-12-25T00:00:00Z')

    def test_a_list_that_is_not_whole_stops_with_a_message(self):
        github = self.github([])
        github.kept = lambda name, path: json.dumps({'total_count': 130, 'jobs': [{}] * 100})
        with self.assertRaises(SystemExit):
            github.jobs(5)


class SavingTest(unittest.TestCase):

    def test_a_job_runs_the_tests_of_its_modules(self):
        self.assertEqual({'.|a.FastTest', '.|a.SlowTest'}, cm.tests_of_job('build', SECONDS))
        self.assertEqual({MEBN}, cm.tests_of_job('modules shard (rest)', SECONDS))
        # the Protégé editor's module is split between two shards by test class
        self.assertEqual({QUERY}, cm.tests_of_job('modules shard (protege-query)', SECONDS))
        self.assertEqual({PROTEGE}, cm.tests_of_job('modules shard (protege)', SECONDS))
        self.assertIsNone(cm.tests_of_job('plugins', SECONDS))
        self.assertIsNone(cm.tests_of_job('modules shard (gone)', SECONDS))

    def test_the_saving_is_how_much_earlier_the_last_job_ends(self):
        jobs = [job('build', 0, 200), job('plugins', 0, 150), job('modules shard (protege)', 50, 300), job('modules', 305, 315)]
        chosen = {'selected': ['.|a.FastTest'], 'skipped': ['.|a.SlowTest', PROTEGE]}
        # the shard has no test class left, so it goes away and the check after it ends at 65; `build` ends at 140, so `plugins`, at 150, is the last
        wall, runner = cm.saving(jobs, chosen, SECONDS)
        self.assertEqual((315 - 150, 250 + 60), (wall, runner))

    def test_newer_java_is_shortened_only_when_asked(self):
        jobs = [job('newer-java (25, 27)', 0, 300), job('build', 0, 200)]
        chosen = {'selected': [], 'skipped': ['.|a.SlowTest']}
        self.assertEqual((0, 60), cm.saving(jobs, chosen, SECONDS))
        self.assertEqual((60, 120), cm.saving(jobs, chosen, SECONDS, newer_java=True))

    def test_a_shard_with_two_threads_gains_half(self):
        chosen = {'selected': ['modules/unbbayes.prs.mebn|m.OtherTest'], 'skipped': [MEBN]}
        self.assertEqual((40, 40), cm.saving([job('modules shard (rest)', 0, 300)], chosen, SECONDS))

    def test_the_report_has_the_median_and_the_90th_percentile(self):
        r = {'merged': 12, 'covered': {n: {'skipped': []} for n in range(10)}, 'main': [], 'unread': [],
             'savings': [(n, (10.0 * n, 20.0 * n), (30.0 * n, 0)) for n in range(1, 11)],
             'failures': [(1, 'pull request', 5, '.|a.FastTest', 'selected'), (2, 'merge queue', 6, MEBN, 'MISSED')]}
        text = cm.report(r, 'o/r', 'now')
        for line in ('since now: 12. With a selection from a coverage map: **10**', '| **Of these, missed by the selection** | **1** |', '| Whole Build | 55 | 90 |',
                     '| #2 | [merge queue](https://github.com/o/r/actions/runs/6) | `m.MebnTest` (modules/unbbayes.prs.mebn) | **MISSED** |'):
            self.assertIn(line, text)
        self.assertLess(text.index('MISSED**'), text.index('a.FastTest'))


if __name__ == '__main__':
    unittest.main()

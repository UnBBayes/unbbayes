"""Tests of modules-shard.py and surefire-counts.py (#1508). Run: python3 tools/ci/test_ci_tools.py"""
import importlib.util
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent


def load(name, file):
    spec = importlib.util.spec_from_file_location(name, HERE / file)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


shard = load('shard', 'modules-shard.py')
counts = load('counts', 'surefire-counts.py')


class ShardTest(unittest.TestCase):
    def test_the_real_modules_are_split_with_none_lost_or_doubled(self):
        modules = shard.all_modules()
        self.assertGreater(len(modules), 30)
        self.assertEqual(len(modules), len(shard.check(modules)))

    def test_a_new_module_joins_rest(self):
        modules = shard.all_modules() + ['brand.new.module']
        self.assertIn('brand.new.module', shard.shard_modules('rest', modules))
        shard.check(modules)

    def test_a_slow_module_that_left_modules_pom_is_reported(self):
        modules = [m for m in shard.all_modules() if m != 'OptimizerUtils']
        with self.assertRaises(SystemExit):
            shard.shard_modules('optimizer', modules)

    def test_commented_out_modules_are_ignored(self):
        with tempfile.TemporaryDirectory() as d:
            pom = Path(d) / 'pom.xml'
            pom.write_text('<modules><module>a</module><!-- <module>b</module> --><module>c/d</module></modules>')
            self.assertEqual(['a', 'c/d'], shard.all_modules(pom))

    def test_unknown_shard_is_refused(self):
        with self.assertRaises(SystemExit):
            shard.shard_modules('nope', shard.all_modules())

    def test_the_protege_editor_is_split_by_test_class(self):
        self.assertEqual('ProtegeGuiQueryPathTest', shard.test_filter('protege-query'))
        self.assertEqual('!ProtegeGuiQueryPathTest', shard.test_filter('protege'))
        self.assertEqual('', shard.test_filter('rest'))
        module = 'unbbayes.gui.mebn.ontology.protege'
        self.assertEqual([module], shard.shard_modules('protege-query', shard.all_modules()))
        self.assertNotIn(module, shard.shard_modules('rest', shard.all_modules()))

    def test_a_split_shard_naming_a_missing_test_class_is_refused(self):
        saved = shard.SPLIT
        try:
            shard.SPLIT = {'unbbayes.gui.mebn.ontology.protege': {'protege-query': ['RenamedAwayTest'], 'protege': None}}
            with self.assertRaises(SystemExit):
                shard.check(shard.all_modules())
        finally:
            shard.SPLIT = saved

    def test_a_split_needs_exactly_one_catch_all_shard(self):
        saved = shard.SPLIT
        try:
            shard.SPLIT = {'unbbayes.gui.mebn.ontology.protege': {'protege-query': None, 'protege': None}}
            with self.assertRaises(SystemExit):
                shard.check(shard.all_modules())
        finally:
            shard.SPLIT = saved

    def test_the_two_sbn_modules_have_their_own_shards(self):
        """#1575: MarkovEngine and unbbayes.prs.sbn/cli ran one after the other in one shard (the critical path)."""
        modules = shard.all_modules()
        self.assertEqual(['MarkovEngine'], shard.shard_modules('markov-sbn', modules))
        self.assertEqual(['unbbayes.prs.sbn/cli'], shard.shard_modules('sbn-cli', modules))
        self.assertNotIn('unbbayes.prs.sbn/cli', shard.shard_modules('rest', modules))
        self.assertNotIn('MarkovEngine', shard.shard_modules('rest', modules))
        self.assertEqual('', shard.test_filter('markov-sbn') + shard.test_filter('sbn-cli'))
        # still a partition: every module in exactly one shard
        self.assertEqual(len(modules), len(shard.check(modules)))

    def test_the_build_matrix_lists_every_shard(self):
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        self.assertIn('shard: [%s]' % ', '.join(shard.SHARDS), yml)


class CountsTest(unittest.TestCase):
    def report(self, root, module, name, tests, failures=0, errors=0, skipped=0):
        reports = Path(root) / module / 'target' / 'surefire-reports'
        reports.mkdir(parents=True, exist_ok=True)
        (reports / ('TEST-%s.xml' % name)).write_text(
            '<testsuite tests="%d" failures="%d" errors="%d" skipped="%d"/>' % (tests, failures, errors, skipped))

    def test_counts_are_summed_per_module(self):
        with tempfile.TemporaryDirectory() as d:
            self.report(d, 'm1', 'A', 3, skipped=1)
            self.report(d, 'm1', 'B', 4, failures=1)
            self.report(d, 'm2', 'C', 5)
            got = counts.count(d)
            self.assertEqual([[7, 1, 0, 1], [5, 0, 0, 0]], [got[k] for k in sorted(got)])
            self.assertEqual(12, sum(row[0] for row in got.values()))

    def test_merge_adds_shards_and_refuses_a_module_twice(self):
        with tempfile.TemporaryDirectory() as d:
            a, b, c = (Path(d) / n for n in ('a.tsv', 'b.tsv', 'c.tsv'))
            a.write_text('module\ttests\tfailures\terrors\tskipped\nm1\t3\t0\t0\t1\n')
            b.write_text('module\ttests\tfailures\terrors\tskipped\nm2\t5\t0\t0\t0\n')
            c.write_text('module\ttests\tfailures\terrors\tskipped\nm1\t1\t0\t0\t0\n')
            merged = counts.merge([a, b])
            self.assertEqual({'m1': [3, 0, 0, 1], 'm2': [5, 0, 0, 0]}, merged)
            self.assertTrue(counts.tsv(merged, total_row=True).endswith('TOTAL (2 modules)\t8\t0\t0\t1'))
            with self.assertRaises(SystemExit):
                counts.merge([a, c])


    def test_compare_reports_any_difference_between_two_runs(self):
        with tempfile.TemporaryDirectory() as d:
            a, b, c = (Path(d) / n for n in ('a.tsv', 'b.tsv', 'c.tsv'))
            head = 'module\ttests\tfailures\terrors\tskipped\n'
            a.write_text(head + 'm1\t3\t0\t0\t1\nm2\t5\t0\t0\t0\n')
            b.write_text(head + 'm2\t5\t0\t0\t0\nm1\t3\t0\t0\t1\n')
            c.write_text(head + 'm1\t3\t0\t1\t1\n')
            self.assertEqual([], counts.compare(a, b))
            self.assertEqual(2, len(counts.compare(a, c)))

    def test_a_module_split_across_shards_is_counted_as_one(self):
        with tempfile.TemporaryDirectory() as d:
            self.report(d, 'm1', 'A', 19)
            got = counts.count(d, 'protege')
            self.assertEqual([[19, 0, 0, 0]], list(got.values()))
            self.assertTrue(next(iter(got)).endswith('/m1#protege'))
            a, b, c = (Path(d) / n for n in ('a.tsv', 'b.tsv', 'c.tsv'))
            a.write_text('module\ttests\tfailures\terrors\tskipped\nm1#protege\t19\t0\t0\t0\nm2\t5\t0\t0\t0\n')
            b.write_text('module\ttests\tfailures\terrors\tskipped\nm1#protege-query\t2\t0\t0\t0\n')
            c.write_text('module\ttests\tfailures\terrors\tskipped\nm1\t21\t0\t0\t0\n')
            self.assertTrue(counts.tsv(counts.merge([a, b]), total_row=True).endswith('TOTAL (2 modules)\t26\t0\t0\t0'))
            with self.assertRaises(SystemExit):
                counts.merge([a, c])


class VerifyTest(unittest.TestCase):
    def shard_dirs(self, root, statuses):
        for name, status in statuses.items():
            d = Path(root) / ('surefire-counts-%s' % name)
            d.mkdir()
            if status is not None:
                (d / 'shard-status.txt').write_text(status + '\n')

    def with_counts(self, root, rows):
        for name in shard.SHARDS:
            d = Path(root) / ('surefire-counts-%s' % name)
            d.mkdir(exist_ok=True)
            (d / 'shard-status.txt').write_text('success\n')
            (d / 'surefire-counts.tsv').write_text(
                'module\ttests\tfailures\terrors\tskipped\n' + rows.get(name, 'm-%s\t1\t0\t0\t0\n' % name))

    def test_all_shards_reporting_success_pass(self):
        with tempfile.TemporaryDirectory() as d:
            self.with_counts(d, {})
            self.assertEqual([], counts.verify(d, shard.SHARDS))

    def test_three_of_four_shards_fail(self):
        with tempfile.TemporaryDirectory() as d:
            self.with_counts(d, {})
            import shutil
            shutil.rmtree(Path(d) / 'surefire-counts-rest')
            self.assertEqual(['shard rest did not report'], counts.verify(d, shard.SHARDS))

    def test_failures_or_errors_in_the_counts_fail_even_when_the_status_says_success(self):
        with tempfile.TemporaryDirectory() as d:
            self.with_counts(d, {'optimizer': 'OptimizerUtils\t5\t1\t2\t0\n'})
            self.assertEqual(['OptimizerUtils: 1 failures, 2 errors'], counts.verify(d, shard.SHARDS))

    def test_a_shard_with_no_count_file_is_reported(self):
        with tempfile.TemporaryDirectory() as d:
            self.with_counts(d, {})
            (Path(d) / 'surefire-counts-rest' / 'surefire-counts.tsv').unlink()
            self.assertEqual(['shard rest has no test counts'], counts.verify(d, shard.SHARDS))

    def test_a_failed_a_cancelled_and_a_missing_shard_are_each_reported(self):
        with tempfile.TemporaryDirectory() as d:
            self.shard_dirs(d, {'protege': 'failure', 'optimizer': 'cancelled', 'markov-sbn': None})
            problems = counts.verify(d, shard.SHARDS)
            self.assertIn('shard protege finished as failure', problems)
            self.assertIn('shard optimizer finished as cancelled', problems)
            self.assertIn('shard markov-sbn did not report', problems)
            self.assertIn('shard rest did not report', problems)


if __name__ == '__main__':
    unittest.main()

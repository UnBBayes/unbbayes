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


if __name__ == '__main__':
    unittest.main()

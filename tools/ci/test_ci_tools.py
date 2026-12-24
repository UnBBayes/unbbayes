"""Tests of modules-shard.py and surefire-counts.py (#1508). Run: python3 tools/ci/test_ci_tools.py"""
import importlib.util
import json
import re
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
        self.assertEqual([module], shard.shard_modules('protege', shard.all_modules()))
        self.assertIn(module, shard.shard_modules('protege-query', shard.all_modules()))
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

    def test_the_mebn_learning_export_has_its_own_shard(self):
        """The module took 47 of the 56.7 minutes `rest` needed on #2482: it has a shard and `rest` does not run it."""
        modules = shard.all_modules()
        self.assertEqual(['unbbayes.learning.mebn'], shard.shard_modules('learning-mebn', modules))
        self.assertNotIn('unbbayes.learning.mebn', shard.shard_modules('rest', modules))
        self.assertIn('learning-mebn', shard.SHARDS)

    def test_the_two_sbn_modules_have_their_own_shards(self):
        """#1575: MarkovEngine and unbbayes.prs.sbn/cli ran one after the other in one shard (the critical path)."""
        modules = shard.all_modules()
        self.assertEqual(['MarkovEngine'], shard.shard_modules('markov-sbn', modules))
        self.assertIn('unbbayes.prs.sbn/cli', shard.shard_modules('sbn-cli', modules))
        self.assertNotIn('unbbayes.prs.sbn/cli', shard.shard_modules('rest', modules))
        self.assertNotIn('MarkovEngine', shard.shard_modules('rest', modules))
        self.assertEqual('', shard.test_filter('markov-sbn') + shard.test_filter('sbn-cli'))
        # still a partition: every module in exactly one shard
        self.assertEqual(len(modules), len(shard.check(modules)))

    def test_the_build_matrix_comes_from_select_and_no_shard_is_listed_in_the_workflow(self):
        # the shards are read from modules-shard.py, so a later split needs no change to build.yml (#1562)
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        fallback = "'%s'" % json.dumps(shard.SHARDS)
        self.assertIn('shard: ${{ fromJSON(needs.select.outputs.hosted || needs.route.outputs.hosted || needs.select.outputs.shards || %s) }}' % fallback, yml)
        self.assertIn('shard: ${{ fromJSON(needs.select.outputs.mac || needs.route.outputs.mac) }}', yml)   # the Mac shards (#1533)
        self.assertIn('modules-shard.py --route', yml)
        self.assertIn('steps.shards.outputs.shards || steps.every.outputs.shards', yml)
        self.assertIn('modules-shard.py --shards-json', yml)
        self.assertIn('modules-shard.py --needed', yml)
        self.assertIn("modules-shard.py '${{ matrix.shard }}' --only", yml)
        # `select` does not run on a push (#1610), so its outputs are empty there and each use falls back to the
        # list of every shard; that literal is the only place the workflow names the shards, and equals modules-shard.py
        self.assertEqual(1, yml.count(fallback), 'the hosted matrix carries the fallback; the Mac matrix has none (route.mac is empty, not every shard)')
        self.assertEqual(1, len(re.findall(r'\["[a-z0-9-]+"(?:, "[a-z0-9-]+")*\]', yml)))

    def test_no_job_of_its_own_routes_the_shards_where_select_runs(self):
        """#3627: `route`, a job of 15 s, waited for its own runner in every pull request and queue Build. There `select` answers in a
        step; the job is left for the events on which `select` does not run, and both give the same answer."""
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        job = lambda name: re.split(r'\n  [a-z][a-z0-9-]*:\n', yml[yml.index('\n  %s:\n' % name) + 1:].split('\n', 1)[1], maxsplit=1)[0]
        select, route = job('select'), job('route')
        self.assertIn("if: github.event_name == 'pull_request' || github.event_name == 'merge_group'\n", select)
        self.assertIn("github.event_name != 'pull_request' && github.event_name != 'merge_group' &&\n", route.split('    steps:')[0])
        steps = [part[part.index('- name: Route the shards'):].split('\n\n')[0] for part in (select, route)]
        line = lambda step, key: [x.strip() for x in step.splitlines() if x.strip().startswith(key)]
        for key in ('MAC_ON:', 'MAC_SHARDS:'):                                    # a fork never gets the Mac, in either place
            self.assertEqual(line(steps[0], key), line(steps[1], key))
            self.assertEqual(1, len(line(steps[0], key)))
        self.assertIn('hosted) || hosted=\n', steps[0])                           # a failed step must not take `select` down with it
        self.assertIn('mac) || mac=\n', steps[0])
        for name in ('hosted', 'mac'):
            for part in (select, route):
                self.assertIn('      %s: ${{ steps.route.outputs.%s }}\n' % (name, name), part)
        # the hosted shards start unless one of the two says that all of them are on the Mac
        self.assertIn("needs.select.outputs.hosted != '[]' && needs.route.outputs.hosted != '[]'\n", job('modules-shard'))
        self.assertIn("(needs.select.outputs.mac || needs.route.outputs.mac || '[]') != '[]'\n", job('modules-shard-mac'))

    def test_a_slow_mirror_does_not_hold_the_optimizer_shard(self):
        """#3627: the first try to install R gives up after a minute; only the second one can fail the job."""
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        first, second = (yml.split('- name: %s\n' % name)[1].split('\n\n')[0] for name in ('Install R', 'Install R, second try'))
        self.assertIn('        continue-on-error: true\n        timeout-minutes: 1\n', first)
        self.assertNotIn('continue-on-error', second)
        self.assertIn("if: matrix.shard == 'optimizer' && steps.r.outcome != 'success'\n        timeout-minutes: 6\n", second)
        install = [x.strip() for x in first.splitlines() if 'apt-get install' in x]
        self.assertEqual(install, [x.strip() for x in second.splitlines() if 'apt-get install' in x])   # the same packages

    def test_learning_mebn_is_one_shard_with_every_test(self):
        """#2679: the H9 bar is back in `learning-mebn` (it had two shards of half the theories, #2533): the whole
        module, no test filter and no -Dh9.slice, in one shard and nowhere else."""
        modules = shard.all_modules()
        self.assertEqual(['unbbayes.learning.mebn'], shard.shard_modules('learning-mebn', modules))
        self.assertEqual(['learning-mebn'], [n for n in shard.SHARDS if 'unbbayes.learning.mebn' in shard.shard_modules(n, modules)])
        self.assertNotIn('unbbayes.learning.mebn', shard.SPLIT)
        self.assertEqual('', shard.test_filter('learning-mebn'))
        self.assertEqual(['-DforkCount=4'], shard.ARGS['learning-mebn'])   # how many processes (#3627), nothing about which tests
        self.assertEqual([], [n for n in shard.SHARDS if n.startswith('learning-mebn-h9')])
        self.assertEqual(len(modules), len(shard.check(modules)))

    def test_every_run_command_of_a_shard_passes_its_args(self):
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        self.assertEqual(2, yml.count('modules-shard.py --args'))                 # the hosted and the Mac pick step
        # the nightly slow profile's flag follows the shard's args (#2786; pinned in test_nightly_full_tests.py)
        # two commands in each of the two jobs: with the shard's -Dtest, and without it (#2617)
        self.assertEqual(4, yml.count('$SHARD_ARGS $NIGHTLY_ARGS test'))

    def test_a_dtest_value_never_reaches_a_module_that_is_not_split(self):
        """#2617: -Dtest holds for every module of a Maven command, so a whole module beside a split one would test nothing."""
        modules = shard.all_modules()
        for name in shard.SHARDS:
            chosen = shard.shard_modules(name, modules)
            tested, whole = shard.tested_modules(chosen, name), shard.whole_modules(name, chosen)
            beside = shard.beside_modules(name, chosen)
            self.assertEqual(sorted(m for m in chosen if m not in shard.INSTALL_ONLY), sorted(tested + whole + beside), name)
            if shard.test_filter(name):
                self.assertEqual([], [m for m in tested if m not in shard.SPLIT], name)
            else:
                self.assertEqual([], whole, name)
        medg = ['unbbayes.prs.medg']
        self.assertEqual(([], medg), (shard.tested_modules(medg, 'protege-query'), shard.whole_modules('protege-query', medg)))

    def test_both_test_commands_run_and_either_can_fail_the_shard(self):
        import os, subprocess
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        steps = [s for s in yml.split('\n      - name: ') if s.startswith("Test the shard's modules\n")]
        self.assertEqual(2, len(steps))
        for step in steps:
            body = step.split('\n        run: |\n', 1)[1].split('\n\n', 1)[0]
            body = body.replace('${{ steps.pick.outputs.tested }}', 'T').replace('${{ steps.pick.outputs.whole }}', 'W')
            for tested, whole, fails, rc, ran in (('T', 'W', '', 0, 'TW'), ('T', 'W', 'T', 1, 'TW'), ('T', 'W', 'W', 1, 'TW'),
                                                  ('T', '', '', 0, 'T'), ('', 'W', '', 0, 'W'), ('', 'W', 'W', 1, 'W'), ('', '', '', 1, '')):
                with tempfile.TemporaryDirectory() as d:
                    for tool, text in (('mvn', 'while [ "$1" != -pl ]; do shift; done; printf %s "$2" >> "$LOG"; [ "$2" != "$FAILS" ]'),
                                       ('xvfb-run', 'shift; exec "$@"')):
                        f = Path(d) / tool
                        f.write_text('#!/bin/sh\n' + text + '\n')
                        f.chmod(0o755)
                    log = Path(d) / 'log'
                    log.write_text('')
                    env = dict(os.environ, PATH=d + os.pathsep + os.environ['PATH'], LOG=str(log), TESTED=tested, WHOLE=whole, FAILS=fails)
                    done = subprocess.run(['bash', '-e', '-c', body], env=env, stderr=subprocess.DEVNULL)
                    self.assertEqual((rc, ran), (done.returncode, log.read_text()), (tested, whole, fails))

    def test_mebn_is_tested_beside_the_modules_that_need_its_jar(self):
        """#3628: in one Maven command the new editor's tests waited for all of MEBN's."""
        import os, subprocess
        mebn, editor = 'unbbayes.prs.mebn', 'unbbayes.prs.mebn.editor'
        rest = shard.shard_modules('rest', shard.all_modules())
        self.assertEqual([mebn], shard.beside_modules('rest', rest))
        self.assertNotIn(mebn, shard.tested_modules(rest, 'rest'))
        # alone, either is the only command's module: nothing to run beside it
        for one in (mebn, editor):
            self.assertEqual(([], [one]), (shard.beside_modules('rest', [one]), shard.tested_modules([one], 'rest')))
        self.assertEqual([], shard.beside_modules('protege', [mebn, editor]))
        # the hosted shard's step: both commands run, without -T 2, and a failure of either fails the job
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        self.assertIn("beside=$(python3 tools/ci/modules-shard.py '${{ matrix.shard }}' --beside \"$MODULE_LIST\")", yml)
        step = next(s for s in yml.split('\n      - name: ') if s.startswith("Test the shard's modules\n") and 'BESIDE' in s)
        body = step.split('\n        run: |\n', 1)[1].split('\n\n', 1)[0].replace('${{ steps.pick.outputs.tested }}', 'T')
        # the module beside is the slower one: the step has to wait for it
        mvn = ('case "$*" in *"-T 2"*) printf 2 >> "$LOG";; esac; while [ "$1" != -pl ]; do shift; done; [ "$2" = B ] && sleep 0.3; '
               'printf %s "$2" >> "$LOG"; [ "$2" != "$FAILS" ]')
        for beside, fails, rc, ran in (('B', '', 0, 'TB'), ('B', 'B', 1, 'TB'), ('B', 'T', 1, 'TB'), ('', '', 0, '2T')):
            with tempfile.TemporaryDirectory() as d:
                for tool, text in (('mvn', mvn), ('xvfb-run', 'while [ "$1" != mvn ]; do shift; done; exec "$@"')):
                    f = Path(d) / tool
                    f.write_text('#!/bin/sh\n' + text + '\n')
                    f.chmod(0o755)
                log = Path(d) / 'log'
                log.write_text('')
                env = dict(os.environ, PATH=d + os.pathsep + os.environ['PATH'], LOG=str(log), TESTED='T', WHOLE='', BESIDE=beside,
                           SHARD_ARGS='-T 2', FAILS=fails)
                done = subprocess.run(['bash', '-e', '-c', body], env=env, stderr=subprocess.DEVNULL)
                self.assertEqual((rc, ran), (done.returncode, log.read_text()), (beside, fails))

    def test_the_shards_that_may_run_on_the_mac_need_no_display(self):
        """The Mac has none, and a test that asks for one is skipped there without a word (#2617)."""
        for name in shard.DEFAULT_MAC_SHARDS:
            for m in shard.shard_modules(name, shard.all_modules()):
                for f in (HERE.parents[1] / 'modules' / m / 'src' / 'test').rglob('*.java'):
                    self.assertNotRegex(f.read_text(encoding='utf-8', errors='replace'), r'isHeadless|HeadlessException', str(f))

    def test_the_test_command_leaves_out_only_modules_that_just_install_jars(self):
        # install-file is an aggregator goal: under `-T 2` it waits for the running module and holds up a thread (#2617)
        poms = {m: HERE.parents[1] / 'modules' / m / 'pom.xml' for m in shard.all_modules()}
        installers = [m for m, pom in poms.items() if '<goal>install-file</goal>' in pom.read_text(encoding='utf-8')]
        self.assertEqual(installers, shard.INSTALL_ONLY)
        for m in shard.INSTALL_ONLY:
            self.assertFalse((poms[m].parent / 'src').exists(), m + ' has sources, so it may have tests')
        rest = shard.shard_modules('rest', shard.all_modules())
        self.assertEqual([m for m in rest if m not in shard.INSTALL_ONLY], shard.tested_modules(rest))
        # a change of that module alone still gives Maven a module
        self.assertEqual(shard.INSTALL_ONLY, shard.tested_modules(shard.INSTALL_ONLY))

    def test_the_hosted_shard_installs_every_module_and_tests_the_tested_ones(self):
        yml = (HERE.parents[1] / '.github' / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        self.assertIn("modules-shard.py '${{ matrix.shard }}' --tested", yml)
        self.assertEqual(1, yml.count("xvfb-run -a mvn -B -fae -f modules/pom.xml -pl '${{ steps.pick.outputs.tested }}'"))
        self.assertLess(yml.index("-pl '${{ steps.pick.outputs.modules }}' -am install"), yml.index('steps.pick.outputs.tested'))

    def test_the_tested_list_on_the_command_line(self):
        import subprocess
        import sys

        def out(*args):
            return subprocess.check_output([sys.executable, str(HERE / 'modules-shard.py'), *args], text=True).strip()
        self.assertEqual([m for m in out('rest', '--only', '').split(',') if m not in shard.INSTALL_ONLY + ['unbbayes.prs.mebn']],
                         out('rest', '--tested', '').split(','))
        self.assertEqual('unbbayes.prs.mebn', out('rest', '--beside', ''))
        self.assertEqual(out('markov-sbn', '--only', ''), out('markov-sbn', '--tested', ''))

    def test_the_shard_list_as_json_is_every_shard(self):
        import json, subprocess, sys
        out = subprocess.check_output([sys.executable, str(HERE / 'modules-shard.py'), '--shards-json'], text=True)
        self.assertEqual(shard.SHARDS, json.loads(out))

    def test_the_shard_names_need_no_modules_folder(self):
        # the verdict job checks out only tools/ci (#2690): `verify` asks for the names there, without modules/pom.xml
        import json, shutil, subprocess, sys
        with tempfile.TemporaryDirectory() as d:
            (Path(d) / 'tools' / 'ci').mkdir(parents=True)
            copy = Path(d) / 'tools' / 'ci' / 'modules-shard.py'
            shutil.copy(HERE / 'modules-shard.py', copy)
            self.assertFalse((Path(d) / 'modules').exists())
            lines = subprocess.check_output([sys.executable, str(copy), '--shards'], text=True).split()
            self.assertEqual(shard.SHARDS, lines)
            as_json = subprocess.check_output([sys.executable, str(copy), '--shards-json'], text=True)
            self.assertEqual(shard.SHARDS, json.loads(as_json))


class RouteTest(unittest.TestCase):
    """The Mac takes markov-sbn and sbn-cli only while MAC_RUNNER is on; everything else, and any doubt, stays hosted (#1533)."""

    def test_off_keeps_everything_hosted(self):
        r = shard.route('', False)
        self.assertEqual(shard.SHARDS, r['hosted'])
        self.assertEqual([], r['mac'])

    def test_on_moves_the_two_shards_that_need_nothing(self):
        r = shard.route('', True)
        self.assertEqual(['markov-sbn', 'sbn-cli'], r['mac'])
        self.assertEqual(['protege', 'protege-query', 'optimizer', 'learning-mebn', 'rest'], r['hosted'])

    def test_only_the_selected_shards_and_every_shard_once(self):
        r = shard.route('["rest", "sbn-cli"]', True)
        self.assertEqual({'hosted': ['rest'], 'mac': ['sbn-cli']}, r)
        self.assertEqual({'hosted': ['rest'], 'mac': []}, shard.route('["rest"]', True))

    def test_rest_and_optimizer_never_move_and_the_list_can_grow(self):
        self.assertEqual([], shard.route('', True, 'rest,optimizer-typo')['mac'])
        self.assertEqual(['protege-query', 'markov-sbn', 'sbn-cli'], sorted(shard.route('', True, 'protege-query,markov-sbn,sbn-cli')['mac'], key=['protege-query', 'markov-sbn', 'sbn-cli'].index))

    def test_the_command_line_prints_one_field(self):
        import subprocess, sys
        out = subprocess.run([sys.executable, str(HERE / 'modules-shard.py'), '--route', '', 'true', '', 'mac'], capture_output=True, text=True).stdout
        self.assertEqual(['markov-sbn', 'sbn-cli'], json.loads(out))

    def test_a_bad_list_means_every_shard_hosted_or_selected_by_default(self):
        self.assertEqual(shard.SHARDS, sorted(shard.route('not json', False)['hosted'], key=shard.SHARDS.index))
        self.assertEqual(shard.SHARDS, sorted(shard.route('"x"', False)['hosted'], key=shard.SHARDS.index))


class AffectedShardsTest(unittest.TestCase):
    """#1562: a shard runs only the modules the change affects, and fails safe to all of them."""
    MODULES = list(dict.fromkeys(m for modules in shard.SLOW.values() for m in modules)) + ['a', 'b']

    def needed(self, listed):
        return shard.needed_shards(self.MODULES, listed)

    def holder(self, module):
        return [name for name in shard.SHARDS if module in shard.shard_modules(name, self.MODULES)]

    def test_a_change_needs_exactly_the_shards_that_hold_the_module(self):
        for module in self.MODULES:
            self.assertEqual(self.holder(module), self.needed('["modules/%s"]' % module), module)

    def test_a_protege_only_change_needs_the_two_protege_shards(self):
        self.assertEqual(['protege', 'protege-query'], self.needed('["modules/unbbayes.gui.mebn.ontology.protege"]'))

    def test_a_change_in_rest_only_needs_rest(self):
        self.assertEqual(['rest'], self.needed('["modules/a"]'))

    def test_every_shard_that_holds_an_affected_module_runs(self):
        self.assertEqual(['optimizer', 'rest'], self.needed('["modules/OptimizerUtils","modules/b"]'))

    def test_a_missing_empty_or_broken_list_runs_every_shard(self):
        for listed in (None, '', '  ', '[]', 'not json', '{"a": 1}', '[1, 2]'):
            self.assertEqual(shard.SHARDS, self.needed(listed), repr(listed))

    def test_a_list_naming_no_known_module_runs_every_shard_with_every_module(self):
        # fail safe (#1562 review): no empty matrix, and no shard left with `mvn -pl ''`
        listed = '["modules/does-not-exist"]'
        self.assertEqual(shard.SHARDS, self.needed(listed))
        keep = set(shard.affected_modules(self.MODULES, listed))
        self.assertEqual(set(self.MODULES), keep)
        for name in shard.SHARDS:
            self.assertEqual(shard.shard_modules(name, self.MODULES),
                             [m for m in shard.shard_modules(name, self.MODULES) if m in keep], name)

    def test_only_on_such_a_list_prints_the_shards_modules_not_nothing(self):
        import subprocess, sys
        out = subprocess.check_output([sys.executable, str(HERE / 'modules-shard.py'), 'markov-sbn', '--only',
                                       '["modules/does-not-exist"]'], text=True).strip()
        self.assertEqual(','.join(shard.shard_modules('markov-sbn', shard.all_modules())), out)
        self.assertNotEqual('', out)

    def test_a_shard_tests_only_its_affected_modules(self):
        keep = set(shard.affected_modules(self.MODULES, '["modules/MarkovEngine"]'))
        self.assertEqual(['MarkovEngine'], [m for m in shard.shard_modules('markov-sbn', self.MODULES) if m in keep])

    def test_no_list_means_all_of_the_shards_modules(self):
        keep = set(shard.affected_modules(self.MODULES, ''))
        self.assertEqual(shard.shard_modules('markov-sbn', self.MODULES),
                         [m for m in shard.shard_modules('markov-sbn', self.MODULES) if m in keep])

    def test_a_core_change_list_needs_every_shard(self):
        import json
        every = ['modules/' + m for m in shard.all_modules()]
        self.assertEqual(shard.SHARDS, shard.needed_shards(shard.all_modules(), json.dumps(every)))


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

    def test_only_the_named_shards_are_expected(self):
        # a run that started two shards has no report from the others, and that is not a problem
        with tempfile.TemporaryDirectory() as root:
            for name in ('protege', 'protege-query'):
                d = Path(root) / ('surefire-counts-%s' % name)
                d.mkdir()
                (d / 'shard-status.txt').write_text('success\n')
                (d / 'surefire-counts.tsv').write_text('module\ttests\tfailures\terrors\tskipped\nm-%s\t1\t0\t0\t0\n' % name)
            self.assertEqual([], counts.verify(root, ['protege', 'protege-query']))
            # ...but a named shard that did not report is still a problem
            self.assertEqual(['shard rest did not report'], counts.verify(root, ['protege', 'rest']))

    def test_one_shard_downloaded_loose_is_adopted_and_summed(self):
        # download-artifact puts a lone artifact's files straight into counts/ (#1703): the summary used to
        # fail with FileNotFoundError because its counts/*/ glob found nothing
        with tempfile.TemporaryDirectory() as root:
            (Path(root) / 'shard-status.txt').write_text('success\n')
            (Path(root) / 'surefire-counts.tsv').write_text(
                'module\ttests\tfailures\terrors\tskipped\nm-rest\t4\t0\t0\t1\n')
            counts.adopt_single(root, ['rest'])
            counts.latest(root)
            self.assertEqual([], counts.verify(root, ['rest']))
            self.assertEqual([4, 0, 0, 1], counts.merge(counts.collect(root))['m-rest'])

    def test_several_shards_in_folders_are_summed_and_adopt_does_nothing(self):
        with tempfile.TemporaryDirectory() as root:
            self.with_counts(root, {})
            counts.adopt_single(root, shard.SHARDS)
            merged = counts.merge(counts.collect(root))
            self.assertEqual(len(shard.SHARDS), len(merged))
            self.assertEqual([], counts.verify(root, shard.SHARDS))

    def test_a_missing_counts_folder_is_treated_like_an_empty_one(self):
        # no shard uploaded anything, so download-artifact made no counts/ at all (#1704 follow-up): adopt-single
        # does not crash, and the summary says so in words
        with tempfile.TemporaryDirectory() as parent:
            missing = str(Path(parent) / 'counts')
            counts.adopt_single(missing, ['rest'])
            with self.assertRaises(SystemExit) as caught:
                counts.collect(missing)
            self.assertIn('no shard uploaded its counts', str(caught.exception))

    def test_no_counts_at_all_is_a_clear_error(self):
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaises(SystemExit) as caught:
                counts.collect(root)
            self.assertIn('no shard uploaded its counts', str(caught.exception))
            (Path(root) / 'shard-status.txt').write_text('success\n')
            with self.assertRaises(SystemExit):
                counts.adopt_single(root, ['a', 'b'])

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


class LatestAttemptTest(unittest.TestCase):
    """#1604: a shard re-run alone leaves two attempts' artifacts; the summary reads the newest."""

    def attempt(self, root, name, number, status, tests=1):
        d = Path(root) / ('surefire-counts-%s-a%d' % (name, number))
        d.mkdir()
        (d / 'shard-status.txt').write_text(status + '\n')
        (d / 'surefire-counts.tsv').write_text('module\ttests\tfailures\terrors\tskipped\nm-%s\t%d\t0\t0\t0\n' % (name, tests))

    def passing_run(self, root):
        for name in shard.SHARDS:
            self.attempt(root, name, 1, 'success')

    def test_a_failed_first_attempt_and_a_passing_second_pass(self):
        with tempfile.TemporaryDirectory() as d:
            self.passing_run(d)
            import shutil
            shutil.rmtree(Path(d) / 'surefire-counts-rest-a1')
            self.attempt(d, 'rest', 1, 'failure')
            self.attempt(d, 'rest', 2, 'success', tests=7)
            self.assertEqual(2, counts.latest(d)['rest'])
            self.assertEqual([], counts.verify(d, shard.SHARDS))
            # the failed attempt's counts are not summed with the second's
            merged = counts.merge(sorted(str(p) for p in Path(d).glob('*/surefire-counts.tsv')))
            self.assertEqual([7, 0, 0, 0], merged['m-rest'])

    def test_only_a_failed_attempt_still_fails(self):
        with tempfile.TemporaryDirectory() as d:
            self.passing_run(d)
            import shutil
            shutil.rmtree(Path(d) / 'surefire-counts-rest-a1')
            self.attempt(d, 'rest', 1, 'failure')
            counts.latest(d)
            self.assertEqual(['shard rest finished as failure'], counts.verify(d, shard.SHARDS))

    def test_a_second_attempt_that_fails_again_fails(self):
        with tempfile.TemporaryDirectory() as d:
            self.passing_run(d)
            import shutil
            shutil.rmtree(Path(d) / 'surefire-counts-rest-a1')
            self.attempt(d, 'rest', 1, 'success')
            self.attempt(d, 'rest', 2, 'failure')
            counts.latest(d)
            self.assertEqual(['shard rest finished as failure'], counts.verify(d, shard.SHARDS))

    def test_a_shard_with_no_artifact_in_any_attempt_still_fails(self):
        with tempfile.TemporaryDirectory() as d:
            self.passing_run(d)
            import shutil
            shutil.rmtree(Path(d) / 'surefire-counts-rest-a1')
            counts.latest(d)
            self.assertEqual(['shard rest did not report'], counts.verify(d, shard.SHARDS))

    def test_protege_and_protege_query_are_told_apart(self):
        # the shard names share a prefix: the attempt is the suffix after the last -a<N>
        with tempfile.TemporaryDirectory() as d:
            self.attempt(d, 'protege', 1, 'success')
            self.attempt(d, 'protege-query', 1, 'failure')
            self.attempt(d, 'protege-query', 2, 'success')
            self.assertEqual({'protege': 1, 'protege-query': 2}, counts.latest(d))
            self.assertEqual([], counts.verify(d, ['protege', 'protege-query']))

    def test_ten_attempts_sort_as_numbers(self):
        with tempfile.TemporaryDirectory() as d:
            self.attempt(d, 'rest', 9, 'failure')
            self.attempt(d, 'rest', 10, 'success')
            self.assertEqual({'rest': 10}, counts.latest(d))
            self.assertEqual([], counts.verify(d, ['rest']))


if __name__ == '__main__':
    unittest.main()

#!/usr/bin/env python3
"""Splits the modules of modules/pom.xml into the shards of the CI `modules` job (#1508).

    tools/ci/modules-shard.py <shard>          prints the shard's modules, comma separated, for `mvn -pl`
    tools/ci/modules-shard.py --test <shard>   prints the shard's surefire `-Dtest` value, or nothing
    tools/ci/modules-shard.py --args <shard>   prints the shard's extra Maven arguments (-D settings the tests read), or nothing
    tools/ci/modules-shard.py --check          fails unless the shards together hold every module, once
    tools/ci/modules-shard.py --shards         prints the shard names, one per line
    tools/ci/modules-shard.py --shards-json    the shard names as a JSON array, for a workflow matrix
    tools/ci/modules-shard.py --needed LIST    the shards that have an affected module, as a JSON array (#1562)
    tools/ci/modules-shard.py --route SHARDS MAC_ON MAC_SHARDS [hosted|mac]   the hosted or the Mac shards as a JSON array (#1533, see route())
    tools/ci/modules-shard.py <shard> --only LIST   the shard's affected modules only
    tools/ci/modules-shard.py <shard> --tested LIST the same without INSTALL_ONLY, for the shard's test command
    tools/ci/modules-shard.py <shard> --whole LIST  in a shard with a `-Dtest` value, the modules it must not apply to: they
                                                    need a second test command, or none of their tests would run
    tools/ci/modules-shard.py <shard> --beside LIST the module that gets a test command of its own beside --tested, or
                                                    nothing (BESIDE)

LIST is the `module_list` output of select_jobs.py: a JSON array of folders such as
"modules/unbbayes.prs.sbn/cli". A list that is missing, empty or not valid JSON means "everything" (fail safe),
so a failed or silent selection runs every shard with every module. The shards are read from SLOW, never
listed in the workflow, so a later split needs no change to build.yml.

The `modules` job used to test all 37 modules in one reactor (30 min on main, 25 of them in four
modules). Now four jobs each test their own group, so every module is still tested exactly once on every
run. A shard first installs, without tests, the modules its own modules need (`-am`), so a module's
upstream modules are tested only in the shard that owns them.

The slow modules each get a shard; every other module falls into `rest`. A new module in modules/pom.xml
therefore joins `rest` with no change here.

A module whose tests alone outlast the other shards can be split by test class (SPLIT): one shard runs the
named classes with `-Dtest=A,B`, the other runs the rest of the module with `-Dtest=!A,!B`. Together they
run every test class of the module once. The Protégé editor took 9.4 to 11.5 min on main (2026-12-13), 275 s
of it in ProtegeGuiQueryPathTest, which runs the VehicleIdentification query four times in four JVMs; the
19 other tests take about as long again.
"""
import json
import re
import sys
from pathlib import Path

# the modules that take most of the time (measured on main, 2026-12-12: 9.0, 7.4, 4.5 and 4.2 of 29 min).
# markov-sbn and sbn-cli used to be one shard of two modules run one after the other, about 3.5 to 4.5 min each
# (MarkovEngineTest 220 s; unbbayes.prs.sbn.MainTest about the same); each now has its own (#1575).

SLOW = {
    'protege': ['unbbayes.gui.mebn.ontology.protege'],
    # the last two need unbbayes.prs.mebn, which this shard installs anyway; in `rest` they waited for its tests (#2617)
    'protege-query': ['unbbayes.gui.mebn.ontology.protege', 'unbbayes.prs.medg', 'unbbayes.prs.mebn.simulation.sampling.GibbsSampling'],
    'optimizer': ['OptimizerUtils'],
    'markov-sbn': ['MarkovEngine'],
    # with it, the modules that don't need unbbayes.prs.mebn: in `rest` they ran beside its tests and slowed them down, and
    # those tests decide how long `rest` takes (#2617). This shard may run on the Mac, so only modules whose tests need no
    # display, no R and no other service belong here: without a display unbbayes.learning, unbbayes.metaphor,
    # unbbayes.metaphor.afin, unbbayes.prs.mln and unbbayes.simulation.montecarlo.sampling skip tests, and
    # unbbayes.datamining fails one, so they stay in `rest`.
    'sbn-cli': ['unbbayes.prs.sbn/cli',
                'unbbayes.prs.bn.incrementalJT',
                'unbbayes.prs.bn.inference.extension.NoisyMax',
                'unbbayes.prs.msbn',
                'unbbayes.prs.prm',
                'unbbayes.plugins.examples.helloworld',
                'unbbayes.sample.helloworld',
                'unbbayes.pomc/pomcPlugin',
                'unbbayes.learning.incrementalLearning',
                'unbbayes.prs.sbn',
                'unbbayes.prs.sbn/plugin',
                'unbbayes.prs.sbn/server',
                'unbbayes.prs.oobn',
                'unbbayes.oobn.resources.ja',
                'unbbayes.simulation.likelihoodweighting.inference',
                'unbbayes.simulation.sampling.GibbsSampling',
                'unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm',
                ],
    # the MEBN-learning export took 47 of the 56.7 minutes `rest` needed on #2482 (#2508); it needs no MySQL or R.
    # Its H9 bar ran in two more shards of half the theories each (#2533) until #2653 made it fast: on main
    # (2026-12-23) each half took 28 to 53 s of tests beside 72 to 106 s for the rest of the module, so the whole
    # module is one shard again and saves two jobs' set-up (#2679). H9Test still reads -Dh9.slice for a local run.
    'learning-mebn': ['unbbayes.learning.mebn'],
}
SHARDS = list(SLOW) + ['rest']

# modules tested by more than one shard, split by test class: module -> {shard: classes}. Exactly one shard
# of a module lists None: it runs every test class the other shards of that module do not.
SPLIT = {
    'unbbayes.gui.mebn.ontology.protege': {
        'protege-query': ['ProtegeGuiQueryPathTest'],
        'protege': None,
    },
    # a `Class#method` entry may name one test method; the catch-all then runs the rest of that class
}

# extra Maven arguments of a shard, by shard name
ARGS = {
    # `rest` holds about 30 small modules whose tests ran one module after the other on a runner with four cores.
    # `-T 2` lets Maven test two modules at a time. Each module keeps its own JVM and its own folder, so nothing is
    # shared that was not shared before, every module is still tested once, and no job is added (#2617).
    # Why 2 and not 3 (PR #2779, 2026-12-23): with 3 the test step took 164, 281 and 281 s, and in the two slow runs
    # every class ran about 1.7 times slower (the tests compete for the cores); with 2 it took 242 and 248 s with
    # class times as on main, against 305 to 419 s one module at a time. More threads cannot help much anyway:
    # most of the shard's modules depend on unbbayes.prs.mebn, so they wait for its tests (about 110 s) to finish.
    'rest': ['-T', '2'],
    'sbn-cli': ['-T', '2'],
    'protege-query': ['-T', '2'],
    # one module, so `-T` has nothing to share out: Surefire runs its test classes in four Java processes, as GitHub's runners have four
    # cores, one class at a time in each (#3627). Every class still runs once and whole.
    'learning-mebn': ['-DforkCount=4'],
}

# Modules without tests that only put jars into the local Maven repository. The step before the tests installs them, so
# the test command leaves them out. protege-libs runs `install:install-file`, an aggregator goal: Maven gives such a goal
# the whole build to itself, so under `-T 2` it waited until unbbayes.prs.mebn was tested, and one of the two threads did
# nothing for 57 to 115 s of a 170 to 302 s test step (5 runs, 2026-12-24, #2617).
INSTALL_ONLY = ['unbbayes.gui.mebn.ontology.protege/protege-libs']


# A module that most others of its shard need. In one Maven command they start only after its tests, although they need only its
# jar, which the step before the tests installs: the new MEBN editor waited 134 to 223 s for unbbayes.prs.mebn's tests (14 runs,
# 2026-12-24, #3628). So it gets a Maven command of its own, and the other modules run beside it in a second one. Each of the two
# tests one module at a time, so no more tests run at once than with `-T 2`, which the workflow leaves out then.
BESIDE = {
    'rest': 'unbbayes.prs.mebn',
}


def test_filter(shard):
    """The shard's surefire `-Dtest` value: its own classes, `!` the others' for the catch-all, '' if unsplit."""
    for parts in SPLIT.values():
        if shard in parts:
            if parts[shard] is not None:
                return ','.join(parts[shard])
            return ','.join(dict.fromkeys('!' + c for other, classes in parts.items() if classes for c in classes))
    return ''


def check_split(modules, root=None):
    """Each split module is in modules/pom.xml, has one catch-all shard, and its named test classes exist."""
    root = root or Path(__file__).resolve().parents[2] / 'modules'
    for module, parts in SPLIT.items():
        if module not in modules:
            raise SystemExit('split module %s is not in modules/pom.xml' % module)
        if [c for c in parts.values()].count(None) != 1:
            raise SystemExit('split module %s needs exactly one catch-all shard (None)' % module)
        for shard, classes in parts.items():
            if module not in SLOW.get(shard, []):
                raise SystemExit('shard %s does not hold split module %s' % (shard, module))
            for c in classes or []:
                if not list((root / module / 'src' / 'test' / 'java').rglob(c.split('#')[0] + '.java')):
                    raise SystemExit('test class %s of shard %s is not in %s' % (c, shard, module))


def affected_modules(modules, module_list):
    """The modules of modules/pom.xml named by ``module_list`` (select_jobs.py's JSON array of "modules/<name>").

    Fail safe: ``None``, an empty string, text that is not a JSON array of strings, an empty array, or a list
    that names no module of modules/pom.xml all mean every module, so that a failed or silent selection never
    skips a test.
    """
    if module_list is None or not str(module_list).strip():
        return list(modules)
    try:
        listed = json.loads(module_list)
    except ValueError:
        return list(modules)
    if not isinstance(listed, list) or not listed or not all(isinstance(x, str) for x in listed):
        return list(modules)
    wanted = set(listed)
    chosen = [m for m in modules if 'modules/' + m in wanted]
    # fail safe: a list that names no module of modules/pom.xml (a rename, say) would make every shard test
    # nothing (`mvn -pl ''` fails), so it means every module too
    return chosen or list(modules)


def whole_modules(shard, chosen):
    """In a shard with a `-Dtest` value, the modules of ``chosen`` that are not split: `-Dtest` holds for every module of a
    Maven command, so beside the split module they would run no test at all. They get a command of their own (#2617)."""
    return [m for m in chosen if m not in SPLIT] if test_filter(shard) else []


def beside_modules(shard, chosen):
    """The shard's BESIDE module as a list, if ``chosen`` has it and another module to test beside it; else empty."""
    first = BESIDE.get(shard)
    others = [m for m in chosen if m != first and m not in INSTALL_ONLY]
    return [first] if first in chosen and others else []


def tested_modules(chosen, shard=None):
    """``chosen`` without the INSTALL_ONLY modules; ``chosen`` itself if nothing else is in it (`mvn -pl ''` fails).

    With ``shard``, also without its whole_modules() and its beside_modules(); then it can be empty, and the workflow skips
    that command.
    """
    others = whole_modules(shard, chosen) + beside_modules(shard, chosen) if shard else []
    chosen = [m for m in chosen if m not in others]
    return [m for m in chosen if m not in INSTALL_ONLY] or list(chosen)


def needed_shards(modules, module_list):
    """The shards that hold at least one affected module, in SHARDS order."""
    affected = set(affected_modules(modules, module_list))
    return [name for name in SHARDS if affected.intersection(shard_modules(name, modules))]


DEFAULT_MAC_SHARDS = ['markov-sbn', 'sbn-cli']


def route(shards, mac_on, mac_shards=None):
    """Which of `shards` (a JSON array text, or empty for every shard) run on the maintainer's Mac and which on GitHub's runners (#1533).
    The Mac takes only `mac_shards` (comma separated; default markov-sbn,sbn-cli: shards that need no service, no R and no display) and only when
    `mac_on` is true: the repository variable MAC_RUNNER is `on` and the run is allowed on a self-hosted runner (a push here, or a pull request from this
    repository, never a fork). Anything else, an unreadable list included, keeps every shard hosted: MAC_RUNNER=off is the way back."""
    try:
        wanted = json.loads(shards) if str(shards or '').strip() else list(SHARDS)
        if not isinstance(wanted, list):
            raise ValueError
    except ValueError:
        wanted = list(SHARDS)
    names = [m.strip() for m in (mac_shards or ','.join(DEFAULT_MAC_SHARDS)).split(',') if m.strip()]
    movable = [n for n in names if n in SHARDS and n != 'rest']
    mac = [n for n in wanted if mac_on and n in movable]
    return {'hosted': [n for n in wanted if n not in mac], 'mac': mac}


def all_modules(pom=None):
    """The <module> entries of modules/pom.xml, in order, ignoring commented-out ones."""
    pom = pom or Path(__file__).resolve().parents[2] / 'modules' / 'pom.xml'
    text = re.sub(r'<!--.*?-->', '', pom.read_text(encoding='utf-8'), flags=re.S)
    return re.findall(r'<module>\s*([^<\s]+)\s*</module>', text)


def shard_modules(shard, modules):
    """The modules of one shard: its slow ones, or (for `rest`) all the others."""
    if shard == 'rest':
        slow = {m for group in SLOW.values() for m in group}
        return [m for m in modules if m not in slow]
    if shard not in SLOW:
        raise SystemExit('unknown shard %r; one of: %s' % (shard, ', '.join(SHARDS)))
    missing = [m for m in SLOW[shard] if m not in modules]
    if missing:
        raise SystemExit('shard %s names modules that are not in modules/pom.xml: %s' % (shard, missing))
    return list(SLOW[shard])


def check(modules, root=None):
    """Every module in exactly one shard, or split by test class (no coverage lost, none tested twice)."""
    check_split(modules, root)
    for shard, module in BESIDE.items():
        if module not in shard_modules(shard, modules):
            raise SystemExit('shard %s does not hold %s, its module of BESIDE' % (shard, module))
    seen = []
    for shard in SHARDS:
        # a split module counts once, in its catch-all shard
        seen.extend(m for m in shard_modules(shard, modules) if m not in SPLIT or SPLIT[m].get(shard, 0) is None)
    if sorted(seen) != sorted(modules) or len(set(seen)) != len(seen):
        raise SystemExit('the shards do not partition the modules: %s vs %s' % (sorted(seen), sorted(modules)))
    return seen


def main(argv):
    if len(argv) == 3 and argv[1] == '--test':
        if argv[2] not in SHARDS:
            raise SystemExit('unknown shard %r; one of: %s' % (argv[2], ', '.join(SHARDS)))
        print(test_filter(argv[2]))
        return
    if len(argv) == 3 and argv[1] == '--args':
        if argv[2] not in SHARDS:
            raise SystemExit('unknown shard %r; one of: %s' % (argv[2], ', '.join(SHARDS)))
        print(' '.join(ARGS.get(argv[2], [])))
        return 0
    if len(argv) == 3 and argv[1] == '--needed':
        print(json.dumps(needed_shards(all_modules(), argv[2])))
        return
    if len(argv) >= 4 and argv[1] == '--route':
        routed = route(argv[2], argv[3].strip().lower() in ('1', 'true', 'on', 'yes'), argv[4] if len(argv) > 4 else None)
        print(json.dumps(routed[argv[5]] if len(argv) > 5 and argv[5] in routed else routed))
        return
    if len(argv) == 4 and argv[2] in ('--only', '--tested', '--whole', '--beside'):
        modules = all_modules()
        keep = set(affected_modules(modules, argv[3]))
        chosen = [m for m in shard_modules(argv[1], modules) if m in keep]
        print(','.join({'--only': lambda: chosen, '--tested': lambda: tested_modules(chosen, argv[1]),
                        '--whole': lambda: whole_modules(argv[1], chosen),
                        '--beside': lambda: beside_modules(argv[1], chosen)}[argv[2]]()))
        return
    if len(argv) != 2:
        raise SystemExit(__doc__)
    # the shard names need no modules/pom.xml: the verdict job checks out only tools/ci (#2690)
    if argv[1] == '--shards-json':
        print(json.dumps(SHARDS))
        return
    if argv[1] == '--shards':
        print('\n'.join(SHARDS))
        return
    modules = all_modules()
    if argv[1] == '--check':
        print('%d modules in %d shards, each once' % (len(check(modules)), len(SHARDS)))
    else:
        print(','.join(shard_modules(argv[1], modules)))


if __name__ == '__main__':
    main(sys.argv)

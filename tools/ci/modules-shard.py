#!/usr/bin/env python3
"""Splits the modules of modules/pom.xml into the shards of the CI `modules` job (#1508).

    tools/ci/modules-shard.py <shard>    prints the shard's modules, comma separated, for `mvn -pl`
    tools/ci/modules-shard.py --check    fails unless the shards together hold every module, once
    tools/ci/modules-shard.py --shards   prints the shard names, one per line

The `modules` job used to test all 37 modules in one reactor (30 min on main, 25 of them in four
modules). Now four jobs each test their own group, so every module is still tested exactly once on every
run. A shard first installs, without tests, the modules its own modules need (`-am`), so a module's
upstream modules are tested only in the shard that owns them.

The slow modules each get a shard; every other module falls into `rest`. A new module in modules/pom.xml
therefore joins `rest` with no change here.
"""
import re
import sys
from pathlib import Path

# the modules that take most of the time (measured on main, 2026-12-12: 9.0, 7.4, 4.5 and 4.2 of 29 min)
SLOW = {
    'protege': ['unbbayes.gui.mebn.ontology.protege'],
    'optimizer': ['OptimizerUtils'],
    'markov-sbn': ['MarkovEngine', 'unbbayes.prs.sbn/cli'],
}
SHARDS = list(SLOW) + ['rest']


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


def check(modules):
    """Every module in exactly one shard (no coverage lost, none tested twice)."""
    seen = []
    for shard in SHARDS:
        seen.extend(shard_modules(shard, modules))
    if sorted(seen) != sorted(modules) or len(set(seen)) != len(seen):
        raise SystemExit('the shards do not partition the modules: %s vs %s' % (sorted(seen), sorted(modules)))
    return seen


def main(argv):
    if len(argv) != 2:
        raise SystemExit(__doc__)
    modules = all_modules()
    if argv[1] == '--shards':
        print('\n'.join(SHARDS))
    elif argv[1] == '--check':
        print('%d modules in %d shards, each once' % (len(check(modules)), len(SHARDS)))
    else:
        print(','.join(shard_modules(argv[1], modules)))


if __name__ == '__main__':
    main(sys.argv)

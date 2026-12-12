#!/usr/bin/env python3
"""Counts the tests the surefire reports under a directory ran, per module (#1508).

    tools/ci/surefire-counts.py count <dir>          TSV: module, tests, failures, errors, skipped
    tools/ci/surefire-counts.py merge <file>...      the sum of such TSVs, and a total row

The sharded `modules` job writes one TSV per shard; the aggregator job merges them into the job summary,
so the number of tests a run executed can be compared with the one-job run it replaced (1037 tests in 31
modules on main, 2026-12-12). A module reported by two shards is a mistake and fails the merge.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def count(root):
    """module -> [tests, failures, errors, skipped] from every TEST-*.xml under root."""
    totals = {}
    for report in sorted(Path(root).rglob('TEST-*.xml')):
        if 'surefire-reports' not in report.parts:
            continue
        # the module is the folder that holds `target/`
        parts = report.parts
        module = '/'.join(parts[:parts.index('target')]) if 'target' in parts else str(report.parent)
        suite = ET.parse(report).getroot()
        row = totals.setdefault(module, [0, 0, 0, 0])
        for i, attr in enumerate(('tests', 'failures', 'errors', 'skipped')):
            row[i] += int(suite.get(attr, '0'))
    return totals


def merge(files):
    """Sum TSVs written by `count`; a module in two files is refused."""
    merged = {}
    for name in files:
        for line in Path(name).read_text(encoding='utf-8').splitlines():
            if not line.strip() or line.startswith('module\t'):
                continue
            module, *numbers = line.split('\t')
            if module in merged:
                raise SystemExit('module %s was tested by two shards' % module)
            merged[module] = [int(n) for n in numbers]
    return merged


def tsv(totals, total_row=False):
    lines = ['module\ttests\tfailures\terrors\tskipped']
    for module in sorted(totals):
        lines.append('\t'.join([module] + [str(n) for n in totals[module]]))
    if total_row:
        sums = [sum(row[i] for row in totals.values()) for i in range(4)]
        lines.append('\t'.join(['TOTAL (%d modules)' % len(totals)] + [str(n) for n in sums]))
    return '\n'.join(lines)


def main(argv):
    if len(argv) >= 3 and argv[1] == 'count':
        print(tsv(count(argv[2])))
    elif len(argv) >= 3 and argv[1] == 'merge':
        print(tsv(merge(argv[2:]), total_row=True))
    else:
        raise SystemExit(__doc__)


if __name__ == '__main__':
    main(sys.argv)

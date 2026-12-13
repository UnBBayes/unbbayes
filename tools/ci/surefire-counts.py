#!/usr/bin/env python3
"""Counts the tests the surefire reports under a directory ran, per module (#1508).

    tools/ci/surefire-counts.py count <dir> [--part <shard>]   TSV: module, tests, failures, errors, skipped
    tools/ci/surefire-counts.py merge <file>...      the sum of such TSVs, and a total row
    tools/ci/surefire-counts.py latest <dir>         keep each shard's newest attempt: surefire-counts-<shard>-a<N> -> surefire-counts-<shard>
    tools/ci/surefire-counts.py verify <dir> [shard,...]   every named shard's (default: every shard's) folder is
                                                       there and says success
    tools/ci/surefire-counts.py compare <a> <b>      exit 1 unless two TSVs hold the same counts per module (Mac pilot, #1533)

The sharded `modules` job writes one TSV per shard; the aggregator job merges them into the job summary,
so the number of tests a run executed can be compared with the one-job run it replaced (1037 tests in 31
modules on main, 2026-12-12). A module reported by two shards is a mistake and fails the merge, unless
modules-shard.py splits it by test class: then each of its shards counts with `--part <shard>`, which
writes the module as `<module>#<shard>`, and the total still counts it as one module.
"""
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def count(root, part=None):
    """module -> [tests, failures, errors, skipped] from every TEST-*.xml under root (module#part if given)."""
    totals = {}
    for report in sorted(Path(root).rglob('TEST-*.xml')):
        if 'surefire-reports' not in report.parts:
            continue
        # the module is the folder that holds `target/`
        parts = report.parts
        module = '/'.join(parts[:parts.index('target')]) if 'target' in parts else str(report.parent)
        if part:
            module += '#' + part
        suite = ET.parse(report).getroot()
        row = totals.setdefault(module, [0, 0, 0, 0])
        for i, attr in enumerate(('tests', 'failures', 'errors', 'skipped')):
            row[i] += int(suite.get(attr, '0'))
    return totals


def merge(files):
    """Sum TSVs written by `count`; a module in two files is refused, as is one counted both whole and in parts."""
    merged = {}
    for name in files:
        for line in Path(name).read_text(encoding='utf-8').splitlines():
            if not line.strip() or line.startswith('module\t'):
                continue
            module, *numbers = line.split('\t')
            if module in merged:
                raise SystemExit('module %s was tested by two shards' % module)
            merged[module] = [int(n) for n in numbers]
    whole = {m for m in merged if '#' not in m}
    for m in merged:
        if '#' in m and m.split('#', 1)[0] in whole:
            raise SystemExit('module %s was tested whole and as part %s' % tuple(m.split('#', 1)))
    return merged


def compare(a_file, b_file):
    """Differences between two count TSVs: a module in only one, or any of its four numbers unequal."""
    a, b = merge([a_file]), merge([b_file])
    problems = []
    for module in sorted(set(a) | set(b)):
        if module not in a:
            problems.append('%s only in %s' % (module, b_file))
        elif module not in b:
            problems.append('%s only in %s' % (module, a_file))
        elif a[module] != b[module]:
            problems.append('%s: tests/failures/errors/skipped %s vs %s' % (module, a[module], b[module]))
    return problems


def collect(root):
    """The count TSVs under root, found recursively (#1703), and an error if there are none.

    download-artifact puts each artifact in its own folder when several match the pattern, but a single
    matching artifact (one modules shard) straight into the folder itself, so a `root/*/` glob finds nothing.
    """
    found = sorted(str(p) for p in Path(root).rglob('surefire-counts.tsv'))
    if not found:
        raise SystemExit('no surefire-counts.tsv under %s: no shard uploaded its counts' % root)
    return found


def adopt_single(root, shards):
    """With one shard selected, download-artifact leaves its files loose in root (#1703): move them into the
    `surefire-counts-<shard>` folder the other commands expect. Does nothing when root has no loose files or does not exist."""
    if not Path(root).is_dir():
        return  # nothing was downloaded: `merge-dir` reports that clearly (#1704)
    loose = [e for e in Path(root).iterdir() if e.is_file()]
    if not loose:
        return
    if len(shards) != 1:
        raise SystemExit('files directly under %s but %d shards were selected' % (root, len(shards)))
    target = Path(root) / ('surefire-counts-%s' % shards[0])
    target.mkdir(exist_ok=True)
    for entry in loose:
        entry.rename(target / entry.name)


def latest(root):
    """Keep the newest attempt of each shard (#1604): `surefire-counts-<shard>-a<N>` folders become
    `surefire-counts-<shard>`, the highest N winning and the older attempts removed.

    A shard that is re-run alone (`gh run rerun --failed`) uploads its counts again under the next attempt's
    name (an artifact of the same name could not be uploaded twice), while the shards that passed keep their
    first attempt's. Taking the highest attempt per shard gives the state of the run as it stands now. A folder
    without the `-a<N>` suffix (an older naming) is left alone; one that clashes with a kept shard is replaced.
    Returns the shard -> attempt chosen.
    """
    pattern = re.compile(r'^surefire-counts-(?P<shard>.+)-a(?P<attempt>\d+)$')
    attempts = {}
    for entry in sorted(Path(root).iterdir()):
        match = pattern.match(entry.name)
        if entry.is_dir() and match:
            attempts.setdefault(match.group('shard'), []).append((int(match.group('attempt')), entry))
    chosen = {}
    for shard_name, found in attempts.items():
        found.sort(key=lambda item: item[0])
        number, newest = found[-1]
        for _, older in found[:-1]:
            shutil.rmtree(older)
        target = Path(root) / ('surefire-counts-%s' % shard_name)
        if target.exists():
            shutil.rmtree(target)
        newest.rename(target)
        chosen[shard_name] = number
    return chosen


def verify(root, shards):
    """Problems with the shard artifacts under root: a shard missing, or one whose status is not success.

    Each shard uploads `surefire-counts-<shard>/shard-status.txt` holding its job.status.
    """
    problems = []
    for name in shards:
        status = Path(root) / ('surefire-counts-%s' % name) / 'shard-status.txt'
        if not status.is_file():
            problems.append('shard %s did not report' % name)
        elif status.read_text(encoding='utf-8').strip() != 'success':
            problems.append('shard %s finished as %s' % (name, status.read_text(encoding='utf-8').strip()))
        tsv_file = status.with_name('surefire-counts.tsv')
        if tsv_file.is_file():
            for module, row in merge([tsv_file]).items():
                if row[1] or row[2]:
                    problems.append('%s: %d failures, %d errors' % (module, row[1], row[2]))
        elif status.is_file():
            problems.append('shard %s has no test counts' % name)
    return problems


def tsv(totals, total_row=False):
    lines = ['module\ttests\tfailures\terrors\tskipped']
    for module in sorted(totals):
        lines.append('\t'.join([module] + [str(n) for n in totals[module]]))
    if total_row:
        sums = [sum(row[i] for row in totals.values()) for i in range(4)]
        modules = {m.split('#', 1)[0] for m in totals}
        lines.append('\t'.join(['TOTAL (%d modules)' % len(modules)] + [str(n) for n in sums]))
    return '\n'.join(lines)


def main(argv):
    if len(argv) == 3 and argv[1] == 'count':
        print(tsv(count(argv[2])))
    elif len(argv) == 5 and argv[1] == 'count' and argv[3] == '--part':
        print(tsv(count(argv[2], argv[4])))
    elif len(argv) == 3 and argv[1] == 'merge-dir':
        print(tsv(merge(collect(argv[2])), total_row=True))
    elif len(argv) == 4 and argv[1] == 'adopt-single':
        adopt_single(argv[2], [name for name in argv[3].split(',') if name])
    elif len(argv) >= 3 and argv[1] == 'merge':
        print(tsv(merge(argv[2:]), total_row=True))
    elif len(argv) == 4 and argv[1] == 'compare':
        problems = compare(argv[2], argv[3])
        for problem in problems:
            print('DIFFERENT: ' + problem)
        print('equal' if not problems else '%d module(s) differ' % len(problems))
        raise SystemExit(1 if problems else 0)
    elif len(argv) == 3 and argv[1] == 'latest':
        for name, number in sorted(latest(argv[2]).items()):
            print('shard %s: attempt %d' % (name, number))
    elif len(argv) in (3, 4) and argv[1] == 'verify':
        # the shards the run was told to start (select): a shard that was skipped has nothing to report
        shards = [name for name in (argv[3].split(',') if len(argv) == 4 else []) if name]
        if not shards:
            shards = [line for line in subprocess.check_output(
                [sys.executable, str(Path(__file__).with_name('modules-shard.py')), '--shards'], text=True).split() if line]
        problems = verify(argv[2], shards)
        for problem in problems:
            print('::error::' + problem)
        raise SystemExit(1 if problems else 0)
    else:
        raise SystemExit(__doc__)


if __name__ == '__main__':
    main(sys.argv)

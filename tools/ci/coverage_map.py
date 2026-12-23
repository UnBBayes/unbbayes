#!/usr/bin/env python3
"""The coverage map: which test classes run each production source file (#2819, test selection stage 0).

    tools/ci/coverage_map.py part <root> --name <job> [--seconds N] -o part.json    one test job's part, from the files under <root>
    tools/ci/coverage_map.py merge <dir> --commit SHA [--run-url URL] [--expect a,b,...] [--summary FILE] -o coverage-map.json
                                                       joins every part-*.json found under <dir>

`part` reads two things each module's tests left in its `target/`: `coverage-map/<test class>.txt`, the classes that ran during that
test class (tools/ci/coverage-map-agent), and the surefire reports, which name every test class that ran and its time.
How to read the map, and how old it may be: tools/ci/coverage-map-agent/README.md.
"""
import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET
from datetime import datetime, timezone
from pathlib import Path

FORMAT = 1
# what the Build's test jobs test; web, mcp, tools and docs are not in the map, so a change there is an unknown file to its readers
TESTED_ROOTS = ('src', 'modules')
SKIPPED_FOLDERS = {'target', '.git', 'node_modules', 'mvn_lib'}
PACKAGE = re.compile(r'^\s*package\s+([\w.]+)\s*;', re.M)
STARTED_PROCESS = '!started-process'   # CoverageAgent.STARTED_PROCESS: the test class started another program
# a type declared at the start of a line's code: Bar.java may hold `class Foo` beside `class Bar`; an indented match is a nested type, harmless
TYPE = re.compile(r'^[ \t]*(?:(?:public|protected|private|final|abstract|static|strictfp|sealed|non-sealed)\s+)*(?:class|interface|enum|record|@interface)\s+(\w+)', re.M)


def read(path):
    """Source text; a few old files are Latin-1, and only names are read from them."""
    data = path.read_bytes()
    try:
        return data.decode('utf-8')
    except UnicodeDecodeError:
        return data.decode('latin-1')


def module_of(path):
    """The module's folder for a path relative to the repository: what stands before `src/` or `target/`; the core is '.'."""
    parts = Path(path).parts
    i = next(k for k, p in enumerate(parts) if p in ('src', 'target'))
    return '/'.join(parts[:i]) or '.'


def production_sources(root):
    """class name -> production source files that declare it (more than one when modules hold copies of a class)."""
    index = {}
    for file in sorted(f for top in TESTED_ROOTS for f in Path(root, top).rglob('*.java')):
        rel = file.relative_to(root)
        if SKIPPED_FOLDERS & set(rel.parts) or 'src' not in rel.parts or 'test' in rel.parts[rel.parts.index('src'):][:2]:
            continue
        text = read(file)
        package = PACKAGE.search(text)
        prefix = package.group(1) + '.' if package else ''
        for name in {file.stem, *TYPE.findall(text)}:
            index.setdefault(prefix + name, []).append(rel.as_posix())
    return index


def outer(class_name):
    """`a.B$C$1` -> `a.B`: a nested class lives in its outer class's file."""
    return class_name.split('$', 1)[0]


def part(root, name, seconds=None):
    """One test job's part: every test class it ran, with its time and the production files that ran during it."""
    root = Path(root)
    index = production_sources(root)
    tests = {}
    for report in sorted(root.rglob('TEST-*.xml')):
        rel = report.relative_to(root)
        if 'surefire-reports' not in rel.parts or module_of(rel).split('/')[0] not in ('.', 'modules'):
            continue
        suite = ET.parse(report).getroot()
        if int(suite.get('tests', '0')) == 0:
            continue
        key = module_of(rel) + '|' + (suite.get('name') or report.stem[len('TEST-'):])
        tests[key] = {'seconds': float(suite.get('time', '0').replace(',', '')), 'files': None, 'process': False}
    for listing in sorted(root.rglob('coverage-map/*.txt')):
        rel = listing.relative_to(root)
        if 'target' not in rel.parts:
            continue
        key = module_of(rel) + '|' + listing.stem
        names = read(listing).split()
        files = {f for c in names for f in index.get(outer(c), ())}
        if key in tests:       # a file with no report is a test class whose module's reports are gone: its data would be half a story
            tests[key].update(files=sorted(files), process=STARTED_PROCESS in names)
    return {'format': FORMAT, 'name': name, 'test_step_seconds': seconds, 'sources': sorted({f for fs in index.values() for f in fs}), 'tests': tests}


def merge(parts, commit, run_url=None, expected=(), now=None):
    """The map from the parts. A test class in two parts (a module split between two shards) keeps the files of both."""
    now = now or datetime.now(timezone.utc)
    tests, sources = {}, set()
    for p in parts:
        if p.get('format') != FORMAT:
            raise SystemExit('part %s has format %s, expected %s' % (p.get('name'), p.get('format'), FORMAT))
        sources |= set(p['sources'])
        for key, t in p['tests'].items():
            seen = tests.setdefault(key, {'seconds': 0.0, 'files': [], 'process': False})
            seen['seconds'] = round(seen['seconds'] + t['seconds'], 3)
            seen['process'] |= t['process']
            # one half without data makes the whole class unknown: it must always run
            seen['files'] = None if t['files'] is None or seen['files'] is None else sorted(set(seen['files']) | set(t['files']))
    names = sorted(tests)
    # always run a test class whose list is missing or empty (no change could select it), and one that started another
    # program: what that program ran, often UnBBayes in a second Java, is not in the list
    always = [k for k in names if not tests[k]['files'] or tests[k]['process']]
    by_file = {f: [] for f in sources}
    for i, k in enumerate(names):
        for f in tests[k]['files'] or ():
            by_file[f].append(i)
    return {
        'format': FORMAT,
        'commit': commit,
        'built_at': now.strftime('%Y-%m-%dT%H:%M:%SZ'),
        'run_url': run_url,
        'missing_parts': sorted(set(expected) - {p['name'] for p in parts}),
        'test_step_seconds': {p['name']: p['test_step_seconds'] for p in sorted(parts, key=lambda p: p['name'])},
        'tests': [{'module': k.split('|', 1)[0], 'class': k.split('|', 1)[1], 'seconds': tests[k]['seconds']} for k in names],
        'always_run': [names.index(k) for k in always],
        'sources': {f: {'module': module_of(f), 'tests': by_file[f]} for f in sorted(by_file)},
    }


def summary(m):
    """The map in a few lines, for the run's summary page."""
    sizes = sorted(len(s['tests']) for s in m['sources'].values() if s['tests'])
    always = [m['tests'][i] for i in m['always_run']]
    lines = ['### Coverage map', '', 'Commit `%s`, built %s.' % (m['commit'], m['built_at']), '',
             '| What | Number |', '|---|---|',
             '| Test classes | %d |' % len(m['tests']),
             '| Test classes that always run (no data, or they start another program) | %d |' % len(always),
             '| Production source files | %d |' % len(m['sources']),
             '| Production source files with no code seen running (interfaces, or no test runs them) | %d |' % (len(m['sources']) - len(sizes))]
    if sizes:
        lines.append('| Test classes per covered file, median / largest | %d / %d |' % (sizes[len(sizes) // 2], sizes[-1]))
    known = [s for s in m['test_step_seconds'].values() if s is not None]
    if known:
        lines.append('| Runner minutes of the test steps, with the coverage agent | %.1f |' % (sum(known) / 60))
    if m['missing_parts']:
        lines += ['', '**Incomplete:** no part from %s. Its test classes are not in the map, so they always run.' % ', '.join(m['missing_parts'])]
    if always:
        lines += ['', '<details><summary>Always run</summary>', ''] + ['- `%s` (%s)' % (t['class'], t['module']) for t in always] + ['', '</details>']
    return '\n'.join(lines) + '\n'


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest='command', required=True)
    p = sub.add_parser('part')
    p.add_argument('root')
    p.add_argument('--name', required=True)
    p.add_argument('--seconds', type=int)
    p.add_argument('-o', '--output', required=True)
    g = sub.add_parser('merge')
    g.add_argument('dir')
    g.add_argument('--commit', required=True)
    g.add_argument('--run-url')
    g.add_argument('--expect', default='')
    g.add_argument('--summary')
    g.add_argument('-o', '--output', required=True)
    a = parser.parse_args(argv)
    if a.command == 'part':
        result = part(a.root, a.name, a.seconds)
        print('coverage part %s: %d test classes, %d with data' % (a.name, len(result['tests']), sum(1 for t in result['tests'].values() if t['files'])))
    else:
        found = sorted(Path(a.dir).rglob('part-*.json'))
        if not found:
            sys.exit('no part-*.json under %s: no test job left its coverage part' % a.dir)
        result = merge([json.loads(f.read_text(encoding='utf-8')) for f in found], a.commit, a.run_url, [e for e in a.expect.split(',') if e])
        text = summary(result)
        print(text)
        if a.summary:
            with open(a.summary, 'a', encoding='utf-8') as f:
                f.write(text)
    Path(a.output).write_text(json.dumps(result, separators=(',', ':')) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main()

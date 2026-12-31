#!/usr/bin/env python3
"""Which test classes a pull request's changes would select, from the nightly coverage map (#2820, test selection stage 1).

    tools/ci/select_tests.py fetch --repo OWNER/NAME -o coverage-map.json      the newest map a nightly Build of main published
    tools/ci/select_tests.py report --map coverage-map.json --base REF [--head REF] [--summary FILE] [-o selection.json]

REPORT ONLY: every test still runs. `report` prints the selection next to the test classes today's per-module rule
(select_jobs.py) runs. The rules, for each changed file:

1. A production Java file with test classes in the map: those test classes.
2. A test class: itself, unless another test file names it. Then it is a helper too, and rule 4 decides.
3. A file select_jobs.py counts as docs, or one of the parts with their own workflows (web, mcp, python): the page tests.
4. Any other file: what today's rule runs for it, up to everything. That is a build file, a data file, a deleted file, a
   test helper, and a production file that is new or has an empty list in the map (an interface, for example).

Added for every changed file: the test classes of today's rule that name its folder, themselves or through a helper. They may
read it as text or data, which the map can't see: ActionNamesInTextTest reads Java sources, and CoreDescriptorCopiesTest
reads the modules' plugin.xml files.

Added to every selection: the map's `always_run` classes, and the test classes the map doesn't name. With no map, or
one older than 48 hours, everything today's rule runs is selected. The same happens if the map selects a test class outside today's rule,
because then the modules' POMs lack a dependency.

What the map can't see: tools/ci/coverage-map-agent/README.md.
"""
import argparse
import io
import json
import re
import subprocess
import sys
import zipfile
from collections import Counter
from datetime import datetime, timedelta, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import coverage_map
import select_jobs

FORMAT = 1
MAX_AGE = timedelta(hours=48)
TEST_ROOT = 'src/test/java/'
TEST_NAME = re.compile(r'(Test.*|.*(Test|Tests|TestCase))$')   # what surefire runs by default
HOLDS_TESTS = re.compile(r'@\w*Test\b|@(RunWith|Theory|TestFactory)\b|\bextends\s+\w*Test\w*')
WORD = re.compile(r'\w+')


class TestFile:
    """A Java file under src/test/java: its test class id (`module|class`), and whether surefire would run it."""

    def __init__(self, path, text):
        at = path.index(TEST_ROOT)
        self.path = path
        self.module = path[:at].rstrip('/') or '.'
        self.name = path[at + len(TEST_ROOT):-len('.java')].replace('/', '.')
        self.stem = self.name.rsplit('.', 1)[-1]
        self.id = self.module + '|' + self.name
        self.names = re.sub(r'"\s*,\s*"', '/', text)   # Paths.get("src", "main") names src/main
        self.words = set(WORD.findall(text))
        self.runs = bool(TEST_NAME.match(self.stem) and HOLDS_TESTS.search(text)
                         and not re.search(r'\babstract\s+class\s+%s\b' % re.escape(self.stem), text))


def test_files(root):
    """Every Java file under src/test/java of the core and the modules."""
    found = []
    for top in coverage_map.TESTED_ROOTS:
        for file in sorted(Path(root, top).rglob('*.java')):
            rel = file.relative_to(root)
            if TEST_ROOT in rel.as_posix() and not coverage_map.SKIPPED_FOLDERS & set(rel.parts):
                found.append(TestFile(rel.as_posix(), coverage_map.read(file)))
    return found


def is_page_test(test_id):
    module, name = test_id.split('|', 1)
    # the core's: everything of unbbayes.docs; a module's: its tutorial page tests, which the job plugins runs (#4747)
    return name.startswith('unbbayes.docs.') and (module == '.' or name.endswith('PageTest'))


def class_path(source):
    """`modules/m/src/main/java/a/B.java` -> `a/B.java`; some old modules keep their sources right under src/."""
    return re.sub(r'^(.*/)?src/(main/java/)?', '', source)


def split_module(path):
    """`modules/a/b/src/x` -> (`modules/a/b`, `src/x`); a module's folder ends before src/ or plugins/. The core is '.'."""
    parts = path.split('/')
    if parts[0] != 'modules' or len(parts) < 3:
        return '.', path
    end = next((k for k, p in enumerate(parts) if k > 1 and p in ('src', 'plugins')), len(parts) - 1)
    return '/'.join(parts[:end]), '/'.join(parts[end:])


def names_folder(path):
    """A pattern for the text of a test that reads this file: it names `docs`, all of `src`, `src/main` but not another folder in it, or a file at the top."""
    parts = path.split('/')
    if parts[0] != 'src' or len(parts) < 3:
        return r'(?<![\w.])%s(?![\w-])' % re.escape(parts[0])
    other = r'(?!/(?!%s\b)\w)' % re.escape(parts[2]) if len(parts) > 3 else ''
    return r'"src/?"|(?<![\w.])%s(?![\w-])%s' % (re.escape('/'.join(parts[:2])), other)


def readers(path, files):
    """The test classes that may read this file as text or data: they name its folder, directly or through a helper.

    A module's own tests run in its folder, so they name what follows it; other tests name `modules` or the module's folder."""
    module, rest = split_module(path)
    own = re.compile(names_folder(rest))
    if module == '.':
        named = [f for f in files if own.search(f.names)]
    else:
        others = re.compile(r'(?<![\w.])(modules|%s)(?=/|")' % re.escape(module.rsplit('/', 1)[-1]))
        named = [f for f in files if others.search(f.names) or (f.module == module and own.search(f.names))]
    helpers = {f.stem for f in named if not f.runs}
    seen = set()
    while helpers - seen:   # a helper may be used by another helper
        new = helpers - seen
        seen |= new
        users = [f for f in files if f.words & new]
        named += users
        helpers |= {f.stem for f in users if not f.runs}
    return {f.id for f in named if f.runs}


class Selection:
    """Works out the selection for one change. `changed` is what changed_files() returns."""

    def __init__(self, root, coverage, changed, now=None):
        self.map = coverage
        self.changed = changed
        self.projects = select_jobs.find_projects(root)
        self.files = test_files(root)
        self.by_path = {f.path: f for f in self.files}
        self.reasons = []       # (rule, path, how many test classes): every file sent to today's rule, or the whole change
        self.now = now or datetime.now(timezone.utc)
        self.seconds, self.mapped, self.read_by = {}, [], {}
        in_tree = {f.id for f in self.files if f.runs}
        if coverage:
            self.mapped = [t['module'] + '|' + t['class'] for t in coverage['tests']]
            self.copies = Counter(class_path(f) for f in coverage['sources'])
            self.seconds = {i: t['seconds'] for i, t in zip(self.mapped, coverage['tests'])}
        deleted = {p for p, status in changed.items() if status == 'D'}
        gone = {i for i in self.mapped if self.source_of(i) in deleted}
        self.every = (in_tree | set(self.mapped)) - gone
        self.unmapped = in_tree - set(self.mapped)
        self.today_rule = select_jobs.select(root, self.projects, sorted(changed), 'pull_request', 'refs/heads/feature')
        self.today = self.in_modules(self.today_rule['modules']) if not self.today_rule['full'] else set(self.every)

    @staticmethod
    def source_of(test_id):
        module, name = test_id.split('|', 1)
        return ('' if module == '.' else module + '/') + TEST_ROOT + coverage_map.outer(name).replace('.', '/') + '.java'

    def in_modules(self, folders):
        """The core's tests and all page tests run for every change (jobs build and plugins); the rest by module."""
        return {i for i in self.every if i.split('|', 1)[0] in {'.', *folders} or is_page_test(i)}

    def todays(self, path):
        """What today's rule runs for this file alone, without the core's tests when only a module changed."""
        kind, folder = select_jobs.classify(path, self.projects)
        if kind != 'project':
            return set(self.every)
        closure = select_jobs.affected_closure(self.projects, {folder})
        return {i for i in self.every if i.split('|', 1)[0] in closure}

    def readers_of(self, path):
        """readers(), worked out once for all changed files of a folder."""
        module, rest = split_module(path)
        key = module, names_folder(rest)
        if key not in self.read_by:
            self.read_by[key] = readers(path, self.files)
        return self.read_by[key]

    def of(self, path, status):
        """(test classes, rule) for one changed file; the rule is None unless today's rule decided."""
        kind, _ = select_jobs.classify(path, self.projects)
        test = self.by_path.get(path)
        if not test and kind in ('docs', 'own'):
            return {i for i in self.every if is_page_test(i)}, None
        if status == 'D':
            return self.todays(path), 'deleted file'
        if test:
            if test.runs and not any(test.stem in f.words for f in self.files if f is not test):
                return {test.id}, None
            return self.todays(path), 'test helper'
        source = self.map['sources'].get(path)
        if source and source['tests']:
            tests = {self.mapped[i] for i in source['tests']} & self.every
            # two modules may hold a copy of a class, and the map lists its tests under both files: keep this copy's
            return (tests & self.todays(path) if self.copies[class_path(path)] > 1 else tests), None
        if source:
            return self.todays(path), 'no test class seen running it (an interface, for example)'
        if path.endswith('.java'):
            return self.todays(path), 'new or unknown Java file'
        if kind == 'full' and not path.startswith(('src/', 'modules/')):
            return self.todays(path), 'build file or unknown file'
        return self.todays(path), 'data file or build file of a module or the core'

    def whole(self, reason):
        self.reasons.append((reason, None, len(self.today)))
        return set(self.today), set(), set()

    def compute(self):
        """(selected, always, unmapped): all within what today's rule runs."""
        if not self.map:
            return self.whole('no coverage map')
        age = self.now - datetime.strptime(self.map['built_at'], '%Y-%m-%dT%H:%M:%SZ').replace(tzinfo=timezone.utc)
        if age > MAX_AGE:
            return self.whole('the map is %d hours old' % (age.total_seconds() // 3600))
        if not self.changed:
            return self.whole('no changed files known')
        chosen, read = set(), set()
        for path in sorted(self.changed):
            tests, rule = self.of(path, self.changed[path])
            if rule:
                self.reasons.append((rule, path, len(tests)))
            chosen |= tests
            read |= self.readers_of(path)
        outside = chosen - self.today
        if outside:
            return self.whole("the map selects a test class outside today's rule, so a POM lacks a dependency: " + ', '.join(sorted(outside)[:5]))
        always = {self.mapped[i] for i in self.map['always_run']} & self.today
        unmapped = self.unmapped & self.today
        # a test may name a folder it never opens, so one outside today's rule is no sign of a missing dependency
        return chosen | (read & self.today) | always | unmapped, always, unmapped

    def result(self):
        selected, always, unmapped = self.compute()
        skipped = self.today - selected
        def total(ids):
            return round(sum(self.seconds.get(i, 0) for i in ids), 1)
        return {
            'format': FORMAT,
            'map': {k: self.map[k] for k in ('commit', 'built_at', 'run_url', 'missing_parts')} if self.map else None,
            'changed': self.changed,
            'today': {'full': self.today_rule['full'], 'reason': self.today_rule['reason'], 'tests': len(self.today), 'seconds': total(self.today)},
            'fallback': [{'rule': r, 'file': p, 'tests': n} for r, p, n in self.reasons],
            'selected': sorted(selected), 'always_run': sorted(always), 'not_in_map': sorted(unmapped), 'skipped': sorted(skipped),
            'seconds': {'selected': total(selected), 'skipped': total(skipped)},
        }


def listing(title, ids):
    if not ids:
        return []
    by_module = {}
    for i in ids:
        module, name = i.split('|', 1)
        by_module.setdefault('core' if module == '.' else module, []).append(name)
    return ['', '<details><summary>%s (%d)</summary>' % (title, len(ids)), ''] + \
        ['- **%s:** %s' % (m, ', '.join('`%s`' % n for n in names)) for m, names in sorted(by_module.items())] + ['', '</details>']


def summary(r):
    """The report as Markdown, for the run's summary page and its log."""
    m = r['map']
    lines = ['### Test selection (report only: every test ran)', '']
    lines.append('Map of commit `%s`, built %s.' % (m['commit'], m['built_at']) if m else 'No coverage map was found.')
    if m and m['missing_parts']:
        lines.append('It lacks the jobs %s, so their test classes count as not in the map.' % ', '.join(m['missing_parts']))
    lines += ['', '| Test classes | Number | Seconds in the map |', '|---|---:|---:|',
              "| Today's rule runs | %d | %.0f |" % (r['today']['tests'], r['today']['seconds']),
              '| The selection would run | %d | %.0f |' % (len(r['selected']), r['seconds']['selected']),
              '| of these, always run | %d | |' % len(r['always_run']),
              '| of these, not in the map | %d | |' % len(r['not_in_map']),
              '| The selection would skip | %d | %.0f |' % (len(r['skipped']), r['seconds']['skipped'])]
    if r['fallback']:
        lines += ['', "**Decided by today's rule:**", '']
        for rule, n in Counter(f['rule'] for f in r['fallback']).most_common():
            paths = ['`%s`' % f['file'] for f in r['fallback'] if f['rule'] == rule and f['file']]
            lines.append('- %s%s' % (rule, ': ' + ', '.join(paths[:5]) + (' and %d more' % (n - 5) if n > 5 else '') if paths else ''))
    fixed = set(r['always_run']) | set(r['not_in_map'])
    lines += listing('Selected by the change', [i for i in r['selected'] if i not in fixed])
    lines += listing('Always run', r['always_run'])
    lines += listing('Not in the map', r['not_in_map'])
    return '\n'.join(lines) + '\n'


def changed_files(root, base, head):
    """{path: 'D' if the checked-out tree no longer has it, else 'M'}; empty, which runs everything, if git can't read the change."""
    return {path: 'M' if Path(root, path).exists() else 'D' for path in select_jobs.changed_files(root, base, head) or ()}


def newest(artifacts):
    """The newest map that a run of this repository's own main left; a fork's branch may be called main too."""
    own = [a for a in artifacts if not a['expired'] and a['workflow_run']['head_branch'] == 'main'
           and a['workflow_run']['head_repository_id'] == a['workflow_run']['repository_id']]
    return max(own, key=lambda a: a['created_at'], default=None)


def gh_api(path):
    return subprocess.run(['gh', 'api', path], capture_output=True, check=True).stdout


def fetch(repo, api=gh_api):
    """The newest map's JSON text, or None."""
    found = newest(json.loads(api('repos/%s/actions/artifacts?name=coverage-map&per_page=30' % repo))['artifacts'])
    if not found:
        return None
    with zipfile.ZipFile(io.BytesIO(api('repos/%s/actions/artifacts/%d/zip' % (repo, found['id'])))) as z:
        return z.read('coverage-map.json').decode('utf-8')


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest='command', required=True)
    f = sub.add_parser('fetch')
    f.add_argument('--repo', required=True)
    f.add_argument('-o', '--output', required=True)
    r = sub.add_parser('report')
    r.add_argument('--root', default='.')
    r.add_argument('--map', required=True, help='a file that is not there means: no map')
    r.add_argument('--base', required=True)
    r.add_argument('--head', default='HEAD', help='must be what is checked out')
    r.add_argument('--summary')
    r.add_argument('-o', '--output')
    a = parser.parse_args(argv)
    if a.command == 'fetch':
        text = fetch(a.repo)
        if text is None:
            print('no coverage map found')
        else:
            Path(a.output).write_text(text, encoding='utf-8')
        return
    coverage = json.loads(Path(a.map).read_text(encoding='utf-8')) if Path(a.map).exists() else None
    if coverage and coverage.get('format') != coverage_map.FORMAT:
        sys.exit('the map has format %s, expected %s' % (coverage.get('format'), coverage_map.FORMAT))
    result = Selection(Path(a.root).resolve(), coverage, changed_files(a.root, a.base, a.head)).result()
    text = summary(result)
    print(text)
    if a.summary:
        with open(a.summary, 'a', encoding='utf-8') as out:
            out.write(text)
    if a.output:
        Path(a.output).write_text(json.dumps(result, separators=(',', ':')) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main()

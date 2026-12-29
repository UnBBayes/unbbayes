#!/usr/bin/env python3
"""Would the test selection have missed a failure, and what time would it save? (#2820, test selection stage 1)

    tools/ci/count_misses.py --repo OWNER/NAME --since 2026-12-25T00:00:00Z [--cache DIR] [-o report.md]

Reads what the Builds left on GitHub, and needs `gh`, signed in. It counts the pull requests merged into main since then whose Build
reported a selection from a coverage map (tools/ci/select_tests.py; the artifact test-selection-a<attempt>).

Misses. For every failed Build of such a pull request, on the pull request or in the merge queue, each failed test class is one of:
- selected: the selection would have run it;
- MISSED: today's rule ran it, and the selection would have skipped it;
- not in today's rule: this change alone runs it neither today nor with the selection.
A failed Build of main names no pull request, so for its failed test classes the report lists the pull requests merged since the last green nightly
that select it and that skip it, to be judged by hand. A failure that has nothing to do with the change (a test that fails now and then)
counts too: explain it where the report is posted. Not seen: failures of a Build that was cancelled, or that passed when run again.

Time saved. For the last green Build of each pull request that was not run again, every job that runs tests becomes shorter by the map's seconds of the
test classes it would skip; a module shard with none left goes away. The saving is how much earlier the last job would have ended.
`plugins` stays as it is, and `newer-java` is shortened only in the second figure (stage 3 of the design).
"""
import argparse
import importlib.util
import io
import json
import re
import statistics
import subprocess
import xml.etree.ElementTree as ET
import zipfile
from datetime import datetime
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('modules_shard', HERE / 'modules-shard.py')
shards = importlib.util.module_from_spec(spec)
spec.loader.exec_module(shards)

SELECTION = re.compile(r'test-selection-a(\d+)$')
QUEUE_BRANCH = re.compile(r'gh-readonly-queue/main/pr-(\d+)-')
SHARD_JOB = re.compile(r'modules shard \(([\w-]+)\)')
CORE_JOBS = ('build', 'headless')
NEWER_JAVA = 'newer-java (25, 27)'
REPORTS_OF = {'surefire-reports': 'build', 'plugin-check': 'plugins', 'surefire-reports-modules-released-core': 'modules-released-core / test'}


class GitHub:
    """The API calls, with finished answers kept in a folder. A run that has ended changes only if it is run again: use a new folder then."""

    def __init__(self, repo, cache):
        self.repo, self.cache = repo, Path(cache)
        self.cache.mkdir(parents=True, exist_ok=True)

    def call(self, path):
        return subprocess.run(['gh', 'api', 'repos/%s/%s' % (self.repo, path)], capture_output=True, check=True).stdout

    def kept(self, name, path):
        file = self.cache / name
        if not file.exists():
            file.write_bytes(self.call(path))
        return file.read_bytes()

    def runs(self, event, since, status=None, branch=None):
        """The Builds of one event since a time, newest first. GitHub lists at most 1000 for a question, so it is asked again for the older ones."""
        query = 'actions/workflows/build.yml/runs?event=%s&per_page=100' % event
        query += ''.join('&%s=%s' % (k, v) for k, v in (('status', status), ('branch', branch)) if v)
        found, until = {}, '*'
        while True:
            before = len(found)
            for page in range(1, 11):
                batch = json.loads(self.call('%s&created=%s..%s&page=%d' % (query, since, until, page)))['workflow_runs']
                found.update((r['id'], r) for r in batch)
                if len(batch) < 100:
                    return sorted(found.values(), key=lambda r: r['created_at'], reverse=True)
            if len(found) == before:
                raise SystemExit('Over 1000 Builds in one second (%s): the count would leave some out' % until)
            until = min(r['created_at'] for r in found.values())   # this second again: more Builds can have it

    def merged(self, since):
        out = subprocess.run(['gh', 'pr', 'list', '-R', self.repo, '--state', 'merged', '--base', 'main', '--limit', '1000', '--search', 'merged:>=' + since,
                              '--json', 'number,headRefName,mergedAt,title'], capture_output=True, check=True).stdout
        found = json.loads(out)
        if len(found) >= 1000:
            raise SystemExit('GitHub lists at most 1000 merged pull requests, so the count would leave some out: take a later --since')
        return found

    def whole(self, name, path, key):
        """A list that has to fit in one page, so that nothing is left out."""
        answer = json.loads(self.kept(name, path + '?per_page=100'))
        if answer['total_count'] > len(answer[key]):
            raise SystemExit('%s has %d %s, and only %d were read' % (path, answer['total_count'], key, len(answer[key])))
        return answer[key]

    def artifacts(self, run):
        return self.whole('artifacts-%d.json' % run, 'actions/runs/%d/artifacts' % run, 'artifacts')

    def jobs(self, run):
        return self.whole('jobs-%d.json' % run, 'actions/runs/%d/jobs' % run, 'jobs')

    def archive(self, artifact):
        return zipfile.ZipFile(io.BytesIO(self.kept('artifact-%d.zip' % artifact['id'], 'actions/artifacts/%d/zip' % artifact['id'])))


def failed_tests(name, archive):
    """The failed test classes in one artifact of surefire reports, as `module|class`."""
    found = set()
    for entry in archive.namelist():
        if not re.search(r'(^|/)TEST-[^/]*\.xml$', entry):
            continue
        suite = ET.fromstring(archive.read(entry))
        if int(suite.get('failures', '0')) + int(suite.get('errors', '0')) == 0:
            continue
        folder = entry.split('/target/')[0] if '/target/' in entry else ''
        if name.startswith('surefire-reports-modules-'):   # paths start below modules/
            folder = 'modules/' + folder
        found.add((folder or '.') + '|' + suite.get('name').split('$')[0])   # a nested class runs with its outer class, which is what is selected
    return found


def job_of(artifact):
    """The name of the job that keeps its reports in this artifact, or how that name starts; None for another artifact."""
    if artifact in REPORTS_OF:
        return REPORTS_OF[artifact]
    if artifact.startswith('surefire-reports-java-'):
        return NEWER_JAVA
    if artifact.startswith('surefire-reports-modules-'):   # the shards of the nightly end in "on Mac"
        return 'modules shard (%s)' % artifact[len('surefire-reports-modules-'):]
    return artifact[len('surefire-reports-'):] if artifact.startswith('surefire-reports-') else None


def failures(github, run):
    """(failed test classes, failed jobs that left no failed test class) of one Build."""
    found, explained = set(), []
    for a in github.artifacts(run):
        job = job_of(a['name'])
        if job and not a['expired']:
            tests = failed_tests(a['name'], github.archive(a))
            found |= tests
            explained += [job] if tests else []
    # `modules` only says whether the shards passed. GitHub calls a job that ran into its time limit cancelled.
    failed = [j['name'] for j in github.jobs(run) if j['conclusion'] in ('failure', 'timed_out', 'cancelled') and j['name'] != 'modules']
    return found, sorted(name for name in failed if not name.startswith(tuple(explained)))


def selection(github, run):
    """The selection one Build reported, from its newest attempt, or None."""
    found = [(int(SELECTION.match(a['name']).group(1)), a) for a in github.artifacts(run) if SELECTION.match(a['name']) and not a['expired']]
    if not found:
        return None
    return json.loads(github.archive(max(found, key=lambda x: x[0])[1]).read('selection.json'))


def verdict(test, chosen):
    if test in chosen['selected']:
        return 'selected'
    return 'MISSED' if test in chosen['skipped'] else "not in today's rule"


def tests_of_job(job, tests):
    """The test classes among `tests` that a job of the Build runs, or None for a job whose time selection doesn't change."""
    if job in CORE_JOBS or job == NEWER_JAVA:
        return {t for t in tests if t.startswith('.|')}
    shard = SHARD_JOB.match(job)
    if not shard or shard.group(1) not in shards.SHARDS:
        return None
    name = shard.group(1)
    folders = {'modules/' + m for m in (shards.shard_modules(name, shards.all_modules()))}
    mine = set()
    for t in tests:
        folder, test = t.split('|', 1)
        parts = shards.SPLIT.get(folder[len('modules/'):])
        if folder in folders and parts and name in parts:
            named = test.rsplit('.', 1)[-1] in (parts[name] or [c for cs in parts.values() for c in cs or ()])
            if named != (parts[name] is not None):
                continue
        if folder in folders:
            mine.add(t)
    return mine


def seconds(job, key):
    return datetime.strptime(job[key], '%Y-%m-%dT%H:%M:%SZ').timestamp()


def saving(jobs, chosen, class_seconds, newer_java=False):
    """(seconds the run would end earlier, runner seconds saved)."""
    before, after, runner = [], [], 0.0
    shard_ends, new_shard_ends, verdicts = [], [], []
    for job in jobs:
        if job['conclusion'] != 'success':
            continue
        start, end = seconds(job, 'started_at'), seconds(job, 'completed_at')
        if job['name'] == 'modules':   # waits for the shards
            verdicts.append((start, end))
            continue
        new_end = end
        skipped = tests_of_job(job['name'], chosen['skipped']) if newer_java or job['name'] != NEWER_JAVA else None
        shard = SHARD_JOB.match(job['name'])
        if skipped:
            if shard and not tests_of_job(job['name'], chosen['selected']):
                new_end = start
            else:   # a shard that tests two modules at a time (-T 2) gains half
                args = shards.ARGS.get(shard.group(1), []) if shard else []
                threads = int(args[args.index('-T') + 1]) if '-T' in args else 1
                new_end = max(start, end - sum(class_seconds.get(t, 0) for t in skipped) / threads)
        runner += end - new_end
        before.append(end)
        after.append(new_end)
        if shard:
            shard_ends.append(end)
            new_shard_ends.append(new_end)
    for start, end in verdicts:
        before.append(end)
        after.append(end - (max(shard_ends) - max(new_shard_ends)) if shard_ends else end)
    return (max(before) - max(after), runner) if before else (0.0, 0.0)


def map_seconds(github, chosen):
    """{test class: seconds} of the map a selection used."""
    run = int(chosen['map']['run_url'].rstrip('/').rsplit('/', 1)[-1])
    found = [a for a in github.artifacts(run) if a['name'] == 'coverage-map' and not a['expired']]
    if not found:
        return None
    m = json.loads(github.archive(max(found, key=lambda a: a['created_at'])).read('coverage-map.json'))
    return {t['module'] + '|' + t['class']: t['seconds'] for t in m['tests']}


def collect(github, since):
    merged = {p['number']: p for p in github.merged(since)}
    by_branch = {}
    for p in merged.values():
        by_branch.setdefault(p['headRefName'], []).append(p)
    pr_runs = {}      # pull request -> its finished Builds, newest first
    for run in github.runs('pull_request', since):
        for p in by_branch.get(run['head_branch'], ()):   # a branch name can be used again: the run belongs to the first merge after it
            later = [q for q in by_branch[run['head_branch']] if q['mergedAt'] >= run['created_at']]
            if later and p is min(later, key=lambda q: q['mergedAt']) and run['conclusion'] in ('success', 'failure'):
                pr_runs.setdefault(p['number'], []).append(run)
    covered, savings, rows, unread = {}, [], [], []
    for number, runs in sorted(pr_runs.items()):
        chosen = {r['id']: selection(github, r['id']) for r in runs}
        usable = [r for r in runs if chosen[r['id']] and chosen[r['id']]['map']]
        if not usable:
            continue
        covered[number] = chosen[usable[0]['id']]
        # a job that was run again ends long after the others, so such a Build says nothing about the time
        green = next((r for r in usable if r['conclusion'] == 'success' and r['run_attempt'] == 1), None)
        times = map_seconds(github, chosen[green['id']]) if green else None
        if times is not None:
            jobs = github.jobs(green['id'])
            savings.append((number, saving(jobs, chosen[green['id']], times), saving(jobs, chosen[green['id']], times, newer_java=True)))
        for run in runs:
            if run['conclusion'] == 'failure' and run in usable:
                failed, silent = failures(github, run['id'])
                rows += [(number, 'pull request', run['id'], t, verdict(t, chosen[run['id']])) for t in sorted(failed)]
                unread += [(number, 'pull request', run['id'], j) for j in silent]
    for run in github.runs('merge_group', since, status='failure'):
        match = QUEUE_BRANCH.match(run['head_branch'])
        number = int(match.group(1)) if match else None
        if number in covered:
            failed, silent = failures(github, run['id'])
            rows += [(number, 'merge queue', run['id'], t, verdict(t, covered[number])) for t in sorted(failed)]
            unread += [(number, 'merge queue', run['id'], j) for j in silent]
    nightlies = github.runs('schedule', since)
    main = []
    for run in [r for r in nightlies + github.runs('push', since, branch='main') if r['conclusion'] == 'failure']:
        start = max([r['created_at'] for r in nightlies if r['conclusion'] == 'success' and r['created_at'] < run['created_at']], default=since)
        between = [n for n in covered if start <= merged[n]['mergedAt'] <= run['created_at']]
        failed, silent = failures(github, run['id'])
        for t in sorted(failed):
            main.append((run['id'], t, [n for n in between if t in covered[n]['selected']], [n for n in between if t in covered[n]['skipped']]))
        unread += [(None, 'main', run['id'], j) for j in silent]
    return {'merged': len(merged), 'covered': covered, 'savings': savings, 'failures': rows, 'main': main, 'unread': unread}


def p90(values):
    ordered = sorted(values)
    return ordered[max(0, -(-9 * len(ordered) // 10) - 1)]


def shown(test):
    module, name = test.split('|', 1)
    return '`%s` (%s)' % (name, 'core' if module == '.' else module)


def report(r, repo, since):
    link = 'https://github.com/%s/actions/runs/%d'
    misses = [f for f in r['failures'] if f[4] == 'MISSED']
    whole = sum(1 for s in r['covered'].values() if not s['skipped'])
    lines = ['### Test selection, report only: misses and time saved', '',
             'Pull requests merged into main since %s: %d. With a selection from a coverage map: **%d**.' % (since, r['merged'], len(r['covered'])), '',
             '| | Number |', '|---|---:|',
             '| Pull requests whose selection skips nothing | %d |' % whole,
             '| Failed test classes on them, pull request or merge queue | %d |' % len(r['failures']),
             '| **Of these, missed by the selection** | **%d** |' % len(misses)]
    if r['savings']:
        lines += ['', '| Seconds saved for each pull request | Median | 90th percentile |', '|---|---:|---:|']
        for label, values in (('Whole Build', [s[1][0] for s in r['savings']]), ('Whole Build, with `newer-java` selected too', [s[2][0] for s in r['savings']]),
                              ('Runner time', [s[1][1] for s in r['savings']])):
            lines.append('| %s | %.0f | %.0f |' % (label, statistics.median(values), p90(values)))
        lines += ['', 'Estimated from %d green Builds: the real job times, less the map\'s seconds of the skipped test classes.' % len(r['savings'])]
    if r['failures']:
        lines += ['', '| Pull request | Where | Failed test class | The selection |', '|---|---|---|---|']
        for n, where, run, test, v in sorted(r['failures'], key=lambda f: f[4] != 'MISSED'):
            lines.append('| #%d | [%s](%s) | %s | %s |' % (n, where, link % (repo, run), shown(test), '**MISSED**' if v == 'MISSED' else v))
    if r['main']:
        lines += ['', '**Failures on main, to judge by hand:**', '']
        lines += ['- %s in [this Build](%s): selected by %s; skipped by %s' % (shown(t), link % (repo, run), ', '.join('#%d' % n for n in yes) or 'none',
                                                                              ', '.join('#%d' % n for n in no) or 'none') for run, t, yes, no in r['main']]
    if r['unread']:
        lines += ['', '**Failed jobs without a failed test class** (a compile error, a time limit, a check):', '']
        lines += ['- %s%s in [this Build](%s)' % ('#%d, ' % n if n else '', '%s: `%s`' % (where, job), link % (repo, run)) for n, where, run, job in r['unread']]
    return '\n'.join(lines) + '\n'


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--repo', required=True)
    parser.add_argument('--since', required=True, help='UTC, such as 2026-12-25T00:00:00Z')
    parser.add_argument('--cache', default='target/count-misses')
    parser.add_argument('-o', '--output')
    a = parser.parse_args(argv)
    text = report(collect(GitHub(a.repo, a.cache), a.since), a.repo, a.since)
    print(text)
    if a.output:
        Path(a.output).write_text(text, encoding='utf-8')


if __name__ == '__main__':
    main()

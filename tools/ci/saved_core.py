#!/usr/bin/env python3
"""The core that main built, for the module shards of a change that has exactly the same core (#3627).

    saved_core.py key                       the key of this commit's core: a hash of everything its build reads
    saved_core.py stage DIR --key KEY       copies the core that was just installed to DIR, for the cache
    saved_core.py use DIR --key KEY         installs the core in DIR; writes `used=true` or `used=false` to GITHUB_OUTPUT
    saved_core.py compare DIR --key KEY     fails if the core in DIR is not the one that was just installed (the nightly run)

There is no "nearly the same" core: a key that differs in anything means that the shard builds the core from source, and so does a missing or
broken file. Run it from the root of the repository. --m2 names another Maven repository than ~/.m2/repository.
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

# What the core's build reads: its sources, how git writes them to the disk (.gitattributes), its pom.xml, the jars of the pom's own repository,
# Maven's settings in the project and in CI, and how CI builds, saves and restores it. testdata/ is only read by the core's tests, which don't
# run here.
INPUTS = ['src', '.gitattributes', 'pom.xml', 'lib', '.mvn', '.github/actions/maven-setup', 'tools/ci/mvn', 'tools/ci/settings.xml',
          'tools/ci/repo-filters', 'tools/ci/drop-own-jars.sh', '.github/actions/core', 'tools/ci/saved_core.py']
LIST = 'core.json'


def key(commit='HEAD'):
    """From the commit itself, not from the files on the disk, and from the exact Java, Maven and system."""
    tree = subprocess.run(['git', 'ls-tree', commit, '--', *INPUTS], check=True, capture_output=True, text=True).stdout
    if '\tsrc\n' not in tree or '\tpom.xml\n' not in tree:
        raise SystemExit('not at the root of the repository')
    maven = subprocess.run(['mvn', '-v'], check=True, capture_output=True, text=True).stdout
    tools = [re.sub(r'\x1b\[[0-9;]*m', '', x) for x in maven.splitlines()]
    tools = [x for x in tools if x.startswith(('Apache Maven ', 'Java version: '))]
    if len(tools) != 2:
        raise SystemExit('cannot read the versions from mvn -v')
    system = [os.environ.get(x, '') for x in ('RUNNER_OS', 'RUNNER_ARCH', 'ImageOS')]
    return 'core-' + hashlib.sha256('\n'.join([tree, *tools, *system]).encode()).hexdigest()


def version():
    return re.search(r'<version>([^<]+)</version>', Path('pom.xml').read_text(encoding='utf-8'))[1]


def installed(m2):
    return Path(m2) / 'org' / 'unbbayes' / 'unbbayes' / version()


def needed():
    return ['unbbayes-%s%s' % (version(), x) for x in ('.jar', '-tests.jar', '.pom')]


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def stage(folder, m2, name):
    folder = Path(folder)
    shutil.rmtree(folder, ignore_errors=True)
    shutil.copytree(installed(m2), folder / 'files')
    sums = {p.name: digest(p) for p in sorted((folder / 'files').iterdir())}
    missing = [x for x in needed() if x not in sums]
    if missing:
        raise SystemExit('the installed core has no ' + ', '.join(missing))
    (folder / LIST).write_text(json.dumps({'key': name, 'files': sums}, indent=1), encoding='utf-8')


def problem(folder, name):
    """Why the saved core cannot be used, or None."""
    try:
        saved = json.loads((Path(folder) / LIST).read_text(encoding='utf-8'))
        if saved['key'] != name:
            return 'it has another key'
        for x in needed():
            if x not in saved['files']:
                return 'it has no ' + x
        for x, wanted in saved['files'].items():
            if digest(Path(folder) / 'files' / x) != wanted:
                return x + ' is broken'
    except FileNotFoundError as e:
        return 'nothing saved, or a file is missing (%s)' % Path(e.filename).name
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as e:
        return 'cannot read it: %s' % e
    return None


def use(folder, m2, name):
    """Whether the saved core is now installed. Whatever is wrong with it, the shard goes on and builds the core."""
    why = problem(folder, name)
    if not why:
        try:
            shutil.rmtree(installed(m2), ignore_errors=True)
            shutil.copytree(Path(folder) / 'files', installed(m2))
        except OSError as e:
            shutil.rmtree(installed(m2), ignore_errors=True)
            why = 'cannot copy it: %s' % e
    print('Core: %s' % ('built from source, because of the saved one: ' + why if why else 'the one that main built from the same files') + ', key ' + name)
    return not why


def contents(jar):
    """The files of a jar, without the time of the build."""
    with zipfile.ZipFile(jar) as z:
        found = {x: z.read(x) for x in z.namelist()}
    if 'application.properties' in found:
        found['application.properties'] = re.sub(rb'(?m)^buildId=.*$', b'', found['application.properties'])
    return found


def compare(folder, m2, name):
    """What differs between the saved core and the one just built from the same files."""
    why = problem(folder, name)
    if why:
        return [why]
    different = []
    for x in needed():
        old, new = Path(folder) / 'files' / x, installed(m2) / x
        if x.endswith('.jar'):
            old, new = contents(old), contents(new)
            different += ['%s in %s' % (y, x) for y in sorted({*old, *new}) if old.get(y) != new.get(y)]
        elif old.read_bytes() != new.read_bytes():
            different.append(x)
    return different


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('what', choices=['key', 'stage', 'use', 'compare'])
    ap.add_argument('folder', nargs='?')
    ap.add_argument('--key')
    ap.add_argument('--m2', default=str(Path.home() / '.m2' / 'repository'))
    a = ap.parse_args(argv[1:])
    if a.what == 'key':
        print(key())
        return 0
    if not a.folder or not a.key:
        ap.error('%s needs a folder and --key' % a.what)
    if a.what == 'stage':
        stage(a.folder, a.m2, a.key)
    elif a.what == 'use':
        used = use(a.folder, a.m2, a.key)
        if os.environ.get('GITHUB_OUTPUT'):
            with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as f:
                f.write('used=%s\n' % str(used).lower())
    else:
        different = compare(a.folder, a.m2, a.key)
        print('The saved core and the one built now: ' + ('the same files' if not different else 'DIFFERENT\n  ' + '\n  '.join(different[:50])))
        if different:
            print('Something that the build reads is missing in the key: add it to INPUTS in tools/ci/saved_core.py, which also gives a new key.\n'
                  'Until then, this stops the shards from using the saved core: gh cache delete ' + a.key)
        return 1 if different else 0
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))

"""main's core for the module shards (#3627): only for exactly the same core, and never in the way."""
import contextlib
import io
import os
import re
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest import mock

import saved_core as sc

ROOT = Path(__file__).resolve().parents[2]
JAVA = 'Java version: 21.0.9, vendor: Eclipse Adoptium, runtime: /opt/java'
V = '4.53.0-SNAPSHOT'


class SavedCoreTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.addCleanup(os.chdir, os.getcwd())
        self.root = Path(tmp.name) / 'repo'
        for name in ('src/main/A.java', 'src/test/ATest.java', 'lib/repository/x.jar', '.github/actions/core/action.yml', 'tools/ci/saved_core.py', 'docs/a.md',
                     'modules/m/pom.xml'):
            self.write(name, name)
        self.write('pom.xml', '<project><version>%s</version></project>' % V)
        os.chdir(self.root)
        self.git('init', '-q')
        self.commit()
        self.saved, self.m2 = Path(tmp.name) / 'saved', Path(tmp.name) / 'm2'
        self.build('20261224-0100-unknown')
        for patch in (mock.patch.dict(os.environ, {'RUNNER_OS': 'Linux', 'RUNNER_ARCH': 'X64', 'ImageOS': 'ubuntu24', 'GITHUB_OUTPUT': ''}),
                      mock.patch.object(sc.subprocess, 'run', self.run_or_mvn)):
            patch.start()
            self.addCleanup(patch.stop)
        self.maven = 'Apache Maven 3.9.11\n%s\nOS name: "linux", version: "6.11"' % JAVA

    def write(self, name, text):
        (self.root / name).parent.mkdir(parents=True, exist_ok=True)
        (self.root / name).write_text(text)

    def git(self, *args):
        REAL(['git', '-c', 'user.name=t', '-c', 'user.email=t@example.org', *args], check=True, capture_output=True)

    def commit(self):
        self.git('add', '-A')
        self.git('commit', '-qm', 'x')

    def run_or_mvn(self, command, **kw):
        return subprocess.CompletedProcess(command, 0, self.maven, '') if command[0] == 'mvn' else REAL(command, **kw)

    def build(self, build_id, extra=None):
        folder = self.m2 / 'org/unbbayes/unbbayes' / V
        folder.mkdir(parents=True, exist_ok=True)
        for kind in ('', '-tests'):
            with zipfile.ZipFile(folder / ('unbbayes-%s%s.jar' % (V, kind)), 'w') as z:
                z.writestr('A.class', extra or 'code')
                z.writestr('application.properties', 'version=1\r\nbuildId=%s\r\nother=2' % build_id)
        (folder / ('unbbayes-%s.pom' % V)).write_text('pom')
        return folder

    def quiet(self, f, *args):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            result = f(*args)
        return result, out.getvalue()

    def test_the_key_changes_with_everything_the_build_reads(self):
        keys = [sc.key()]
        for name in ('src/main/A.java', 'src/test/ATest.java', '.gitattributes', 'pom.xml', 'lib/repository/x.jar', '.mvn/jvm.config',
                     '.github/actions/maven-setup/action.yml', 'tools/ci/mvn', 'tools/ci/settings.xml', 'tools/ci/repo-filters/a.txt',
                     'tools/ci/drop-own-jars.sh', '.github/actions/core/action.yml', 'tools/ci/saved_core.py'):
            self.write(name, 'another line')
            self.commit()
            keys.append(sc.key())
        self.maven = self.maven.replace('21.0.9', '21.0.10')
        keys.append(sc.key())
        self.maven = self.maven.replace('3.9.11', '3.9.12')
        keys.append(sc.key())
        for name in ('RUNNER_OS', 'RUNNER_ARCH', 'ImageOS'):
            os.environ[name] = 'another'
            keys.append(sc.key())
        self.assertEqual(len(keys), len(set(keys)))

    def test_the_key_stays_the_same_for_what_the_build_does_not_read(self):
        before = sc.key()
        self.write('docs/a.md', 'new')
        self.write('modules/m/pom.xml', 'new')
        self.commit()
        self.write('src/main/A.java', 'not in the commit')
        self.maven = self.maven.replace('6.11', '6.12')   # the kernel
        self.assertEqual(before, sc.key())

    def test_a_whole_core_with_the_same_key_is_installed(self):
        sc.stage(self.saved, self.m2, 'k')
        other = self.m2.parent / 'other'
        used, said = self.quiet(sc.use, self.saved, other, 'k')
        self.assertTrue(used)
        self.assertIn('key k', said)
        names = lambda m2: {p.name: p.read_bytes() for p in (m2 / 'org/unbbayes/unbbayes' / V).iterdir()}
        self.assertEqual(names(self.m2), names(other))

    def test_anything_wrong_with_it_means_from_source_and_no_error(self):
        jar = 'files/unbbayes-%s.jar' % V
        broken = {
            'nothing there': lambda: sc.shutil.rmtree(self.saved),
            'a file cut short': lambda: (self.saved / jar).write_bytes((self.saved / jar).read_bytes()[:50]),
            'a file missing': lambda: (self.saved / jar).unlink(),
            'no list': lambda: (self.saved / sc.LIST).unlink(),
            'an empty list': lambda: (self.saved / sc.LIST).write_text(''),
            'another list': lambda: (self.saved / sc.LIST).write_text('[]'),
        }
        for name, break_it in broken.items():
            with self.subTest(name):
                sc.stage(self.saved, self.m2, 'k')
                break_it()
                other = self.m2.parent / 'other'
                used, said = self.quiet(sc.use, self.saved, other, 'k')
                self.assertFalse(used or other.exists())
                self.assertIn('built from source', said)
        sc.stage(self.saved, self.m2, 'k')
        self.assertFalse(self.quiet(sc.use, self.saved, self.m2, 'another key')[0])

    def test_the_comparison_ignores_the_build_number_and_nothing_else(self):
        sc.stage(self.saved, self.m2, 'k')
        self.build('20261225-0200-unknown')
        self.assertEqual([], sc.compare(self.saved, self.m2, 'k'))
        self.build('20261225-0200-unknown', extra='other code')
        self.assertEqual(['A.class in unbbayes-%s.jar' % V, 'A.class in unbbayes-%s-tests.jar' % V], sc.compare(self.saved, self.m2, 'k'))
        self.build('20261225-0200-unknown\r\nother=3')
        self.assertEqual(2, len(sc.compare(self.saved, self.m2, 'k')))
        self.assertEqual(1, self.quiet(sc.main, ['', 'compare', str(self.saved), '--key', 'k', '--m2', str(self.m2)])[0])


class WorkflowTest(unittest.TestCase):
    build = (ROOT / '.github/workflows/build.yml').read_text(encoding='utf-8')
    action = (ROOT / '.github/actions/core/action.yml').read_text(encoding='utf-8')

    def job(self, name):
        return re.split(r'\n  [\w-]+:\n', self.build.split('\n  %s:\n' % name)[1])[0]

    def test_everything_in_the_key_is_there(self):
        """A file that moves would drop out of the key without a word. .mvn/ holds what every Maven run is told (#2995)."""
        self.assertEqual([], [x for x in sc.INPUTS if not (ROOT / x).exists()])
        self.assertEqual([], [x for x in re.findall(r'tools/ci/[\w.-]+', (ROOT / '.github/actions/maven-setup/action.yml').read_text(encoding='utf-8'))
                              if (ROOT / x).exists() and x not in sc.INPUTS])

    def test_the_log_says_which_core_also_without_a_key(self):
        self.assertIn('[ -n "$SAID" ] || echo "Core: built from source, ', self.action)

    def test_there_is_no_fallback_to_a_similar_key(self):
        for text in (self.action, self.job('save-core')):
            self.assertNotRegex(text, r'(?m)^\s*restore-keys:')
            self.assertEqual(set(re.findall(r'(?m)^ +key: (.*)$', text)), {'${{ steps.key.outputs.key }}'})

    def test_only_main_saves(self):
        self.assertNotRegex(self.action, r'actions/cache(@|/save)')
        writes = [x for x in re.findall(r'(?m)^  ([\w-]+):$', self.build.split('\njobs:\n')[1]) if 'unbbayes-core' in self.job(x)]
        self.assertEqual(['save-core'], writes)
        self.assertIn("    if: github.ref == 'refs/heads/main' && (github.event_name == 'push' || github.event_name == 'schedule')\n", self.job('save-core'))

    def test_only_a_pull_request_into_main_and_its_queue_entry_use_a_saved_core(self):
        """The nightly run, release branches and tags build from source, and so does every other job."""
        self.assertEqual(1, self.build.count('          reuse: '))
        self.assertIn("          reuse: ${{ (github.event_name == 'pull_request' && github.base_ref == 'main') || (github.event_name == 'merge_group' "
                      "&& github.event.merge_group.base_ref == 'refs/heads/main') }}\n", self.job('modules-shard'))
        self.assertIn("    default: 'false'\n", self.action)

    def test_the_nightly_run_compares_and_reports_a_difference(self):
        job = self.job('save-core')
        self.assertIn("lookup-only: ${{ github.event_name == 'push' }}", job)
        self.assertIn("if: github.event_name == 'schedule' || steps.saved.outputs.cache-hit != 'true'\n        uses: ./.github/actions/core\n", job)
        compare = job.split('- name: Compare the saved core')[1].split('- name:')[0]
        self.assertIn('shell: bash', compare)   # pipefail: tee must not hide it
        # after the checkout, whose first try has one on purpose (#4098)
        self.assertNotIn("continue-on-error", job[job.index("Second try of the checkout"):])
        self.assertRegex(self.job('nightly-report'), r'needs: \[.*\bsave-core\b')


REAL = subprocess.run

if __name__ == '__main__':
    unittest.main()

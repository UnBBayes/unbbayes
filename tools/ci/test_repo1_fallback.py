"""Static checks of the repo1 fallback for org.unbbayes (#1707). Run: python3 tools/ci/test_repo1_fallback.py
The network proof (which repository served what) is tools/ci/test-repo1-fallback.sh."""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

CI = Path(__file__).resolve().parent
NS = {'m': 'http://maven.apache.org/SETTINGS/1.2.0'}


class Repo1FallbackTest(unittest.TestCase):
    def setUp(self):
        self.settings = ET.parse(CI / 'settings.xml').getroot()

    def test_fallback_repository_is_releases_only_with_checksums_failing(self):
        repo = [r for r in self.settings.iterfind('.//m:repository', NS)
                if r.findtext('m:id', namespaces=NS) == 'central-unbbayes'][0]
        self.assertEqual('https://repo1.maven.org/maven2', repo.findtext('m:url', namespaces=NS))
        self.assertEqual('fail', repo.findtext('m:releases/m:checksumPolicy', namespaces=NS))
        self.assertEqual('false', repo.findtext('m:snapshots/m:enabled', namespaces=NS))

    def test_fallback_id_is_not_captured_by_the_mirror(self):
        mirror = self.settings.find('.//m:mirror', NS)
        self.assertEqual('central', mirror.findtext('m:mirrorOf', namespaces=NS))
        self.assertNotEqual('central', 'central-unbbayes')

    def test_fallback_profile_is_active(self):
        active = [a.text for a in self.settings.iterfind('.//m:activeProfile', NS)]
        self.assertIn('ci-unbbayes-fallback', active)

    def test_filter_allows_only_org_unbbayes(self):
        lines = (CI / 'repo-filters' / 'groupId-central-unbbayes.txt').read_text().split()
        self.assertEqual(['org.unbbayes'], lines)

    def test_the_action_switches_the_filter_on(self):
        action = (CI.parent.parent / '.github/actions/maven-setup/action.yml').read_text()
        self.assertIn('-Daether.remoteRepositoryFilter.groupId=true', action)
        self.assertRegex(action, r'-Daether\.remoteRepositoryFilter\.groupId\.basedir=\$ws/tools/ci/repo-filters')


if __name__ == '__main__':
    unittest.main()

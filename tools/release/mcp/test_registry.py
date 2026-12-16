#!/usr/bin/env python3
"""Tests of registry.py (issue #1313). Run: python3 tools/release/mcp/test_registry.py   (standard library only;
the schema tests run when the jsonschema package is installed, and CI installs it and requires them)."""
import copy
import json
import os
import re
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import registry  # noqa: E402


def good():
    with open(registry.TEMPLATE) as f:
        return json.load(f)


class RegistryTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.mcpb = os.path.join(self.dir.name, "unbbayes-mcp-1.2.1.mcpb")
        with open(self.mcpb, "wb") as f:
            f.write(b"PK pretend this is the extension")

    def tearDown(self):
        self.dir.cleanup()

    def test_the_checked_in_entry_is_good(self):
        self.assertEqual([], registry.problems(good()))

    def test_it_is_valid_against_the_registry_schema(self):
        try:
            import jsonschema  # noqa: F401
        except ImportError:
            self.skipTest("jsonschema is not installed")
        self.assertEqual([], registry.problems(good(), schema=registry.SCHEMA, require_schema=True))

    def test_a_missing_schema_package_is_an_error_only_when_required(self):
        # no jsonschema needed to run the rest; --require-schema is what makes its absence an error
        doc = good()
        self.assertEqual([], registry.problems(doc, schema=None))

    def test_the_schema_rejects_what_the_registry_would(self):
        try:
            import jsonschema  # noqa: F401
        except ImportError:
            self.skipTest("jsonschema is not installed")
        doc = good()
        doc["packages"][0]["fileSha256"] = "ABC"
        bad = registry.problems(doc, schema=registry.SCHEMA, require_schema=True)
        self.assertTrue(any(p.startswith("schema:") for p in bad), bad)

    def test_generate_sets_version_url_and_hash_from_the_file(self):
        doc = registry.generate(registry.TEMPLATE, "1.2.1", self.mcpb)
        self.assertEqual("1.2.1", doc["version"])
        pkg = doc["packages"][0]
        self.assertEqual(registry.RELEASES + "mcp-v1.2.1/unbbayes-mcp-1.2.1.mcpb", pkg["identifier"])
        self.assertEqual(registry.sha256(self.mcpb), pkg["fileSha256"])
        self.assertEqual([], registry.problems(doc, mcpb=self.mcpb))

    def test_generate_can_name_the_uploaded_asset(self):
        doc = registry.generate(registry.TEMPLATE, "1.2.1", self.mcpb, asset="unbbayes-mcp-extension.mcpb")
        self.assertTrue(doc["packages"][0]["identifier"].endswith("/mcp-v1.2.1/unbbayes-mcp-extension.mcpb"))

    def test_a_stale_hash_is_caught(self):
        doc = good()  # the 1.2.0 hash
        doc["version"] = "1.2.1"
        doc["packages"][0]["identifier"] = registry.RELEASES + "mcp-v1.2.1/unbbayes-mcp-1.2.1.mcpb"
        bad = registry.problems(doc, mcpb=self.mcpb)
        self.assertTrue(any("is not the SHA-256 of" in p for p in bad), bad)

    def test_a_version_that_does_not_match_the_url_is_caught(self):
        doc = good()
        doc["version"] = "1.2.1"
        bad = registry.problems(doc)
        self.assertTrue(any("identifier" in p for p in bad), bad)

    def test_other_problems_are_caught(self):
        cases = {
            "long description": lambda d: d.__setitem__("description", "x" * 101),
            "bad name": lambda d: d.__setitem__("name", "unbbayes"),
            "no package": lambda d: d.__setitem__("packages", []),
            "wrong type": lambda d: d["packages"][0].__setitem__("registryType", "npm"),
            "not stdio": lambda d: d["packages"][0]["transport"].__setitem__("type", "sse"),
            "short hash": lambda d: d["packages"][0].__setitem__("fileSha256", "abc"),
            "other host": lambda d: d["packages"][0].__setitem__("identifier", "https://example.com/mcp.mcpb"),
            "two-part version": lambda d: d.__setitem__("version", "1.2"),
        }
        for label, mutate in cases.items():
            doc = copy.deepcopy(good())
            mutate(doc)
            self.assertTrue(registry.problems(doc), label)

    def _registry(self, doc, mcpb_url=None):
        """A made-up registry answer in a file: the listing of `doc`, whose package points at a local file."""
        entry = copy.deepcopy(doc)
        if mcpb_url:
            entry["packages"][0]["identifier"] = mcpb_url
        path = os.path.join(self.dir.name, "answer.json")
        with open(path, "w") as f:
            json.dump({"servers": [{"server": entry, "_meta": {}}]}, f)
        return "file://" + path

    def _listed(self, **change):
        doc = registry.generate(registry.TEMPLATE, "1.2.1", self.mcpb)
        doc["packages"][0].update(change)
        return doc

    def test_smoke_passes_when_the_listing_downloads_to_the_listed_hash(self):
        doc = self._listed()
        reg = self._registry(doc, "file://" + self.mcpb)
        # the entry's own check wants the GitHub release URL, so the made-up listing is rewritten after the check
        orig = registry.problems
        registry.problems = lambda d, *a, **k: []
        try:
            self.assertEqual([], registry.smoke(doc["name"], "1.2.1", reg))
        finally:
            registry.problems = orig

    def test_smoke_catches_a_missing_listing_and_a_wrong_hash(self):
        doc = self._listed()
        reg = self._registry(doc, "file://" + self.mcpb)
        self.assertIn("no " + doc["name"] + " 9.9.9", registry.smoke(doc["name"], "9.9.9", reg)[0])
        orig = registry.problems
        registry.problems = lambda d, *a, **k: []
        try:
            reg = self._registry(self._listed(fileSha256="0" * 64), "file://" + self.mcpb)
            bad = registry.smoke(doc["name"], "1.2.1", reg)
            self.assertTrue(bad and "is not the listed" in bad[0], bad)
        finally:
            registry.problems = orig

    def test_smoke_says_when_the_registry_cannot_be_read(self):
        bad = registry.smoke("x/y", "1.0.0", "file://" + os.path.join(self.dir.name, "nothing"))
        self.assertTrue(bad and "cannot read the registry" in bad[0], bad)

    def test_the_publish_workflow_is_manual_guarded_and_reads_only_the_dns_key(self):
        with open(os.path.join(registry.ROOT, ".github", "workflows", "mcp-registry.yml")) as f:
            yml = f.read()
        on = yml[yml.index("\non:"):yml.index("\npermissions:")]
        self.assertIn("workflow_dispatch:", on)
        for forbidden in ("push:", "tags:", "release:", "pull_request"):
            self.assertNotIn(forbidden, on)
        self.assertIn("environment: mcp-registry", yml)
        self.assertEqual({"MCP_PRIVATE_KEY"}, set(re.findall(r"secrets\.([A-Z_]+)", yml)))
        self.assertNotIn("secrets: inherit", yml)
        self.assertIn("check-tag.sh mcp", yml)
        self.assertIn("sha256sum -c", yml)  # the CLI is pinned and checked
        self.assertIn("login dns --domain", yml)
        self.assertNotIn("--private-key", yml)  # the key is an environment variable, not an argument
        self.assertEqual(1, yml.count("mcp-publisher\" publish"))  # one publish, no loop
        self.assertLess(yml.index("registry.py check"), yml.index("login dns"))

    def test_the_command_line(self):
        out = os.path.join(self.dir.name, "server.json")
        run = lambda *a: subprocess.run([sys.executable, os.path.join(HERE, "registry.py")] + list(a),
                                        capture_output=True, text=True)
        r = run("generate", "--version", "1.2.1", "--mcpb", self.mcpb, "--out", out)
        self.assertEqual(0, r.returncode, r.stderr)
        r = run("check", out, "--mcpb", self.mcpb)
        self.assertEqual(0, r.returncode, r.stderr)
        with open(self.mcpb, "ab") as f:  # the file changed after the entry was made
            f.write(b"!")
        r = run("check", out, "--mcpb", self.mcpb)
        self.assertEqual(1, r.returncode)
        self.assertIn("is not the SHA-256", r.stderr)


if __name__ == "__main__":
    unittest.main()

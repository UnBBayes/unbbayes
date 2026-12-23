# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Tests for tools/gallery/import_bnlearn.py (issue #1317).

Run from the repository root:

    python3 -I -m unittest discover -s tools/gallery/tests

The unit tests use neither the network nor Java. The end-to-end tests, in ``ImportEndToEnd``,
download Asia, ALARM and CHILD from bnlearn and convert them with the real MCP server. They run
only when ``UNBBAYES_GALLERY_E2E=1`` is set and a server jar is found (``$UNBBAYES_MCP_JAR`` or
``mcp/target/unbbayes-mcp.jar``). They check the three things the issue asks for:

* provenance: every table carries ``source: literature`` and the model's DOI or citation, and
  still does after the files are reopened;
* round trip: import, then export ``.net``, then import again keeps the same nodes, states,
  parents and tables. The tables are also compared with the bnlearn file opened directly, so the
  import changed no number;
* beliefs: UnBBayes's marginals, with and without evidence, match the reference marginals
  computed with pgmpy (the version and the BIF file's SHA-256 are in each fixture) within 1e-5.
  bnlearn publishes no marginals; make_reference_marginals.py explains the choice, and
  test_hand_calculation.py checks the Asia and Cancer fixtures by hand. Cancer is checked here
  too, opened straight from its pinned bnlearn download: it is a textbook example and is never
  imported or shipped. The tolerance is 1e-5 because UnBBayes keeps probabilities as 32-bit
  floats.
"""

import gzip
import hashlib
import io
import json
import os
import re
import sys
import tempfile
import unittest
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
import catalogue  # noqa: E402
import import_bnlearn as tool  # noqa: E402

FIXTURES = os.path.join(HERE, "fixtures")
#: bnlearn's cancer.net.gz (Korb & Nicholson's example), pinned on 2026-12-13. Used only to check
#: UnBBayes's beliefs against the hand-checked fixture; never imported.
CANCER_NET_SHA256 = "10c6f8831318e11ac132d81c63f14e94a16e593fd7c96cc147f472dae9bc4846"
TABLE_TOLERANCE = 1e-9
BELIEF_TOLERANCE = 1e-5


class FakeResponse(io.BytesIO):
    """A urlopen stand-in that serves fixed bytes."""

    def __enter__(self):
        return self

    def __exit__(self, *exc):
        self.close()


class DownloadChecks(unittest.TestCase):
    def test_only_https_bnlearn_urls_are_fetched(self):
        for bad in (
            "http://www.bnlearn.com/bnrepository/asia/asia.net.gz",
            "https://example.org/asia.net.gz",
            "https://www.bnlearn.com.evil.example/asia.net.gz",
            "file:///etc/passwd",
        ):
            with self.subTest(url=bad), self.assertRaises(tool.ImportError_):
                tool.fetch(bad, opener=lambda *a, **k: FakeResponse(b"x"))

    def test_oversized_download_is_refused(self):
        big = b"0" * (tool.MAX_DOWNLOAD_BYTES + 1)
        with self.assertRaises(tool.ImportError_):
            tool.fetch(catalogue.url("asia"), opener=lambda *a, **k: FakeResponse(big))

    def test_hash_mismatch_is_refused_and_names_both_hashes(self):
        with self.assertRaises(tool.ImportError_) as ctx:
            tool.verify(b"changed", catalogue.MODELS["asia"]["sha256"], "asia")
        self.assertIn(catalogue.MODELS["asia"]["sha256"], str(ctx.exception))
        self.assertIn(hashlib.sha256(b"changed").hexdigest(), str(ctx.exception))

    def test_gzip_bomb_is_stopped_at_the_cap(self):
        bomb = gzip.compress(b"\0" * (tool.MAX_UNPACKED_BYTES + 1))
        with self.assertRaises(tool.ImportError_):
            tool.gunzip(bomb, "bomb")

    def test_gunzip_returns_the_content(self):
        self.assertEqual(tool.gunzip(gzip.compress(b"net {}"), "x"), b"net {}")

    def test_unknown_model_is_refused_before_any_download(self):
        def fail(url):
            raise AssertionError("downloaded " + url)

        with self.assertRaises(tool.ImportError_):
            tool.import_model(None, "no-such-model", tempfile.gettempdir(), fetcher=fail)

    def test_wrong_bytes_never_reach_the_server(self):
        """A changed download stops before anything is written or sent to the MCP server."""
        with tempfile.TemporaryDirectory() as out:
            with self.assertRaises(tool.ImportError_):
                tool.import_model(None, "asia", out, fetcher=lambda url: gzip.compress(b"net {}"))
            self.assertEqual(os.listdir(out), [])


class RedirectChecks(unittest.TestCase):
    """A redirect may only lead to https on the bnlearn host (review of #1690)."""

    def test_redirect_to_another_host_is_refused(self):
        handler = tool.CheckedRedirects()
        req = urllib.request.Request(catalogue.url("asia"))
        for bad in ("https://example.org/asia.net.gz", "http://www.bnlearn.com/asia.net.gz"):
            with self.subTest(url=bad), self.assertRaises(tool.ImportError_):
                handler.redirect_request(req, None, 302, "Found", {}, bad)

    def test_redirect_within_bnlearn_is_followed(self):
        handler = tool.CheckedRedirects()
        req = urllib.request.Request(catalogue.url("asia"))
        target = "https://www.bnlearn.com/bnrepository/asia/asia-v2.net.gz"
        self.assertEqual(handler.redirect_request(req, None, 302, "Found", {}, target).full_url, target)

    def test_final_url_from_any_opener_is_checked(self):
        class Moved(FakeResponse):
            def geturl(self):
                return "https://example.org/asia.net.gz"

        with self.assertRaises(tool.ImportError_):
            tool.fetch(catalogue.url("asia"), opener=lambda *a, **k: Moved(b"x"))


class FakeProcess:
    """Stands in for the MCP server process: records what is sent, replays fixed stdout lines."""

    def __init__(self, lines):
        self.stdin = io.StringIO()
        self.stdout = io.StringIO("".join(line + "\n" for line in lines))


def fake_mcp(lines):
    mcp = tool.Mcp.__new__(tool.Mcp)  # skips __init__, which would start java
    mcp.proc = FakeProcess(lines)
    mcp.next_id = 1
    return mcp


class JsonRpcChecks(unittest.TestCase):
    """The client's handling of what the server writes to stdout (review of #1690)."""

    OK = json.dumps({"jsonrpc": "2.0", "id": 1, "result": {"structuredContent": {"ok": True, "data": {"n": 3}}}})

    def test_error_response_becomes_import_error(self):
        line = json.dumps({"jsonrpc": "2.0", "id": 1, "error": {"code": -32602, "message": "bad params"}})
        with self.assertRaises(tool.ImportError_) as ctx:
            fake_mcp([line]).call("get_cpt", {"node": "x"})
        self.assertIn("-32602", str(ctx.exception))
        self.assertIn("bad params", str(ctx.exception))

    def test_lines_for_other_ids_notifications_and_noise_are_skipped(self):
        lines = [
            "not json at all",
            json.dumps({"jsonrpc": "2.0", "method": "notifications/message", "params": {}}),
            json.dumps({"jsonrpc": "2.0", "id": 99, "result": {}}),
            self.OK,
        ]
        self.assertEqual(fake_mcp(lines).call("query", {}), {"n": 3})

    def test_response_without_structured_content_is_refused(self):
        line = json.dumps({"jsonrpc": "2.0", "id": 1, "result": {"content": []}})
        with self.assertRaises(tool.ImportError_):
            fake_mcp([line]).call("query", {})

    def test_server_that_stops_is_reported(self):
        with self.assertRaises(tool.ImportError_):
            fake_mcp([]).call("query", {})


class CatalogueChecks(unittest.TestCase):
    def test_entries_are_complete_and_pinned(self):
        for model_id, m in catalogue.MODELS.items():
            with self.subTest(model=model_id):
                self.assertRegex(m["sha256"], r"^[0-9a-f]{64}$")
                self.assertTrue(m["title"] and m["citation"])
                self.assertGreater(m["nodes"], 0)
                tool.check_url(catalogue.url(model_id))

    def test_reference_prefers_the_doi_and_names_the_file(self):
        self.assertTrue(catalogue.reference("asia").startswith("doi:10.1111/"))
        self.assertIn(catalogue.url("asia"), catalogue.reference("asia"))
        self.assertTrue(catalogue.reference("child").startswith("D. J. Spiegelhalter"))

    def test_only_the_permitted_networks_are_shipped(self):
        """#1894: bnlearn's author permitted redistribution; five networks are bundled, the rest stay linked."""
        self.assertFalse(catalogue.BNLEARN_SHIP)
        self.assertEqual(set(catalogue.SHIPPED), {"sachs", "child", "insurance", "hailfinder", "win95pts"})
        for model_id in catalogue.MODELS:
            with self.subTest(model=model_id):
                lic = catalogue.licence(model_id)
                if catalogue.ship(model_id):
                    self.assertEqual(lic["evidence"], "permission from M. Scutari by email, 14 Dec 2026")
                    self.assertEqual(lic["files"], "redistribution permitted")
                else:
                    self.assertEqual(lic["files"], "not stated")

    def test_attribution_names_bnlearn_huji_and_the_paper(self):
        for model_id in ("insurance", "hailfinder", "win95pts"):
            with self.subTest(model=model_id):
                a = catalogue.attribution(model_id)
                self.assertEqual(a["repository"], catalogue.BNLEARN_BASE)
                self.assertTrue(a["parameters"].startswith(catalogue.HUJI_BASE))
                self.assertIn("huji_check", a)
                self.assertEqual(a["paper"], catalogue.MODELS[model_id]["citation"])
        # Child isn't in HUJI; Sachs was re-learned from its paper's data.
        self.assertNotIn("parameters", catalogue.attribution("child"))
        self.assertNotIn("parameters", catalogue.attribution("sachs"))
        self.assertIn("Sachs et al. (2005)", catalogue.attribution("sachs")["parameters_from"])

    def test_win95pts_carries_its_provenance_note(self):
        """#1976: HUJI's original states no licence, so bnlearn's copy ships, and says how it differs."""
        note = catalogue.attribution("win95pts")["note"]
        for fact in ("269 of 574", "238 uniform", "states no licence", "M. Scutari's permission to bundle bnlearn's files"):
            self.assertIn(fact, note)
        self.assertTrue(catalogue.reference("win95pts").endswith(". Note: " + note))
        for model_id in set(catalogue.MODELS) - {"win95pts"}:
            self.assertNotIn("Note:", catalogue.reference(model_id))


class ManifestChecks(unittest.TestCase):
    def test_yaml_quotes_strings_and_keeps_order(self):
        text = tool.to_yaml({"b": "x: y", "a": None, "n": 3, "t": True, "l": ["p", "q"], "d": {"k": "v"}})
        self.assertEqual(
            text.split("\n"),
            ['b: "x: y"', "a: null", "n: 3", "t: true", "l:", '  - "p"', '  - "q"', "d:", '  k: "v"'],
        )

    def test_list_of_maps(self):
        self.assertEqual(tool.to_yaml([{"id": "a", "n": 1}]).split("\n"), ['- id: "a"', "  n: 1"])

    def test_yaml_parses_back_as_the_same_data(self):
        """Every scalar is JSON-quoted, so a JSON-only reader of the values agrees with YAML's."""
        text = tool.to_yaml({"s": 'quote " and \\ and : #'})
        self.assertEqual(json.loads(text.split(": ", 1)[1]), 'quote " and \\ and : #')

    def test_manifest_is_sorted_and_stable(self):
        with tempfile.TemporaryDirectory() as out:
            for name in ("b.net", "a.net"):
                with open(os.path.join(out, name), "w") as f:
                    f.write("net {}")
            entries = [
                {"id": "b", "file": "b.net"},
                {"id": "a", "file": "a.net"},
            ]
            path = tool.write_manifest(out, entries)
            with open(path) as f:
                first = f.read()
            tool.write_manifest(out, list(reversed(entries)))
            with open(path) as f:
                self.assertEqual(f.read(), first)
            self.assertLess(first.index('id: "a"'), first.index('id: "b"'))


BUNDLED = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(HERE))), "examples", "gallery", "bnlearn")


def positions(net_file):
    """The ``position = (x y);`` of every node of a .net file, in file order."""
    with open(net_file, encoding="utf-8") as f:
        return re.findall(r"position\s*=\s*\(\s*(-?[\d.]+)\s+(-?[\d.]+)\s*\)", f.read())


class BundledFiles(unittest.TestCase):
    """The committed copies in examples/gallery/bnlearn/ (#1894): no Java, no network."""

    def test_every_shipped_network_is_bundled_with_its_provenance(self):
        for model_id in catalogue.SHIPPED:
            with self.subTest(model=model_id):
                self.assertTrue(os.path.isfile(os.path.join(BUNDLED, model_id + ".net")))
                self.assertTrue(os.path.isfile(os.path.join(BUNDLED, model_id + ".net.provenance.json")))
        self.assertEqual(
            sorted(f[:-4] for f in os.listdir(BUNDLED) if f.endswith(".net")), sorted(catalogue.SHIPPED)
        )

    def test_manifest_matches_the_catalogue_and_the_files(self):
        """Regenerating gallery.yaml from the catalogue and the bundled files gives the committed file."""
        path = os.path.join(BUNDLED, "gallery.yaml")
        with open(path, encoding="utf-8") as f:
            committed = f.read()
        retrieved = json.loads(committed.split("retrieved: ", 1)[1].split("\n", 1)[0])
        entries = [
            tool.manifest_entry(m, catalogue.MODELS[m]["sha256"], os.path.join(BUNDLED, m + ".net"), retrieved)
            for m in catalogue.SHIPPED
        ]
        with tempfile.TemporaryDirectory() as out:
            with open(tool.write_manifest(out, entries), encoding="utf-8") as f:
                self.assertEqual(f.read(), committed)
        self.assertEqual(committed.count("ship: true"), len(catalogue.SHIPPED))
        self.assertEqual(committed.count("permission from M. Scutari by email, 14 Dec 2026"), len(catalogue.SHIPPED))

    def test_every_node_has_its_own_position(self):
        """bnlearn's files have no layout; the import lays them out, so no two nodes share a corner (#2467).

        Overlaps of whole boxes and compiled cards are checked by the Java test
        unbbayes.io.BundledGalleryLayoutTest.
        """
        for model_id in catalogue.SHIPPED:
            found = positions(os.path.join(BUNDLED, model_id + ".net"))
            with self.subTest(model=model_id):
                self.assertEqual(len(found), catalogue.MODELS[model_id]["nodes"])
                self.assertEqual(len(set(found)), len(found), "nodes sharing a position")

    def test_every_table_names_its_literature_source(self):
        for model_id in catalogue.SHIPPED:
            with open(os.path.join(BUNDLED, model_id + ".net.provenance.json"), encoding="utf-8") as f:
                text = f.read()
            with self.subTest(model=model_id):
                self.assertIn('"literature"', text)
                self.assertIn(json.dumps(catalogue.reference(model_id))[1:-1], text)


def find_jar():
    jar = os.environ.get("UNBBAYES_MCP_JAR", tool.DEFAULT_JAR)
    return jar if os.path.isfile(jar) else None


@unittest.skipUnless(
    os.environ.get("UNBBAYES_GALLERY_E2E") == "1" and find_jar(),
    "set UNBBAYES_GALLERY_E2E=1 and build the MCP server jar (or set UNBBAYES_MCP_JAR)",
)
class ImportEndToEnd(unittest.TestCase):
    MODELS = ("asia", "alarm", "child")

    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(prefix="gallery-e2e-")
        cls.out = cls.tmp.name
        cls.mcp = tool.Mcp(find_jar(), cls.out)
        cls.entries = {m: tool.import_model(cls.mcp, m, cls.out, retrieved="2026-12-13") for m in cls.MODELS}

    @classmethod
    def tearDownClass(cls):
        cls.mcp.close()
        cls.tmp.cleanup()

    def snapshot(self, path):
        """Opens ``path`` and returns {node: (states, parents, rows, provenance)}."""
        self.mcp.call("open_network", {"path": path})
        out = {}
        for node in tool.chance_nodes(self.mcp):
            t = self.mcp.call("get_cpt", {"node": node})
            rows = sorted(
                (tuple(sorted(r["given"].items())), tuple(r["probabilities"])) for r in t["rows"]
            )
            out[node] = (tuple(t["states"]), tuple(sorted(t["parents"])), rows, t.get("provenance"))
        return out

    def assertSameTables(self, a, b):
        self.assertEqual(sorted(a), sorted(b))
        for node in a:
            states_a, parents_a, rows_a, _ = a[node]
            states_b, parents_b, rows_b, _ = b[node]
            self.assertEqual((states_a, parents_a), (states_b, parents_b), node)
            self.assertEqual([g for g, _ in rows_a], [g for g, _ in rows_b], node)
            for (given, pa), (_, pb) in zip(rows_a, rows_b):
                for x, y in zip(pa, pb):
                    self.assertAlmostEqual(x, y, delta=TABLE_TOLERANCE, msg="%s %s" % (node, given))

    def test_import_stores_a_layout(self):
        """Every imported node gets its own position, not bnlearn's none, i.e. (0, 0) (#2467)."""
        for model_id in self.MODELS:
            found = positions(os.path.join(self.out, model_id + ".net"))
            with self.subTest(model=model_id):
                self.assertEqual(len(found), catalogue.MODELS[model_id]["nodes"])
                self.assertEqual(len(set(found)), len(found), "nodes sharing a position")

    def test_every_table_has_literature_provenance(self):
        for model_id in self.MODELS:
            snap = self.snapshot(model_id + ".net")
            self.assertEqual(len(snap), catalogue.MODELS[model_id]["nodes"])
            for node, (_, _, _, provenance) in snap.items():
                with self.subTest(model=model_id, node=node):
                    self.assertEqual(provenance["source"], "literature")
                    self.assertEqual(provenance["reference"], catalogue.reference(model_id))

    def test_round_trip_keeps_structure_tables_and_provenance(self):
        for model_id in self.MODELS:
            with self.subTest(model=model_id):
                first = self.snapshot(model_id + ".net")
                self.mcp.call("save_network", {"path": model_id + ".rt.net"})
                second = self.snapshot(model_id + ".rt.net")
                self.assertSameTables(first, second)
                self.assertEqual({n: v[3] for n, v in first.items()}, {n: v[3] for n, v in second.items()})

    def test_import_changes_no_number(self):
        for model_id in self.MODELS:
            with self.subTest(model=model_id):
                raw = tool.gunzip(tool.fetch(catalogue.url(model_id)), model_id)
                with open(os.path.join(self.out, model_id + ".orig.net"), "wb") as f:
                    f.write(raw)
                self.assertSameTables(self.snapshot(model_id + ".orig.net"), self.snapshot(model_id + ".net"))

    def assertBeliefsMatch(self, model_id, path):
        """Opens ``path`` and compares every fixture query of ``model_id`` with UnBBayes's answer."""
        with open(os.path.join(FIXTURES, model_id + ".marginals.json")) as f:
            fixture = json.load(f)
        self.mcp.call("open_network", {"path": path})
        for q in fixture["queries"]:
            got = self.mcp.call("query", {"evidence": q["evidence"]})
            posteriors = {p["node"]: dict(zip(p["states"], p["probabilities"])) for p in got["posteriors"]}
            for node, expected in q["marginals"].items():
                for state, p in expected.items():
                    with self.subTest(model=model_id, evidence=q["evidence"], node=node, state=state):
                        self.assertAlmostEqual(posteriors[node][state], p, delta=BELIEF_TOLERANCE)

    def test_beliefs_match_the_reference(self):
        for model_id in self.MODELS:
            self.assertBeliefsMatch(model_id, model_id + ".net")

    def test_cancer_beliefs_match_the_hand_checked_reference(self):
        url = catalogue.BNLEARN_BASE + "cancer/cancer.net.gz"
        data = tool.fetch(url)
        tool.verify(data, CANCER_NET_SHA256, url)
        with open(os.path.join(self.out, "cancer.net"), "wb") as f:
            f.write(tool.gunzip(data, url))
        self.assertBeliefsMatch("cancer", "cancer.net")

    def test_manifest_entry_records_source_hash_and_licence(self):
        entry = self.entries["asia"]
        self.assertEqual(entry["source"]["sha256"], catalogue.MODELS["asia"]["sha256"])
        self.assertEqual(entry["provenance"], {"source": "literature", "reference": catalogue.reference("asia")})
        self.assertEqual(entry["licence"]["files"], "not stated")
        self.assertFalse(entry["ship"])
        with open(os.path.join(self.out, "asia.net"), "rb") as f:
            self.assertEqual(entry["sha256"], hashlib.sha256(f.read()).hexdigest())
        self.assertTrue(os.path.isfile(os.path.join(self.out, "asia.net.provenance.json")))
        self.assertFalse(os.path.exists(os.path.join(self.out, "asia.source.net")))


@unittest.skipUnless(
    os.environ.get("UNBBAYES_GALLERY_E2E") == "1" and find_jar(),
    "set UNBBAYES_GALLERY_E2E=1 and build the MCP server jar (or set UNBBAYES_MCP_JAR)",
)
class BundledEndToEnd(ImportEndToEnd):
    """#1894: the bundled copies, opened as committed, give the pgmpy reference beliefs and keep bnlearn's numbers."""

    MODELS = catalogue.SHIPPED

    @classmethod
    def setUpClass(cls):
        # A scratch root with copies of the bundled files, so nothing is written into examples/.
        cls.tmp = tempfile.TemporaryDirectory(prefix="gallery-bundled-")
        cls.out = cls.tmp.name
        for name in os.listdir(BUNDLED):
            with open(os.path.join(BUNDLED, name), "rb") as src, open(os.path.join(cls.out, name), "wb") as dst:
                dst.write(src.read())
        cls.mcp = tool.Mcp(find_jar(), cls.out)
        cls.entries = {}

    def test_cancer_beliefs_match_the_hand_checked_reference(self):
        self.skipTest("covered by ImportEndToEnd")

    def test_manifest_entry_records_source_hash_and_licence(self):
        self.skipTest("covered by BundledFiles.test_manifest_matches_the_catalogue_and_the_files")


if __name__ == "__main__":
    unittest.main()

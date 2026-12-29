# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Tests for tools/gallery/import_bnma.py and the models in examples/gallery/bnma/ (issue #4141).

No network and no Java. That the models' answers are right is checked by the core's ``BnmaGalleryTest``.

    python3 -I -m unittest discover -s tools/gallery/tests
"""

import copy
import hashlib
import json
import os
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
MODELS = os.path.join(ROOT, "examples", "gallery", "bnma")
sys.path.insert(0, os.path.join(ROOT, "tools", "gallery"))

import catalogue_bnma as catalogue  # noqa: E402
import import_bnma as tool  # noqa: E402


def read(*path):
    with open(os.path.join(*path), encoding="utf-8", newline="") as f:
        return f.read()


def entries():
    """The entries of the committed gallery.yaml, whose values are all JSON (import_bnlearn.to_yaml)."""
    out, block = [], None
    for line in read(MODELS, "gallery.yaml").split("models:\n", 1)[1].splitlines():
        depth, (key, value) = len(line) - len(line.lstrip(" -")), line.lstrip(" -").split(":", 1)
        if line.startswith("  - "):
            out.append({})
        if depth == 4:
            block = out[-1]
            if not value:
                block = out[-1][key] = {}
                continue
        block[key] = json.loads(value)
        if depth == 4:
            block = None
    return {e["id"]: e for e in out}


DNE = """// ~->[DNET-1]->~
bnet Small {
comment = "about the network";
node A {
	kind = NATURE;
	states = (y, n);
	statetitles = ("Yes, always", "No");
	parents = ();
	probs = (0.5, 0.5);
	numcases = 10;
	comment = "about A";
	};
node B {
	kind = NATURE;
	discrete = FALSE;
	levels = (0, 1, 2);
	statetitles = ("low", "high");
	parents = (A);
	equation = "B (A) = 1";
	};
node NOTE1 {
	discrete = FALSE;
	kind = CONSTANT;
	parents = ();
	title = "Somebody, somebody@example.org";
	};
node K {
	kind = CONSTANT;
	parents = ();
	value = 3;
	};
};
"""


class Changes(unittest.TestCase):
    """What the entry says about the conversion comes from the file, and nothing is passed over."""

    STATES = {"A": ["Yes, always", "No"], "B": ["low", "high"]}

    def test_only_text_boxes_are_taken_out(self):
        self.assertEqual(["NOTE1"], tool.text_boxes(DNE))  # K is a constant with a value: part of the model

    def test_every_loss_has_a_sentence(self):
        said = tool.changes(DNE, [{"code": c} for c in sorted(tool.KNOWN_WARNINGS)], ["NOTE1"], 2, self.STATES)
        self.assertEqual([
            "Converted from Netica's format to Hugin's .net format by UnBBayes",
            "The nodes have new places, and Netica's colours, fonts and node sets are left out",
            "1 text box is left out",
            "The comments of 1 node are left out",
            "The comment of the network is left out",
            "The formulas of 1 node are left out; their tables are kept",
            "The short names of the states of 1 node are left out; the long names are kept",
            "The number ranges of 1 node are left out; the names of the states are kept",
            "The numbers of cases behind the tables are left out",
            "Netica's user-defined fields are left out",
            "The findings saved in the file are left out",
            "The decisions that Netica had worked out are left out; UnBBayes works them out itself",
            "Nodes without a table in the file have a table with equal probabilities, as in Netica",
            "2 table rows that the author marked as impossible have equal probabilities; they cannot occur in this model",
        ], said)

    def test_the_names_that_are_kept_are_read_from_the_copy(self):
        said = tool.changes(DNE, [], [], 0, dict(self.STATES, A=["y", "n"]))
        self.assertIn("The long names of the states of 1 node are left out; the short names are kept", said)
        with self.assertRaises(tool.ImportError_):
            tool.changes(DNE, [], [], 0, dict(self.STATES, A=["1", "2"]))

    def test_a_warning_without_words_stops_the_import(self):
        with self.assertRaisesRegex(tool.ImportError_, "dne.something.new"):
            tool.changes(DNE, [{"code": "dne.something.new"}], [], 0, self.STATES)


class FakeMcp:
    """A network of one chance node with the state "absurd", for ``without_absurd``."""

    def __init__(self, absurd):
        self.absurd, self.calls = absurd, []

    def call(self, name, arguments):
        self.calls.append((name, arguments))
        return {
            "describe_network": {"nodes": [{"name": "X", "type": "chance", "states": ["a", "b", "absurd"]}]},
            "query": {"posteriors": [{"node": "X", "states": ["a", "b", "absurd"],
                                      "probabilities": [0.5, 0.5 - self.absurd, self.absurd]}]},
            "get_cpt": {"rows": [{"given": {"P": "p"}, "probabilities": [0.25, 0.75, 0]},
                                 {"given": {"P": "q"}, "probabilities": [0, 0, 1]},
                                 {"given": {"P": "absurd"}, "probabilities": [0, 0, 1]}]},
        }.get(name)


class ImpossibleRows(unittest.TestCase):

    def test_absurd_goes_and_impossible_rows_are_even(self):
        mcp = FakeMcp(2e-7)
        self.assertEqual(1, tool.without_absurd(mcp))
        self.assertIn(("set_states", {"name": "X", "states": ["a", "b"]}), mcp.calls)
        self.assertEqual(("set_cpt", {"node": "X", "rows": [
            {"given": {"P": "p"}, "probabilities": [0.25, 0.75]},
            {"given": {"P": "q"}, "probabilities": [0.5, 0.5]}]}), mcp.calls[-1])

    def test_a_row_that_can_occur_stops_the_import(self):
        with self.assertRaisesRegex(tool.ImportError_, "impossible case"):
            tool.without_absurd(FakeMcp(0.01))


class Notice(unittest.TestCase):
    """The import stops if one part of the notice is missing: CC BY 3.0 ends with the first mistake."""

    def setUp(self):
        self.entry = entries()["koalas"]
        self.net = read(MODELS, "koalas.net")

    def test_complete(self):
        self.assertEqual([], tool.notice_problems("koalas", self.entry, self.net))

    def test_each_part_missing_in_the_file(self):
        for key, name in tool.HEADER.items():
            net = "\n".join(line for line in self.net.split("\n") if name + " =" not in line)
            self.assertNotEqual(self.net, net)
            self.assertIn("file: %s" % key, tool.notice_problems("koalas", self.entry, net))

    def test_each_part_missing_in_the_entry(self):
        for key in tool.HEADER:
            for value in (None, ""):
                entry = copy.deepcopy(self.entry)
                entry["notice"][key] = value
                self.assertIn("gallery.yaml: %s" % key, tool.notice_problems("koalas", entry, self.net))

    def test_checksum_and_day(self):
        for key, problem in (("sha256", "checksum of the original"), ("retrieved", "day of the download")):
            entry = copy.deepcopy(self.entry)
            del entry["source"][key]
            self.assertEqual(["gallery.yaml: " + problem], tool.notice_problems("koalas", entry, self.net))

    def test_never_version_4(self):
        net = self.net.replace("version 3.0", "version 4.0")
        self.assertIn("file: the licence is not version 4.0", tool.notice_problems("koalas", self.entry, net))

    def test_link_to_the_licence(self):
        net = self.net.replace("https://creativecommons.org/licenses/by/3.0/", "")
        self.assertIn("file: link to the licence", tool.notice_problems("koalas", self.entry, net))

    def test_a_value_that_would_break_the_header_is_refused(self):
        for bad in ('a "quoted" word', "two\nlines", "Kjærulff"):
            with self.assertRaises(tool.ImportError_):
                tool.with_notice("net\n{\n}\n", {"title": bad})


class Refusals(unittest.TestCase):

    def test_contact_details_are_found(self):
        for text in ('label = "write to a.b@example.org";', 'label = "a.b (at) example.org";', "% call +1 503 555 0100",
                     'label = "Phone: 555-0100";', 'label = "(503) 555-0100";'):
            self.assertTrue(tool.contact_details(text), text)
        for text in ('label = "Year 2026-12-28";', 'states = ("0 to <1" "2000 to <4000" "4000 to <6000");',
                     "position = (744 1200);", '"doi 10.59381/aueoizszbj"', '"Hotel phone use"'):
            self.assertEqual([], tool.contact_details(text), text)

    def test_only_the_repository_over_https(self):
        tool.check_url(catalogue.url("koalas"))
        for url in ("http://bnma.co/bnrepo/", "https://example.org/bn", "https://bnma.co.example.org/"):
            with self.assertRaises(tool.ImportError_):
                tool.check_url(url)

    def test_a_linked_model_is_never_copied(self):
        for model_id in catalogue.LINKED:
            with self.assertRaisesRegex(tool.ImportError_, "not a model the gallery may copy"):
                tool.import_model(None, model_id, "unused")

    def test_a_changed_original_is_refused(self):
        with tempfile.TemporaryDirectory() as folder:
            with open(os.path.join(folder, "126.dne"), "wb") as f:
                f.write(b"something else")
            with self.assertRaisesRegex(tool.ImportError_, "changed"):
                tool.original("koalas", folder)

    def test_a_failed_import_leaves_no_file(self):
        class Broken:
            def call(self, name, arguments):
                raise tool.ImportError_("no")

        with tempfile.TemporaryDirectory() as folder:
            before, tool.original = tool.original, lambda *a: b"bnet X {\n};"
            try:
                with open(os.path.join(folder, "koalas.net"), "w", encoding="utf-8") as f:
                    f.write("half")
                with self.assertRaises(tool.ImportError_):
                    tool.import_model(Broken(), "koalas", folder)
            finally:
                tool.original = before
            self.assertEqual([], os.listdir(folder))


class Differences(unittest.TestCase):

    def test_a_changed_number_state_or_node_is_found(self):
        a = {"X": {"type": "chance", "states": ["a", "b"], "parents": [], "rows": [{"given": {}, "probabilities": [0.1, 0.9]}]}}
        self.assertEqual([], tool.differences(a, copy.deepcopy(a)))
        b = copy.deepcopy(a)
        b["X"]["rows"][0]["probabilities"] = [0.11, 0.89]
        self.assertEqual(["X: table"], tool.differences(a, b))
        b = copy.deepcopy(a)
        b["X"]["states"] = ["b", "a"]
        self.assertEqual(["X: type, states or parents"], tool.differences(a, b))
        self.assertEqual(["nodes: X"], tool.differences(a, {}))


class CommittedModels(unittest.TestCase):
    """The files in examples/gallery/bnma/ are complete, unchanged since the import, and the ones that were allowed."""

    def test_the_folder_has_the_allowed_models_and_nothing_else(self):
        want = {"README.md", "gallery.yaml"}
        for model_id in catalogue.MODELS:
            want |= {model_id + ".net", model_id + ".net.provenance.json"}
        self.assertEqual(want, set(os.listdir(MODELS)))
        self.assertEqual(set(catalogue.MODELS), set(entries()))
        self.assertEqual(16, len(catalogue.MODELS))

    def test_each_model(self):
        for model_id, entry in entries().items():
            with self.subTest(model_id):
                net, provenance = read(MODELS, entry["file"]), read(MODELS, entry["provenance_file"])
                self.assertEqual(entry["sha256"], hashlib.sha256(net.encode("utf-8")).hexdigest())
                self.assertEqual([], tool.notice_problems(model_id, entry, net))
                self.assertEqual([], tool.contact_details(net) + tool.contact_details(provenance)
                                 + tool.contact_details(json.dumps(entry)))
                self.assertIn(catalogue.page(model_id), provenance)

    def test_the_readme_is_the_generated_one(self):
        self.assertEqual(tool.readme(list(entries().values())), read(MODELS, "README.md"))

    def test_no_linked_model_is_here(self):
        self.assertEqual(5, len(catalogue.LINKED))
        self.assertFalse(set(catalogue.LINKED) & set(catalogue.MODELS))
        numbers = {m["bnma"] for m in catalogue.MODELS.values()}
        self.assertFalse(numbers & {m["bnma"] for m in catalogue.LINKED.values()})


if __name__ == "__main__":
    unittest.main()

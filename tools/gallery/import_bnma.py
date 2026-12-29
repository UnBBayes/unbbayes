#!/usr/bin/env python3
# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Imports published Netica models from the BNMA repository into the gallery (issue #4141).

    python3 -I tools/gallery/import_bnma.py --out examples/gallery/bnma            # all models
    python3 -I tools/gallery/import_bnma.py koalas --originals <folder with 126.dne>

For each model of catalogue_bnma.py it gets the original .dne file (from https://bnma.co/, or from a folder with
``--originals``), checks its SHA-256, opens it with the UnBBayes MCP server, takes out what isn't part of the network
(text boxes, and the "absurd" state that UnBBayes adds for impossible rows), lays the network out, and writes:

- ``<id>.net``, with the notice in its header (see ``notice``);
- ``<id>.net.provenance.json``, where every probability table names the model it comes from;
- ``gallery.yaml`` and ``README.md``, with the notice, the checksums and the dates.

**It stops, and leaves no copy of the model behind,** if a part of the notice is missing in the file or in its entry
(the licence, CC BY 3.0, ends with the first mistake), if the copy has an e-mail address or a phone number, if the
conversion lost something that this script has no words for, or if the saved file doesn't give back the same tables.

The MCP server jar is taken from $UNBBAYES_MCP_JAR, else from mcp/target/unbbayes-mcp.jar.
"""

import argparse
import hashlib
import json
import os
import re
import sys
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import catalogue_bnma as catalogue  # noqa: E402
import import_bnlearn as base  # noqa: E402  (its MCP client, size limits, checksum check and YAML writer)
from import_bnlearn import ImportError_  # noqa: E402

DEFAULT_OUT = os.path.join(base.REPO, "examples", "gallery", "bnma")

#: The warnings of UnBBayes's Netica reader that ``changes`` puts into words. Any other one stops the import, so
#: nothing gets lost without the entry saying so.
KNOWN_WARNINGS = {"dne.block.ignored", "dne.decisionPolicy.ignored", "dne.evidence.entered", "dne.probs.missing",
                  "dne.ranges.leftOut"}

#: The largest probability that an impossible row may have, from rounding in the file.
IMPOSSIBLE = 1e-5

EMAIL = re.compile(r"[\w.+-]+\s*(?:@|\(at\)|\[at\])\s*[\w-]+(?:\.[\w-]+)+", re.I)
PHONE = re.compile(r"(?<![\w./-])\+?\(?\d{1,4}\)?[ .-]\(?\d{2,4}\)?[ .-]\d{3,4}(?:[ .-]\d{2,4})*(?![\w./-])"
                   r"|\b(?:phone|tel|telephone|mobile|fax)\b\W{0,3}\+?\(?\d", re.I)


# --- the original ---------------------------------------------------------------------------


def check_url(url):
    """Refuses any address that isn't https on the repository's host."""
    parts = urllib.parse.urlsplit(url)
    if parts.scheme != "https" or parts.hostname != catalogue.BNMA_HOST:
        raise ImportError_("refusing to download %s: only https://%s/ is allowed" % (url, catalogue.BNMA_HOST))


class CheckedRedirects(urllib.request.HTTPRedirectHandler):
    """Follows a redirect only within the repository's host."""

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        check_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def fetch(url):
    """Downloads ``url`` from the repository, capped in size."""
    check_url(url)
    with urllib.request.build_opener(CheckedRedirects()).open(url, timeout=90) as response:
        return base.read_capped(response, base.MAX_DOWNLOAD_BYTES, url)


def original(model_id, folder=None):
    """The original file's bytes, from ``folder`` or the repository, with the checksum of the catalogue."""
    m = catalogue.MODELS[model_id]
    if folder:
        name = os.path.join(folder, "%d.dne" % m["bnma"])
        with open(name, "rb") as f:
            data = base.read_capped(f, base.MAX_DOWNLOAD_BYTES, name)
    else:
        name = catalogue.url(model_id)
        data = fetch(name)
    base.verify(data, m["sha256"], name)
    return data


# --- what the original has that the copy hasn't -----------------------------------------------


def dne_nodes(text):
    """The text of each node's block in a Netica file, by node name."""
    parts = re.split(r"(?m)^\s*node (\w+) \{", text)
    return dict(zip(parts[1::2], parts[2::2]))


def text_boxes(text):
    """The names of the file's text boxes: Netica keeps a title or a note as a constant node without states."""
    out = []
    for name, body in dne_nodes(text).items():
        if re.search(r"(?m)^\s*kind = CONSTANT;", body) and re.search(r"(?m)^\s*parents = \(\);", body) \
                and not re.search(r"(?m)^\s*(?:states|levels|value|functable|probs|equation) = ", body):
            out.append(name)
    return out


def count(n, one, many=None):
    """``1 node``, ``3 nodes``."""
    return "%d %s" % (n, one if n == 1 else many or one + "s")


def names_kept(body, states):
    """``"long"`` or ``"short"``: which names the copy has for a node that has both in the original, else None.

    Netica keeps short names in ``states`` and long ones in ``statetitles``.
    """
    found = {}
    for key, quoted in (("states", False), ("statetitles", True)):
        m = re.search(r"(?ms)^\s*%s = \((.*?)\);" % key, body)
        if not m:
            return None
        found[key] = re.findall(r'"([^"]*)"', m.group(1)) if quoted else re.findall(r"\w+", m.group(1))
    if found["states"] == found["statetitles"]:
        return None
    if states == found["statetitles"]:
        return "long"
    if states == found["states"]:
        return "short"
    raise ImportError_("the copy's states are neither the short nor the long names: %s" % states)


def changes(text, warnings, boxes, impossible_rows, states):
    """What the conversion changed or lost, one sentence each, from the original, the reader's warnings and the copy.

    ``states`` are the copy's states, by node.
    """
    codes = {w["code"] for w in warnings}
    unknown = sorted(codes - KNOWN_WARNINGS)
    if unknown:
        raise ImportError_("the reader warns of something the entry has no words for: %s" % ", ".join(unknown))
    nodes = dne_nodes(text)

    def having(pattern):
        return sum(1 for body in nodes.values() if re.search(pattern, body))

    out = ["Converted from Netica's format to Hugin's .net format by UnBBayes",
           "The nodes have new places, and Netica's colours, fonts and node sets are left out"]
    if boxes:
        out.append("%s left out" % count(len(boxes), "text box is", "text boxes are"))
    comments = having(r'(?m)^\s*comment = "[^"]')
    if comments:
        out.append("The comments of %s are left out" % count(comments, "node"))
    if re.search(r'(?m)^\s*comment = "[^"]', re.split(r"(?m)^\s*node \w+ \{", text)[0]):
        out.append("The comment of the network is left out")
    equations = having(r"(?m)^\s*equation = ")
    if equations:
        out.append("The formulas of %s are left out; their tables are kept" % count(equations, "node"))
    kept = [names_kept(body, states[name]) for name, body in nodes.items() if name in states]
    for which, other in (("long", "short"), ("short", "long")):
        if which in kept:
            out.append("The %s names of the states of %s are left out; the %s names are kept"
                       % (other, count(kept.count(which), "node"), which))
    named = [body for body in nodes.values() if re.search(r"(?m)^\s*levels = ", body)
             and re.search(r"(?m)^\s*(?:states|statetitles) = ", body)]
    values = sum(1 for body in named if re.search(r"(?m)^\s*discrete = TRUE;", body))
    if len(named) > values:
        out.append("The number ranges of %s are left out; the names of the states are kept"
                   % count(len(named) - values, "node"))
    if values:
        out.append("The numbers behind the states of %s are left out; the names are kept" % count(values, "node"))
    if having(r"(?m)^\s*numcases = "):
        out.append("The numbers of cases behind the tables are left out")
    if "dne.block.ignored" in codes:
        out.append("Netica's user-defined fields are left out")
    if "dne.evidence.entered" in codes:
        out.append("The findings saved in the file are left out")
    if "dne.decisionPolicy.ignored" in codes:
        out.append("The decisions that Netica had worked out are left out; UnBBayes works them out itself")
    if "dne.probs.missing" in codes:
        out.append("Nodes without a table in the file have a table with equal probabilities, as in Netica")
    if impossible_rows:
        out.append("%s that the author marked as impossible have equal probabilities; they cannot occur in this model"
                   % count(impossible_rows, "table row"))
    return out


# --- the conversion ---------------------------------------------------------------------------


def tables(mcp):
    """The open network's nodes and tables, to compare a saved copy with."""
    nodes = {n["name"]: n for n in mcp.call("describe_network", {})["nodes"]}
    out = {}
    for name, n in nodes.items():
        out[name] = {"type": n["type"], "states": n["states"], "parents": n["parents"],
                     "rows": None if n["type"] == "decision" else mcp.call("get_cpt", {"node": name})["rows"]}
    return out


def differences(a, b, tolerance=1e-6):
    """Where two results of ``tables`` differ, as a list of messages."""
    if set(a) != set(b):
        return ["nodes: %s" % ", ".join(sorted(set(a) ^ set(b)))]
    out = []
    for name in a:
        x, y = a[name], b[name]
        if any(x[k] != y[k] for k in ("type", "states", "parents")):
            out.append("%s: type, states or parents" % name)
            continue
        numbers = [[v for row in t["rows"] or [] for k in sorted(row) if k != "given" for v in
                    (row[k] if isinstance(row[k], list) else [row[k]]) if isinstance(v, (int, float))] for t in (x, y)]
        if len(numbers[0]) != len(numbers[1]) or any(
                abs(p - q) > tolerance * max(1, abs(p)) for p, q in zip(*numbers)):
            out.append("%s: table" % name)
    return out


def without_absurd(mcp):
    """Takes out the state "absurd", which UnBBayes's reader adds to every node when a row is marked impossible.

    A row that was impossible gets equal probabilities. That changes no answer only if the row can't occur, so the
    import stops if "absurd" has a probability in any node. Returns the number of those rows.
    """
    nodes = [n for n in mcp.call("describe_network", {})["nodes"] if n["type"] == "chance"]
    if not any("absurd" in n["states"] for n in nodes):
        return 0
    for p in mcp.call("query", {})["posteriors"]:
        absurd = dict(zip(p["states"], p["probabilities"])).get("absurd", 0)
        if absurd > IMPOSSIBLE:
            raise ImportError_("node %s can be in an impossible case (%s)" % (p["node"], absurd))
    impossible, keep = 0, {}
    for n in nodes:
        rows = []
        for r in mcp.call("get_cpt", {"node": n["name"]})["rows"]:
            if "absurd" in r["given"].values():
                continue
            p, last = r["probabilities"][:-1], r["probabilities"][-1]
            if last > 0.5:
                impossible += 1
                p = [1.0 / len(p)] * len(p)
            rows.append({"given": r["given"], "probabilities": p})
        keep[n["name"]] = rows
    for n in nodes:
        if n["states"][-1] != "absurd":
            raise ImportError_("node %s has no last state 'absurd', though others have" % n["name"])
        mcp.call("set_states", {"name": n["name"], "states": n["states"][:-1]})
    for name, rows in keep.items():
        mcp.call("set_cpt", {"node": name, "rows": rows})
    return impossible


def add_provenance(mcp, reference, uniform):
    """Every probability table says that it comes from the model, or that the file has none for the node."""
    for n in mcp.call("describe_network", {})["nodes"]:
        if n["type"] != "chance":
            continue
        rows = [{"given": r["given"], "probabilities": r["probabilities"]}
                for r in mcp.call("get_cpt", {"node": n["name"]})["rows"]]
        ref = reference
        if n["name"] in uniform:
            ref += ". The file has no table for this node, which in Netica means equal probabilities"
        mcp.call("set_cpt", {"node": n["name"], "rows": rows, "source": "literature", "reference": ref})


# --- the notice ---------------------------------------------------------------------------------


def notice(model_id, changed):
    """The notice of a model: what CC BY 3.0 and the ruling on #4141 ask for. Every part goes into the file and the entry."""
    m = catalogue.MODELS[model_id]
    return {
        "title": m["title"],
        "authors": m["authors"],
        "copyright": m.get("copyright") or "no copyright line on the model's page or in the file",
        "page": catalogue.page(model_id),
        "licence": catalogue.licence_text(),
        "changes": ". ".join(changed) + ".",
        "warranty": catalogue.NO_WARRANTY,
        "endorsement": catalogue.NO_ENDORSEMENT,
    }


#: The name of each part of the notice in the header of the .net file.
HEADER = {"title": "UnBBayes_gallery_title", "authors": "UnBBayes_gallery_model_by",
          "copyright": "UnBBayes_gallery_copyright", "page": "UnBBayes_gallery_source",
          "licence": "UnBBayes_gallery_licence", "changes": "UnBBayes_gallery_changes",
          "warranty": "UnBBayes_gallery_warranty", "endorsement": "UnBBayes_gallery_endorsement"}


def with_notice(net, parts):
    """The .net text with the notice first in its header, as quoted properties, which every NET reader skips whole."""
    head = re.match(r"\s*net\s*\{\r?\n?", net)
    if not head:
        raise ImportError_("the saved file has no net { } header")
    for key, value in parts.items():
        if '"' in value or "\n" in value or not value.isascii():
            raise ImportError_("the notice's %s must be one ASCII line without a double quote: %r" % (key, value))
    lines = "".join('     %s = "%s";\n' % (HEADER[k], v) for k, v in parts.items())
    return net[:head.end()] + lines + net[head.end():]


def notice_problems(model_id, entry, net):
    """What is missing from the notice in the entry or in the file, as a list of messages; empty when it is complete.

    It is compared with the catalogue, not with the notice that was written, so a part that went missing on the way
    is found too.
    """
    m = catalogue.MODELS[model_id]
    want = {"title": m["title"], "authors": m["authors"], "copyright": m.get("copyright") or "no copyright line",
            "page": "https://bnma.co/bn/%d" % m["bnma"], "licence": "CC BY, version 3.0 according to the upload form",
            "changes": "Converted from Netica's format", "warranty": "no warranty", "endorsement": "do not endorse"}
    out = []
    written = dict(re.findall(r'(?m)^\s*(UnBBayes_gallery_\w+) = "([^"\n]*)";', net.split("}", 1)[0]))
    said = entry.get("notice") or {}
    for key, text in want.items():
        if not text or text not in (said.get(key) or ""):
            out.append("gallery.yaml: %s" % key)
        if not text or text not in written.get(HEADER[key], ""):
            out.append("file: %s" % key)
        elif said.get(key) != written[HEADER[key]]:
            out.append("the file and gallery.yaml differ: %s" % key)
    link = "https://creativecommons.org/licenses/by/3.0/"
    for where, text in (("gallery.yaml", said.get("licence") or ""), ("file", written.get(HEADER["licence"], ""))):
        if link not in text:
            out.append("%s: link to the licence" % where)
        if "4.0" in text:
            out.append("%s: the licence is not version 4.0" % where)
    source = entry.get("source") or {}
    if source.get("sha256") != m["sha256"] or len(m["sha256"]) != 64:
        out.append("gallery.yaml: checksum of the original")
    if not re.fullmatch(r"\d{4}-\d\d-\d\d", source.get("retrieved") or ""):
        out.append("gallery.yaml: day of the download")
    return out


def contact_details(text):
    """The e-mail addresses and phone numbers in the text's quoted strings and comments."""
    strings = re.findall(r'"((?:[^"\\]|\\.)*)"', text) + re.findall(r"%.*", text)
    return [m.group(0) for s in strings for p in (EMAIL, PHONE) for m in p.finditer(s)]


# --- one model ----------------------------------------------------------------------------------


def import_model(mcp, model_id, out_dir, originals=None):
    """Converts one model and returns its entry. If anything is wrong, no file of the model is left in ``out_dir``."""
    if model_id not in catalogue.MODELS:
        raise ImportError_("%r is not a model the gallery may copy; known: %s"
                           % (model_id, ", ".join(sorted(catalogue.MODELS))))
    data = original(model_id, originals)
    text = data.decode("cp1252", errors="replace")
    files = [os.path.join(out_dir, model_id + end) for end in (".net", ".net.provenance.json")]
    source = os.path.join(out_dir, model_id + ".source.dne")
    done = False
    try:
        with open(source, "wb") as f:
            f.write(data)
        entry = convert(mcp, model_id, text, os.path.basename(source), out_dir)
        done = True
        return entry
    finally:
        os.remove(source)
        if not done:
            for path in files:
                if os.path.exists(path):
                    os.remove(path)


def convert(mcp, model_id, text, source, out_dir):
    """The steps of ``import_model`` between the original in ``out_dir`` and the finished entry."""
    m = catalogue.MODELS[model_id]
    opened = mcp.call("open_network", {"path": source})
    boxes = text_boxes(text)
    linked = {e[k] for e in opened["edges"] for k in ("from", "to")}
    for name in boxes:
        if name in linked:
            raise ImportError_("text box %s has an arc" % name)
        mcp.call("remove_node", {"name": name})
    impossible = without_absurd(mcp)
    states = {n["name"]: n["states"] for n in mcp.call("describe_network", {})["nodes"]}
    changed = changes(text, opened["warnings"], boxes, impossible, states)
    uniform = [n for n, body in dne_nodes(text).items() if n not in boxes
               and not re.search(r"(?m)^\s*(?:probs|functable) = ", body)]
    add_provenance(mcp, "%s, by %s: %s (%s)" % (m["title"], m["authors"], catalogue.page(model_id),
                                                 catalogue.LICENCE["name"]), uniform)
    mcp.call("layout_network", {})
    before = tables(mcp)
    if len(before) != m["nodes"]:
        raise ImportError_("%d nodes, the catalogue has %d" % (len(before), m["nodes"]))
    mcp.call("save_network", {"path": model_id + ".net"})
    path = os.path.join(out_dir, model_id + ".net")
    parts = notice(model_id, changed)
    with open(path, encoding="utf-8", newline="") as f:
        net = with_notice(f.read(), parts)
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write(net)
    arcs = len(mcp.call("open_network", {"path": model_id + ".net"})["edges"])
    wrong = differences(before, tables(mcp))
    if wrong:
        raise ImportError_("the saved file differs: %s" % "; ".join(wrong))
    types = [n["type"] for n in before.values()]
    entry = {
        "id": model_id,
        "title": m["title"],
        "file": model_id + ".net",
        "provenance_file": model_id + ".net.provenance.json",
        "sha256": hashlib.sha256(net.encode("utf-8")).hexdigest(),
        "nodes": len(types),
        "decisions": types.count("decision"),
        "values": types.count("utility"),
        "arcs": arcs,
        "citation": m["citation"],
        "doi": m["doi"],
        "notice": parts,
        "source": {
            "repository": catalogue.REPOSITORY,
            "url": catalogue.url(model_id),
            "sha256": m["sha256"],
            "retrieved": catalogue.RETRIEVED,
            "page_read": catalogue.PAGES_READ,
        },
        "ship": True,
    }
    if m.get("names"):
        entry["names"], entry["names_source"] = m["names"], m["names_source"]
    if m.get("note"):
        entry["note"] = m["note"]
    problems = notice_problems(model_id, entry, net)
    if problems:
        raise ImportError_("the notice is not complete: %s" % "; ".join(problems))
    with open(path + ".provenance.json", encoding="utf-8") as f:
        found = contact_details(net) + contact_details(f.read()) + contact_details(json.dumps(entry))
    if found:
        raise ImportError_("the copy has contact details: %s" % ", ".join(sorted(set(found))))
    return entry


# --- the folder's list ------------------------------------------------------------------------


def write_manifest(out_dir, entries):
    """Writes gallery.yaml, sorted by id, so running the import again gives the same file."""
    doc = {"format": "unbbayes-gallery", "version": 1, "generated_by": "tools/gallery/import_bnma.py",
           "models": sorted(entries, key=lambda e: e["id"])}
    path = os.path.join(out_dir, "gallery.yaml")
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("# Generated by tools/gallery/import_bnma.py (issue #4141). Do not edit by hand.\n" + base.to_yaml(doc) + "\n")
    return path


def readme(entries):
    """The folder's README.md: the same notice for people who look at the files."""
    lines = [
        "# Published models from the BNMA repository",
        "",
        "Generated by `tools/gallery/import_bnma.py` (issue #4141); don't edit it or the files by hand.",
        "",
        "These %d models are converted copies of Netica files that their authors published in the [repository of the "
        "Bayesian Network Modelling Association](%s). They are **not** under UnBBayes's own licence:" %
        (len(entries), catalogue.REPOSITORY_URL),
        "",
        "- **Licence of each model:** [%s](%s), version %s." % (catalogue.LICENCE["name"], catalogue.LICENCE["url"],
                                                               catalogue.LICENCE["version"]),
        "- The authors and UnBBayes give no warranty for these models. The authors have not checked these copies and do "
        "not endorse UnBBayes.",
        "- **If you pass a model on,** its title, authors, page, licence and changes must stay with it. They are in the "
        "first lines of each `.net` file, and in `gallery.yaml`.",
        "- **Published names stay.** Released versions of UnBBayes download these files from this folder, so it doesn't "
        "move, and the bytes under a name never change: a corrected copy gets a new name. `published.json` has the rule and "
        "each checksum, and a test keeps it.",
        "- **Are you an author, or do you hold the rights to a model?** If you want your name or the model taken out, open an "
        "issue at <https://github.com/UnBBayes/unbbayes/issues>, and we take it off this page and stop its download at "
        "once. UnBBayes versions that are already out show its name in their list until the next version.",
        "",
        "| File | Model | Authors | Nodes | What we changed |",
        "|---|---|---|---:|---|",
    ]
    for e in sorted(entries, key=lambda e: e["id"]):
        n = e["notice"]
        extra = " **Note:** " + e["note"] if e.get("note") else ""
        lines.append("| `%s` | [%s](%s) | %s | %d | %s%s |" % (e["file"], e["title"], n["page"], n["authors"], e["nodes"],
                                                              n["changes"], extra))
    return "\n".join(lines) + "\n"


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("models", nargs="*", help="model ids from catalogue_bnma.py (default: all)")
    parser.add_argument("--originals", help="folder with the downloaded files, <number>.dne, instead of a download")
    parser.add_argument("--out", default=DEFAULT_OUT, help="output folder (default: %(default)s)")
    parser.add_argument("--jar", default=os.environ.get("UNBBAYES_MCP_JAR", base.DEFAULT_JAR))
    args = parser.parse_args(argv)
    out_dir = os.path.abspath(args.out)
    os.makedirs(out_dir, exist_ok=True)
    entries, failed = [], []
    for model_id in args.models or sorted(catalogue.MODELS):
        try:
            with base.Mcp(args.jar, out_dir) as mcp:
                entries.append(import_model(mcp, model_id, out_dir, args.originals))
            print("imported %s" % model_id)
        except ImportError_ as e:
            failed.append(model_id)
            print("FAILED %s: %s" % (model_id, e), file=sys.stderr)
    if failed or args.models:
        print("gallery.yaml and README.md not written: they are written when all models are imported", file=sys.stderr)
    else:
        print("wrote %s" % write_manifest(out_dir, entries))
        with open(os.path.join(out_dir, "README.md"), "w", encoding="utf-8", newline="\n") as f:
            f.write(readme(entries))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())

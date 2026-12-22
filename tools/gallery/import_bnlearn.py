#!/usr/bin/env python3
# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Import bnlearn networks into the UnBBayes gallery, with their provenance (issue #1317).

Usage (from the repository root; Python 3.8+, standard library only, Java 21 on the PATH):

    python3 -I tools/gallery/import_bnlearn.py asia alarm child
    python3 -I tools/gallery/import_bnlearn.py --all --out tools/gallery/out

For each model named in tools/gallery/catalogue.py it:

1. downloads the gzipped Hugin ``.net`` file from the bnlearn repository into a new temporary
   folder. Only https URLs on www.bnlearn.com are accepted, the size is capped, and the bytes
   must match the SHA-256 pinned in the catalogue;
2. unpacks it, with a cap on the unpacked size, into the output folder as ``<id>.source.net``;
3. opens it with the UnBBayes MCP server over stdio. The core parses the file; nothing in it is
   executed. Then for every chance node it writes the same table back with ``set_cpt`` and
   ``source: literature``, giving the model's DOI or citation as the ``reference``. That is the
   provenance of issue #735;
4. saves ``<id>.net`` (the network file is unchanged in meaning) and the provenance side file
   ``<id>.net.provenance.json`` next to it, then removes ``<id>.source.net``;
5. writes ``gallery.yaml`` in the output folder: one entry per model, with its title, files,
   source URL, download SHA-256, date retrieved, citation, DOI, licence evidence and whether it
   may be shipped.

Why go through the MCP server and not write the side file directly? The side-file format
belongs to the core (unbbayes.actions.Provenance), and save_network is its only writer. That
way the importer can't drift from it, and every table is checked by the core as it is written.

The default output folder, tools/gallery/out/, is not committed. The networks the gallery
bundles (catalogue.SHIPPED, #1894: bnlearn's author permitted redistribution) are imported into
examples/gallery/bnlearn/ and committed:

    python3 -I tools/gallery/import_bnlearn.py --shipped --out examples/gallery/bnlearn

The MCP server jar is taken from $UNBBAYES_MCP_JAR, else from mcp/target/unbbayes-mcp.jar
(build it with ``mvn -q -pl mcp -am package -DskipTests``).
"""

import argparse
import datetime
import gzip
import hashlib
import io
import json
import os
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import catalogue  # noqa: E402  (the tool's own module, found next to it)

REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
DEFAULT_JAR = os.path.join(REPO, "mcp", "target", "unbbayes-mcp.jar")
DEFAULT_OUT = os.path.join(REPO, "tools", "gallery", "out")

#: The only host downloads may come from.
ALLOWED_HOST = "www.bnlearn.com"
#: The largest download accepted (the biggest bnlearn .net.gz, Barley, is about 300 kB).
MAX_DOWNLOAD_BYTES = 4 * 1024 * 1024
#: The largest unpacked .net accepted (Mildew unpacks to a few MB).
MAX_UNPACKED_BYTES = 64 * 1024 * 1024


class ImportError_(Exception):
    """A model could not be imported. The message says why; nothing is written for that model."""


# --- download and unpack ------------------------------------------------------------------


def check_url(url):
    """Refuses any URL that is not https on the bnlearn host.

    The catalogue builds the URLs, but a check here keeps a wrong entry from fetching anything
    else.
    """
    parts = urllib.parse.urlsplit(url)
    if parts.scheme != "https" or parts.hostname != ALLOWED_HOST:
        raise ImportError_("refusing to download %s: only https://%s/ is allowed" % (url, ALLOWED_HOST))


def read_capped(stream, limit, what):
    """Reads at most ``limit`` bytes from ``stream``, failing if there is more.

    This keeps a wrong or hostile file from filling the disk or the memory.
    """
    data = stream.read(limit + 1)
    if len(data) > limit:
        raise ImportError_("%s is larger than %d bytes" % (what, limit))
    return data


class CheckedRedirects(urllib.request.HTTPRedirectHandler):
    """Follows a redirect only if its target passes :func:`check_url`.

    Without this, urllib would follow a redirect from bnlearn to any host, or to plain http.
    """

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        check_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def checked_opener(url, timeout):
    """Opens ``url`` with redirects limited to https on the bnlearn host."""
    return urllib.request.build_opener(CheckedRedirects()).open(url, timeout=timeout)


def fetch(url, opener=checked_opener):
    """Downloads ``url`` (checked by :func:`check_url`) and returns its bytes, capped in size.

    ``opener`` is replaceable so the tests can serve bytes without the network. The final URL is
    checked again after any redirect, so a replacement opener can't bypass the host rule either.
    """
    check_url(url)
    with opener(url, timeout=60) as response:
        final = response.geturl() if hasattr(response, "geturl") else None
        if final and final != url:
            check_url(final)
        return read_capped(response, MAX_DOWNLOAD_BYTES, url)


def verify(data, expected_sha256, what):
    """Returns the bytes' SHA-256, failing if it differs from the one pinned in the catalogue."""
    actual = hashlib.sha256(data).hexdigest()
    if actual != expected_sha256:
        raise ImportError_(
            "%s changed: SHA-256 %s, the catalogue pins %s. Check the source and its licence "
            "before updating tools/gallery/catalogue.py." % (what, actual, expected_sha256)
        )
    return actual


def gunzip(data, what):
    """Unpacks gzip bytes, with the unpacked size capped (a gzip bomb stops here)."""
    with gzip.GzipFile(fileobj=io.BytesIO(data)) as stream:
        return read_capped(stream, MAX_UNPACKED_BYTES, what + " (unpacked)")


# --- the MCP server -----------------------------------------------------------------------


class Mcp:
    """A minimal MCP client for the UnBBayes server over stdio (one JSON-RPC message per line)."""

    def __init__(self, jar, root):
        if not os.path.isfile(jar):
            raise ImportError_("no MCP server jar at %s (set UNBBAYES_MCP_JAR or build mcp/)" % jar)
        self.proc = subprocess.Popen(
            ["java", "-Djava.awt.headless=true", "-jar", jar, "--root", root],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,
            text=True,
        )
        self.next_id = 1
        self.request(
            "initialize",
            {
                "protocolVersion": "2025-11-25",
                "capabilities": {},
                "clientInfo": {"name": "unbbayes-gallery-import", "version": "1"},
            },
        )

    def request(self, method, params=None):
        """Sends one request and returns its response object."""
        msg = {"jsonrpc": "2.0", "id": self.next_id, "method": method}
        if params is not None:
            msg["params"] = params
        self.next_id += 1
        self.proc.stdin.write(json.dumps(msg) + "\n")
        self.proc.stdin.flush()
        while True:
            line = self.proc.stdout.readline()
            if not line:
                raise ImportError_("the MCP server stopped (method %s)" % method)
            try:
                response = json.loads(line)
            except ValueError:
                continue  # not a JSON-RPC message (a stray log line): skip it
            # Notifications carry no id, and a late answer to another request has a different
            # one: only the answer to this request counts.
            if not isinstance(response, dict) or response.get("id") != msg["id"]:
                continue
            if "error" in response:
                error = response["error"] or {}
                raise ImportError_(
                    "%s failed: JSON-RPC error %s: %s"
                    % (method, error.get("code"), error.get("message"))
                )
            if "result" not in response:
                raise ImportError_("%s failed: the response has no result" % method)
            return response

    def call(self, name, arguments):
        """Calls a tool and returns its ``data``, failing with the tool's error if it refused."""
        result = self.request("tools/call", {"name": name, "arguments": arguments})["result"]
        out = result.get("structuredContent") if isinstance(result, dict) else None
        if not isinstance(out, dict):
            raise ImportError_("%s failed: the response has no structured content" % name)
        if not out.get("ok"):
            raise ImportError_("%s failed: %s" % (name, out.get("error")))
        return out.get("data", {})

    def close(self):
        """Ends the server process."""
        self.proc.stdin.close()
        self.proc.wait(timeout=30)

    def __enter__(self):
        return self

    def __exit__(self, *exc):
        self.close()


def chance_nodes(mcp):
    """The open network's chance nodes, in the order query reports them."""
    return [p["node"] for p in mcp.call("query", {})["posteriors"]]


def add_provenance(mcp, reference):
    """Writes every chance node's table back unchanged, with ``source: literature`` and ``reference``.

    Returns the number of tables written.
    """
    nodes = chance_nodes(mcp)
    for node in nodes:
        table = mcp.call("get_cpt", {"node": node})
        rows = [{"given": r["given"], "probabilities": r["probabilities"]} for r in table["rows"]]
        mcp.call(
            "set_cpt",
            {"node": node, "rows": rows, "source": "literature", "reference": reference},
        )
    return len(nodes)


# --- the manifest -------------------------------------------------------------------------


def yaml_scalar(value):
    """A YAML scalar for ``value``: JSON's quoting is valid YAML, so strings are always quoted."""
    if value is None:
        return "null"
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, int):
        return str(value)
    return json.dumps(str(value), ensure_ascii=False)


def to_yaml(value, indent=0):
    """Writes nested dicts and lists of scalars as block YAML, with keys in the order given.

    It's enough for gallery.yaml, and it keeps the tool free of third-party packages.
    """
    pad = "  " * indent
    lines = []
    if isinstance(value, dict):
        for key, item in value.items():
            if isinstance(item, (dict, list)) and item:
                lines.append("%s%s:" % (pad, key))
                lines.append(to_yaml(item, indent + 1))
            else:
                lines.append("%s%s: %s" % (pad, key, yaml_scalar(item) if item != [] else "[]"))
    else:
        for item in value:
            if isinstance(item, dict):
                body = to_yaml(item, indent + 1).split("\n")
                lines.append("%s- %s" % (pad, body[0].lstrip()))
                lines.extend(body[1:])
            else:
                lines.append("%s- %s" % (pad, yaml_scalar(item)))
    return "\n".join(lines)


def manifest_entry(model_id, download_sha256, net_file, retrieved):
    """The gallery.yaml entry of one imported model."""
    m = catalogue.MODELS[model_id]
    with open(net_file, "rb") as f:
        net_sha256 = hashlib.sha256(f.read()).hexdigest()
    return {
        "id": model_id,
        "title": m["title"],
        "file": os.path.basename(net_file),
        "provenance_file": os.path.basename(net_file) + ".provenance.json",
        "sha256": net_sha256,
        "nodes": m["nodes"],
        "arcs": m["arcs"],
        "citation": m["citation"],
        "doi": m["doi"],
        "provenance": {"source": "literature", "reference": catalogue.reference(model_id)},
        "source": {
            "repository": "bnlearn Bayesian network repository",
            "url": catalogue.url(model_id),
            "sha256": download_sha256,
            "retrieved": retrieved,
        },
        "attribution": catalogue.attribution(model_id),
        "licence": catalogue.licence(model_id),
        "ship": catalogue.ship(model_id),
    }


def write_manifest(out_dir, entries):
    """Writes gallery.yaml with the entries sorted by id, so re-running gives the same file."""
    doc = {
        "format": "unbbayes-gallery",
        "version": 1,
        "generated_by": "tools/gallery/import_bnlearn.py",
        "models": sorted(entries, key=lambda e: e["id"]),
    }
    header = "# Generated by tools/gallery/import_bnlearn.py (issue #1317). Do not edit by hand.\n"
    path = os.path.join(out_dir, "gallery.yaml")
    with open(path, "w", encoding="utf-8") as f:
        f.write(header + to_yaml(doc) + "\n")
    return path


# --- one model ----------------------------------------------------------------------------


def import_model(mcp, model_id, out_dir, fetcher=fetch, retrieved=None):
    """Downloads, checks and converts one model. Returns its gallery.yaml entry.

    ``out_dir`` must be the MCP server's ``--root``.
    """
    if model_id not in catalogue.MODELS:
        raise ImportError_("unknown model %r; known: %s" % (model_id, ", ".join(sorted(catalogue.MODELS))))
    url = catalogue.url(model_id)
    with tempfile.TemporaryDirectory(prefix="gallery-dl-") as fresh:
        data = fetcher(url)
        download_sha256 = verify(data, catalogue.MODELS[model_id]["sha256"], url)
        # The download is kept in its own fresh folder only while it is being checked.
        with open(os.path.join(fresh, model_id + ".net.gz"), "wb") as f:
            f.write(data)
        net_bytes = gunzip(data, url)
    source = model_id + ".source.net"
    source_path = os.path.join(out_dir, source)
    with open(source_path, "wb") as f:
        f.write(net_bytes)
    try:
        mcp.call("open_network", {"path": source})
        add_provenance(mcp, catalogue.reference(model_id))
        # bnlearn's files have no positions, so every node would be saved at (0, 0), one pile on the
        # canvas (#2467). layout_network places them in layers, causes above effects, with boxes as
        # large as the compiled belief cards, so no two nodes overlap before or after compiling.
        # It moves nodes only: tables and beliefs stay the same.
        mcp.call("layout_network", {})
        mcp.call("save_network", {"path": model_id + ".net"})
    finally:
        os.remove(source_path)
    retrieved = retrieved or datetime.date.today().isoformat()
    return manifest_entry(model_id, download_sha256, os.path.join(out_dir, model_id + ".net"), retrieved)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("models", nargs="*", help="model ids from tools/gallery/catalogue.py")
    parser.add_argument("--all", action="store_true", help="import every model in the catalogue")
    parser.add_argument("--shipped", action="store_true",
                        help="import the models the gallery bundles (catalogue.SHIPPED, #1894)")
    parser.add_argument("--out", default=DEFAULT_OUT, help="output folder (default: %(default)s)")
    parser.add_argument("--jar", default=os.environ.get("UNBBAYES_MCP_JAR", DEFAULT_JAR))
    args = parser.parse_args(argv)
    ids = sorted(catalogue.MODELS) if args.all else sorted(catalogue.SHIPPED) if args.shipped else args.models
    if not ids:
        parser.error("name at least one model, or pass --all or --shipped")
    out_dir = os.path.abspath(args.out)
    os.makedirs(out_dir, exist_ok=True)
    entries, failed = [], []
    with Mcp(args.jar, out_dir) as mcp:
        for model_id in ids:
            try:
                entries.append(import_model(mcp, model_id, out_dir))
                print("imported %s" % model_id)
            except ImportError_ as e:
                failed.append(model_id)
                print("FAILED %s: %s" % (model_id, e), file=sys.stderr)
    if entries:
        print("wrote %s" % write_manifest(out_dir, entries))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())

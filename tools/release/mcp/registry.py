#!/usr/bin/env python3
"""The MCP server's entry for the official MCP Registry (issue #1313): generate it from a built .mcpb, and check it.

  registry.py generate --version 1.2.1 --mcpb unbbayes-mcp-1.2.1.mcpb [--template mcp/registry/server.json] [--out FILE]
  registry.py check FILE [--mcpb FILE] [--schema mcp/registry/server.schema.json] [--require-schema]
  registry.py smoke --name NAME --version V [--registry URL] [--run-server]

`generate` copies the template, and sets the version, the release URL of the .mcpb (the asset keeps the name it has
on disk, so the name that is uploaded must be this one) and the SHA-256 of the file. The registry stores metadata
only and does not check the hash; MCP clients do before they install, so a stale hash is an install that fails.
That is why the release step writes it, and why CI generates and checks it on every build.

`check` fails (exit 1, one line per problem) when:
  - the file is not JSON, or lacks name, description, version, or one mcpb package;
  - the name is not <reverse-DNS or io.github.owner>/<server>, the description is over 100 characters;
  - the package identifier is not a https://github.com/UnBBayes/unbbayes/releases/download/mcp-v<version>/<file>.mcpb
    URL (the registry wants "mcp" in it, which the .mcpb extension gives), or the version is not the one in the URL;
  - fileSha256 is not 64 lower-case hex digits, or (with --mcpb) is not the SHA-256 of that file;
  - the file is not valid against the registry's JSON Schema (vendored in mcp/registry/server.schema.json). That
    needs the `jsonschema` package; --require-schema makes a missing package an error, as CI does.
Only the standard library is needed for everything else.

`smoke` is the test of a listing, after Rommel has published it: it asks the registry for NAME at VERSION, downloads
the .mcpb the entry points to, checks that its SHA-256 is the one in the entry, and (--run-server) unpacks it and
starts the server through tools/release/mcp/smoke-test.sh, so the listing is proved to install and answer, not just to
exist. --registry takes any URL urllib can read (the default is the official registry's API; a file:// URL is how
the tests give it a made-up answer).
"""
import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request
import zipfile

NAME = re.compile(r"^[a-zA-Z0-9.-]+/[a-zA-Z0-9._-]+$")
SHA = re.compile(r"^[a-f0-9]{64}$")
RELEASES = "https://github.com/UnBBayes/unbbayes/releases/download/"
VERSION = re.compile(r"^[0-9]+\.[0-9]+\.[0-9]+$")
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
TEMPLATE = os.path.join(ROOT, "mcp", "registry", "server.json")
SCHEMA = os.path.join(ROOT, "mcp", "registry", "server.schema.json")


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def problems(doc, mcpb=None, schema=None, require_schema=False):
    """The list of what is wrong with a server.json document (empty when it is good)."""
    out = []
    if not isinstance(doc, dict):
        return ["the document is not a JSON object"]
    for key in ("name", "description", "version"):
        if not isinstance(doc.get(key), str) or not doc[key]:
            out.append("missing %s" % key)
    name = doc.get("name") if isinstance(doc.get("name"), str) else ""
    if name and not NAME.match(name):
        out.append("name %r is not <namespace>/<server>" % name)
    desc = doc.get("description") if isinstance(doc.get("description"), str) else ""
    if len(desc) > 100:
        out.append("description is %d characters, the registry allows 100" % len(desc))
    version = doc.get("version") if isinstance(doc.get("version"), str) else ""
    if version and not VERSION.match(version):
        out.append("version %r is not <major>.<minor>.<patch>" % version)
    packages = doc.get("packages")
    if not isinstance(packages, list) or len(packages) != 1:
        out.append("expected exactly one package (the .mcpb)")
        packages = []
    for pkg in packages:
        if not isinstance(pkg, dict) or pkg.get("registryType") != "mcpb":
            out.append("the package is not registryType mcpb")
            continue
        ident = pkg.get("identifier") if isinstance(pkg.get("identifier"), str) else ""
        expect = "%smcp-v%s/" % (RELEASES, version)
        if not ident.startswith(expect) or not ident.endswith(".mcpb"):
            out.append("identifier %r is not %s<file>.mcpb" % (ident, expect))
        sha = pkg.get("fileSha256")
        if not isinstance(sha, str) or not SHA.match(sha):
            out.append("fileSha256 is not 64 lower-case hex digits")
        elif mcpb and sha != sha256(mcpb):
            out.append("fileSha256 %s is not the SHA-256 of %s (%s)" % (sha, mcpb, sha256(mcpb)))
        if (pkg.get("transport") or {}).get("type") != "stdio":
            out.append("the package transport is not stdio")
    if mcpb and not os.path.isfile(mcpb):
        out.append("no such file: %s" % mcpb)
    if schema:
        try:
            import jsonschema
        except ImportError:
            if require_schema:
                out.append("the jsonschema package is needed to check against the registry schema (pip install jsonschema)")
        else:
            with open(schema) as f:
                spec = json.load(f)
            for err in sorted(jsonschema.Draft7Validator(spec).iter_errors(doc), key=lambda e: list(e.path)):
                out.append("schema: %s: %s" % ("/".join(str(p) for p in err.path) or "(root)", err.message))
    return out


def generate(template, version, mcpb, asset=None):
    if not VERSION.match(version):
        sys.exit("registry.py: version must be <major>.<minor>.<patch>, got %r" % version)
    with open(template) as f:
        doc = json.load(f)
    pkg = doc["packages"][0]
    doc["version"] = version
    pkg["identifier"] = "%smcp-v%s/%s" % (RELEASES, version, asset or os.path.basename(mcpb))
    pkg["fileSha256"] = sha256(mcpb)
    return doc


REGISTRY = "https://registry.modelcontextprotocol.io/v0/servers"


def fetch(url, dest=None):
    """The body of a URL, or (with dest) the file it is saved to."""
    req = urllib.request.Request(url, headers={"User-Agent": "unbbayes-registry-smoke"})
    with urllib.request.urlopen(req, timeout=60) as r:
        if dest is None:
            return r.read()
        with open(dest, "wb") as f:
            for block in iter(lambda: r.read(1 << 20), b""):
                f.write(block)
    return dest


def listed(answer, name, version):
    """The server entries of the registry's answer that have this name and version (it nests them under "server")."""
    items = answer.get("servers", []) if isinstance(answer, dict) else []
    found = []
    for item in items:
        server = item.get("server", item) if isinstance(item, dict) else {}
        if server.get("name") == name and server.get("version") == version:
            found.append(server)
    return found


def smoke(name, version, registry=REGISTRY, run_server=False):
    """Checks a published listing; returns a list of problems (empty when it installs)."""
    url = registry
    if registry.startswith(("http://", "https://")):  # a file:// answer (the tests') takes no query on older Pythons
        url += ("&" if "?" in registry else "?") + urllib.parse.urlencode({"search": name, "limit": 100})
    try:
        answer = json.loads(fetch(url))
    except (OSError, ValueError) as e:
        return ["cannot read the registry at %s: %s" % (url, e)]
    found = listed(answer, name, version)
    if not found:
        return ["the registry has no %s %s" % (name, version)]
    pkgs = [p for p in found[0].get("packages", []) if p.get("registryType") == "mcpb"]
    if len(pkgs) != 1:
        return ["the listing has %d mcpb packages, expected 1" % len(pkgs)]
    entry = problems(dict(found[0]))
    if entry:
        return ["the listed entry is wrong: " + "; ".join(entry)]
    with tempfile.TemporaryDirectory() as work:
        mcpb = os.path.join(work, "listed.mcpb")
        try:
            fetch(pkgs[0]["identifier"], mcpb)
        except OSError as e:
            return ["cannot download %s: %s" % (pkgs[0]["identifier"], e)]
        if sha256(mcpb) != pkgs[0].get("fileSha256"):
            return ["the download's SHA-256 %s is not the listed %s" % (sha256(mcpb), pkgs[0].get("fileSha256"))]
        if run_server:
            unpacked = os.path.join(work, "unpacked")
            with zipfile.ZipFile(mcpb) as z:
                z.extractall(unpacked)
            launcher = os.path.join(unpacked, "server", "unbbayes-mcp")
            if os.path.exists(launcher):
                os.chmod(launcher, 0o755)
            r = subprocess.run([os.path.join(HERE, "smoke-test.sh"), os.path.join(unpacked, "server")],
                               capture_output=True, text=True)
            if r.returncode != 0:
                return ["the unpacked server failed smoke-test.sh: " + (r.stderr or r.stdout)[-600:]]
    return []


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = ap.add_subparsers(dest="cmd", required=True)
    g = sub.add_parser("generate")
    g.add_argument("--version", required=True)
    g.add_argument("--mcpb", required=True)
    g.add_argument("--asset", help="the file name the .mcpb has on the release, if not its name on disk")
    g.add_argument("--template", default=TEMPLATE)
    g.add_argument("--out")
    c = sub.add_parser("check")
    c.add_argument("file")
    c.add_argument("--mcpb")
    c.add_argument("--schema", default=SCHEMA)
    c.add_argument("--require-schema", action="store_true")
    m = sub.add_parser("smoke")
    m.add_argument("--name", required=True)
    m.add_argument("--version", required=True)
    m.add_argument("--registry", default=REGISTRY)
    m.add_argument("--run-server", action="store_true")
    args = ap.parse_args(argv)
    if args.cmd == "smoke":
        bad = smoke(args.name, args.version, args.registry, args.run_server)
        for line in bad:
            print("registry.py: smoke: %s" % line, file=sys.stderr)
        if not bad:
            print("registry.py: %s %s is listed, and its download matches the listed SHA-256" % (args.name, args.version))
        return 1 if bad else 0
    if args.cmd == "generate":
        text = json.dumps(generate(args.template, args.version, args.mcpb, args.asset), indent=2) + "\n"
        if args.out:
            with open(args.out, "w") as f:
                f.write(text)
        else:
            sys.stdout.write(text)
        return 0
    try:
        with open(args.file) as f:
            doc = json.load(f)
    except (OSError, ValueError) as e:
        print("registry.py: %s: %s" % (args.file, e), file=sys.stderr)
        return 1
    bad = problems(doc, args.mcpb, args.schema, args.require_schema)
    for line in bad:
        print("registry.py: %s: %s" % (args.file, line), file=sys.stderr)
    if not bad:
        print("registry.py: %s is good (version %s)" % (args.file, doc["version"]))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

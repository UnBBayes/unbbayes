# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Writes the catalogue that the web editor's "From the gallery or a URL" reads (issue #1800).

The editor is TypeScript and cannot import catalogue.py, so this script writes the same facts as JSON into
``web/client/src/gallery/catalogue.json``: the source's download URL with the SHA-256 of its .net.gz bytes and,
for a model whose file we may share (``catalogue.download()`` says ``yes``), the repository's copy with its own
SHA-256. ``tests/test_web_catalogue.py`` compares the two, so they cannot drift: after a change to catalogue.py
or to one of those files, run ``python3 -I tools/gallery/write_web_catalogue.py``.
"""
import hashlib
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import catalogue  # noqa: E402

ROOT = os.path.normpath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(ROOT, "web", "client", "src", "gallery", "catalogue.json")


def licence(model_id):
    """``own`` (UnBBayes's file, LGPL), ``permitted`` (the author's permission) or ``not-stated``."""
    if model_id in catalogue.OWN_COPIES:
        return "own"
    return "permitted" if catalogue.ship(model_id) else "not-stated"


def copy(model_id):
    """The repository's copy and its SHA-256 when we may share the file, else ``None``."""
    record = catalogue.download(model_id)
    if record["download"] != "yes":
        return None
    with open(os.path.join(ROOT, record["file"]), "rb") as f:
        return {"file": record["file"], "sha256": hashlib.sha256(f.read()).hexdigest()}


def source_page(model_id):
    """Where the file that opens comes from: our own examples' source is this repository, not bnlearn's version."""
    if licence(model_id) == "own":
        return "https://github.com/UnBBayes/unbbayes/blob/main/" + catalogue.OWN_COPIES[model_id]["file"]
    return catalogue.source_page(model_id)


def entries():
    out = []
    for model_id, m in catalogue.MODELS.items():
        authors, year = catalogue.model_by(model_id)
        out.append({
            "id": model_id,
            "title": m["title"],
            "nodes": m["nodes"],
            "authors": authors,
            "year": year,
            "citation": m["citation"],
            "doi": m["doi"],
            "sourcePage": source_page(model_id),
            "url": catalogue.url(model_id),
            "sha256": m["sha256"],
            "sha256Unpacked": m.get("sha256_unpacked"),
            "licence": licence(model_id),
            "copy": copy(model_id),
            # how the file differs from the source's or the original, {"en": ..., "pt": ...}; None when it does not
            "differs": catalogue.OWN_COPIES.get(model_id, m).get("differs"),
        })
    return out


def text():
    return json.dumps(entries(), indent=1, ensure_ascii=False) + "\n"


def main():
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write(text())
    print("wrote", OUT)


if __name__ == "__main__":
    main()

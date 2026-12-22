# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Writes the catalogue the desktop's File > Open from Gallery reads (issue #1801).

The desktop is Java and cannot import catalogue.py, so this script writes the same facts (download URL,
pinned SHA-256 of the .net.gz bytes, citation, licence, size) as JSON into
``src/main/resources/unbbayes/gallery/catalogue.json``. A test in the core compares the two, so they cannot
drift: after changing catalogue.py, run ``python3 -I tools/gallery/write_java_catalogue.py``.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import catalogue  # noqa: E402

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources",
                   "unbbayes", "gallery", "catalogue.json")


def entries():
    out = []
    for model_id, m in catalogue.MODELS.items():
        own = catalogue.OWN_COPIES.get(model_id)
        lic = catalogue.licence(model_id)
        out.append({
            "id": model_id,
            "title": m["title"],
            "url": catalogue.url(model_id),
            "sha256": m["sha256"],
            "nodes": m["nodes"],
            "arcs": m["arcs"],
            "citation": m["citation"],
            "doi": m["doi"],
            "modelBy": own["model_by"] if own else None,
            "source": "bnlearn repository",
            "sourcePage": catalogue.BNLEARN_BASE + model_id + "/",
            # what the gallery may say about the licence: UnBBayes's own file, or the bnlearn files' state
            "licence": "UnBBayes's own file, LGPL" if own else lic["files"],
            "licenceEvidence": lic["evidence"],
            "licencePages": lic["pages"],
            "note": m.get("note"),
        })
    return out


def main():
    path = os.path.normpath(OUT)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps({"format": "unbbayes-gallery-catalogue", "version": 1, "models": entries()}, indent=1,
                      ensure_ascii=False, sort_keys=False) + "\n"
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("wrote", path)


if __name__ == "__main__":
    main()

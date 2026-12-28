# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Writes the catalogue the desktop's File > Open from Gallery reads (issue #1801).

The desktop is Java and cannot import catalogue.py, so this script writes the same facts (download URL,
pinned SHA-256 of the .net.gz bytes, citation, licence, size) as JSON into
``src/main/resources/unbbayes/gallery/catalogue.json``. A test in the core compares the two, so they cannot
drift: after changing catalogue.py, run ``python3 -I tools/gallery/write_java_catalogue.py``.
"""
import hashlib
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import catalogue  # noqa: E402
import catalogue_bnma as bnma  # noqa: E402

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
#: The commit of our repository from which the desktop downloads the converted copies of the BNMA models (#4141). It is
#: fixed, so a version of UnBBayes that is out keeps finding the bytes of its pin when a copy changes on main.
COPIES_COMMIT = "d6ed61e7d6e3c49684da6bde154fed3189e47d5e"
COPIES_URL = "https://raw.githubusercontent.com/UnBBayes/unbbayes/%s/examples/gallery/bnma/" % COPIES_COMMIT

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
            "authors": catalogue.model_by(model_id)[0],
            "source": "bnlearn repository",
            "sourcePage": catalogue.BNLEARN_BASE + model_id + "/",
            # what the gallery may say about the licence: UnBBayes's own file, or the bnlearn files' state
            "licence": "UnBBayes's own file, LGPL" if own else lic["files"],
            "licenceEvidence": lic["evidence"],
            "licencePages": lic["pages"],
            "note": m.get("note"),
        })
    # one list, by name (the Product designer on #4141)
    return sorted(out + bnma_entries(), key=lambda e: e["title"].lower())


def bnma_entries():
    """The models from the BNMA repository: our converted copies, because only their answers were checked."""
    out = []
    for model_id, e in bnma.entries(ROOT).items():
        name, about, about_pt = bnma.SHOWN[model_id]
        note, note_pt = bnma.NOTES.get(model_id, (None, None))
        notice = e["notice"]
        with open(os.path.join(ROOT, "examples", "gallery", "bnma", e["file"]), "rb") as f:
            sha256 = hashlib.sha256(f.read()).hexdigest()
        out.append({
            "id": model_id,
            "title": name,
            "originalTitle": e["title"] if e["title"] != name else None,
            "about": about,
            "aboutPt": about_pt,
            "url": COPIES_URL + e["file"],
            "sha256": sha256,
            "nodes": e["nodes"],
            "arcs": e["arcs"],
            "decisions": e["decisions"],
            "citation": e["citation"],
            "doi": e["doi"],
            "modelBy": notice["authors"],
            "authors": notice["authors"],
            "source": "BNMA repository",
            "sourcePage": bnma.page(model_id),
            "licence": "%s 3.0, %s" % (bnma.LICENCE["name"], bnma.LICENCE["url"]),
            "licenceEvidence": "version " + bnma.LICENCE["version"],
            "licencePages": None,
            "changes": notice["changes"],
            "terms": notice["warranty"] + " " + notice["endorsement"],
            "note": note,
            "notePt": note_pt,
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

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
import catalogue_bnma as bnma  # noqa: E402

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
#: The commit of our repository from which the desktop downloads the converted copies of the BNMA models (#4141). It is
#: fixed, so a version of UnBBayes that is out keeps finding the bytes of its pin when a copy changes on main.
COPIES_COMMIT = "3f18ede48951241aafaaf42836571282799514e0"
#: The SHA-256 of each copy at that commit. The address and the pin have to change together: when a copy changes, merge it
#: first, then write the new commit and its checksums here. tests/test_java_catalogue.py fails until both are done.
COPIES_SHA256 = {
    "brown-trout": "0949c8316fb9fd5039012f273241d4e6c4db3ef2f84bb766570d6125e6fca56e",
    "cancer": "e7b39c45a98d6873e1e5ff76c4cc40070ef7e778564d3fb553df5243da092081",
    "car-net-camml": "b15a62a6248fc1c3c05f3526370c636cc296a3997ba2df0697ac0712f1899e3f",
    "go-surfing": "a017d81c3bcf494879d3fe320a547f7cb0bc6f86e8f22da643bb8c330817778e",
    "iris": "6bc9fffb21c8dde23b621574258b0a8bc8c552e5421473ec641674e19c6d1690",
    "koalas": "6e42bf04ede8361ee0c1588c99886a81cdf085b3cada460561a0355cdda372ab",
    "lady-tasting-tea": "29a76f9650b470367a15f6fc5eba60f69523f03afee1be5fe5c6cb6b6e2f2b1b",
    "monty-hall": "dd3016b20cfe2c607f79a23b92bc123b1b431e4c4fe61f386152af660bc27f98",
    "motion": "b23d600947f61bcb88565181760316f737086d744889cba2b525eca7b1599368",
    "native-fish": "a72e016a0413725f9ccded37b3c01a522873fd66c20a4d83224e93cea689e756",
    "phytophthora": "6b0b178bb199571b2a841e4f5a99f09a3433aeddf9bcffedd62fbcd99ec196ab",
    "popperian-language": "d7bd99f4b8c50bd605eb9df32e6dee3c92633b83de9dc6135f770be5ceb02217",
    "rail-maintenance": "2686507f717f04ed6e3a0946c4153cb8c5548d8cb78c925262f1331d2a28820f",
    "revolver": "09a380d5345079bfb9577e0b7483ba7007bc972fba854d82a995fbe3c63cb218",
    "steroid-use": "d04745b0aa5b97413eddd176645c7fead42731fd2ef605c60dd1e2c2c0649194",
    "waterhole-fence": "3618ba5b4182ad957e05a3092d6e8d736080b18dc12db770d76e2f5507e23d3e",
}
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
        out.append({
            "id": model_id,
            "title": name,
            "originalTitle": e["title"] if e["title"] != name else None,
            "about": about,
            "aboutPt": about_pt,
            "url": COPIES_URL + e["file"],
            "sha256": COPIES_SHA256[model_id],
            "nodes": e["nodes"],
            "arcs": e["arcs"],
            "decisions": e["decisions"],
            "citation": bnma.cite(model_id),
            "doi": None,  # it is in the citation, the model's and the paper's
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

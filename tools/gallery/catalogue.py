# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The bnlearn networks the gallery importer knows (issue #1317; the list is docs/gallery/list.md, #1316).

Each entry pins the file it expects: the download's URL on the bnlearn repository and the
SHA-256 of the ``.net.gz`` bytes, checked on 2026-12-13. If bnlearn changes a file, the import
stops with a mismatch instead of quietly bringing in different numbers. Re-check the source and
the licence, then update the hash here in a reviewed change.

``reference`` is what goes into each table's provenance (``source: literature``). It is the
DOI where one exists (``doi:...``), otherwise the citation. ``licence`` records what the
source says and where; ``ship`` says whether the gallery may redistribute the converted file.
``ship`` is False for every bnlearn network until the open question in docs/gallery/list.md is
settled.

Only networks that UnBBayes can open and query today are listed, so the importer never writes
a file the gallery cannot run. Pathfinder (the core's NET reader rejects ``0.000e+00``) and
Barley (over the 20M clique-entry query limit) are left out until that changes.
"""

BNLEARN_BASE = "https://www.bnlearn.com/bnrepository/"

#: The repository-wide licence statement, quoted from the footer of every bnlearn page.
BNLEARN_LICENCE = {
    "files": "not stated",
    "pages": "CC BY-SA 3.0 (page footer: 'The contents of this page are licensed under the "
    "Creative Commons Attribution-Share Alike License')",
    "evidence": BNLEARN_BASE,
    "checked": "2026-12-13",
}

#: The release-wide decision: nothing from bnlearn is redistributed. Rommel (2026-12-13): ship
#: only what a licence clearly allows, and the files' licence is not stated (docs/gallery/list.md,
#: open question 1). Should a licence ever allow it, note that if the
#: CC BY-SA 3.0 footer is taken to cover the files, shipping binds both its terms: attribution
#: (the citation and the bnlearn source in every entry) and share-alike (the converted files
#: stay under CC BY-SA 3.0).
BNLEARN_SHIP = False

MODELS = {
    "asia": {
        "title": "Asia (chest clinic)",
        "sha256": "6a33b310ba39f7ea237bd4430ce1da423bb83446bc25e0ae32b168ba025f3008",
        "citation": "S. L. Lauritzen, D. J. Spiegelhalter. Local computations with probabilities on "
        "graphical structures and their application to expert systems. JRSS B 50(2), 1988.",
        "doi": "10.1111/j.2517-6161.1988.tb01721.x",
        "nodes": 8,
        "arcs": 8,
    },
    "sachs": {
        "title": "Sachs protein signalling",
        "sha256": "3aa4b51d4ac5dc402a0ae4a5bc081136305dc68d93c522334f6abe5ececb2f1d",
        "citation": "K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger, G. P. Nolan. Causal "
        "protein-signaling networks derived from multiparameter single-cell data. Science 308, 2005.",
        "doi": "10.1126/science.1105809",
        "nodes": 11,
        "arcs": 17,
    },
    "child": {
        "title": "CHILD",
        "sha256": "4697e600b0099bef5f2e554052c15ed2d1e289300f31e54cfad162d556a095ea",
        "citation": "D. J. Spiegelhalter, R. G. Cowell. Learning in probabilistic expert systems. "
        "Bayesian Statistics 4, Clarendon Press, 1992.",
        "doi": None,
        "nodes": 20,
        "arcs": 25,
    },
    "alarm": {
        "title": "ALARM",
        "sha256": "bb4f862efaee9ee0d979066ee043353c4426d5f2cf665faee5722fb866efb5f6",
        "citation": "I. A. Beinlich, H. J. Suermondt, R. M. Chavez, G. F. Cooper. The ALARM "
        "monitoring system: a case study with two probabilistic inference techniques for belief "
        "networks. AIME 1989, Springer.",
        "doi": "10.1007/978-3-642-93437-7_28",
        "nodes": 37,
        "arcs": 46,
    },
    "insurance": {
        "title": "Insurance",
        "sha256": "f2904bc5db503397e99d64b46f2935a6a817c377ccd4b9d4946272a132f50c73",
        "citation": "J. Binder, D. Koller, S. Russell, K. Kanazawa. Adaptive probabilistic "
        "networks with hidden variables. Machine Learning 29, 1997.",
        "doi": "10.1023/A:1007421730016",
        "nodes": 27,
        "arcs": 52,
    },
    "water": {
        "title": "Water (wastewater treatment)",
        "sha256": "a301f1f8b0b775da656adfcb35a4f57eef6f72185118f26942c0c8111b93a478",
        "citation": "F. V. Jensen, U. Kjaerulff, K. G. Olesen, J. Pedersen. Et forprojekt til et "
        "ekspertsystem for drift af spildevandsrensning. Technical report, Judex Datasystemer, "
        "Aalborg, 1989.",
        "doi": None,
        "nodes": 32,
        "arcs": 66,
    },
    "mildew": {
        "title": "Mildew (MIDAS)",
        "sha256": "740e0286f09da3b9e450d0bdce07202fb4281560e80c1d683f960ca555ef6b24",
        "citation": "A. L. Jensen, F. V. Jensen. MIDAS: an influence diagram for management of "
        "mildew in winter wheat. UAI 1996.",
        "doi": None,
        "nodes": 35,
        "arcs": 46,
    },
    "hailfinder": {
        "title": "Hailfinder",
        "sha256": "59d8b0a70b2f2d69e4ab1a427988fd4e838e1d705c35cd4d444cbffaad27cff7",
        "citation": "B. Abramson, J. Brown, W. Edwards, A. Murphy, R. L. Winkler. Hailfinder: a "
        "Bayesian system for forecasting severe weather. Int. J. Forecasting 12(1), 1996.",
        "doi": "10.1016/0169-2070(95)00664-8",
        "nodes": 56,
        "arcs": 66,
    },
    "andes": {
        "title": "ANDES (physics tutoring student model)",
        "sha256": "4533d3a9a7a699bf7993b17e43c186f08b8071cba5287164134953fbdff227e6",
        "citation": "C. Conati, A. S. Gertner, K. VanLehn, M. J. Druzdzel. On-line student modeling "
        "for coached problem solving using Bayesian networks. User Modeling (UM97), Springer, 1997.",
        "doi": "10.1007/978-3-7091-2670-7_24",
        "nodes": 223,
        "arcs": 338,
    },
    "hepar2": {
        "title": "HEPAR II",
        "sha256": "2344681cccaf6f0de2ee5ca6627c890c2012cf83f71dbe41d98acd262e339641",
        "citation": "A. Onisko. Probabilistic Causal Models in Medicine: Application to Diagnosis "
        "of Liver Disorders. PhD thesis, Polish Academy of Sciences, 2003.",
        "doi": None,
        "nodes": 70,
        "arcs": 123,
    },
}


def url(model_id):
    """The bnlearn download URL of a model's gzipped Hugin .net file."""
    return "%s%s/%s.net.gz" % (BNLEARN_BASE, model_id, model_id)


def reference(model_id):
    """The provenance reference for a model's tables: the DOI if there is one, else the citation.

    Both name the bnlearn copy too, so a reader can find the exact file the numbers came from.
    """
    m = MODELS[model_id]
    cite = "doi:" + m["doi"] if m["doi"] else m["citation"]
    return "%s (via the bnlearn repository, %s)" % (cite, url(model_id))

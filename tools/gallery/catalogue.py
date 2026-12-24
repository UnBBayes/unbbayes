# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The bnlearn networks the gallery importer knows (issue #1317; the list is docs/gallery/list.md, #1316).

Each entry pins the file it expects: the download's URL on the bnlearn repository and the
SHA-256 of the ``.net.gz`` bytes, checked on 2026-12-13. If bnlearn changes a file, the import
stops with a mismatch instead of quietly bringing in different numbers. Re-check the source and
the licence, then update the hash here in a reviewed change.

``reference`` is what goes into each table's provenance (``source: literature``). It is the
DOI where one exists (``doi:...``), otherwise the citation. ``licence`` records what the
source says and where; ``ship`` says whether the gallery may redistribute the converted file.
Since #1894 five networks are bundled (``SHIPPED``): Prof. Marco Scutari, bnlearn's author, gave
permission to redistribute the network files (permission from M. Scutari by email, 14 Dec 2026).
The others stay linked and imported only locally, until they are listed for the gallery too.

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

#: The permission that lets the gallery redistribute bnlearn's network files (#1894). The email
#: itself stays private; it is cited only like this.
BNLEARN_PERMISSION = {
    "files": "redistribution permitted",
    "evidence": "permission from M. Scutari by email, 14 Dec 2026",
    "pages": BNLEARN_LICENCE["pages"],
    "checked": "2026-12-15",
}

#: The networks the gallery bundles, in examples/gallery/bnlearn/ (#1894). The Learning benchmark
#: (#1895) loads the same copies.
SHIPPED = ("sachs", "child", "insurance", "hailfinder", "win95pts")

#: UnBBayes's own copies of two classic networks (#1798). They are UnBBayes files, in the repository
#: since the dates below and shipped with every release under the LGPL, so the gallery may offer them
#: for download. They are not bnlearn's copies; the catalogue entries keep pointing at bnlearn for the
#: provenance of the numbers.
OWN_COPIES = {
    "asia": {"file": "examples/bn/net/asia.net", "since": "2009-09-14", "commit": "fbfd006f7",
             "model_by": "Lauritzen and Spiegelhalter (1988)"},
    "alarm": {"file": "examples/bn/net/alarm.net", "since": "2002-04-13", "commit": "b0015555a",
              "model_by": "Beinlich et al. (1989)",
              # Our ALARM's numbers are not bnlearn's: 25 of its 37 prior marginals differ (checked 2026-12-22,
              # #1799 review). The gallery entry and CREDITS.txt say so, since Source links to bnlearn's copy.
              "differs": {
                  "en": "This file is UnBBayes's own version: its probabilities differ from bnlearn's copy "
                  "(for example, Disconnect is 0.05 here and 0.10 there), so results won't match bnlearn's file.",
                  "pt": "Este arquivo é a versão do próprio UnBBayes: as probabilidades dele são diferentes das da "
                  "cópia do bnlearn (por exemplo, Disconnect é 0,05 aqui e 0,10 lá), então os resultados não vão "
                  "coincidir com os do arquivo do bnlearn.",
              }},
}

#: When the download evidence below was last checked (#1798).
DOWNLOAD_CHECKED = "2026-12-15"

#: The HUJI Bayesian network repository (Gal Elidan), where most of bnlearn's parameters come from.
HUJI_BASE = "https://www.cs.huji.ac.il/w~galel/Repository/"

#: ``sha256`` pins the source's .net.gz. A model that we only link to has ``sha256_unpacked`` too, the .net inside it:
#: some browsers unpack a .gz while downloading it, and the web editor checks the file that the user picks (#1800).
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
        # Not in HUJI: bnlearn re-learned its parameters from the paper's data.
        "parameters_from": "re-learned by bnlearn from the data of Sachs et al. (2005), Science 308:523-529",
    },
    "child": {
        "title": "CHILD",
        "sha256": "4697e600b0099bef5f2e554052c15ed2d1e289300f31e54cfad162d556a095ea",
        "citation": "D. J. Spiegelhalter, R. G. Cowell. Learning in probabilistic expert systems. "
        "Bayesian Statistics 4, Clarendon Press, 1992.",
        "doi": None,
        "nodes": 20,
        "arcs": 25,
        "parameters_from": "Spiegelhalter and Cowell (1992), via bnlearn; CHILD is not in the HUJI repository",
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
        "huji": HUJI_BASE + "Datasets/insurance/insurance.htm",
        "parameters_from": "the HUJI repository (developed by Doug Edwards; contributed by John Binder)",
        # tools/gallery/crosscheck_huji.py against HUJI's insurance.net, 2026-12-15.
        "huji_check": "same structure and tables, except one row of OtherCarCost (largest difference "
        "3.4e-5): HUJI's row sums to 1.000035, and bnlearn's copy is renormalised to 1",
    },
    "water": {
        "title": "Water (wastewater treatment)",
        "sha256": "a301f1f8b0b775da656adfcb35a4f57eef6f72185118f26942c0c8111b93a478",
        "sha256_unpacked": "db44bffe650676a2231c04f213ce05251e43c614bfdd67094d45ab9f1cc59192",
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
        "sha256_unpacked": "fdafa1739216b71651cc7328f603f9b0494631bf35cc26f943f120ee92333610",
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
        "huji": HUJI_BASE + "Datasets/hailfinder/hailfinder.htm",
        "parameters_from": "the HUJI repository (reference: the Hailfinder project, University of Pittsburgh)",
        "huji_check": "same structure and tables (largest difference 0)",
    },
    "win95pts": {
        "title": "Win95pts (printer troubleshooting)",
        "sha256": "c28f838774615a28a8f814343d6559aa4546b6d3e4797abe08fd077317841604",
        "citation": "An expert system for printer troubleshooting in Windows 95 (Microsoft Research), "
        "contributed by J. Breese to the HUJI Bayesian network repository.",
        "doi": None,
        "nodes": 76,
        "arcs": 112,
        "huji": HUJI_BASE + "Datasets/win95pts/win95pts.htm",
        "parameters_from": "the HUJI repository (contributed by Jack Breese)",
        "huji_check": "same structure, but 269 of 574 table rows differ in 22 variables: 238 rows are "
        "uniform (0.5, 0.5) in bnlearn's copy where HUJI's original has values, and 31 rows lack "
        "the original's leak factor (for example 0.1 for 0.099). The gallery bundles bnlearn's "
        "copy, the one learning benchmarks use",
        # #1976 (Rommel 2026-12-15: use HUJI's original only if its licence allows it). HUJI states no licence,
        # so bnlearn's copy stays, and this note travels with every table and the gallery entry.
        "note": "bnlearn's copy, not HUJI's original: it differs in 269 of 574 table rows (238 uniform "
        "where HUJI has values, 31 without HUJI's leak factor). Shipped with M. Scutari's permission to "
        "bundle bnlearn's files (#1894), because structure-learning work uses this copy; HUJI's original "
        "states no licence (#1976)",
        # the same in one line for the web editor's dialog (#1800)
        "differs": {
            "en": "This copy comes from bnlearn. It differs from the original model in 269 of 574 table rows: "
            "in 238 of them, every state has the same probability.",
            "pt": "Esta cópia vem do bnlearn. Ela difere do modelo original em 269 das 574 linhas das tabelas: "
            "em 238 delas, todos os estados têm a mesma probabilidade.",
        },
    },
    "andes": {
        "title": "ANDES (physics tutoring student model)",
        "sha256": "4533d3a9a7a699bf7993b17e43c186f08b8071cba5287164134953fbdff227e6",
        "sha256_unpacked": "7283a907800c413a99dd76059984023e984545925670b191ede91e5717d870d9",
        "citation": "C. Conati, A. S. Gertner, K. VanLehn, M. J. Druzdzel. On-line student modeling "
        "for coached problem solving using Bayesian networks. User Modeling (UM97), Springer, 1997.",
        "doi": "10.1007/978-3-7091-2670-7_24",
        "nodes": 223,
        "arcs": 338,
    },
    "hepar2": {
        "title": "HEPAR II",
        "sha256": "2344681cccaf6f0de2ee5ca6627c890c2012cf83f71dbe41d98acd262e339641",
        "sha256_unpacked": "bb9daaeee8bb5867f088ae9b24b8907da5b7832ebf038f2a06a6106509d26ebd",
        "citation": "A. Onisko. Probabilistic Causal Models in Medicine: Application to Diagnosis "
        "of Liver Disorders. PhD thesis, Polish Academy of Sciences, 2003.",
        "doi": None,
        "nodes": 70,
        "arcs": 123,
    },
}


#: The bnlearn page of each model, by the size class bnlearn files it under (``discrete-<size>.html``). The
#: gallery's "Source" link opens it (Rommel's request in #1803: a source link on every entry, #1799).
BNLEARN_PAGE = {
    "asia": "small", "sachs": "small",
    "child": "medium", "alarm": "medium", "insurance": "medium", "water": "medium", "mildew": "medium",
    "win95pts": "medium",
    "hailfinder": "large", "hepar2": "large",
    "andes": "verylarge",
}

#: Who made each model and when, for the gallery's credit line "Model by <authors> (<year>)" (#1799). The
#: authors are the first citation's; ``None`` for the year means the model has no dated paper.
MODEL_BY = {
    "asia": ("S. L. Lauritzen and D. J. Spiegelhalter", 1988),
    "sachs": ("K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger and G. P. Nolan", 2005),
    "child": ("D. J. Spiegelhalter and R. G. Cowell", 1992),
    "alarm": ("I. A. Beinlich, H. J. Suermondt, R. M. Chavez and G. F. Cooper", 1989),
    "insurance": ("J. Binder, D. Koller, S. Russell and K. Kanazawa", 1997),
    "water": ("F. V. Jensen, U. Kjaerulff, K. G. Olesen and J. Pedersen", 1989),
    "mildew": ("A. L. Jensen and F. V. Jensen", 1996),
    "hailfinder": ("B. Abramson, J. Brown, W. Edwards, A. Murphy and R. L. Winkler", 1996),
    "win95pts": ("J. Breese (Microsoft Research)", None),
    "andes": ("C. Conati, A. S. Gertner, K. VanLehn and M. J. Druzdzel", 1997),
    "hepar2": ("A. Onisko", 2003),
}


def source_page(model_id):
    """The page where the model is published (its bnlearn entry), for the gallery's "Source" link (#1803)."""
    return "%sdiscrete-%s.html#%s" % (BNLEARN_BASE, BNLEARN_PAGE[model_id], model_id)


def model_by(model_id):
    """``(authors, year)`` of the model, for its credit line; ``year`` is ``None`` when there is no paper."""
    return MODEL_BY[model_id]


def ship(model_id):
    """True when the gallery bundles the model (#1894)."""
    return model_id in SHIPPED


def licence(model_id):
    """The licence record for a model: the permission for a bundled one, else the footer reading."""
    return dict(BNLEARN_PERMISSION if ship(model_id) else BNLEARN_LICENCE)


def attribution(model_id):
    """Where a model comes from, for its gallery entry: bnlearn, HUJI where it applies, the paper."""
    m = MODELS[model_id]
    out = {"file": url(model_id), "repository": BNLEARN_BASE}
    if m.get("huji"):
        out["parameters"] = m["huji"]
    if m.get("parameters_from"):
        out["parameters_from"] = m["parameters_from"]
    out["paper"] = m["citation"]
    if m.get("huji_check"):
        out["huji_check"] = m["huji_check"]
    if m.get("note"):
        out["note"] = m["note"]
    return out


def url(model_id):
    """The bnlearn download URL of a model's gzipped Hugin .net file."""
    return "%s%s/%s.net.gz" % (BNLEARN_BASE, model_id, model_id)


def reference(model_id):
    """The provenance reference for a model's tables: the DOI if there is one, else the citation.

    Both name the bnlearn copy too, so a reader can find the exact file the numbers came from.
    """
    m = MODELS[model_id]
    cite = "doi:" + m["doi"] if m["doi"] else m["citation"]
    ref = "%s (via the bnlearn repository, %s)" % (cite, url(model_id))
    # A model whose copy differs from its original carries the note in every table's provenance (#1976).
    return ref + ". Note: " + m["note"] if m.get("note") else ref


def download(model_id):
    """Whether the gallery may redistribute the model's file for download, and the evidence (#1798).

    Returns a dict with ``download`` (``"yes"`` or ``"no"``), ``evidence`` (why, with the URL or the
    record it rests on), ``checked`` (the date the evidence was checked) and, for a ``yes``, ``file``:
    the repository path of the copy that is offered. A ``yes`` is either UnBBayes's own file
    (``OWN_COPIES``) or a bundled bnlearn copy (``SHIPPED``, Scutari's permission, #1894). Every other
    model is ``no``: it is linked, and its file is not in the repository.
    """
    MODELS[model_id]  # an unknown id is a KeyError, not a silent "no"
    if model_id in OWN_COPIES:
        own = OWN_COPIES[model_id]
        return {
            "download": "yes",
            "file": own["file"],
            # the model's authors are credited: the file is ours, the model is theirs
            "evidence": "UnBBayes's own file of the model by %s, in the repository since %s (commit %s) "
            "and released with UnBBayes under the GNU LGPL" % (own["model_by"], own["since"], own["commit"]),
            "checked": DOWNLOAD_CHECKED,
        }
    if ship(model_id):
        return {
            "download": "yes",
            "file": "examples/gallery/bnlearn/%s.net" % model_id,
            "evidence": "bnlearn's copy, bundled with %s (#1894)" % BNLEARN_PERMISSION["evidence"],
            "checked": DOWNLOAD_CHECKED,
        }
    return {
        "download": "no",
        "evidence": "linked to %s; the file is not bundled (bnlearn states no licence for its files; "
        "M. Scutari's permission, #1894, covers it once the model is picked for the gallery)" % url(model_id),
        "checked": DOWNLOAD_CHECKED,
    }


def download_problems(record):
    """What is missing from a download record, as a list of messages; empty when it is complete.

    A ``yes`` must name its evidence, the date it was checked and the file it offers (#1798).
    """
    problems = []
    if record.get("download") not in ("yes", "no"):
        problems.append("download must be 'yes' or 'no', not %r" % (record.get("download"),))
    if not (record.get("evidence") or "").strip():
        problems.append("no evidence")
    checked = record.get("checked") or ""
    if not (len(checked) == 10 and checked[4] == "-" and checked[7] == "-" and checked.replace("-", "").isdigit()):
        problems.append("checked must be a YYYY-MM-DD date, not %r" % (checked,))
    if record.get("download") == "yes" and not record.get("file"):
        problems.append("a 'yes' must name the file it offers")
    return problems

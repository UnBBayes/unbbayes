"""Write the synthetic fixtures in tests/fixtures/: ``uv run python tests/make_fixtures.py``.

Each fixture imitates the *shape* of one of the evaluation plan's real databases (UW-CSE, Mutagenesis, Hepatitis,
Financial): its tables, primary keys, foreign keys and kinds of column, from public descriptions of those schemas, not
checked against the real files. The rows are random and tiny. They exist so that the loaders, the preprocessing
rules and the row counts are tested without downloading anything. Edit this script, rerun it, commit the output;
a test fails if the committed files and the script disagree.
"""

import csv
import json
import shutil
import sys
from pathlib import Path

import numpy as np

OUT = Path(__file__).with_name("fixtures")


def _pick(rng, values, n, weights=None):
    return [values[i] for i in rng.choice(len(values), size=n, p=weights)]


def _num(rng, n, lo, hi, missing=0.0):
    """Two-decimal numbers as text; a share of them blank (a missing value)."""
    return ["" if rng.random() < missing else f"{rng.uniform(lo, hi):.2f}" for _ in range(n)]


def _ids(prefix, n):
    return [f"{prefix}{i + 1}" for i in range(n)]


def _fk(rng, targets, n):
    return [targets[i] for i in rng.integers(0, len(targets), size=n)]


def uw_cse(rng):
    persons, courses = _ids("p", 40), _ids("c", 12)
    person = {
        "p_id": persons,
        "professor": _pick(rng, ["0", "1"], 40, [0.8, 0.2]),
        "student": _pick(rng, ["0", "1"], 40, [0.2, 0.8]),
        "hasPosition": _pick(rng, ["0", "Faculty", "Faculty_adj", "Faculty_aff", "Faculty_eme"], 40),
        "inPhase": _pick(rng, ["0", "Pre_Quals", "Post_Quals", "Post_Generals"], 40),
        "yearsInProgram": _pick(rng, ["0", "Year_1", "Year_2", "Year_3", "Year_4", ""], 40),
        "note": ["synthetic row" for _ in range(40)],  # constant column: dropped
        "name": [f"person-{x}" for x in rng.permutation(40)],  # a different string in every row: an identifier
    }
    course = {"course_id": courses, "courseLevel": _pick(rng, ["Level_100", "Level_300", "Level_400", "Level_500"], 12)}
    advised = {"p_id": _fk(rng, persons, 25), "p_id_dummy": _fk(rng, persons, 25)}
    taught = {"course_id": _fk(rng, courses, 15), "p_id": _fk(rng, persons, 15)}
    spec = {
        "name": "uw-cse-like",
        "tables": {
            "person": {"primary_key": ["p_id"], "columns": {}},
            "course": {"primary_key": ["course_id"]},
            "advisedBy": {},
            "taughtBy": {},
        },
        "foreign_keys": [
            {"table": "advisedBy", "columns": ["p_id"], "references": "person"},
            {"table": "advisedBy", "columns": ["p_id_dummy"], "references": "person"},
            {"table": "taughtBy", "columns": ["course_id"], "references": "course"},
            {"table": "taughtBy", "columns": ["p_id"], "references": "person"},
        ],
    }
    return spec, {"person": person, "course": course, "advisedBy": advised, "taughtBy": taught}


def mutagenesis(rng):
    mols, atoms = _ids("d", 20), _ids("a", 120)
    molecule = {
        "molecule_id": mols,
        "logp": _num(rng, 20, -1, 6),
        "lumo": _num(rng, 20, -4, 0, missing=0.1),
        "ind1": _pick(rng, ["0", "1"], 20),
        "inda": _pick(rng, ["0", "1"], 20),
        "mutagenic": _pick(rng, ["yes", "no"], 20),
        "comment": [f"synthetic free text describing molecule {x} in more than forty characters" for x in range(20)],
    }
    atom = {
        "atom_id": atoms,
        "molecule_id": _fk(rng, mols, 120),
        "element": _pick(
            rng, ["c", "h", "o", "n", "f", "cl", "br", "i"], 120, [0.4, 0.3, 0.1, 0.1, 0.04, 0.03, 0.02, 0.01]
        ),
        "type": [str(i) for i in rng.integers(1, 41, size=120)],  # an atom-type code: categorical, declared
        "charge": _num(rng, 120, -0.8, 0.8),
    }
    bond = {
        "bond_id": _ids("b", 130),
        "atom1_id": _fk(rng, atoms, 130),
        "atom2_id": _fk(rng, atoms, 130),
        "type": _pick(rng, ["1", "2", "3", "7"], 130),
    }
    spec = {
        "name": "mutagenesis-like",
        "tables": {
            "molecule": {"primary_key": ["molecule_id"]},
            "atom": {"primary_key": ["atom_id"], "columns": {"type": "categorical"}},
            "bond": {"primary_key": ["bond_id"]},
        },
        "foreign_keys": [
            {"table": "atom", "columns": ["molecule_id"], "references": "molecule"},
            {"table": "bond", "columns": ["atom1_id"], "references": "atom"},
            {"table": "bond", "columns": ["atom2_id"], "references": "atom"},
        ],
    }
    return spec, {"molecule": molecule, "atom": atom, "bond": bond}


def hepatitis(rng):
    m, b, i_, a = _ids("m", 30), _ids("b", 25), _ids("i", 40), _ids("a", 20)
    dispat = {
        "m_id": m,
        "sex": _pick(rng, ["M", "F"], 30),
        "age": [str(x) for x in rng.integers(20, 80, size=30)],
        "Type": _pick(rng, ["B", "C"], 30),
    }
    bio = {
        "b_id": b,
        "fibros": _pick(rng, ["0", "1", "2", "3", "4", "?"], 25),
        "activity": _pick(rng, ["0", "1", "2", "3"], 25),
    }
    indis = {
        "in_id": i_,
        "got": _num(rng, 40, 10, 400, 0.15),
        "gpt": _num(rng, 40, 10, 500, 0.15),
        "alb": _num(rng, 40, 2, 6, 0.2),
        "tbil": _num(rng, 40, 0.2, 3, 0.2),
    }
    inf = {"a_id": a, "dur": [str(x) for x in rng.integers(1, 40, size=20)]}
    rel11 = {"b_id": _fk(rng, b, 25), "m_id": _fk(rng, m, 25)}
    rel12 = {"in_id": _fk(rng, i_, 40), "m_id": _fk(rng, m, 40)}
    rel13 = {"a_id": _fk(rng, a, 20), "m_id": _fk(rng, m, 20)}
    spec = {
        "name": "hepatitis-like",
        "tables": {
            "dispat": {"primary_key": ["m_id"]},
            "Bio": {"primary_key": ["b_id"]},
            "indis": {"primary_key": ["in_id"]},
            "inf": {"primary_key": ["a_id"]},
            "rel11": {},
            "rel12": {},
            "rel13": {},
        },
        "foreign_keys": [
            {"table": "rel11", "columns": ["b_id"], "references": "Bio"},
            {"table": "rel11", "columns": ["m_id"], "references": "dispat"},
            {"table": "rel12", "columns": ["in_id"], "references": "indis"},
            {"table": "rel12", "columns": ["m_id"], "references": "dispat"},
            {"table": "rel13", "columns": ["a_id"], "references": "inf"},
            {"table": "rel13", "columns": ["m_id"], "references": "dispat"},
        ],
    }
    return spec, {
        "dispat": dispat,
        "Bio": bio,
        "indis": indis,
        "inf": inf,
        "rel11": rel11,
        "rel12": rel12,
        "rel13": rel13,
    }


def financial(rng):
    d, ac, cl, ds, cd, ln, od, tr = (
        _ids(p, k)
        for p, k in [("d", 15), ("ac", 30), ("cl", 36), ("ds", 40), ("cd", 12), ("ln", 20), ("od", 40), ("tr", 120)]
    )
    district = {
        "district_id": d,
        "A2": [f"town {x}" for x in rng.integers(1, 12, size=15)],
        "A3": _pick(
            rng,
            [
                "Prague",
                "central Bohemia",
                "south Bohemia",
                "west Bohemia",
                "north Bohemia",
                "east Bohemia",
                "south Moravia",
                "north Moravia",
            ],
            15,
        ),
        "A4": [str(x) for x in rng.integers(40000, 1200000, size=15)],
        "A11": [str(x) for x in rng.integers(8000, 13000, size=15)],
    }
    dates = lambda n: [f"199{rng.integers(3, 9)}-{rng.integers(1, 13):02d}-{rng.integers(1, 29):02d}" for _ in range(n)]
    account = {
        "account_id": ac,
        "district_id": _fk(rng, d, 30),
        "frequency": _pick(rng, ["monthly issuance", "weekly issuance", "issuance after transaction"], 30),
        "date": dates(30),
    }
    client = {
        "client_id": cl,
        "birth_number": [f"{600000 + int(x)}" for x in rng.permutation(36)],  # unique: an identifier
        "district_id": _fk(rng, d, 36),
    }
    disp = {
        "disp_id": ds,
        "client_id": _fk(rng, cl, 40),
        "account_id": _fk(rng, ac, 40),
        "type": _pick(rng, ["OWNER", "DISPONENT"], 40),
    }
    card = {
        "card_id": cd,
        "disp_id": _fk(rng, ds, 12),
        "type": _pick(rng, ["junior", "classic", "gold"], 12),
        "issued": dates(12),
    }
    loan = {
        "loan_id": ln,
        "account_id": _fk(rng, ac, 20),
        "date": dates(20),
        "amount": [str(x) for x in rng.integers(5000, 500000, size=20)],
        "duration": _pick(rng, ["12", "24", "36", "48", "60"], 20),
        "payments": _num(rng, 20, 300, 9000),
        "status": _pick(rng, ["A", "B", "C", "D"], 20),
    }
    order = {
        "order_id": od,
        "account_id": _fk(rng, ac, 40),
        "bank_to": _pick(rng, list("ABCDEFGHIJ"), 40),
        "account_to": [str(x) for x in rng.integers(10000000, 99999999, size=40)],
        "amount": _num(rng, 40, 50, 9000),
        "k_symbol": _pick(rng, ["", "SIPO", "UVER", "POJISTNE", "LEASING"], 40),
    }
    trans = {
        "trans_id": tr,
        "account_id": _fk(rng, ac, 120),
        "date": dates(120),
        "type": _pick(rng, ["PRIJEM", "VYDAJ", "VYBER"], 120),
        "operation": _pick(rng, ["", "VYBER KARTOU", "VKLAD", "PREVOD Z UCTU", "VYBER", "PREVOD NA UCET"], 120),
        "amount": _num(rng, 120, 1, 30000),
        "balance": _num(rng, 120, -2000, 80000),
        "k_symbol": _pick(rng, ["", "UROK", "SLUZBY", "SIPO", "DUCHOD", "POJISTNE", "SANKC. UROK", "UVER"], 120),
        "bank": _pick(rng, ["", "AB", "CD", "EF", "GH"], 120),
    }
    spec = {
        "name": "financial-like",
        "tables": {
            t: {"primary_key": [k]}
            for t, k in [
                ("district", "district_id"),
                ("account", "account_id"),
                ("client", "client_id"),
                ("disp", "disp_id"),
                ("card", "card_id"),
                ("loan", "loan_id"),
                ("order", "order_id"),
                ("trans", "trans_id"),
            ]
        },
        "foreign_keys": [
            {"table": t, "columns": [c], "references": r}
            for t, c, r in [
                ("account", "district_id", "district"),
                ("client", "district_id", "district"),
                ("disp", "client_id", "client"),
                ("disp", "account_id", "account"),
                ("card", "disp_id", "disp"),
                ("loan", "account_id", "account"),
                ("order", "account_id", "account"),
                ("trans", "account_id", "account"),
            ]
        ],
    }
    spec["tables"]["client"]["columns"] = {"birth_number": "id"}  # digits only: must be declared an identifier
    return spec, {
        "district": district,
        "account": account,
        "client": client,
        "disp": disp,
        "card": card,
        "loan": loan,
        "order": order,
        "trans": trans,
    }


FIXTURES = {
    "uw-cse-like": (uw_cse, 11),
    "mutagenesis-like": (mutagenesis, 12),
    "hepatitis-like": (hepatitis, 13),
    "financial-like": (financial, 14),
}


def write_all(out: Path) -> None:
    """Write every fixture below ``out`` (replacing what is there)."""
    if out.exists():
        shutil.rmtree(out)
    for name, (build, seed) in FIXTURES.items():
        spec, tables = build(np.random.default_rng(seed))
        folder = out / name
        folder.mkdir(parents=True)
        (folder / "database.json").write_text(json.dumps(spec, indent=2) + "\n")
        for t, cols in tables.items():
            with open(folder / f"{t}.csv", "w", newline="") as fh:
                w = csv.writer(fh, lineterminator="\n")
                w.writerow(list(cols))
                w.writerows(zip(*cols.values(), strict=True))


if __name__ == "__main__":
    write_all(OUT if len(sys.argv) < 2 else Path(sys.argv[1]))
    print(f"wrote fixtures to {OUT}")

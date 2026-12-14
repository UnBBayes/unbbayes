# The evaluation plan's freeze

`evaluation-plan.md` is the pre-registered evaluation plan of the MEBN Learning project. This page
is the record of its freeze and the rule for changing it. Issues: #1719 (the confirmation run) and
#1721 (the release).

| version | date | SHA-256 of `evaluation-plan.md` | what |
|---|---|---|---|
| 1.0 | 13 December 2026 (14 December UTC) | `871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d` | the freeze, after Rommel's approval of that day; he confirmed its four later rows after the freeze (#1719). Merged by #1755 |
| 1.1 | written 13 December 2026; in force from its merge | `2c4aa8463310fe251006ca25372fdb3d4c0791e28146bd3ec419be91beb4265f` | amendment 1, after the review of the hand-over (#1755): seeds derived from the run-freeze commit; the run freeze and the seal told apart; the brief rehearsed before the run freeze. Merged only with Rommel's agreement (#1719) |

The text of version 1.0 is the file as #1755 merged it (commit `7d7fa59ac` on `main`). No
confirmation data existed at either version.

## Check it

From this folder:

```bash
shasum -a 256 -c evaluation-plan.sha256
```

`tests/test_evaluation_plan_freeze.py` makes the same check in CI. `.gitattributes` in this folder
turns off end-of-line conversion for the two files, so a checkout has the same bytes on every system.

## Two freezes, and a seal

The **plan freeze** (this page) fixes the hypotheses, the data, the systems, the measures, the
thresholds and the analysis. The **run freeze** comes later, before the confirmation run of each
part of the study: one commit holds the code, the prompts, the exact models, the list of data sets
and the version of the plan. It is the commit that the merge of the run-freeze pull request creates
on `main`, and someone other than the author of the frozen code merges it (plan, section 1, rule 1).
For the named domains a **seal** follows the run freeze: a later commit holds the hash of the sealed
confirmation domains, merged before any model is asked about them.

## Changing the plan

A change after version 1.0 is an **amendment**, made in one pull request:

1. edit `evaluation-plan.md`: a new version number at the top, and a dated row in its section 11
   with the reason and with whether any confirmation data existed when the change was made;
2. write the new hash to `evaluation-plan.sha256` (`shasum -a 256 evaluation-plan.md`);
3. add a row to the table above, and the version with its hash to `VERSIONS` in the test. The rows
   of earlier versions stay;
4. the test fails until the plan, the sidecar, this page and `VERSIONS` agree.

Three things are named in the plan as not fixed yet, each to be fixed by an amendment before the data
it concerns are seen: which real databases enter (section 2.3), the list of published models of C-pub
(section 2.2), and the larger open-weight model (section 3.3). The brief for the authors of C-indep
(section 2.2) is fixed by the run freeze of the named domains.

## Seeds that do not exist before the run freeze

Plan, section 1, rule 2, since version 1.1: the base seed of a confirmation data set *S* is the first
eight hexadecimal digits, read as an integer, of the SHA-256 of the text `<c>:<S>` in UTF-8, where
`<c>` is the SHA of the run-freeze commit of the part *S* belongs to, as 40 lower-case hexadecimal
digits. Item *i* of the data set, counted from 0, uses base + *i*.

```python
import hashlib


def seed_base(run_freeze_commit: str, data_set: str) -> int:
    return int(hashlib.sha256(f"{run_freeze_commit}:{data_set}".encode()).hexdigest()[:8], 16)
```

Nobody picks the SHA of a merge, so nobody picks a seed. And because the seeds follow from the commit
that freezes the code, nobody can generate confirmation data, or run on them, while the code can
still change. Development runs use seeds of their own (for example `--seed0 8200000`), which are
pilot data.

Examples for checking an implementation, with an invented commit,
`0123456789abcdef0123456789abcdef01234567`. They register nothing:

| *S* | base seed |
|---|---|
| `G-main/200` | 3194605989 |
| `G-shift/200` | 200889611 |
| `C-indep/areas` | 1939927546 |

A base seed can be close to 2^32, so base + *i* can pass it; `numpy.random.default_rng`, which the
package uses, takes such a seed. The run freeze lists every *S* it uses; the report gives the commit
and the base seeds. If a part is frozen more than once, every freeze and what was run on it is
reported.

Version 1.0 derived the seeds from the plan's hash, so anyone could compute them before the code was
frozen. The review of #1755 found it. No seed of that rule was used.

## The two rehearsal areas

Plan, section 2.2, since version 1.1: the authors of the confirmation domains get areas drawn from
the 21 sections of the United Nations' industrial classification (ISIC, revision 4, lettered A to
U). Two sections are set apart for trying and rehearsing the authors' brief before the run freeze,
and they are never test areas. They are the sections whose letters give the two smallest SHA-256
values of the text `<h>:C-indep/rehearsal:<letter>`, where `<h>` is the hash of version 1.0 above:
**J and C**. The eight test areas are drawn from the other 19 after the run freeze, so nobody knows
them before it.

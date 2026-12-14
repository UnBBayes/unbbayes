# The evaluation plan's freeze

`evaluation-plan.md` is the pre-registered evaluation plan of the MEBN Learning project. This page
is the record of its freeze and the rule for changing it. Issues: #1719 (the confirmation run) and
#1721 (the release).

| version | frozen on | SHA-256 of `evaluation-plan.md` | approved by |
|---|---|---|---|
| 1.0 | 13 December 2026 (14 December UTC) | `871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d` | Rommel |

## Check it

From this folder:

```bash
shasum -a 256 -c evaluation-plan.sha256
```

`tests/test_evaluation_plan_freeze.py` makes the same check in CI. `.gitattributes` in this folder
turns off end-of-line conversion for the two files, so a checkout has the same bytes on every system.

## Two freezes

The **plan freeze** (this page) fixes the hypotheses, the data, the systems, the measures, the
thresholds and the analysis. The **run freeze** comes later, before each confirmation run: the tagged
commit of the code, the prompt, the exact models and the list of data sets with their seeds (plan,
section 1, rule 1). No confirmation data exist before the run freeze of the part they belong to.

## Changing the plan

A change after version 1.0 is an **amendment**, made in one pull request:

1. edit `evaluation-plan.md`: a new version number at the top, and a dated row in its section 11
   with the reason and with whether any confirmation data existed when the change was made;
2. write the new hash to `evaluation-plan.sha256` (`shasum -a 256 evaluation-plan.md`);
3. add a row to the table above. The rows of earlier versions stay: the seeds below come from the
   hash of version 1.0 whatever the later versions are;
4. the test fails until the three agree.

Four things are named in the plan as not fixed yet, each to be fixed by an amendment before the data
it concerns are seen: which real databases enter (section 2.3), the list of published models of C-pub
(section 2.2), the larger open-weight model (section 3.3), and the brief for the authors of C-indep
(section 2.2; fixed by hash at the seal).

## Seeds nobody chose

Plan, section 1, rule 2: the base seed of a confirmation data set *S* is the first eight hexadecimal
digits, read as an integer, of the SHA-256 of the text `<h>:<S>` in UTF-8, where `<h>` is the hash of
version 1.0 above in lower-case hexadecimal. Item *i* of the data set, counted from 0, uses base + *i*.

```python
import hashlib

PLAN_V1_0 = "871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d"


def seed_base(data_set: str) -> int:
    return int(hashlib.sha256(f"{PLAN_V1_0}:{data_set}".encode("utf-8")).hexdigest()[:8], 16)
```

| *S* | base seed |
|---|---|
| `G-main/200` | 101349159 |
| `G-shift/200` | 3357144010 |
| `C-indep/areas` | 837403742 |

A base seed can be close to 2^32, so base + *i* can pass it; `numpy.random.default_rng`, which the
package uses, takes such a seed. The run freeze lists every *S* it uses with its base seed. The three
rows above are examples for checking an implementation of the rule; they register no data set.

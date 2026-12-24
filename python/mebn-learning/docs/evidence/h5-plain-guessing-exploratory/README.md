# Plain guessing beside H5's losses (exploratory, made after the results)

**This was made after H5's results were known (#2861).** H5 is inconclusive ([entry 55](../../evaluation-plan-freeze.md)), and nothing here changes that.
No claim may rest on these numbers. Rommel approved the comparison on these terms
([decision](https://github.com/UnBBayes/unbbayes/issues/2861#issuecomment-8007270678), [conditions](https://github.com/UnBBayes/unbbayes/issues/2861#issuecomment-8007325866)); entry 57 of the
freeze record lists it.

**Why.** H5 compares the learner A0 with `ONE`, a baseline that also learns. Being as good as `ONE` doesn't say whether either predicts better than plain guessing.
Plain guessing gives every value its column's own frequencies in the training rows, whatever else is known.

## What it shows (exploratory, made after the results)

Held-out log-loss per value in nats, under the registered rules; lower is better:

| exploratory, made after the results | plain guessing | A0 | `ONE` | `FLAT` | A0 − guessing |
|---|---:|---:|---:|---:|---:|
| rel-f1 | 1.3325 | 0.7847 | 0.7660 | 1.4362 | -0.5478 |
| rel-stack | 0.6983 | 0.6184 | 0.6187 | 0.8857 | -0.0799 |
| rel-salt | 1.0450 | 0.3512 | 0.3512 | 1.6590 | -0.6938 |

- **A0 and `ONE` have a lower loss than plain guessing on all three databases,** and `FLAT` a higher one. The second rule set gives the same for A0 and `ONE`; H5 didn't run `FLAT` under it.
- **Not in every column.** A0 is worse than plain guessing for `races.year` of rel-f1 (+0.1850, 221 values), and, under the second rule set, for `constructor_standings.wins` (+0.0029).
- **Three columns have no learned parent,** so there A0 *is* plain guessing: `badges.Class`, `SALESOFFICE` and `ORGANIZATIONDIVISION`.

[`results/plain-guessing.md`](results/plain-guessing.md) has every column, each arm and both rule sets.

**What to keep in mind:**

- **There are no intervals.** The published report has no loss per cluster, so they would need the arms to run again.
- **Every value is predicted with its parents as observed,** as in H5. Part of the gain is one column that nearly gives away another: `BILLINGCOMPANYCODE` has a loss of 0.0005 with
  `SALESORGANIZATION` as its parent, and 1.4546 when guessed.
- **On rel-stack the gain is one column.** `badges.Name` makes up 0.0786 of the 0.0799. The database has only three columns here, all of `badges`: the other tables reach
  no root entity, and H5 didn't score them.
- **The totals count every value the same,** so tables with many rows decide them. On rel-salt, three columns of `salesdocumentitem` make up 0.49 of the 0.69: `PLANT`,
  `SHIPPINGPOINT` and `ITEMINCOTERMSCLASSIFICATION`.

## How it was made

`plain_guessing.py` runs no arm. It copies the arms' losses from [`h5.json`](../h5-confirmatory-e47644fc1/run/h5.json), and computes again only what H5 computes before any arm: the split, with the published
seed, and the preprocessing on the training rows. It is fitted like a family of A0 without parents, with the same prior. It stops unless:

- the split, the columns and the number of held-out values are the published ones;
- each column without a learned parent has exactly A0's published loss. That holds for all six: three columns under both rule sets. rel-f1 has no such column, so there only the first check applies.

It ran on 24 December 2026, in 85 seconds and with 3.8 GB, on the files that H5 read (`load_relbench` compares each with its declaration's sha256). The same script on the package's code at
the run freeze (`e47644fc1`) writes the same two files, byte for byte.

```bash
uv run --extra parquet python docs/evidence/h5-plain-guessing-exploratory/plain_guessing.py \
    FOLDER/rel-f1 FOLDER/rel-stack FOLDER/rel-salt --out /tmp/plain-guessing
```

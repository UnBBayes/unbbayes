# The generator

`mebn-learning generate <folder> --seed N --config <set>` writes a relational data set with a planted
structure: tables as CSV files, the schema, and the ground truth (`truth.json`). This page explains every
setting. The sets are those of section 2.1 of the evaluation plan.

```bash
uv run mebn-learning generate /tmp/g-main --seed 1234 --config G-main --root-entities 100
uv run mebn-learning generate /tmp/g-shift --seed 1234 --config G-shift
uv run mebn-learning generate /tmp/g-out --seed 1234 --config G-out --mechanism noisy-or --test-fan-ins 1,3,6,12
```

The seed is required: there is no default, so every run names the seed it used. The folder holds `config.json`
with the seed and every setting, which is enough to regenerate it.

## What one seed fixes

One seed fixes, in this order: the schema, whether the theory has gates, the planted theory (parents,
aggregators, gates, probability tables), the G-out mechanism, the training world, then each test world.
Two runs with the same seed, configuration and package versions write byte-identical files, on any machine.
`tests/golden_digests.json` pins one digest per configuration and mechanism, and CI checks it on Linux and macOS.
Two things make that safe across platforms: the generator draws only from numpy's `Generator` (PCG64), and
every probability table is rounded to nine decimals before sampling, so a last-bit difference in a math library
cannot move a draw. A different numpy release may change the streams; the lock file pins the one in use.

## The sets

| set | what it changes against G-main | used for |
|---|---|---|
| `G-main` | nothing: the defaults below, 200 theories per size in the plan | H1, H2 |
| `G-large` | `max_parents=3`, `max_len=3` | scaling (the learner searches greedily; the generator only plants the larger theory) |
| `G-shift` | `p_gated_theories=0` (no gates), `root_entities=200`, `test_fan_ins=(1, 3, 6, 12)` | H6 |
| `G-out` | `root_entities=200`, `mechanism="noisy-or"`; pick another with `--mechanism` | H6 part C, robustness of H1 and H2 |

Any setting can be changed from the command line: `--root-entities`, `--mechanism`, `--test-fan-ins`, or
`--set name=value` (the value is JSON; a range is a list, for example `--set states=[2,3]`).

## Settings

### Schema

| setting | default | meaning |
|---|---|---|
| `n_types` | 4 | entity types `T0` … `T{n-1}` |
| `relations` | (4, 5) | number of relations, drawn uniformly in the inclusive range. The first `n_types - 1` form a spanning tree (a later type points at an earlier one), the rest join random pairs (the later type points at the earlier one). A relation is a function from its source entity to exactly one target entity |
| `attrs_per_type` | (3, 4) | attribute templates per type, drawn per type. Names `A0`, `A1`, … run over all types |
| `states` | (2, 4) | states per attribute, drawn per attribute uniformly in the inclusive range |

Every type also gets one subclass `T{i}_s` (a 0/1 column, each entity a member with probability
`subclass_probability`, default 0.5; see Data). Subclasses are what gates test.

### Theory

Templates get a random order, fixed for the data set (the learner takes it as given). A template's parents come from
templates earlier in the order.

| setting | default | meaning |
|---|---|---|
| `max_len` | 2 | longest relational path of a parent: a path follows relations forwards (to one entity) or backwards (to many); going backwards then forwards over the same relation is skipped; forwards then backwards reaches siblings |
| `max_parents` | 2 | most parents per template (at most 3). The number of parents is drawn with weights 0.2, 0.4, 0.4 (and 0.2 for three), normalised, then capped by the slots available |
| `p_gated_theories` | 0.5 | share of theories that have gates at all |
| `p_gate` | 0.4 | in a gated theory, the chance that a template with parents has a gate |
| `dirichlet_concentration` | 0.6 | every row of every planted probability table (and of the hidden attribute's two tables) is drawn from a symmetric Dirichlet with this concentration; smaller means sharper rows. Rows are then pulled away from 0 and re-drawn (up to 200 tries) until they are `min_tv` apart |
| `min_tv` | 0.15 | least total-variation distance between two rows of a probability table (tables with more than 12 rows are exempt) |

A parent is a *slot* (a path and an attribute) with an aggregator: `VALUE` when the path reaches one entity;
otherwise `ANY` of one given state (true if some related instance is in it) or `MODE` (most frequent state, with
one extra value for "no related instance"). A gate is the subclass of the child's own entity, or its negation (70%
positive): where the gate fails the child follows a separate default distribution. A table row is drawn from a
Dirichlet(`dirichlet_concentration`, default 0.6) and pulled away from zero (add 0.04 per state, renormalise), then retried up to 200 times to meet
`min_tv`.

### Data

| setting | default | meaning |
|---|---|---|
| `root_entities` | 100 | entities of `T0` (the plan uses 10, 20, 50, 100, 200, 500) |
| `fan_in` | 3 | entities of `T{i+1}` per entity of `T{i}`: `T{i}` has `root_entities * fan_in**i` entities. Relation ends are drawn uniformly at random, so the fan-in is a mean, not an exact degree |
| `subclass_probability` | 0.5 | chance that an entity is a member of its type's subclass, the context a gate tests. Applies to the training world and every test world |
| `test_root_entities` | 150 | entities of `T0` in each shifted test set |
| `test_fan_ins` | () | one extra test set per listed fan-in, drawn from the same theory (a new skeleton and new values). Written to `<folder>/test-fan-in-<k>/`, each a full data set that `learn` can read. G-shift sets it to 1, 3, 6, 12 |

### G-out: outside the model class

Set `mechanism` (one at a time). The mechanism applies to the training world and to every test world, with fresh
random draws each time. It is recorded under `mechanism` in `truth.json`; a template whose family it replaces appears
in `truth.json` as a uniform placeholder with no parents.

| mechanism | what happens | settings |
|---|---|---|
| `noisy-or` | one template (the "child") becomes a noisy-or over the *count* of related instances (children of its entity through one relation) in one state: P(state 1) = 1 − (1 − leak)(1 − q)^count, the remaining mass split by fixed weights over the other states. A count is outside VALUE, ANY and MODE | `noisy_or_leak` 0.05; `noisy_or_q` (0.15, 0.40), q drawn uniformly |
| `hidden` | a hidden binary attribute L of the entities of one type (P(L = 1) = `hidden_prior`) drives one attribute of that type and one attribute of a type that points at it. L is not written to the data; `truth.json` names the two templates under `mechanism.drives` | `hidden_prior` 0.4; each of the two tables has two rows, drawn to be at least 0.3 apart in total variation (best effort, 200 tries) |
| `gaussian-bins` | a template (made three-state; nothing may depend on it unless it already had three states) is the discretisation into terciles of a latent Gaussian: latent = β·z + noise, where z is the mean state index of the related instances (0 when none) standardised with the training world's mean and standard deviation, β is drawn once per theory and the noise is N(0, `gaussian_noise`²). The standardisation and the tercile cut points come from the training world and are reused in every test world. If the mean index has zero variance in the training world the mechanism *cannot attach* (an error naming it; try another seed) | `gaussian_noise` 1.0 (standard deviation); `gaussian_beta` (0.8, 1.5), β uniform in this range, recorded with the mechanism |
| `rewire` | after sampling, each relation end is replaced with probability `rewire_rate` by a uniformly drawn entity of the target type (it can land on the old one). The values keep the true relations; the files show the rewired ones | `rewire_rate` 0.05 |
| `missing` | each attribute value is replaced with probability `missing_rate` by an extra state, "missing", with index equal to the old number of states. `schema.json` shows `r + 1` states per attribute; `truth.json` keeps the planted schema | `missing_rate` 0.10 |

If a theory has no template the mechanism can attach to, the generator raises an error naming the mechanism; try
another seed. A test runs 30 seeds with each of the five mechanisms and allows at most 3 of those 150 runs to fail
(`tests/test_generator_configs.py`).

## Output

| file | content |
|---|---|
| `schema.json` | types, relations, templates with their number of states, subclasses, the template order |
| `<Type>.csv` | `id`, one column per relation starting at the type, one per attribute (the state index), one 0/1 per subclass |
| `truth.json` | the planted theory (features, gates, tables, defaults), the planted schema, and the mechanism if any |
| `config.json` | the seed and every setting |
| `stats.json` | the realised related instances per relation in this world: mean number of source entities per target entity, the minimum, the maximum and the share of targets with none (written for the training set and each test set; after `rewire`, for the rewired relations the learner sees) |
| `test-fan-in-<k>/` | a shifted test set, same layout, drawn from the same theory |

## Limits

- The generator plants only the learnable fragment of the language (see the package README) plus the five G-out
  mechanisms. Nothing here is real data.
- Where the plan's section 2.1 is silent, the settings above are the pilot's defaults (table sharpness, how often a
  relation is to-many, the weights on the number of parents); they are open to change before the freeze.

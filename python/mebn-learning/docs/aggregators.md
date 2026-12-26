# Limiting the aggregators

A parent that sits on a path with many related instances enters a family through an aggregator:

| aggregator | what the child sees | local distribution in UnBBayes |
|---|---|---|
| `VALUE` | the parent's value, on a path with one related instance | exact table (one `if any ... have` branch per state) |
| `ANY(v)` | whether some related instance has value `v` | exact table (one `if any ... have` branch) |
| `MODE` | the most common value among the related instances, or "none" | exact with `export --mode-as helper`, for few related instances ([scaling-related-instances.md](scaling-related-instances.md)). **By default not exported**: the family is marked (`approximated: true`), and it does not count towards "a learned theory runs in UnBBayes" |

By default the learner searches all three (the learner as registered; its output is unchanged). To get a theory that can be exported
with every family `exact`, limit the search:

```sh
uv run mebn-learning learn DATA --aggregators VALUE,ANY
```

or `learn_theory(..., aggregators=("VALUE", "ANY"))`. The names are checked (a non-empty subset of `VALUE`, `ANY`, `MODE`). A many-valued
slot whose only aggregators are excluded is not a candidate parent. The theory then has a top-level `"aggregators": ["ANY", "VALUE"]`; a theory
learned without the option has no such key. Naming all three is the same search as the default.

**With `--noisy-or`** a family that chooses the noisy-or candidate is not an exact table. By the research lead's ruling on #1756 it can be exported as `exact_up_to: K`, which counts when K covers the largest count in the training data, once the exporter writes noisy-or (not yet). A noisy-or that cannot be written that way is `substituted` and does not count. For a theory in which every family is `exact`, use the option without `--noisy-or`.

**`learn-data` has its own choice:** it adds `MODE` only on the links where UnBBayes can build its table, and `--no-most-common` leaves it out ([learn-data.md](learn-data.md#the-most-common-value)).
In Python it is `learn_theory(..., mode_slots=...)`, and such a theory has `"mode_as": "helper"`. `learn`, `e2e` and the registered runs don't use it.

The limit changes what is learned (a `MODE` parent that would have won is replaced by the best of what is left), so a theory learned with it is
not the registered learner's theory. Registered runs use the default.

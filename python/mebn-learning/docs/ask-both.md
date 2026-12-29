# Ask the original and the learned model (`ask-both`)

After [`e2e`](e2e.md) has checked the learner on a model you know, `mebn-learning ask-both` asks both models the same question. The
report has a few such questions; this asks any other about an attribute of one thing whose value
the run drew. New in 0.3.0 ([#3024](https://github.com/UnBBayes/unbbayes/issues/3024)).

```bash
uv run mebn-learning ask-both RUN_DIR --node ObjectType --entity o195 --out both.json
```

```
ObjectType of o195: 6.9% apart with only the links known, 16.1% apart with 4 values known
```

| option | what it is |
|---|---|
| `RUN_DIR` | the folder of a finished `e2e` run |
| `--node` | the attribute to ask about, by its name in the original model |
| `--entity` | the thing it belongs to, by its name in the population |
| `--max-cells`, `--timeout-ms` | limits for each question, as for [`compare`](comparison-report.md) |
| `--out` | the answer file |
| `--classpath`, `--java` | as for [`query`](export-mtheory.md) |

## The two questions

1. **Only the links known**, as in part (c) of [the comparison report](comparison-report.md): who belongs to whom, and no value.
2. **With the values that the run drew** for the asked thing and for everything that one link joins to it. A yes/no
   relation joins two things only where it is true. The asked value itself isn't given. A value of an attribute that the learned model
   doesn't have isn't given either, because that model couldn't be told, nor a value about two things at once, such as *isRelated* of
   two persons.

The values are chosen by the links alone, not by the arcs of either model. So a value can be known that matters to only one of them,
and that difference shows in the answers.

`apart` is the total variation distance: half the sum of the differences between the two answers. Every answer is calculated exactly
and checked, as in the report.

**If the population left out a link,** the original model isn't told what was drawn for it. Every entity that the link could be then counts, each as much as it
explains the known values. If the link belongs to the asked thing or to something next to it, the second question gives it as a value, unless it is what you ask about.

## The answer file

```json
{"schema": "mebn-learning/ask-both/1",
 "question": {"node": "ObjectType", "arguments": ["o195"]},
 "links_known": {"states": ["NonVehicle", "Tracked", "Wheeled"],
                 "original": [0.1, 0.45, 0.45], "learned": [0.0977, 0.3833, 0.519], "tv": 0.069},
 "values": [{"node": "GISReport", "arguments": ["p195"], "state": "VeryRough"}, …],
 "values_known": {"states": […], "original": […], "learned": […], "tv": 0.161}}
```

- The states are the original's, in its order. A state that the run never drew has probability 0 in the learned model.
- `values_known` is `null` when no value is known near the asked thing.
- `left_out` is there only if an answer can be wrong, because MEBN couldn't count some links that nobody knows:
  `{"original": "MEBN left 30 entities out …"}`. The line on the screen says it too.
- A model that can't answer is not an error of the command. In place of the answers there is
  `{"error": {"learned": {"code": "TIMEOUT", "message": "…"}}}`, with an entry for each model that failed. The codes are those of
  the report.
- The command ends with 1 and writes nothing when a question can't be asked: the learned model has no such attribute, it is an
  attribute of two things (*isRelated* of two persons), the population has no such thing, the population itself gives the value (only the
  original would be told it), the folder of `--out` doesn't exist, or the run is from 0.2.0, which didn't keep the links.

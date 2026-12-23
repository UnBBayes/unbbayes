# R6 pilot references (commit B, the freeze)

Written by the reference author: a Claude Sonnet subagent, on 2026-12-23. It wrote no prompt and has not seen one.
Issue: #2596. Nothing here changes after commit B; a wrong item is reported and excluded, never edited.

## Files

- `../items/descriptions.json`: the 30 items `{id, category, context, description}` (the only file the prompt writer sees).
- `reference_tables.py`: standard library only. Each item has its own Python function that returns the child's
  distribution from the parents' states (exact `Decimal` arithmetic). It parses no script. Run
  `python3 -I reference_tables.py` to rewrite `tables.json`. It asserts that every row sums to 1 (exactly, and within 1e-12 as
  floats) and that the row count equals the product of the parents' state counts over all parent instances (at most 4,096).
- `tables.json`: per item `category`, `child`, `child_states`, `parent_instances` (labels, in canonical order),
  `parent_instance_states`, `expressible_today`, `not_expressible_today_reason`, `n_rows`, `rows` (`{parents, dist}`).
- `scripts_today.json`, `scripts_lpd2.json`: one reference script per item and language (`null` where today's syntax can't).

## Canonical ordering

Rows follow `itertools.product` over the parent instances: parents in the context order, the instances of a parent in
entity order (`Type1, Type2, ...`; for a parent with two ordinary variables, the first variable varies slowest), and the
first instance varying slowest. Within an instance, states are in the declared order, so the first state varies slowest. `parents` in a
row lists one state per instance, in the order of `parent_instances`. A node with no parent has one row with `parents: []`.
A parent whose ordinary variables are all among the child's has a single instance, for the one entity the child is bound to.
Entities are named `<Type><k>`, k from 1; the child's own variables are always bound to `<Type>1`.

## Not expressible in today's script

- `r6-22` (for every room, some guard checked it): the description needs a for-all over rooms of an exists over guards. Today's
  `if any/all` tests each combination of parent instances separately and can't nest a per-room `any` inside an `all`, and
  counting combinations can't recover per-room coverage. Its `scripts_today.json` entry is `null`. LPD 2 draft 0 writes it with
  nested quantifiers.

Every other item has a today's-syntax script. Several (the counting and noisy-or items) are long, because
today's script has no way to compare a count with a number except `MIN`/`MAX` arithmetic on `CARDINALITY`, and no power function.
That is a finding, not a flaw of the item.

## How the scripts were checked (and what was not)

The author wrote a private interpreter for each language (not committed) from the wiki page and the draft grammar, and ran every
reference script on every row of its table: all 59 scripts reproduce their tables to 1e-9, and the interpreter rejects scripts with two
operators in one expression and the lower-case `i` quirk. These interpreters are the author's reading of the documents.
**The real `unbbayes.prs.mebn.compiler.Compiler` was not run**, so a today's script may still fail there (commit D, the harness
validation, is the real check; a failing item is excluded and reported).

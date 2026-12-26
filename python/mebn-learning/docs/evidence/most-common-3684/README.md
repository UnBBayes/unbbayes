# The most common value: before and after (#3684)

What changed when the learner could also use the most common value of the related rows. The Research lead decided from these numbers
that `learn-data` may offer it by default. The results and the decision are on
[the issue](https://github.com/UnBBayes/unbbayes/issues/3684#issuecomment-8083841006).

**In short:** on the tutorials' and the example tables, no parent and no score changes. On made-up tables where the most common value is
the cause, the learner finds it every time, which it couldn't before. This doesn't show that predictions get better on real data: the only real tables here are the flights.

## Made-up towns

20 tables for each line, seeds 0 to 19. The gain is the drop in log-loss on hidden towns against the overall frequencies, from the parents.

```sh
cd python/mebn-learning
uv run python docs/evidence/most-common-3684/made_up.py 60
```

Without a number it takes 60, 200 and 600 towns, one after the other.

| The style follows | Towns | Models with it, of 20 | Gain without | Gain with | Change: mean (lowest to highest) |
|---|---|---|---|---|---|
| most | 60 | 20 | 0.075 | 0.557 | +0.482 (+0.176 to +0.767) |
| most | 200 | 20 | 0.095 | 0.582 | +0.487 (+0.332 to +0.605) |
| most | 600 | 20 | 0.112 | 0.604 | +0.492 (+0.391 to +0.552) |
| any | 60 | 0 | 0.367 | 0.367 | +0.000 (+0.000 to +0.000) |
| any | 200 | 0 | 0.379 | 0.379 | +0.000 (+0.000 to +0.000) |
| any | 600 | 0 | 0.382 | 0.382 | +0.000 (+0.000 to +0.000) |
| nothing | 60 | 0 | -0.003 | -0.004 | -0.001 (-0.011 to +0.000) |
| nothing | 200 | 0 | 0.000 | 0.000 | +0.000 (+0.000 to +0.000) |
| nothing | 600 | 0 | 0.000 | 0.000 | +0.000 (+0.000 to +0.000) |

## The tutorials' and the example tables

```sh
F=docs/evidence/most-common-3684/before_after.py
uv run python $F examples/flights --choices examples/flights-choices.json --date flights.time_hour
uv run python $F docs/evidence/design-0.3.0-pictures/vehicle-60 --seeds 3
uv run python $F docs/evidence/design-0.3.0-pictures/vehicle-400 --seeds 3
uv run python $F tests/fixtures/mutagenesis-like
uv run python $F tests/fixtures/financial-like
```

```text
flights: offered on 19 links, too large on 10
  saved model: 0 of 20 columns have other parents
  seed 0: the scores of 0 columns differ
vehicle-60: offered on 26 links, too large on 1
  saved model: 0 of 7 columns have other parents
  seed 0: the scores of 0 columns differ
  seed 1: the scores of 0 columns differ
  seed 2: the scores of 0 columns differ
vehicle-400: offered on 14 links, too large on 4
  saved model: 0 of 7 columns have other parents
  seed 0: the scores of 0 columns differ
  seed 1: the scores of 0 columns differ
  seed 2: the scores of 0 columns differ
mutagenesis-like: offered on 14 links, too large on 3
  saved model: 0 of 9 columns have other parents
  seed 0: the scores of 0 columns differ
financial-like: offered on 81 links, too large on 0
  saved model: 0 of 21 columns have other parents
  seed 0: the scores of 0 columns differ
```

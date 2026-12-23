# Interval answers: oracle and test cases

Test data of `unbbayes.prs.bn.PosteriorBoundsTest` (issue #2587; design: `docs/design/interval-answers.md`).

- `interval_oracle.py` and `test_interval_oracle.py` are the Research lead's exact oracle and its own tests (UnBBayes#1335). The oracle enumerates the full joint and every vertex combination, so it is exact and exponential on purpose. Run its tests here: `python3 -m unittest test_interval_oracle`.
- `generate.py` writes `cases/*.json`: a network with ranges, a query, evidence and the oracle's answer (exact interval, outer interval, vertex combinations). Run it here after changing a case: `python3 generate.py`.
- `asia-nodes.json` is `examples/bn/net/asia.net` in the oracle's format (rows by parent configuration, the first parent varying slowest).
- The Java test translates the oracle's row order to a table's own (`IntervalCases`).

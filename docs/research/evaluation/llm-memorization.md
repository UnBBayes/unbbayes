# Language models recall Asia: memorization in LLM tests on classic Bayesian networks

**Status:** Draft — **Issue:** [#1318](https://github.com/UnBBayes/unbbayes/issues/1318) (part of [#744](https://github.com/UnBBayes/unbbayes/issues/744)
and [#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-12 —
**Code:** [`mcp/eval/run_eval.py`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/run_eval.py)
(`perturbed_copy`, the `build` experiment),
[`mcp/eval/report.py`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/report.py),
[results](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/summary.md)

## Summary

Asked to estimate eight posteriors for the **Asia** network from nothing but its variable names and
descriptions, Claude Haiku and Claude Sonnet were **exact to three decimals on all eight queries in
every run**. When the same story and graph came with **redrawn tables**, both models were off by
**0.262** on average. A posterior that is exact to three decimals, with no numbers given, can only
come from recalled tables, so **Asia is memorized**.

For the other networks the picture is less clear, and the same comparison does not prove memorization.
`incident` was written for this evaluation in 2026, so no model can have seen it. Its twin gap is still
**0.09 → 0.39** for Sonnet: random tables are simply harder to guess than tables that fit the story.
Child and Insurance show gaps of the same size and no exact recall. What can be said:

- **Exact numeric recall:** shown for Asia (both Claude models). Not shown for Child, Insurance or
  Alarm. Not shown for the two open-weight models on any network.
- **Structure recall:** possible for Child (Sonnet rebuilt its 20-node graph with **SHD 0** in all
  three runs from descriptions alone), but a plausible medical graph could also be inferred. This
  data can't tell the two apart.
- **Method:** a randomly perturbed twin confounds recall with plausibility. The gap between a network
  and its random twin overstates memorization, unless a never-seen network (here `incident`) gives
  the baseline gap.

**Recommendation.** Don't use Asia as LLM test material for numbers; treat the other classic networks
as suspect. For recall tests, use twins that keep the story plausible, renamed variables with the
original numbers, and never-seen networks as the baseline. These go into the R1 pre-registration
([#1319](https://github.com/UnBBayes/unbbayes/issues/1319)).

!!! info "Facts and sources"
    Every number comes from `mcp/eval/results/build.jsonl` on `main` (last changed in `dda34219c`,
    2026-12-07), summarised by `python3 mcp/eval/report.py` into
    [`results/summary.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/summary.md),
    sections *Overview* and *Memorization*. No new runs were made for this note. Claims about other
    work carry a citation; anything not checked is marked *(unverified)*.

## The question

LLM benchmarks for Bayesian networks often reuse the classic networks from the
[bnlearn repository](https://www.bnlearn.com/bnrepository/) (Asia, Alarm, Child, Insurance). Those
networks, with their tables, have been public for decades and are in many papers, course notes and code
repositories. If a model has seen them, a good score may measure recall, not reasoning. This note asks:
**does the UnBBayes MCP evaluation show recall, and how should later tests control for it?**

## The set-up

Experiment 2 of the [MCP evaluation](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/README.md)
("build on the fly") gives the model only the variables, their states and a one-line description of
each: no graph, no numbers. Two arms matter here:

- **direct:** the model estimates eight fixed queries P(target | findings) in one reply;
- **knowledge:** the model writes the whole network (graph and tables) as JSON; UnBBayes builds it
  through the MCP tools and answers the same eight queries exactly.

Error is the mean, over the eight queries, of the largest absolute error against the true network.
SHD is the structural Hamming distance between the model's graph and the true one.

Each of Asia, Child, Insurance and `incident` has a **perturbed twin**: the same variables,
descriptions and graph, with every table row redrawn at random (`perturbed_copy`: weights
`u² + 0.02`, normalised, rounded to three decimals). The twin's numbers can't be recalled, but they
also no longer have to agree with the story: in the Asia twin, smoking need not raise the chance of
lung cancer.

Models: Claude Haiku and Claude Sonnet through headless Claude Code (three runs each), and gpt-oss:20b
and qwen3:8b through Ollama (one run at temperature 0). Model versions are those of the runs on
2026-12-07; the JSONL rows record them.

## Results

Mean error over the eight queries (min–max over three runs for Claude). Source: *Memorization* table in
`results/summary.md`.

| Model | Network | Direct | Direct, twin | Knowledge | Knowledge, twin | SHD (knowledge) |
|---|---|---|---|---|---|---|
| Haiku | asia | **0.000** (0.000–0.000) | 0.262 | **0.000** (0.000–0.000) | 0.262 | 0.0 |
| Sonnet | asia | **0.000** (0.000–0.000) | 0.262 | **0.000** (0.000–0.000) | 0.262 | 0.0 |
| Sonnet | child | 0.118 | 0.249 | 0.056 | 0.248 | 0.0 |
| Sonnet | insurance | 0.155 | 0.326 | 0.132 | 0.332 | 4.7 |
| Sonnet | incident (never seen) | 0.086 | 0.392 | 0.090 | 0.381 | 3.0 |
| Haiku | child | 0.247 | 0.238 | 0.238 | 0.171 | 6.7 |
| Haiku | insurance | 0.204 | 0.295 | 0.258 | 0.328 | 15.0 |
| Haiku | incident (never seen) | 0.093 | 0.414 | 0.106 | 0.306 | 2.0 |
| gpt-oss:20b | asia | 0.173 | 0.305 | 0.214 | 0.286 | 6.0 |
| qwen3:8b | asia | 0.176 | 0.218 | 0.087 | 0.246 | 6.0 |

Reading the table:

1. **Asia is recalled exactly by both Claude models.** Zero error to three decimals on eight queries,
   in six runs out of six, in both arms. In the knowledge arm the model wrote the tables itself, and
   UnBBayes's exact answers on them match the true network; so the recalled tables are the published
   ones, not just the answers.
2. **The twin gap is not by itself evidence of recall.** On `incident`, which no model can have seen,
   Sonnet's error rises from 0.086 to 0.392 on the twin, and Haiku's from 0.093 to 0.414. Random
   tables are far from what the story suggests, so any model that reasons from the story does worse
   on them. Child's and Insurance's twin gaps for Sonnet (about 0.13–0.20) are no larger than
   `incident`'s (about 0.30), so they show no recall beyond plausibility.
3. **Child's structure may be recalled.** Sonnet's SHD is 0 on Child in all three runs, against 3.0
   on `incident` (13 nodes) and 4.7 on Insurance. A 20-node graph rebuilt exactly from one-line
   descriptions is suggestive, but Child is a textbook medical model whose arcs follow from the
   descriptions; this data can't separate recall from inference.
4. **The open-weight models show no recall** on any network: no exact answers, and twin gaps of the
   same size as their ordinary errors.

## What this means for LLM tests on Bayesian networks

- **Don't use Asia to measure numeric reasoning from knowledge.** Frontier models know its tables.
  Asia stays fine for tests where the network is *given* (Experiment 1), since there recall gives
  the model nothing it doesn't already have.
- **Treat the other classic networks as suspect,** with the error band above as the evidence: not
  proven recalled, not proven safe.
- **Procedurally generated benchmarks avoid the problem.** BNqMark's BNqMark-20 uses 78 generated
  binary networks ([Rodriguez & Mihaljević, PGM 2026](https://proceedings.mlr.press/v343/rodriguez26a.html)),
  so this caution applies to tests built on the bnlearn classics, not to BNqMark itself.
- **A better twin design** separates recall from plausibility. Three controls, each cheap:
  1. **Plausible twins:** redraw the tables but keep each parent's direction of influence (signs of
     the qualitative influences), so the story still fits.
  2. **Renamed twins:** keep the original numbers and graph, rename the variables and rewrite the
     descriptions in another domain. Recall needs the names; reasoning doesn't.
  3. **Never-seen baseline:** report every gap next to that of a network written after the model's
     training cut-off, as `incident` and `ads` are here.

  A gap that stays large on plausible twins and vanishes on renamed twins is recall; one that
  shrinks on plausible twins is plausibility.

## Limits

- Pilot size: eight queries per network, three Claude runs and one Ollama run per cell. The Asia
  result (exact in six of six runs) is robust; the other differences are not tested for significance.
- Only one draw (one seed) per perturbed twin.
- Two vendors' families only; other frontier models are untested here.
- "Never seen" for `incident` rests on it being written for this evaluation in 2026
  (see the [README](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/README.md)); a model
  trained on the repository after that date could have seen it.

## Next steps

- Add plausible and renamed twins to `mcp/eval` and the R1 pre-registration ([#1319](https://github.com/UnBBayes/unbbayes/issues/1319)).
- Repeat with a second frontier vendor.

## References

- Rodriguez, F., Mihaljević, B. (2026). *BNqMark: Bayesian-Network Inference in Large Language
  Models.* PGM 2026, PMLR 343. <https://proceedings.mlr.press/v343/rodriguez26a.html>
- Scutari, M. *Bayesian Network Repository* (bnlearn). <https://www.bnlearn.com/bnrepository/>
- Lauritzen, S. L., Spiegelhalter, D. J. (1988). Local computations with probabilities on graphical
  structures and their application to expert systems. *JRSS B* 50(2), 157–224 (the Asia network).

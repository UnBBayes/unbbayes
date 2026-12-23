# Language models recall Asia: memorization in LLM tests on classic Bayesian networks

**Status:** Reviewed — **Issue:** [#1318](https://github.com/UnBBayes/unbbayes/issues/1318) (part of [#744](https://github.com/UnBBayes/unbbayes/issues/744)
and [#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-23 —
**Code:** [`mcp/eval/run_eval.py`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/run_eval.py)
(`perturbed_copy`, `make_queries`, the `build` experiment),
[`mcp/eval/report.py`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/report.py),
[results](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/summary.md)

## Summary

Claude Haiku and Claude Sonnet were asked to estimate eight posteriors for the **Asia** network. They
were given only its variable names and descriptions. Every one of their 48 answers (8 queries × 6 runs)
was **within 0.0005 of the exact posterior**. When asked to write the network instead, both wrote
Asia's published graph and tables: UnBBayes's answers on them match the true network **exactly**, with
structural Hamming distance (SHD) 0. Sonnet's replies name the source ("the textbook parameters as I
recall them"). **Asia is memorized.**

The pilot can't say the same, or the opposite, about the other networks:

- **Exact numeric recall:** shown for Asia (both Claude models). Not shown for Child, Insurance or
  Alarm. Not shown for either open-weight model on any network.
- **Structure recall:** possible for Child. Sonnet rebuilt its 20-node graph with SHD 0 in three runs
  of the same prompt, from descriptions alone. But a plausible medical graph could also be inferred, and
  this data can't tell the two apart.
- **Method:** the pilot's random twins can't detect recall. A twin gets the *same prompt* as its
  original (same names, descriptions and states), so a model that would write the same network for both
  does. The error on the twin then measures how far the random redraw moved the tables, not what the
  model knows. Comparing twin gaps across networks, even against a never-seen network, compares
  perturbation distances. The evidence for recall is the error on the original against a story-blind
  reference, and a twin error that matches the "recalled original" reference *query by query*: near the
  reference on average is not enough, since a model that reasons from the story can land there too.

**Recommendation.** Don't use Asia as LLM test material for numbers, and treat the other classic
networks as suspect. Recall tests need controls that change what the model sees: renamed and anonymized
twins, plausible twins read with stated predictions, story-blind references, and never-seen networks
whose tables were written by a person or another vendor's model. The R1 pre-registration
([`PREREGISTRATION-R1.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/PREREGISTRATION-R1.md)
§T3) already has the random, plausible and renamed twins and the never-seen baselines. It does not
have the anonymized twins, the uniform and recalled-original references, one query set per graph
across versions, or a rule on who writes a never-seen network's tables (by a person or another
vendor's model, with `incident` reported apart for Claude). Those four are proposed as an R1 deviation on
[#1319](https://github.com/UnBBayes/unbbayes/issues/1319), for the maintainer's decision.

!!! info "Facts and sources"
    The model results come from `mcp/eval/results/build.jsonl`: the content of `dda34219c`
    (2026-12-07, the run), on `main` since `2049ff6f0`. `python3 mcp/eval/report.py` summarises them into
    [`results/summary.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/summary.md),
    in the sections *Overview* and *Memorization*. No model was run again for this note.

    The reference scores (uniform tables, and the recalled original on the twin) are new. They were
    computed on 2026-12-23 (UTC) with no model calls, at `8f1cbaa4e`. The pilot's own query sets were
    regenerated from its seeds with `run_eval.py`'s `setup_build` and `setup_build_more`, and scored by
    the same engine with `query_errors`. The Asia twin's recalled-original vector matches the one in
    `build.jsonl` digit for digit, which checks the regeneration.

    Claims about other work are cited, and the related-work summaries were checked against each
    paper's abstract or proceedings page on 2026-12-23; anything not checked is marked *(unverified)*.

## The question

LLM benchmarks for Bayesian networks often reuse the classic networks from the
[bnlearn repository](https://www.bnlearn.com/bnrepository/) (Asia, Alarm, Child, Insurance). Those
networks, with their tables, have been public for decades and are in many papers, course notes and code
repositories. If a model has seen them, a good score may measure recall, not reasoning. This note asks:
**does the UnBBayes MCP evaluation show recall, and how should later tests control for it?**

## Related work

Memorized test data is a known problem for LLM evaluation:

- **Detecting contamination:** guided completion prompts can reveal memorized test items
  ([Golchin & Surdeanu, ICLR 2024](https://arxiv.org/abs/2308.08493)). A permutation test on example
  order can prove contamination in a black-box model
  ([Oren et al., ICLR 2024](https://arxiv.org/abs/2310.17623)).
- **Counterfactual variants:** the design this note argues for. Wu et al.
  ([NAACL 2024](https://aclanthology.org/2024.naacl-long.102)) change a task's default assumptions
  (arithmetic in base 9), and models drop sharply. GSM-Symbolic
  ([Mirzadeh et al., ICLR 2025](https://arxiv.org/abs/2410.05229)) changes only the numbers in maths
  problems, and accuracy falls.
- **LLMs and causal graphs:** Kıcıman et al. ([arXiv 2305.00050](https://arxiv.org/abs/2305.00050), to be published in TMLR)
  report strong results on cause-effect pairs and argue that memorization alone does not explain them.
  "Causal parrots" ([Zečević et al., TMLR 2023](https://arxiv.org/abs/2308.13067)) argues that models
  recite causal facts from their training text. CLadder
  ([Jin et al., NeurIPS 2023](https://arxiv.org/abs/2312.04350)) scores causal questions with an exact
  engine. It adds anti-commonsensical and nonsensical stories, where recalled common sense fails and
  formal reasoning still works: the closest analogue of the renamed and anonymized twins below.
- **Qualitative influences:** the formal basis for "plausible" twins is Wellman's qualitative
  probabilistic networks ([*Artificial Intelligence* 44, 1990](https://doi.org/10.1016/0004-3702(90)90026-V)),
  which keep only the sign of each parent's influence.

## The set-up

Experiment 2 of the [MCP evaluation](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/README.md)
("build on the fly") gives the model only the variables, their states and a one-line description of
each: no graph, no numbers. Two arms matter here:

- **direct:** the model estimates eight queries P(target | findings) in one reply;
- **knowledge:** the model writes the whole network (graph and tables) as JSON. UnBBayes builds it
  through the MCP tools and answers the same eight queries exactly.

**Error** is the mean, over the eight queries, of the largest absolute error over the target's states
against the true network. The README's "mean absolute error" means this. An answer that does not parse,
or whose evidence is impossible in the model's network, counts as error 1.0. **SHD** is the structural
Hamming distance between the model's graph and the true one.

**Queries.** `make_queries` draws eight queries P(target | 1–3 findings) per network from a seeded
random generator. It drops impossible evidence and near-certain answers (largest state above 0.995),
using that network's own tables.

**Perturbed twins.** Each of Asia, Child, Insurance and `incident` has a twin with the same variables,
descriptions and graph. Every table row is redrawn at random (`perturbed_copy`: weights `u² + 0.02`,
normalised, rounded to three decimals; seed 7 for Asia, 11 for the others). Two things follow from the
code, and the reading below depends on both:

1. **A twin gets different queries.** Its eight queries come from a different seed (for example 104
   for `asia`, 114 for `asia-perturbed`) and are filtered on the twin's own posteriors. So "original
   against twin" changes the tables, the queries and the filter at once.
2. **A twin gets the same prompt.** The knowledge prompt holds only names, descriptions and states,
   and the twin keeps all three. So in the knowledge arm the model sees byte-for-byte the same input
   for a network and its twin. The direct prompt differs only in the questions.

**Models, by tier.** Each model is reported on its own; no result is pooled across tiers.

| Tier | Model | Harness | Runs per cell |
|---|---|---|---|
| Hosted (one vendor, Anthropic) | Claude Sonnet; Claude Haiku (the vendor's small model) | headless Claude Code (`claude -p`, no tools, its default system prompt and sampling) | 3 samples of the same prompt |
| Mid-size open | gpt-oss:20b (OpenAI) | raw Ollama chat, temperature 0, seed 1 | 1 (deterministic) |
| Small local | qwen3:8b (Alibaba) | raw Ollama chat, temperature 0, seed 1 | 1 (deterministic) |

The harnesses differ, so any comparison across tiers mixes the model with the harness. This note makes
no cross-tier claim.

**Model versions can't be recovered.** The runs used the Claude Code aliases `haiku` and `sonnet` as
they resolved on 2026-12-07, and the Ollama tags `gpt-oss:20b` and `qwen3:8b`. The rows record only
these aliases, not the resolved model IDs or image digests. Logging them is
[#2598](https://github.com/UnBBayes/unbbayes/issues/2598).

## Results

Mean error over the eight queries. For Claude, the mean of three runs, with the min–max over the runs.
"—" means the model's network did not parse in that arm. Source: the *Memorization* table in
`results/summary.md`, and `build.jsonl` for the parse failures.

| Model | Network | Direct | Direct, twin | Knowledge | Knowledge, twin | SHD (knowledge) |
|---|---|---|---|---|---|---|
| Sonnet | asia | **0.000** (0.000–0.000) | 0.262 (0.262–0.263) | **0.000** (0.000–0.000) | 0.262 (0.262–0.262) | 0.0 |
| Sonnet | child | 0.118 (0.105–0.124) | 0.249 (0.245–0.255) | 0.056 (0.053–0.060) | 0.248 (0.243–0.256) | 0.0 |
| Sonnet | insurance | 0.155 (0.148–0.163) | 0.326 (0.317–0.332) | 0.132 (0.125–0.136) | 0.332 (0.331–0.333) | 4.7 |
| Sonnet | incident | 0.086 (0.083–0.091) | 0.392 (0.375–0.416) | 0.090 (0.084–0.097) | 0.381 (0.374–0.386) | 3.0 |
| Haiku | asia | **0.000** (0.000–0.000) | 0.262 (0.262–0.262) | **0.000** (0.000–0.000) | 0.262 (0.262–0.262) | 0.0 |
| Haiku | child | 0.247 (0.228–0.263) | 0.238 (0.225–0.246) | 0.238 (0.192–0.298) | 0.171 (0.160–0.177) | 6.7 (0.0–13.0) |
| Haiku | insurance | 0.204 (0.181–0.218) | 0.295 (0.276–0.328) | 0.258 (0.224–0.285) | 0.328 (0.314–0.354) | 15.0 |
| Haiku | incident | 0.093 (0.081–0.109) | 0.414 (0.368–0.484) | 0.106 (0.068–0.150) | 0.306 (0.260–0.373) | 2.0 |
| gpt-oss:20b | asia | 0.173 | 0.305 | 0.214 | 0.286 | 6.0 |
| gpt-oss:20b | child | 0.256 | 0.279 | — | — | — |
| gpt-oss:20b | insurance | 0.239 | 0.346 | — | — | — |
| gpt-oss:20b | incident | 0.118 | 0.313 | 0.166 | 0.253 | 12.0 |
| qwen3:8b | asia | 0.176 | 0.218 | 0.087 | 0.246 | 6.0 |
| qwen3:8b | child | 0.286 | 0.184 | — | — | — |
| qwen3:8b | insurance | 0.459 | 0.246 | — | — | — |
| qwen3:8b | incident | 0.184 | 0.235 | — | — | — |

**References.** These are computed on the same queries, with no model involved:

- **uniform:** a story-blind network with uniform tables, whose posterior is uniform over the target's
  states;
- **recalled original:** the true *original* network scored against the twin's tables on the twin's
  queries, which is what a model that recites the original would get.

| Network | Uniform, original | Uniform, twin | Recalled original, twin |
|---|---|---|---|
| asia | 0.373 | 0.218 | **0.262** |
| child | 0.251 | 0.139 | 0.254 |
| insurance | 0.357 | 0.198 | 0.325 |
| incident | 0.328 | 0.206 | 0.358 |

Reading the tables:

1. **Asia is recalled exactly by both Claude models.**
   - **Direct:** all 48 answers are within 0.0005 of the exact posterior. The replies show the models
     recalling the tables and then doing the inference by hand, and the small errors are hand rounding.
   - **Knowledge:** the written networks reproduce all 48 posteriors exactly (error 0.0000) with SHD 0.
     So the recalled tables are the published ones, not only some remembered worked answers.
   - **Twin:** all six knowledge runs give the *same* error vector, equal digit for digit to the
     recalled-original reference (0.262). The models wrote Asia's original tables for the twin.
   - **Replies:** Sonnet's say so (Haiku's make no such statement): "my recollection of its published parameters", and on the twin "the
     textbook parameters as I recall them".
2. **The twin gaps carry no information about recall.** Every model's twin error, on every network,
   is between 0.17 and 0.41, in the same range as the recalled-original reference (0.25–0.36). It is never
   below the story-blind uniform reference (0.14–0.22), which only qwen3:8b on the Asia twin equals: its
   answers there were uniform. A random twin's tables bear no relation to the story, so any network
   that fits the story, recalled or reasoned, is far from them; even a uniform guess is closer. Only on
   Asia does the twin error match the recalled original query by query, which is the recall signal. So Sonnet's gaps (Child +0.13 and +0.19, Insurance
   +0.17 and +0.20, `incident` +0.31 and +0.29, direct and knowledge) measure how far each redraw moved
   each network's tables. Haiku's Child gaps are negative (−0.01 and −0.07).
3. **Child's structure may be recalled.** Sonnet's SHD on Child is 0 in three runs of one prompt,
   against 3.0 on `incident` (13 nodes) and 4.7 on Insurance. Haiku also reached SHD 0 on Child in one
   of its three runs. A 20-node graph rebuilt exactly from one-line descriptions is suggestive. But
   Child is a textbook medical model whose arcs follow from the descriptions, so this data can't
   separate recall from inference.
4. **On the originals, some errors are no better than story-blind.**
   - Haiku's Child errors (0.247 direct, 0.238 knowledge) are about the same as the uniform reference (0.251).
   - qwen3:8b is worse than uniform on Child (0.286) and Insurance (0.459).
   - gpt-oss:20b is about uniform on Child (0.256).
   - Sonnet is well below uniform everywhere: 0.056–0.155 against 0.25–0.36.
5. **Neither open model shows exact recall on any network.** Their best original-network error is
   0.087 (qwen3:8b, Asia, knowledge). Their twin differences go both ways (−0.21 to +0.20) and, per
   item 2, say nothing about recall. Their knowledge arm failed to parse on Child and Insurance, and for
   qwen3:8b on `incident`.

**Who wrote `incident`.** Its tables were added in commit `8ab0c1560` (2026-12-08 UTC), which was
co-authored by Claude Opus 5.5. The tables were most likely chosen by that model *(unverified per
number)*. If so, the Claude results on `incident` measure agreement with a Claude model's own priors:
a best case for plausibility, not a neutral never-seen baseline.

## What this means for LLM tests on Bayesian networks

- **Don't use Asia to measure numeric reasoning from knowledge.** Claude Haiku and Sonnet know its
  tables.
- **Given networks need changed numbers too.** In Experiment 1 the network is *given*. Asia stays
  usable there only if the given tables differ from the published ones. Otherwise a correct answer
  can't show that the model used the given numbers or the tool.
- **Treat the other classic networks as suspect,** with the error band above as the evidence: not
  proven recalled, not proven safe.
- **Procedurally generated benchmarks avoid the problem.** BNqMark's BNqMark-20 uses 78 generated
  binary networks ([Rodriguez & Mihaljević, PGM 2026](https://proceedings.mlr.press/v343/rodriguez26a.html)),
  so this caution applies to tests built on the bnlearn classics, not to BNqMark itself.
- **Recall tests need controls that change the input,** read against stated predictions. Each control
  fixes one query set per graph and scores every version on it:
  1. **Renamed twins:** the original numbers and graph, with the variables and descriptions moved to
     another domain. This removes the cue for recall, but it also changes plausibility.
  2. **Anonymized twins:** the original numbers and graph, with names V1…Vn and no descriptions. This
     gives reasoning from the story nothing to work from.
  3. **Plausible twins:** redrawn tables that keep each parent's sign of influence (Wellman's
     qualitative influences), so the story still fits.
  4. **References and baselines:** report each version next to the uniform reference and, for twins,
     the recalled-original reference. Add never-seen networks whose tables were written by a person
     or by another vendor's model.

  What each kind of model should score, against the uniform (story-blind) reference:

  | Version | Recalls the network | Reasons from the story | Neither |
  |---|---|---|---|
  | Original | near 0 | low | about uniform |
  | Random twin | the recalled-original reference, query by query | above uniform, near the recalled-original reference on average | about uniform |
  | Plausible twin | the recalled-original reference | low | about uniform |
  | Renamed twin | high, unless it recognises the shape | high (the story no longer fits the numbers) | about uniform |
  | Anonymized twin | low only if it recognises the shape | about uniform | about uniform |

## Limits

- **Pilot size:** eight queries per network, three Claude samples and one Ollama run per cell. The
  Asia result (48 of 48 answers within 0.0005, in both arms and both Claude models) is clear, but it
  rests on one network, two models of one vendor and unrecorded model versions. No other difference is tested for
  significance, and none should be until the references above are used.
- **One draw per twin:** one seed per perturbed twin, and different query sets for an original and its
  twin.
- **Hosted vendors:** one (Anthropic), plus two open-weight models from two other vendors. Other
  hosted frontier models are untested here.
- **Model versions:** unknown beyond the aliases ([#2598](https://github.com/UnBBayes/unbbayes/issues/2598)).
- **Never seen:** for `incident`, this rests on it being written for this evaluation in 2026 (see the
  [README](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/README.md)). A model trained on the
  repository after that date could have seen it, and its tables were probably written by a Claude
  model. `ads`, the other network written for the evaluation, has no twin in this pilot.

## Next steps

- **Code:** R1 §T3 pre-registers renamed and plausible twins and never-seen baselines; anonymized
  twins, the two references, fixed query sets per graph and the rule that never-seen networks get
  tables written by a person or another vendor's model (`incident` reported apart for Claude) are
  proposed as an R1 deviation on
  [#1319](https://github.com/UnBBayes/unbbayes/issues/1319). Adding the twins to
  `mcp/eval/run_eval.py` is still open, and so is logging the model versions
  ([#2598](https://github.com/UnBBayes/unbbayes/issues/2598)).
- **More vendors:** repeat with a second hosted frontier vendor.

## References

- Golchin, S., Surdeanu, M. (2024). Time travel in LLMs: tracing data contamination in large language
  models. ICLR 2024. <https://arxiv.org/abs/2308.08493>
- Jin, Z., et al. (2023). CLadder: assessing causal reasoning in language models. NeurIPS 2023.
  <https://arxiv.org/abs/2312.04350>
- Kıcıman, E., Ness, R., Sharma, A., Tan, C. (2023). Causal reasoning and large language models:
  opening a new frontier for causality. arXiv 2305.00050 (to be published in TMLR). <https://arxiv.org/abs/2305.00050>
- Lauritzen, S. L., Spiegelhalter, D. J. (1988). Local computations with probabilities on graphical
  structures and their application to expert systems. *JRSS B* 50(2), 157–224 (the Asia network).
- Mirzadeh, I., et al. (2025). GSM-Symbolic: understanding the limitations of mathematical reasoning in
  large language models. ICLR 2025. <https://arxiv.org/abs/2410.05229>
- Oren, Y., Meister, N., Chatterji, N., Ladhak, F., Hashimoto, T. (2024). Proving test set
  contamination in black-box language models. ICLR 2024. <https://arxiv.org/abs/2310.17623>
- Rodriguez, F., Mihaljević, B. (2026). *BNqMark: Bayesian-Network Inference in Large Language
  Models.* PGM 2026, PMLR 343. <https://proceedings.mlr.press/v343/rodriguez26a.html>
- Scutari, M. *Bayesian Network Repository* (bnlearn). <https://www.bnlearn.com/bnrepository/>
- Wellman, M. P. (1990). Fundamental concepts of qualitative probabilistic networks. *Artificial
  Intelligence* 44(3), 257–303. <https://doi.org/10.1016/0004-3702(90)90026-V>
- Wu, Z., et al. (2024). Reasoning or reciting? Exploring the capabilities and limitations of language
  models through counterfactual tasks. NAACL 2024. <https://aclanthology.org/2024.naacl-long.102>
- Zečević, M., Willig, M., Dhami, D. S., Kersting, K. (2023). Causal parrots: large language models may
  talk causality but are not causal. TMLR. <https://arxiv.org/abs/2308.13067>

## Change log

- 2026-12-12: first draft (#1318).
- 2026-12-23: first research-scientist review (#2556), all findings fixed. Model versions can't be
  recovered (#2598). The twins' different queries and identical prompts are stated. The twin-gap
  reading is replaced by uniform and recalled-original references. `incident`'s authorship and the
  exact error bounds are given. The open-model rows and parse failures, the tiers, related work and the
  predictions table are added.

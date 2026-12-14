# Proof of concept — learning first-order Bayesian models with an elicited prior

> **Handed over to the repository on 13 December 2026** (issues #1719 and #1721), as it stood. This is
> the research lead's pilot, kept for the record: it shaped the method and the thresholds of the
> evaluation plan, so none of its numbers is a confirmation. It is not part of the `mebn-learning`
> package and is not linted or tested with it; the package (`../src/mebn_learning/`) started from
> `mebnlearn/core.py`.
>
> - **Paths.** A path that starts with `../` and names a research note (`../summary.md`,
>   `../approach.md`, `../problem-formulation.md` and others) points to the research notes, which are
>   not in the repository yet. `../evaluation-plan.md` is now `../docs/evaluation-plan.md`, frozen at
>   version 1.0. The sentence below that nothing here touches the UnBBayes checkout was true until
>   this hand-over.
> - **Left out.** The raw result files (`results/raw*.json`, 13 files, 46 MB in all). Each `run.py`
>   writes its own again; the supplements that read `results/raw.json` (`cap_ablation.py`,
>   `oracle_trust.py`, `baselines.py`, `diagnose.py`, `tiers.py`) need that run first.
> - **Kept as produced.** The tables (`results/summary.md`), the logs, the plots and the cached
>   answers of the language models (`results/elicit/`), which are the record of the elicitation.
> - **Two copies of one code.** `exp3b_model_tiers/` is `exp3_real_llm_prior/` run again with more
>   models: six of its files (`run.py`, `baselines.py`, `cap_ablation.py`, `diagnose.py`,
>   `domains.py`, `oracle_trust.py`) are byte-identical copies, and `tiers.py` is new. A change in
>   one copy does not reach the other.

Research code for the MEBN learning research program (`../summary.md`). It is not product code:
it is written to check the derivations of `../problem-formulation.md` and `../approach.md` and to
answer seven questions with numbers. Nothing here touches the UnBBayes checkout.

## What is here

| path | what it is |
|---|---|
| `mebnlearn/core.py` | the language (a finite fragment of MEBN), the generator of random theories with ground truth, the relational Bayesian-Dirichlet score, the exact family posterior and the learned-trust prior |
| `checks.py` | sanity checks of the core against brute force (numerical integration, sampler frequencies, path semantics, normalisation) |
| `exp1_generator_l1/` | generator; learning parents (L1) and context nodes (L2) against two flat baselines |
| `exp2_prior_trust/` | Proposition 2 by simulation; six ways of using a simulated elicitation |
| `exp3_real_llm_prior/` | real language models as the source of the prior, on four named domains and their counter-intuitive twins |
| `exp3b_model_tiers/` | Experiment 3 again with two smaller local models, every result by model tier (small local, mid-size open weights, frontier) |
| `exp4_neural_cpd/` | a neural local distribution against tables over aggregates |
| `exp5_anchored_latent/` | a hidden attribute proposed from outside: identifiability, anchors, model comparison |
| `exp6_fanin_shift/` | training at one number of related instances per entity and testing at another, inside and outside the model class |
| `exp7_ontology_axioms/` | ontology axioms used before counting, ignored, or mined from the data: equivalent properties, a defined class, missing class assertions |

Each experiment folder has a `README.md` (question, setup, result, verdict, limits), a `run.py`
and a `results/` folder with the tables (`summary.md`), the raw numbers (`raw.json`) and the plots.

## Run

Python comes from [uv](https://docs.astral.sh/uv/); the first command creates the environment.
Run from this folder.

```bash
uv run python checks.py
```

```bash
uv run python exp1_generator_l1/run.py
```

```bash
uv run python exp2_prior_trust/run.py
```

```bash
uv run python exp3_real_llm_prior/run.py
```

```bash
uv run --extra neural python exp4_neural_cpd/run.py
```

```bash
uv run python exp5_anchored_latent/run.py
```

```bash
uv run python exp6_fanin_shift/run.py
```

```bash
uv run python exp7_ontology_axioms/run.py
```

Four supplements test consequences of the theory in `approach.md` and compare with the closest
published prior forms. The first two take seconds, the last two about three minutes each:

```bash
uv run python exp2_prior_trust/alpha_sensitivity.py
```

```bash
uv run python exp3_real_llm_prior/oracle_trust.py
```

```bash
uv run python exp3_real_llm_prior/cap_ablation.py
```

```bash
uv run python exp3_real_llm_prior/baselines.py
```

Experiment 3b reads its own cached answers (seven models) and takes about ten minutes in all:

```bash
uv run python exp3b_model_tiers/run.py && uv run python exp3b_model_tiers/cap_ablation.py && uv run python exp3b_model_tiers/tiers.py
```

Every script takes `--quick` for a smoke test. Each full run takes between ten seconds and five
minutes on an 18-core laptop. Experiment 3 reads cached model answers from
`exp3_real_llm_prior/results/elicit/`, so it needs no language model; its README says how to
query the models again. All random seeds are fixed in the scripts.

## What the experiments showed

| # | question | answer | verdict |
|---|---|---|---|
| 1 | Does a relational score recover planted parents better than "join, then learn a flat network"? Can it find a context node? | Slot F1 0.938 against 0.604 (join-flatten) and 0.776 (one row per entity) at the largest size. Join-flatten adds 86 to 100 false parents per 100 families at every size. Gating context recovered exactly in 94% of gated families at the largest size, with no false gates. | **Go** for L1 and L2 with this score. The join-flatten bar is too low; the bar should be the one-row baseline. |
| 2 | How costly is a wrong prior statement, and can trust in the statements be learned? | A wrong "yes" of strength `kappa` nats takes about `exp(2 kappa / d)` observations to undo; a wrong "no" takes about `kappa / I`. Simulation matches the closed form (slopes 1.99 and 0.99 against 2 and 1; twelve thresholds at three values of the BDeu equivalent sample size within 6%). The threshold moves by a factor of about 2,000 between equivalent sample sizes 0.1 and 10. Learned trust equals the uniform prior when statements are useless or adversarial, and is timid on small data when they are good. | **Proposition 2 confirmed numerically.** Constraints from a language model are a gamble; a tempered prior is not. |
| 3 | Is a real language model's prior worth anything? | **It depends on the model; numbers by tier are in row 3b.** With trust learned in the domain only: frontier model (Claude Fable 5.2, of the family that wrote the test structures): +0.17 F1 at 10/30/90 entities (95% interval 0.13 to 0.20), +0.24 with trust carried over from other domains; nothing at 200/600/1800. Local open-weight models: +0.02 to +0.03 on small data for `gemma4:12b` and `gpt-oss:20b`; about −0.02 on larger data for `qwen3.5:9b`, −0.01 for `nemotron-3.5-lightning:30b`. On counter-intuitive twins learned trust stays within 0.01 of the uniform prior, while fixed transferred trust loses 0.22. Supplements: the trust learned from data equals the elicitor's calibration slope computed without data (Proposition 4), for all five models; a cap on the prior at half the score's complexity penalty removes the loss with the weaker local models (worst case −0.009, interval includes zero) and costs the frontier model 0.02 at the two smallest sizes. Against the closest published prior forms inside the same score (fixed and fitted noisy channels, the 2007 energy prior, one learned temperature) the recommended arm is never worse on plausible structures by an interval that excludes zero and is better in 12 to 19 of 25 model-and-size cells; only uncapped transferred trust beats it (by 0.03, frontier model, smallest sizes), and that arm loses 0.22 on twins. | **Worth using with learned, capped trust; measure the model first.** Learning the trust is not new (2003, 2007, two 2026 papers); the first-order setting, the transfer and the cap are. The frontier model's score is inflated by an unknown amount because the same model family wrote the test structures, and the cap was added after the loss was seen on the same domains. |
| 3b | Does the answer depend on the tier of the model, and which safeguard protects the small ones? | Seven models in three tiers, never pooled across tiers. Recommended arm at 10/30/90 entities: **small local** (3B to 12B, four models) +0.033 F1 [+0.017, +0.050], from −0.004 (a 3B model whose statements are at chance) to +0.052; **mid-size open weights** (21B and 33B) +0.030 [+0.009, +0.053], +0.051 and +0.009; **frontier** (one model, same family as the author) +0.205 [+0.167, +0.243]. Nothing above 0.008 at 200/600/1800 in any tier. Among the six open-weight models quality did not follow size (rank correlation 0.31; the 33B model was worse than the 8B one), and the learned trust ranked the seven models exactly as their statement quality did (1.00). On twins the learned trust protects every tier (loss 0.003 to 0.009, against 0.05 to 0.08 for a fixed weight); on plausible worlds the cap protects the small tier (pooled gain +0.009 with it, 0.000 without; −0.009 without it at the largest size). A fixed-weight prior, the usual form in published work, lost 0.034 and 0.023 in the two open-weight tiers even where common sense held, and gained 0.028 with the frontier model. | **Report by tier and measure the model.** Size is a poor guide; the trust learned from data is the measure. The frontier number is one model judged against its own family's structures, local models ran with thinking off, and no frontier model of a second lab was run. |
| 4 | Is a neural local distribution better than a table over aggregates? | Never the best of the three options in any of 24 cells. It beats a table with too poor a vocabulary from 100–300 groundings; a table with the right vocabulary beats it everywhere. | **No-go as a model component; go as a misspecification alarm.** |
| 5 | Can a proposed hidden attribute be learned, named and refused? | Identified with three exchangeable observed children per entity, not with two. A stated direction removes state swapping (from about 50% to 0–1%). BIC accepts a real hidden attribute in 84% of runs at 100 entities and a spurious one in at most 1%. | **Feasible in the simplest case**, which supports hidden attributes as the second method to develop. |
| 6 | Does a learned theory still predict when entities have fewer or more related instances than in training? | Inside the model class, more instances cost nothing (excess log-loss 0.010 nats at four times the training fan-in against 0.013 at the training fan-in) and fewer cost a factor of three to six (0.075 at a third of it), because rows that were rare in training become common. With a count-sensitive mechanism outside the class, the best `ANY` or `MODE` table loses 0.048 nats at the training fan-in and 0.308 at four times that, and more data do not help. Two alarms built from tables see the problem in 14% to 45% of runs; a noisy-or offered as a candidate is chosen by BIC in 84% to 95%. | **A learned theory extrapolates to larger neighbourhoods only if the combination rule is right.** Add a parametric rule to the vocabulary, report the support of each table row, and always test at a second fan-in. |
| 7 | Should the axioms of an ontology be used before learning, ignored, or mined from the same data? | Used first, they cost nothing on clean data and keep class-level structure learnable when 30% of class members are unasserted (the class is chosen in 0.96 of runs against 0.26 at 200 entities; excess log-loss 0.017 against 0.054 nats). Two equivalent properties split the posterior 0.50 to 0.50 and make the named parent a coin flip, with no effect on prediction. A 5% tolerance on exceptions finds axioms despite 2% wrong assertions and also declares a 97% rule an axiom in 0.96 to 1.00 of runs; adopting it loses the true parent (kept in 0.00 of runs against 0.99). | **Stratified, not joint:** ontology axioms before counting, mined regularities as proposals only, the probabilistic part on top. |

## What the experiments do not show

- **No real data.** Every dataset is sampled from a model in the class the learner searches. The
  evaluation plan (`../evaluation-plan.md`) covers real relational data and misspecified models.
- **One kind of shift.** Experiment 6 changes the fan-in of every relation at once and plants one
  mechanism outside the model class (a noisy-or over a count).
- **Small search problems.** At most two parents per child, paths of length two, a known order of
  the templates. An order-free search and larger parent sets are not implemented.
- **One prior strength for the parameters** (BDeu, equivalent sample size 1) in every structure-learning run. Only the Bayes-factor simulation of Experiment 2 was repeated at 0.1 and 10.
- **Language models: one frontier model, of the author's family.** Experiments 3 and 3b ran one hosted model and six local ones (3B to 33B, quantised, thinking off).
  No frontier model of a second lab and no open-weight model above 33B was run; cost and time per model were not measured.
- **No MEBN engine in the loop.** The fragment is scored in Python. Exporting a learned theory to
  UnBBayes and checking that its SSBN gives the same answers is the first engineering step of the
  roadmap.

## Environment used for the reported numbers

Apple M5 Max (18 cores, 128 GB), macOS, uv 0.13, Python 3.11 or later; local models through
Ollama 0.40.19; Claude through headless Claude Code. Reported on 2026-12-13. Exact model names, digests and
settings: `exp3b_model_tiers/README.md`.

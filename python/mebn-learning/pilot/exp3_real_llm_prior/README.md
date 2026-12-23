# Experiment 3 — a real language model's structure prior: what it is worth and whether learned trust is safe

## Question

Experiment 2 used simulated statements. Do real language models produce a structure prior that
helps a first-order learner, how much does the answer depend on the model, and does the learned
trust protect the learner when the domain does not behave the way the model expects?

## Setup

- **Four named domains** (`domains.py`), written by hand before any model was queried: fleet
  maintenance, public procurement, open-source software and port calls. Each has three entity
  types (`s`, `3s` and `9s` entities), three functional relations, 10–11 binary attributes with a
  one-line description, and a "plausible" structure (6–8 attributes with one or two parents,
  including to-many parents with `ANY` or `MODE`).
- **Elicitation.** For every attribute the model sees the domain, the attribute descriptions and
  every type-valid candidate slot in English (400 candidates in all, 42 of them true) and returns
  the probability that the attribute depends *directly* on each. One prompt per attribute,
  temperature 0. Five models: Claude Fable 5.2 (headless Claude Code) and four local models through
  Ollama (`gemma4:12b`, `gpt-oss:20b`, `nemotron-3.5-lightning:30b`, `qwen3.5:9b`). The answers are
  cached in `results/elicit/`, so the experiment reruns without any model.
- **Two worlds per domain.** *Plausible*: data sampled from the plausible structure. *Twin*: same
  names, but every parent set redrawn at random among the slots that are not plausible parents, so
  the model's common sense is wrong about this world.
- **Six ways of using the statements** (prior log-odds as in Experiment 2):

  | arm | trust |
  |---|---|
  | `UNIF` | 0: the statements are ignored |
  | `FACE` | 1: statements at face value |
  | `HARD` | constraints: the two most asserted slots are the parents |
  | `EB` | learned from this domain's data (weak hyperprior centred on 0) |
  | `TRANSFER` | learned on the other three domains (plausible worlds, 200/600/1800 entities), then fixed |
  | `EB+T` | learned from this domain's data, hyperprior centred on the transferred value |

- 12 datasets per domain, world and size; the same datasets for every arm and model. Metrics:
  slot F1 of the median-probability model, with paired bootstrap intervals over datasets, and the
  log-loss of the posterior inclusion probabilities.

**By model tier.** The five models here belong to three tiers: frontier lab model (Claude Fable
5.2), mid-size open weights (`gpt-oss:20b`, `nemotron-3.5-lightning:30b`) and small local
(`gemma4:12b`, `qwen3.5:9b`). `../exp3b_model_tiers/README.md` adds two smaller models and
reports every result by tier. No number in this file should be read as holding for "language
models" in general.

**Read this before the numbers.** The plausible structures were written by the same model family
that produced the best elicitation (this research was done by Claude). Its agreement with them
is therefore inflated: it measures how far two samples of the same model agree, not how well the
model knows the world. The four local models are independent of the author, and the twin worlds do
not depend on the author's judgement at all.

## Result

**The statements themselves** (against the plausible structures, no data):

| model | AUROC | slots asserted (p > 0.5) | precision | recall |
|---|---|---|---|---|
| Claude Fable 5.2 (see the warning above) | 0.975 | 45 | 0.69 | 0.74 |
| gemma4:12b | 0.815 | 39 | 0.49 | 0.45 |
| gpt-oss:20b | 0.799 | 63 | 0.33 | 0.50 |
| qwen3.5:9b | 0.705 | 62 | 0.37 | 0.55 |
| nemotron-3.5-lightning:30b | 0.703 | 83 | 0.29 | 0.57 |

Between three in ten and a half of the false assertions (29% to 52%, by model) name an indirect
ancestor, or the right attribute through the wrong path.

**Plausible worlds: slot F1** (UNIF is the same for every model):

| model | entities | UNIF | FACE | HARD | EB | TRANSFER | EB+T |
|---|---|---|---|---|---|---|---|
| Claude Fable 5.2 | 10/30/90 | 0.588 | 0.658 | 0.699 | 0.754 | 0.824 | 0.810 |
| | 50/150/450 | 0.883 | 0.908 | 0.699 | 0.930 | 0.943 | 0.941 |
| | 200/600/1800 | 0.970 | 0.973 | 0.699 | 0.968 | 0.968 | 0.968 |
| gemma4:12b | 10/30/90 | 0.588 | 0.566 | 0.469 | 0.617 | 0.645 | 0.636 |
| | 50/150/450 | 0.883 | 0.868 | 0.469 | 0.883 | 0.894 | 0.891 |
| | 200/600/1800 | 0.970 | 0.956 | 0.469 | 0.961 | 0.960 | 0.959 |
| gpt-oss:20b | 10/30/90 | 0.588 | 0.587 | 0.418 | 0.610 | 0.628 | 0.625 |
| | 200/600/1800 | 0.970 | 0.966 | 0.418 | 0.972 | 0.970 | 0.973 |
| qwen3.5:9b | 10/30/90 | 0.588 | 0.555 | 0.396 | 0.605 | 0.603 | 0.607 |
| | 200/600/1800 | 0.970 | 0.924 | 0.396 | 0.951 | 0.938 | 0.946 |
| nemotron-3.5-lightning:30b | 10/30/90 | 0.588 | 0.543 | 0.303 | 0.583 | 0.594 | 0.581 |
| | 200/600/1800 | 0.970 | 0.932 | 0.303 | 0.959 | 0.958 | 0.959 |

**Twin worlds: slot F1** (common sense is wrong):

| model | entities | UNIF | FACE | HARD | EB | TRANSFER | EB+T |
|---|---|---|---|---|---|---|---|
| Claude Fable 5.2 | 10/30/90 | 0.471 | 0.358 | 0.022 | 0.472 | 0.247 | 0.448 |
| | 200/600/1800 | 0.957 | 0.939 | 0.022 | 0.957 | 0.898 | 0.956 |
| gemma4:12b | 10/30/90 | 0.471 | 0.327 | 0.053 | 0.461 | 0.426 | 0.461 |
| qwen3.5:9b | 10/30/90 | 0.471 | 0.310 | 0.057 | 0.464 | 0.416 | 0.459 |

What the paired comparisons against `UNIF` say (`results/summary.md` has every interval):

1. **A strong elicitor is worth a great deal when data are scarce.** With the Claude statements
   the learned trust adds 0.167 F1 at 10/30/90 entities (95% interval 0.128 to 0.201) and 0.047 at
   50/150/450; the gain is gone by 200/600/1800 (−0.001), where the data alone suffice. Of the
   slots it adds to the model at the four smaller sizes, 88% to 96% are true.
2. **A mid-quality local model gives a small gain on small data and nothing later.** gemma4 and
   gpt-oss add 0.02 to 0.03 at the two smallest sizes and stay within 0.01 of `UNIF` after.
3. **A weak model costs a little.** With qwen3.5 and nemotron (AUROC 0.70) the learned trust does
   not fall to zero, because the statements are informative on average, yet the model is 0.02 F1
   *worse* than `UNIF` from 50/150/450 entities up (qwen: −0.018, −0.024, −0.019, all intervals
   excluding zero). The inclusion probabilities are also slightly worse calibrated (log-loss 0.034
   against 0.027 at the largest size). Clipping the stated probabilities to [0.1, 0.9] or
   [0.2, 0.8] does not change this (`results/summary_clip0.1.md`, `summary_clip0.2.md`).
4. **Where that loss comes from** (`results/diagnose.md`): almost all the wrongly added slots are
   a confident assertion (0.90–0.95) about a root attribute of the smallest entity type, which has
   a single candidate parent and only `s` entities to refute it, for example "the workload of a
   depot depends on its tooling level". This is Proposition 2 in the wild: at trust 0.85 a stated
   0.95 is worth 2.5 nats, which about 90 observations override half the time.
5. **Learned trust protects against a world that defies common sense.** On twins `EB` is within
   0.010 F1 of `UNIF` for every model and size, while face-value trust loses 0.09 to 0.16 at the
   smallest size and constraints are useless (0.02 to 0.08).
6. **Trust carried over from other domains is the best small-data arm, and the most dangerous.**
   With the Claude statements `TRANSFER` reaches 0.824 at the smallest size (+0.236), because ten
   entities cannot establish the trust that three other domains already have. On twins the same
   fixed trust loses 0.224. `EB+T`, which starts from the transferred value and lets the data move
   it, keeps most of the gain (+0.222) and limits the loss on twins to 0.023 at the smallest size
   and 0.006 or less from 20/60/180 up (for the other models: at most 0.012, then 0.007).

7. **The learned trust is the elicitor's calibration slope** (`oracle_trust.py`,
   `results/oracle_trust.md`; `approach.md`, Proposition 4). The trust that maximises the *prior*
   probability of the true slot sets can be computed from the statements and the plausible
   structures alone, with no data. It agrees with what the learner found from data, to the
   resolution of the grid:

   | model | oracle trust (assertions, denials) | transferred by the learner | learned inside a domain, largest size |
   |---|---|---|---|
   | Claude Fable 5.2 | 3.75, 1 | 3.75 to 4, 0.75 to 1.25 | 3 (the top of that arm's grid), 0.75 |
   | gemma4:12b | 1.75, 0 | 1.75, 0 to 0.25 | 1.5, 0 |
   | gpt-oss:20b | 1.75, 0.25 | 1.5 to 1.75, 0 to 0.25 | 1.5, 0 |
   | nemotron-3.5-lightning:30b | 0.75, 0 | 0.75, 0 | 0.75, 0 |
   | qwen3.5:9b | 0.75, 0 | 0.75 to 1, 0 | 0.75, 0 |

   Two things follow. Denials from the four local models deserve no trust at all (each states a
   probability below 0.1 for 7 to 19 of the 42 true slots; the Claude statements do so for none).
   And the small loss with the weak models is not a badly estimated trust: the learner finds the
   best single slope, and one slope cannot repair an elicitor whose confident assertions are often
   wrong (qwen3.5 and nemotron state more than 0.8 for 34 and 41 false slots, against 1 for the
   Claude statements).

8. **A cap on the prior that grows with the data removes the loss with weak models**
   (`cap_ablation.py`, `results/cap_ablation.md`; `approach.md`, consequence C6). Finding 4 names
   the mechanism, and Proposition 2 gives the remedy: do not let a statement be worth more than a
   fraction ρ of the complexity penalty of the score, `prior log-odds ≤ ρ · (d/2) · log N_A`,
   where `N_A` is the number of child entities. Then every false assertion is dropped as the data
   grow, however confident it was. Two values were fixed from the theory before the run, ρ = 1
   and ρ = 0.5. Paired difference in slot F1 against `UNIF`, plausible structures, for `EB+T`
   without the cap → with ρ = 0.5:

   | model | 10/30/90 | 20/60/180 | 50/150/450 | 100/300/900 | 200/600/1800 |
   |---|---|---|---|---|---|
   | Claude Fable 5.2 | +0.222 → +0.205 | +0.157 → +0.136 | +0.058 → +0.055 | +0.025 → +0.031 | −0.001 → +0.008 |
   | gemma4:12b | +0.049 → +0.052 | +0.038 → +0.045 | +0.008 → +0.014 | +0.004 → +0.013 | −0.011 → +0.000 |
   | gpt-oss:20b | +0.038 → +0.051 | +0.030 → +0.036 | +0.013 → +0.013 | +0.012 → +0.010 | +0.003 → +0.003 |
   | nemotron-3.5-lightning:30b | −0.007 → +0.009 | −0.007 → +0.006 | −0.016 → −0.009 | −0.008 → −0.004 | −0.011 → −0.004 |
   | qwen3.5:9b | +0.020 → +0.040 | +0.009 → +0.025 | −0.023 → −0.003 | −0.024 → −0.005 | −0.024 → −0.001 |

   With ρ = 0.5 no model at any size is below `UNIF` by an interval that excludes zero (the
   worst point estimate is −0.009), and the three weaker models gain more at the smallest sizes
   than without the cap. The price is paid by the strongest elicitor where its statements matter
   most: 0.017 and 0.021 F1 at the two smallest sizes. The same holds for `EB` (qwen3.5: −0.018,
   −0.024, −0.019 become −0.006, −0.010, −0.001). ρ = 1 is not enough (qwen3.5 with `EB+T`:
   −0.015, −0.020, −0.020, intervals excluding zero), as the theory predicts: at ρ = 1 the
   probability of keeping a false assertion does not fall with the data. On twins the cap changes
   little for `EB` and `EB+T` (the largest change is with the Claude statements at the smallest
   size, −0.023 → −0.034) and reduces the loss of `TRANSFER` without curing it (−0.224 → −0.157).

   Read this with care: the cap was derived from the theory, but it was added after the loss had
   been seen on these same four domains. It is an ablation, not a confirmation.

9. **Against the closest published prior forms the recommended arm holds up; the form of the
   prior matters little, where the trust comes from matters a lot** (`baselines.py`,
   `results/baselines.md`). Learning how far to trust structure statements is not new (see
   `approach.md`, §2.5), so the closest earlier forms were put inside the same exact score, with
   the same candidates, statements and datasets:

   | arm | what it is |
   |---|---|
   | `CH-FIX` | binary noisy channel with a fixed match probability of 0.8 (the fixed-channel control of Xu and Corter 2026) |
   | `CH-ML` | binary noisy channel with two fitted error rates, asserting a non-parent and missing a parent (the expert model of Richardson and Domingos 2003) |
   | `CH-T` | the same channel with rates fitted on the other three domains |
   | `WH07` | energy prior of Werhli and Husmeier 2007, one strength, integrated out under a uniform hyperprior |
   | `TEMPER-1` | stated logit times one learned temperature (the form of Shan and Zhou 2026) |
   | `EB0` | two temperatures, plain maximum likelihood (`EB` without its sceptical hyperprior) |

   Mean paired difference in slot F1 against `UNIF` over the five sizes (plausible structures /
   twins):

   | model | `CH-FIX` | `CH-ML` | `CH-T` | `WH07` | `TEMPER-1` | `EB` | `TRANSFER` | `EB+T` capped |
   |---|---|---|---|---|---|---|---|---|
   | Claude Fable 5.2 | +0.026 / −0.036 | +0.046 / −0.002 | +0.054 / −0.083 | +0.078 / −0.008 | +0.063 / −0.000 | +0.071 / +0.000 | +0.098 / −0.148 | +0.087 / −0.009 |
   | gemma4:12b | +0.005 / −0.032 | +0.013 / −0.004 | +0.010 / −0.029 | +0.005 / −0.008 | +0.005 / −0.001 | +0.012 / −0.002 | +0.021 / −0.030 | +0.025 / −0.003 |
   | gpt-oss:20b | +0.007 / −0.024 | +0.012 / −0.002 | +0.020 / −0.017 | +0.007 / −0.005 | +0.003 / −0.001 | +0.013 / −0.001 | +0.018 / −0.018 | +0.023 / −0.001 |
   | nemotron-3.5-lightning:30b | −0.009 / −0.042 | −0.015 / −0.003 | −0.009 / −0.033 | −0.011 / −0.008 | −0.008 / −0.003 | −0.008 / −0.003 | −0.006 / −0.025 | −0.000 / −0.003 |
   | qwen3.5:9b | −0.008 / −0.044 | −0.008 / −0.004 | −0.012 / −0.051 | −0.012 / −0.009 | −0.009 / −0.003 | −0.007 / −0.003 | −0.013 / −0.048 | +0.011 / −0.005 |

   Worst single cell against `UNIF` (any model, any size; plausible / twins): `CH-FIX` −0.020 /
   −0.089; `CH-ML` −0.022 / −0.018; `CH-T` −0.027 / −0.142; `WH07` −0.029 / −0.033; `TEMPER-1`
   −0.022 / −0.013; `EB` −0.024 / −0.010; `TRANSFER` −0.032 / −0.224; capped `EB+T` −0.009 /
   −0.034.

   What this says:

   - **Form.** Among the arms that learn inside the domain the differences are small. Keeping the
     stated probability beats cutting it at one half (`CH-ML` is below `EB0` by an interval that
     excludes zero in 7 of 25 model-and-size cells and above it in 2), two temperatures beat one
     (8 and 3), and the 2007 energy prior with its strength integrated out matches two
     temperatures for the strongest model (+0.078 both) while being a little less safe on twins
     (worse than `EB0` in 5 cells, by up to 0.025).
   - **Fixed against learned.** A generic fixed channel wastes a strong elicitor (+0.026 where
     the learned arms give +0.05 to +0.09) and has no protection on twins (−0.024 to −0.044 on
     average for every model). A trust fixed at the value learned for this elicitor elsewhere
     (`TRANSFER`, `CH-T`) is the best arm in an ordinary domain and the worst in a perverse one.
   - **The recommended arm.** On plausible structures the capped `EB+T` is never below a baseline
     by an interval that excludes zero, except `TRANSFER` with the strongest model at the two
     smallest sizes (−0.032 and −0.034). It is above `UNIF` in 14 of 25 cells, above `CH-FIX` in
     13, `CH-ML` in 19, `CH-T` in 17, `WH07` in 12, `TEMPER-1` in 13 and `EB` in 18. It is the
     only arm that does not lose on average with the two weak models. On twins it is never
     better than `UNIF` and is worse in 4 of 25 cells (at most −0.034); the arms that learn only
     inside the domain are safer there (at most −0.010 to −0.018), the fixed and transferred ones
     far worse.

   Limits of this comparison: these are the prior forms of those papers inside our score, not
   their systems (no search over graphs, one statement per slot where Xu and Corter use repeated
   reports, type-II maximum likelihood where Richardson and Domingos cross-validate), and the
   recommended arm was designed on these four domains, so its margin is optimistic.

## Verdict

**The prior is worth using, with learned trust and a strong model, and its value is where the
theory says: small data.** The size of the gain is set by the quality of the elicitor (from +0.17
to about zero, and slightly negative for the weakest models), so the elicitor has to be measured,
not assumed. Constraints taken from a language model are never the right choice here. Carrying
trust across domains as a hyperprior (`EB+T`) is the best overall policy found, and with the cap
of finding 8 (ρ = 0.5) it is the form of Method A recommended in `approach.md`.

Learning the trust is not what is new here (finding 9 and `approach.md`, §2.5): what the
experiment adds is that, for a first-order model, the gain comes from trust carried over from
other domains, the safety from revising it inside the domain, and the absence of loss with weak
models from the cap.

Three results temper the claim. Without the cap, learned trust is not harmless with a weak elicitor
(about −0.02 F1, from confident false assertions on the smallest entity type); the cap removed
that loss here, but it has been tried on these four domains only, and the learner must in any
case show which edges rest on the prior and not on the data. And the headline gain comes from the
model whose agreement with the truth is inflated by authorship; the independent models show gains
of 0.02 to 0.06 at most. And safety has a price: the recommended arm gives up 0.03 F1 to the
uncapped transferred trust with the strongest model, and loses up to 0.034 on twins where the
purely in-domain learners lose 0.01. The gain on real data with an independent truth is the
first thing the evaluation plan measures.

## Limits

- Four domains, all written by one author, all binary attributes: 37 attributes with at least one
  candidate parent, 26 of them with a true parent.
- The plausible structures are one reasonable choice; some "false" assertions are defensible
  beliefs about the real world (for example that funded organisations have stricter review).
- The transferred trust for the Claude statements sits at the edge of the search grid (4.0), so
  its optimum may be higher.
- The template order is given to the learner, and the candidates of an attribute are the earlier
  attributes only. One prompt wording, one temperature, no repeated sampling of the model.

## Run

```bash
uv run python exp3_real_llm_prior/run.py
```

About two minutes on 18 cores, using the cached statements. Other commands:

```bash
uv run python exp3_real_llm_prior/run.py --elicit ollama:gemma4:12b
```

```bash
uv run python exp3_real_llm_prior/run.py --clip 0.1
```

```bash
uv run python exp3_real_llm_prior/diagnose.py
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

The last two re-score every dataset under extra arms and take about three minutes each.

`--elicit` queries a model again (`ollama:<model>` needs a local Ollama server;
`claude:<model>` needs the Claude Code command-line tool).

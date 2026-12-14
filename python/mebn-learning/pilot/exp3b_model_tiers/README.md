# Experiment 3b — the elicited prior by model tier

Run on 13 December 2026, after Rommel's remark that small local models and frontier models from
research labs should give quite different results. It is Experiment 3 again, with two smaller
local models added and every result reported by tier. Pilot only: same four design domains, same
seeds, same prompt as Experiment 3.

## Question

Does the value of a language model's structure statements depend on the tier of the model, does
the learner's trust follow that, and which safeguard protects the small models?

## Setup

Everything is as in `../exp3_real_llm_prior/README.md` (four hand-written domains, 400 candidate
slots of which 42 are true, one prompt per attribute, 12 datasets per domain, world and size).
The scripts here are copies, so Experiment 3's files stay as they were. `tiers.py` is new.

```mermaid
flowchart LR
    Q["37 prompts per model<br/>one per attribute"] --> S["statements<br/>400 stated probabilities"]
    S --> T["trust learned from data<br/>(assertions, denials)"]
    D["data sampled from the<br/>plausible or the twin world"] --> T
    T --> C["cap: at most half the<br/>complexity penalty"]
    C --> P["structure posterior"]
    D --> P
    P --> R["slot F1 against<br/>no statements"]
```

**Tiers, fixed by size and hosting before looking at results.**

| tier | definition | models in this run | parameters | file | weights | answered |
|---|---|---|---|---|---|---|
| **S** small local | open weights, up to about 12 billion parameters; runs on an ordinary laptop | `llama3.2:latest` (a80c4f17acd5) | 3.2B | 2.0 GB | Q4_K_M | 397 of 400 |
| | | `qwen3:8b` (500a1f067a9f) | 8.2B | 5.2 GB | Q4_K_M | 400 |
| | | `qwen3.5:9b` (d63f830f28d5) | 9.7B | 7.6 GB | nvfp4 | 400 |
| | | `gemma4:12b` (c7597fc90b86) | 12.4B | 7.7 GB | nvfp4 | 400 |
| **M** mid-size open weights | open weights, 20 billion parameters and more; runs on a workstation | `gpt-oss:20b` (f38aa0c53da5) | 20.9B | 13 GB | MXFP4 | 400 |
| | | `nemotron-3.5-lightning:30b` (29a422b3cf50) | 32.9B | 19 GB | nvfp4 | 400 |
| **F** frontier lab model | hosted by a research lab | Claude Fable 5.2 (`claude-fable-5-2`, headless Claude Code, no tools) | not published | hosted | — | 400 |

Local models ran through Ollama 0.40.19 on an Apple M5 Max with `temperature 0`, `seed 1`, JSON
output and **thinking switched off**. All answers were collected on 13 December 2026 and are
cached in `results/elicit/`. The three slots that `llama3.2` left unanswered count as 0.5.

```bash
uv run python exp3b_model_tiers/run.py --elicit ollama:llama3.2:latest,ollama:qwen3:8b
uv run python exp3b_model_tiers/cap_ablation.py
uv run python exp3b_model_tiers/oracle_trust.py
uv run python exp3b_model_tiers/tiers.py          # writes results/tiers.md
```

The five models of Experiment 3 give the same numbers here as there (for example +0.205, +0.052,
+0.051, +0.040 and +0.009 for the recommended arm at the smallest size).

## Results by tier

Slot F1 of the recommended arm (trust learned in the domain around the value carried from the
other three domains, capped at 0.5) minus no statements. 95% intervals, paired bootstrap over
datasets. A tier line pools the models of that tier; nothing is pooled across tiers.

| tier | model | statement quality (AUROC against the author) | trust carried (assertions) | gain at 10/30/90 entities | gain at 200/600/1800 | twin worlds, all sizes | twin worlds, smallest size |
|---|---|---|---|---|---|---|---|
| S | llama3.2 (3.2B) | 0.483 | 0.25 | −0.004 [−0.010, 0.000] | 0.000 | −0.001 | −0.002 |
| S | qwen3:8b | 0.766 | 1.25 | +0.041 [+0.015, +0.069] | 0.000 | −0.003 | −0.011 |
| S | qwen3.5:9b | 0.705 | 1 | +0.040 [+0.016, +0.064] | −0.001 | −0.005 | −0.010 |
| S | gemma4:12b | 0.815 | 1.75 | +0.052 [+0.030, +0.077] | 0.000 | −0.004 | −0.010 |
| **S** | **four models** | | | **+0.033 [+0.017, +0.050]** | 0.000 [−0.004, +0.005] | −0.003 [−0.005, −0.002] | −0.008 [−0.016, −0.002] |
| M | gpt-oss:20b | 0.799 | 1.625 | +0.051 [+0.024, +0.078] | +0.003 | −0.001 | −0.010 |
| M | nemotron-3.5-lightning:30b | 0.703 | 0.75 | +0.009 [−0.010, +0.030] | −0.004 | −0.004 | −0.005 |
| **M** | **two models** | | | **+0.030 [+0.009, +0.053]** | 0.000 [−0.005, +0.004] | −0.003 [−0.005, 0.000] | −0.008 [−0.018, +0.001] |
| **F** | **Claude Fable 5.2** | 0.975 | 4 | **+0.205 [+0.167, +0.243]** | +0.008 [+0.001, +0.016] | −0.009 [−0.014, −0.005] | −0.034 [−0.054, −0.015] |

**The tier F line measures a model against structures written by its own family.** The plausible
structures were written by Claude, so the 0.975 and the +0.205 include agreement of a model
family with itself. By how much is not known: this run cannot measure it (finding 7).

## Findings

1. **Among open-weight models, quality did not follow size.** Statement quality against the
   author's structures was 0.483, 0.766, 0.705, 0.815, 0.799 and 0.703 for 3.2B, 8.2B, 9.7B,
   12.4B, 20.9B and 32.9B parameters: rank correlation with size 0.31 over six models. The 33B
   model was worse than the 8B one. Tier M was not better than tier S (+0.030 against +0.033).
2. **The trust followed quality, not size.** The trust the learner carried from the other domains
   ranked the seven models exactly as their statement quality did (rank correlation 1.00; 0.98
   for the trust learned inside a domain at the largest size; 0.31 with size). The learner needs
   no ground truth for this: it learns the trust from data. For the 3B model, whose statements
   were at chance, it learned trust 0 inside a domain (0.25 carried from the others), the same
   value the truth gives (`results/oracle_trust.md`), and its result stays within 0.004 of the
   result without statements.
3. **The benefit is on small data, in every tier that has one.** At 200/600/1800 entities no tier
   gains more than 0.008.
4. **Two safeguards, with different jobs.**

   | world | what is compared | tier S | tier M | tier F |
   |---|---|---|---|---|
   | twin (common sense is wrong), all sizes | recommended, capped | −0.003 | −0.003 | −0.009 |
   | | learned trust, no cap | −0.004 | −0.003 | −0.007 |
   | | carried trust, not revised | −0.028 | −0.024 | −0.155 |
   | | face value (fixed weight 1) | −0.078 | −0.074 | −0.054 |
   | | constraints | −0.730 | −0.706 | −0.761 |
   | plausible, all sizes | recommended, capped | +0.009 [+0.005, +0.013] | +0.006 [+0.001, +0.011] | +0.074 |
   | | learned trust, no cap | 0.000 [−0.004, +0.005] | 0.000 [−0.005, +0.005] | +0.078 |
   | | face value | −0.034 | −0.023 | +0.028 |
   | plausible, largest size | recommended, capped | 0.000 | 0.000 | +0.008 |
   | | learned trust, no cap | −0.009 [−0.013, −0.004] | −0.004 [−0.008, +0.001] | −0.001 |

   When the model's common sense is wrong, **learning the trust from the data** is what protects:
   with or without the cap the loss is 0.003 to 0.009, against 0.05 to 0.08 for a fixed weight.
   When common sense is right, **the cap** is what protects the small tiers: without it the
   pooled gain of tier S is zero and it loses 0.009 at the largest size, because a weak model's
   false assertions are never dropped; with it tier S keeps +0.009 and loses nothing at the
   largest size. In tier F the cap costs 0.004 pooled.
5. **A fixed-weight prior paid only with the frontier model.** Statements at face value, which
   is how most published methods use a language model, lost 0.034 (S) and 0.023 (M) even where
   the model's common sense was right, and gained 0.028 in tier F.
6. **The largest loss under wrong common sense was in tier F** (−0.034 at the smallest size,
   against −0.008 in S and M). The learner carries more trust for a better model (4 against 0.25
   to 1.75), so it pays more when that model is wrong about a domain. Carried trust that is never
   revised lost 0.155 in tier F.
7. **The contamination of the tier F number cannot be sized here.**

   | check | number | what it says |
   |---|---|---|
   | rank agreement of each model's statements with the author's structures | Claude 0.51; gemma4 0.44; gpt-oss 0.33; qwen3 0.29; qwen3.5 0.24; nemotron 0.23; llama3.2 −0.03 | the same-family model agrees most with the author |
   | rank agreement between models | Claude with gemma4 0.65, gpt-oss 0.56, qwen3 0.54; gemma4 with gpt-oss 0.61 | the models the author's structures rank high also agree most with each other, so the reference is not only one family's taste |
   | the two models of one maker (qwen3, qwen3.5) | 0.47; each agrees more with a model of another maker (0.57, 0.58) | no sign here that one maker's models agree more with each other; one pair only |
   | mean statement of five open-weight models against the author | AUROC 0.830, against 0.815 for the best single one and 0.975 for Claude | a gap of 0.15 that is either quality or shared authorship |

   Agreement between models is not truth. Only test structures that no elicitor's family wrote,
   or real data, can size the inflation (`../../evaluation-plan.md`, §2.2 and H10).

## What this does not show

- **One frontier model, and it shares a family with the author.** No model of a second lab was
  run. Tier F is one contaminated number.
- **Two models in tier M, none above 33B.** "Mid-size" open-weight models of 70B and more were
  not run; they need a download that was not asked for.
- **Thinking was off for the local models**, and the weights were quantised. A local model
  allowed to reason might do better; this was not tried. The tiers therefore differ in more than
  size.
- **One prompt, written once, by the family of the tier F model.** A prompt that suits small
  models better (one candidate per question, for example) was not tried.
- **The design domains.** Every caveat of Experiment 3 applies: the cap was chosen on these
  domains, so nothing here is a confirmation.
- **Cost and time were not measured.** By file times, each local model answered its 37 prompts
  in under about 75 seconds with thinking off; the hosted model's time and tokens were not
  recorded.

## Files

`results/tiers.md` (all tables), `results/summary.md` (Experiment 3's report for seven models),
`results/cap_ablation.md`, `results/oracle_trust.md`, `results/elicit/` (cached answers, one file
per model), `results/raw.json`, `results/raw_cap.json`.

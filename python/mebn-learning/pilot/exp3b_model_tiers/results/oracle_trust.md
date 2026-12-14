# Experiment 3, supplement: the statements, and the trust they deserve

## 1. Stated probabilities on true and false candidate slots

| model | candidates | true | true stated > 0.5 | true stated < 0.1 | false stated > 0.5 | false stated > 0.8 | false stated < 0.1 | mean stated logit |
|---|---|---|---|---|---|---|---|---|
| claude_claude_fable_5_2 | 400 | 42 | 31 | 0 | 14 | 1 | 244 | -2.30 |
| ollama_gemma4_12b | 400 | 42 | 19 | 14 | 20 | 4 | 311 | -3.10 |
| ollama_gpt_oss_20b | 400 | 42 | 21 | 7 | 42 | 5 | 219 | -2.14 |
| ollama_llama3.2_latest | 400 | 42 | 1 | 40 | 5 | 0 | 330 | -3.64 |
| ollama_nemotron_3.5_lightning_30b | 400 | 42 | 24 | 13 | 59 | 41 | 251 | -2.18 |
| ollama_qwen3.5_9b | 400 | 42 | 23 | 19 | 39 | 34 | 305 | -2.39 |
| ollama_qwen3_8b | 400 | 42 | 19 | 8 | 36 | 6 | 188 | -2.28 |

## 2. Oracle trust (statements and truth only) against learned trust (data)

Trust is (assertions, denials). 'Oracle' maximises the prior probability of the true slot sets over the grid 0 to 4; the bracket is the range within 2 log units of the maximum. 'Gain' is the log prior probability of the truth at the oracle trust minus that at trust 0.

| model | oracle, assertions | oracle, denials | gain | oracle on three domains (range over held-out domain) | transferred by the learner (range) | learned inside a domain, largest size (median) |
|---|---|---|---|---|---|---|
| claude_claude_fable_5_2 | 3.75 [3, 4] | 1 [0.5, 1.75] | 79.6 | (3.5 to 4, 1 to 1.25) | (3.75 to 4, 0.75 to 1.25) | (3, 0.75) |
| ollama_gemma4_12b | 1.75 [1.25, 2] | 0 [0, 0.25] | 25.0 | (1.5 to 1.75, 0 to 0.25) | (1.75, 0 to 0.25) | (1.5, 0) |
| ollama_gpt_oss_20b | 1.75 [1.25, 2] | 0.25 [0, 0.25] | 25.0 | (1.5 to 1.75, 0 to 0.25) | (1.5 to 1.75, 0 to 0.25) | (1.5, 0) |
| ollama_llama3.2_latest | 0 [0, 1.25] | 0 [0, 0] | 0.0 | (0 to 0.25, 0) | (0 to 0.5, 0) | (0, 0) |
| ollama_nemotron_3.5_lightning_30b | 0.75 [0.5, 0.75] | 0 [0, 0] | 12.9 | (0.5 to 0.75, 0) | (0.75, 0) | (0.75, 0) |
| ollama_qwen3.5_9b | 0.75 [0.75, 1] | 0 [0, 0] | 20.6 | (0.75 to 1, 0) | (0.75 to 1, 0) | (0.75, 0) |
| ollama_qwen3_8b | 1.25 [1, 1.5] | 0 [0, 0.25] | 14.7 | (1 to 1.5, 0) | (1 to 1.5, 0 to 0.25) | (1.25, 0) |

The in-domain column uses the main run's `EB` arm, whose grid stops at 3 and whose hyperprior (rate 0.5) pulls towards 0.

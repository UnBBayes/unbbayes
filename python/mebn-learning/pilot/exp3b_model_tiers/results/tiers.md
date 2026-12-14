# Experiment 3b: the elicited prior by model tier

Seven models, 400 candidate slots, 42 of them true in the hand-written structures. Slot F1, micro-averaged over four domains and 12 datasets per domain and size. Intervals: 95%, paired bootstrap over datasets. Tiers are never pooled.

## 1. The statements, and the trust the learner gives them

'Against the author' uses the hand-written structures, whose author is of the frontier model's family. 'Against the other open-weight models' uses as reference the 42 slots with the highest mean stated probability among the open-weight models other than the one scored: it measures agreement between models, not truth.

| tier | model | size | AUROC against the author | AUROC against the other open-weight models | asserted (p > 0.5) | precision | recall | trust carried from other domains (assertions, denials; median) | trust learned in the domain at the largest size (median) |
|---|---|---|---|---|---|---|---|---|---|
| S | llama3.2 (3B) | 2.0 GB | 0.483 | 0.470 | 6 | 0.17 | 0.02 | (0.25, 0) | (0, 0) |
| S | qwen3:8b | 5.2 GB | 0.766 | 0.887 | 55 | 0.35 | 0.45 | (1.25, 0) | (1.25, 0) |
| S | qwen3.5:9b | 7.6 GB | 0.705 | 0.940 | 62 | 0.37 | 0.55 | (1, 0) | (0.75, 0) |
| S | gemma4:12b | 7.7 GB | 0.815 | 0.948 | 39 | 0.49 | 0.45 | (1.75, 0) | (1.5, 0) |
| M | gpt-oss:20b | 13 GB | 0.799 | 0.912 | 63 | 0.33 | 0.50 | (1.625, 0.25) | (1.5, 0) |
| M | nemotron-3.5-lightning:30b | 19 GB | 0.703 | 0.935 | 83 | 0.29 | 0.57 | (0.75, 0) | (0.75, 0) |
| F | Claude Fable 5.2 | hosted | 0.975 | 0.913 | 45 | 0.69 | 0.74 | (4, 1) | (3, 0.75) |

## 2. Benefit: plausible worlds, recommended arm (learned trust, carried over, capped at 0.5) minus no statements

| tier | model | 10/30/90 entities | two smallest sizes | 50/150/450 | 200/600/1800 | all five sizes |
|---|---|---|---|---|---|---|
| S | llama3.2 (3B) | -0.004 [-0.010, +0.000] | -0.002 [-0.005, -0.000] | +0.000 [+0.000, +0.000] | +0.000 [+0.000, +0.000] | -0.001 [-0.002, -0.000] |
| S | qwen3:8b | +0.041 [+0.015, +0.069] | +0.034 [+0.017, +0.051] | +0.012 [+0.001, +0.022] | +0.000 [-0.004, +0.004] | +0.014 [+0.007, +0.020] |
| S | qwen3.5:9b | +0.040 [+0.016, +0.064] | +0.031 [+0.015, +0.048] | -0.003 [-0.013, +0.007] | -0.001 [-0.008, +0.007] | +0.004 [-0.004, +0.011] |
| S | gemma4:12b | +0.052 [+0.030, +0.077] | +0.048 [+0.032, +0.064] | +0.014 [+0.004, +0.024] | +0.000 [-0.008, +0.009] | +0.018 [+0.012, +0.025] |
| S | **all of tier S** | +0.033 [+0.017, +0.050] | +0.028 [+0.017, +0.039] | +0.006 [-0.000, +0.012] | -0.000 [-0.004, +0.005] | +0.009 [+0.005, +0.014] |
| M | gpt-oss:20b | +0.051 [+0.024, +0.078] | +0.043 [+0.028, +0.059] | +0.013 [+0.003, +0.023] | +0.003 [-0.001, +0.009] | +0.017 [+0.011, +0.023] |
| M | nemotron-3.5-lightning:30b | +0.009 [-0.010, +0.030] | +0.007 [-0.007, +0.022] | -0.009 [-0.021, +0.001] | -0.004 [-0.010, +0.002] | -0.005 [-0.012, +0.001] |
| M | **all of tier M** | +0.030 [+0.009, +0.053] | +0.025 [+0.012, +0.038] | +0.002 [-0.008, +0.011] | -0.000 [-0.005, +0.004] | +0.006 [+0.000, +0.011] |
| F | Claude Fable 5.2 | +0.205 [+0.167, +0.243] | +0.169 [+0.146, +0.192] | +0.055 [+0.040, +0.071] | +0.008 [+0.001, +0.016] | +0.074 [+0.063, +0.087] |

## 3. Safety: twin worlds (the model's common sense is wrong), all five sizes pooled, each arm minus no statements

| tier | model | recommended (capped) | learned, no cap | carried trust, fixed | face value | constraints |
|---|---|---|---|---|---|---|
| S | llama3.2 (3B) | -0.001 [-0.002, +0.000] | -0.001 [-0.002, +0.000] | -0.000 [-0.001, +0.000] | -0.068 [-0.079, -0.058] | -0.769 [-0.793, -0.743] |
| S | qwen3:8b | -0.003 [-0.005, -0.001] | -0.003 [-0.005, -0.001] | -0.024 [-0.030, -0.019] | -0.056 [-0.066, -0.048] | -0.713 [-0.739, -0.687] |
| S | qwen3.5:9b | -0.005 [-0.008, -0.003] | -0.007 [-0.009, -0.004] | -0.053 [-0.058, -0.047] | -0.111 [-0.122, -0.101] | -0.727 [-0.752, -0.700] |
| S | gemma4:12b | -0.004 [-0.007, -0.001] | -0.004 [-0.007, -0.001] | -0.033 [-0.038, -0.027] | -0.072 [-0.083, -0.061] | -0.730 [-0.757, -0.702] |
| S | **all of tier S** | -0.003 [-0.005, -0.002] | -0.004 [-0.005, -0.002] | -0.028 [-0.031, -0.025] | -0.078 [-0.088, -0.068] | -0.730 [-0.756, -0.704] |
| M | gpt-oss:20b | -0.001 [-0.005, +0.002] | -0.001 [-0.005, +0.001] | -0.020 [-0.026, -0.014] | -0.041 [-0.050, -0.033] | -0.705 [-0.730, -0.676] |
| M | nemotron-3.5-lightning:30b | -0.004 [-0.006, -0.001] | -0.005 [-0.007, -0.002] | -0.029 [-0.033, -0.024] | -0.105 [-0.115, -0.094] | -0.708 [-0.733, -0.680] |
| M | **all of tier M** | -0.003 [-0.005, -0.000] | -0.003 [-0.006, -0.001] | -0.024 [-0.029, -0.020] | -0.074 [-0.083, -0.066] | -0.706 [-0.731, -0.679] |
| F | Claude Fable 5.2 | -0.009 [-0.014, -0.005] | -0.007 [-0.011, -0.004] | -0.155 [-0.171, -0.141] | -0.054 [-0.064, -0.045] | -0.761 [-0.786, -0.737] |

## 4. Safety at the smallest size (10/30/90 entities), twin worlds

| tier | model | recommended (capped) | learned, no cap | carried trust, fixed | face value | constraints |
|---|---|---|---|---|---|---|
| S | llama3.2 (3B) | -0.002 [-0.008, +0.001] | -0.002 [-0.008, +0.001] | -0.001 [-0.002, +0.000] | -0.159 [-0.197, -0.121] | -0.457 [-0.509, -0.401] |
| S | qwen3:8b | -0.011 [-0.025, +0.000] | -0.011 [-0.025, +0.000] | -0.036 [-0.054, -0.018] | -0.105 [-0.140, -0.071] | -0.400 [-0.453, -0.348] |
| S | qwen3.5:9b | -0.010 [-0.019, -0.002] | -0.012 [-0.021, -0.004] | -0.055 [-0.070, -0.039] | -0.161 [-0.195, -0.129] | -0.414 [-0.467, -0.362] |
| S | gemma4:12b | -0.010 [-0.021, +0.000] | -0.010 [-0.020, +0.000] | -0.044 [-0.066, -0.024] | -0.144 [-0.183, -0.108] | -0.417 [-0.470, -0.363] |
| S | **all of tier S** | -0.008 [-0.016, -0.002] | -0.009 [-0.016, -0.003] | -0.035 [-0.046, -0.024] | -0.142 [-0.175, -0.111] | -0.418 [-0.470, -0.365] |
| M | gpt-oss:20b | -0.010 [-0.026, +0.005] | -0.010 [-0.026, +0.005] | -0.038 [-0.060, -0.018] | -0.087 [-0.117, -0.056] | -0.392 [-0.446, -0.338] |
| M | nemotron-3.5-lightning:30b | -0.005 [-0.014, +0.001] | -0.008 [-0.016, -0.001] | -0.032 [-0.045, -0.016] | -0.157 [-0.192, -0.123] | -0.395 [-0.449, -0.340] |
| M | **all of tier M** | -0.008 [-0.018, +0.001] | -0.009 [-0.020, -0.000] | -0.035 [-0.049, -0.020] | -0.125 [-0.156, -0.094] | -0.394 [-0.449, -0.343] |
| F | Claude Fable 5.2 | -0.034 [-0.054, -0.015] | -0.023 [-0.041, -0.008] | -0.224 [-0.266, -0.183] | -0.113 [-0.153, -0.077] | -0.449 [-0.499, -0.395] |

## 5. Which safeguard does the work: plausible worlds, all five sizes pooled, each arm minus no statements

| tier | model | recommended (capped) | learned, no cap | carried trust, fixed | face value | constraints |
|---|---|---|---|---|---|---|
| S | llama3.2 (3B) | -0.001 [-0.002, -0.000] | -0.001 [-0.001, +0.000] | +0.000 [+0.000, +0.000] | -0.071 [-0.084, -0.059] | -0.790 [-0.813, -0.765] |
| S | qwen3:8b | +0.014 [+0.007, +0.020] | +0.008 [+0.002, +0.014] | +0.003 [-0.004, +0.009] | -0.005 [-0.012, +0.001] | -0.455 [-0.482, -0.428] |
| S | qwen3.5:9b | +0.004 [-0.004, +0.012] | -0.016 [-0.023, -0.010] | -0.022 [-0.029, -0.015] | -0.050 [-0.060, -0.040] | -0.436 [-0.462, -0.410] |
| S | gemma4:12b | +0.018 [+0.011, +0.025] | +0.011 [+0.004, +0.018] | +0.014 [+0.006, +0.021] | -0.011 [-0.020, -0.002] | -0.362 [-0.386, -0.338] |
| S | **all of tier S** | +0.009 [+0.005, +0.013] | +0.000 [-0.004, +0.005] | -0.002 [-0.006, +0.003] | -0.034 [-0.042, -0.026] | -0.477 [-0.500, -0.454] |
| M | gpt-oss:20b | +0.017 [+0.011, +0.024] | +0.014 [+0.007, +0.020] | +0.012 [+0.006, +0.019] | +0.003 [-0.003, +0.009] | -0.414 [-0.437, -0.390] |
| M | nemotron-3.5-lightning:30b | -0.005 [-0.011, +0.001] | -0.014 [-0.020, -0.009] | -0.012 [-0.018, -0.006] | -0.048 [-0.056, -0.039] | -0.528 [-0.551, -0.505] |
| M | **all of tier M** | +0.006 [+0.001, +0.011] | -0.000 [-0.005, +0.005] | -0.000 [-0.005, +0.005] | -0.023 [-0.030, -0.017] | -0.473 [-0.496, -0.449] |
| F | Claude Fable 5.2 | +0.074 [+0.063, +0.087] | +0.078 [+0.065, +0.093] | +0.083 [+0.069, +0.099] | +0.028 [+0.022, +0.035] | -0.132 [-0.158, -0.106] |

## 6. The same at the largest size (200/600/1800 entities), plausible worlds

| tier | model | recommended (capped) | learned, no cap | carried trust, fixed | face value | constraints |
|---|---|---|---|---|---|---|
| S | llama3.2 (3B) | +0.000 [+0.000, +0.000] | +0.000 [+0.000, +0.000] | +0.000 [+0.000, +0.000] | -0.011 [-0.020, -0.002] | -0.928 [-0.953, -0.901] |
| S | qwen3:8b | +0.000 [-0.004, +0.004] | -0.001 [-0.006, +0.003] | -0.003 [-0.007, +0.000] | -0.006 [-0.013, -0.000] | -0.593 [-0.628, -0.561] |
| S | qwen3.5:9b | -0.001 [-0.008, +0.007] | -0.024 [-0.032, -0.015] | -0.032 [-0.040, -0.023] | -0.046 [-0.055, -0.036] | -0.574 [-0.611, -0.540] |
| S | gemma4:12b | +0.000 [-0.008, +0.009] | -0.011 [-0.021, +0.000] | -0.009 [-0.019, +0.000] | -0.013 [-0.023, -0.001] | -0.500 [-0.534, -0.472] |
| S | **all of tier S** | -0.000 [-0.004, +0.005] | -0.009 [-0.013, -0.004] | -0.011 [-0.016, -0.007] | -0.019 [-0.027, -0.011] | -0.616 [-0.640, -0.592] |
| M | gpt-oss:20b | +0.003 [-0.001, +0.008] | +0.003 [-0.002, +0.008] | +0.000 [-0.005, +0.006] | -0.003 [-0.012, +0.007] | -0.552 [-0.576, -0.528] |
| M | nemotron-3.5-lightning:30b | -0.004 [-0.010, +0.002] | -0.011 [-0.017, -0.004] | -0.011 [-0.018, -0.005] | -0.038 [-0.047, -0.028] | -0.667 [-0.689, -0.643] |
| M | **all of tier M** | -0.000 [-0.005, +0.004] | -0.004 [-0.008, +0.001] | -0.006 [-0.010, -0.001] | -0.021 [-0.028, -0.014] | -0.612 [-0.635, -0.587] |
| F | Claude Fable 5.2 | +0.008 [+0.001, +0.016] | -0.001 [-0.011, +0.009] | -0.001 [-0.011, +0.009] | +0.003 [+0.000, +0.008] | -0.271 [-0.309, -0.231] |

## 7. Worst single cell of the recommended arm (any size), per model

| tier | model | plausible worlds | twin worlds |
|---|---|---|---|
| S | llama3.2 (3B) | -0.004 at 10/30/90 | -0.002 at 10/30/90 |
| S | qwen3:8b | +0.000 at 200/600/1800 | -0.011 at 10/30/90 |
| S | qwen3.5:9b | -0.005 at 100/300/900 | -0.010 at 10/30/90 |
| S | gemma4:12b | +0.000 at 200/600/1800 | -0.010 at 10/30/90 |
| M | gpt-oss:20b | +0.003 at 200/600/1800 | -0.010 at 10/30/90 |
| M | nemotron-3.5-lightning:30b | -0.009 at 50/150/450 | -0.005 at 10/30/90 |
| F | Claude Fable 5.2 | +0.008 at 200/600/1800 | -0.034 at 10/30/90 |

## 8. Does the trust follow quality or size?

Spearman rank correlations (average ranks for ties). Quality is the AUROC of the statements against the author's structures.

| pair | seven models | six open-weight models |
|---|---|---|
| trust carried from other domains (assertions) and quality | 1.00 | 1.00 |
| trust learned in the domain at the largest size (assertions) and quality | 0.98 | 0.97 |
| trust carried from other domains and number of parameters | not defined (hosted model) | 0.31 |
| quality and number of parameters | not defined (hosted model) | 0.31 |
| gain of the recommended arm at the smallest size and quality | 1.00 | 1.00 |

## 9. Agreement between models' statements

Spearman correlation of the stated probabilities over the 400 candidates. The last column and row use the author's structures (1 for a true slot, 0 otherwise). The two qwen models are the only pair of elicitors from one maker.

| | llama3.2 (3B) | qwen3:8b | qwen3.5:9b | gemma4:12b | gpt-oss:20b | nemotron-3.5-lightning:30b | Claude Fable 5.2 | author's structures |
|---|---|---|---|---|---|---|---|---|
| llama3.2 (3B) | — | 0.04 | -0.01 | 0.03 | -0.11 | -0.08 | 0.01 | -0.03 |
| qwen3:8b | 0.04 | — | 0.47 | 0.56 | 0.57 | 0.43 | 0.54 | 0.29 |
| qwen3.5:9b | -0.01 | 0.47 | — | 0.49 | 0.40 | 0.58 | 0.28 | 0.24 |
| gemma4:12b | 0.03 | 0.56 | 0.49 | — | 0.61 | 0.56 | 0.65 | 0.44 |
| gpt-oss:20b | -0.11 | 0.57 | 0.40 | 0.61 | — | 0.39 | 0.56 | 0.33 |
| nemotron-3.5-lightning:30b | -0.08 | 0.43 | 0.58 | 0.56 | 0.39 | — | 0.45 | 0.23 |
| Claude Fable 5.2 | 0.01 | 0.54 | 0.28 | 0.65 | 0.56 | 0.45 | — | 0.51 |

Mean statement of the five open-weight models other than the 3B one, scored against the author's structures: AUROC 0.830. Mean statement of all six open-weight models: AUROC 0.824.

## 10. Pilot values of the registered tests, by tier (plausible worlds)

| tier | H3 benefit: recommended minus no statements, two smallest sizes | H4 (b): carried trust added to learned trust, both capped, two smallest sizes | H10 (c): recommended minus the same arm without the cap, all sizes | H10 (c): recommended minus face value, all sizes |
|---|---|---|---|---|
| S (4 models) | +0.028 [+0.018, +0.039] | +0.005 [+0.001, +0.009] | +0.009 [+0.007, +0.010] | +0.043 [+0.036, +0.050] |
| M (2 models) | +0.025 [+0.011, +0.038] | +0.006 [+0.001, +0.012] | +0.006 [+0.004, +0.008] | +0.029 [+0.024, +0.034] |
| F (1 model) | +0.169 [+0.146, +0.192] | +0.028 [+0.016, +0.041] | -0.004 [-0.009, +0.001] | +0.046 [+0.037, +0.055] |

H10 (d), gain of one tier minus gain of another at the two smallest sizes: F minus S +0.140 [+0.121, +0.160] (the tier F model shares a family with the author, so this is not evidence); M minus S -0.004 [-0.012, +0.003].

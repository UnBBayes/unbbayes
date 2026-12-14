# Experiment 3 diagnostics

## Edges added by the prior (plausible structures)

Net change in true and false slots of the median-probability model when the learned-trust prior (EB) replaces
the uniform prior, summed over the 48 datasets of each size.

| model | entities | true slots added | false slots added | share of the added slots that are true |
|---|---|---|---|---|
| claude_claude_fable_5_2 | 10/30/90 | +102 | +8 | 0.93 |
| claude_claude_fable_5_2 | 20/60/180 | +81 | +3 | 0.96 |
| claude_claude_fable_5_2 | 50/150/450 | +46 | +6 | 0.88 |
| claude_claude_fable_5_2 | 100/300/900 | +25 | +2 | 0.93 |
| claude_claude_fable_5_2 | 200/600/1800 | +9 | +11 | 0.45 |
| ollama_gemma4_12b | 10/30/90 | +25 | +22 | 0.53 |
| ollama_gemma4_12b | 20/60/180 | +28 | +15 | 0.65 |
| ollama_gemma4_12b | 50/150/450 | +13 | +16 | 0.45 |
| ollama_gemma4_12b | 100/300/900 | +9 | +3 | 0.75 |
| ollama_gemma4_12b | 200/600/1800 | +1 | +10 | 0.09 |
| ollama_gpt_oss_20b | 10/30/90 | +20 | +19 | 0.51 |
| ollama_gpt_oss_20b | 20/60/180 | +21 | +12 | 0.64 |
| ollama_gpt_oss_20b | 50/150/450 | +13 | +8 | 0.62 |
| ollama_gpt_oss_20b | 100/300/900 | +10 | +0 | 1.00 |
| ollama_gpt_oss_20b | 200/600/1800 | +1 | -1 | n/a |
| ollama_nemotron_3.5_lightning_30b | 10/30/90 | +16 | +45 | 0.26 |
| ollama_nemotron_3.5_lightning_30b | 20/60/180 | +18 | +37 | 0.33 |
| ollama_nemotron_3.5_lightning_30b | 50/150/450 | +14 | +34 | 0.29 |
| ollama_nemotron_3.5_lightning_30b | 100/300/900 | +9 | +16 | 0.36 |
| ollama_nemotron_3.5_lightning_30b | 200/600/1800 | +2 | +13 | 0.13 |
| ollama_qwen3.5_9b | 10/30/90 | +39 | +69 | 0.36 |
| ollama_qwen3.5_9b | 20/60/180 | +33 | +52 | 0.39 |
| ollama_qwen3.5_9b | 50/150/450 | +18 | +43 | 0.30 |
| ollama_qwen3.5_9b | 100/300/900 | +10 | +37 | 0.21 |
| ollama_qwen3.5_9b | 200/600/1800 | +3 | +23 | 0.12 |

## Where the false additions sit (plausible structures, 100/300/900 entities, 12 datasets per domain)

A slot is listed when its posterior inclusion probability is above 0.5 with the learned-trust prior, at most 0.5
with the uniform prior, and it is not a true parent.

### claude_claude_fable_5_2

By kind of slot and number of child entities: 10 x to-one with 100 entities, 1 x to-one with 300 entities.

| datasets (of 12) | child | wrongly added slot | stated probability | child entities | candidates of the child |
|---|---|---|---|---|---|
| 10 | opensource.ReviewPolicy | `Funding` (whether the organisation has paid maintainers) of the same Org | 0.72 | 100 | 1 |
| 1 | procurement.PoliticallyConnected | `MarketShare` (the supplier's share of its market) of the same Supplier | 0.60 | 300 | 6 |

### ollama_gemma4_12b

By kind of slot and number of child entities: 7 x to-one with 100 entities, 1 x to-one with 300 entities.

| datasets (of 12) | child | wrongly added slot | stated probability | child entities | candidates of the child |
|---|---|---|---|---|---|
| 7 | opensource.ReviewPolicy | `Funding` (whether the organisation has paid maintainers) of the same Org | 0.90 | 100 | 1 |
| 1 | opensource.Popularity | `Funding` (whether the organisation has paid maintainers) of the organisation that maintains this Repo | 0.80 | 300 | 4 |

### ollama_gpt_oss_20b

By kind of slot and number of child entities: 2 x to-many with 300 entities, 1 x to-one with 100 entities, 1 x to-one with 300 entities.

| datasets (of 12) | child | wrongly added slot | stated probability | child entities | candidates of the child |
|---|---|---|---|---|---|
| 2 | procurement.PoliticallyConnected | `OversightStrength` (how strong the agency's internal controls are) of the agency that awarded the contracts won by this Supplier [several entities: think of a summary such as 'any of them' or 'most of them'] | 0.70 | 300 | 6 |
| 1 | fleet.Backlog | `ToolingLevel` (how well equipped the depot's workshop is) of the same Depot | 0.90 | 100 | 18 |
| 1 | portcalls.OwnershipOpaque | `AgeBand` (the age of the vessel) of the same Vessel | 0.80 | 300 | 8 |

### ollama_nemotron_3.5_lightning_30b

By kind of slot and number of child entities: 15 x to-one with 100 entities, 3 x to-one with 300 entities, 1 x to-one with 900 entities.

| datasets (of 12) | child | wrongly added slot | stated probability | child entities | candidates of the child |
|---|---|---|---|---|---|
| 6 | procurement.BudgetPressure | `OversightStrength` (how strong the agency's internal controls are) of the same Agency | 0.90 | 100 | 1 |
| 4 | fleet.Workload | `ToolingLevel` (how well equipped the depot's workshop is) of the same Depot | 0.90 | 100 | 1 |
| 4 | portcalls.Congestion | `InspectionRegime` (how rigorous the port's inspection authority is) of the same Port | 0.95 | 100 | 1 |
| 1 | fleet.PartsDelayed | `Severity` (how serious the fault repaired was) of the same Repair | 0.98 | 900 | 13 |
| 1 | fleet.AgeBand | `ToolingLevel` (how well equipped the depot's workshop is) of the home depot of this Vehicle | 0.90 | 300 | 4 |
| 1 | procurement.PoliticallyConnected | `MarketShare` (the supplier's share of its market) of the same Supplier | 0.90 | 300 | 6 |

### ollama_qwen3.5_9b

By kind of slot and number of child entities: 30 x to-one with 100 entities, 5 x to-many with 300 entities, 4 x to-one with 300 entities, 1 x to-one with 900 entities.

| datasets (of 12) | child | wrongly added slot | stated probability | child entities | candidates of the child |
|---|---|---|---|---|---|
| 10 | portcalls.Congestion | `InspectionRegime` (how rigorous the port's inspection authority is) of the same Port | 0.95 | 100 | 1 |
| 9 | fleet.Workload | `ToolingLevel` (how well equipped the depot's workshop is) of the same Depot | 0.90 | 100 | 1 |
| 9 | procurement.BudgetPressure | `OversightStrength` (how strong the agency's internal controls are) of the same Agency | 0.95 | 100 | 1 |
| 2 | procurement.MarketShare | `OversightStrength` (how strong the agency's internal controls are) of the agency that awarded the contracts won by this Supplier [several entities: think of a summary such as 'any of them' or 'most of them'] | 0.90 | 300 | 4 |
| 2 | portcalls.AgeBand | `FlagRisk` (whether the vessel's flag state is on a risk list) of the same Vessel | 0.95 | 300 | 6 |
| 2 | portcalls.FlagRisk | `InspectionRegime` (how rigorous the port's inspection authority is) of the port where the port calls made by this Vessel took place [several entities: think of a summary such as 'any of them' or 'most of them'] | 0.95 | 300 | 4 |


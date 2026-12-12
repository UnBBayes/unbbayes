# Demo: medical base rates, scripted (UnBBayes MCP server)

No model in the loop: published inputs go through the MCP tools, and every answer is checked against Bayes' rule written out by hand and against the source's own published figure. `python3 mcp/eval/demo_medical.py` reproduces this page.

## Eddy (1982), screening mammography

| Input | Value | Source |
|---|---|---|
| Base rate (prevalence) | 1.0% | Eddy (1982), textbook example: 1% of women screened |
| Sensitivity | 80.0% | Eddy (1982): the test detects 80% of cancers |
| False-positive rate | 9.6% | Eddy (1982): 9.6% of women without cancer test positive |

Assumptions: one disease, the tests depend only on it (they are independent given the disease; two scans of the same body may not be), and the figures above apply to you.

| Question | UnBBayes | Bayes' rule by hand | Match |
|---|---|---|---|
| After one positive test | 7.8% | 7.8% | ok |
| After a second positive test | 41.2% | 41.2% | ok |
| What if the base rate is 0.5% (one positive test) | 4.0% | 4.0% | ok |
| What if the base rate is 2.0% (one positive test) | 14.5% | 14.5% | ok |

Published answer: about 7.7% (physicians guessed about 75%). UnBBayes chance of disease: 7.8% (ok; sources round, so the check allows 0.2%).

## Gigerenzer et al. (2007), natural frequencies

| Input | Value | Source |
|---|---|---|
| Base rate (prevalence) | 1.0% | Gigerenzer et al. (2007): 1% prevalence |
| Sensitivity | 90.0% | Gigerenzer et al. (2007): 90% sensitivity |
| False-positive rate | 9.0% | Gigerenzer et al. (2007): 9% false-positive rate |

Assumptions: one disease, the tests depend only on it (they are independent given the disease; two scans of the same body may not be), and the figures above apply to you.

| Question | UnBBayes | Bayes' rule by hand | Match |
|---|---|---|---|
| After one positive test | 9.2% | 9.2% | ok |

Published answer: about 1 in 10. UnBBayes chance of disease: 9.2% (ok; sources round, so the check allows 1.0%).

## BCSC digital mammography

| Input | Value | Source |
|---|---|---|
| Base rate (prevalence) | 0.5% | illustrative 0.5% risk, NOT a source figure: use your own age group's NCI/SEER risk |
| Sensitivity | 86.9% | BCSC digital mammography: sensitivity 86.9% |
| False-positive rate | 11.1% | BCSC digital mammography: specificity 88.9% |

Assumptions: one disease, the tests depend only on it (they are independent given the disease; two scans of the same body may not be), and the figures above apply to you.

| Question | UnBBayes | Bayes' rule by hand | Match |
|---|---|---|---|
| After one positive test | 3.8% | 3.8% | ok |
| What if the base rate is 1.0% (one positive test) | 7.3% | 7.3% | ok |

## Cochrane (2025), rapid antigen tests

| Input | Value | Source |
|---|---|---|
| Base rate (prevalence) | 0.5% | 0.5% prevalence, the case behind the published "60% of positives are false" (an assumption, not a measured rate) |
| Sensitivity | 55.0% | Cochrane rapid antigen tests (2025): sensitivity 55.0% |
| False-positive rate | 0.5% | Cochrane rapid antigen tests (2025): specificity 99.5% |

Assumptions: one disease, the tests depend only on it (they are independent given the disease; two scans of the same body may not be), and the figures above apply to you.

| Question | UnBBayes | Bayes' rule by hand | Match |
|---|---|---|---|
| After one positive test | 35.6% | 35.6% | ok |
| What if the base rate is 2.0% (one positive test) | 69.2% | 69.2% | ok |

Published answer: about 60% of positive results are false. UnBBayes share of positives that are false: 64.4% (ok; sources round, so the check allows 5.0%).

## Safety

Informational only, not a diagnosis. These numbers come from published studies and depend on the assumptions listed above. Please talk to a clinician about your own result. Everything here ran on this computer; nothing was sent anywhere.

## Checks

All checks passed.

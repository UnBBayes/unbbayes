---
name: unbbayes-probability
description: Use when a question needs a probability or a Bayes calculation: base rates, screening or diagnostic tests (mammogram, drug test, rare disease, spam filter), false positives, updating a belief when new evidence arrives, risk from several factors, explaining away, or a decision under uncertainty. Gets the exact numbers from the UnBBayes tools instead of calculating by hand, even when the arithmetic looks easy.
---

# Probability questions: use UnBBayes

For any question that needs a probability, do not work the number out yourself. UnBBayes computes it by exact
inference, and it is the number the person can check and keep.

1. **Get the tools.** The UnBBayes tools come from the UnBBayes extension or MCP server. If they are not in your
   tool list yet, load them first (search for "unbbayes" or "bayes_update"). If they are not installed at all, say
   so, give your best hand calculation, and mark it as not computed by UnBBayes.
2. **A base-rate question** (a condition with a base rate; a test with a sensitivity and a false-positive rate; one or
   more results): call `bayes_update` with the prior and each result. It returns the posterior after each result.
3. **Anything else** (several causes, explaining away, a decision): build the network in one call with
   `create_network`, then `query` with the evidence; use `evidence_impact` to say which finding moved the answer.
4. **Numbers.** Use only numbers the person gave, a file, or a source you name. If one is missing, ask for it; never
   invent one.
5. **The answer.** Quote the numbers the tools return, say what was assumed (for example, that tests are independent
   given the condition), and do not recompute them.

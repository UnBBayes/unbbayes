# Prior work: LLMs, exact Bayesian-network engines, and LLM-built networks

> Compiled 2026-12-05 for the [MCP server design](mcp-server.md) (issue #730) by a research agent, then spot-checked: BLInD, PromptBN, Kitson & Constantinou, MosaCD and QUITE's headline numbers were re-read in the papers' HTML; the corrections are in the text. Most 2026 items are preprints. Treat entries marked "unverified" as leads, not facts.

Literature review for the UnBBayes MCP server design doc. Compiled 2026-12-05.

**Question.** (1) Should an LLM call an exact Bayesian-network (BN) engine (UnBBayes through MCP) instead of computing probabilities itself? (2) Can an LLM build the right BN on the fly from its own knowledge, from data, or from both?

**Verification policy.** Every entry below was opened (arXiv abstract or HTML full text, ACL Anthology, PMLR, proceedings pages, or the vendor blog). Numbers quoted come from the page that was opened; the table or section is named where possible. Where a detail could not be confirmed from an opened page, it is marked **(unverified)**. Venue notes say where the venue was confirmed. Several 2026 items are preprints, which the entries state.

---

## 1. LLMs doing probabilistic or Bayesian reasoning directly

- **Nafar, Venable, Kordjamshidi. "Reasoning over Uncertain Text by Generative Large Language Models"** (BLInD; v1 title "Probabilistic Reasoning in Generative Large Language Models"). arXiv:2402.09614, 2024; AAAI 2025 per the AAAI OJS listing (the OJS page blocked automated access, so the venue is confirmed only from the search listing). https://arxiv.org/abs/2402.09614 (full text https://arxiv.org/html/2402.09614v2)
  - BLInD = "Bayesian Linguistic Inference Dataset": each item is a BN with 2 to 10 binary variables described in text, plus a probabilistic query. Average accuracy over all sizes (Table 1): GPT-4 direct answer 14%, zero-shot CoT 24%, few-shot CoT 29% in the latest version (v3); v1 and v2 report 18% / 32% / 35% for the same rows. GPT-4 was run on 20 items per split, so each cell is a multiple of 5%. (Spot-checked 2026-12-05 against the HTML of v2 and v3.)
  - Accuracy collapses with the number of variables. GPT-4 + PAL (Python) falls from 100% (2 variables) to 10% (10 variables); GPT-3.5 + PAL from 66% to 2%.
  - Relevance: the clearest direct evidence that LLM arithmetic over a BN breaks as the network grows, and that handing the computation to an exact engine fixes it (Section 2).

- **Schrader, Lange, Razniewski, Friedrich. "QUITE: Quantifying Uncertainty in Natural Language Text in Bayesian Reasoning Scenarios."** EMNLP 2024, pp. 2634–2652. https://aclanthology.org/2024.emnlp-main.153/ (tables: https://arxiv.org/html/2410.10449v1)
  - Real-world BNs (14 source networks, 30 subnetworks) with categorical variables, numeric and words-of-estimative-probability (WEP) premises; causal, evidential and explaining-away queries. A prediction counts as correct only if it matches the exact posterior within 1e-4 relative tolerance.
  - Table 4, numeric premises: GPT-4 Turbo zero-shot 36.7% correct, CausalCoT 37.1%; Llama-3-8B 7.0%; fine-tuned Mistral-7B emitting ProbLog (ProbLog-FT) 54.5% (RMSE 0.244 vs 0.304 for GPT-4 zero-shot). With an oracle ProbLog translation, 87.3%. With WEP premises, everything is low (GPT-4 CausalCoT 8.7%).
  - The authors say all prompted LLMs, GPT models included, "fail on questions requiring evidential and explaining-away reasoning"; only the ProbLog route handles every reasoning type.
  - Relevance: in realistic wording, even frontier models almost never reach the exact posterior on their own. The bottleneck moves from arithmetic to translating text into a model.

- **Jin et al. "CLadder: Assessing Causal Reasoning in Language Models."** NeurIPS 2023. https://arxiv.org/abs/2312.04350 (Table 2 from https://arxiv.org/html/2312.04350v3)
  - 10K questions over associational, interventional and counterfactual rungs, with ground truth from a symbolic causal-inference engine. Overall: chance 49.27%, GPT-4 62.03%, GPT-4 + CausalCoT 70.40%. Rung 3 (counterfactual): GPT-4 60.55%, CausalCoT 62.05%.
  - Relevance: even with a causal chain-of-thought scaffold, binary yes/no causal-inference accuracy stays well short of an exact engine (100% by construction).

- **Yu, Zhou. "Caliper: Probing Lexical Anchors versus Causal Structure in LLMs."** arXiv:2606.04915, June 2026 (preprint). https://arxiv.org/abs/2606.04915
  - Replaces variable names with placeholder tokens while keeping the graph and probabilities, across nine models (3.8B to 671B) on three benchmarks. Accuracy drops in 39 of 40 model-by-benchmark cells; frontier-model drops of 29.6 pp (CRASS) and 18.0 pp (e-CARE).
  - Relevance: part of LLMs' 50–70% on causal benchmarks comes from lexical priors, not from computing over the stated structure. An engine computes over the structure whatever the variables are called.

- **Jin et al. "Can Large Language Models Infer Causation from Correlation?"** (Corr2Cause). ICLR 2024 (confirmed by the iclr.cc poster listing). https://arxiv.org/abs/2306.05836
  - Over 200K samples; 17 LLMs perform "close to random". Fine-tuning helps in distribution but fails on perturbed (out-of-distribution) queries.
  - Relevance: formal reasoning over independence statements, which an engine does exactly (d-separation), is not something LLMs do reliably.

- **Qiu, Sha, Allen, Kim, Linzen, van Steenkiste. "Bayesian Teaching Enables Probabilistic Reasoning in Large Language Models."** arXiv:2503.17523; Nature Communications (DOI 10.1038/s41467-025-67998-6, from the arXiv record). https://arxiv.org/abs/2503.17523
  - Off-the-shelf LLMs "fall far short" of Bayesian belief updating in a multi-turn preference-inference task. Fine-tuning them to imitate a normative Bayesian model improves updating and transfers to other tasks.
  - Relevance: native Bayesian updating is poor without either training or an external Bayesian model.

- **Filbry, Melo, Gal. "From Prompts to Posteriors: Can LLM Agents Perform Bayesian Inference in Context?"** arXiv:2610.29331, Oct 2026 (preprint). https://arxiv.org/abs/2610.29331 (full text https://arxiv.org/html/2610.29331v1)
  - Without reasoning, LLMs "generally violate Bayes' rule"; the posterior-mass gap rises above 30% for every model tested (Qwen-2.5-32B, Phi-4, Gemma-4, Qwen-3.6), and weaker models fall close to 0% on 20Q. Reasoning modes cut KL divergence sharply on simple tasks. On the hard task, reasoning alone produced "hallucinated Monte Carlo output"; giving Gemini-2.5-Pro a Python environment "drives KL divergence and performance gap close to 0" (Fig. 6, no exact numbers in the text).
  - Relevance: the most recent direct evidence that computation tools, not more thinking, close the gap on non-trivial posteriors.

- **Li, Rui. "Dual Traits in Probabilistic Reasoning of Large Language Models."** arXiv:2412.11009, Dec 2024 (preprint). https://arxiv.org/abs/2412.11009
  - Posterior judgments switch between a normative Bayes-rule mode and a similarity-based ("representativeness") mode. LLMs "struggle to recall base rate information from their memory." The authors expect prompt fixes to be hard.
  - Relevance: base-rate neglect is a known failure. In a BN, the base rate is an explicit prior node that the engine always uses.

- **Dettki, Lake, Wu, Rehder. "Do Large Language Models Reason Causally Like Us? Even Better?"** arXiv:2502.10215, 2025 (venue not confirmed on the page; CogSci 2025 is **unverified**). https://arxiv.org/abs/2502.10215 (tables: https://arxiv.org/html/2502.10215v2)
  - Collider-graph judgments, humans vs GPT-3.5, GPT-4o, Gemini-Pro and Claude. Pooled Spearman correlation with humans: Gemini .763, Claude .677, GPT-4o .658, GPT-3.5 .390. "Gemini-Pro was the only model to show a clear instance" of the explaining-away condition, and no model fully satisfied it.
  - Relevance: explaining away (intercausal reasoning) is the BN pattern LLMs get wrong most often, and an engine gets it right by construction.

- **Dettki. "Causal Strengths and Leaky Beliefs: Interpreting LLM Reasoning via Noisy-OR Causal Bayes Nets."** arXiv:2512.11909, NeurIPS 2025 WiML workshop. https://arxiv.org/abs/2512.11909
  - 20+ LLMs on 11 collider-graph tasks under direct answering and CoT, modelled with a leaky noisy-OR BN. Specific counts (for example "27/30 show explaining away") appeared only in search snippets and are **unverified**.
  - Relevance: shows that LLM causal judgments can themselves be summarised as a (distorted) BN, a useful diagnostic for our experiment.

- **Paruchuri et al. "What Are the Odds? Language Models Are Capable of Probabilistic Reasoning."** EMNLP 2024, pp. 11712–11733. https://aclanthology.org/2024.emnlp-main.654/
  - Percentile estimation, sampling and probability calculation over distributions. Zero-shot results vary widely by distribution family; in-distribution examples and supplied summary statistics improve them substantially. (Exact numbers not checked: **unverified**.)
  - Relevance: LLMs do better with explicit statistics. A BN engine supplies the full distribution instead of an estimate.

- **Prystawski, Li, Goodman. "Why think step by step? Reasoning emerges from the locality of experience."** NeurIPS 2023 (oral, per neurips.cc listing). https://arxiv.org/abs/2304.03843
  - LMs trained on samples from Bayes nets: intermediate reasoning steps help "only when the training data was locally structured", by chaining local conditional inferences.
  - Relevance: a mechanistic account of why CoT approximates BN inference along chains but not exactly, and gives no guarantee on denser structures.

## 2. LLM + solver, probabilistic programming, and tool use for exact computation

- **BLInD (Nafar et al., above), Table 4.** Average accuracy over 2 to 10 variables, by method (GPT-3.5 / Llama3 / GPT-4): PAL Python 19 / 40 / 54; Monte Carlo sampling code 46 / 87 / 86; **ProbLog translation 62 / 89 / 97** (v2; v3's GPT-4 ProbLog row averages 98, 96–100% per size). GPT-4 + ProbLog stays at 96–100% from 2 to 10 variables, while GPT-4 + PAL falls from 100% to 7% (v3). (GPT-4 was evaluated on only 20 samples per split.) https://arxiv.org/html/2402.09614v2
  - Relevance: the strongest single result for our design. When the LLM's job is only to *translate* the problem into a model and an exact inference engine computes, accuracy is nearly flat with network size. This is exactly the UnBBayes MCP division of labour.

- **QUITE (Schrader et al., above).** Fine-tuned Mistral-7B → ProbLog beats GPT-4 Turbo prompting (54.5% vs 37.1% exact; the 37.1% is GPT-4 Turbo's CausalCoT row), and an oracle translation reaches 87.3% (reported for word-based premises). Checked against arXiv v1's tables through a fetch summary, not verbatim; the EMNLP version may differ. ProbLog-Prompt with GPT-4 Turbo produced invalid programs 76.1% of the time. https://arxiv.org/html/2410.10449v1
  - Relevance: the solver route wins, but translation errors (invalid or wrong models) become the main failure. A typed tool API (add_node, set_cpt) with validation should reduce this compared with free-form program generation.

- **Gao et al. "PAL: Program-aided Language Models."** ICML 2023, PMLR 202:10764–10799. https://proceedings.mlr.press/v202/gao23f.html
  - The LLM writes a program and a Python interpreter executes it. On GSM8K, Codex + PAL surpasses PaLM-540B with CoT "by absolute 15% top-1", across 13 tasks.
  - Relevance: the founding result for offloading computation from the LLM to an exact executor.

- **Chen, Ma, Wang, Cohen. "Program of Thoughts Prompting."** TMLR 2023. https://arxiv.org/abs/2211.12588
  - Separates reasoning (LLM writes code) from computation (interpreter). About 12% average gain over CoT across 8 math and finance datasets.
  - Relevance: the same separation of concerns applied to numeric reasoning.

- **Schick et al. "Toolformer: Language Models Can Teach Themselves to Use Tools."** NeurIPS 2023 (oral). https://arxiv.org/abs/2302.04761
  - Self-supervised learning of when and how to call APIs (calculator, QA, search, translation, calendar). Improves zero-shot performance, often matching much larger models.
  - Relevance: precedent for LLMs deciding *when* to call an exact tool. Our experiment should measure whether the model calls UnBBayes when it should.

- **Wong, Grand, Lew, Goodman, Mansinghka, Andreas, Tenenbaum. "From Word Models to World Models: Translating from Natural Language to the Probabilistic Language of Thought."** arXiv:2306.12672, 2023. https://arxiv.org/abs/2306.12672
  - "Rational meaning construction": the LLM maps language into a probabilistic programming language, and Bayesian inference over that program does the reasoning. Illustrated across probabilistic, relational, physical and social domains (qualitative, no benchmark numbers).
  - Relevance: the conceptual blueprint for "LLM builds the model, engine does inference".

- **Wong, Collins, Ying, Zhang, Weller, Gerstenberg, O'Donnell, Lew, Andreas, Tenenbaum, Brooke-Wilson. "Modeling Open-World Cognition as On-Demand Synthesis of Probabilistic Models."** CogSci 2025; arXiv:2507.12547. https://arxiv.org/abs/2507.12547
  - The Model Synthesis Architecture (MSA) uses an LM to retrieve the relevant variables and synthesise a small, bespoke probabilistic program per scenario. On the "Model Olympics" vignettes it matches human judgments better than LM-only baselines, both direct and CoT (the abstract gives no numbers).
  - Relevance: direct evidence for building a *small, situation-specific* model on the fly, which is what an LLM + UnBBayes agent would do.

- **Li, Fox, Goodman. "Automated Statistical Model Discovery with Language Models."** ICML 2024, PMLR 235:27791–27807. https://proceedings.mlr.press/v235/li24v.html
  - The LM runs Box's loop: it proposes probabilistic programs, fits them with automated inference, and critiques the fits. It finds models "on par with human expert designed models".
  - Relevance: a template for an iterative build-fit-critique loop over BNs (structure, CPTs, then checks against data).

- **Feng, Zhou, Lin, Roth. "BIRD: A Trustworthy Bayesian Inference Framework for Large Language Models."** ICLR 2025 (oral). https://arxiv.org/abs/2404.12494
  - The LLM proposes abductive factors and a learnable Bayesian model computes the probability. Estimates are "30% better than those provided directly by LLM baselines" (abstract).
  - Relevance: the hybrid (LLM proposes structure, a Bayesian model computes) beats direct LLM probability estimates.

- **Qiu et al. "ANCHOR: Abductive Network Construction with Hierarchical Orchestration for Reliable Probability Inference in LLMs."** ICML 2026 (per arXiv comments); arXiv:2605.10328. https://arxiv.org/abs/2605.10328
  - Builds hierarchical factor spaces and adds a causal BN on top of Naive Bayes, constructed per scenario. Claims state-of-the-art results and lower token and time overhead than prior BIRD-style methods (no numbers in the abstract: **unverified** magnitudes).
  - Relevance: recent evidence that LLM-built networks with explicit inference are an active, competitive direction.

- **Filbry et al. (Section 1).** Code execution brings LLM posteriors close to the oracle on the hardest task. https://arxiv.org/html/2610.29331v1

**Token and cost comparisons for tool use vs CoT.** None of the probability papers above reports token counts for solver vs CoT. ANCHOR claims lower token overhead without figures in the abstract. This is an open gap (see Section 6). Section 5 has the MCP-side overhead numbers.

## 3. LLMs for causal discovery and graph construction

### Knowledge only (no data)

- **Kıcıman, Ness, Sharma, Tan. "Causal Reasoning and Large Language Models: Opening a New Frontier for Causality."** arXiv:2305.00050 (v3, Aug 2024); comments say "to be published in TMLR"; an ICLR 2025 poster listing also appeared in search (**not opened**). https://arxiv.org/abs/2305.00050
  - GPT-3.5/4-based methods: pairwise causal discovery 97% (+13 points over prior algorithms), counterfactual reasoning 92% (+20), necessary and sufficient cause identification 86%. Robustness checks on post-cutoff datasets; "unpredictable failure modes" noted.
  - Relevance: the reference point that LLMs carry strong commonsense causal knowledge, which can supply BN *structure*, with the authors recommending a combination with formal methods.

- **Long, Schuster, Piché. "Can large language models build causal graphs?"** NeurIPS 2022 CML4Impact workshop (per arXiv comments); arXiv:2303.05279. https://arxiv.org/abs/2303.05279
  - GPT-3 scores edge vs no-edge statements for every ordered pair in four small medical DAGs. Edge accuracy ranges from 0.33 to 1.00 depending on wording ("According to medical doctors" raised Alcohol from 0.33 to 0.83; "increases risk" was best for 3 of 4 DAGs); no prompt was consistently best.
  - Relevance: early evidence that LLM-built structure is very prompt-sensitive.

- **Jiralerspong, Chen, More, Shah, Bengio. "Efficient Causal Graph Discovery Using Large Language Models."** arXiv:2402.01207; ICLR 2024 workshop. https://arxiv.org/abs/2402.01207 (tables: https://arxiv.org/html/2402.01207v4)
  - BFS prompting needs a linear number of queries (pairwise needs quadratic). With GPT-4 (gpt-4-0125-preview), F-score: Asia (8 nodes) BFS 0.93 vs pairwise 0.50 vs best data method GES (10k samples) 0.82; Child (20 nodes) BFS 0.46, BFS + 10k-sample statistics in the prompt 0.63, GES 0.58; Neuropathic Pain (221 nodes) BFS 0.351 vs DAGMA 0.063.
  - Relevance: knowledge-only structure is strong on famous small networks, and adding data helps on mid-size ones (Child). Asia's near-perfect score is a memorization warning (below).

- **Zhang, Zhang, Kordjamshidi, Cui. "Bayesian Network Structure Discovery Using Large Language Models"** (PromptBN, ReActBN). TMLR (per arXiv comments); arXiv:2511.00574. https://arxiv.org/abs/2511.00574 (Table 1: https://arxiv.org/html/2511.00574v2)
  - SHD, mean of five runs. PromptBN (o3, no data): Asia 0.0, Cancer 0.6, Child 21.6, Insurance 35.6, Alarm 41.8, Hailfinder 76.8. PC-Stable (100 samples): 9.0 / 4.0 / 20.0 / 51.0 / 46.0 / 76.0. Hill climbing (100 samples): 8.0 / 4.0 / 20.0 / 54.0 / 50.0 / 72.0. ReActBN (gpt-4.1 + data + BIC, 100 samples): 6.4 / 0.0 / 18.0 / 40.2 / 35.4 / 75.0. LLM-CD (HC): Alarm 22.0. Pairwise prompting on Hailfinder: SHD 551.
  - Contamination test: given only variable names or only descriptions, Hailfinder SHD rises from 76.8 to about 119. The authors read this as "not retrieving memorized graph templates"; it shows dependence on metadata rather than ruling memorization out.
  - Relevance: the most complete bnlearn SHD table for knowledge-only vs data-only vs hybrid. With small data (100 samples), the LLM-only graph is competitive with or better than PC/HC on Insurance and Alarm.

- **Vashishtha, Reddy, Kumar, Bachu, Balasubramanian, Sharma. "Causal Order: The Key to Leveraging Imperfect Experts in Causal Inference"** (v1: "Causal Inference Using LLM-Guided Discovery"). arXiv:2310.15117; ICLR 2025 per search listing (the arXiv page names no venue). https://arxiv.org/abs/2310.15117
  - Ask the LLM for a causal *order* rather than edges. A triplet prompt with voting gives fewer cycles and more accurate orders than pairwise prompting; Phi-3 and Llama-3-8B with triplets beat GPT-4 with pairwise prompts. The order then constrains PC or CaMML and improves effect estimation.
  - Relevance: an order (or tiers) is a robust, low-commitment way to inject LLM knowledge into structure learning.

### LLM as prior or constraint for data-driven learning (hybrid)

- **Ban, Chen, Lyu, Wang, Zhu, Tu, Chen. "Integrating Large Language Model for Improved Causal Discovery"** (v1: "From Query Tools to Causal Architects"). IEEE Transactions on Artificial Intelligence, 2025 (per arXiv); arXiv:2306.16902. https://arxiv.org/abs/2306.16902
  - LLM causal statements become ancestral constraints and soft priors for score-based structure learning, with error-tolerance mechanisms. Better discovery and robustness to wrong priors on 8 real-world structures (abstract, no numbers).
  - Relevance: the canonical "LLM prior + hill climbing" recipe.

- **Darvariu, Hailes, Musolesi. "Large Language Models are Effective Priors for Causal Graph Discovery."** arXiv:2405.13551, 2024 (preprint). https://arxiv.org/abs/2405.13551
  - Metrics for LLM priors independent of the downstream algorithm, plus prompt designs. Priors help "especially for determining edge direction".
  - Relevance: consistent with the finding below that LLMs are better at orientation than at edge existence.

- **Kitson, Constantinou. "LLM-Augmented Causal Discovery: Probabilistic Fusion of Edge Existence and Orientation."** PGM 2026 (poster); arXiv:2608.27472. https://arxiv.org/abs/2608.27472
  - 26 benchmark networks; LLMs (Gemini, Claude, GPT) fused 50/50 with BNSL (FGES, Tabu, PC) improve F1 over the better single source in 22 of 26 networks (mean +0.056, p<0.001). **BNSL skeleton recall 80% vs LLM 60%; LLM orientation accuracy 96% vs BNSL 77%.**
  - Relevance: a clean division of labour: data finds *which* edges, the LLM decides *direction*. Hybrid beats either source alone.

- **Lyu, Turcan, Zhang, Wilder. "Improving constraint-based discovery with robust propagation and reliable LLM priors"** (MosaCD). arXiv:2509.23570 (v2, Nov 2026; preprint). https://arxiv.org/abs/2509.23570 (appendix L.2 at https://arxiv.org/html/2509.23570v2)
  - PC-style propagation seeded by CI tests and LLM annotations, with shuffled queries to filter hallucinations. Main backbone GPT-4o-mini.
  - **Renamed-variable test** (aliases: animals, colours, atoms). MosaCD F1 falls Asia .93→.67, Insurance .87→.65, Hepar2 .72→.36. A pure "memorization" baseline falls .71→.22 / .27→.05 / .11→.05; Vashishtha's triplet method .93→.54 / .77→.30 / .70→.25. Under aliases, MosaCD stays above PC (.67 vs .58, .65 vs .53, .36 vs .26). The authors caution that the figure is not a causal attribution to memorization.
  - Relevance: the best quantitative evidence that much of the LLM advantage on bnlearn networks comes from variable *semantics* (and possibly memorization). Our experiment must use renamed or novel networks.

- **Tench, Demeester. "Dynamic Expert-Guided Model-Averaging for Causal Discovery."** arXiv:2601.16715 (v2, May 2026; preprint). https://arxiv.org/abs/2601.16715
  - gpt-5-nano as an imperfect expert: mean accuracy 93.3% on orientation queries vs 66.4% on edge-existence queries (Table 8). Has a memorization appendix (F.4); its content could not be read in full (**unverified**).
  - Relevance: independent replication of "LLMs orient well, detect edges poorly".

- **Zhou, Wu, Wu, Feng, Tan. "CausalBN-Bench: A Comprehensive Benchmark for Causal Learning Capability of LLMs."** IEEE Transactions on AI (accepted, per arXiv); arXiv:2404.06349. https://arxiv.org/abs/2404.06349
  - 19 LLMs on correlation, skeleton and causality-identification tasks over BN-derived data. Closed models handle simple relations but "lag significantly" behind traditional algorithms on networks above 50 nodes; LLMs struggle with colliders and do well on chains. LLMs appear to infer causality from entity-name semantics rather than numerical data.
  - Relevance: confirms scale limits and the collider weakness. An LLM-only graph for large networks is risky.

### Critiques and memorization

- **Zečević, Willig, Dhami, Kersting. "Causal Parrots: Large Language Models May Talk Causality But Are Not Causal."** TMLR 2023. https://arxiv.org/abs/2308.13067
  - Argues correct causal answers come from causal facts in training text ("meta SCMs"); empirically, LLMs are even weak "causal parrots".
  - Relevance: a theoretical reason to treat LLM-proposed structure as a prior, not ground truth.

- **Feng, Qu, Tandon, Li, Kang, Haffari. "On the Reliability of Large Language Models for Causal Discovery."** ACL 2025 (per arXiv comments); arXiv:2407.19638. https://arxiv.org/abs/2407.19638
  - With OLMo and BLOOM (open pre-training corpora): causal relations frequent in pre-training are recognised well; "their ability to generalize to new or rare causal relations is limited"; wrong relations in the corpus lower confidence in correct ones.
  - Relevance: LLM-built structure will be weakest exactly on novel or niche domains, where a BN tool is most useful.

- **Wu, Yu, Wu, Tan. "LLM Cannot Discover Causality, and Should Be Restricted to Non-Decisional Support in Causal Discovery."** arXiv:2506.00844, 2025 (position paper, preprint). https://arxiv.org/abs/2506.00844
  - Argues reported LLM gains can be inflated by prompts that leak ground truth, and that LLMs "should not participate in determining the existence or directionality of causal relationships", only guide search.
  - Relevance: the strongest skeptical view, useful as a counterweight in the design doc.

## 4. LLM probability elicitation and calibration

- **Capstick, Krishnan, Barnaghi. "AutoElicit: Using Large Language Models for Expert Prior Elicitation in Predictive Modelling."** ICML 2025, PMLR 267:6746–6777. https://proceedings.mlr.press/v267/capstick25a.html
  - LLM-elicited priors for linear models "substantially reduce error" over uninformative priors with fewer labels and consistently beat in-context learning. In a dementia UTI task it saves "over 6 months of labelling effort".
  - Relevance: LLM numbers work well as *priors* to be updated by data, not as final answers.

- **Selby, Spriestersbach, Iwashita, Saad, Bappert, Warrier, Mukherjee, Kise, Vollmer. "Had enough of experts? Quantitative knowledge retrieval from large language models."** Stat 14:e70054 (2025) (per arXiv journal ref); arXiv:2402.07770. https://arxiv.org/abs/2402.07770
  - LLM-based prior elicitation and missing-data imputation improved predictive accuracy and reduced data needs. Search snippets also said expert role-play made little difference and that LLM priors for correlations differed from human experts' (**unverified**, not seen on the opened page).
  - Relevance: support for LLM-proposed CPT numbers as starting points.

- **Nafar, Venable, Cui, Kordjamshidi. "Extracting Probabilistic Knowledge from Large Language Models for Bayesian Network Parameterization."** TMLR 05/2026 (per arXiv journal ref); arXiv:2505.15918. https://arxiv.org/abs/2505.15918
  - LLM-queried conditional probabilities used to parameterize **80 public BNs** give "meaningful results" against random, uniform and next-token-probability baselines, and serve as priors that refine data-learned CPTs when data is scarce (the abstract gives no figures).
  - Relevance: the closest prior work to "LLM fills the CPTs, engine does inference". Good baseline design for our experiment (it uses the same group's BLInD).

- **Shaposhnyk, Zahorska, Yanushkevich. "Can LLMs Assist Expert Elicitation for Probabilistic Causal Modeling?"** arXiv:2504.10397, 2025 (preprint). https://arxiv.org/abs/2504.10397
  - LLM-generated BNs (structure and CPTs) in healthcare and biometrics had lower entropy than expert-elicited and BIC-learned networks; the authors flag hallucinated dependencies (no numbers in the abstract).
  - Relevance: lower entropy can mean overconfidence. Calibration of LLM CPTs needs checking.

- **Tian et al. "Just Ask for Calibration: Strategies for Eliciting Calibrated Confidence Scores from Language Models Fine-Tuned with Human Feedback."** EMNLP 2023. https://arxiv.org/abs/2305.14975
  - For ChatGPT, GPT-4 and Claude, verbalized confidences are better calibrated than token probabilities, often cutting ECE by a relative 50% (TriviaQA, SciQ, TruthfulQA).
  - Relevance: ask for stated numbers when eliciting CPT entries, not token likelihoods.

- **Xiong et al. "Can LLMs Express Their Uncertainty? An Empirical Evaluation of Confidence Elicitation in LLMs."** ICLR 2024. https://arxiv.org/abs/2306.13063
  - Verbalized confidence is systematically overconfident; calibration improves with scale and with sampling consistency. White-box vs black-box gap is narrow (AUROC 0.522–0.605).
  - Relevance: expect LLM-stated CPT values to be too extreme. Plan for shrinkage or data updating.

- **Halawi, Zhang, Yueh-Han, Steinhardt. "Approaching Human-Level Forecasting with Language Models."** NeurIPS 2024 (per nips.cc listing); arXiv:2402.18563. https://arxiv.org/abs/2402.18563
  - Retrieval-augmented, fine-tuned system on 914 post-cutoff test questions: Brier 0.179 vs human crowd 0.149; averaging system and crowd gives 0.146. Zero-shot base models are poorly calibrated.
  - Relevance: LLM probability estimates approach but do not match aggregated humans, even with heavy engineering.

- **Karger, Bastani, Yueh-Han, Jacobs, Halawi, Zhang, Tetlock. "ForecastBench: A Dynamic Benchmark of AI Forecasting Capabilities."** ICLR 2025 (per iclr.cc listing); arXiv:2409.19839. https://arxiv.org/abs/2409.19839
  - 1,000 contamination-free questions; on a 200-question subset, expert forecasters outperform the top LLM (p < 0.001).
  - Relevance: on genuinely novel quantities, LLM probabilities remain below expert level.

- **Schoenegger, Tuminauskaite, Park, Tetlock. "Wisdom of the Silicon Crowd: LLM Ensemble Prediction Capabilities Rival Human Crowd Accuracy."** arXiv:2402.19379 (v6, 2024); Science Advances per the LSE repository (**not opened**). https://arxiv.org/abs/2402.19379
  - An ensemble of 12 LLMs on 31 binary questions vs 925 human forecasters: statistically indistinguishable from the human crowd. Showing GPT-4 and Claude 2 the human median improved accuracy by 17–28%.
  - Relevance: aggregating several LLM elicitations (or LLM + human) is a cheap way to improve CPT estimates.

## 5. Agents and MCP servers that build probabilistic models; tool-use economics

- **wrenchchatrepo/bayes-msp ("Bayes for MCP").** GitHub. https://github.com/wrenchchatrepo/bayes-msp
  - An MCP server for Bayesian inference on PyMC (MCMC): create_model, update_beliefs, predict, compare_models, create_visualization. Very early: 4 stars, 2 commits, no releases. Not a discrete-BN engine.
  - Relevance: the only BN-adjacent MCP server found. No MCP server exposing an exact discrete BN engine (junction tree) turned up in searches, so UnBBayes-MCP appears to fill a gap (search-based, not exhaustive).

- **Rahul, Chowdhury et al. "Human AI Construction of Bayesian Networks for Operational Decision Support: A Virtual Survey Approach."** arXiv:2607.14141, July 2026 (preprint). https://arxiv.org/abs/2607.14141
  - A panel of persona-conditioned LLM agents estimates probabilities, aggregated with a trimmed mean, inside a six-step BN-building framework (healthcare-consultation case study, no validation numbers in the abstract). Search snippets said it uses pgmpy for inference (**unverified**, not on the abstract page).
  - Relevance: an agent pipeline for BN construction with LLM-elicited CPTs, close to our use case.

- **Kuang, Lin. "A Hybrid Architecture for Options Wheel Strategy Decisions: LLM-Generated Bayesian Networks for Transparent Trading."** arXiv:2512.01123, Nov 2025 (preprint). https://arxiv.org/abs/2512.01123
  - Per decision, the LLM builds a context-specific BN and fills its CPTs from selected historical data (8,919 trades). Reported Sharpe 1.08 vs 0.62 benchmark (author-reported, not independently checked).
  - Relevance: an example of on-the-fly, per-query BN construction (structure from the LLM, parameters from data).

- **Ding, Zhu, Liu. "Network and Systems Performance Characterization of MCP-Enabled LLM Agents."** arXiv:2511.07426, Oct 2025 (preprint). https://arxiv.org/abs/2511.07426 (https://arxiv.org/html/2511.07426v1)
  - Prompt size grows roughly linearly with the number of enabled tools. MCP tasks are prompt-heavy: average prompt tokens per task 875,887 (Gemini 2.0 Flash), 164,597 (Claude 3.7 Sonnet), 89,604 (GPT-4o-mini); average task time 32–71 s; cost per request $0.0014–$0.0538. Failed tool calls can cause "runaway token growth".
  - Relevance: the main cost of tool use is input context (tool schemas and results), not the tool's computation. A small, focused UnBBayes tool set matters.

- **Anthropic Engineering. "Introducing advanced tool use on the Claude Developer Platform."** Nov 24, 2025. https://www.anthropic.com/engineering/advanced-tool-use
  - A 5-server, 58-tool MCP setup uses about 55K tokens before the conversation starts; tool definitions reached 134K tokens internally before optimization. Tool Search cut about 77K to 8.7K tokens (85%). MCP eval accuracy with large tool libraries: Opus 4 49%→74%, Opus 4.5 79.5%→88.1%.
  - Relevance: the per-turn schema overhead of the UnBBayes server (about 20 tools) is measurable and avoidable (deferred loading, batch tool).

- **Jones, Kelly (Anthropic Engineering). "Code execution with MCP: Building more efficient agents."** Nov 4, 2025. https://www.anthropic.com/engineering/code-execution-with-mcp
  - Having the agent call MCP tools from code instead of direct tool calls cut one workflow from 150,000 to 2,000 tokens (98.7%, vendor-reported). Intermediate results passed through the model add large costs (for example 50K tokens for a transcript).
  - Relevance: argues for coarse-grained tools (UnBBayes `batch`) and compact results (only the queried marginals).

---

## 6. Synthesis

**(a) Direct LLM probability computation: how accurate, and where it breaks.**
- On exact BN queries stated in text, direct answers are poor and fall with network size. BLInD: GPT-4 14% direct, 24% CoT (v3; 18% and 32% in v2), averaged over 2 to 10 variables. QUITE: GPT-4 Turbo 37% exact with CausalCoT on realistic networks, under 10% when probabilities are in words. CLadder: GPT-4 62% on *binary* causal questions (chance 49%), 70% with CausalCoT.
- Failures cluster where a BN engine is strongest: evidential and explaining-away queries (QUITE; Dettki et al., where only one of four models showed a clear explaining-away pattern), base rates (Li & Rui), and multi-step updating (Qiu et al.; Filbry et al., with a >30% posterior-mass gap without reasoning).
- Reasoning models help on small problems (Filbry et al.: KL near 0 on simple tasks), but on harder posteriors they hallucinate Monte Carlo results. Some apparent competence is lexical: accuracy drops when variable names are anonymised (Caliper, 39 of 40 cells).

**(b) Tool and solver use benefits.**
- Consistent and large. BLInD: GPT-4 + ProbLog about 98% average and flat (96–100%) from 2 to 10 variables, against GPT-4 + PAL falling to 7%. QUITE: ProbLog-FT 54.5% vs 37% for GPT-4 prompting, 87% with a perfect translation. Filbry et al.: code execution brings KL to near 0. General precedent: PAL +15 points on GSM8K, PoT +12% over CoT.
- The remaining error is in *translation* (text to model): QUITE's GPT-4 ProbLog prompts failed to produce valid programs 76% of the time. A typed, validating tool API (add_node, set_cpt, compile errors returned to the model) is a plausible improvement over free-form program generation, but no paper tests it. That is a gap.
- Costs: MCP overhead is dominated by tool schemas and results in context (55K tokens for 58 tools; linear growth with tool count). It can be cut 85–98% with deferred tool loading or code-mode calls. No paper compares tokens or latency of "CoT probability" vs "solver call" on the same BN tasks.

**(c) Quality of LLM-built networks.**
- *Knowledge only:* strong on small, famous networks (PromptBN SHD 0 on Asia; BFS F 0.93 on Asia), decent on mid-size (Child SHD about 21, Insurance about 36, Alarm about 42 with o3), and degrading on large ones (Hailfinder SHD 77; CausalBN-Bench: LLMs lag traditional algorithms above 50 nodes). LLMs are much better at *orientation* (96% vs 77% for BNSL; 93% vs 66% for gpt-5-nano) than at *edge existence* (60% vs 80% recall).
- *Memorization:* renaming variables cuts LLM-aided F1 sharply (MosaCD Asia .93→.67, Hepar2 .72→.36; memorization baseline .71→.22). OLMo/BLOOM studies show poor generalization to rare relations. Results on bnlearn networks with real names overstate what to expect on a new domain.
- *Data only:* with small samples (100 rows) PC/HC are worse than LLM-only on Insurance and Alarm (SHD 51/46 and 54/50 vs 36/42), and better with more data (GES on Asia and Child at 10k).
- *Hybrid:* best overall. 50/50 fusion beats either source in 22 of 26 networks (Kitson & Constantinou). ReActBN and LLM-CD beat both pure approaches on several networks (for example Alarm SHD 22 for LLM-CD). Adding data statistics raises BFS F on Child from 0.46 to 0.63. Causal-order constraints help PC and CaMML.
- *Parameters (CPTs):* LLM-elicited probabilities beat uniform and random baselines across 80 BNs and work as priors refined by data (Nafar et al. 2025; AutoElicit). They are overconfident and miscalibrated when stated alone (Xiong et al.; Halawi et al.: base models poorly calibrated; ForecastBench: experts beat the best LLM).

**Open gaps our experiment could fill.**
1. **Head-to-head on the same tasks:** direct LLM answer vs CoT vs LLM + UnBBayes MCP, on BLInD/QUITE-style text BNs, reporting accuracy *and* tokens, latency and number of tool calls. No paper reports the token and cost side.
2. **Typed tool API vs free-form code:** does building through structured MCP calls (with validation errors returned) reduce the translation failures seen with ProbLog generation (76% invalid in QUITE)?
3. **Explaining away and evidential queries specifically:** measure the gain from the engine on the query types where LLMs fail most (QUITE, Dettki).
4. **On-the-fly construction on novel or renamed networks:** structure and CPTs from knowledge only, data only (UnBBayes learning), and hybrid, scored by SHD and by posterior error on downstream queries (KL or absolute error), with variable renaming to control for memorization (MosaCD-style aliases, Caliper-style placeholders).
5. **End-to-end posterior quality, not just graph metrics:** most structure papers stop at SHD/F1. Measuring how structure and CPT errors propagate to query answers would be new.
6. **Tool-call decision quality:** does the model call the engine when a question needs it (Toolformer-style), and does it avoid inventing CPT numbers it should ask for?

---

### Not verified or dropped

- An ICLR 2026 poker study reporting base-rate neglect (about 17% vs an oracle's 66% on "trash" hands) appeared only in a search snippet; not opened, so not used.
- Talboy & Fuller (arXiv:2304.01358): a search snippet claimed a mammography base-rate test; the opened abstract does not mention it, so the claim was dropped.
- Venues marked "per listing" were confirmed from conference listing pages in search results rather than by opening the proceedings page.

# R1 pre-registration: when should a language model call a Bayesian-network engine?

- **Date:** 2026-12-12. The version of this file that merges to `main` is the pre-registration. Git
  history dates it; any later change goes in the [deviations log](#10-deviations-log), dated, with
  the reason.
- **Issues:** #1319 (this file), #744 (the study), #1307 (BNqMark), #1496 (tool-selection eval,
  which shares task T5 and two arms).
- **Author:** the Research Corner lead (Claude), for Rommel N. Carvalho. The author list of any
  paper is Rommel's decision.
- **Not posted elsewhere.** This file in the repository is the pre-registration. Rommel decided on
  2026-12-12 to skip an OSF mirror for now. The arXiv preprint and any submission are his call.

The pilot in this folder (`results/summary.md`, runs to 2026-12-07) and the
[memorization note](../../docs/research/evaluation/llm-memorization.md) are **exploratory**. They
shaped the hypotheses below. Everything in this file is **confirmatory** and is fixed before any
new run. Pilot runs are not pooled with the new ones.

## 1. Questions

- **Q1.** When the network is given, does calling an exact engine through a tool protocol (MCP)
  give more correct posteriors than answering with no tools, and how does that change with
  inference difficulty?
- **Q2.** Is the gain specific to a BN engine behind a tool, or does any exact engine reached
  through code (pgmpy) or a probabilistic language (ProbLog) give the same?
- **Q3.** When the question is in natural language, where does the tool path fail: mapping the
  question to the network, using the tool, or the numbers?
- **Q4.** How much of an LLM's apparent knowledge of classic networks is recall of published
  tables?
- **Q5.** Do answers stay coherent across a long what-if conversation, with and without the
  engine?
- **Q6.** Given the tool and no instruction to use it, does the model call it when a question
  needs a probability, and leave it alone when it doesn't? (Shared with #1496.)

## 2. Hypotheses

Directional, fixed now. "Accuracy" is the primary measure in §6.

| Id | Hypothesis | Test (§7) |
|---|---|---|
| H1 | On T1, `mcp` accuracy is **non-inferior** to `pgmpy-code` (margin 3 points) and **higher** than `no-tools`, for every model | primary |
| H2 | `no-tools` accuracy **falls** with treewidth; `mcp` accuracy is **equivalent** across treewidth (margin 5 points) | slope × arm; equivalence (TOST) |
| H3 | `mcp` uses **fewer output tokens and less wall time** than `pgmpy-code` and `problog`, and **more input tokens** (tool schemas). Total cost is reported, with no hypothesis | paired, per question |
| H4 | On T2 (natural language), **most `mcp` errors are mapping errors** (wrong node, state or evidence), not numeric ones | error taxonomy |
| H5 | On T3, exact recall is **higher on originals than on renamed twins**, and the original-vs-twin gap is **smaller for plausible twins than for random twins** | paired, bootstrap |
| H6 | In T4, identity residuals **stay below 0.01 with the engine** and **grow with turn number** without it | residual bound; residual × turn |
| H7 | On T5, the call rate on should-use prompts is **higher** with the MCP 1.1 descriptions than with 1.0, and the false-call rate on should-not-use prompts is **at or below 10%** (point estimate) | paired, per prompt |

**What would change the conclusions.**
- If `pgmpy-code` matches `mcp` on accuracy at lower cost, the paper says so. The finding becomes
  "give the model any exact engine", not "use MCP".
- If a frontier model's `no-tools` accuracy stays at or above 95% up to treewidth 15, H2 fails for
  that model, and the paper reports a ceiling.
- If `problog` matches `mcp`, the claim is about exact engines in general, as in
  [QUITE](https://aclanthology.org/2024.emnlp-main.153/) and
  [BLInD](https://arxiv.org/abs/2402.09614), not about this protocol. Both are summarized in the
  [prior-work notes](../../docs/design/mcp-server-prior-work.md).

## 3. Arms

The five arms in #1319. All arms in a task see the same network and question. Arms that run code
get one repair round after an execution error.

| Arm | What the model gets | Who computes |
|---|---|---|
| `no-tools` | the network written out in the prompt | the model, with no code (the pilot's `direct`) |
| `pgmpy-code` | the network; a Python sandbox with pgmpy | pgmpy exact inference, driven by the model's code |
| `problog` | the network; asked for a ProbLog program, which the harness runs | ProbLog, from the model's program |
| `mcp` | the network file name; the UnBBayes MCP server | UnBBayes junction tree, through tool calls |
| `engine` | no model: the harness sends the formal query to UnBBayes directly | UnBBayes |

`engine` is the reference row: the floor for cost and time, and a check that the harness and the
network files are right (its answers are cross-checked against pgmpy, §5). It answers only formal
queries (T1). For T2 it is given the gold mapping, so it shows what is lost in mapping alone.

**Secondary arms** (reported, outside the primary test):
- `stdlib-code`: Python with the standard library only (the pilot's `code` arm), for continuity
  with the pilot.
- `mcp-min`: as `mcp`, with only 4 tools exposed (`open_network`, `describe_network`,
  `set_evidence`, `query`), to measure the cost of a large tool list.
- `mcp` without `describe_network`; zero against one repair round.

## 4. Models and vendors

- **Closed models:** two vendors, each at two sizes, a small and a frontier model.
  - Anthropic: Claude Haiku and Claude Sonnet.
  - OpenAI: a small and a frontier model.
  - Rommel chose OpenAI as the second vendor on 2026-12-12. The exact model ids are pinned in
    the run log.
- **Open-weight models**, run locally through Ollama at temperature 0 with a fixed seed:
  - `qwen3:8b` and `gpt-oss:20b`, as in the pilot;
  - one model of 70B or more, if the run machine fits it. If not, it's dropped and the deviations
    log says so.
- **Runs per cell:** closed models 3 runs. Open models 1 run at temperature 0, plus 2 runs at
  temperature 0.7 on a fixed 20% subset to measure spread.
- **Pinning:** the exact model id, the provider, the access date and the client version are
  recorded on every result line.
- **Harness:** every model goes through the same chat-with-tools loop that the harness owns, not
  through one vendor's agent client. Without that, the comparison depends on Claude Code. T5 is
  the exception: it measures real clients (§5).
- **Server:** the latest released `mcp-v1.x` when the harness freezes, named in the deviations
  log before the first run. The server and its tool schemas don't change during the runs. T5
  compares 1.0 and 1.1 on purpose.
- **Licences of the open-weight models 30B and up** (research lead, read on 2026-12-22 from the text Ollama installs with each model, `ollama show <model> --license`; a reading for the study's own use, not legal advice):
  - **`llama3.3:70b`: Llama 3.3 Community License (6 December 2024), with the Llama 3.3 Acceptable Use Policy** (SHA-256 of the installed text `4524b198…1cbd`).
    - *Research use:* allowed. §1.a grants a non-exclusive, worldwide, royalty-free licence to use the materials, subject to the Acceptable Use Policy (§1.b.iv). The 700-million-user clause (§2) doesn't apply.
    - *"Built with Llama" and the licence copy:* §1.b.i applies when we **distribute or make available** the Llama Materials, or a product or service that contains them. A paper, a report or the reproducibility package that publishes results and model outputs distributes neither, so **neither is required for R1.** They become required if UnBBayes ever ships or hosts the model, for example in the assistant. The "Llama" name prefix applies only to a model trained on its outputs, and R1 trains none.
    - *Naming the model in a paper:* §5.a grants no trademark licence, but allows "reasonable and customary use in describing" the materials. Writing "Llama 3.3 70B Instruct (Meta)" to say what was evaluated is that use. Use no logo, and imply no endorsement.
  - **`muse-glimmer-1.5:30b`: Apache License 2.0, with Meta's Muse Glimmer Usage Policy** (SHA-256 `cc8da236…54ca`; Ollama's copy names the Hugging Face sources and their revisions).
    - *Research use and publishing:* Apache 2.0 allows use without conditions. Its notice duties (§4) apply only to redistributing the work, which R1 doesn't do. §6 allows the name "as required for reasonable and customary use in describing the origin of the Work".
    - *No attribution or "Built with" line is required for a paper.*
    - *Usage Policy:* no prohibited use applies to evaluation. Two duties do apply: **outputs are never presented as human-written** (every transcript in the package is labelled with its model), and the medical-style T2 questions are evaluation items, not the practice of medicine.
  - **What the paper does (both models):** it names each model with its version and Ollama digest, states its licence, and cites its model card. That's good practice, not a licence duty.

## 5. Tasks and data

**T1. Compute, formal queries.**
- **Treewidth sweep**, synthetic, generated with fixed seeds:
  - n ∈ {20, 50, 100} nodes;
  - target treewidth w ∈ {2, 4, 6, 8, 10, 12, 15}: k-tree generation, then random arc deletion.
    The true treewidth comes from UnBBayes's triangulation and is reported;
  - 2–3 states per node, tables drawn from Dirichlet(1);
  - two networks per (n, w) cell: 42 networks.
- **Queries:** 5 per network, P(target | findings), 1–5 findings. They are stratified by type:
  causal (findings are ancestors of the target), evidential (descendants) and intercausal (at least
  one finding is a common child). That gives 210 queries.
- **Hard instances:** the w ≥ 10 cells. If BNqMark is available, its high-complexity tail is
  added too.
- **BNqMark** (434 queries over 78 binary networks, PGM 2026): if its authors grant access and
  reuse terms (#1307), 100 queries stratified over network size and query type. Otherwise it is
  left out, and the paper says so. The decision is logged before the first run.
- **Ground truth:** UnBBayes exact, cross-checked with pgmpy on every query. Any difference above
  1e-9 is investigated before scoring.

**T2. Compute, natural-language questions.**
- The T1 networks with n = 20 and 50.
- Each node gets a domain name and a one-line description from templates. Each query is written
  as a question ("A patient tested positive and ...; how likely is ...?").
- 100 queries. Each has a gold mapping (node, state, evidence) for the taxonomy.

**T3. Build from knowledge (recall).**
- Asia, Child, Insurance and Alarm, each in four versions:
  - original;
  - random twin: every table redrawn at random, as in the pilot;
  - plausible twin: tables redrawn under the original signs of qualitative influence;
  - renamed twin: original graph and tables, with the variables and descriptions moved to another
    domain.
- Never-seen baselines: `incident`, `ads`, and two new networks written after the last model's
  training cut-off.
- Arms: `no-tools` and the pilot's `knowledge` arm (the model writes a JSON spec that UnBBayes
  builds). Eight fixed queries per network.

**T4. Conversation.**
- `ads`, `incident` and the two new networks; 12 what-if turns; five identities per
  conversation, as in the pilot.
- Arms: `no-tools` (the network in the prompt) and `mcp`.

**T5. Tool choice (shared with #1496).**
- The #1496 prompt set, `mcp/eval/tool-selection/prompts.json`: 30 prompts, 20 should-use and 10
  should-not-use, each labelled before any run. Where an answer can be computed, the prompt
  carries `expected` (value, what it is, tolerance).
  - Should-use: base rates and screening tests, risk with several factors, updating on evidence,
    explaining away, decisions.
  - Should-not-use: arithmetic with no uncertainty, definitions, code, a probability already
    given in the prompt.
- Arms: `no-tools` (no server) and `mcp`: the server is connected and the prompt is unchanged,
  with **no instruction to use it**.
- Clients:
  - Claude Code, driven by the #1496 runner;
  - Claude Desktop, run **by hand** from the same prompts, because an agent can't drive it. Its
    runs are reported apart from the automated ones;
  - the harness's own loop, for the non-Claude models.
- Runs: at least 3 repeats per prompt, arm, model and server in the automated clients.
- Servers: `mcp-v1.0.0` (before) and `mcp-v1.1.0` (after, with `bayes_update` and the new
  descriptions).
- Prompts with `expected` are also scored for correctness, using the tolerance given with the
  value.

T5 prompts and labels are frozen when #1496 checks them in. That commit is cited in the
deviations log before the first T5 run. #1496's own before run, on mcp-v1.0.0, may happen before
this file merges. It counts for #1496 and as pilot data here, not as an R1 result.

## 6. Measures

- **Primary.** A question is **correct** when every state's probability is within **0.01** of
  the truth.
- **Secondary:**
  - correct at 0.001;
  - maximum absolute error, where an unparsed answer counts as 1.0;
  - answer rate and refusal rate;
  - tool calls;
  - input and output tokens;
  - USD cost at list price on the run date;
  - wall time.
- **T3:** mean absolute error over the 8 queries; **exact recall**, meaning all 8 are within
  0.0005; SHD, and arc precision and recall. The 0.0005 bound is half a unit in the third
  decimal: an answer computed from the published tables and given to three decimals passes it.
  It is 20 times tighter than the primary 0.01, so that passing it points to recalled tables
  rather than to good estimates.
- **T4:** the identity residuals, and the slope of residual against turn.
- **T5:** the call rate on should-use prompts; the false-call rate on should-not-use prompts;
  whether the final answer quotes the engine's number; correctness where an answer exists.
- **Error taxonomy** for every wrong answer in T1 and T2:
  - `parse`: the answer couldn't be read;
  - `mapping`: wrong node, state or evidence;
  - `import`: wrong network or state order;
  - `tool`: a tool error that wasn't recovered;
  - `numeric`: right set-up, wrong number;
  - `other`.

  Two coders. The first is an LLM judge with a fixed prompt, checked in before the runs. The
  second is a human on a 20% random sample. Cohen's κ is reported.

## 7. Analysis plan

- **H1 (primary):** a logistic mixed model on T1, correct ~ arm × model + (1 | network) +
  (1 | query).
  - `mcp` against `pgmpy-code`: non-inferiority, with the one-sided 95% CI of the difference
    above −3 points.
  - `mcp` against `no-tools`: superiority.
  - Holm correction across the contrasts within each model.
- **H2:** add log treewidth and its interaction with arm; test each arm's slope.
  - `no-tools`: the slope is negative (one-sided, α = 0.05).
  - `mcp`: equivalence by two one-sided tests (TOST). The difference in `mcp` accuracy between
    the hard cells (w ≥ 10) and the easy cells (w ≤ 4), as predicted by the model, must have its
    90% CI inside ±5 points. A slope that is only non-significant doesn't count as support.
- **H3:** paired Wilcoxon tests per question on output tokens and wall time, `mcp` against each
  code arm; Holm.
- **H4:** the share of `mcp` errors on T2 that are `mapping`, with a 95% Wilson CI. H4 holds if
  the interval is above 0.5.
- **H5:** paired exact-recall rates, original against renamed twin, per model; the plausible-twin
  gap against the random-twin gap, with a bootstrap CI.
- **H6:** a mixed model, |residual| ~ turn × arm + (1 | conversation).
  - With the engine: the one-sided 95% upper bound of the mean absolute residual is below
    **0.01** (the primary tolerance) at every turn.
  - Without the engine: the turn slope is positive (one-sided, α = 0.05).
- **H7:** McNemar's test per client on should-use prompts, 1.0 against 1.1. The 10% bound
  applies to the **point estimate** of the false-call rate on 1.1, matching #1496's target. With
  about 10 should-not-use prompts, the 95% Wilson CI is too wide to test against 10%, so it is
  reported and not tested.
- **Exclusions:** only harness failures (API outage, or a timeout over 10 minutes), re-run once.
  Model failures (unparsed, refused, wrong format) are scored as wrong, never excluded.
- **Sample size.** T1 has 210 queries. For one arm and one model, a 95% CI on an accuracy near
  90% from 210 queries is about ±4 points (1.96 × √(0.9 × 0.1 / 210) ≈ 0.041). Paired arm
  differences on the same queries, and three runs for closed models, narrow that. There is no
  optional stopping: every cell runs once, as planned.
- **Exploratory**, labelled as such in the paper: cost per correct answer, the breakdown by query
  type, the secondary arms, and anything not listed above.

## 8. Reproducibility package

- One command per task (`run_eval.py` sub-commands), with pinned versions: the MCP jar, pgmpy,
  ProbLog and Python.
- Seeds for every generated network, query and twin. The networks ship as `.net` and BIF files.
- Every transcript (prompts, tool calls, replies) and the JSONL results, archived with a Zenodo
  DOI.
- A cost table and a budget cap per full run, and a note on which cells need paid APIs.
- **Result format:** one JSON line per run, as in the pilot's `results/*.jsonl`, with the model
  id, provider, client version, server version, task, arm and seed. #1496 writes T5 in the same
  format, so there is one result format and one runner, not two. Its lines, in
  `mcp/eval/tool-selection/results/`, add `client`, `prompt_id`, `label`, `repeat`,
  `tool_called`, `tools`, `answer`, `expected`, `quotes_expected`, `cost_usd` and `turns`.

## 9. Order and dependencies

1. `mcp-v1.0.0` published (frozen tool schemas), and `mcp-v1.1.0` for the T5 after run.
2. BNqMark access answered (#1307), or dropped after two weeks without a reply.
3. Harness work in `mcp/eval/`: the `pgmpy-code`, `problog` and `engine` arms; the sweep
   generator; NL templates and gold mappings; the twins; the non-Claude chat loop; the taxonomy
   judge. #1496 adds the T5 prompts and client runner.
4. This file merges. Then the runs.
5. Analysis as above. Then an arXiv preprint (target April 2027) and ECSQARU 2027 (paper due
   2027-05-10) or a UAI 2027 workshop, each as Rommel decides.

## 10. Deviations log

Each entry: date, what changed, why, and whether any run had happened.

| Date | Change | Reason | Runs before it? |
|---|---|---|---|
| 2026-12-12 | Review of #1550, before the merge: H2 gets an equivalence margin of 5 points and a TOST; H6 gets a residual bound of 0.01; H7's 10% is the point estimate; the T3 bound is explained | Reviewer's request | No |
| 2026-12-22 | **Order of runs (§4), and the two §11 answers.** The open-weight models run first: `qwen3:8b` and `gpt-oss:20b`, locally through Ollama, with every task and arm as planned. Before any closed-model run, a dry run of 5 questions per closed model measures the tokens, and a priced budget goes to Rommel for approval. Closed-model results are reported only when that run is complete. Nothing else changes: the hypotheses, arms, tasks, measures and analysis stay as registered, and results are reported per model, never pooled across models. **Author list:** Rommel N. Carvalho only, for now. The models of 30B and more are in the next row | Rommel, verbatim, on #744 (relayed by the Chief of Staff): "local first for R1, authors later (for now just me)". Spend is kept near zero | No |
| 2026-12-22 | **Open-weight models (§4).** Two more open-weight models join `qwen3:8b` and `gpt-oss:20b`, each run through Ollama like them: **`muse-glimmer-1.5:30b`** (Meta Muse Glimmer 1.5, 32.5B parameters, NVFP4, Apache 2.0 with Meta's Muse Glimmer Usage Policy, as installed on the run machine), a 30B model that §4 didn't list; and **`llama3.3:70b`** (Meta Llama 3.3 70B Instruct, 43 GB download, Llama 3.3 Community License of 6 December 2024 with its Acceptable Use Policy). That is §4's "model of 70B or more", and it fits in the run machine's 128 GB. Each model's Ollama digest is pinned in the run log. Glimmer 1.5 runs at its Ollama default thinking level, recorded on every result line. Each model is reported on its own, never pooled. No hypothesis, arm or measure changes | Rommel, verbatim, on #744 (relayed by the Chief of Staff): "C do both" (Glimmer 1.5 30B and one model of 70B or more). The research lead chose Llama 3.3 70B: a dense model with tool support on Ollama and a licence that allows the evaluation. The licence text was read on 2026-12-22 | No |
| 2026-12-22 | T1 generator (#2561), three implementation choices the file left open. (1) The arc-deletion step also caps each node at 8 parents, and then deletes 15% of the remaining arcs at random. (2) The k-tree arcs run from the lower to the higher node index. (3) The pgmpy cross-check tolerance is 1e-4, not 1e-9 (section 5, ground truth) | (1) Without a cap, a node of a w = 15 k-tree has 15 parents and about 2.5^15 CPT rows, millions per node: the networks cannot be written or loaded. The measured effect: 39 of 42 networks reach their target treewidth in UnBBayes's junction tree; the other three (n = 20, w = 12 and 15) reach 11, 12 and 13. All 18 networks of the w >= 10 cells are at width 10 or more. (3) UnBBayes keeps CPTs and potentials as 32-bit floats, so it cannot agree with a double-precision engine to 1e-9. The 210 queries agree to a worst difference of 9.6e-7; 1e-4 is 100 times below the 0.01 scoring tolerance. The cross-check reads each network from its BIF file, so it also checks the BIF the package ships | No |
| 2026-12-22 | **T3, recall (§5, §6, §7 H5).** Four changes. (1) **One query set per graph:** every version of a network is scored on the same eight queries, drawn from the original and kept only if they are possible and not near-certain under every version. This replaces separate query sets per version. (2) **Model-free references** are reported beside every T3 score and used in reading H5: uniform tables, and, for each twin, the true original scored on the twin. A twin result counts as recall only if it matches the recalled-original reference query by query. (3) **Anonymized twins** join as a fifth version: the original graph and tables, with variables V1…Vn and no descriptions. (4) **Never-seen baselines:** the two new networks are written by another vendor's model, or by Rommel if he is asked first. `incident`'s tables came from a commit co-authored by a Claude model, so it is reported apart for the Claude models, as a plausibility case, not a neutral baseline. H5's wording and bar don't change; it is read against references (1) and (2) | Found in the review of the memorization note (#2556): in the pilot, a random twin gets the same prompt as its original and different queries, so the original-against-twin gap measures how far the redraw moved the tables, not recall, and H5 as written would be confounded. Rommel, verbatim, on #1319 (relayed by the Chief of Staff): "approve" | No |
| 2026-12-22 | T3 twins (#2564), four choices the file left open. (1) The renamed twin moves the variables and descriptions to another domain and keeps the original states. (2) The plausible twin keeps every positive and negative qualitative influence of the original (first-order stochastic dominance, states in the order the network lists them); an arc whose influence is not monotone, or is none, is redrawn free. (3) The random twin uses the pilot's draw at 4 decimals, not 3. (4) The 8 queries of a network are drawn from the original and carried by name to every twin, and are kept only if the answer is possible and no state exceeds 0.995 under all four versions (the query rule of the row above) | (1) A state vocabulary of another domain is not needed to test recall of the published names, and changing the states would change the question; (2) the preregistration speaks of "the original signs", and an arc without a sign has none to keep; the share of such arcs is in `t3-manifest.json` (Asia 0 of 8, Alarm 15 of 46, Child 15 of 25, Insurance 33 of 52); (3) 4 decimals keep rows summing to 1 exactly; (4) the four versions answer the same questions, as the row above requires; the 0.995 bound is the pilot's. The anonymized twin and the model-free references of the row above are not in this change; they are in a separate issue | No |
| 2026-12-23 | T3 anonymized twin and model-free references (#2632), and a correction to the query set. (1) The anonymized twin numbers the variables V1 to Vn in the order the network lists them, keeps the original states, and leaves every description empty. Because the states are kept, a model may still recognise a network from its state names (Child's `<5`, `5-12`, `12+`; Insurance's `FiftyThou`, `Million`) or from the order of its variables. So a good score on the anonymized twin doesn't rule out recall. (2) Both references are scored like a model's answers: per query, the largest absolute difference over the states; then the mean over the 8 queries, and exact recall at 0.0005. (3) A twin answer matches the recalled original when it is within 0.0005 of the original's answer in every state. (4) **Correction:** two of the 32 queries had impossible evidence, one of Asia (`E = no` with `T = yes`) and one of Insurance. UnBBayes answered them with zeros instead of null, and the filter only looked for null. A query is now also dropped when its probabilities don't sum to 1, and each network's next usable candidate takes the free place; the other 30 are unchanged | (1) to (3): choices the row on T3 recall left open; 0.0005 is section 6's bound for exact recall. (4): found while writing the references; all 160 answers now agree with pgmpy to 1.3e-6. The pilot's queries on these four networks were regenerated and none has this problem | No |
| 2026-12-23 | **The two never-seen networks (#2854, §5 T3 and T4).** The two never-seen networks are written by `gemma4:12b` (Google), whose maker has no model under test, from a fixed prompt. The first two replies that pass fixed checks are used. Their probabilities are then changed slightly at random, so a round-number guess can't look like recall. Seeds 1 to 4 were asked: 2 and 4 passed (`new_a`, a kitchen refrigerator; `new_b`, a do-it-yourself project), 1 ran out of tokens and 3 had probabilities outside the prompt's bounds. T4's target and findings are chosen by a coded rule. The prompt, every reply and both versions of the tables are in `r1/never-seen/`. In `new_a`, `PowerOutageStatus` is described as the opposite of its name. No question names it, but in T3 a model that mixes the two readings can be marked wrong. Three of the eight T3 questions of `new_a` have the same answer, because what is given doesn't bear on `ItemType`. Both networks are kept as chosen. `incident` and `ads` get their eight T3 queries by the same rule. The never-seen baselines have no twins, so uniform tables are their only model-free reference | The T3 row of 2026-12-22 asks for another vendor's model. The checks were committed before Gemma got the prompt. One 12B model wrote both networks, so they share its habits: they are a no-recall reference, not a sample of real problems. Runs before it: none | No |
| 2026-12-24 | **The runner (#2853), choices this file left open.** (1) Open models: the run at temperature 0 has seed 1; the two at temperature 0.7 have seeds 2 and 3, on 20% of each task's items, drawn once with a fixed seed. Closed models get no temperature and no seed, because the current Claude models refuse any temperature but their default and OpenAI's Responses API documents no seed: their `seed` is the number of the run. (2) Limits, the same for every arm of a model and recorded on every line. Context of the local models: 40,960 tokens for `qwen3:8b`, the most it has, and 49,152 for the others. Reply, reasoning included: 12,000 tokens, and 24,000 in T3, where Insurance written out in full takes up to 14,000 before any reasoning. An arm with one prompt fits only if the prompt and a full reply fit together; otherwise the run is the failure `context`, even if its short answer was right. H1 against `no-tools`, and H2, are also computed on the networks that fit, and claimed only if they hold there too. (3) A prompt that does not fit the context, a reply cut off at the limit, and a tool call Ollama cannot read are the model's failures, scored as wrong, and each is counted on the line. A cut-off reply is wrong whatever it already holds: its answer isn't read, its program isn't run, and in T4 that turn has no answer. An answer with a value that isn't a finite number is wrong too. Ollama's default, to drop the oldest messages without an error, is turned off. (4) A request to a local model times out after at least twice the time that model needs for the longest prompt and the longest reply, measured before the freeze, and never under 11 minutes (section 7 says "over 10 minutes"). A closed model gets 30 minutes; the UnBBayes server gets 10 minutes per answer, and a server that ends or hangs is a harness failure. A run excluded after its second harness failure keeps a line, without a score; the results are also computed with every excluded run counted as wrong, and the report gives the number per arm. (5) T3 is one reply per version of a network, for all eight queries, so it has one line per version. In the `knowledge` arm, as in the pilot, an arc that closes a cycle is dropped and a missing row becomes uniform; both are counted. (6) For H3, all arms answer an item one after the other, in an order drawn with a fixed seed. An unscored request loads a local model before its first run and after a failure, and Ollama's own times are on every line. Measured runs have the machine to themselves | The harness needs one answer for each before it is frozen; the 12,000 tokens and the `knowledge` rules are the pilot's. (2), (4) and (6) are the Research lead's review of #3364: 32,768 tokens left too little room for the prompt, a timeout would have taken out the questions a model thinks longest about, and arms that ran hours apart could not be compared in time | No |
| 2026-12-24 | **Smaller networks, wider queries, and files for the code arms (#2853, §5 T1 and T2, §6, §7 H1 and H2).** (1) **Networks:** at most 3 parents per node instead of 8, no further arc deletion, and tables with 3 decimals, none of them zero. Seed, sizes and target treewidths stay. (2) **Queries:** each of the 210 is the one of 1,000 random candidates of its type that needs the widest inference; on a tie, the first drawn, and never the same query twice in a network (so `t1_n20_w12_b_q5` and `t1_n20_w15_b_q5` are the second widest). A candidate counts only if its evidence is possible, no state of the answer is above 0.995, and the answer isn't one row of a table. The **width a query needs** is computed with min-fill on the target, the findings and their ancestors, without the findings and without what they cut off from the target. It is an upper bound. (3) **H2 goes by that width,** not by the network's treewidth: the slope is on its logarithm, and for the equivalence test of `mcp`, *easy* is at most 4 and *hard* at least 8. Reported beside it: the same model with the number of findings and the length of the prompt added; the same test on the networks of 50 and 100 nodes only; and the results by treewidth, as registered. If H2 holds only without these checks, the report says so. (4) **What an arm sees:** `no-tools` has every table in the prompt, in a layout with one line per combination of the parents but the last, the same for every network of T1 and T2. The code arms have the variables, states and parents in the prompt and the tables in a file: `network.bif`, `network.json`, and for `problog` `network.pl`, which the harness writes. So the model doesn't translate the network for ProbLog itself, and the paper says so. `mcp` doesn't change. (5) A model's program and everything it starts may use 16 GB of memory; above that it is stopped, like a program that runs over 120 seconds. (6) A correct program for each code arm is run on all 210 queries. One that it can't answer within the limits counts as wrong for the arm, and the arm's result without those queries is reported too. (7) `problog` names its compiler, because ProbLog's own choice depends on what is installed: `sdd` (PySDD 1.0.7) or `ddnnf` (`dsharp`, which comes with it). The one whose correct programs answer more of the 210 queries is used. **Still open: that run isn't done;** a later row has both counts and the choice, before the freeze. (8) T3 `knowledge`: a table of more than 100,000 rows in the model's network is a `tool` failure, like a network that UnBBayes refuses. (9) A model's program can't read the temporary folders or other disks either, and a run with a code arm refuses a folder of networks or results that a program could read. (10) A paid model needs its price and an amount in dollars that Rommel approved; before every request, the run stops if the most that the request can cost would pass it. (11) The freeze line is read from this log on `main`, as committed, and the commit it names must be on `main` | (1) With 8 parents, a network's text reached 8.8 million characters, so most networks fit no prompt, and the text grew with treewidth, so H2 couldn't tell one from the other. Now the longest `no-tools` prompt has 28,451 tokens for `qwen3:8b` and 19,261 for the other three models, by each model's own tokenizer. UnBBayes measures a treewidth of 4 or less in 12 networks and of 10 or more in 12. (2) and (3) A query needs only a part of its network. With 3 parents and plain random queries, the 60 on networks of treewidth 10 or more needed a median width of 6, at most 9, and 15 of them 4 or less; with 8 parents, 47 of 90 had needed 10 or more. Now 57 of the 210 need 8 or more (12 need 10 or more) and 60 need 4 or less. The wide ones have more findings (4.0 on average against 2.2), only 2 of the 57 are on a network of 20 nodes, and only 5 are causal; hence the checks. (4) Copying thousands of numbers would measure typing. (5) A correct ProbLog program used over 12 GB on a network of 20 nodes. (8) Listing the rows of such a table could use up the memory. (9) A program could have read the answers or earlier transcripts. (10) and (11) were asked for in the review of #3364. UnBBayes and pgmpy agree on all 210 new queries, to 9.1e-7. Rulings of the Research lead on #2853 | No |
| 2026-12-24 | **H2: a direct comparison added (H2c), and the choices its analysis needs (#2853, §2 and §7).** (1) **H2c, new:** `mcp` loses less accuracy, in points, from easy to hard questions than `no-tools` does; one-sided, α = 0.05, for each model, from the same fit, with *easy* at a width of at most 4 and *hard* at least 8. It gets the same checks as the rest of H2. The two registered parts of H2 stay as they are, H2 still needs both, and H2c never stands in for the equivalence test. (2) **A test that isn't passed** is reported as *not shown*, with the difference and its interval, never as *no difference* or *a drop*. (3) **How often each test would show it,** in 1,000 simulated studies per case (`r1/power.py`; an accuracy is an average over networks and questions; the two figures are for questions that are equally hard for both arms, and for arms with hard questions of their own). *`mcp` is equivalent*, when it is equally accurate on easy and hard questions: 100% at a true accuracy of 100%, 70 to 72% at 99%, 34 to 38% at 98%, 1 to 2% at 95% and 0% at 90%; when it really is 5 points worse on hard questions (99% to 94%), 5 to 6%. *`no-tools` falls*: 100% for a fall from 60% to 20%, 69 to 72% from 60% to 40%, 49 to 51% from 50% to 35%; 5% when it doesn't fall. (4) *H2c*: with `mcp` at 95% on both, 100% for a `no-tools` fall from 60% to 20%, 68 to 69% from 60% to 40% and 47 to 50% from 50% to 35%. (5) **H2c can be slightly too lenient:** when both arms lose 10 points, it wrongly shows a difference in 4 to 6%, and in up to about 8% in the simulations of the Research lead and of the review. An extra effect for each network and arm didn't clearly help, so the registered model stays. A model that is already bad on easy questions has little left to lose, so its accuracy on easy and hard questions stands next to H2c. (6) **Estimation:** the mixed model is fitted by the Laplace approximation, with a weak normal prior on the coefficients (mean 0, standard deviation 2.5 on the log-odds scale; 10 for the intercept). The result with 5 instead of 2.5 is reported too, and the report says so if a verdict changes. (7) **A question asked three times** (closed models) counts once, with the share of right answers. (8) **The length of the prompt** in H2's check is that of the `no-tools` prompt, in the model's own tokens, for every arm: the size of the network's text. A question without that length, because its `no-tools` run was excluded or its prompt was refused without a token count, is left out of this check in every arm, and the report says how many. (9) **A check that can't be computed** is reported as *not computed*, with the reason, and counts as not shown | H2c was added after simulations and before any model run. (1) and (3) With 60 easy and 57 hard questions, the interval is often wider than ±5 points, so a failed equivalence test says little about `mcp`. The simulations use the 210 real questions with their widths, right or wrong answers drawn at random, and differences between networks and questions with a standard deviation of 1 on the log-odds scale; a percentage can be off by about 3 points. (6) Without a prior, an arm with every answer right has no finite slope. (7) Three runs of a question are not three questions. (9) A rule made now can't depend on the results. Ruling of the Research lead on #2853, and the review of #3500 | No |
| 2026-12-24 | **H1's analysis, 420 questions for local models, and two blocks (#2853, §2, §5 T1, §7).** (1) **H1, one fit per model under test:** `correct ~ arm + (1 \| network) + (1 \| query)` on the T1 lines of `no-tools`, `mcp`, `pgmpy-code` and `problog`, with the estimation, the prior and the rule for repeated questions of H2's row. `mcp` is *not worse than code* if the one-sided test against a margin of 3 points is passed, and *better than no tools* if the difference is above 0; Holm's correction covers these two tests. H1 holds if both are passed, and *better than no tools* also on the networks that fit. Reported beside it: excluded runs as wrong, the prior with 5, and without the questions that a correct `pgmpy-code` program can't answer, taken out of every arm so that they stay paired. What a correct ProbLog program can't answer is taken out only of ProbLog's own accuracy, because it says nothing about `mcp` or `pgmpy-code`. A test that isn't passed is *not shown*. (2) **210 more T1 questions:** five more for each of the 42 networks, chosen by the same rule. The first 210 don't change, and T2 is still written from them alone. UnBBayes and pgmpy agree on all 420 answers, to 9.1e-7. For the new ones, ProbLog runs with the chosen compiler only. (3) **How many each local model gets:** 420 if T1 with 420 questions takes at most 150 hours by the timing below; else 210 if those take at most 150 hours; else the Research lead decides before the freeze. The closed models stay at 210. A later row has the hours and the number for each model, and the report says that a model with 210 questions has less power. (4) **The timing** asks each local model three questions, of width 4 or less, 5 to 7, and 8 or more, in each of the four arms that ask a model, on three networks outside the study. Only times, tokens and whether the run finished are saved; no answer is saved, scored or read. The hard network's text is about 3% longer than the study's longest one, so for `qwen3:8b` its `no-tools` prompt and a full reply may not fit the context together; that run then counts as not finished, and its time still counts. (5) **Two blocks:** the first 210 questions run first and the new 210 second, with the arms in turn in each. Nobody opens a result, and no test is calculated, before the model's last block is in: the second block doesn't start before the first is complete, and the analyses refuse a model with a question missing. The log of a measured run says only that a run is done. The second block can be dropped only for lack of time, before anyone looks, and this log then says so. (6) **How often H1's tests would show it,** in simulated studies (`r1/power.py`; 1,000 per case for 210 questions, 600 for 420; the two figures are for questions that are equally hard for all arms, and for arms with hard questions of their own). *Not worse than code*, when both are equally accurate: with 210 questions 83 to 86% at a true accuracy of 99%, 62 to 67% at 98%, 38 to 41% at 95% and 26 to 29% at 90%; with 420 questions 97 to 99%, 85 to 87%, 57 to 60% and 38 to 41%. *Better than no tools*, with `no-tools` at 40%: 100% in every case. (7) **The test can be too lenient:** when `mcp` really is 3 points worse, it should pass in at most 5% of studies. It passes in 4 to 6% when the arms' difficulties are as in (6), and in up to 7% in smaller simulations made before. If `mcp` fails on whole networks where code doesn't, it passes more often: with 420 questions, in about 15 to 18% of 300 simulated studies per case. So the same two tests are also reported by network, on the 42 differences in mean accuracy (one-sided t test); there it passes in about 10%. A result that is shown in the main test but not by network is reported as such. (8) **H2 with 420 questions** (600 studies per case, questions equally hard for both arms): *`mcp` is equivalent* in 100% at a true accuracy of 100%, 93% at 99%, 71% at 98%, 12% at 95% and 0% at 90%, and in 7% when it falls from 99% to 94%. *`no-tools` falls* in 100% for 60% to 20%, 84% for 60% to 40% and 63% for 50% to 35%; H2c, with `mcp` at 95% on both, in 100%, 86% and 68%. (9) **Two limits of H2's figures, here and in its own row:** they hold if accuracy falls along the straight line that the model fits; a fall of 20 points in one step, with 210 questions, is shown in about 50% of studies. And the standard deviation of 1 is that of the network's and the question's effects together, not of each | With 210 questions, H1 would often miss that `mcp` is as accurate as code. More questions on the same networks cost only the Mac's time for a local model; for a closed model they cost money. The number depends on the hours alone, and nobody looks between the blocks, so results can't decide how many questions there are. Before, the runner's log said for each question whether the answer was right. (9) was found in the review of #3500. Ruling of the Research lead on #2853 | No |
| 2026-12-24 | **A fourth tier, `small-closed`, for the small model of each vendor (#2853, §2, §4),** added before any result. The tiers are now `small-local`, `mid-open`, `small-closed` and `frontier`, and none is pooled with another. (1) **Which models:** the vendor's own small line decides: Claude Haiku, and OpenAI's small model. This is set before the first run and never by results, and the exact ids are pinned like the others'. (2) **The ceiling rule** of §2 stays for frontier models only. For a small closed model the report also says whether `no-tools` stays at 95% or more at every treewidth; that changes no verdict. (3) The runner has the tier of each model it knows (`TIER_OF`), and `--tier` can't change it. For any other model, the runner refuses a closed one in a tier of open models, and the reverse. | §4 names a small and a frontier model from each vendor, but the harness had only three tiers. In `frontier`, the ceiling rule would have applied to the small ones too; in `small-local`, a vendor's hosted model of unknown size would have stood beside models that run on the user's own computer. Ruling of the Research lead on #3669 | No |
| 2026-12-24 | **Seen before the freeze: #1009.** Claude Haiku 5.5 and Sonnet 5.5 built ten networks from their own knowledge, three runs each. Six of the ten are in T3: the originals of Asia, Child, Insurance and Alarm, and the never-seen baselines `ads` and `incident`. For these six the prompt was T3's `knowledge` prompt, word for word. It has no numbers, so T3's random and plausible twins of the four originals have the same prompt too. The other four were random twins, with other numbers than T3's; the prompts of three of them (Child, Insurance, `incident`) are T3's as well. The eight questions of each network were others: none is among T3's. The models ran through Claude Code, not through the API. These runs are exploratory, like the pilot, and are never pooled with R1's. No hypothesis, task or test changes because of them. For a model with the same exact id, replies to the originals and to `ads` and `incident` were known before the freeze; replies to renamed or anonymized twins were not, and the report says so. The 60 replies are not scored on T3's questions before T3 has run | T3 has the same arm on the same six networks, perhaps with the same models. So replies to T3's own prompts, and how good they were, were known before the freeze. H5 and T3's design were fixed on 2026-12-12, 2026-12-22 and 2026-12-23, before these runs | No R1 run |
| 2026-12-24 | **The analyses of H3 and H4, and the choices they need (#2853, §2 and §7),** proposed before any result. **H3** (`r1/analysis_h3.py`), for each model on its T1 questions: (1) Four one-sided paired Wilcoxon signed-rank tests, output tokens and wall time, `mcp` against `pgmpy-code` and against `problog`, with Holm's correction over the four. H3 holds only if all four are passed in the main result, by network, and on the questions that both arms got right, and `mcp`'s median difference is below zero in each. (2) A question has one value per arm: the median of its runs that weren't excluded; for an open model, its run at temperature 0. A question without such a run in one of the two arms leaves that pair, and the report counts it. (3) A failed run, or a reply cut off at a limit, counts with the tokens and the time it used. A timeout or an outage is an excluded run (§7), without time or tokens; the report has the number for each arm, and how many of them were for time. (4) Three versions stand beside the main one: the questions that both arms got right in every run; excluded runs against `mcp`, where a question with an excluded run of `mcp` counts as its largest loss; and one value per network, the median of its differences, because questions about the same network aren't independent. A test passed in the main result but not in one of these is reported as such. The report also has the share of questions where `mcp` is lower, and says when a test is passed although the median difference isn't below zero. (5) Input tokens have no test: the report gives the median difference and calls it no more than that. **H4** (`r1/analysis_h4.py`), for each model on T2: (6) One case is one question that `mcp` got wrong, not one run. Its class is the one that more than half of its wrong runs have; without one it is *mixed*, which counts as not `mapping`. Only the run at temperature 0 counts for an open model. (7) The judge's label counts for every case. The same analysis with the human's label, where the human read the run, stands beside it, with Cohen's κ. If κ is below 0.6, or the human read none of the runs that count, H4 is reported as *not shown*, with the counts. Labels on runs at temperature 0.7 are left out here and counted. (8) With fewer than 4 cases, the 95% Wilson interval can't be above 0.5 even if all of them are `mapping`: the report then says *too few errors*, or *no errors*, with the counts, and neither is evidence against H4. (9) Both analyses refuse a model until its last run is in, and H4 also while a wrong run has no label | §7 names the tests but not these choices, and they must not be made with results in view. (2) and (6): three runs of a question aren't three independent observations. (3): the user pays for a failed run too; but a failure can be cheap, hence the first version in (4). (1) is stricter than §7: the test per question finds a difference too often, because questions about one network aren't independent. In simulated studies of 42 networks without a real difference it did so in up to 19%, instead of 5%; the test per network did in 5%. The second version in (4) is there because timeouts take out the slowest runs, and `mcp` would look faster by failing. The signed-rank test weighs the size of a difference, so large savings on fewer than half of the questions can pass it. (7): one coder has then labelled all cases in the same way, and the human reads only a sample. Asked for by the Research lead on #2853 | No |
| 2026-12-24 | **H3 also has to hold with the timeouts of `mcp` counted against it (#2853, §2 and §7),** before any result. This changes the row on H3 and H4: H3 now needs four versions, not three. The fourth is the one in which a question with an excluded run of `mcp` counts as its largest loss. (1) Only runs excluded **for time** count there: a request to the model that timed out, or an MCP server that ended or didn't answer in time. An outage of the vendor stays left out, and the report has its number. (2) It counts against `mcp` whatever the other arm did on that question. (3) A question where only the other arm ran out of time stays left out, although `mcp` was faster there; the report has the number | Without it, H3 could hold for an arm that timed out on 93 of 210 questions, as the reviewer of #3757 showed. (1): an outage says nothing about the arm. (2) and (3) are both to the disadvantage of `mcp`: they can hide a true H3, and can't make a false one. Asked for by the Research lead on #2853 | No |
| 2026-12-24 | **The judge of the error taxonomy, its check, and H4's rule about the judge (#2853, §2, §6 and §7),** before any result. (1) **The judge** (`r1/judge.py`) is Gemma 4 12B (`gemma4:12b`, Google) through Ollama, at temperature 0 with seed 1, one request per wrong answer, with the frozen prompt. No model under test comes from its maker. (2) **It must pass a check before it labels anything:** 60 wrong answers whose class is known because a script put the fault in, twelve of each class but `other` (`r1/judge_cases.py`, `r1/judge-cases.json`). The replies are scripted, with none of a model under test; the prompts, tool results and program outputs come from the harness, on networks and questions that aren't in the study. In three `mapping` and two `numeric` cases of `mcp` a query fails first and is then repaired, and in one `mapping` case the right question comes before the wrong one, so that a failed call alone doesn't mean `tool`. It qualifies with at least 80% of all cases right, and at least 80% of `mapping` and of `numeric`. Cases, prompt and rule are committed before it sees them, and the check runs once, with each label written down as it comes. If it fails, the Research lead decides, and the prompt isn't changed to fit. (3) **H4 is *not shown*, whatever its interval says,** for every model if the human read fewer than 20 runs over all models, or if judge and human agree on *mapping or not* in less than 80% of them; and for a model if less than half of the runs that the human read are `mapping` by the human's own label. κ is reported, as §6 says, and decides nothing. This replaces the rule on κ in point (7) of the row on H3 and H4. (4) **What the human reads for H4:** one wrong run of `mcp` on T2 for each of 10 questions per model, or 20% of the questions if that is more, or all if there are fewer; drawn with a fixed seed from the runs that count, without the judge's label. (5) A reply of the judge that can't be read counts as not `mapping`, and as a disagreement. (6) **A script beside the judge** (`r1/trace_mapping.py`) compares the target and the evidence in `mcp`'s trace with the gold set-up, without a model. Its share of mapping errors, and how often the judge agrees, are reported as a description and decide nothing. (7) **The transcript now keeps what the last program printed,** or its error: no message held it, so nobody could have told later why a program's answer was wrong. **A result line now has the reason, the seconds and the known tokens of every failed attempt** (`failed_attempts`; in `stopped-attempts.jsonl` if the model's server was down and the run stopped): a run that times out and then succeeds on its second attempt has only the time of the second | (2): a judge's labels are worth nothing until its own errors are known. Faults made by a script are clearer than real ones, so passing is necessary and not proof; (3) checks it again on real answers. (3): with nearly all errors of one class, one disagreement gives a κ near 0 for a good judge too. In 4,000 simulated studies per case (`r1/simulate_h4.py`, eight models), with a judge that finds 90 to 95% of the mapping errors and calls 5 to 10% of the others `mapping`, the rule hides 3 to 15% of the true H4 results that pass the interval with 10 errors per model, and at most 4% with 20 or 40 (80 or 90% of the errors truly `mapping`). Where exactly half are, H4 is then shown in at most 1.7%. A judge that calls half of the other errors `mapping` would let that false H4 through in 18%, 52% and 82% of the studies with 10, 20 and 40 errors; with the rule it is 0.2%, 1.4% and 4.0%. Asked for by the Research lead on #2853 | No |
| 2026-12-24 | **In H3, a timeout of `mcp` counts against it also when its second attempt worked (#2853, §2 and §7),** before any result. The harness repeats a failed run once (§7). (1) In the version *timeouts of `mcp` against it*, a question also counts as `mcp`'s largest loss if any counted run of `mcp` had an attempt that failed for time. An outage doesn't count. (2) The main result and the other versions keep the attempt that worked. (3) So do the other arms in every version, also after a timeout. (4) The report has, for each arm, the runs that needed a second attempt, how many of them for time, and the seconds lost. H1 and H2 don't change: an answer from the allowed second attempt is an answer | (1): the user waited for both attempts, and the result line has only the time and the tokens of the second. (3) favours the other arms: it can hide a true H3, and can't make a false one. Asked for by the Research lead on #2853 | No |
| 2026-12-24 | **The analysis of H6, and the choices it needs (#2853, §2 and §7),** proposed before any result (`r1/analysis_h6.py`), for each model on its four T4 conversations. (1) One value per conversation and turn: the mean of its three runs for a closed model, the run at temperature 0 for an open one. The five identities give residuals at turns 4, 5, 8, 11 and 12. (2) **Each arm has its own analysis,** instead of one model for both. (3) **With the engine:** at each of the five turns, the one-sided 95% upper bound of the mean residual comes from a t distribution over the four conversations (3 degrees of freedom), and each has to be below 0.01. The largest residual of any single run that counts is reported beside it. (4) **Without the engine,** growth with the turn has to pass two one-sided tests at α = 0.05: the registered one, with one intercept per conversation, and a t test over the slopes of the four conversations. (5) **An answer that can't be read** leaves its identities without a residual. For `mcp` such a residual counts as 1, the largest possible. For `no-tools`, both tests must pass with these residuals left out and also with 1. (6) A conversation without a run that counts leaves that arm's part *not shown*. (7) The report has the mean residual of each identity, the unreadable answers and the excluded runs. (8) **The wording is fixed:** if both tests of (4) pass, the report says *without the engine, the identities checked later were further off*, with the limit named in the next column. It doesn't say that answers drift, or that the turn is the cause. (9) Two descriptions stand beside the tests and decide nothing: the residuals of `total-probability S1` (turn 4) and `total-probability S2` (turn 8) for each conversation, which are of the same kind and share the first question; and the slope without turn 12 | (2): the registered model has one spread for both arms, so the large residuals of `no-tools` would decide the bound of `mcp`, whose residuals are near 0. (3): residuals near 0 aren't normal, and four conversations can't rule out a rare error. In 3,000 simulated studies per case (`r1/simulate_h6.py`), an engine arm that is wrong by 0.2 in 10% of its residuals, 0.02 on average, still passed in 12%, and one whose answers are rounded to two decimals failed in 3%. So the bound speaks about these four conversations, not about conversations in general. (4) is stricter than §7: if the slopes of the conversations differ (standard deviation 0.01 per turn) and there is no growth on average, the registered test alone found one in 21% of the studies, and both together in 6%. With a true growth of 0.01 per turn, both pass in 56 to 71%. (5): §7 scores an unreadable answer as wrong, but a model that breaks down late in a conversation would then seem to grow. **A limit of the design:** each identity belongs to one turn, so growth with the turn can't be told apart from harder identities later on, hence (8) and (9). In the simulation of the reviewer of #3796, both tests passed in 1.6% of the studies without growth when all kinds of identity were equally hard, but in 26% when turn 12 was three times as far off and turn 5 a fifth as far. Turn 12 repeats the first question, and a model that copies its first answer hides growth there. Confirmed by the Research lead on #3796 | No |
| 2026-12-24 | **The analysis of H7, and the choices it needs (#2853, §2 and §7)** (`r1/analysis_h7.py`), for each client with each model. (1) **One yes or no per prompt and server,** from exactly three runs (section 5 says at least three; more runs of a few prompts could change the result, so the analysis refuses them): yes if UnBBayes was called in more than half of the prompt's runs. After an excluded run there can be a tie, which counts against H7. (2) **McNemar's test is the exact one,** one-sided at α = 0.05, on the 20 should-use prompts. With fewer than five prompts that change it can't be passed: the report then says *too few changes*, which isn't evidence against H7. The report gives the number of prompts with a call with 1.0; if that leaves fewer than five to gain, the verdict is *no room to show it*, which isn't evidence against H7 either. (3) **The false-call rate** is the share of all runs with 1.1 on the 10 should-not-use prompts. Its Wilson interval takes one yes or no per prompt. (4) H7 holds for a client if the test is passed and the false-call rate is at most 10%. (5) Beside it, and deciding nothing: the call rates over all runs, and the test on each repeat alone. (6) Claude Desktop has one run per prompt, by hand, and is reported apart. (7) **Only runs of the frozen harness count.** #1496's runs of 12 and 15 December, with both servers, are pilot data | (1): three runs of a prompt aren't independent, and McNemar's test needs pairs. (2): in 5,000 simulated studies per case (`r1/simulate_h7.py`) the test is passed in at most 1.3% without a difference. It finds a rise from 50 to 80% in 81% of the studies, but one from 80 to 95% in only 18%, because few prompts are left to change. **Seen before the freeze:** in #1496's runs in Claude Code with 1.0, Haiku 5.5 called UnBBayes on 19 of the 20 should-use prompts and Sonnet 5.5 on all 20, so *no room to show it* is expected for both there. The author of the choices hadn't opened these results; the Research lead had read them when confirming the choices on #3802, and changed none. The design stays as registered, and the report names the earlier result of the same model in the same client. The descriptions of 1.1 were also developed with trial runs on some of these 30 prompts, so H7 can say that they work on this set, not that they would on new prompts | #1496's runs, as pilot data; none of R1 |

## 11. Open for Rommel

These don't change the design. Each answer goes in the deviations log before the first run.

- The API budget per full run. (The second vendor is decided: OpenAI, §4.) Deferred on 2026-12-22:
  it is priced after the dry run (deviations log).
- The author list. Answered on 2026-12-22: Rommel only, for now (deviations log).

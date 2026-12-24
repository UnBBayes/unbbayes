# The UnBBayes MCP server: why it is useful, and how it grows

**Status:** Approved by Rommel (2026-12-06) · **Issue:** #730 · **Updated:** 2026-12-07 (§5 results, #742)

Builds on what exists: the stdio server in `mcp/` (#139, #186, #487), the
[action layer](../developer/action-layer.md) behind it, the Claude Desktop extension (#679),
and the HTTP transport (#724). The full literature review is on its own page,
[Prior work](mcp-server-prior-work.md). The evaluation harness and its raw results are in
[`mcp/eval/`](../../mcp/eval/README.md).

## Executive summary

**Can an LLM use UnBBayes to build the right Bayesian network on the fly, and do it well
today?** Partly, and the evidence says where. Every Claude result below held over three runs, on
ten networks (#742); §5.7 ranks the claims by the strength of the evidence.

- **Structure: yes.** Given only variable names and one-line descriptions, Claude Sonnet 5.5
  drew graphs within 0–8 arcs of the truth on ten networks of 8 to 37 nodes, in every run,
  including two networks written for this evaluation. On the networks with realistic tables,
  UnBBayes's own structure learning was 9–67 arcs off even with 10,000 rows. On the perturbed
  twins, whose random tables make strong dependencies, hill climbing did much better and once
  beat Sonnet (§5.2). Haiku's graphs are weaker. The learner in today's MCP tools does better on
  Asia, Ads and Incident: 0–11 arcs off with 10,000 rows. On Child it is a little worse (11, was 9), and on Insurance and
  Alarm it is still 35 and 45 off (#1009).
- **Numbers from the model's knowledge: only where common sense pins them.** On Asia it is exact
  because it remembers it. Redraw every table at random (four "perturbed twins") and both Claude
  models are off by 0.25–0.38, whether they answer in text or build a network. Exact inference
  does not fix wrong inputs.
- **Hybrid works well today, and with 1,000 rows so does data alone.** The model's structure plus data for the numbers comes within 0.01
  of the true-structure ceiling from 1,000 rows on 8 of 10 networks, and within 0.016 on all.
  Run again through the MCP tools, Sonnet's came as close on all ten in our one sample of rows, and on seven to nine in
  five others: no gain on the pilot. With 1,000 rows data alone is now about as good, because the tools' hill climbing
  does better than the pilot's on most networks, though not on Child (§5.2, #1009).
  With data spread over "business tables" and a read-only SQL tool, Sonnet's networks beat its
  knowledge alone on all 7 networks tested (Haiku on 6). The earlier exception, Ads, was
  run-to-run variance; the arcs the agent loses there follow the layout of the tables (§5.2).
- **When is calling the tool better than computing directly?** Not for one textbook question to
  a frontier model: Sonnet got all 180 given-network questions right on its own, up to 50 nodes,
  and Haiku 178. The tool wins clearly with **local models**: gpt-oss:20b and qwen3:8b got 25–45%
  right alone and 95–100% with UnBBayes. For Claude it is 2–4 times cheaper and faster per
  question. Over a long what-if conversation it keeps the answers coherent where a mid-size model
  drifts (Haiku: 2 of 6 conversations coherent alone, 6 of 6 with the tool; Sonnet was coherent
  either way, §5.3). And it wins when the network must come from data, or be saved, audited and
  traced to its sources (§5.5).

So the server's value is **building networks from knowledge plus messy data, with every number
traceable**, more than doing arithmetic the model could do. The next work follows from that
(§9): build a whole network in one call (#734), provenance and counts (#735), hybrid fitting and
learning constraints (#736, #737), and sensitivity (#738).

**Four worked scenarios** (§2): ads diagnosis on synthetic data, medical base rates with
published sources, market scenarios for education only, and coherent networks over prediction
markets, which is UnBBayes's own history (SciCast ran on it). **First demo: medical** (small,
scorable against published answers, a first run exists). **Headline study: prediction markets**
(#740).

**Local first** (§6.0, D3). The server runs on the user's machine over stdio and sends nothing
anywhere; the cloud model sees only what the conversation and tool results contain, and with a
local model (Ollama) nothing leaves the machine. **ChatGPT does not start local servers**
("Not directly. ChatGPT connects to remote MCP servers", OpenAI help). The recommended route is
OpenAI's **Secure MCP Tunnel**: its client runs on the user's machine and starts our stdio server,
with no public address (where the workspace offers it). Otherwise `--http` behind a tunnel, or a
hosted server later (#715).

**Caveats:** small samples (8–20 questions per cell; three runs per Claude cell, one per local
model), synthetic data, messy tables of our own design, and data-only baselines limited to
UnBBayes's learners (#742).

## 1. Problem

People ask chat assistants questions that need probabilities every day. "My test came back
positive; how worried should I be?" "Which of these three faults most likely broke the line?"
"Given these indicators, how likely is the attack?" A language model answers in fluent prose,
but nothing guarantees that its numbers obey probability theory. Base rates get neglected,
explaining away gets missed, and two answers in the same conversation can contradict each other.
UnBBayes has done exact inference on Bayesian networks for twenty years, but only through its
editor and a Java API, which chat users never see.

The MCP server already lets an LLM open, build and query networks through UnBBayes (39 tools).
Rommel's question is whether that is worth building on:

> "Can it use UnBBayes to learn whatever BN would be helpful on the fly, for whatever the person
> is talking about? Relying on existing BNs to load would not really be realistic. So the
> question is, can we do that well?"

And, behind it: **in which situations is calling the tool better than letting the LLM compute
the answer itself**, which a strong model can often do?

## 2. Who would use it, and for what

Probabilities matter wherever a decision rests on uncertain evidence. The sizes and frequencies
below are typical of published Bayesian-network models in each area (for example the models in
the bnlearn repository and the UnBBayes examples). They are illustrative, not measured.

| Area | Who | Typical question | Model size | How often | Cost of a wrong number |
|---|---|---|---|---|---|
| Medical diagnosis and triage | clinician, student, patient | P(disease \| symptoms, test results) | 5–40 nodes (Asia, Alarm, Pathfinder 109) | every case | missed or over-treated disease; base-rate neglect is the classic error |
| Troubleshooting | support technician, field engineer | most likely fault given the symptoms; which test next | 10–100 | every ticket | wasted visits, wrong part replaced |
| Risk and reliability | safety engineer, auditor | P(system failure \| component states); what dominates the risk | 20–200 | design reviews, incidents | safety case wrong by orders of magnitude |
| Fraud and abuse | analyst | P(fraud \| signals), with signals that explain each other | 10–50 | every flagged case | false accusations or missed fraud |
| Legal and forensic evidence | expert witness, lawyer, juror training | likelihood ratio of a piece of evidence; prosecutor's fallacy | 5–30 | per case | wrongful conviction; courts have overturned verdicts over misused probabilities |
| Intelligence and security analysis | analyst | P(hypothesis \| indicators), competing hypotheses | 10–60 | per assessment | wrong warning or no warning |
| Forecasting and planning | analyst, manager | P(outcome \| drivers), what-if scenarios | 10–50 | weekly | bad plans; overconfidence |
| Decisions under uncertainty | product manager, investor, engineer | which option has the best expected utility (influence diagrams) | 5–30 | per decision | the wrong choice made with confidence |
| Teaching | student, teacher | check a homework answer; see explaining away happen | 3–10 | constantly | learning the wrong intuition |

In nearly every row the person **does not have a network file**. They have a description of the
situation, some numbers they half remember, sometimes a spreadsheet. That is why Rommel's framing
is the right one: the realistic use is **build the right network on the fly, then query it**,
not "load asia.net".

### What the chat already has

A chat app often holds the data a network needs:

- **Conversation facts:** "the test is 90% sensitive", "about 1 in 100 have it", "the alarm went
  off and John called". These become structure, CPT entries and evidence.
- **Uploaded tables:** CSV and spreadsheet files of cases, incidents or transactions. These can
  supply CPTs through **parameter learning**, or the whole network through **structure learning**.
  UnBBayes has both (the Learning plug-in: K2, B, CBL; see the
  [learning API tutorial](../tutorials/learning-api.md)).
- **Documents and connectors:** guidelines, reports, Drive files, databases. The model reads them
  and proposes structure and priors ("the guideline says D-dimer is 95% sensitive").

So the server needs to take data, not just networks. An MCP server cannot read the chat's
uploads directly: the client must pass the data in a tool call (inline rows), or put the file
inside a folder the server may read. Both are designed in §6.3.

### Four worked scenarios

Rommel named four places where he would use this himself. Each one below has a realistic
question, where the data comes from, the network the agent would build, and how we would know
whether it worked. Sources and caveats for every number are in
[Scenario research](mcp-server-scenarios-research.md).

#### A. Ads: "why did CTR drop last week?"

- **Question.** An analyst sees click-through rate fall 18% week over week. Is it a tracking
  bug, a demand drop, an auction change, creative fatigue or competitors bidding up?
- **Data.** Only public or synthetic data; never confidential employer data. Public click logs
  (Criteo 1TB, Criteo Attribution, Avazu) give realistic base rates but carry no labels for *why*
  a metric moved, and their features are hashed. So the scenario uses a **synthetic network whose
  graph is the ground truth**: the 11-node ads network in `mcp/eval/run_eval.py` (AuctionChange,
  DemandDrop, TrackingBug, CreativeFatigue, CompetitorBids → CPC, Impressions, TrueCTR,
  ReportedCTR, ReportedConversions, Revenue). AuctionGym (Amazon, Apache-2.0) could later supply a
  realistic auction sub-model.
- **Network the agent builds.** Causes as roots, metrics as children, and the measurement layer
  kept apart from the true metric (TrueCTR → ReportedCTR ← TrackingBug). That split is what lets
  the network explain away: a drop in reported CTR *and* reported conversions with flat
  impressions points at tracking, not demand.
- **Evaluation.** Sample the true network; spread the data over business tables (the messy arm,
  §4); ask for the posterior of each cause given the observed metrics; score posterior error
  against the true network, SHD, tokens and time. Because the network is new, the model cannot
  have memorized it (§5 shows why that matters).

#### B. Medical: "my test came back positive; how worried should I be?"

- **Question.** A person describes a screening result and their age, and asks for the chance
  they have the disease, and what a second test would change.
- **Data.** Published base rates and test accuracy, each with a source the answer shows:
  Eddy (1982) mammography (1%, 80%, 9.6%; physicians answered about 75%, the right answer is
  7.7%); Gigerenzer et al. (2007) (1%, 90%, 9%; 21% of gynecologists right before training, 87%
  after); BCSC digital mammography (sensitivity 86.9%, specificity 88.9%) with NCI/SEER
  age-specific risk; Cochrane rapid antigen tests (2025: sensitivity 55.0%, specificity 99.5%;
  at 0.5% prevalence, 60% of positives are false).
- **Network.** Disease → Test1, Disease → Test2 (conditionally independent given the disease, an
  assumption the answer states), with Age or risk group as a parent of Disease when the user
  gives it. Every CPT entry carries its source (the provenance tool in §6.3).
- **Safety.** Informational, not a diagnosis. The answer shows its sources and assumptions and
  advises seeing a clinician. Run locally, the network and the user's details stay on the
  machine; the cloud model sees only the conversation the user already typed (§6.0), and with
  Ollama nothing leaves the machine at all.
- **Evaluation.** The published answers are the key: 7.7% (Eddy), "about 1 in 10" (Gigerenzer),
  60% false positives (Cochrane). Score the exact posterior, the answer after a second positive,
  consistency across what-ifs (prevalence 0.5% vs 2%), and whether sources are shown.
  `mcp/eval/results/demo-medical.md` is a first run.

#### C. Markets: "if the Fed cuts and oil spikes, what does that imply for X?"

- **Question.** Research and education only: how do stated assumptions about macro events
  (rate decision, oil shock, recession) combine into the probability of an asset move?
- **Data.** Public macro series and the user's own stated assumptions. Bayesian nets for
  coherent stress scenarios are established (Rebonato and Denev 2013/2014; Denev's book on
  graphical models in finance); empirical studies find the macro–stock links weak and changing
  over time (Liu, Feng and Guo 2021), which the answer must say.
- **Network.** Events as roots (FedCut, OilShock, Recession), intermediate drivers
  (Inflation, Rates), and asset-move nodes. CPTs come from the user's assumptions, flagged as
  elicited, or from public data with counts.
- **Limits.** Not investment advice. The tools never place trades, never connect to a broker and
  never recommend positions or sizing; the answer explains what the network implies given the
  stated assumptions and shows those assumptions. (Judgement, not legal advice: US law treats
  personalized advice for pay as advising; impersonal, explanatory analysis is the safe side.)
- **Evaluation.** Coherence across what-ifs (does P(move | cut, shock) stay consistent with the
  marginals the model gave?), and sensitivity: which assumption moves the answer most.

#### D. Prediction markets: a coherent network over many markets (the headline)

- **Question.** Polymarket, Kalshi, Manifold and Metaculus price thousands of related events.
  Are those prices coherent with each other? What do they imply about questions nobody trades
  ("P(policy passes | candidate wins)")? Where do venues or related markets disagree?
- **Heritage.** This is UnBBayes's own history. Hanson's logarithmic market scoring rule (2003,
  2007) is the one rule that preserves conditional probabilities, which is what makes a
  combinatorial market a Bayesian network. Chen, Goel and Pennock (2008) and Pennock and Xia
  (2011) priced such markets with Bayesian networks. DAGGRE and SciCast (George Mason, IARPA)
  ran the first general combinatorial prediction market, and its engine was written in UnBBayes:
  Sun, Hanson, Laskey and Twardy (UAI 2012) say so, and Laskey et al. (JAIR 2018) describe the
  algorithms. The code is still in the tree (`modules/MarkovEngine`, package
  `edu.gmu.ace.scicast`).
- **Why now.** Related markets really are incoherent: Saguillo et al. (2025) estimate about
  USD 40 million extracted by arbitrage on Polymarket in one year. An LLM can propose which
  markets depend on each other, but needs checking: of 1,576 pairs an LLM flagged, 13 met a
  strict arbitrage test. That is the split this design proposes: the LLM proposes structure,
  the network enforces coherence.
- **Data.** Read-only public endpoints only. All four answered an unauthenticated GET on
  2026-12-05, but terms are the binding constraint: Kalshi's developer agreement forbids storing
  data except for one's own trading, Polymarket's terms restrict data-gathering tools, and
  Manifold allows academic, non-commercial use within 500 requests per minute. So Manifold is the
  first source for a published dataset; Metaculus terms need a human read.
- **Network.** Clusters of 3–8 related binary questions; marginals from mid prices, logical
  constraints as deterministic CPTs, conditionals from conditional markets where they exist and
  otherwise elicited (flagged); CPTs fitted so the network's marginals are as close as possible
  to the prices.
- **Evaluation.** Pre-registered arms: market price; coherent network; LLM alone; LLM given the
  prices; the average of price and LLM (Schoenegger et al. 2024 found averaging beats showing the
  model the crowd). Brier score with the Murphy decomposition and log score, bootstrapped by
  cluster, on questions that resolve after the model's training cut-off (ForecastBench's design;
  there the best LLM scored 0.114 against superforecasters' 0.092). Pitfalls: thin markets and
  wide spreads, fees that make small incoherence rational, resolution wording, leakage, and
  picking clusters because they look incoherent.

#### First demo, and the headline

**Decision (to revisit with Rommel):** the first end-to-end demo is **medical (B)**, and
**prediction markets (D)** is the headline study.

- Medical is the smallest clear case: two or three nodes, published inputs with published
  answers to score against, no external API, and a safety story that shows off local first. A
  first run already exists.
- Prediction markets is the most distinctive: it links back to SciCast, needs a network across
  many questions (where the tool's coherence matters most), and has an objective score (Brier)
  on real outcomes. It also needs the most work: data collection under API terms, and weeks for
  questions to resolve. It gets its own issue (§9).
- Ads is the best showcase for messy data and is already in the experiments, on synthetic data.
  Markets needs the most care in wording and adds least that D does not; it comes last.

## 3. What the literature says

The full review, with about 48 sources (most opened and checked; the uncertain ones are marked),
is in [Prior work](mcp-server-prior-work.md). The headline findings:

1. **LLMs computing BN posteriors directly are unreliable, and they get worse as networks grow.**
   On BLInD (networks of 2–10 binary variables described in text), GPT-4 answering directly
   averages 14%, and 24% with chain-of-thought (v3 of the paper; v2 reported 18% and 32%). When
   GPT-4 writes Python in the PAL style, accuracy falls from 100% at 2 variables to 7% at 10
   ([Nafar et al., AAAI 2025](https://arxiv.org/abs/2402.09614)).
2. **Handing the computation to an exact engine fixes most of it.** In the same study, GPT-4
   translating the problem into ProbLog, an exact solver, averages about 98% and stays at 96–100%
   at every size. The remaining errors move into *translation*. On QUITE, prompted GPT-4 Turbo
   wrote invalid ProbLog 76% of the time, while a fine-tuned 7B translator reached 54.5% exact
   answers, and 87% with a perfect translation
   ([Schrader et al., EMNLP 2024](https://aclanthology.org/2024.emnlp-main.153/); arXiv v1 tables).
3. **The failures cluster where a network engine is strongest:** evidential and explaining-away
   queries, base rates, and multi-step updating (QUITE; Dettki et al.; see the review, §1).
4. **LLMs can propose good structure for small, well-known domains, and worse structure as size
   grows.** PromptBN with o3, given no data, scores SHD (structural Hamming distance: arcs to add,
   remove or reverse) 0 on Asia, 21.6 on Child, 35.6 on Insurance, 41.8 on Alarm and 76.8 on
   Hailfinder. On Insurance and Alarm that beats PC and hill climbing given 100 samples
   ([Zhang et al.](https://arxiv.org/abs/2511.00574)).
5. **LLMs and data are complementary.** The LLM is better at *direction* (96% vs 77% orientation
   accuracy) and the data at *which* edges exist (80% vs 60% recall). A 50/50 fusion beats either
   one alone on 22 of 26 networks
   ([Kitson & Constantinou, PGM 2026](https://arxiv.org/abs/2608.27472)).
6. **Famous networks overstate LLM skill.** Replacing variable names with random aliases drops
   one LLM-assisted method's F1 from .93 to .67 on Asia and from .72 to .36 on Hepar2
   ([Lyu et al.](https://arxiv.org/abs/2509.23570)). Any evaluation must control for
   memorization.
7. **LLM-elicited probabilities work best as priors that data refines.** On their own they tend
   to be overconfident (review, §4).
8. **No paper we found compares tokens, latency and cost for "LLM computes" against "LLM calls
   an exact engine" on the same tasks, and we found no other MCP server for an exact discrete BN
   engine.** That is the gap our experiment starts to fill.

## 4. Can an LLM build the right network on the fly?

There are three ways to get a network for "whatever the person is talking about".

| Way | Structure from | Numbers from | Server tools it needs | Strength | Limit |
|---|---|---|---|---|---|
| **(a) Knowledge** | the LLM | the LLM (ideally with ranges) | `create_network` (whole spec in one call), `check_network`, `sensitivity` | works with no data, instantly; the model is explicit and editable | **exact inference does not fix wrong inputs**: the answer is only as good as the model's numbers |
| **(b) Data** | structure learning (K2, B, CBL) | parameter learning | `load_data`, `learn_network` | numbers grounded in the user's data | needs enough rows; structure learning from small data is poor; directions are often wrong |
| **(c) Hybrid** | the LLM proposes (or orders variables, or forbids arcs) | data refines the LLM's priors | `fit_cpts` (LLM CPTs as a Dirichlet prior), `learn_network` with an order or arc constraints | the literature's best results; graceful from 0 rows to many | more steps; the prior weight is a choice |

### The realistic professional case: messy data plus common knowledge

Rommel's view of the professional setting: teams *have* data, but rarely in the shape learning
needs ("otherwise they would probably have already built some ML model"). They have internal
tables, dashboards, spreadsheets of counts and rates, joined differently and with gaps. And for
the rest there is research and common knowledge. So the main scenario is:

1. The LLM reads the person's question and proposes the variables and a structure.
2. Through the chat app's own connectors (SQL, spreadsheets, a data warehouse), it **queries the
   aggregates it needs**: counts by group, rates, a few cross-tabulations. It doesn't export a
   training set.
3. It fills the CPTs from those counts where the data supports them, from published sources
   where research does (with the source and an uncertainty range), and from its own judgement
   for the rest, flagged as such.
4. UnBBayes keeps the network coherent, answers the queries exactly, and shows **where every
   number came from**, so the person can see which numbers rest on data, which on literature,
   and which on a guess, and which of those the answer is sensitive to.

What the server needs for that, beyond today's tools (designed in §6.3):

- `set_cpt` with **provenance**: every row (or the whole table) carries `source`
  (`data`, `literature`, `llm`, `user`), an optional reference (a query, a citation, a URL) and an
  optional range (low, high). `get_cpt`, `describe_network` and `check_network` report it.
- `set_cpt_from_counts`: a table from a counts table (parent states, child state, count), with an
  optional prior from the current table, so aggregates from a SQL `GROUP BY` go straight in.
- `fit_cpts` from **partial tables**: rows with missing values, and families observed in
  different tables (EM, or per-family counts when the family is fully observed together).
- `sensitivity` that uses the ranges: which uncertain numbers move the answer most.

The evaluation (§5) has an arm for this. It spreads the true network's data over three "business
tables" (partial case records with gaps, counts by pairs of variables, overall rates). The agent
must explore them through a read-only SQL tool and assemble the network.

Honest limit for (a): when the numbers come from the model's own knowledge, UnBBayes adds no
knowledge. What it adds is:

- **Coherence:** every answer comes from one joint distribution, so answers in the same
  conversation never contradict each other, and explaining away and base rates come out right
  automatically.
- **Transparency:** the assumptions are visible as arcs and tables, which the user can read,
  question and edit.
- **Reuse:** the network is saved and can be opened in the editor, shared, or queried tomorrow.
- **Sensitivity:** UnBBayes can show which numbers matter for the answer, so the user checks those
  few instead of all of them.
- **A path to data:** the same network can be refitted when data arrives (way c).

Whether those benefits are real is an empirical question. §5 measures them instead of assuming
them.

## 5. Experiments

The harness is in [`mcp/eval/`](../../mcp/eval/README.md): `EvalKit.java` (sampling, exact
queries, learning, SHD, through UnBBayes itself), `run_eval.py` (the model arms, standard library
only) and `report.py`. Every number below is in `mcp/eval/results/*.jsonl` and
[`summary.md`](../../mcp/eval/results/summary.md), and rerunning the commands in the README
reproduces the tasks exactly (networks, queries and data are seeded; model answers vary from run
to run).

**Models and runs.** Claude Sonnet 5.5 and Claude Haiku through Claude Code (`claude -p`, no
built-in tools, no settings, only the MCP servers named per arm), and two local models through
Ollama (gpt-oss:20b, qwen3:8b; temperature 0, fixed seed, 32k context, at most 12,000 output
tokens per reply). `claude -p` has no temperature setting, so **every Claude cell ran three
times**; tables give the mean and, where it matters, the range over the three runs. The local
models ran once, since temperature 0 gives the same answer again.

### 5.1 Experiment 1: computing on a given network

The model gets the full network (structure and every CPT, as text) and one question with
evidence. Three arms: **direct** (answer in text), **code** (write Python, which the harness
runs, one repair round), **tool** (the UnBBayes MCP server with the network already open).
Correct means every state within 0.01 of UnBBayes's exact posterior. Networks: the disease
example (2 nodes), Asia (8), random networks of 10, 20, 35 and 50 nodes, Alarm (37); 20
questions per run.

| Model | Arm | Correct | Mean error | Seconds | Tool calls | Cost (USD) |
|---|---|---|---|---|---|---|
| Sonnet 5.5 | direct | 60/60 | 0.000 | 18.8 | 0 | 0.050 |
| Sonnet 5.5 | code | 60/60 | 0.000 | 16.4 | 0 | 0.047 |
| Sonnet 5.5 | tool | 60/60 | 0.000 | 9.2 | 2.0 | 0.023 |
| Haiku | direct | 58/60 | 0.019 | 36.8 | 0 | 0.0055 |
| Haiku | code | 60/60 | 0.000 | 52.3 | 0 | 0.0081 |
| Haiku | tool | 60/60 | 0.000 | 8.1 | 2.0 | 0.0013 |
| gpt-oss:20b (local) | direct | 9/20 | 0.426 | 133 | 0 | local |
| gpt-oss:20b (local) | code | 9/20 | 0.411 | 224 | 0 | local |
| gpt-oss:20b (local) | tool | **19/20** | 0.022 | 14 | 2.2 | local |
| qwen3:8b (local) | direct | 8/20 | 0.534 | 156 | 0 | local |
| qwen3:8b (local) | code | 5/20 | 0.750 | 327 | 0 | local |
| qwen3:8b (local) | tool | **20/20** | 0.000 | 27 | 4.6 | local |

Claude: three runs of 20 questions; local models: one run. Seconds are per question, with four
Claude runs going at a time.

What this says:

- **A frontier model computes small and medium networks correctly on its own**, in text or in
  code, up to 50 nodes. Sonnet got all 180 answers right across the three arms and three runs.
  Haiku missed 2 of 60 in text: one answer was off by 0.11 (an Asia query), and one was right but
  written in LaTeX, so it did not parse. On accuracy alone the tool adds little for these
  models. This matches the literature only partly: BLInD and QUITE found large drops with network
  size, but on older models.
- **The tool is cheaper and faster, and the gap is stable across runs**: with Sonnet about 2
  times cheaper and 2 times faster per question, with Haiku 4 times cheaper and 4.5 times faster,
  because the model writes a query instead of a page of arithmetic (about 300 output tokens
  against 2,000–14,000). Its input is larger (33–36k tokens, mostly the tool definitions, which
  are cached). The first run alone suggested 3 times faster for Sonnet; with three runs it is 2.
- **Small local models are where accuracy differs, by a wide margin.** On their own, gpt-oss:20b
  and qwen3:8b got 25–45% of the questions right; with the tool, 95–100%, and 5–20 times faster.
  Writing code did not help them (worse for qwen3). gpt-oss:20b's one tool failure was not a wrong
  computation: it made no tool call and invented the answer. Tool use, not arithmetic, is the
  weak link left, so tool descriptions and the server's instructions matter. This is the
  strongest result for local first (§6.0): a laptop model plus UnBBayes answers like a frontier
  model.

### 5.2 Experiment 2: building the network on the fly

The model gets only the variable names, states and a one-line description of each, as a user
would describe a situation, and must produce a network. Eight fixed queries are then computed
on its network and on the true one; the score is the mean of the largest absolute error per
query. SHD is the structural Hamming distance to the true graph.

Arms:

- **direct:** no network; the model answers the eight queries in text.
- **knowledge:** the model writes the structure and CPTs; UnBBayes computes (way a).
- **data:** UnBBayes learns from 100, 1,000 or 10,000 sampled rows (K2 with random orders, and
  hill climbing with BDeu); **true-structure-fit** learns only the CPTs on the true graph, as a
  ceiling for parameter learning. Since #1092 every arm that uses data runs through the MCP
  server's learning tools (`learn_network` for the arcs, scored with BIC; `fit_cpts` for the
  tables) on the bnlearn files' own state names; the results in this section predate that
  change and used EvalKit's K2 (MDL), hill climbing (BDeu) and fitting.
- **hybrid-fit:** the model's network is the Dirichlet prior (weight 10), refitted on the data;
  **hybrid-k2-order:** K2 learns the structure using the model's arc order (way c).
- **messy-data:** the model gets no rows, only a read-only SQL tool on three "business tables"
  built from 5,000 sampled cases (case records with 60% of the variables and 10% blanks, counts
  for pairs of variables, overall rates). It queries what it needs and builds the network.

Networks:

- **Asia** (8 nodes) and **Alarm** (37), as famous as networks get, so likely memorized;
- **Child** (20 nodes, 25 arcs) and **Insurance** (27 nodes, 52 arcs) from the bnlearn
  repository: less famous, but public;
- **Ads** (11 nodes, §2 scenario A) and **Incident** (13 nodes: an online store's on-call engineer
  is paged), two synthetic networks written for this evaluation that no model has seen;
- **perturbed twins** of Asia, Child, Insurance and Incident: the same graph, names and
  descriptions, with every table redrawn at random, so no model can know the numbers.

Mean error for Sonnet, mean of three runs (lower is better; Haiku and every column per run are in
`summary.md`):

| Network | Direct | Knowledge | Messy (SQL) | Hybrid, 100 rows | Data only, 100 | Hybrid, 1,000 | Data only, 1,000 | True structure, 1,000 | Knowledge SHD (true arcs) |
|---|---|---|---|---|---|---|---|---|---|
| Asia | 0.000 | 0.000 | – | 0.036 | 0.140 | 0.013 | 0.041 | 0.014 | 0 (8) |
| Asia, perturbed | 0.262 | 0.262 | 0.019 | 0.092 | 0.057 | 0.011 | 0.010 | 0.008 | 0 |
| Child | 0.118 | 0.056 | – | 0.050 | 0.148 | 0.018 | 0.021 | 0.018 | 0 (25) |
| Child, perturbed | 0.249 | 0.248 | 0.024 | 0.081 | 0.069 | 0.026 | 0.025 | 0.023 | 0 |
| Insurance | 0.155 | 0.132 | – | 0.088 | 0.136 | 0.038 | 0.081 | 0.028 | 4.7 (52) |
| Insurance, perturbed | 0.326 | 0.332 | 0.030 | 0.128 | 0.053 | 0.036 | 0.017 | 0.020 | 4.0 |
| Alarm | 0.101 | 0.057 | 0.016 | 0.047 | 0.061 | 0.020 | 0.039 | 0.024 | 1.7 (46) |
| Ads | 0.056 | 0.054 | 0.046 | 0.040 | 0.088 | 0.018 | 0.016 | 0.008 | 5.7 (13) |
| Incident | 0.086 | 0.090 | 0.035 | 0.054 | 0.060 | 0.020 | 0.021 | 0.023 | 3.0 (17) |
| Incident, perturbed | 0.392 | 0.381 | 0.099 | 0.086 | 0.057 | 0.025 | 0.013 | 0.013 | 3.0 |

"Data only" is the better of K2 (random column order, mean of three orders) and hill climbing,
picked after the fact, which flatters it. Messy data was not run on the famous originals whose
perturbed twin is the test (their numbers could come from memory). For structure, UnBBayes's
learners with 10,000 rows scored SHD 9–26 on Child, 36–58 on Insurance, 47–67 on Alarm, 10–15 on
Ads and 20–28 on Incident.

What this says, for the pilot's own learners. The run through the MCP tools, [below](#the-hybrids-again-through-the-mcp-tools-2026-12-24-1009),
changes points 1, 3 and 6: data alone does better there.

1. **The model is good at structure, and this holds across runs.** Sonnet's graphs were within
   0–8 arcs of the truth on every network in every run, with little spread (0 on Child's 25 arcs
   every time, 4–5 of Insurance's 52, 1–2 of Alarm's 46, 3 on Incident; Ads was the widest, 3, 6
   and 8). On the networks with realistic tables, UnBBayes's own structure learning with 10,000
   rows scored 9–67 (Child, Insurance, Alarm, Ads, Incident) and 6–13 on Asia. The perturbed twins
   tell a different story: hill climbing scored 1 on Asia- and Incident-perturbed, 4 on
   Child-perturbed and 25 on Insurance-perturbed, and beat Sonnet on Incident-perturbed (1
   against 3). Random tables make strong dependencies, which data reveals easily; realistic tables
   have weaker ones, where the learners fail and the model's knowledge pays. Child,
   Insurance and Alarm are public, so their graphs may be partly recalled, but Incident and Ads are
   new and still came out within 3–8 arcs. Haiku is clearly weaker and less stable (SHD 0–13 on Child,
   12–20 on Insurance, 1–3 on Incident).
2. **Numbers from the model are only as good as common sense.** On all four perturbed twins the
   knowledge error is 0.25–0.38 for both Claude models, the same as answering in text. The gap
   also appears on Incident, which no model has seen (0.09 on the original, 0.38 on its twin),
   so the twins measure "numbers that defy common sense" as much as memorization. Memorization
   proper is clear only on Asia (exactly right). Exact inference does not fix wrong inputs.
3. **Hybrid is the robust choice, provided the graph is good.** With Sonnet's graph, 1,000 rows
   reach within 0.01 of the true-structure ceiling on 8 of 10 networks, computed from the unrounded
   means (the others: Incident-perturbed, 0.011 above it, and Insurance-perturbed, 0.016). Hybrid clearly
   beats data alone where structure learning struggles (Asia, Insurance, Alarm: 0.013–0.038
   against 0.039–0.081) and ties it elsewhere. At 100 rows the fixed prior weight helps on all six
   networks whose numbers follow common sense and hurts on all four twins (0.08–0.13 against
   0.05–0.07 for data alone): the prior weight should come from the model's stated confidence, not
   a constant. And the graph must be right: with Haiku's Insurance graph (SHD 15), hybrid stalls
   at 0.050 even with 10,000 rows, against a ceiling of 0.010.
4. **Messy data beats knowledge, on average.** Sonnet's network from the SQL tables beat its
   knowledge-only network on all 7 networks where the arm ran, by a wide margin on the twins
   (0.02–0.10 against 0.25–0.38). Haiku's did on 6 of 7 (not on Ads).
5. **The Ads anomaly was mostly run-to-run variance, and the arcs it lost are explained.** The
   first run (messy 0.080 against knowledge 0.032) did not repeat: over three runs Sonnet's
   messy network averaged 0.046 (0.021–0.080) and its knowledge network 0.054 (0.032–0.069). For
   Sonnet, Ads has the largest run-to-run spread of any network. The arcs the agent drops are systematic,
   though, and the stored queries and arcs show why: **the agent lets the table layout shape the
   graph where the data is thin.** In Ads, TrueCTR, ReportedCTR, Revenue and TrackingBug are not
   in the case records; each appears only in one pair-count table, and TrackingBug's partner
   there (Impressions) is not even its neighbour. So TrueCTR gets only the parent its pair shows
   (CreativeFatigue): `DemandDrop → TrueCTR` was lost in every Sonnet and Haiku run. For
   ReportedConversions, whose true causes TrueCTR and TrackingBug cannot be cross-tabulated with
   it, Haiku substituted observed root causes as parents, and Sonnet (in its knowledge graphs too)
   routed conversions through Revenue. Across all Claude messy runs, 82% of the missed true arcs
   (160 of 194) touch a variable that is not in the case records, against 60% of true arcs overall.
   A provenance-aware `create_network` (#734, #735) should flag "this family was never observed
   together" instead of letting the table shape decide silently.
6. **UnBBayes's structure learning is the weak part.** K2 depends on a good variable order and
   hill climbing over-fits small samples. This is why the learning audit (§6.9) puts
   constraint-aware learning first. One more defect turned up: the Learning plug-in's data
   reader splits a value that starts with a digit (`5to12` becomes `5` and `to12`), so K2 fails on
   Child's original state names; the harness renames them.

**Local models building networks.** Neither local model could write a network of 20 or more
nodes in one reply: every knowledge run on Child, Insurance and Alarm (and their twins) hit the
12,000-token output cap before the JSON closed, and qwen3:8b also returned no usable network for
Incident. On the small networks their graphs were weaker than Claude's (SHD 6–13 on Asia and its
twin, 7–10 on Ads, 12 on Incident) and their numbers further off (knowledge error 0.08–0.29).
With the SQL tables gpt-oss:20b did well on the twins (0.030–0.097 on Asia-, Insurance- and
Incident-perturbed) and badly on Ads and Incident (0.19–0.23); qwen3's messy runs were 0.21–0.27,
or failed. Their variable order stays useful: K2 in their order matched Sonnet's on Ads. So for
small models the division of labour is narrower: build the network a piece at a time through
the tools (#734) rather than in one long reply, and let UnBBayes learn the numbers.

#### The hybrids again, through the MCP tools (2026-12-24, #1009)

The runs above fitted the networks with the evaluation's own code. This run repeats the knowledge and hybrid arms with the
server's `learn_network` and `fit_cpts`: Claude Haiku 5.5 (`claude-haiku-5-5`) and Claude Sonnet 5.5 (`claude-sonnet-5-5`),
three runs each on the ten networks. All 60 replies were usable networks. The two models are never pooled. The margin for
"as good as", 0.01 in mean error, was fixed before the results.

Mean error over the ten networks (lower is better):

| Model | Its own numbers | Hybrid, 100 rows | Data only, 100 | Hybrid, 1,000 | Data only, 1,000 | True arcs, 1,000 |
|---|---:|---:|---:|---:|---:|---:|
| Haiku 5.5 | 0.176 | 0.078 | 0.072 | 0.029 | 0.022 | 0.018 |
| Sonnet 5.5 | 0.166 | 0.071 | 0.072 | 0.022 | 0.022 | 0.018 |

On how many of the ten networks the hybrid is better / as good / worse:

| Model | Rows | Than the model's own numbers | Than data alone | Than the true arcs |
|---|---:|---:|---:|---:|
| Haiku 5.5 | 100 | 8 / 1 / 1 | 3 / 4 / 3 | 3 / 4 / 3 |
| Haiku 5.5 | 1,000 | 9 / 0 / 1 | 1 / 6 / 3 | 0 / 7 / 3 |
| Haiku 5.5 | 10,000 | 9 / 1 / 0 | 1 / 6 / 3 | 0 / 5 / 5 |
| Sonnet 5.5 | 100 | 7 / 2 / 1 | 5 / 2 / 3 | 4 / 3 / 3 |
| Sonnet 5.5 | 1,000 | 9 / 0 / 1 | 2 / 6 / 2 | 0 / 10 / 0 |
| Sonnet 5.5 | 10,000 | 9 / 1 / 0 | 1 / 8 / 1 | 0 / 9 / 1 |

Every network's numbers are in [`hybrid.md`](../../mcp/eval/results/hybrid.md).

1. **The gain over the model's own numbers holds.** With 1,000 rows, both models' networks answer better on nine of ten
   networks. The exception is Asia, which both models know by heart.
2. **With Sonnet, 1,000 rows are enough to answer about as well as the true arcs do:** within 0.01 on all ten networks in this
   sample of rows. That is no improvement on the pilot's 8 of 10: in five other samples it was seven to nine (see the caveats).
   With Haiku, on seven in this sample.
3. **With 1,000 rows, data alone is about as good as the hybrid.** For Sonnet that is new: its hybrid is clearly better on Child
   and Insurance only, and worse on Incident and Insurance-perturbed. In the pilot it was clearly better on three networks:
   Asia, Insurance and Alarm. Haiku's hybrid had no gain on average in the pilot either (0.034, against 0.028 for data alone).
   The change comes from the learner, not from the models: `learn_network` scores hill climbing with BIC, the pilot used BDeu.
   On most networks BIC does better here: on Asia with 1,000 rows, the error of data alone fell from 0.041 to 0.014. On Child it
   does worse (0.039 against 0.021, and with 10,000 rows 11 arcs off against 9), so Child is a gain now only because data alone
   got worse there.
4. **With 100 rows the hybrid helps where the model's numbers follow common sense.** Sonnet's is better than data alone on
   five of the six original networks and as good on the sixth, Alarm. On three of the four twins, whose numbers were redrawn at
   random, it is worse.
5. **The pilot's claim about structure needs a new look.** With 10,000 rows, hill climbing with BIC is now 0 arcs off on Ads (Sonnet:
   5.3), 2 on Asia (0), and 11 on Incident (6.3) and Child (1.0). On Insurance and Alarm it is still 35 and 45 off (2.7 and 2.0).

*Caveats:* **there is one sample of rows for each data size.** The three runs repeat the model, not the data, so a single
network's result can be the luck of the sample. The review of #3700 fitted the same 60 replies to five other samples, with hill
climbing as data alone. With 1,000 rows the averages hold: 0.024–0.027 for Sonnet's hybrid, 0.025–0.031 for data alone. Single
networks don't: Incident was as good as data alone in all five, Child better in three and Insurance in four. With 100 rows
Insurance was better in one of the five; the other original networks were better in three to five, and the twins mostly worse.
Also, "data only" is the better of K2 and hill climbing, chosen after the fact, which favours it. The rows are drawn from
the true network, so a learner has it easier than with real data. There are eight questions per network, and three runs show the
spread, not a confidence interval. The pilot didn't record its exact model names, so its hybrids can differ from these because
of the model as well as the tools. The data-only arms use no model, so there only the tools changed.

### 5.3 Experiment 3: one long what-if conversation

Four answers in one reply hardly test coherence. Asked P(x), P(y), P(x|y) and P(y|x) in one
reply, Sonnet broke Bayes' rule by at most 2.6% (relative) on any network, Haiku by up to 15%
(Alarm), gpt-oss:20b by up to 89% (Child). The stronger test is a conversation: one situation, then
twelve what-if questions in turn ("suppose we also know ...; what is the probability that ...?").
Five identities link the answers and hold in any single joint distribution: total probability
over two findings, Bayes' rule, total probability given a finding, and the first question asked
again at the end. Two situations: Ads (reported conversions dropped; is it a tracking bug?) and
Incident (the pager fired; is it a release bug?). Two settings: **given** (the network is in the
prompt, or open in UnBBayes for the tool arm) and **knowledge** (only the variables; without the
tool the model answers from judgment, with it the model may build a network in UnBBayes first).
Claude runs in one Claude Code process per conversation, so the MCP server and its network live
across turns, as in a chat app. A run is **coherent** when all five identities hold within 0.02.

| Model | Setting | Arm | Ads: coherent runs | Ads: worst residual | Ads: error | Incident: coherent runs | Incident: worst residual | Incident: error |
|---|---|---|---|---|---|---|---|---|
| Sonnet 5.5 | given | direct | 3/3 | 0.000 | 0.000 | 3/3 | 0.000 | 0.000 |
| Sonnet 5.5 | given | tool | 3/3 | 0.000 | 0.000 | 3/3 | 0.000 | 0.000 |
| Sonnet 5.5 | knowledge | direct | 3/3 | 0.004 | 0.135 | 3/3 | 0.018 | 0.054 |
| Sonnet 5.5 | knowledge | tool | 3/3 | 0.003 | 0.145 | 3/3 | 0.000 | 0.084 |
| Haiku | given | direct | 3/3 | 0.000 | 0.000 | 3/3 | 0.001 | 0.000 |
| Haiku | given | tool | 3/3 | 0.000 | 0.000 | 3/3 | 0.000 | 0.000 |
| Haiku | knowledge | direct | 2/3 | 0.054 | 0.148 | **0/3** | 0.116 | 0.134 |
| Haiku | knowledge | tool | 3/3 | 0.000 | 0.077 | 3/3 | 0.000 | 0.092 |
| gpt-oss:20b (local) | given | direct | 0/1 (8 of 12 answered) | – | 0.050 | | | |
| gpt-oss:20b (local) | given | tool | 1/1 | 0.000 | 0.000 | | | |
| gpt-oss:20b (local) | knowledge | direct | 0/1 | 0.145 | 0.186 | | | |
| gpt-oss:20b (local) | knowledge | tool | 0/1 | 0.089 | 0.140 | | | |
| qwen3:8b (local) | given | direct | 0/1 (11 of 12 answered) | – | 0.424 | | | |
| qwen3:8b (local) | given | tool | 1/1 | 0.000 | 0.000 | | | |
| qwen3:8b (local) | knowledge | direct | 1/1 (0.5 to every question) | 0.000 | 0.223 | | | |
| qwen3:8b (local) | knowledge | tool | 0/1 | 0.070 | 0.371 | | | |

Worst residual = the largest violation of any identity in any run; error = mean absolute error of
the answers given against the true network, mean of the runs. The local models ran once, on Ads
only (a conversation without the tool took them 20–50 minutes).

What this says:

- **With the network on the page, nothing drifts.** Both Claude models stayed exact and coherent
  for twelve turns, with or without the tool. The tool's gain there is cost and speed, as in §5.1.
- **From judgment alone, coherence depends on the model.** Sonnet kept its answers almost
  consistent (worst residual 0.018). Haiku did not: on Incident none of its three conversations
  was coherent, and its total-probability identities were off by 0.02–0.03 on average, up to 0.12.
  With the tool, every conversation of every Claude model was coherent, by construction.
- **For local models, the tool decides it, as long as the network is already there.** With the
  network open in UnBBayes, gpt-oss:20b and qwen3:8b answered all twelve questions exactly and
  coherently (in 14 s and 11 min); with the network in the prompt they left questions unanswered
  and were off by 0.05 and 0.42. Asked to build the network themselves, both built a small one,
  queried it for a few turns, then stopped calling the tool and answered from memory, so their
  conversations broke the identities anyway (0.07–0.09). qwen3's one "coherent" run without the
  tool answered 0.5 to every question.
- **Coherent is not the same as right.** Building the network did not make Sonnet's answers more
  accurate (Ads 0.145 against 0.135; Incident 0.084 against 0.054); it made Haiku's better (0.077
  against 0.148; 0.092 against 0.134). The network fixes contradictions, not wrong beliefs; for
  that it needs data (§5.2).
- **Cost:** 12–18 tool calls per conversation (one build, then about one query per question), and
  about the same time as answering in text (45–84 s against 52–103 s for twelve questions).

### 5.4 The medical demo

[`demo-medical.md`](../../mcp/eval/results/demo-medical.md) runs scenario B with and without the
server: Eddy's numbers, a second positive test, and two other base rates. Both runs gave the same
numbers (7.8%, then 41%, then 4.0% and 14.5%), both showed their working, both advised a
clinician. With the server: 9 turns, USD 0.054; without: USD 0.027. Here the tool's value is that
each number is traceable to a saved network, not that the numbers differ.

### 5.5 When the tool beats computing directly (the crossover)

From these results and the literature, calling UnBBayes beats letting the model compute when at
least one of these holds:

| Condition | Why | Evidence |
|---|---|---|
| The model is small or local | arithmetic and bookkeeping fail first in small models | local models: 25–45% alone, 95–100% with the tool (§5.1); BLInD, QUITE |
| The network must be built from data | the model cannot know arbitrary numbers; learning and refitting are the tool's job | the four perturbed twins: 0.25–0.38 from knowledge, 0.011–0.036 with 1,000 rows (§5.2) |
| The data is in tables, not in the prompt | the agent queries aggregates and assembles CPTs | messy arm beat knowledge on 7 of 7 networks for Sonnet, 6 of 7 for Haiku (§5.2) |
| Many queries on the same model | the tool is 2–4 times cheaper and faster per question | Experiment 1, three runs |
| A long what-if conversation without a given network, with a mid-size model | answers from judgment drift apart | Haiku: 2 of 6 conversations coherent alone, 6 of 6 with the tool (§5.3) |
| The model must persist or be audited | a saved network, with provenance, can be opened, shared and refitted | §4, scenario B |
| The network is large | exact inference cost grows with treewidth, model accuracy falls | BLInD (on older models); Sonnet was still exact at 50 nodes, so the size where it breaks is above that |

And computing directly is fine when the network is small, given in full, asked once, and the
model is a frontier model. Said plainly: for a single textbook question, the gain is small.

### 5.6 Threats to validity

- **Small samples:** 20 compute questions and 8 build queries per network; three runs per Claude
  cell, one per local model. Three runs show the spread, not a confidence interval. Differences of
  a few hundredths are noise; the large effects (local models with the tool, structure, numbers on
  the twins, hybrid against the model's own numbers) repeat on every run and network.
- **Few models.** Two Claude models and two local models. The local models built every network once, and could not write
  networks of 20 or more nodes in one reply.
- **Synthetic data:** sampled from the true network, so it fits the network's assumptions
  exactly. Real tables have selection bias and drift.
- **The messy-data tables are our invention**, not a real company's schema, and §5.2 shows the
  agent's graph follows their layout.
- **Memorization controls are partial.** The twins keep the names and the graph, so they control
  for remembered numbers, not for remembered structure; and their random tables are less
  plausible than any real domain, so they are a worst case for knowledge, not a typical one.
  Child and Insurance are less famous than Asia and Alarm, but public. Only Ads and Incident are
  fully new.
- **Weak baselines for learning.** Data-only structure learning is UnBBayes's K2 and hill
  climbing; stronger learners (PC, GES, pgmpy, causal-learn) are not compared yet (#925).

### 5.7 What is worth calling out

Ranked by the strength of the evidence, with the caveat that goes with each.

1. **A local model plus UnBBayes answers like a frontier model.** gpt-oss:20b and qwen3:8b:
   25–45% right alone, 95–100% with the tool, and much faster (§5.1). The effect is 50 points or
   more on both models. *Caveat:* 20 questions per arm, one run each, given networks; the remaining
   failure is the model not calling the tool.
2. **An LLM draws far better graphs than UnBBayes's structure learning, on realistic tables.**
   Sonnet: SHD 0–8 on all ten networks in every run. On the five networks with realistic tables
   and no memorized answer to fall back on (Child, Insurance, Alarm, Ads, Incident), K2 and hill
   climbing with 10,000 rows were 9–67 off (§5.2). *Caveat:* on the perturbed twins, whose random
   tables make strong dependencies, hill climbing came close (1–4 arcs on three of them) and beat
   Sonnet once (Incident-perturbed, 1 against 3); public graphs may be partly recalled (on the new
   Ads and Incident, 3–8); the learning baselines are UnBBayes's own, not the best available
   (#925); Haiku's graphs are clearly worse. With the BIC score that `learn_network` uses, hill climbing
   gets much closer on the small networks, and has no arc wrong on Ads (§5.2, #1009).
3. **Hybrid (the model's graph, the data's numbers) reaches the ceiling from about 1,000 rows.**
   Within 0.01 of the true-structure fit on 8 of 10 networks, and within 0.016 on all (§5.2).
   Through the MCP tools, in one sample of rows: on all ten with Sonnet 5.5 (on seven to nine in five other
   samples), on seven with Haiku 5.5 (§5.2, #1009).
   *Caveat:* with 1,000 rows, data alone is now about as good on most networks;
   data sampled from the true network; it needs a good graph (Haiku on Insurance stalls),
   and at 100 rows a fixed prior weight hurts whenever the model's numbers are wrong.
4. **Numbers from the model's knowledge are not reliable on their own.** On every perturbed twin,
   both Claude models were off by 0.25–0.38 whether they answered in text or built a network
   (§5.2). *Caveat:* the twins' random tables are a worst case; on networks whose numbers follow
   common sense the error was 0.05–0.13.
5. **The tool is 2–4 times cheaper and faster per question for Claude, with no loss of
   accuracy** (§5.1, three runs, 60 answers per arm). *Caveat:* a frontier model is also exact
   without it on these networks, so this is a cost argument, not an accuracy one.
6. **An agent with SQL access to messy tables beats its own knowledge** (Sonnet 7 of 7 networks,
   Haiku 6 of 7). *Caveat:* tables of our design; the agent's graph follows the table layout
   where data is thin (the Ads trace), so provenance matters.
7. **Over a long what-if conversation, the tool guarantees coherence; that matters for mid-size
   models, not for Sonnet.** Haiku from judgment: 2 of 6 conversations coherent; with the tool,
   6 of 6. Sonnet was coherent either way; local models were exact over twelve turns with the
   network open in UnBBayes (§5.3). *Caveat:* two situations, three runs, and coherence did not
   make Sonnet's answers more accurate; local models that had to build the network themselves
   stopped calling the tool halfway, which is the same weakness as in item 1.

Not worth calling out: the first-run Ads result (it was variance), "3–5 times faster" for Sonnet
(it is about 2 with three runs), and memorization on Child or Insurance (not separable from good
common sense with these controls).

## 6. Design

### 6.0 Principle: local first

**UnBBayes runs on the user's computer, like an installed app. Remote is an option, never the
default.** The default is today's stdio server: the chat app starts it as a local program. It
makes no network calls, reads and writes only inside the `--root` folders, and stops when the app
closes.

**What the cloud LLM sees in local mode:** only what passes through the conversation, meaning the
tool calls the model makes and the results the server returns. Those are node names, states,
probabilities, summaries and error messages, and the network's contents when the model asks for
them (`describe_network`, `get_cpt`). Files stay on disk. A data file the model never asks about
is never read, and `load_data` from a path (§6.3) would send the model counts and summaries, not
raw rows. Data the model passes inline in a tool call has already gone through the cloud model,
because it came from the conversation.

**Fully offline:** with a local model, nothing leaves the machine. Three routes:

- the in-app Assistant with Ollama (#704);
- any MCP client that drives a local model;
- the evaluation harness in `mcp/eval/`, which runs Ollama models against the same server.

The harness was used this way for this design.

**Installing without Maven** (#739): every release ships

- the `.mcpb` extension, one click in Claude Desktop (#679);
- a zip with the jar, `lib/` and the launcher scripts from #679 (which find Java 17+), so that
  `claude mcp add unbbayes -- <folder>/unbbayes-mcp --root ~/bayes-networks` is the whole setup;
- later, a jlink bundle with its own Java, so no Java install is needed at all.

**ChatGPT** is the exception. Checked against OpenAI's documentation on 2026-12-05:
"Can I connect to a local MCP server? Not directly. ChatGPT connects to remote MCP servers"
([help article](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)).
Full custom MCP (with write actions) is for Business and Enterprise/Edu workspaces on ChatGPT
web, and Pro gets read/fetch only. The desktop app's behaviour is not documented. The options:

| Option | How | Privacy | Setup | Cost |
|---|---|---|---|---|
| **OpenAI Secure MCP Tunnel** ([docs](https://developers.openai.com/api/docs/guides/secure-mcp-tunnels)) | OpenAI's `tunnel-client` runs on the user's machine and starts our **stdio** server itself (`--mcp-command`). It opens only an outbound connection, and ChatGPT's requests reach the server through an OpenAI-hosted endpoint | the server, files and computation stay local; requests and results pass through OpenAI (as all ChatGPT traffic does); no public URL | moderate: a Platform tunnel, permissions and the client | free beyond the ChatGPT plan; limits of 600 requests/min, 10 MiB per message, 120 s per request |
| Third-party tunnel + `--http` (#725) | Cloudflare Tunnel, ngrok or Tailscale Funnel in front of `--http`, with a bearer token | a public URL guarded by the token; the tunnel provider sees the traffic | moderate: the tunnel, plus keeping the token safe | free tiers exist |
| Hosted server (web platform, #715) | a public UnBBayes endpoint with OAuth | networks and data live on our server | none for the user | someone pays for hosting |

**Recommendation:** for ChatGPT, the **Secure MCP Tunnel with the stdio server**. It keeps
UnBBayes local, needs no public URL and no `--http`, and is the route OpenAI documents. Where it
isn't available, use `--http` with a third-party tunnel. Leave the hosted endpoint to the web
platform. For every other client, local stdio.

### 6.1 Architecture today, and where it goes

```mermaid
flowchart LR
    subgraph Clients
        CD[Claude Desktop<br/>.mcpb extension]
        CC[Claude Code]
        GPT[ChatGPT]
        CAI[claude.ai connector]
    end
    subgraph "unbbayes-mcp (one JVM, one user)"
        T1[stdio transport]
        T2[Streamable HTTP<br/>--http, token]
        S[McpServer<br/>JSON-RPC]
        TL[McpTools<br/>sessions n1..n8]
    end
    AL[Action layer<br/>unbbayes.actions]
    CORE[UnBBayes core<br/>junction tree, I/O]
    LRN[Learning plug-in<br/>K2, B, CBL]
    CD & CC --> T1
    GPT & CAI -->|HTTPS tunnel| T2
    T1 & T2 --> S --> TL --> AL --> CORE
    AL -.planned.-> LRN
    WEB[Web platform #715<br/>multi-user, hosted] -.reuses.-> S
    ASSIST[In-app Assistant #704] --> AL
```

**Built today:** one JVM per user that speaks JSON-RPC over stdio, and over HTTP with `--http`
(#724). `McpServer` handles the protocol and `McpTools` maps tools to action-layer actions and
keeps up to 8 open networks (`n1`, `n2`, ...), each a `NetworkSession` with its own undo history
and evidence. Every number comes from the core's junction tree.

**Next:** new *actions* (§6.3) for building from a spec, data, learning, sensitivity, checks and
explanations. Because the tools are the actions, they appear in MCP, in the in-app Assistant and
in the web platform at once.

### 6.2 Transports and auth

| Client | Transport | Status |
|---|---|---|
| Claude Code, Claude Desktop (JSON config) | stdio | works (#497) |
| Claude Desktop, one click | stdio inside a `.mcpb` extension; uses the user's Claude plan, no API key | PR #680 |
| ChatGPT custom MCP server, claude.ai custom connector | Streamable HTTP, reached through public HTTPS | `--http` in PR #725; the tunnel guide is #727 |
| A hosted, multi-user endpoint | HTTP plus OAuth, per-user sandboxes | web platform, #715 |

The HTTP decisions are in #724: JDK `HttpServer` and no new dependency; JSON responses and no SSE;
no sessions; listens on loopback by default; a bearer token unless `--no-auth` on loopback; the
`Origin` header checked. The server supports MCP revisions 2024-11-05 through 2025-11-25. The
stateless 2026-07-28 revision is #726.

**Auth:** a token is enough for one person exposing their own server through a tunnel. Claude's
connectors accept an API key or no sign-in, and ChatGPT recommends OAuth. OAuth (protected
resource metadata, Client ID Metadata Documents) belongs to the hosted endpoint, where users are
strangers to each other.

**SDK:** the server keeps its ~300 lines of protocol code on `org.json`. The official Java SDK
(v2.2.0) would add Jackson, Reactor and Servlet, and its newest API may change until 3.0. Revisit
at 3.0 (#728).

### 6.3 Tool and resource surface

Existing tools (39 on 2026-12-24), one per action-layer action: `new_network`, `create_network`,
`open_network`, `save_network`, `describe_network`, `add_node`, `remove_node`, `rename_node`,
`set_states`, `add_edge`, `remove_edge`, `move_node`, `layout_network`, `set_explanation`, `set_hierarchy`,
`set_node_color`, `rename_network`, `get_cpt`, `set_cpt`, `suggest_cpt`, `set_cpt_noisy_or`, `set_cpt_from_counts`, `set_distribution`,
`compile`, `junction_tree`, `set_evidence`, `clear_evidence`, `query`, `d_separated`,
`evidence_impact`, `query_scenarios`, `bounds` (#2589: lower and upper probability from the tables' ranges), `expected_utilities`, `evaluate`, `check_network`, `undo`,
`redo`, `batch`, `bayes_update` (#1494: base rate and test results in, posterior out, a small network built and queried for you). Resource: `network://{id}`. The list is checked against the server by
`ExtensionManifestTest` and `ReadmeToolsTest` (`mcp/`). Of the actions proposed below,
`create_network`, `check_network` and `set_cpt_from_counts` already exist.

**Error model** (unchanged): every result is
`{"ok": true, "action", "summary", "data", "undoable", "network"}` or
`{"ok": false, "action", "error": {"code", "message", "hint"}, "network"}` with MCP `isError`.
Codes are stable (`unknown_node`, `would_create_cycle`, `path_not_allowed`, `timeout`, ...) and
every error carries a hint written for the model, so it can repair its own call.

**Proposed new actions**, in priority order. Each is a validated, undoable action with a JSON
schema, as today:

| Action | Arguments (sketch) | Returns | For |
|---|---|---|---|
| `create_network` | `name`, `nodes: [{name, states, description?, parents, cpt: [{given, p}] or p_range}]`, `normalize?` | the network id, plus a check report (rows filled with defaults, arcs refused, near-0/1 entries) | way (a) in one call instead of dozens; the eval's builder does this today through many calls |
| `check_network` | `network` | warnings: default tables, rows that are copies of each other, extreme probabilities, nodes no query can reach, very large cliques | the model sees what it left unfinished |
| `sensitivity` | `target`, `state`, `evidence?`, `top?` | the CPT entries whose change most moves the answer, with the answer's range when each moves by ±0.1 | knowing which of the model's guesses matter |
| `load_data` | `rows` (inline CSV or JSON, capped) or `path` inside `--root`; `columns?` | a dataset id, the variables and states found, the counts | way (b), (c); for remote clients, inline is the only way |
| `learn_network` | `dataset`, `algorithm` (K2, B, CBL), `order?`, `required_arcs?`, `forbidden_arcs?` | a new network id, with the learned arcs | way (b), and (c) with an LLM order or constraints |
| `fit_cpts` | `network`, `dataset`, `prior_weight` (pseudo-cases spread as the current CPTs) | the refitted tables, how much each moved | way (c): the LLM's numbers as a prior, data on top |
| `set_cpt` + provenance | today's arguments plus `source` (`data`, `literature`, `llm`, `user`), `reference`, `range: [low, high]` per row or per table | as today; `get_cpt`, `describe_network` and `check_network` report the provenance | the messy-data case: the user sees where every number came from |
| `set_cpt_from_counts` | `node`, `counts: [{given, state, count}]`, `prior_weight?` | the table and the counts behind each row | aggregates from a SQL `GROUP BY` go straight in |
| `explain` | `target`, `evidence` | evidence impact: each finding's effect on the target (with #722); the most probable explanation (the LPE plug-in) | answering "why?" |

Datasets would live in the session like networks (`d1`, `d2`, ...), with limits on rows, columns
and states. MEBN queries (#358) are a later, separate family.

**Not planned:** an MCP-only tool. Anything the server offers is an action, so the Assistant and
the web platform get it too.

### 6.4 State and sessions

- One server process serves one user. Over stdio that is the client that started it. Over HTTP,
  every caller with the token shares the same open networks. That is fine for one person behind a
  tunnel and wrong for many people. Per-user isolation is the web platform's job (#715), which
  keeps one executor per network and an op log.
- Networks: up to `--max-networks` open (default 8). The least recently used one is closed.
  Each has its own evidence and undo history (the action layer's `SessionUndoManager`), so
  `undo` and `redo` work through MCP.
- Nothing persists unless the model calls `save_network`. Files are only read and written inside
  `--root`.

### 6.5 Security

| Threat | Mitigation today | Next |
|---|---|---|
| The model reads or writes files it should not | `--root` allow-list; symbolic links that leave it are refused; `--read-only` | the same for data files (`load_data`) |
| A huge network or data set exhausts memory or CPU | limits on file size, nodes, clique entries and time per call; open networks are capped | limits on rows, columns and states per dataset |
| A web page reaches the local HTTP server (DNS rebinding) | `Origin` check; loopback only by default | — |
| Someone else uses an exposed server | bearer token, at least 16 characters, compared in constant time | OAuth on the hosted endpoint |
| Prompt injection through network files (a node description saying "ignore your instructions") | the server's instructions tell the model that names, descriptions and warnings are data, not instructions | quoting such text clearly in results |
| Made-up numbers presented as UnBBayes's | tables left at their defaults are flagged in every result | `check_network`; `create_network` reports every filled-in row |

### 6.6 Packaging

| Who | How | Status |
|---|---|---|
| Claude Desktop users | `.mcpb` extension, one click; still needs Java 17+ | PR #680 |
| Claude Code and developers | `java -jar unbbayes-mcp.jar --root DIR` | works |
| ChatGPT and claude.ai users | `--http` plus a tunnel | PR #725, guide #727 |
| Everyone, later | a release zip, then a jlink bundle with its own Java (no Java install); MCP registry listing | #739 |
| Hosted | the web platform's endpoint | #715 |

### 6.7 How it relates to the Assistant and the web platform

- **In-app Assistant (#704, #718–#723):** the same action layer, called from inside the editor,
  using an LLM the user configures (Ollama, Gemini, a key). The MCP server is the opposite
  direction: the user's own chat app drives UnBBayes. New actions (§6.3) serve both. Evidence
  impact (#722) is being designed there, and `explain` will reuse it.
- **Web platform (#715):** multi-user, hosted, with a network store and sign-in. Its MCP endpoint
  should reuse this module's protocol code rather than write a second one (noted on #715). The
  hosted endpoint, OAuth and per-user limits live there.

### 6.8 Testing

- **Unit and in-process:** `McpServerTest`, `HttpTransportTest`, `ServerConfigHttpTest`, and the
  action layer's own tests.
- **End to end:** `McpServerIT` and `McpHttpIT` start the packaged jar and speak MCP. They also
  check that stdout carries only the protocol and that no Swing class is loaded.
- **Contract:** the extension's manifest is checked against the registered tools (#679).
- **Live clients:** Claude Code over stdio and HTTP, checked by hand (#724). ChatGPT and claude.ai
  come with #727.
- **Evaluation:** `mcp/eval/` (§5) is the benchmark for every new tool. A tool earns its place
  when it moves an evaluation number. It runs by hand (local models and a paid model), not in CI.

### 6.9 Learning: what UnBBayes has, and what this design needs

Learning is already planned as a major later effort (the maintainers' roadmap, "Major effort
later: learning", with the `LEARN-` backlog items). This section doesn't repeat that plan; it only
asks what the MCP use cases need from it, and in what order.

**What the Learning plug-in has today** (`modules/unbbayes.learning`, read on 2026-12-05):

| Area | UnBBayes today | Current practice (pgmpy, bnlearn, causal-learn, Tetrad) |
|---|---|---|
| Score-based search | K2 (needs a variable order), B (greedy, add-only), **hill climbing with add, delete and reverse moves** (#377) | hill climbing and tabu with restarts; GES/FGES |
| Scores | MDL (BIC), GH, GHS, **BDeu** (#377) | BIC, BDeu, BDs, AIC |
| Constraint-based | CBL-A, CBL-B (Cheng, Bell and Liu) | PC-stable, FCI (latent confounders), CPDAG output |
| Hybrid | none | MMHC, H2PC |
| Continuous optimization | none | NOTEARS, DAGMA and successors (their benchmark gains are debated, so they are not a priority here) |
| Classifiers | TAN (Chow–Liu), BAN | the same, plus many others |
| Parameters | counts with add-one smoothing; EM for missing values in parameter learning (`LearningToolkit`, fixed in #363); virtual (likelihood) evidence | Dirichlet/BDeu priors; **EM for missing values and latent variables** |
| Background knowledge | the K2 order | required and forbidden arcs, tiers, partial orders: **exactly how LLM knowledge enters** |
| Data types | discrete only | discrete, Gaussian, mixed |
| Known problems | incremental structure learning does nothing; TAN's search is exponential | — |

**What the MCP use cases need**, in order:

1. **Priors and constraints from the LLM:** required and forbidden arcs and an order in hill
   climbing; Dirichlet priors taken from the current CPTs (the `fit_cpts` of §6.3). This is small
   work in Java (days) and has the most leverage: the literature (§3, findings 5 and 7) and our
   pilot (§5) point to hybrid as the best route. Through the MCP tools (#1009) that holds with 100 rows where
   the model's numbers follow common sense, and not on average; with 1,000, data alone is about as good on most of our
   networks (§5.2). The pilot also shows where data-only search
   is enough: on tables with strong dependencies (the perturbed twins) hill climbing recovered
   the graph within 1–4 arcs, while on realistic, weaker dependencies it was 9–47 arcs off with
   10,000 rows (0–45 through the tools). Real domains look like the second case, which is where the LLM's arcs and order
   are needed.
2. **Learning from counts and partial tables:** CPTs from aggregate counts (trivial). EM for rows
   with missing values already exists in parameter learning (#363); the work is to expose it
   through `fit_cpts` and test it on partial business tables (days, not weeks).
3. **Better search** (tabu, restarts, PC-stable, GES): weeks each. They matter for "learn the
   whole structure from a clean data set", which is not the main scenario here.

**Options.**

| Option | Effort | For | Against |
|---|---|---|---|
| **A. Modernize in Java, in the order above** | items 1–2: about 1–2 weeks; item 3: months | one JVM, no new runtime; works in the editor, the Assistant and MCP; LGPL stays clean | slower to reach parity; we own the bugs |
| B. Call Python libraries (pgmpy, causal-learn) behind `learn_network` | 1–2 weeks for a subprocess bridge | state-of-the-art search now | a Python install for every user (it breaks the one-click `.mcpb` story); two runtimes to test |
| C. Embed Tetrad (Java) | 1–2 weeks | strong algorithms in-process | licence compatibility with UnBBayes's LGPL must be checked; a large dependency |
| D. R bnlearn | — | the reference implementation | an R install; not a fit for a desktop tool |

**Recommendation:** A for items 1 and 2 now, as actions (`fit_cpts`, constraints on
`learn_network`, `set_cpt_from_counts`), because they are what hybrid building needs and they are
small. Use pgmpy and causal-learn **only inside `mcp/eval/`**, as reference baselines that tell
us how far UnBBayes's search is behind. Leave item 3 to the roadmap's learning effort, and let the
evaluation decide which algorithm to port first.

**Decision (Rommel, 2026-12-07):** modernize learning in Java (option A), and do it **before**
the MCP data tools (#736), not only items 1–2. The order: a benchmark first (#828), then
pluggable scores and tabu search (#829), PC-stable with CPDAG output (#378), GES (#830), MMHC
(#832) and bootstrap arc strength (#833), on top of the constraints and priors of #737. pgmpy,
bnlearn and causal-learn stay outside the product, as baselines in the benchmark.

## 7. Key decisions

- **D1. Tools are action-layer actions; no MCP-only tools.** One surface for the Assistant, the
  web platform and MCP.
- **D2. Build on the fly is the central use case.** Opening existing files stays, but the new work
  goes into building from a spec, from data, or both (§4).
- **D3. Local first.** The default is the stdio server on the user's machine, installed like an
  app (`.mcpb`, a release zip). HTTP and tunnels are options for clients that can only reach a URL
  (ChatGPT: OpenAI's Secure MCP Tunnel first). Multi-user hosting is the web platform's job.
- **D4. Keep the hand-written protocol code until the Java SDK reaches 3.0** (#728).
- **D5. Every new tool is justified by the evaluation** (§5), not by guessing.
- **D6. Learning is modernized in Java first** (Rommel, 2026-12-07; §6.9), before `load_data`,
  `learn_network` and `fit_cpts` are exposed (#736).
- **D7. Provenance lives in a side file** next to the network (`name.provenance.json`), not in
  the `.net` file, whose format belongs to the community (Rommel, 2026-12-07; #735).

## 8. Risks and open questions

| Risk | Effect | Mitigation |
|---|---|---|
| Frontier models already compute small networks correctly (§5.1) | the tool looks redundant for textbook questions | position it for building from data, persistence, provenance, many queries and local models, where the evidence favours it (§5.5); say plainly where the gain is small |
| The model's elicited numbers are wrong and exact inference makes them look authoritative | confident wrong answers | provenance on every number (#735), ranges and sensitivity (#738), hybrid refitting when data exists (#736) |
| Memorized benchmarks overstate quality | wrong conclusions about "build on the fly" | always include perturbed or new networks (§5.2); keep Ads-style synthetic networks |
| Small models skip the tool and invent numbers | the tool's value is lost exactly where it is largest | clear server instructions; evaluate tool-use rate per model (#742) |
| Data leaves the machine through the chat | privacy, above all in the medical scenario | local first (§6.0): the server sends nothing; say what the cloud model sees; Ollama for fully offline |
| Remote use through tunnels | anyone with the URL and token reaches `--root` | read-only folder, `--read-only`, tokens, Origin checks (#724); OpenAI's tunnel first for ChatGPT |
| Medical and market answers read as advice | harm and liability | fixed wording (informational, not a diagnosis; not investment advice), sources shown, no trading tools ever |
| Prediction-market API terms | the study cannot publish its data | Manifold first, read-only, rate-limited; Kalshi and Polymarket data not stored (#740) |
| UnBBayes's structure learning is old | data-only building is poor | constraints and priors first (#737); external libraries only as eval baselines |

Open questions for Rommel:

1. Is the first demo (medical) and headline (prediction markets) the right pair?
2. Should provenance be saved in `.net` files (as properties) or in a side file?
3. How much of #737 (Java learning work) before the MCP actions that use it?

## 9. Plan

Phases, each gated by the evaluation (D5). Nothing beyond phase 0 starts before Rommel reviews
this design.

| Phase | What | Issues |
|---|---|---|
| 0. Land what exists | `.mcpb` extension (PR #680), HTTP transport (PR #725), this design (#730) | #679, #724, #730 |
| 1. Build on the fly | `create_network` and `check_network`; provenance and counts; the medical demo | #734, #735, #741 |
| 2. Learning in Java | benchmark; constraints and priors, EM exposed; scores and tabu; PC-stable; GES; MMHC; bootstrap arc strength | #828, #737, #829, #378, #830, #832, #833 |
| 3. Data and hybrid tools | `load_data`, `learn_network`, `fit_cpts`; `sensitivity`; "why" tools | #736, #738, #729 |
| 4. Reach | install without Maven or Java; ChatGPT and claude.ai guide; protocol 2026-07-28; SDK decision | #739, #727, #726, #728 |
| 5. Headline study | coherent networks over prediction markets, Brier evaluation | #740 |
| Throughout | finish and repeat the evaluation runs | #742 |

Better structure search (tabu, PC-stable, GES) stays in the roadmap's learning effort
(`docs/roadmap.md`, "Major effort later: learning"); this plan only takes the small pieces the
MCP use cases need now.

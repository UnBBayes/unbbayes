# MCP evaluation: when should an LLM call UnBBayes?

The evidence behind the [MCP server design](../../docs/design/mcp-server.md) (issue #730).
Three experiments, all scored against numbers UnBBayes computes exactly.

## Experiment 1: compute

The network is given, with every table. Can the model get the posterior right?

| Arm | What the model gets | What it must do |
|---|---|---|
| `direct` | the network written out in the prompt | reason to the answer, no code |
| `code` | the same | write a Python program (standard library); the harness runs it, with one repair round on failure |
| `tool` | the file name | call the UnBBayes MCP tools (`open_network`, `query`, ...) |

Networks: the disease test (2 nodes, base rates), Asia (8, plus a fixed explaining-away query),
random networks of 10, 20, 35 and 50 nodes (2–3 states, up to 3 parents, random tables), and
Alarm (37). Three random queries each (1–3 findings, possible evidence, no near-certain answers).
A question counts as **correct** when every state is within 0.01 of UnBBayes.

## Experiment 2: build on the fly

Only the variable names, states and a short description of each are given. No network, no numbers.

| Arm | Structure | Numbers |
|---|---|---|
| `direct` | none | the model estimates the 8 query answers in one reply |
| `knowledge` | the model's | the model's (it writes a JSON spec; UnBBayes builds it through the MCP tools, as a `create_network` tool would, and queries it) |
| `data-k2-random-order` | UnBBayes K2 (BIC), a random variable order | parameter learning; 100, 1,000 and 10,000 samples from the true network; 3 orders |
| `data-hill-climbing-bic` | hill climbing (BIC), no order | parameter learning |
| `hybrid-fit` | the model's | the model's numbers as a prior of 10 pseudo-cases, refitted to the data |
| `hybrid-k2-order` | K2 in the model's causal order | parameter learning |
| `true-structure-fit` | the true graph (the ceiling, for reference) | fitted to the data |

Every arm that uses data runs through the MCP server's learning tools (#1092): `learn_network`
finds the arcs (with `order` for K2), and `fit_cpts` fits the tables (prior weight 10 for
`hybrid-fit`; 0 elsewhere, with `pseudocount` 1e-6, EvalKit's constant, #2451), so all arms and the ceiling share one
parameter estimator. The 1e-6 keeps the weight-0 arms near maximum likelihood, as they were fitted before
#1092: fit_cpts' default of one case per cell dominates large tables at 1,000 rows, and made the
true-structure "ceiling" worse than `hybrid-fit` on Insurance. The tables are fitted on the true network's states, so a state that a small
sample never shows still has a row. The server needs the Learning plug-in's jar (1.15.0 or later,
which provides the learning tools): the script takes `modules/unbbayes.learning/target`'s jar when
there is one, or `UNBBAYES_LEARNING_JAR`. The bnlearn networks keep their published state names
(`<5`, `5-12`, `Asy/Patch`); a `work/` folder from before #1092 has renamed copies, and the run
stops on them: delete `work/` once. Results before #1092 used EvalKit's own K2 (MDL), hill climbing (BDeu) and
fitting, so compare them with care.

Two more arms: `messy-data` (the model explores three untidy SQL tables made from 10,000 cases
through a read-only `sql` tool and writes the network) and `coherence-direct` (four answers that
must satisfy Bayes' rule, in one reply).

Networks: Asia (well known, possibly memorized), Alarm (37 nodes; the abbreviations are expanded
into short descriptions), Child (20) and Insurance (27) from the
[bnlearn repository](https://www.bnlearn.com/bnrepository/) (less famous; downloaded on first use),
and two synthetic networks written for this evaluation: `ads` (11 nodes, why a campaign's numbers
dropped) and `incident` (13 nodes, an online store's on-call alert). Asia, Child, Insurance and
`incident` each have a **perturbed twin** with every table redrawn at random: same story and
graph, numbers no model can recall. Scores: mean absolute error over 8 fixed queries against the
true network, and structural Hamming distance (SHD), precision and recall of the arcs.

## Experiment 3: one long what-if conversation

One situation (`ads`: reported conversions dropped; `incident`: the pager fired), then twelve
what-if questions in one conversation ("suppose we also know ... what is the probability that
...?"). Five identities that hold in any single joint distribution link the answers: total
probability over two findings, Bayes' rule, total probability given a finding, and the first
question asked again at the end. Two settings: `given` (the network is in the prompt, or in
UnBBayes for the tool arm) and `knowledge` (only the variables; with the tool, the model may build
a network in UnBBayes first). Scored on the residuals of the identities and against the truth.

## Running it

Needs Java 21, Python 3 (standard library only), the MCP jar and the Learning plug-in's jar:

```sh
mvn -q -DskipTests install                  # the core, from the repository root
(cd mcp && mvn -q -DskipTests package)      # mcp/target/unbbayes-mcp.jar
(cd modules/unbbayes.learning && mvn -q -DskipTests install)   # or set UNBBAYES_LEARNING_JAR

python3 mcp/eval/run_eval.py compute  --models ollama:qwen3:8b,claude:sonnet --large --reps 3 --jobs 4
python3 mcp/eval/run_eval.py build    --models ollama:gpt-oss:20b,claude:sonnet --reps 3 --jobs 4
python3 mcp/eval/run_eval.py converse --models ollama:gpt-oss:20b,claude:sonnet --reps 3 --jobs 4
python3 mcp/eval/report.py                  # writes results/summary.md, and results/hybrid.md for the run below

# the hybrids through the learning tools (#1009): Claude only on the login of your Claude plan, at most $6 by its own count
python3 mcp/eval/run_eval.py build --models claude:haiku,claude:sonnet --reps 3 --parts knowledge --out hybrid.jsonl \
    --plan-only --max-dollars 6
```

Models are given as `ollama:<model>` (a local [Ollama](https://ollama.com), temperature 0) or
`claude:<model>` (headless Claude Code, `claude -p`, with no built-in tools; in the `tool` arm,
with only the UnBBayes MCP server). Generated networks, data and scratch files go to `work/`
(ignored by git). Results are appended to `results/*.jsonl`, one line per run, and a run that is
already there is skipped, so an interrupted run continues where it stopped. `--fresh` makes new
networks, queries and data. Networks, queries and data are seeded, so a new `work/` reproduces the
same tasks. `--reps 3` runs each Claude cell three times (`claude -p` has no temperature setting, so
runs differ); Ollama runs once, at temperature 0 with a fixed seed. `--jobs` runs Claude cells in
parallel; Ollama runs one model at a time.

With `--out`, `build` also keeps every whole reply of the `knowledge` arm in `results/<name>-replies.jsonl`, with the exact model
name, before anything is done with it. A reply that is there is used again, unless it failed, so a change in the fitting needs no new model call:
delete the lines of `hybrid.jsonl` and run the same command. `--plan-only` starts Claude without any API key, refuses a login
that isn't a Claude plan's, and stops at `--max-dollars`, at the first reply billed as extra usage, and at an error. With more
than one reply under way (`--jobs`), the total can pass the limit by a little.

## Files

- `PREREGISTRATION-R1.md`: the R1 pre-registration (#1319): hypotheses, arms, tasks and
  metrics, fixed before the new runs. The runs above are the exploratory pilot.
- `r1/`: the R1 harness, built in parts (#2561 to #2566). `r1/t1_generate.py` is task T1, the treewidth sweep:
  `generate` writes the 42 networks (`.net` and BIF) and the 420 queries with UnBBayes's answers, in two blocks of 210, `crosscheck`
  compares every answer with pgmpy (`r1/requirements-r1.txt`). `r1/t1-manifest.json` is the sweep's record:
  achieved treewidth per network, and each query with its answer. Generated networks go to `work/`.
  A node has at most 3 parents, so that every network fits a prompt, and each query is the one of 1,000 that needs the widest inference.
  `r1/arms.py` is the arms (#2562): one `run(item, model, workdir)` interface for each arm of the
  preregistration, a `ChatModel` interface (`StubModel` for the tests) and the scoring of one answer. `no-tools` has the tables in
  the prompt; the code arms have the variables and arcs there, and the tables in a file (`network.bif`, `network.pl`, `network.json`).
  `r1/t3_generate.py` is the T3 twins (#2564, #2632): random, plausible (same signs of qualitative influence), renamed and
  anonymized twins, and the scores of two references that need no model (uniform tables, the recalled original), of
  Asia, Child, Insurance and Alarm. `r1/t3-manifest.json` is the record: the eight queries of each version and UnBBayes's
  answers. Child and Insurance are downloaded from bnlearn by `generate`, checked against a pinned SHA-256.
  `r1/never_seen.py` and `r1/never-seen/` are the two never-seen networks of T3 and T4 (#2854), written by Gemma 4 (`gemma4:12b`,
  Google, Apache License 2.0) from `prompt.txt`: every reply with its verdict, and the tables as written and as used. `verify`
  judges the kept replies again without a model.
  `r1/sandbox.py` runs the code arms' programs (#2633): no network, writes only in the working folder, no reads of the user's
  files (macOS `sandbox-exec`); `R1_SANDBOX=off` is for the offline tests only. The interpreter given to the code arms (`R1_PGMPY_PYTHON`) must be a real
  executable, not a shim named `python3`: the profile allows starting only that file, so a shim fails closed.
  `r1/results.py` and `r1/judge-prompt.md` are the result lines and the judge (#2566): `validate_line` rejects a line that does not
  pin model id, provider, access date, client, server version, task, arm, seed and tier; `accuracy_table` is per tier and
  model, and `pool` refuses to mix tiers; the judge prompt is frozen by the SHA-256 recorded in `results.py`.
  `r1/t2_generate.py` is task T2 (#2563): 100 natural-language questions on the n = 20 and 50 networks renamed into a
  domain, each with a gold mapping, and `check_mapping`, which scores a mapping against it. `r1/t2-manifest.json`
  is the question set.
  `r1/t4_conversations.py` is task T4 (#2565): the 12-turn conversations, the `no-tools` and `mcp` runners over `arms.ChatModel`,
  and the residuals of the five identities with their turn. `r1/t4-manifest.json` has the questions and UnBBayes's answers.
  `r1/models.py` is the chat adapters (#2853): Ollama, Anthropic and OpenAI over plain HTTP. A prompt that does not fit is reported
  as `context`, where Ollama by default would drop the oldest messages without an error. The two paid adapters refuse to call out without a link to the
  approval of the budget. Each local model has one context size for every arm, and a time limit that `runner.py timing` measured.
  `r1/t3_run.py` is T3's two arms, `no-tools` and `knowledge` (the model writes a JSON spec that UnBBayes builds).
  `r1/reference.py` runs one correct program per code arm on every T1 query, without a model; `reference.json` (not made yet) will have the
  queries an engine can't answer within the limits.
  `r1/runner.py` runs T1 to T4 and writes one line per run: `prepare` builds the networks and checks them against the
  manifests, `plan` counts the runs, `run` runs what has no line yet. A measured run needs the frozen harness: the
  deviations log names the commit as "Harness freeze: `<sha>`", and `run` stops if `r1/`, `run_eval.py` or
  `EvalKit.java` differ from it. `run --smoke --limit 2` tries the runner and marks its lines as not measured.
  **A measured run has the Mac to itself:** H3 compares wall time, so nothing else heavy runs, and no other program uses Ollama.
  All arms answer an item one after the other, in an order drawn with a fixed seed. Before a model's first measured run,
  `timing` times three questions outside the study in each arm. It saves no answers. Put the time limit it prints in `models.TIMEOUT_OF`
  before the freeze, and the model in `models.T1_BLOCKS_OF` if its hours allow 420 questions: `run --block 2` then runs the second 210.
  **Nobody opens a result before a model's last block is in.** The log of a measured run says only that a run is done, and the
  analyses refuse a model until every primary arm has a line for every run of the schedule.
  `r1/analysis_h1.py` and `r1/analysis_h2.py` are the analyses of H1 and H2, one model at a time. `r1/power.py` simulates studies, to show how
  often each test finds an effect that is there; no model runs.
  `r1/analysis_h3.py` compares the output tokens and the wall time of `mcp` with those of the code arms, and `r1/analysis_h4.py` says
  whether most errors of `mcp` on T2 are mapping errors. Each takes the lines of one model; H4's verdict then needs all models, because
  the judge is checked over all of them. `r1/simulate_h4.py` shows how often that check hides a true result or lets a false one through.
  `r1/analysis_h6.py` says whether the answers of a conversation in T4 stay consistent with each other, with the engine and without it, and
  `r1/simulate_h6.py` how often its tests are right with only four conversations.
  `r1/analysis_h7.py` compares how often a client calls UnBBayes in T5 with the servers 1.0.0 and 1.1.0; it refuses the pilot runs of
  `tool-selection/`. `r1/simulate_h7.py` shows how often its test finds a difference with 20 prompts.
  `r1/t5_run.py` is T5 for the models that aren't Claude. It needs no `prepare` and no `--nets`, and runs alone:
  `runner.py run --tasks T5 --models ollama:qwen3:8b --out DIR --servers JAR_1.0.0,JAR_1.1.0`, with one results file per server.
  The Claude models answer T5 in Claude Code (`tool-selection/README.md`).
  `r1/judge.py` labels the wrong answers of T1 and T2 with a local model, Gemma 4 12B. `check` comes first and runs once: the judge must get
  at least 80% right of the 60 wrong answers in `r1/judge-cases.json`, whose faults `r1/judge_cases.py` put in by script. Both are heavy
  runs. `r1/trace_mapping.py` finds the mapping errors of `mcp` from its trace, without a model, as a description beside the judge.
  A transcript of T1 or T2 also has what the last program printed (`output`).
  A paid model needs `--paid-approval`, `--price` and `--max-dollars`; `costs.jsonl` in the results folder has what each reply
  cost, and `run` stops before a request that could pass the amount. The amount is per results folder, so use one folder per approval.
  `plan --price ... --like RESULTS` estimates the dollars first.
  `results.py` has the counts of cut-off replies, prompts that didn't fit and excluded runs, per network and arm.
- `run_tests.py`: runs every Python test of this folder and of `r1/`, as CI does on each change here (#3697). It fails when a test
  is skipped for a reason other than a tool that CI lacks (Java, pgmpy, ProbLog, the macOS sandbox). Without numpy and scipy
  (`requirements-tests.txt`) it fails, because the tests of the analyses would be skipped.
  **For reviewers:** the check "MCP evaluation tests" isn't a required one, so name its result in the verdict on any change here. A change
  to `r1/sandbox.py` also needs a run of the tests on a Mac, because Linux has no `sandbox-exec` and skips those tests.
- `run_eval.py`: the harness (tasks, prompts, model back ends, a small MCP client, scoring).
- `EvalKit.java`: ground truth through UnBBayes: exact posteriors, forward sampling, K2 learning
  (the Learning plug-in), CPT fitting with a Dirichlet prior, SHD.
- `demo_medical.py`: the scripted medical base-rate demo (#741): published inputs through the MCP
  tools, checked against Bayes' rule and the published answers; `results/demo-medical-scripted.md`
  is its report. Page: `docs/developer/mcp-demo-medical.md` (and `docs/pt/demo-medico.md`).
- `demo_expert_data.py`: the worked example of an expert's network plus a small CSV (#1010), through `load_data`,
  `learn_network` and `fit_cpts`, on made-up deliveries whose right answers are known. The MCP tests workflow runs it: it fails
  if a call or a number on `docs/tutorials/mcp-expert-data.md` or its Portuguese version is not what the tools return.
  `test_demo_expert_data.py` tests its parts without a server.
- `report.py`: tables for `results/summary.md`.
- `results/`: the raw runs (`compute.jsonl`, `build.jsonl`, `converse.jsonl`) and the summary.
  Knowledge and messy runs keep the model's arcs, and messy runs also keep the SQL queries and
  the model's explanation, so a structure can be traced arc by arc.

## Limits

- Few questions per cell (pilot size): differences of one or two answers are noise.
- Claude: three runs per cell; Ollama: one run at temperature 0. Three runs show the spread,
  not a confidence interval.
- The perturbed twins control for memorized numbers, not for memorized structure (the graph is the
  same). Child and Insurance are less famous than Asia and Alarm, but they are public and may
  still have been seen in training.
- The `code` arm runs plain Python, not pgmpy: the model must write the inference itself, as it
  would in a chat sandbox without extra packages.

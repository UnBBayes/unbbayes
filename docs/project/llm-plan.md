# LLMs and UnBBayes: the plan

!!! note "Decided by Rommel; merged in PR #445 (#444 stays open for the maintainers' review)"
    All nine questions are decided (section 9). The action layer (phase 1), the MCP server
    and the assistant are merged, and the assistant shipped as 4.46.66-alpha1. The table
    in section 1 is where the plan started (updated 2026-12-12). Statements about other products and model capabilities are marked
    *(unverified)* where I have not checked current docs.

There are two directions, and they share most of the machinery:

- **An LLM inside UnBBayes:** an assistant in a side panel that teaches the tool and
  builds what the user asks for in plain language, by driving the same actions the
  menus use. It replaces the old built-in help.
- **UnBBayes inside LLMs:** UnBBayes as the tool an LLM reaches for when a question
  involves probability: it builds a Bayesian network from a description or from data,
  runs real inference and hands back the numbers, the network and an explanation.

## 1. Where we start

| What | Status | Source |
|---|---|---|
| Design for LLM integration: MCP server first, then "explain" in the GUI, then drafting networks, with safety rules | closed, replaced by this plan | #138 |
| MCP server prototype: `open_network`, `list_nodes`, `query` (stdio, read-only, `--root` allow-list) | PR #141, merged | #139 |
| MCP phase 2: `expected_utilities`, `d_separated`, `get_cpt`, a `network://` resource | PR #191, merged | #186 |
| LLM-drafted MEBN LPD scripts, checked by the existing compiler | idea | #357 |
| Headless MEBN queries for MCP | idea | #358 |
| Undo and redo through model edits (ADR-002) | slices merged; more open | #12 |
| Built-in help | JavaHelp sets from the early 2000s (`src/main/resources/help/`, `JavaHelperController`) | — |
| Docs | MkDocs site with tutorials that tests check (#410, #443) | `docs/` |

Two facts shape the plan:

1. **The tutorials are already machine-checkable.** Each verified tutorial has a test
   that runs its steps and checks its numbers. That is exactly the material an
   assistant needs: answers to ground on, and tasks to measure it with.
2. **Undo exists.** An assistant that edits the network is only acceptable if every
   edit can be seen, accepted or rejected, and undone. ADR-002 gives us that.

## 2. Principles (both directions)

1. **Numbers come from inference, never from the model.** Every probability, expected
   utility or learned parameter that the user sees comes from a tool result. The
   assistant panel shows numbers from the result, not from the model's text, and flags
   any number in the text that no tool produced. (From #138.)
2. **The model proposes, the user decides.** Every change arrives as a visible proposal
   (a diff on the canvas, or a card) with Apply and Reject. Applied changes are
   ordinary undoable edits.
3. **One action layer for everyone.** The menus, the assistant, the MCP server,
   scripts and the tutorial tests all call the same actions (add a node, set a table,
   compile, add evidence, learn). The assistant never clicks pixels.
4. **Ask, don't invent.** When a table or a state is missing, the tools return a
   question ("What is P(Fever | Flu)?") rather than a guess. A guess is allowed only when
   the user asks for one, and it is labelled as a draft (provenance below).
5. **Provenance.** Anything the model drafts carries the model id, the date and a
   "draft, not reviewed" flag that stays in the saved file until a person edits or
   approves it. (From #138.)
6. **Local first, any provider.** It works with a local model through Ollama, and with
   Claude or OpenAI through the user's own key. With no key and no local model,
   UnBBayes works as before and the panel says how to enable it. Nothing leaves the
   machine unless the user turns a cloud provider on.
7. **Measured, not claimed.** Each feature ships with an evaluation set and a baseline
   (section 6).

## 3. The shared foundation: an action layer

```
         Menus and toolbar      Assistant panel        MCP server         Tutorial tests,
         (Swing today, web      (side panel,           (stdio; later      scripts, Python
          studio later)          chat + cards)          HTTP)              via REST
                 \                    |                    |                  /
                  \                   |                    |                 /
                   ▼                  ▼                    ▼                ▼
          ┌──────────────────────────────────────────────────────────────────┐
          │ Action layer: named, typed, documented actions                    │
          │ add_node, add_edge, set_states, set_cpt, compile, set_evidence,  │
          │ query, learn_from_data, value_of_information, …                  │
          │ each one: validate → apply as an undoable edit → describe result │
          └──────────────────────────────────────────────────────────────────┘
                                         ▼
                     UnBBayes core: networks, I/O, inference, learning,
                     plug-ins (MEBN, OOBN, sampling, …)
```

- **Each action has a JSON schema** (inputs and outputs) and a one-paragraph
  description. The same schema is the MCP tool definition, the assistant's tool
  definition, and the reference page in the docs. One source, three uses.
- **Each action returns a description** of what it did ("Added node *Fever* with
  states yes/no; it has no table yet"), so both a person and a model can follow along.
- **Plug-ins register actions** through the existing JPF extension points, so learning,
  sampling and MEBN bring their own actions.
- **The GUI shows assistant actions as they happen:** it highlights the node or menu
  item involved, so watching the assistant also teaches the GUI.
- **It is also the macro and scripting layer**, which UnBBayes doesn't have today, and
  the API tutorials (#443) become short programs against it.

This is the first thing to build, because both directions need it and it is useful
without any LLM.

## 4. Direction A: an LLM inside UnBBayes (the assistant panel)

**UnBBayes Assistant** (decision 9): a panel on the right of the main window, opened from
the toolbar or Help.

### 4.1 Four modes

| Mode | The user says | The assistant does |
|---|---|---|
| **Teach** | "How do I add evidence?" | Answers from the verified docs and points at the real control ("this button", highlighted). "Show me" performs it once on a copy. |
| **Build** | "Model a disease with two symptoms and a test that is 90% accurate" | Proposes structure as ghost nodes on the canvas, asks for the numbers it lacks, then shows tables as cards to accept. Can also start from a CSV with the learning plug-in. |
| **Explain** | "Why did *Cancer* go up?" | Uses inference tools (evidence impact, sensitivity, explaining away, d-separation) and writes the story with the numbers from those tools. |
| **Check** | "Is my model sound?" | Lints: tables that don't sum to 1, zeros that make evidence impossible, unused states, independence claims the user made that the graph contradicts. |

### 4.2 Guided tutorials (the "teach" mode, done well)

Each verified tutorial becomes an interactive lesson: the panel gives one step,
highlights the control, waits until the user has done it (it can check the network
state through the action layer), and only then moves on. The tutorial tests that
already exist define what "done" means for each step. This is a big improvement over
static help, and it reuses work we are doing anyway for the release.

### 4.3 Replacing the old help

- **Now (with 4.23.0, decision 5):** Help → *User guide* opens the online docs in
  the user's language. The JavaHelp sets and the library are removed.
- **With the assistant:** the panel answers from the same docs, with links to the
  pages it used.
- **Before removing:** every old help topic is checked against the docs, and the
  gaps get docs issues.

### 4.4 Interaction design

- Chat at the bottom; above it, a stream of **cards**: proposed changes (Apply,
  Reject, Edit), questions (fill in a table), and results (a small chart of the
  posterior with the evidence used).
- Applying a group of cards is **one undo step**.
- Drafted nodes have a visible "draft" badge until reviewed.
- The panel shows which model is in use and whether it is local or cloud.
- It should be portable to the web studio idea: the panel talks to the action layer
  only, never to Swing.

### 4.5 "An UnBBayes-trained LLM"

Training a model first is probably the wrong order. My recommendation:

1. **Start with a strong general model + our tools + retrieval over the docs.**
   Current frontier models already know Bayesian networks; what they lack is UnBBayes's
   actions and docs, and tools plus retrieval give them that.
2. **Build the evaluation set at the same time** (section 6). It tells us where the
   model fails.
3. **Fine-tune a small local model only if the evaluations show a gap** that matters:
   cost, offline use, privacy, or speed. The training data then comes from the logged,
   user-approved tool traces of the strong model (distillation), plus the tutorials.

If we do fine-tune, a small open model served by Ollama is the natural target
*(the right size and family is unverified; it needs a measured comparison)*.

## 5. Direction B: UnBBayes inside LLMs

### 5.1 Use cases

| # | Situation in a chat | What UnBBayes adds |
|---|---|---|
| B1 | "A test is 95% accurate and 1% of people have the disease; I tested positive. What are the odds?" | Real Bayes instead of the classic base-rate mistake; a 2-node network the user can see and change. |
| B2 | "Here's a CSV of support tickets; what drives escalations?" | Learn structure and tables from the data, query it, run what-ifs. |
| B3 | "Which test should I run next?" / "Should I launch now or wait?" | Influence diagrams, expected utility, value of information. |
| B4 | Troubleshooting and root cause: "the site is slow, these alerts fired" | A diagnostic network; the most probable explanation (LPE); which check to run next. |
| B5 | An agent that keeps beliefs over time (a game agent, a monitoring agent) | A persistent network as the agent's belief state, updated with evidence. Links to DungeonMind and UnBBayes AI in the 24-week plan. |
| B6 | Situations with many similar entities ("each supplier, each shipment") | MEBN / PR-OWL: first-order models (#358). This is rare in other tools. |
| B7 | "Check my reasoning": the model wants to state a probability | A quick consistency check of the model's own claimed numbers. |

### 5.2 Tools

The read tools from #139/#186 stay. New ones, all on the action layer:

- **Build:** `create_network`, `add_node`, `add_edge`, `set_cpt`, plus helpers that
  make tables easy to state: noisy-OR / noisy-MAX, "from a sentence" (*likely*,
  *rare*) with the mapping shown, and `set_cpt_from_data`.
- **Learn:** `learn_from_data` (structure and/or parameters, choice of algorithm),
  `update_with_data` (incremental learning).
- **Ask:** `query`, `compare` (two evidence sets side by side), `what_if`,
  `most_probable_explanation`, `value_of_information`, `sensitivity`.
- **Show:** `render` (PNG or SVG of the network with the posterior bars, and a Mermaid
  text form), `export` (`.net`, XMLBIF), `save_as` (inside an allowed folder).
- **Results** include a short summary sentence, the structured numbers, the evidence
  and algorithm used, and a network checksum.

### 5.3 Making it the tool LLMs reach for

What makes a model pick a tool *(based on general experience with tool use; worth
testing per client)*:

- **Clear, specific tool descriptions** that say when to use the tool ("use this when
  the user asks about the probability of a cause given an effect").
- **Small steps with forgiving inputs:** state names by label, sensible defaults.
- **Good errors** that say how to fix the call.
- **Fast and reliable:** a cold start in under two seconds would help; Java startup is
  a risk to measure.
- **Easy install:** one command for Claude Desktop/Code and other MCP clients, and a
  listing in MCP registries. Options: a runnable jar, a jbang script, a jlink bundle, or
  a native image. To measure.
- **A hosted option later (decision 7):** chat apps that only accept remote MCP servers
  need an HTTP endpoint, with sign-in, limits and a sandbox. The server supports HTTP
  from the start so anyone can host it; a public endpoint waits until there is demand.
- **A Python route:** `pip install` a client for notebooks, through the REST server
  that Shou is building, rather than a third path.

### 5.4 Why UnBBayes and not a Python library?

An LLM with a code tool can already write pgmpy code. Our answer has to be specific,
and we should test it rather than assume it:

- a **visual model the user can open and edit** (the same file in the GUI);
- **influence diagrams, MEBN/PR-OWL and OOBN**, which most libraries lack;
- **human-in-the-loop elicitation**, with provenance;
- **no code** for the user to read or trust.

The baseline in every evaluation (section 6) is "the same model with a Python tool".

## 6. Evaluation

| What | Measure | Baseline |
|---|---|---|
| Numeric faithfulness | share of numbers in answers that match a tool result (target 100%) | same model, no tools |
| Build from text | structural Hamming distance to a reference network; number of user corrections | same model with a Python/pgmpy tool |
| Build from data | log-likelihood on held-out data; structure distance | learning plug-in run by hand |
| Teach | answer accuracy on questions taken from the verified tutorials (graded) | the docs search alone |
| Guided tutorial | completion rate and time for new users (small user study) | the static tutorial page |
| Tool choice (direction B) | how often a client model calls UnBBayes when it should, and not when it shouldn't | — |

Start with 30–50 tasks per row, written from the verified tutorials and textbook
examples (asia, alarm, car buyer), and run them in CI against a cheap model so
regressions show up.

## 7. Phases

| Phase | What | Depends on | Done when |
|---|---|---|---|
| 0 | This plan, agreed; evaluation sets drafted; help menu points to the docs | release gate (#408) | plan approved by Rommel and maintainers |
| 1 | Action layer for core networks (build, evidence, query), with schemas; MCP read tools merged (#141, #191) | #12 undo | tutorial tests run through the action layer |
| 2 | Tutor panel (decisions 1–3): setup screen, teach and explain modes with docs retrieval, LLM-guided tutorials | phase 1 | teach accuracy target met |
| 3 | MCP build and learn tools (direction B) | phase 1 | B1–B3 pass the evaluation against the Python baseline |
| 4 | Assistant build mode: cards, ghost nodes, provenance | phases 1, 2 | build-from-text target met |
| 5 | MEBN tools (#357, #358); decide on fine-tuning a local model | phases 3, 4 | evaluation shows a gap worth it |

## 8. Risks

- **Invented numbers looking like data.** Handled by principles 1, 4 and 5, and by
  the faithfulness evaluation.
- **Privacy.** Users' models may be sensitive. Cloud providers are opt-in, the panel
  shows which provider gets the data, and local models are supported from day one.
- **Swing limits** for a rich panel. Keep the panel thin, on the action layer, so it
  can move to the web studio.
- **Maintainer buy-in.** This changes the shape of UnBBayes. Shou and the other
  maintainers need to agree, and the REST server stays theirs.
- **Cost and keys.** No provider key ships with UnBBayes; the user brings their own.
- **Java start-up time** for MCP clients. Measure early (phase 2).

## 9. Decisions so far

| # | Question | Decision | Date |
|---|---|---|---|
| 1 | Who is the first user? | **Two first users, one per direction.** Inside UnBBayes: **learners** (students and self-learners). Inside LLMs: **LLM users** in chat and coding tools (ChatGPT, Claude, Claude Code) who may never open the GUI. Modelers and agent builders come later. | 2026-12-04 |
| 2 | What first? | **Straight to an LLM tutor** inside UnBBayes; no LLM-free stage of guided tutorials first. How users get a model with the least friction is open (question 3, section 9.1). | 2026-12-04 |
| 3 | Which providers, and how does a learner set one up? | A setup screen: Ollama if running, else a free Gemini key, else a paid key (GitHub Models was in the first version; it was retired in July 2026 and removed in #658). The MCP route stays in direction B and isn't offered here. | 2026-12-04 |
| 4 | A fine-tuned "UnBBayes model"? | **Ship a general model + UnBBayes docs first** if the evaluation shows it is good enough. Fine-tuning comes afterwards, as a learning project (Rommel wants hands-on fine-tuning experience) and to fill any measured gap, using approved tool traces and the tutorials as data. | 2026-12-04 |
| 5 | The old built-in help | **Remove it in 4.23.0.** Help opens the docs site in the user's language; JavaHelp, its 57 pages and the library go. Topics only the old help covered get docs issues first. | 2026-12-04 |
| 6 | What can Build mode build? | **Small Bayesian networks first** (textbook size: a handful of nodes, a few states each). MEBN models come later, once the build-from-text evaluation passes on small networks. | 2026-12-04 |
| 7 | Hosted MCP server? | **Local first, hosted later.** The MCP server speaks both stdio (local) and HTTP from the start, so anyone can host it. A public UnBBayes endpoint comes later, when local use shows demand, with strict limits: small networks, short timeouts, no file access, networks passed inline. ChatGPT users wait until then. | 2026-12-04 |
| 8 | Relation to "UnBBayes AI" in Rommel's 24-week plan | **The engine lives upstream.** The action layer and the MCP server are modules in this repository (with the maintainers' agreement). Rommel's separate `unbbayes-ai` repository stays thin: the Python client, the agent integration (DungeonMind) and the evaluation harness and benchmarks. | 2026-12-04 |
| 9 | Names | **UnBBayes Assistant** (Portuguese: *Assistente do UnBBayes*) for the panel; **UnBBayes MCP server** for the tools. | 2026-12-04 |

What follows from decision 1:

- **The assistant panel starts as a tutor.** Teach and Explain modes and the guided
  tutorials come first; Build mode waits. A tutor gives hints before answers and
  targets known misconceptions: the base-rate fallacy, explaining away,
  d-separation, and confusing P(A | B) with P(B | A).
- **Learner evaluation** measures understanding, not only finishing a tutorial: short
  check questions before and after a lesson.
- **ChatGPT probably needs a hosted (HTTP) MCP server**, while Claude Desktop and
  Claude Code can start a local one *(unverified; check each client's current
  docs)*. That pulls question 7 earlier.
- **The two directions meet** in an "Open in UnBBayes" link: a network built in a
  chat opens in the GUI, where the tutor panel explains it.

### 9.1 Getting a model with the least friction (decision 3)

Most options cost us little to build, because Gemini, GitHub Models, OpenRouter,
Groq and Ollama all offer an OpenAI-compatible chat API *(check each before
relying on it)*. One small HTTP client covers them all. The real cost is the
user's setup time, which varies:

| Option | What the learner does | Cost to us | Limits |
|---|---|---|---|
| **Ollama, if running** | nothing (UnBBayes finds `localhost:11434`) | low | install and a ~2 GB model download; small models tutor less well |
| **Free Gemini API key** | sign in with Google, copy a key (~2 min) | low | free-tier caps are set per project and shown only in AI Studio; free-tier data terms to check |
| ~~**GitHub Models**~~ | ~~use a GitHub token~~ | — | retired by GitHub on 2026-07-30; removed in #658 |
| **OpenRouter free models** | create an account, copy a key | low | 50 requests a day without a purchase, which is too few for a tutor |
| **Any paid key** (Claude, OpenAI, …) | paste a key | low | paid by the user |
| **Model inside the JVM** (Jlama, llama.cpp bindings) | nothing but a first-run download | high | slow on older laptops; weak small models |
| **A free proxy run by the project** | nothing | ongoing bills, abuse control, privacy duties | only if demand justifies it |

**Decided:** a first-run setup screen in the panel, in this order: use Ollama if it
is running; otherwise suggest a free Gemini key with a short walkthrough; list GitHub
Models and paid keys as alternatives. Keys are stored per user, outside any project
and never in the repository: in `~/.unbbayes/` (like `config.cfg`), in a file only the
user can read. The OS keychain is a later improvement (Java has no portable keychain
API).

The MCP route (a user's own LLM app driving UnBBayes) is direction B, a different
product for a different user. The setup screen does not offer it.

## 10. Questions for the deep dive

1. ~~**Who is the first user?**~~ Decided (section 9).
2. ~~**Which direction first?**~~ Decided: straight to an LLM tutor (section 9).
3. ~~**Providers**~~ Decided (section 9.1).
4. ~~**"Trained LLM"**~~ Decided (section 9).
5. ~~**Help**~~ Decided (section 9): remove the old help in 4.23.0.
6. ~~**Scope of building from text**~~ Decided (section 9): small networks first.
7. ~~**Hosted MCP**~~ Decided (section 9): local first, hosted later.
8. ~~**Relation to UnBBayes AI**~~ Decided (section 9): engine upstream.
9. ~~**Naming**~~ Decided (section 9).

All nine questions are decided. Next: the maintainers' review, then phase 0.

## 11. What gets built first

Each piece is a small pull request linked to its own issue, stacked where needed:

1. **Action layer** (phase 1): a GUI-free Java API in the core, `unbbayes.actions`. Its
   reference page, `docs/developer/action-layer.md`, comes with the code.
2. **UnBBayes MCP server** (phase 3, read and build tools): the `mcp/` prototype (#141,
   #191) gets the action layer's tools. stdio first; HTTP follows.
3. **UnBBayes Assistant** (phase 2): the tutor panel with the setup screen of
   section 9.1, answering from the docs and proposing actions the user confirms.

## Related

#138 (design), #139 / PR #141, #186 / PR #191, #357, #358, #12 (undo), #408 (release
gate), #410 and #443 (tutorial tests), #444 (this plan).

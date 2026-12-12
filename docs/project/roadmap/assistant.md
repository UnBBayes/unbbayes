<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Assistant

**Owner:** Assistant team (ships inside the desktop build).

**Who it is for.** Learners and occasional modellers who open UnBBayes and don't know where to start. (Audience only; phases and goals are feature-based since 2026-12-09.)

**Where it stands.** Shipped as a pre-release only (v4.46.66-alpha1, Dec 9): builds, checks and fixes networks in the user's window, explains, suggests tables and runs 4 lessons, EN and PT, with Ollama or a hosted model. Hidden in finals and RCs. One flaky ordering bug (#930) and an approved PR needing a rebase (#869).

**What makes it different.** Every number comes from UnBBayes and is checked, it teaches with code-checked lessons, and it runs locally for free.

## Releases

### `assistant-alpha1-launch`: Assistant alpha 1 launch (v4.46.66-alpha1)

- **Slot:** Now
- **Goal:** The published alpha 1 is announced and offered: news post (EN/PT), opt-in download entry, default download still 4.38.64, M2 closed.
- **What it gives users:** People can find and try the Assistant from the site; the default download stays stable.
- **Other prerequisites:** v4.46.66-alpha1 published (Dec 9)
- **Milestones:**
    - M1 Announce and close: [#1025](https://github.com/UnBBayes/unbbayes/issues/1025 "Launch Assistant alpha 1 (v4.46.66-alpha1): news post, download page, close M2") (closed)

### `assistant-alpha2`: Desktop next 4.4x-alpha2, Assistant alpha 2

- **Slot:** Now
- **Goal:** Deterministic evidence-card order (#930), move_node and read-only extras callable by the model, thinking setting; tagged -alpha2 on the Desktop next RC commit.
- **What it gives users:** #930 fixed; move_node and future read-only actions callable by the model; thinking on/off as a setting.
- **Comes after (soft):** `assistant-alpha1-launch`
- **Other prerequisites:** assistant-alpha1-launch; #1000 numbering; rebase of PR #869; action-layer PRs #858, #866 -> #867; Desktop next RC (core)
- **Milestones:**
    - M1 Green main: [#930](https://github.com/UnBBayes/unbbayes/issues/930 "AssistantPanel: 'Shown in your window' card can land after the answer (flaky evidenceCardOrderInTheEditor)") (closed)
    - M2 Tools and settings: [#862](https://github.com/UnBBayes/unbbayes/issues/862 "Assistant: derive READ_TOOLS/EDIT_TOOLS from Action.isReadOnly()") (closed), [#698](https://github.com/UnBBayes/unbbayes/issues/698 "Assistant: a setting to turn off model thinking (qwen3 on Ollama is 15x slower with it)") (closed), [#1053](https://github.com/UnBBayes/unbbayes/issues/1053 "Re-run the 39-task evaluation on the alpha 2 commit and record it") (closed)
    - M3 Docs and tag: [#1054](https://github.com/UnBBayes/unbbayes/issues/1054 "Refresh strategy.md, the llm-plan.md header and Known failures (point at #930)") (closed), [#1055](https://github.com/UnBBayes/unbbayes/issues/1055 "Release: alpha 2 notes, tag and a smoke check of the zip")

### `assistant-beta1`: 4.4x-beta1, Assistant beta

- **Slot:** Next, approved 2026-12-09
- **Goal:** Hosted provider and Portuguese task set graded by UnBBayes every week, against a no-tools baseline; MPE action callable by the Assistant.
- **What it gives users:** Hosted provider and Portuguese graded by UnBBayes; a no-tools baseline that measures 'grounded numbers'; MPE answers from the engine.
- **Comes after (soft):** `assistant-alpha2`
- **Other prerequisites:** assistant-alpha2; provider key for the hosted run; the Mac with Ollama; #1003 mpe/map/lpe actions (LPE plug-in)
- **Milestones:**
    - M1 Beta bar: [#444](https://github.com/UnBBayes/unbbayes/issues/444 "Plan: an LLM assistant inside UnBBayes, and UnBBayes as a tool for LLMs"), [#1056](https://github.com/UnBBayes/unbbayes/issues/1056 "Show the Assistant in -beta builds (isOffered)"), [#1457](https://github.com/UnBBayes/unbbayes/issues/1457 "Assistant: suggest_cpt says 'same arguments as set_cpt', so models pass 'source' and the call fails"), [#1458](https://github.com/UnBBayes/unbbayes/issues/1458 "Assistant: retry once when Ollama refuses a malformed tool call (error 500, XML syntax error)")
    - M2 Evaluation coverage: [#1057](https://github.com/UnBBayes/unbbayes/issues/1057 "Evaluation: run on one hosted model (Gemini first)"), [#1058](https://github.com/UnBBayes/unbbayes/issues/1058 "Evaluation: Portuguese tasks"), [#1059](https://github.com/UnBBayes/unbbayes/issues/1059 "Evaluation: grow each hands-on kind to 10 tasks"), [#1060](https://github.com/UnBBayes/unbbayes/issues/1060 "Evaluation: a no-tools baseline arm (same model, no UnBBayes tools)")
    - M3 Weekly runs and release: [#1061](https://github.com/UnBBayes/unbbayes/issues/1061 "Weekly evaluation run on the Mac with a committed report (per-kind pass rate, spread over 5 runs)"), [#1062](https://github.com/UnBBayes/unbbayes/issues/1062 "Docs: hosted-provider setup and results page (Gemini key, limits, what is sent)"), [#1063](https://github.com/UnBBayes/unbbayes/issues/1063 "Release: beta notes and tag")

### `assistant-final`: Desktop final with the Assistant on

- **Slot:** Later, approved 2026-12-09
- **Goal:** Final builds carry the Assistant with an off switch; setup screen passes a first-run test on macOS, Windows and Linux.
- **What it gives users:** Assistant in final desktop builds with an off switch; setup screen tested on three OSes; smaller AssistantPanel.
- **Comes after (soft):** `assistant-beta1`
- **Other prerequisites:** assistant-beta1; core release; plug-in release gate (#916); maintainers' review (#445) or waiver
- **Milestones:**
    - M1 On with a switch: [#1065](https://github.com/UnBBayes/unbbayes/issues/1065 "Show the Assistant in final releases, with an off switch"), [#1066](https://github.com/UnBBayes/unbbayes/issues/1066 "Test: first run on clean macOS, Windows and Linux without Ollama"), [#1067](https://github.com/UnBBayes/unbbayes/issues/1067 "Split AssistantPanel (1,871 lines) where #930 showed the risk")
    - M2 Docs and release: [#1068](https://github.com/UnBBayes/unbbayes/issues/1068 "Docs: Portuguese screenshots for the Assistant guide and tutorial"), [#1069](https://github.com/UnBBayes/unbbayes/issues/1069 "Release Desktop final with the Assistant on: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `assistant-learn`: Learn with a guide

- **Slot:** Later, approved 2026-12-09
- **Goal:** The Assistant takes a CSV to a checked network through the learning actions, with user-approved arc priors.
- **What it gives users:** CSV to checked network through the Assistant, graded on held-out log-likelihood.
- **Must ship first (hard):** `learning-1.19.16` (the guide drives the learning actions)
- **Comes after (soft):** `assistant-final`
- **Other prerequisites:** Learning 1.19.16 (learning as actions); assistant-final
- **Milestones:**
    - M1 Design and tools: [#1070](https://github.com/UnBBayes/unbbayes/issues/1070 "Design: guided learn-from-data flow (data check, algorithm choice, arc review)"), [#1071](https://github.com/UnBBayes/unbbayes/issues/1071 "Assistant: learning tools from the learning actions (load data, learn structure, fit tables)")
    - M2 Measure and teach: [#1072](https://github.com/UnBBayes/unbbayes/issues/1072 "Evaluation: learn-from-CSV task kind graded on held-out log-likelihood"), [#1073](https://github.com/UnBBayes/unbbayes/issues/1073 "Lesson: learn a network from data, EN and PT"), [#1074](https://github.com/UnBBayes/unbbayes/issues/1074 "Assistant: propose arcs from domain knowledge as priors for learning, user approves each"), [#1075](https://github.com/UnBBayes/unbbayes/issues/1075 "Release Learn with a guide: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `assistant-web`: Web assistant panel

- **Slot:** Later, approved 2026-12-09
- **Goal:** Same tools and prompts drive a network in the web studio over MCP, no install.
- **What it gives users:** Same tools and prompts in the browser over MCP, sharing the evaluation; may make #718 moot.
- **Must ship first (hard):** `web-1.4.0` (the assistant panel lives in the web agents release)
- **Comes after (soft):** `assistant-learn`
- **Other prerequisites:** Web 1.0 (#974); web-v1.2.0; MCP over HTTP (#851)
- **Milestones:**
    - M1 Design: [#1076](https://github.com/UnBBayes/unbbayes/issues/1076 "Design: web assistant panel (engine on server or browser, keys, privacy, one prompt)")
    - M2 Shared evaluation: [#1077](https://github.com/UnBBayes/unbbayes/issues/1077 "Evaluation: run the task set through MCP over HTTP (#851)"), [#1078](https://github.com/UnBBayes/unbbayes/issues/1078 "Release Web assistant panel: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

## Not planned

- Fine-tuning a model until the evaluation shows a gap
- Rebuilding the chat view (#718)
- A hosted UnBBayes model or shipped keys
- Telemetry without opt-in
- MEBN, OOBN and influence diagrams in show-in-window before phase 3
- UnBBayes as a tool for other LLMs (MCP project)
- Model-graded CI on every PR
- Moved out 2026-12-09: 'Report a problem' link (existed only to collect outside feedback)
- Moved out 2026-12-09: small user study with 5 learners (depends on people trying it; LessonTest stays as the teaching check)
- Moved out 2026-12-09: news post and site page for the Assistant (outreach; the user guide page stays as release hygiene)
- Moved out 2026-12-09: download and outside-issue counts (adoption metrics, dropped)

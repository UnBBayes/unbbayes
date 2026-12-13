# How learning reaches the MCP tools

**Status:** In review (for the TL) · **Issue:** #1007 (input to mcp-1.2.0: learning tools) ·
**Updated:** 2026-12-13

## Problem

mcp-1.2.0 plans three tools: `load_data`, `learn_network` and `fit_cpts` (agents combine a modelled
structure with data for the numbers; see `mcp-server.md`, way (b) and (c)). Learning is not in the
core. It is the Learning plug-in, `modules/unbbayes.learning`, and the MCP server depends on the core
only. Before anyone writes a tool, the layering has to be decided, because it changes how the MCP jar
is published, how a tool is limited in time, and what a remote client may read.

## Facts (origin/main, 2026-12-13)

- `modules/unbbayes.learning` is its own Maven module (artifact `unbbayes.learning`,
  1.14.11-SNAPSHOT). It depends on the core; the core does not depend on it.
- `mcp/pom.xml` depends on `org.unbbayes:unbbayes` only. Nothing in `mcp/` uses learning code.
- The headless pieces exist: `ParameterFitter` (Dirichlet prior, EM; cap of 200 iterations and
  tolerance 1e-5), `bench/Dataset` (names, states, int rows), and the structure learners `K2`,
  `HillClimbing`, `CL`, `CBLA`, `B`. The learning API tutorial runs them without a window.
  The learners sit in the same package as Swing controllers and windows.
- The core's action layer already has `set_cpt_from_counts`, so *fit from counts the caller supplies*
  works today. What is missing is reading rows and searching for structure.
- No learner has a cancel hook. Only `ParameterFitter` has an iteration cap.
- The MCP server runs each call on a worker with `--timeout-seconds` (default 30). On a timeout it
  closes the network, abandons the thread, and **refuses every call until that thread ends**
  (`McpTools.run`). Inference ignores interrupts, and so do the learners.
- Maven Central gets the core and the MCP module (`maven-central.md`). The Learning module is not
  published there (#1473, #1657).

## Goals and non-goals

- **Goals:** a layering for the three tools that keeps the MCP jar publishable; a time limit a
  runaway learner cannot defeat; a data-reading rule as strict as the network-reading rule.
- **Non-goals:** the tool schemas (the 1.2.0 issues), the choice of default learner (the benchmark
  and #1083 decide), the Learning dialog (`learning-dialog.md`).

## Design

```mermaid
flowchart LR
    Client -->|load_data, learn_network, fit_cpts| MCP[unbbayes-mcp]
    MCP -->|always| Core[unbbayes core: action layer]
    MCP -.->|if on the classpath| Learn[unbbayes.learning: headless learners]
    Learn --> Core
```

The tools stay thin, like the others: each is one action in the core's action layer, which the MCP
server, the Assistant and the web backend share. The learners are reached through a small interface
in the core (`DataLearner`: rows in, network and report out) that the Learning module implements and
the server finds with `ServiceLoader`. The core never imports the Learning module.

## Key decisions

- **D1. Dependency runs MCP → core ← Learning, joined by `ServiceLoader`.** Neither jar names the
  other at compile time, so the MCP jar's dependency tree stays the core's.
- **D2. `load_data`, `learn_network` and `fit_cpts` register only when a learner is found.** Without
  it the tools list is the 1.1 list, and `describe` tells the client why. No half-working tool.
- **D3. Learning runs in a separate worker with its own limit** (`--learn-timeout-seconds`, default
  120), apart from the 30 s limit of the other calls. On a timeout the data set and the half-built
  result are dropped, but the server is **not** locked as it is for an inference thread: the learner
  runs on a daemon thread, and the call fails with `timeout` plus a hint (fewer rows or variables, a
  variable order for K2). A cancel flag in `HillClimbing` and `K2` is a core change filed
  separately; until it exists, at most one learning call runs at a time, so an abandoned one can
  waste CPU but not memory without bound.
- **D4. Data comes from the allowed folders only,** by the same path check as `open_network`
  (`path_not_allowed`), with `--max-data-mb` (default 20), `--max-rows` and `--max-variables`
  limits. Error text never quotes a row or a file's content.
- **D5. Headless is a test, not a hope.** A test runs the three tools with
  `java.awt.headless=true` and fails if any Swing class loads.
- **D6. Learning is publishable later.** Publishing `unbbayes.learning` to Central is a separate
  step and does not block D1–D5.

| Option for packaging | For | Against |
|---|---|---|
| **A. Compile dependency on the Learning module** | simplest code | MCP can't publish to Central until Learning (and its jars) is there; pulls Swing classes into every MCP user |
| **B. `ServiceLoader`, Learning optional (chosen)** | MCP publishes on time; users who want learning add one jar | two jars to explain; tools appear only with the jar |
| **C. Move the headless learners into the core** | one jar, no loader | a large move in the core for one consumer; the learners need un-tangling from the windows first |

## Failure modes and tests

- No learner on the classpath: the tools are absent and `tools/list` says so (test).
- A path outside the allowed folders, a file over the size limit, a symlink out of the folder: all
  refused with `path_not_allowed` or `too_large` (tests).
- A learner that runs past the limit: the call fails with `timeout`, the next call works (test with a
  stub learner that sleeps).
- A malformed or ragged data file: a plain error naming the line number, not the line (test).

## Open questions for the TL

1. D2/D6: is "learning is an optional jar" acceptable for the 1.2.0 goal ("from every package"), or
   should the release wait for option C?
2. D3: two limits (30 s and 120 s), or one flag for all calls?
3. May the cancel flag in `HillClimbing` and `K2` go in as a core change before 1.2.0?

## Follow-ups (not in this issue)

Tool schemas and tests per tool (the 1.2.0 issues), the `DataLearner` interface and its loader, the
cancel flag, and publishing the Learning module.

# How learning reaches the MCP tools

**Status:** Approved by the TL (2026-12-13) · **Issue:** #1007 (input to mcp-1.2.0: learning tools) ·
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
  it `tools/list` is the 1.1 list, and the server's start-up instructions (the text a client reads
  at `initialize`) say that learning is not installed and how to add the Learning jar. `tools/list`
  itself only lacks the tools; it carries no reason. No half-working tool.
- **D3. Learning runs in a separate worker with its own limit** (`--learn-timeout-seconds`, default
  120), apart from the 30 s limit of the other calls. On a timeout the data set and the half-built
  result are dropped, but the server is **not** locked as it is for an inference thread: the learner
  runs on a daemon thread, and the call fails with `timeout` plus a hint (fewer rows or variables, a
  variable order for K2). A cancel flag in `HillClimbing` and `K2` is a core change filed
  separately. Until it exists, **at most one learning call runs at a time, and a new one is refused
  (`busy`) while an abandoned learner is still running**, so there is never more than one abandoned
  data set. **Memory bound:** the data set an abandoned thread keeps is limited by D4 before the
  learner starts: at most `--max-data-cells` (default 20,000,000) cells, each a reference to its value's
  text, plus the learner's own counts, which `--max-clique-entries` and the
  size of the CPTs bound (the same limits as inference). It is freed when the thread ends; a learner
  that never ends keeps that one data set until the process stops, and the server says so on stderr.
- **D4. Data comes from the allowed folders only,** by the same path check as `open_network`
  (`path_not_allowed`), with these limits: `--max-data-file-mb` (default 64), `--max-data-rows`
  (100,000) and `--max-data-cells` (20,000,000, all data sets of one network together). A data set has
  at most 200 columns, the core's fixed limit. Error text never quotes a row or a file's content.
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

- No learner on the classpath: the tools are absent from `tools/list` and the start-up instructions say why (test).
- A path outside the allowed folders, a file over the size limit, a symlink out of the folder: all
  refused with `path_not_allowed` or `too_large` (tests).
- A learner that runs past the limit: the call fails with `timeout`; another learning call is
  refused with `busy` until the abandoned one ends, other tools keep working (test with a stub
  learner that sleeps).
- A data set over `--max-data-rows` or `--max-data-cells`: refused before the learner starts (test).
- A malformed or ragged data file: a plain error naming the line number, not the line (test).

## Decisions of the TL (2026-12-13, on the PR)

1. **Option B is accepted for 1.2.0; the release does not wait for C.** "From every package" means
   every package we ship: the desktop extension, the npm/npx launcher and the container image
   bundle the Learning jar, so learning tools appear there out of the box. Only Maven-library users
   add the jar themselves, and the README says so. C (the learners in the core) stays a 2.x idea.
   **Built (#1008):** the five zips and the desktop extension have the published plug-in as `lib/unbbayes.learning.jar`. The
   manifest of `unbbayes-mcp.jar` names that file in its `Class-Path`, and Java ignores the entry where the file is missing,
   as it is for Maven users. The core's plug-in folder (`lib/plugins`) isn't used. There is no npm launcher or container
   image yet; one that is made later must call `tools/release/mcp/add-learning.sh` too.
2. **Two limits:** 30 s for inference and `--learn-timeout-seconds` (default 120) for learning.
   **Built (#736):** the learning limit is the session's, and the learner stops at it with the action's own
   `timeout`. The server's limit for such a call is `--timeout-seconds` plus `--learn-timeout-seconds` for each
   learning step (a `batch` may hold several `fit_cpts`), so it always comes after the action's.
3. **The cancel flag in `HillClimbing` and `K2` is a core change before 1.2.0,** filed for the core's
   active release, with a test that a cancelled search returns within one iteration and frees its
   data. Once it lands, the "one learning call at a time" rule goes or becomes a configurable limit.
   **Landed (#1687):** `HillClimbing` and `K2` take a `CancelFlag` (or stop when their thread is interrupted); they check before every score, throw `LearningCancelledException`, and put every parent list back as it was, so no half-learned network is returned. It ships with the next Learning release.

## load_data's arguments (#1088, #1089)

`load_data` takes inline data (`columns` and `rows`, #1088) or a file (`path`, #1089): **exactly one of
`rows` or `path`**, and `columns` only with `rows` (a file's first line names its columns). `path` goes
through the same `path_not_allowed` check as `open_network`. The core reads the file itself, with the
Commons CSV it already ships, so no learner method is needed: a `.csv` file is RFC 4180 with a header
row; any other file is the learning text format (names, then one case per line, tabs or spaces, `%`
comments), which covers the examples' `Chest_Clinic.txt`. A file is UTF-8 (a byte-order mark is
skipped) and at most `setMaxDataFileBytes` (64 MiB); the row and column limits are checked while it is
read. `missing` lists more values that mean missing (such as `-99` or `NA`), for both forms. Errors are
typed: `path_not_allowed`, `io_error` (no such file), `too_large`, and `invalid_arguments` naming the
line (never a value) for a row with the wrong number of values, an open quote, an empty file or
non-UTF-8 text. An unknown argument is refused by name. All data sets of a session together stay under
a cell limit (`setMaxDataCells`), and loading under an existing name replaces that data set.

## Follow-ups (not in this issue)

Tool schemas and tests per tool (the 1.2.0 issues), the `DataLearner` interface and its loader, the
cancel flag, and publishing the Learning module.

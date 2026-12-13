# The agent team

UnBBayes is maintained by a small team of people working with AI agents. This page says who
does what, how changes get merged, and how we measure whether it's working. It is a pilot
(issue #529); expect it to change.

Agents follow [AGENTS.md](https://github.com/UnBBayes/unbbayes/blob/main/AGENTS.md). Role
definitions live in
[`.claude/agents/`](https://github.com/UnBBayes/unbbayes/tree/main/.claude/agents).

## Roles

| Role | Runs as | Does | Hands off to |
|---|---|---|---|
| **Coordinator** | The scheduled "review and merge" and "digest" tasks, plus the Claude Code Project coordinator for planning | Merges what the gates allow, writes the daily digest on #590, plans the next work | everyone |
| **Hunter** | A scheduled cloud task, nightly | Looks for bugs in one area and proves each with a failing test | triager |
| **Triager** | Runs right after the hunter | Reruns the tests, drops false positives and duplicates, files the best findings (at most 3) as `bot-found` issues | implementers |
| **Implementer** | The "implement" task, up to 3 in parallel per run, each on its own branch | Fixes one issue in one small PR | reviewer |
| **Reviewer** | The "review and merge" task, or a run started on demand when a PR is ready | Reviews every PR and sets its gate | coordinator or Uber TL |
| **Uber TL** | The same task, hourly or on demand, for PRs labelled `gate:tl` | Reviews big or risky changes and designs: approve, request changes, or escalate | coordinator or Rommel |
| **Research scientist** | On request, for Research Corner PRs (algorithm notes and performance studies) | Reviews the note for correctness, faithfulness to the code and teaching value, and posts APPROVE, REVISE or REJECT. Docs only. It does not take part in the PR gates | the note's author |
| **Mac session** | Claude Code on Rommel's computer, with him | Pairing with Rommel, macOS-specific checks, and what the cloud can't do (GitHub releases, repository settings) | — |

Each run starts fresh from the role file and the repository. No agent carries memory between
runs: what matters is written in GitHub (issues, PRs, labels) and in the docs.

An agent never reviews its own work. The reviewer and the Uber TL are always separate runs from
the PR's author.

## Schedule

The roles run as scheduled tasks in Claude Code on the web. Each run is a fresh cloud session
with no personal credentials. Times are US Pacific (America/Los_Angeles); the day ends with the
digest at 18:07, and the hours will be extended towards 24/7 once the numbers support it.

| Task | When (Pacific) | Does |
|---|---|---|
| Hunt | Daily, 00:13 | The hunter takes the next area in rotation, and the triager checks its findings |
| Implement | 01:43 and 13:43 | Up to 3 implementers in parallel, each on the oldest open `agent-ready` issue that is not claimed or owned by `claude-mac` |
| Review and merge | Every 3 hours at :23 (00:23, 03:23, 09:23, 12:23, 15:23, 18:23) | The reviewer (Sonnet) reviews PRs with new commits since their last verdict, and the Uber TL (Opus) reviews only `gate:tl` PRs. Then it merges what the gates allow, except PRs owned by `claude-mac`, which the Mac merges |
| Digest | Daily, 18:07 | The coordinator posts the day's summary on #590, with the weekly metrics on Mondays |

No run starts between 06:00 and 09:00 Pacific, when scheduled runs are often delayed.

### Keeping token use down

- **One live run per kind.** The first step of every scheduled run is a lock: a comment
  `Run lock <kind> <UTC time>` on #590. If one younger than 2 hours exists, the run exits at
  once; otherwise it posts one and deletes it when it ends. This stops runs that restart
  together after a usage limit from duplicating each other's work.
- **Skip what has not changed.** The review run skips PRs whose head commit is unchanged since
  their latest verdict. The implement run exits before reading anything when no `agent-ready`
  issue is free.
- **One reviewer per PR.** The reviewer reviews each PR once per head commit, with no second
  pass. The Uber TL (Opus) runs only on `gate:tl` PRs. Every other subagent uses Sonnet.
- **Threads end with their PR.** A project thread is resolved once its PRs have merged, and it
  doesn't report merges made by other sessions.

### Hand-offs happen now

An agent whose step is done starts or messages the next agent straight away (AGENTS.md rule 13):
the worker that owns a PR when a review asks for changes, the workers of stacked PRs when the PR
under them merges, and the review run when a PR is ready (below). Schedules are a fallback for
when nobody is there to hand off, not a queue to wait in. Each hand-off leaves a comment on the
PR or issue, and the agent that receives it still acts only within its own role and ownership.

### Review on demand

The scheduled slot is the fallback, not the only way in (AGENTS.md rule 11). As soon as a PR is
ready (CI green, body complete with `## Revisit`, nothing left to push), its author or the
session coordinating it may start the "review and merge" task right away instead of waiting
for the next slot. The run is the same as a scheduled one: a fresh cloud session in which the
reviewer reviews new or updated PRs and the Uber TL reviews the `gate:tl` ones, so the author
never reviews its own work.

- Post a comment on the PR first: `Review run requested — <session>` (e.g. `mac`, `cloud`).
- Don't start a run while one is already going, or within 15 minutes of the next scheduled slot.
- If several PRs become ready around the same time, wait until they are all ready and start one
  run for all of them.
- Merging still follows the gates, and the Mac still merges PRs owned by `claude-mac`: a review
  run started on demand doesn't change who may merge.
- The 06:00–09:00 Pacific quiet window applies only to the schedule: an on-demand run may start
  then, but expect it to be slow.

The hunt rotates through these areas, one per night: inference (junction tree), file I/O
(`.net` and `.xmlbif`), then evidence and propagation edge cases. Plug-in modules join after
phase 1.

## Gates

Every PR gets one gate label from the reviewer:

| Gate | For | Merges when |
|---|---|---|
| `gate:auto` | Docs, new tests, and fixes contained in one module or one class, with a test | CI is green and the reviewer approves |
| `gate:tl` | Core behaviour or API, changes across modules, large refactors, designs, changed test expectations, build files, CI workflows | The Uber TL approves (the label then becomes `gate:auto`) |
| `gate:rommel` | Major direction changes: a new product direction, the LLM plan, this team process | Rommel decides |

Merging is automatic within these gates. Rommel reads the daily digest, reviews what was
merged, and asks for adjustments afterwards.

Some things are never automatic, whatever the gate: deleting, skipping or weakening a test;
publishing a release; anything sent outside the repository (emails, announcements); changing
SVN.

## Labels

- **Who:** `claude-cloud` and `claude-mac` mark which session owns an issue or PR. A session
  never touches the other's items.
- **Status:** `status:claimed` (an agent is working on it), `status:in-review`,
  `status:blocked`.
- **Role:** `role:hunter`, `role:triager`, `role:implementer`, `role:reviewer`,
  `role:uber-tl`.
- **Gate:** `gate:auto`, `gate:tl`, `gate:rommel`.
- **Kind:** `bot-found` means found by an agent and backed by a failing test. `agent-ready`
  means clear enough for an implementer to pick up.

Every agent PR body has a line `Agent-Role: <role>`, so work can be counted per role.

### Good first issues

`good first issue` marks a small, standalone issue kept for new human contributors (growth
plan, move 7; #1312). The aim is 3–5 open per team per release, and at least 15 open before
the launch post. Each one has:

- **Done when:** a checkable result, such as a test that passes or a page that shows the
  fix;
- **Where to look:** the files or classes involved, so a newcomer knows where to start;
- **Mentor note:** the team that mentors it (it answers on the issue), and one hint on the
  approach without the answer;
- **Size:** a few hours to two days, touching one module, with no design decision left open.

How it works:

- **Who tags them:** each team's reviewer, a few per release, either by filing new issues with
  the "Good first issue" form (`.github/ISSUE_TEMPLATE/good-first-issue.yml`) or by adding the
  label and the three sections to an existing issue. Small `bot-found` bugs and missing
  tests or translations are good candidates.
- **Agents don't take them.** An implementer never claims a `good first issue`, even if it is
  also `agent-ready`, and doesn't list it in a release's `issues`. A team that needs the fix
  sooner removes the label first, with a comment saying why.
- **When a newcomer asks for one,** the mentor team replies on the issue within its next
  round and reviews the PR like any other, explaining requested changes more fully.
- **Counting:** the org dashboard shows the number open, per team and in total.

### Claiming an issue

A comment alone is not a claim: on 2026-12-04 two implementers took #517 within 14 seconds
(PRs #609 and #610). Before starting an issue, an implementer does this:

1. Add the `status:claimed` label and your session label (`claude-cloud` or `claude-mac`),
   then post a comment `Claiming #N — <session>`.
2. Re-read the issue. If another claim comment landed first, the earliest comment wins. The
   later agent leaves the labels alone (they belong to the issue, and the winner needs them),
   replies "Backing off, #N claimed earlier" or deletes its own claim comment, and picks
   another issue.
3. Keep `status:claimed` until the PR that closes the issue merges or is closed. Remove it at
   once if you release the claim. While the PR is open the issue carries both `status:claimed`
   and `status:in-review`, so the implement job keeps skipping it.

Never claim an issue that already has `status:claimed`. Never claim a `good first issue` either: it is kept for
new contributors (see [Good first issues](#good-first-issues)). The Spring Boot REST server module
(`modules/unbbayes.server.springframework.boot`) stays off-limits, so its issues are not
claimed either.

## Known failures

These fail or flake on `main` for reasons unrelated to most changes. Don't "fix" them by changing
the test, and don't count them against a PR.

| Where | What | Tracked in |
|---|---|---|
| MarkovEngine | `testGetLinkStrengthComplexityAll` compares millisecond timings and fails on one clock tick | #882 |

Each one should get its own issue. Until then, this list is the quarantine. Take a row out
when its fix merges: `AssistantPanelTest.evidenceCardOrderInTheEditor` (#870, a duplicate of
#930) was fixed by PR #1360, and a failure there now is a real one.

## Measuring it

`tools/agent-metrics/agent_metrics.py` prints a weekly table from GitHub:
- merged PRs per role;
- time from opening a PR to merging it;
- reverts;
- reviewer and Uber TL verdicts;
- `bot-found` issues opened and fixed;
- failed Build runs on `main`.

Some numbers are kept by hand because GitHub can't show them:
- Rommel's review time per PR;
- bugs that people found after a merge.

The baseline is the week before the pilot, 2026-11-27 to 2026-12-04, when two Claude Code
sessions worked without these roles:

| Metric | Baseline |
|---|---|
| PRs merged | 152 |
| Hours from opening to merging (median / p90) | 7.6 / 11.4 |
| Reverts merged | 0 |
| Build runs on `main` that failed | 11 of 151 |

## The pilot

**Phase 1, two weeks:**
- **The hunter, on the core:** inference and file I/O, which have good oracles (brute-force
  enumeration, round trips).
- **The triager.**
- **The reviewer, on every PR.**
- **The Uber TL, on `gate:tl` PRs.**

The phase is judged by four checks:
- At least half of the hunter's findings are real bugs after triage.
- No more `main` builds fail than in the baseline.
- No merged change has to be reverted.
- Rommel agrees with most of the Uber TL's verdicts.

New roles, such as an architect, a product agent, or hunters for every module, are added one at a
time, and only when the numbers show a need for them.

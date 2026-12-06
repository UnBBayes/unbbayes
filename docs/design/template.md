# Design doc template

Copy this page to `docs/design/<name>.md` and add it to the nav under **Design**. Keep
the doc short: a contributor should be able to read it in ten minutes.

---

# Title

**Status:** Draft · In review · Approved · Superseded by … — **Issue:** #… —
**Updated:** YYYY-MM-DD

## Problem

What is missing or broken today, and why it matters now. Link the issues.

## Goals and non-goals

- **Goals:** what this must achieve, stated so that you could check them.
- **Non-goals:** what is deliberately left out, and why.

## Design

One diagram and a few paragraphs: the parts, what each part owns, and how they talk to
each other.

```mermaid
flowchart LR
    Client --> Service --> Store[(Database)]
```

## Key decisions

One line per decision, with its reason:

- **D1. Decision.** Reason.

For the big decisions only, add a short table of the alternatives:

| Option | For | Against |
|---|---|---|
| **Chosen** | | |
| Alternative | | |

## Risks and open questions

- **Risk:** what could go wrong, and what reduces it.
- **Question:** what is still undecided, and who decides it.

## Plan

The phases, each with a check that says when it is done.

| Phase | Builds | Done when |
|---|---|---|
| 1 | | |

# UnBBayes modernization strategy

**Status:** Draft — **Issues:** #408, #444, #525 — **Updated:** 2026-12-04

## Where we are

- **UnBBayes today** is a mature Java Swing desktop app with about 40 plug-in modules:
  Bayesian networks, influence diagrams, MEBN/PR-OWL, learning and sampling.
- **GitHub is now its official home.** The SVN history has been imported and the
  SourceForge tickets migrated.
- **The first GitHub release, 4.23.0, has a gate (#408):** every plug-in must build, load
  from its ZIP and have a tutorial checked by a test.

## Where we are going

```mermaid
flowchart TB
    D[Desktop app] --> A[UnBBayes Assistant<br/>LLM tutor panel]
    D --> L
    A --> L
    X[External LLM clients] --> M[MCP server] --> L
    W[Web app] --> S[Web service] --> L
    S --> M
    L[Action layer<br/>unbbayes.actions] --> C[Core engine]
```

| Piece | Issue / PR | State |
|---|---|---|
| Action layer: validated, undoable actions with JSON schemas | #486 / PR #495 | Open PR |
| MCP server: the actions as tools for LLMs | #487 / PR #497 | Open PR |
| UnBBayes Assistant: a tutor panel in the desktop app | #488, #489 / PRs #499, #508 | Open PRs |
| Web platform: a collaborative, AI-native web version | #525 / PR #526 | [Design](web-platform.md) in review |

The source for the first three pieces is the LLM plan (#444, PR #445). It is not merged
yet.

## Principles

1. **One action layer.** Every interface changes networks through `unbbayes.actions`, so a
   feature is added once and every interface gets it.
2. **Numbers come from inference only.** An LLM never states a probability it did not get
   from the engine.
3. **People accept what agents propose.**
4. **The engine lives in this repository** (#444 decision 8).
5. **The desktop app stays.** The web app is an addition, and the file formats keep the
   two interchangeable.
6. **Small, tested steps.** Each step is a pull request linked to an issue.

## Order

**Release gate (#408)** → **action layer** → **MCP server** and **assistant** → **web
platform** (whose phase 1 could also serve as the hosted MCP endpoint).

- **The action layer is the critical path**, because all four interfaces depend on it.
- **The MCP server and the assistant come before the web app.** They are smaller, and they
  test the action layer with real users before the largest piece depends on it.

## What we will not do

- **Rewrite the engine in another language.** MEBN exists only here, and the engine has
  20 years of testing behind it.
- **Replace the desktop app.**
- **Add features outside the action layer.**

## Open questions

1. Does web phase 1 replace the separate plan for a hosted MCP endpoint (#444 decision 7)?
2. Who hosts the public services, and who pays for them?
3. What happens to the existing Spring Boot server module? That is Shou's decision.

# Research Corner

Longer notes about how UnBBayes works and why. They sit between the reference pages (what the code
does) and the design docs (what we plan to build): each note explains something that already
exists, in depth, with the evidence behind it. Some may later grow into papers.

There are five series.

| Series | Each note covers | Reviewed by |
|---|---|---|
| **[Design deep dives](#design-deep-dives)** | One key design decision in the core or a plug-in: what we built, why, the alternatives, the trade-offs, and what we would improve | The Uber TL persona ([`uber-tl`](https://github.com/UnBBayes/unbbayes/blob/main/.claude/agents/uber-tl.md)) |
| **[Algorithm notes](#algorithm-notes)** | One algorithm, from theory to code: the method, a worked example, then how UnBBayes implements it, class by class | The research scientist persona ([`research-scientist`](https://github.com/UnBBayes/unbbayes/blob/main/.claude/agents/research-scientist.md)) |
| **[Performance studies](#performance-studies)** | Where an algorithm spends its time, measured, and which optimisations (threads, SIMD, GPU) are worth building | Both |
| **[Evaluation notes](#evaluation-notes)** | One finding from an evaluation of UnBBayes or of tools around it (such as LLMs calling the MCP server): the set-up, the numbers with the run that produced them, what they mean and their limits | The research scientist persona |
| **[Strategy notes](#strategy-notes)** | A question about where UnBBayes should go: the landscape, the evidence, and a ranked list of interventions, each with its size and an adoption metric | The research scientist persona |

Notes are announced in the weekly news, in a *Research Corner* section with a short summary.
The whole series is tracked in [#804](https://github.com/UnBBayes/unbbayes/issues/804).

## Design deep dives

| Note | Status | Issue |
|---|---|---|
| [The action layer](design/action-layer.md) | Reviewed | [#806](https://github.com/UnBBayes/unbbayes/issues/806) |

## Algorithm notes

| Note | Status | Issue |
|---|---|---|
| [The junction tree, from theory to code](algorithms/junction-tree.md) | Reviewed | [#805](https://github.com/UnBBayes/unbbayes/issues/805) |
| [Dynamic Bayesian networks: the theory, other tools, and what UnBBayes should build](algorithms/dynamic-bayesian-networks.md) | Reviewed | [#289](https://github.com/UnBBayes/unbbayes/issues/289) |
| [Building the situation-specific Bayesian network from an MTheory](algorithms/ssbn-construction.md) | Draft | [#2558](https://github.com/UnBBayes/unbbayes/issues/2558) |

## Performance studies

| Note | Status | Issue |
|---|---|---|
| [Where inference spends its time, and what a GPU would buy](performance/inference-performance.md) | Reviewed | [#807](https://github.com/UnBBayes/unbbayes/issues/807) |
| [How large situation-specific networks get, and what makes them slow](performance/ssbn-scale.md) | Draft | [#1218](https://github.com/UnBBayes/unbbayes/issues/1218) |

## Evaluation notes

| Note | Status | Issue |
|---|---|---|
| [Language models recall Asia: memorization in LLM tests on classic BNs](evaluation/llm-memorization.md) | Reviewed | [#1318](https://github.com/UnBBayes/unbbayes/issues/1318) |
| [Bounded discretization: are interval rows sound, and narrow enough?](evaluation/bounded-discretization.md) | Draft | [#2603](https://github.com/UnBBayes/unbbayes/issues/2603) |
| [Huge MEBN tables: can a formula take their place?](evaluation/mebn-summary-nodes.md) | Decided | [#4453](https://github.com/UnBBayes/unbbayes/issues/4453) |

## Strategy notes

| Note | Status | Issue |
|---|---|---|
| [What would make MEBN and PR-OWL 2 widely used](strategy/mebn-adoption.md) | Reviewed | [#1184](https://github.com/UnBBayes/unbbayes/issues/1184) |
| [MEBN structure learning: a go or no-go for 2027](strategy/mebn-structure-learning.md) | Decided | [#1217](https://github.com/UnBBayes/unbbayes/issues/1217) |
| [Public ontologies for example MEBN and PR-OWL 2 models](strategy/mebn-example-ontologies.md) | Reviewed | [#1517](https://github.com/UnBBayes/unbbayes/issues/1517) |

## How a note is written

1. **Issue first**, linked to #804, claimed like any other work.
2. **Copy a template:** [design deep dive](template-design.md) or [algorithm note](template-algorithm.md).
   A performance study follows the algorithm template, with *Measurements* in place of the worked example.
3. **Every number is reproduced.** A probability, a timing or a count in a note comes from a run
   whose command or test is named in the note. Claims about other tools or papers carry a citation.
4. **Show, then tell.** Design deep dives carry class, sequence and component diagrams (Mermaid)
   and name the design patterns they follow; algorithm notes draw each step's structures and take
   each core step from the math to pseudocode to a short excerpt of the real code.
5. **Every code reference is a link** to a file on `main`, so a note can be checked against the code
   and goes stale visibly when the code moves.
6. **Review.** The persona for the series reviews the pull request; its findings and the author's
   answers stay in the PR. A note is *Reviewed* once the persona approves, *Published* once it is in
   a news post.
7. **Change log.** A note that changes after publication says so at the end, with the date and reason.

## Status

- **Draft:** written, not reviewed.
- **Reviewed:** the persona approved it.
- **Published:** announced in the weekly news.
- **Paper candidate:** the reviewer thinks it could become a paper; the note lists what is missing.

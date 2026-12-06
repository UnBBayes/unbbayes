# Template: design deep dive

Copy to `docs/research/design/<name>.md`. Aim for 20–30 minutes of reading. A design deep dive
explains a decision that is already in the code; to propose something new, write a
[design doc](../design/template.md) instead.

---

# Title

**Status:** Draft · Reviewed · Published — **Issue:** #… — **Updated:** YYYY-MM-DD —
**Code:** links to the main classes

## Summary

Five lines: the problem, the decision, the main trade-off, and the one improvement we would make first.

## Context

What the system had to do, and the constraints at the time (Java version, team, users, history).
Say which decisions were made when, and by whom if public (for example, the 2008 plug-in framework).

## The design

One diagram (Mermaid) and the parts: what each part owns and how they talk. Then a walk through
one real request, end to end, with the classes it passes through.

## Key decisions

For each decision: what we chose, the alternatives we had, why we chose this one, and what it cost.

| Option | For | Against |
|---|---|---|
| **Chosen** | | |
| Alternative | | |

## Trade-offs in practice

What the decisions cost today, with evidence: issues, bugs, measurements, lines of code, things that
are hard to change. Separate facts (linked) from opinions (marked).

## How others do it

Two or three comparable tools or systems, cited, and what we can learn from them.

## Improvements

Ranked. For each: the change, what it would fix, its cost and risk, and how we would know it worked
(the metric and the check). Link an issue when one exists.

## Questions for discussion

Three to five open questions a reader could argue either way.

## References

# Template: algorithm note

Copy to `docs/research/algorithms/<name>.md`. A reader who knows basic probability should finish
the note able to explain the algorithm and to find their way in the code that implements it.

---

# Title

**Status:** Draft · Reviewed · Published — **Issue:** #… — **Updated:** YYYY-MM-DD —
**Code:** links to the main classes

## Summary

What the algorithm computes, when to use it, its cost, and where it lives in UnBBayes.

## Origin

The paper or papers that introduced the algorithm: authors, year, venue, DOI. Add one paragraph on
the problem they set out to solve and what was new then. Name later papers that changed the method
in ways UnBBayes follows.

## What UnBBayes implements

The variant in the code, in a few lines, with links to the main classes on `main`. Say which
module or plug-in holds it, how a user reaches it (menu, text mode, the action layer, the MCP
server), and since which version, if that is known.

## How it differs from the paper

A table: one row for each step where the code departs from the paper. The columns are the paper,
the code, why it differs (if known), and how the difference was found: *run* (reproduced) or
*reading* (seen in the code only). Name any limits the paper doesn't have, such as node types or
sizes.

## State of the art

What has happened since: better variants, other algorithms for the same problem, and what other
tools use today. Give each source with its date. Then a line on where UnBBayes stands: behind,
level, or ahead, and on what evidence.

## Open questions

Questions this algorithm leaves open, in UnBBayes or in the field, that a contributor or a
researcher could take up. For each, say how it could be tested and what result would settle it.
Link an issue where one exists.

## The problem

The question the algorithm answers, stated formally, with the notation used in the rest of the note.

## The theory

The method, step by step, with the key results (correctness, complexity) and their sources. Prefer a
picture and a small example to a long derivation; cite the textbook or paper for the proofs.

**Show it.** Every step that changes a structure gets a picture of the structure before and after
(Mermaid graphs, or a small table of a potential before and after an operation). A reader should be
able to follow the algorithm from the pictures alone.

**Math → pseudocode → code.** For each core step, three short blocks in sequence:

1. **The math:** the definition or update rule, in LaTeX (`$$ … $$`; the docs site renders it with
   MathJax, and GitHub renders it too).
2. **Pseudocode:** the textbook algorithm in a few lines, with the same names as the math.
3. **The code:** a short excerpt (about 5–20 lines) of the UnBBayes method that does it, with a link
   to the file and method, and one line on where it departs from the pseudocode.

## A worked example

A small network (Asia, or smaller), worked by hand, step by step. Its numbers must match a run of
UnBBayes: name the command or the test.

## From theory to code

The map from the steps above to the classes: a class or sequence diagram of the types involved, then
what the math → pseudocode → code blocks did not cover. Point out where the code differs from the
textbook, and why.

## Complexity and limits in practice

What makes it slow or run out of memory, measured where possible, and what UnBBayes does about it.

## Variants in UnBBayes

Other classes or plug-ins that build on it (for example, incremental or second-order versions).

## Exercises

Three to five, from reading the code to changing it, with hints rather than answers.

## Further reading

## References

Every reference is checked before review: its DOI or publisher page is opened, and the
bibliographic details are compared with it. A reference that couldn't be checked says so:
*(unverified: reason)*. The note's change log records the date the sources were checked. A claim
about a paper's content cites the section or page it comes from.

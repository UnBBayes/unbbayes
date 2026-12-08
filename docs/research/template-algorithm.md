# Template: algorithm note

Copy to `docs/research/algorithms/<name>.md`. A reader who knows basic probability should finish
the note able to explain the algorithm and to find their way in the code that implements it.

---

# Title

**Status:** Draft · Reviewed · Published — **Issue:** #… — **Updated:** YYYY-MM-DD —
**Code:** links to the main classes

## Summary

What the algorithm computes, when to use it, its cost, and where it lives in UnBBayes.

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

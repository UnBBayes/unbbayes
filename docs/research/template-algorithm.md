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

## A worked example

A small network (Asia, or smaller), worked by hand, step by step. Its numbers must match a run of
UnBBayes: name the command or the test.

## From theory to code

The same steps, now in UnBBayes: for each step, the class and method that do it, linked, with a short
excerpt where it helps. Point out where the code differs from the textbook, and why.

## Complexity and limits in practice

What makes it slow or run out of memory, measured where possible, and what UnBBayes does about it.

## Variants in UnBBayes

Other classes or plug-ins that build on it (for example, incremental or second-order versions).

## Exercises

Three to five, from reading the code to changing it, with hints rather than answers.

## Further reading

## References

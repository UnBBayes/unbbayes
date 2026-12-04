# .dne fixtures (issue #83)

Used by `src/test/java/unbbayes/io/DneRoundTripTest.java`.

## Threat_Assessment.dne

- Source: a copy of `release-examples/bn/dne/Threat_Assessment.dne`, a release example of this
  repository (present at least since d19362b, 2021). Its header says it was "created by ChangK
  at GMU using Netica 3.25 on Oct 05, 2009".
- Why this file: it is written by Netica itself, so it checks that UnBBayes reads real Netica
  output. Its `belief` lines are the marginals Netica computed (no findings), which the test
  compares with the marginals UnBBayes computes.
- License: distributed with UnBBayes (GMU/UnB) as a release example, under the repository's
  license (LGPL, see `LICENSE.txt`). The file is unchanged (same bytes).
- Not used: the example nets of the Netica documentation and the Norsys net library. Their
  license for inclusion in an LGPL repository was not established, and www.norsys.com could not
  be reached from the environment where the tests were written.

## oil-wildcatter.dne

- Hand-written for UnBBayes (not created by Netica), following the Netica `.dne` syntax: the oil
  wildcatter influence diagram of `../id/oil-wildcatter.net`, without its explanation.
- Repro of issue #85 (UnBBayes could not load or save influence diagrams in `.dne`).
- Syntax check (#85): compared, outside this repository, with three influence diagrams saved by
  Netica and published on GitHub (the Netica 5.12 tutorial examples "03 - Umbrella.dne" and
  "04 - Car Buyer Neapolitan.dne", written by Netica 5.02, and `inst/sampleNets/CostOfTesting.dne`
  of the RNetica package). They write decision nodes as `kind = DECISION; discrete = TRUE;`
  (newer files add `chance = DETERMIN;`, and a solved network a `functable` of state names: the
  policy), and utility nodes as `kind = UTILITY; discrete = FALSE; [measure = RATIO;] chance =
  DETERMIN; parents = (...); functable = ...;` with one number per configuration of the parents,
  the last parent varying fastest, nested or not. This file uses that syntax; it was not opened in
  Netica itself (www.norsys.com and its documentation could not be reached). Those files are not
  copied here (their license was not established).
- License: written for this repository, under its license (LGPL).

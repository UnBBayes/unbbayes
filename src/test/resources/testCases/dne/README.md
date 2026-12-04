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
- Repro of issue #85 (UnBBayes cannot load or save influence diagrams in `.dne`). The Netica
  syntax for decision and utility nodes in it is not verified against a file saved by Netica.
- License: written for this repository, under its license (LGPL).

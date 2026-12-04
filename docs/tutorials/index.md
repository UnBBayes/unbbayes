# Tutorials

Each tutorial is one task, start to finish, with an example file you can open. A tutorial is **verified**
when a test repeats its steps through the UnBBayes API on every build and checks every number the page
shows. If UnBBayes and the page ever disagree, the build fails. A green box at the top of the page names
the test.

Before the first GitHub release (4.23.0), every supported plug-in gets at least one verified tutorial
([#408](https://github.com/UnBBayes/unbbayes/issues/408)).

<!-- docs check: src/test/java/unbbayes/docs/TutorialPagesTest.java reads this table. A row whose Status
     starts with "Verified" must link to a page that has a tutorial-test marker. -->

| Plug-in or feature | Tutorial | Status |
|---|---|---|
| Core: Bayesian networks | [Your first Bayesian network](../get-started/first-network.md) ([português](../pt/primeira-rede.md)) | Verified |
| Core: file formats (Netica, XMLBIF, GZIP) | Open and save other formats | Planned ([#412](https://github.com/UnBBayes/unbbayes/issues/412)) |
| Core: influence diagrams | Make a decision | Planned ([#413](https://github.com/UnBBayes/unbbayes/issues/413)) |
| Learning | Learn a network from data | Planned ([#414](https://github.com/UnBBayes/unbbayes/issues/414)) |
| Incremental learning | Update a network with new data | Planned ([#415](https://github.com/UnBBayes/unbbayes/issues/415)) |
| Sampling: Monte Carlo, likelihood weighting, Gibbs | Approximate inference | Planned ([#416](https://github.com/UnBBayes/unbbayes/issues/416)) |
| OOBN | Object-oriented networks | Planned ([#417](https://github.com/UnBBayes/unbbayes/issues/417)) |
| MSBN | Multiply-sectioned networks | Planned ([#418](https://github.com/UnBBayes/unbbayes/issues/418)) |
| LPE, Noisy-MAX, incremental junction tree | Most probable explanation and more | Planned ([#419](https://github.com/UnBBayes/unbbayes/issues/419)) |
| MEBN / PR-OWL | A first MEBN model and query | Planned ([#420](https://github.com/UnBBayes/unbbayes/issues/420)) |
| PR-OWL 2 | A PR-OWL 2 ontology | Planned ([#421](https://github.com/UnBBayes/unbbayes/issues/421)) |

Experimental plug-ins (PRM, MLN, SBN, metaphor, UMP-ST/POMC, data mining) get a short "try it" page each
([#422](https://github.com/UnBBayes/unbbayes/issues/422)).

## Writing a verified tutorial

1. Put the example file in `examples/` and write the page: one task, numbered steps, the numbers the reader
   should see in tables.
2. Write a test in `src/test/java/unbbayes/docs/` (or the plug-in's module) that loads the same file, runs
   the same steps, and reads the expected numbers from the page with `TutorialPage`, as
   [`FirstNetworkPageTest`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java) does.
3. Add `<!-- tutorial-test: fully.qualified.TestName -->` and a `!!! success` box that names the test to
   the page, and mark its row here **Verified**.

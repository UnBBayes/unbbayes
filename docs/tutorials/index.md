# Tutorials

Each tutorial is one task, start to finish, with an example file you can open. A tutorial is **verified**
when a test repeats its steps through the UnBBayes API on every build and checks every number the page
shows. If UnBBayes and the page ever disagree, the build fails. A green box at the top of the page names
the test.

Every supported plug-in has two verified tutorials
([#408](https://github.com/UnBBayes/unbbayes/issues/408), [#443](https://github.com/UnBBayes/unbbayes/issues/443)):
one in the editor (GUI), in English and Portuguese, and one with the API, a complete Java program. Both run on
the plug-in installed from its ZIP, as you install it.

<!-- docs check: src/test/java/unbbayes/docs/TutorialPagesTest.java reads this table. A row whose Status
     starts with "Verified" must link to a page that has a tutorial-test marker. It also checks the site's left
     pane (#691): the Tutorials and Português sections of mkdocs.yml list the pages in the order of these
     tables (editor tutorial, then its API tutorial), each under its page's heading up to a colon or "(",
     and every API tutorial's title ends with "with the API". Adding a tutorial: add its row here and its
     pages to mkdocs.yml at the same place. -->

| Plug-in or feature | Tutorial | Status |
|---|---|---|
| Core: Bayesian networks, UnBBayes 5 | [Your first Bayesian network](../get-started/first-network-5.md) ([português](../pt/primeira-rede-5.md)) | Verified |
| Core: Bayesian networks, UnBBayes 4 or the classic window | [Your first Bayesian network](../get-started/first-network.md) ([português](../pt/primeira-rede.md)) | Verified |
| Core: file formats (Netica, XMLBIF, GZIP) | [Open and save other formats](file-formats-tutorial.md) ([português](../pt/formatos-de-arquivo.md)); [with the API](file-formats-tutorial-api.md) ([português](../pt/formatos-de-arquivo-api.md)) | Verified |
| Core: influence diagrams, UnBBayes 5 | [Make a decision](influence-diagrams-5.md) ([português](../pt/diagramas-de-influencia-5.md)) | Verified |
| Core: influence diagrams, UnBBayes 4 or the classic window | [Make a decision with an influence diagram](influence-diagrams.md) ([português](../pt/diagramas-de-influencia.md)); [with the API](influence-diagrams-api.md) ([português](../pt/diagramas-de-influencia-api.md)) | Verified |
| Core: interval answers | [See how sure an answer is](interval-answers.md) ([português](../pt/respostas-em-intervalo.md)) | Verified |
| Core: numeric nodes, UnBBayes 5 | [A network with numbers](numeric-nodes-5.md) ([português](../pt/nos-numericos-5.md)) | Verified |
| Core: numeric nodes, UnBBayes 4 or the classic window | [Build a network with a number in it](numeric-nodes.md) ([português](../pt/nos-numericos-na-janela.md)); [with the API](numeric-nodes-api.md) ([português](../pt/nos-numericos-api.md)) | Verified |
| Learning | [Learn a network from data](learning.md) ([português](../pt/aprendizagem.md)); [with the API](learning-api.md) ([português](../pt/aprendizagem-api.md)) | Verified |
| Incremental learning | [Update a network with new data](incremental-learning.md) ([português](../pt/aprendizagem-incremental.md)); [with the API](incremental-learning-api.md) ([português](../pt/aprendizagem-incremental-api.md)) | Verified |
| Sampling: Monte Carlo, likelihood weighting, Gibbs | [Approximate inference](approximate-inference.md) ([português](../pt/inferencia-aproximada.md)); [with the API](approximate-inference-api.md) ([português](../pt/inferencia-aproximada-api.md)) | Verified |
| OOBN | [Object-oriented networks](oobn.md) ([português](../pt/redes-orientadas-a-objetos.md)); [with the API](oobn-api.md) ([português](../pt/redes-orientadas-a-objetos-api.md)) | Verified |
| MSBN | [Multiply-sectioned networks](msbn.md) ([português](../pt/redes-multisseccionadas.md)); [with the API](msbn-api.md) ([português](../pt/redes-multisseccionadas-api.md)) | Verified |
| Most and least probable explanation (JunctionTreeLPEAlgorithm) | [Find the most probable explanation](most-probable-explanation.md) ([português](../pt/explicacao-mais-provavel.md)); [with the API](most-probable-explanation-api.md) ([português](../pt/explicacao-mais-provavel-api.md)) | Verified |
| Noisy-MAX tables | [Fill a table with Noisy-MAX](noisy-max.md) ([português](../pt/tabela-noisy-max.md)); [with the API](noisy-max-api.md) ([português](../pt/tabela-noisy-max-api.md)) | Verified |
| Incremental junction tree | [Choose the incremental junction tree](incremental-junction-tree.md) ([português](../pt/arvore-de-juncao-incremental.md)); [with the API](incremental-junction-tree-api.md) ([português](../pt/arvore-de-juncao-incremental-api.md)) | Verified |
| MEBN / PR-OWL, MEBN Noisy-MAX, MEBN Gibbs | [A first MEBN model and query](mebn.md) ([português](../pt/mebn.md)); [with the API](mebn-api.md) ([português](../pt/mebn-api.md)) (and [Noisy-MAX](mebn-api.md#another-ssbn-algorithm-noisy-max), [Gibbs](mebn-api.md#another-ssbn-algorithm-gibbs-sampling)) | Verified |
| New MEBN editor (MEBN 2.0, not out yet) | [Your first model in the new MEBN editor](mebn-editor.md) ([português](../pt/mebn-editor.md)) | Preview: a test follows the steps in the editor |
| PR-OWL 2 (text mode; Protégé editor, PR-OWL 2 RL) | [A PR-OWL 2 ontology in the MEBN editor](prowl2.md) ([português](../pt/prowl2.md)); [in text mode](prowl2-api.md) ([português](../pt/prowl2-api.md)), [with the Protégé plug-in](prowl2-api.md#with-the-protégé-plug-in), [with the PR-OWL 2 RL plug-in](prowl2-api.md#with-the-pr-owl-2-rl-plug-in) | Verified (PR-OWL 2 RL with GraphDB 10.8, [#606](https://github.com/UnBBayes/unbbayes/issues/606)) |
| MEBN Learning (Python package and preview plug-in, learns an MTheory from data) | [Check the learner on a model you know, in the UnBBayes window](mebn-learning-gui.md) ([português](../pt/mebn-learning-na-janela.md)); [end to end, without a window](mebn-learning-headless.md) ([português](../pt/mebn-learning-sem-janela.md)); from your own data [in the window](mebn-learning-own-data-window.md) ([português](../pt/mebn-learning-seus-dados-na-janela.md)) and [without one](mebn-learning-own-data.md) ([português](../pt/mebn-learning-seus-dados.md)) | From your own data: a test runs the commands and compares the numbers on both pages with that run. On a model you know: a nightly job follows the page without a window and compares its numbers; the window's page shows real runs (seed 7) |
| UnBBayes Assistant (LLM, preview) | [Build and learn with the assistant](assistant.md) ([português](../pt/tutorial-assistente.md)) | Preview: lessons replayed by `LessonTest`; screenshots from scripted replies |
| Web editor (Web 1.0, 1.1) | [Your first network in the browser](web.md) ([português](../pt/tutorial-web.md)); [Ask more of your network in the browser](web-evidence.md) ([português](../pt/tutorial-web-evidencias.md)); [Build, organise and share in the browser](web-build.md) ([português](../pt/tutorial-web-construir.md)); [Script your network with the REST API](web-rest.md) ([português](../pt/tutorial-web-api-rest.md)) | Screenshots taken by `npm run docs-shots` (web/client), which drives the editor in both languages |
| Web editor, since 1.3.0 | [Show a network to your class](web-class.md) ([português](../pt/tutorial-web-turma.md)) | Screenshots taken by `npm run docs-shots-auth` (web/client), which does what the page says in both languages |
| MCP server (UnBBayes from an AI chat) | [Ask Claude for exact probabilities with UnBBayes](mcp.md) ([português](../pt/tutorial-mcp.md)); [Ask a gallery network a question through Claude](mcp-gallery.md) ([português](../pt/tutorial-mcp-galeria.md)) | Preview: transcripts are real runs of the 1.0.0 server; screenshots painted in-process |
| MCP server, since 1.4.0 | [Combine what an expert knows with a small table of data](mcp-expert-data.md) ([português](../pt/tutorial-mcp-especialista-dados.md)) | A script checks its numbers in CI |
| Python package (UnBBayes from Python code) | [Use UnBBayes from Python](python.md) ([português](../pt/tutorial-python.md)) | Outputs are a real run of the 0.1.0 package against the web server built from the same commit |

### Experimental plug-ins

Short "try it" pages, labelled experimental, tested like the others ([#422](https://github.com/UnBBayes/unbbayes/issues/422)).

| Plug-in or feature | Tutorial | Status |
|---|---|---|
| PRM, PRM - RU | [Try probabilistic relational models](prm.md) ([português](../pt/prm.md)); [with the API](prm-api.md) ([português](../pt/prm-api.md)) (and [PRM - RU](prm-api.md#the-other-prm-plug-in-prm---ru)) | Verified |
| MLN | [Try Markov logic networks](mln.md) ([português](../pt/mln.md)); [with the API](mln-api.md) ([português](../pt/mln-api.md)) | Verified (inference needs a PostgreSQL server; the page shows how, [#511](https://github.com/UnBBayes/unbbayes/issues/511)) |
| SBN | [Try subjective Bayesian networks](sbn.md) ([português](../pt/sbn.md)); [with the API](sbn-api.md) ([português](../pt/sbn-api.md)) | Verified |
| Metaphor, AFIN metaphor | [Try the metaphor plug-ins](metaphor.md) ([português](../pt/metafora.md)); [with the API](metaphor-api.md) ([português](../pt/metafora-api.md)) (and [AFIN](metaphor-api.md#the-afin-metaphor)) | Verified |
| UMP-ST / POMC | [Write the requirements of a model with UMP-ST](umpst.md) ([português](../pt/umpst.md)); [with the API](umpst-api.md) ([português](../pt/umpst-api.md)) | Verified |
| Data mining | [Learn a decision tree with UnBMiner](data-mining.md) ([português](../pt/mineracao-de-dados.md)); [with the API](data-mining-api.md) ([português](../pt/mineracao-de-dados-api.md)) | Verified |
| MEDG (multi-entity decision graphs) | [Try multi-entity decision graphs](medg.md) ([português](../pt/medg.md)); [with the API](medg-api.md) ([português](../pt/medg-api.md)) | Verified |

## Writing a verified tutorial

1. Put the example file in `examples/` and write the page: one task, numbered steps, the numbers the reader
   should see in tables.
2. Write a test in `src/test/java/unbbayes/docs/` (or the plug-in's module) that loads the same file, runs
   the same steps, and reads the expected numbers from the page with `TutorialPage`, as
   [`FirstNetworkPageTest`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java) does.
3. Add `<!-- tutorial-test: fully.qualified.TestName -->` and a `!!! success` box that names the test to
   the page, and mark its row here **Verified**.

### Plug-in tutorials

A plug-in tutorial ([#443](https://github.com/UnBBayes/unbbayes/issues/443)) has three pages and two checks.
[Learn a network from data](learning.md) is the model.

- **GUI page**, `docs/tutorials/<plug-in>.md`, and its Portuguese version in `docs/pt/`. Its test lives in the
  plug-in's module, `modules/<module>/src/test/java/unbbayes/docs/<Name>PageTest.java`, and reads the page
  with `TutorialPage` (the module depends on the core's `tests` jar, which holds it). Screenshots come from a
  scenario in `tools/docs-screenshots/`, run on the installed plug-in with `UNBBAYES_HOME` (see its README).
- **API page**, `docs/tutorials/<plug-in>-api.md`: a whole program in a ```` ```java title="Main.java" ````
  block and what it prints in a ```` ```text title="Output" ```` block, with the marker
  `<!-- api-tutorial: plugin=<module artifact> main=<Main> args=<paths from the repository root> -->`.
  [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) compiles and runs the program on the
  plug-in's ZIP installed into a fresh download, and fails if the output differs from the page.
  A program that needs several plug-ins names them all, separated by commas: `plugin=<first>,<second>`.
  A program that needs no plug-in (a core feature, such as [influence diagrams](influence-diagrams-api.md)) says
  `plugin=core` and runs on the UnBBayes download alone.
  A page may show several programs, one marker each, for plug-ins that extend the same feature (the MEBN
  page has the Noisy-MAX and Gibbs SSBN algorithms, [#691](https://github.com/UnBBayes/unbbayes/issues/691)).
  Before `args=`, a marker may add `jvm=<option>,<option>`, `display=yes` (the program needs a display; CI
  runs it under `xvfb-run`) and `dir=download` (it runs in the installed download's folder, and its arguments
  are paths there). A program that cannot run on the build says `skip=<reason, with the issue>` instead of
  `args=`: the script still compiles it, and the page says why it is not run.
- Bugs a tutorial finds are filed as issues; a bug that blocks a step goes in the page's **Known issues**.

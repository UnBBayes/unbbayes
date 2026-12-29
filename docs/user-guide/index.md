# User guide

How to use the UnBBayes editor, task by task. For a first tour, see
[Your first Bayesian network](../get-started/first-network.md).

- [The Bayesian network editor](editor.md): the window, menus and toolbars; building a network (nodes,
  arcs, states, probability tables); compiling, entering and removing evidence; opening and saving;
  keyboard shortcuts ([em português](../pt/editor.md)); what delete, cut and paste do to arcs and tables
  ([em português](../pt/editar-tabelas.md)).
- [Numeric nodes](numeric-nodes.md): nodes whose values are numbers, what you can say about them, and exact and
  approximate answers ([em português](../pt/nos-numericos.md)).
- [MEBN tables in LPD 2](lpd2.md): the script language that counts parents and compares the counts
  ([em português](../pt/lpd2.md)).
- [When nobody knows a link in MEBN](mebn-unknown-links.md): what counts when no finding says, for example, where a flight goes
  ([em português](../pt/mebn-ligacoes-desconhecidas.md)).
- [Numbers in a MEBN model](mebn-numbers.md): a node that stands for a temperature or an age, its table, findings and answers
  ([em português](../pt/mebn-numeros.md)).
- [The web editor](web-editor.md): the editor in your browser, run on your own computer: building and
  editing networks, evidence, influence diagrams, analysis, export and print.
- [Evaluating a network](evaluation.md): what the evaluation dialog computes (PCC, MPCC, IPCC, MI, the
  confusion matrix), how to read it, sample size and error, conditions ([em português](../pt/avaliacao.md)).
- Influence diagrams (decision and utility nodes, expected utilities): see the tutorial
  [Make a decision with an influence diagram](../tutorials/influence-diagrams.md)
  ([em português](../pt/diagramas-de-influencia.md)).

## Known limits

What doesn't work yet in the desktop release, and what to do about it. The notes of each
[release](https://github.com/UnBBayes/unbbayes/releases) list its known issues; release announcements link
here.

- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server. Their
  tutorials show how to set them up ([#511](https://github.com/UnBBayes/unbbayes/issues/511),
  [#606](https://github.com/UnBBayes/unbbayes/issues/606)).
- On macOS one learning test fails, though it passes on Linux
  ([#779](https://github.com/UnBBayes/unbbayes/issues/779)). The learning tutorials pass, and none of them
  uses it.
- The **UnBBayes Assistant** is only in alpha and beta builds; its own limits are on its
  [page](assistant.md).
- The **web editor** has no sign-in yet. Only the browser that made a network can delete it, and a deleted
  network can be restored for 7 days (the server's `unbbayes.web.delete.retention`); after that it is gone
  for good. Clearing the browser's site data loses the right to delete the networks it made. An example's
  copy that nobody has edited can't be deleted ([#1283](https://github.com/UnBBayes/unbbayes/issues/1283)).

# User guide

How to use the UnBBayes editor, task by task. For a first tour, see
[Your first Bayesian network](../get-started/first-network.md).

- [The Bayesian network editor](editor.md): the window, menus and toolbars; building a network (nodes,
  arcs, states, probability tables); compiling, entering and removing evidence; opening and saving;
  keyboard shortcuts.
- [Influence diagrams](influence-diagrams.md): decision and utility nodes, reading the expected
  utilities, with the car-buyer example; building a diagram. Also in
  [Portuguese](../pt/diagramas-de-influencia.md).
- [Evaluating a network](evaluation.md): what the evaluation dialog computes (PCC, MPCC, IPCC, MI, the
  confusion matrix), how to read it, sample size and error, conditions.

## Planned

These pages are planned in [issue #151](https://github.com/UnBBayes/unbbayes/issues/151), with
screenshots once the new editor look is merged:

- **Editing in the new look**: undo and redo, the Edit menu, zoom, pan and fit, grid, light and dark theme
  (in open pull requests, not on `main` yet).
- **Compiled mode in depth**: likelihood and soft evidence, ordering the evidence tree.
- **Load warnings** shown after opening a file.

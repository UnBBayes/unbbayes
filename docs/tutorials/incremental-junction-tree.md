# Choose the incremental junction tree

To answer questions, UnBBayes first *compiles* a network into a junction tree. For a large network that you
edit and recompile often, the *incrementalJT* plug-in adds the **incremental junction tree**: after a small
edit, it tries to reuse the junction tree of the previous compile instead of building a new one. It does this
only for networks of more than 100 nodes. This page chooses it in the editor and compiles a network of 135
nodes. It takes about five minutes.

*Em português: [Escolher a árvore de junção incremental](../pt/arvore-de-juncao-incremental.md).
From Java code, where the reuse works today: [The incremental junction tree with the API](incremental-junction-tree-api.md).*

!!! warning "In the editor it compiles from scratch every time"
    In the editor, the incremental junction tree cannot reuse the previous junction tree: each compile tries,
    fails and quietly builds a new one ([#582](https://github.com/UnBBayes/unbbayes/issues/582)). So it gives
    the same probabilities as the ordinary junction tree, in about the same time. The reuse works from Java
    code; see [the API tutorial](incremental-junction-tree-api.md).

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md), which shows how to open and compile a network.

<!-- tutorial-test: unbbayes.docs.IncrementalJunctionTreePageTest -->
<!-- The test compiles examples/bn/net/Pathfinder.net with the incremental junction tree, as the editor does, and
     checks the table of this page and of docs/pt/arvore-de-juncao-incremental.md against it and against the
     ordinary junction tree (#419, #443). -->

!!! success "Checked by a test"
    Every number on this page is recomputed from `Pathfinder.net` on each build by
    [`IncrementalJunctionTreePageTest`](../../modules/unbbayes.prs.bn.incrementalJT/src/test/java/unbbayes/docs/IncrementalJunctionTreePageTest.java),
    so what you see is what UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the plug-in

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.prs.bn.incrementalJT-<version>-dist.zip` and unzip it into the `plugins/` folder of your UnBBayes
folder. Start UnBBayes again. The plug-in adds no menu: it adds an algorithm to the **Global Option** dialog of a
network window (step 2).

## 1. Open a large network

The release zip does not include the example. Download `Pathfinder.net` from GitHub
([raw file](https://raw.githubusercontent.com/UnBBayes/unbbayes/v4.48.85/examples/bn/net/Pathfinder.net), or the [file's page](https://github.com/UnBBayes/unbbayes/blob/v4.48.85/examples/bn/net/Pathfinder.net)
and its Download button), then choose **File > Open...** and open it from where you saved it. *Pathfinder* is
an expert system for diseases of the lymph nodes: the node `Fault` is the diagnosis, with more than 70
possible diseases, and most of the other 134 nodes are things a pathologist sees under the microscope.

## 2. Choose the incremental junction tree

1. In the network window's toolbar, click **Global Option** (the gear icon; hover over the buttons to see
   their names).
2. On the **Inference Algorithm** tab, choose **Junction tree (incremental)**. It has no parameters.
3. Click **Confirm**.

![The Global Option dialog with Junction tree (incremental) chosen](../assets/tutorials/incremental-junction-tree/light/01-algorithm.png#only-light)
![The Global Option dialog with Junction tree (incremental) chosen](../assets/tutorials/incremental-junction-tree/dark/01-algorithm.png#only-dark)

## 3. Compile

Click **Compile Bayesian Network** in the toolbar.

![Pathfinder compiled: the evidence tree on the left, the nodes with their probabilities on the right](../assets/tutorials/incremental-junction-tree/light/02-compiled.png#only-light)
![Pathfinder compiled: the evidence tree on the left, the nodes with their probabilities on the right](../assets/tutorials/incremental-junction-tree/dark/02-compiled.png#only-dark)

The probabilities are those of the ordinary junction tree. In the evidence tree, for example:

| Node | State | Probability |
|---|---|---|
| HIV_ST | Negative | 88.47 % |
| PI | Absent | 53.57 % |
| SINUSES | Completely_obliterated | 66.02 % |

You can now enter evidence as in [Your first Bayesian network](../get-started/first-network.md), return to
edit mode, change the network and compile again. In the editor, each compile builds a new junction tree
(see the box at the top).

## Known issues

- [#582](https://github.com/UnBBayes/unbbayes/issues/582): in the editor, the incremental junction tree never
  reuses the previous junction tree; it compiles from scratch every time.
- [#578](https://github.com/UnBBayes/unbbayes/issues/578): when it does reuse it (from Java code), a changed
  table, a new arc or a new node with parents gave wrong probabilities. Fixed in plug-in 1.0.4: it now compiles
  from scratch after such edits.
- [#532](https://github.com/UnBBayes/unbbayes/issues/532): the **Global Option** dialog cuts the name of the algorithm
  and lists the algorithms in a different order each time.

## Next steps

- [The incremental junction tree with the API](incremental-junction-tree-api.md): the reuse, from Java code.
- [Inference and learning algorithms](../reference/algorithms.md).

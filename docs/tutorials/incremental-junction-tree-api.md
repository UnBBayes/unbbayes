# The incremental junction tree with the API

This is [Choose the incremental junction tree](incremental-junction-tree.md) from Java code, where the reuse of the
junction tree works today. The program compiles the *Pathfinder* network, edits it twice, and compiles again
after each edit with the same algorithm: once it reuses the junction tree, once it compiles from scratch. Use it
in programs that edit and recompile large networks.

*Em português: [Escolher a árvore de junção incremental com a API](../pt/arvore-de-juncao-incremental-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.bn.incrementalJT main=IncrementalCompile args=examples/bn/net/Pathfinder.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed plug-in ZIP,
     runs it and compares its output with the Output block, on every build (#419, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the plug-in's
    ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and checks that it
    prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder. The zip does not include the example network: download
  [`Pathfinder.net`](https://raw.githubusercontent.com/UnBBayes/unbbayes/v4.48.85/examples/bn/net/Pathfinder.net) from GitHub
  (or its [page](https://github.com/UnBBayes/unbbayes/blob/v4.48.85/examples/bn/net/Pathfinder.net)) and save it in your UnBBayes folder, as `examples/bn/net/Pathfinder.net` below,
  or change the path.
- The plug-in, version 1.0.4 or later, unzipped into the `plugins/` folder
  ([Install the plug-in](incremental-junction-tree.md#install-the-plug-in)). Its jar is
  `plugins/unbbayes.prs.bn.incrementalJT-<version>/*.jar`. (Version 1.0.3 reuses the junction tree after the
  second edit too, and gets its probabilities wrong:
  [#578](https://github.com/UnBBayes/unbbayes/issues/578).)

## The program

Save it as `IncrementalCompile.java` in your UnBBayes folder.

```java title="IncrementalCompile.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Compiles Pathfinder, edits it twice, and recompiles with the incremental junction tree after each edit. */
public class IncrementalCompile {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "Pathfinder.net");
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm();
        algorithm.setToHaltOnDynamicJunctionTreeFailure(true); // fail loudly instead of compiling from scratch
        System.out.println(net.getNodeCount() + " nodes; the junction tree is reused above "
                + algorithm.getDynamicJunctionTreeNetSizeThreshold() + " nodes");

        // 1. Compile once, as the editor's Compile button does
        compile(algorithm, net, "First compile");

        // 2. Remove a finding you no longer use, the patient's age, and compile again
        net.removeNode(net.getNode("AGE"));
        compile(algorithm, net, "Without AGE");

        // 3. Add a new test for Hodgkin's disease, a child of the diagnosis, and compile again
        addHodgkinTest(net);
        compile(algorithm, net, "With HD_test");
        ProbabilisticNode test = (ProbabilisticNode) net.getNode("HD_test");
        System.out.println(String.format(Locale.ROOT, "  P(HD_test = positive) = %.2f %%", 100 * test.getMarginalAt(0)));

        // 4. The same edits compiled from scratch by the ordinary junction tree give the same probabilities
        ProbabilisticNetwork fresh = (ProbabilisticNetwork) new NetIO().load(file);
        fresh.removeNode(fresh.getNode("AGE"));
        addHodgkinTest(fresh);
        new JunctionTreeAlgorithm(fresh).run();
        System.out.println(String.format(Locale.ROOT, "Largest difference from a compile from scratch: %.4f",
                largestDifference(net, fresh)));
    }

    /**
     * Resets the evidence, sets the network and runs the algorithm, as the editor does, then tells whether the
     * algorithm reused the junction tree of the previous compile.
     */
    static void compile(IncrementalJunctionTreeAlgorithm algorithm, ProbabilisticNetwork net, String title) {
        IJunctionTree before = net.getJunctionTree();
        net.resetEvidences();
        algorithm.setNetwork(net);
        algorithm.run();
        IJunctionTree after = net.getJunctionTree();
        System.out.println(title + ": " + after.getCliques().size() + " cliques, "
                + (before == null ? "new junction tree" : before == after ? "junction tree reused" : "compiled from scratch"));
    }

    /** Adds the node HD_test (positive, negative), a child of Fault, the diagnosis. */
    static void addHodgkinTest(ProbabilisticNetwork net) throws Exception {
        ProbabilisticNode test = new ProbabilisticNode();
        test.setName("HD_test");
        test.appendState("positive");
        test.appendState("negative");
        test.getProbabilityFunction().addVariable(test);
        net.addNode(test);
        Node fault = net.getNode("Fault");
        net.addEdge(new Edge(fault, test));
        // positive in 90 % of the Hodgkin's disease diagnoses (their names end with HD), 5 % of the others
        PotentialTable table = test.getProbabilityFunction();
        for (int diagnosis = 0; diagnosis < fault.getStatesSize(); diagnosis++) {
            float positive = fault.getStateAt(diagnosis).endsWith("HD") ? 0.9f : 0.05f;
            table.setValue(new int[] { 0, diagnosis }, positive);
            table.setValue(new int[] { 1, diagnosis }, 1 - positive);
        }
    }

    /** @return the largest difference between the probabilities of the nodes of two networks */
    static double largestDifference(ProbabilisticNetwork a, ProbabilisticNetwork b) {
        double largest = 0;
        for (Node node : b.getNodes()) {
            ProbabilisticNode expected = (ProbabilisticNode) node;
            ProbabilisticNode actual = (ProbabilisticNode) a.getNode(node.getName());
            for (int i = 0; i < expected.getStatesSize(); i++) {
                largest = Math.max(largest, Math.abs(expected.getMarginalAt(i) - actual.getMarginalAt(i)));
            }
        }
        return largest;
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.prs.bn.incrementalJT-<version>/*"
javac -cp "$CP" IncrementalCompile.java
java -cp ".:$CP" IncrementalCompile examples/bn/net/Pathfinder.net
```

On Windows, separate the class path with `;` instead of `:`. The program may print some `log4j:WARN` lines on
the error output; they are harmless.

```text title="Output"
135 nodes; the junction tree is reused above 100 nodes
First compile: 118 cliques, new junction tree
Without AGE: 118 cliques, junction tree reused
With HD_test: 118 cliques, compiled from scratch
  P(HD_test = positive) = 20.89 %
Largest difference from a compile from scratch: 0.0000
```

## How it works

1. **The first compile.** `IncrementalJunctionTreeAlgorithm` compiles like the ordinary junction tree, and keeps
   a copy of the network, because Pathfinder has more than `getDynamicJunctionTreeNetSizeThreshold()` nodes
   (100; change it with `setDynamicJunctionTreeNetSizeThreshold`). `compile` calls `setNetwork` and `run()` on
   the same algorithm each time, as the editor does.
2. **Reuse.** Next time, `run()` compares the network with that copy and, if it can, changes only the part of
   the junction tree the edit touched. Removing `AGE`, a finding nothing depends on, is such an edit: the
   junction tree object is the same after the compile.
3. **Compiling from scratch.** Since version 1.0.4 it compiles from scratch when the edit changes a table of a
   node, adds an arc, or adds a node with parents, as `HD_test` here: the reuse got those wrong
   ([#578](https://github.com/UnBBayes/unbbayes/issues/578)). The comparison with the ordinary
   `JunctionTreeAlgorithm`, on the same edits from a fresh copy of the network, shows the probabilities agree.
4. **Failures.** If the reuse fails, `run()` compiles from scratch without a word.
   `setToHaltOnDynamicJunctionTreeFailure(true)` makes it throw instead, so you see it. In the editor the reuse
   always fails that way ([#582](https://github.com/UnBBayes/unbbayes/issues/582)), which is why the editor
   gives no speed-up.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Inference and learning algorithms](../reference/algorithms.md).

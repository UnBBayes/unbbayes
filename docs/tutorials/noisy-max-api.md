# Fill a table with Noisy-MAX with the API

This is [Fill a table with Noisy-MAX](noisy-max.md) without the editor: a Java program that opens the *Fever*
network, gives one number per cause, lets the *NoisyMax* plug-in fill the whole table of Fever, and asks which
cause best explains a fever. Use it to build tables for nodes with many parents in your own programs.

*Em português: [Preencher uma tabela com Noisy-MAX com a API](../pt/tabela-noisy-max-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.bn.inference.extension.NoisyMax main=NoisyMaxFever args=modules/unbbayes.prs.bn.inference.extension.NoisyMax/examples/Fever.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed plug-in ZIP,
     runs it and compares its output with the Output block, on every build (#419, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the plug-in's
    ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and checks that it
    prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The plug-in, unzipped into the `plugins/` folder
  ([Install the plug-in](noisy-max.md#install-the-plug-in)). Its jar is
  `plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<version>/*.jar`, and the example network is
  `plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<version>/examples/Fever.net`.

## The program

Save it as `NoisyMaxFever.java` in your UnBBayes folder.

```java title="NoisyMaxFever.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;

/** Fills the table of Fever from one number per cause with Noisy-MAX, then asks which cause explains a fever. */
public class NoisyMaxFever {

    /** The causes, and the probability that each one alone gives a fever. */
    static final String[] CAUSES = { "Cold", "Flu", "Malaria" };
    static final float[] FEVER_IF_ONLY = { 0.4f, 0.8f, 0.9f };

    public static void main(String[] args) throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
                new File(args.length > 0 ? args[0] : "Fever.net"));
        ProbabilisticNode fever = (ProbabilisticNode) net.getNode("Fever");
        PotentialTable table = fever.getProbabilityFunction();

        // 1. One number per cause: the column where only that cause is present (state yes, index 1)
        for (int c = 0; c < CAUSES.length; c++) {
            int[] cell = new int[table.getVariablesSize()]; // every parent at its first state, no
            cell[table.getVariableIndex(net.getNode(CAUSES[c]))] = 1;
            cell[0] = 1; // Fever = yes
            table.setValue(cell, FEVER_IF_ONLY[c]);
            cell[0] = 0; // Fever = no
            table.setValue(cell, 1 - FEVER_IF_ONLY[c]);
        }

        // 2. Noisy-MAX fills in every other column
        new SimpleICICPTConverter(Distribution.NOISY_MAX).forceCPTToIndependenceCausalInfluence(table);
        System.out.println("P(Fever = yes | Cold, Flu, Malaria):");
        for (int i = 0; i < table.tableSize(); i++) {
            int[] cell = table.getMultidimensionalCoord(i);
            if (cell[0] != 1) {
                continue; // print only the Fever = yes cells
            }
            System.out.println(String.format(Locale.ROOT, "  %-3s %-3s %-3s  %.3f", state(table, cell, "Cold"),
                    state(table, cell, "Flu"), state(table, cell, "Malaria"), table.getValue(i)));
        }

        // 3. Compile, then enter Fever = yes
        JunctionTreeAlgorithm junctionTree = new JunctionTreeAlgorithm(net);
        junctionTree.run();
        System.out.println(String.format(Locale.ROOT, "P(Fever = yes) = %.2f %%", 100 * fever.getMarginalAt(1)));
        fever.addFinding(1);
        junctionTree.propagate();
        System.out.println("Given Fever = yes:");
        for (String cause : CAUSES) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNode(cause);
            System.out.println(String.format(Locale.ROOT, "  P(%s = yes) = %.2f %%", cause,
                    100 * node.getMarginalAt(1)));
        }
    }

    /** @return the state of the named parent in a cell of the table */
    private static String state(PotentialTable table, int[] cell, String name) {
        for (int v = 1; v < table.getVariablesSize(); v++) {
            INode variable = table.getVariableAt(v);
            if (variable.getName().equals(name)) {
                return variable.getStateAt(cell[v]);
            }
        }
        throw new IllegalArgumentException(name);
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
PLUGIN="plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<version>"
CP="unbbayes.jar:lib/*:$PLUGIN/*"
javac -cp "$CP" NoisyMaxFever.java
java -cp ".:$CP" NoisyMaxFever "$PLUGIN/examples/Fever.net"
```

On Windows, separate the class path with `;` instead of `:`. The program may print some `log4j:WARN` lines on
the error output; they are harmless.

```text title="Output"
P(Fever = yes | Cold, Flu, Malaria):
  no  no  no   0.000
  no  no  yes  0.900
  no  yes no   0.800
  no  yes yes  0.980
  yes no  no   0.400
  yes no  yes  0.940
  yes yes no   0.880
  yes yes yes  0.988
P(Fever = yes) = 19.77 %
Given Fever = yes:
  P(Cold = yes) = 68.74 %
  P(Flu = yes) = 41.76 %
  P(Malaria = yes) = 4.65 %
```

This is the table of step 3 of [the GUI tutorial](noisy-max.md) and the probabilities of step 4.

## How it works

1. **One number per cause.** The table of Fever has Fever as its first variable and the parents after it, so
   a cell is an array of state indexes, Fever's first. For each cause, the program writes its number into the
   column where only that cause is `yes` (index 1) and the other parents are `no` (index 0), and 1 minus it
   into the `no` cell. These are the cells the **Noisy Min/Max/XOR/Add** tab writes.
2. **Noisy-MAX fills in the rest.** `SimpleICICPTConverter` with `Distribution.NOISY_MAX` is what the tab's
   **Confirm** button runs. `forceCPTToIndependenceCausalInfluence` reads the single-cause columns and
   computes every other column from them: a fever is absent only if every present cause fails on its own.
   `NOISY_MIN`, `NOISY_XOR` and `NOISY_ADD` are the tab's other distributions.
3. **Inference.** The table is now an ordinary table: `JunctionTreeAlgorithm` compiles the network,
   `getMarginalAt(1)` is the probability of `yes`, and `addFinding(1)` with `propagate()` enters Fever = yes.
   `ICIFactorizationJunctionTreeAlgorithm`, **Junction Tree with ICI** in the editor, can replace it (create it
   with no arguments, then `setNetwork(net)`); it gives the same probabilities.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Inference and learning algorithms](../reference/algorithms.md).

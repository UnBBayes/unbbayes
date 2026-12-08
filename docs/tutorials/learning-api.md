# Learn a network from data with the API

This is [Learn a network from data](learning.md) without the editor: a Java program that reads the same 1,000
patients, learns the structure and the probability tables with the same settings, and asks the learned network
the same question. Use it to learn networks in your own programs, or from many data files at once.

<!-- api-tutorial: plugin=unbbayes.learning main=LearnFromData args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Learning ZIP,
     runs it and compares its output with the Output block, on every build (#414, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the Learning
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The Learning plug-in, `unbbayes.learning-<version>-dist.zip` from the same release, unzipped into the
  `plugins/` folder ([Install the Learning plug-in](learning.md#install-the-learning-plug-in)). Its jar,
  `plugins/unbbayes.learning-<version>/unbbayes.learning-<version>.jar`, has the learning classes, and its
  `examples/` folder has the data, `Chest_Clinic.txt` (described in [The data](learning.md#the-data)).

## The program

Save it as `LearnFromData.java` in your UnBBayes folder.

```java title="LearnFromData.java"
import java.io.File;
import java.util.Locale;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Learns a Bayesian network from Chest_Clinic.txt, then asks it a question. */
public class LearnFromData {

    public static void main(String[] args) throws Exception {
        // 1. Read the data: one case per line, one column per variable, the names in the first line
        File data = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(data, null);
        System.out.println("Read " + reader.getCaseNumber() + " cases of "
                + reader.getVariablesList().size() + " variables.");

        // 2. Learn the structure with K2 and the MDL metric, the defaults of Tools > Learning
        TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
        learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
                reader.getCaseNumber(), reader.isCompacted());
        learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "K2", "MDL", "" });
        learner.buildNet(true);

        // 3. Learn the probability tables of that structure from the same data
        learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(),
                reader.getRepeatingRows(), reader.getCaseNumber());
        ProbabilisticNetwork net = learner.getLearnedNet();
        System.out.println("Learned arcs:");
        for (Edge arc : net.getEdges()) {
            System.out.println("  " + arc.getOriginNode().getName() + " -> " + arc.getDestinationNode().getName());
        }

        // 4. Compile: the probability of every state before any evidence
        JunctionTreeAlgorithm inference = new JunctionTreeAlgorithm(net);
        inference.run();
        float[][] before = new float[net.getNodeCount()][];
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            before[i] = new float[node.getStatesSize()];
            for (int s = 0; s < node.getStatesSize(); s++) {
                before[i][s] = node.getMarginalAt(s);
            }
        }

        // 5. Enter an abnormal X-ray and propagate it
        ProbabilisticNode xray = (ProbabilisticNode) net.getNode("XRay");
        xray.addFinding(stateIndex(xray, "Abnormal"));
        inference.propagate();

        System.out.println("Probabilities before and after the evidence XRay = Abnormal:");
        System.out.println(String.format("%-12s %-10s %8s %10s", "Node", "State", "Before", "After"));
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            for (int s = 0; s < node.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "%-12s %-10s %6.2f %% %8.2f %%",
                        node.getName(), node.getStateAt(s), 100 * before[i][s], 100 * node.getMarginalAt(s)));
            }
        }
    }

    private static int stateIndex(ProbabilisticNode node, String state) {
        for (int i = 0; i < node.getStatesSize(); i++) {
            if (node.getStateAt(i).equals(state)) {
                return i;
            }
        }
        throw new IllegalArgumentException(node.getName() + " has no state " + state);
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*" LearnFromData.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*" LearnFromData \
    plugins/unbbayes.learning-<version>/examples/Chest_Clinic.txt
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines on
the error output first; they are harmless.

```text title="Output"
Read 1000 cases of 8 variables.
Learned arcs:
  Fumante -> Cance
  Cance -> TbOrca
  Tuberculose -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
  Cance -> Dispneia
Probabilities before and after the evidence XRay = Abnormal:
Node         State        Before      After
Asia         No_Visit    98.90 %    98.90 %
Asia         Visit        1.10 %     1.10 %
Tuberculose  Absent      99.30 %    95.22 %
Tuberculose  Present      0.70 %     4.78 %
Fumante      Smoker      48.70 %    62.93 %
Fumante      NonSmoker   51.30 %    37.07 %
Cance        Absent      94.02 %    53.44 %
Cance        Present      5.98 %    46.56 %
TbOrca       False       93.47 %    48.14 %
TbOrca       True         6.53 %    51.86 %
XRay         Normal      87.79 %     0.00 %
XRay         Abnormal    12.21 %   100.00 %
Bronquite    Present     43.92 %    48.02 %
Bronquite    Absent      56.08 %    51.98 %
Dispneia     Present     41.67 %    58.36 %
Dispneia     Absent      58.33 %    41.64 %
```

These are the arcs of step 3 and the probabilities of step 4 of [the GUI tutorial](learning.md).

## How it works

1. **Read the data.** `TextModeConstructionController` reads the file: the first line gives the variable
   names, every other line a case. It makes one `LearningNode` per column, whose states are the values in that
   column, and a matrix of state indexes. The second argument, `null` here, can be a network whose nodes fix
   the states each variable may take.
2. **Learn the structure.** `TextModeLearningToolkit` is the learning code of **Tools > Learning** without
   its dialogs. `setParadigmAlgorithmMetricParam` takes the choices of the algorithm dialog: the paradigm
   (`Scoring` or `IC`), the algorithm (`K2` or `B`; `CBL-A`, `CBL-B`, `PC-stable` or `PC-stable-DAG` for IC), the metric (`MDL`, `GH` or
   `GHS`) and a parameter (empty for the default). K2 follows the order of the columns.
   `buildNet(true)` adds the arcs to the learning nodes.
3. **Learn the probabilities.** `runParameterLearning` fills each node's table from the counts in the data,
   as the **Rebuild net structure and return to edit mode** button does. Until then every table is uniform.
   `getLearnedNet()` is the result, an ordinary `ProbabilisticNetwork`: save it with `new NetIO().save(file, net)`.
4. **Compile.** `JunctionTreeAlgorithm.run()` builds the junction tree and computes every marginal,
   `getMarginalAt(state)`.
5. **Enter evidence and propagate.** `addFinding(state)` sets XRay to Abnormal and `propagate()` updates the
   marginals, as **Propagate evidence** does.

To try another algorithm, change the four strings: for example `{ "Scoring", "B", "GHS", "" }`.

## PC-stable without the toolkit

The PC-stable learner (`unbbayes.learning.constraint`) also works on a plain matrix of state indexes, and
returns the equivalence class (a CPDAG) instead of changing learning nodes:

```java
// rows[r][v] is the state index of variable v in row r (-1 if missing); arities[v] its number of states
ContingencyTest test = new ContingencyTest(rows, arities, null, ContingencyTest.Statistic.G_SQUARED);
PCStable pc = new PCStable(test, Arrays.asList(names)).setAlpha(0.01);
Pdag cpdag = pc.learn();
System.out.println(cpdag.getEdges());        // e.g. [A -- T, B -> D, ...]; "--" is undirected
Pdag dag = cpdag.toDag().getDag();           // one DAG of the class, every edge directed
```

`ContingencyTest` is the G-squared or chi-squared test of conditional independence, with the degrees of
freedom adjusted for empty cells; `pc.getSepset("A", "E")` gives the set that separated two variables.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Learning](../wiki/unbbayes-learning.md): TAN, BAN, missing values and compacted files.

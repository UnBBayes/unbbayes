# Update a network with new data with the API

This is [Update a network with new data](incremental-learning.md) without the editor: a Java program that
updates the network learned from the chest clinic's 1,000 patients, first with those patients and then with 500
new ones, and asks the updated network about a patient who visited Asia. Use it to update networks in your own
programs, for example each time a new batch of data arrives.

*Em português: [Atualizar uma rede com dados novos com a API](../pt/aprendizagem-incremental-api.md).*

<!-- api-tutorial: plugin=unbbayes.learning.incrementalLearning main=UpdateWithNewData args=modules/unbbayes.learning.incrementalLearning/examples/Chest_Clinic_learned.net modules/unbbayes.learning.incrementalLearning/examples/Chest_Clinic.txt modules/unbbayes.learning.incrementalLearning/examples/Chest_Clinic_new_cases.txt -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Incremental
     Learning ZIP, runs it and compares its output with the Output block, on every build (#415, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the
    Incremental Learning plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against
    it, runs it and checks that it prints exactly the output shown here. See [Tutorials](index.md) for the
    others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The Learning and Incremental Learning plug-ins, `unbbayes.learning-<version>-dist.zip` and
  `unbbayes.learning.incrementalLearning-<version>-dist.zip` from the same release, unzipped into the `plugins/`
  folder ([Install the Incremental Learning plug-in](incremental-learning.md#install-the-incremental-learning-plug-in)).
  The Incremental Learning folder's `examples/` has the three files of [The data](incremental-learning.md#the-data).

## The program

Save it as `UpdateWithNewData.java` in your UnBBayes folder.

```java title="UpdateWithNewData.java"
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.learning.incrementalLearning.controller.ILController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Updates a learned network with new cases, as two runs of Tools > Incremental Learning do. */
public class UpdateWithNewData {

    public static void main(String[] args) throws Exception {
        // the network learned from Chest_Clinic.txt, the cases it was learned from, and the new cases
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(args[0]));
        File firstCases = new File(args[1]);
        File newCases = new File(args[2]);
        List<String> arcsBefore = arcs(net);
        ProbabilisticNetwork before = learnTables(net, firstCases);

        // 1. First update: there is no frontier set yet, so the structure stays and the counts are stored
        List<Object> frontierSet = new ArrayList<Object>();
        update(net, frontierSet, firstCases);
        System.out.println("Arcs after the first update: " + arcs(net).size() + ", "
                + (arcs(net).equals(arcsBefore) ? "the same as before" : "changed"));

        // 2. Second update: the new cases against the stored counts
        update(net, frontierSet, newCases);
        System.out.println("Arcs the new cases add:");
        for (String arc : arcs(net)) {
            if (!arcsBefore.contains(arc)) {
                System.out.println("  " + arc);
            }
        }

        // 3. The tables of the new structure, learned from the new cases, as the plug-in shows them
        ProbabilisticNetwork after = learnTables(net, newCases);
        System.out.println(String.format("%-12s %-10s %8s %10s", "Node", "State", "Before", "After"));
        for (Node node : before.getNodes()) {
            ProbabilisticNode b = (ProbabilisticNode) node;
            ProbabilisticNode a = (ProbabilisticNode) after.getNode(node.getName());
            for (int s = 0; s < b.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "%-12s %-10s %6.2f %% %8.2f %%", b.getName(),
                        b.getStateAt(s), 100 * b.getMarginalAt(s), 100 * a.getMarginalAt(s)));
            }
        }

        // 4. A patient who visited Asia
        System.out.println(String.format(Locale.ROOT,
                "P(Tuberculose = Present | Asia = Visit): before %.2f %%, after %.2f %%",
                100 * tuberculosisGivenVisit(before), 100 * tuberculosisGivenVisit(after)));
    }

    /** One run of Tools > Incremental Learning: revises the structure of net and updates frontierSet. */
    private static void update(ProbabilisticNetwork net, List<Object> frontierSet, File data) throws Exception {
        TextModeConstructionController reader = new TextModeConstructionController(data, net);
        new ILController(net, frontierSet, new ArrayList<Node>(reader.getVariablesList()), reader.getMatrix(),
                reader.getRepeatingRows(), reader.getCaseNumber(), reader.isCompacted());
    }

    /** A compiled network with the arcs of net and tables learned from the cases in data. */
    private static ProbabilisticNetwork learnTables(ProbabilisticNetwork net, File data) throws Exception {
        TextModeConstructionController reader = new TextModeConstructionController(data, net);
        List<LearningNode> variables = reader.getVariablesList();
        TextModeLearningToolkit learner = new TextModeLearningToolkit(net, variables);
        learner.setData(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),
                reader.isCompacted());
        learner.buildNet(false); // the arcs of net; learn no new ones
        learner.runParameterLearning(variables, reader.getMatrix(), reader.getRepeatingRows(),
                reader.getCaseNumber());
        ProbabilisticNetwork learned = learner.getLearnedNet();
        new JunctionTreeAlgorithm(learned).run();
        return learned;
    }

    /** Enters Asia = Visit, propagates it, and reads P(Tuberculose = Present). */
    private static float tuberculosisGivenVisit(ProbabilisticNetwork net) {
        JunctionTreeAlgorithm inference = new JunctionTreeAlgorithm(net);
        inference.run();
        ProbabilisticNode asia = (ProbabilisticNode) net.getNode("Asia");
        asia.addFinding(stateIndex(asia, "Visit"));
        inference.propagate();
        ProbabilisticNode tuberculosis = (ProbabilisticNode) net.getNode("Tuberculose");
        return tuberculosis.getMarginalAt(stateIndex(tuberculosis, "Present"));
    }

    private static List<String> arcs(ProbabilisticNetwork net) {
        List<String> arcs = new ArrayList<String>();
        for (Node child : net.getNodes()) {
            for (Node parent : child.getParents()) {
                arcs.add(parent.getName() + " -> " + child.getName());
            }
        }
        return arcs;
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

In your UnBBayes folder, with each `<version>` replaced by the plug-in's version (the names of their folders in
`plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*:plugins/unbbayes.learning.incrementalLearning-<version>/*"
EX=plugins/unbbayes.learning.incrementalLearning-<version>/examples
javac -cp "$CP" UpdateWithNewData.java
java -cp ".:$CP" UpdateWithNewData $EX/Chest_Clinic_learned.net $EX/Chest_Clinic.txt $EX/Chest_Clinic_new_cases.txt
```

On Windows (Command Prompt), use `set CP=...` with `;` instead of `:`, and `%CP%` and `%EX%`. The program prints some `log4j:WARN` lines on
the error output first; they are harmless.

```text title="Output"
Arcs after the first update: 7, the same as before
Arcs the new cases add:
  Tuberculose -> Asia
  Dispneia -> Tuberculose
Node         State        Before      After
Asia         No_Visit    98.90 %    48.63 %
Asia         Visit        1.10 %    51.37 %
Tuberculose  Absent      99.30 %    86.34 %
Tuberculose  Present      0.70 %    13.66 %
Fumante      Smoker      48.70 %    47.61 %
Fumante      NonSmoker   51.30 %    52.39 %
Cance        Absent      94.02 %    95.04 %
Cance        Present      5.98 %     4.96 %
TbOrca       False       93.47 %    82.72 %
TbOrca       True         6.53 %    17.28 %
XRay         Normal      87.79 %    77.91 %
XRay         Abnormal    12.21 %    22.09 %
Bronquite    Present     43.92 %    45.63 %
Bronquite    Absent      56.08 %    54.37 %
Dispneia     Present     41.67 %    48.23 %
Dispneia     Absent      58.33 %    51.77 %
P(Tuberculose = Present | Asia = Visit): before 0.70 %, after 25.43 %
```

These are the arcs, the probabilities and the answer of [the GUI tutorial](incremental-learning.md).

## How it works

1. **Read the data with the network's states.** `TextModeConstructionController(file, net)` reads a data file
   whose columns are the network's nodes, using the states the network gives them.
2. **Update the structure.** `ILController` is the code of **Tools > Incremental Learning** without its
   dialogs. It takes the network, the frontier set (a list, empty the first time), the data's
   `LearningNode`s and the data, and changes the network's parents in place. It also refills the frontier set
   with the counts of this data: keep the list (or save it with `new ILIO().makeContFile(frontierSet, file)`) for
   the next update.
3. **Learn the tables.** The plug-in learns the tables of the new structure from the new data. Here
   `TextModeLearningToolkit(net, variables)` with `buildNet(false)` takes the arcs of `net` and learns none, and
   `runParameterLearning` fills each table from the counts in the data.
4. **Compile and ask.** `JunctionTreeAlgorithm.run()` compiles the network; `addFinding` and `propagate()`
   enter Asia = Visit, as **Propagate evidence** does. Save the result with `new NetIO().save(file, net)`.

## Next steps

- [Learn a network from data with the API](learning-api.md): learn the first network from data.
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.

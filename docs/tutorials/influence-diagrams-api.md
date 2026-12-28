# Make a decision with the API

This is [Make a decision with an influence diagram](influence-diagrams.md) without the editor: a Java program
that opens the *oil wildcatter* influence diagram, compiles it, reads the expected utility of each option of the
first decision, enters it, and then finds the best second decision for each result of the seismic test. Use it
to solve influence diagrams in your own programs, or to try many costs and probabilities at once.

*Em português: [Tomar uma decisão com um diagrama de influência com a API](../pt/diagramas-de-influencia-api.md).*

<!-- api-tutorial: plugin=core main=MakeADecision args=examples/bn/net/oil-wildcatter.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the UnBBayes download (no
     plug-in), runs it and compares its output with the Output block, on every build (#413, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) unpacks a fresh
    UnBBayes download, compiles the program on this page against it, runs it and checks that it prints exactly
    the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar`, the `lib/` folder and `examples/bn/net/oil-wildcatter.net`. Influence diagrams are part of
  UnBBayes itself: no plug-in is needed.

## The program

Save it as `MakeADecision.java` in your UnBBayes folder.

```java title="MakeADecision.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/** Solves the oil wildcatter influence diagram: test first, then drill only on a good result. */
public class MakeADecision {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "oil-wildcatter.net");

        // 1. Compile: the expected utility of each option of the first decision, Test
        JunctionTreeAlgorithm algorithm = open(file);
        ProbabilisticNetwork net = algorithm.getNet();
        print(net, "Test");

        // 2. Decide to test, then read the expected utility of each option of Drill
        decide(algorithm, "Test", "yes");
        print(net, "Drill");

        // 3. For each result of the test: its probability, and the best option of Drill
        TreeVariable seismic = (TreeVariable) net.getNode("Seismic");
        for (int result = 0; result < seismic.getStatesSize(); result++) {
            String name = seismic.getStateAt(result);
            JunctionTreeAlgorithm afterTest = open(file);
            decide(afterTest, "Test", "yes");
            double probability = ((TreeVariable) afterTest.getNet().getNode("Seismic")).getMarginalAt(result);
            decide(afterTest, "Seismic", name);
            TreeVariable drill = (TreeVariable) afterTest.getNet().getNode("Drill");
            int best = drill.getMarginalAt(0) >= drill.getMarginalAt(1) ? 0 : 1;
            System.out.println(String.format(Locale.ROOT, "Seismic = %-7s (%.2f %%): Drill = %s (%.2f vs %.2f)",
                    name, 100 * probability, drill.getStateAt(best), drill.getMarginalAt(best),
                    drill.getMarginalAt(1 - best)));
        }
    }

    /** Opens the influence diagram and compiles it with the junction tree. */
    private static JunctionTreeAlgorithm open(File file) throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
        algorithm.run();
        return algorithm;
    }

    /** Enters a state of a decision or chance node as a finding, and propagates. */
    private static void decide(JunctionTreeAlgorithm algorithm, String node, String state) {
        TreeVariable variable = (TreeVariable) algorithm.getNet().getNode(node);
        for (int i = 0; i < variable.getStatesSize(); i++) {
            if (variable.getStateAt(i).equals(state)) {
                variable.addFinding(i);
            }
        }
        algorithm.propagate();
    }

    /** Prints the expected utility of each option of a decision node. */
    private static void print(ProbabilisticNetwork net, String decision) {
        TreeVariable node = (TreeVariable) net.getNode(decision);
        StringBuilder line = new StringBuilder("Expected utility of " + decision + ":");
        for (int i = 0; i < node.getStatesSize(); i++) {
            line.append(String.format(Locale.ROOT, "  %s = %.2f", node.getStateAt(i), node.getMarginalAt(i)));
        }
        System.out.println(line);
    }
}
```

## Compile and run it

In your UnBBayes folder:

```sh
javac -cp "unbbayes.jar:lib/*" MakeADecision.java
java -cp ".:unbbayes.jar:lib/*" MakeADecision examples/bn/net/oil-wildcatter.net
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines on the
error output; they are harmless.

```text title="Output"
Expected utility of Test:  yes = 22.50  no = 20.00
Expected utility of Drill:  yes = 10.00  no = -10.00
Seismic = closed  (24.00 %): Drill = yes (77.50 vs -10.00)
Seismic = open    (35.00 %): Drill = yes (22.86 vs -10.00)
Seismic = diffuse (41.00 %): Drill = no (-10.00 vs -40.49)
```

These are the numbers of steps 3 to 5 of [the GUI tutorial](influence-diagrams.md): test first, then drill on a closed or open structure and not on a diffuse one.

## How it works

1. **Compile.** `NetIO` reads the `.net` file, decision and utility nodes included, into a
   `ProbabilisticNetwork`. `JunctionTreeAlgorithm.run()` compiles it; for an influence diagram it also solves
   the decisions, from the last one back to the first. Decision nodes are `DecisionNode`s and chance nodes
   `ProbabilisticNode`s, both `TreeVariable`s: `getMarginalAt(i)` is a probability for a chance node and the
   expected utility of option `i` for a decision node. An option under which the findings are impossible reads 0
   there, which is no expected utility: `OptionWeights.impossible(net)` names these options, so leave them out before you
   look for the best one. While another decision is open, a number can also be wrong if some of the evidence depends on
   that decision. `MissingUtilities.of(net)` names the decisions whose numbers you must not use, each with the reason
   (`getText`). If `MissingUtilities.findingsBelow(decision)` isn't empty, the numbers of that decision answer a what-if,
   and no option is the best.
2. **Decide.** A decision is entered like evidence: `addFinding(i)` on the decision node, then `propagate()`.
   The same holds for an observation such as the test result.
   From UnBBayes 4.53.0, `addFinding(i, true)` rules option `i` of a decision out and leaves the others open, and
   `OptionWeights.impossible(net)` names it too. A likelihood on a decision is refused.
   Enter decisions and observations in the order they happen, and read
   each decision once the decisions and observations before it are in: before that, the number of an
   option is the best expected utility that can still be reached if you settle on it now, whatever you learn before.
3. **One run per test result.** The program opens the diagram again for each result, as **Reset beliefs**
   does in the editor, decides to test, reads the result's probability, enters the result and compares the two
   options of `Drill`.

## The best plan in one call

The program above enters each result itself. `BestPlan.of(net)` does it for you, on a copy: your network and its
findings do not change, and you do not need to compile it first.

```java title="BestPlanExample.java"
import java.io.File;
import java.util.Arrays;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.BestPlan;

/** Prints what follows from the best choice of the first open decision. */
public class BestPlanExample {

    public static void main(String[] args) throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(args[0]));
        for (BestPlan.Entry entry : BestPlan.of(net).getEntries()) {
            System.out.println(entry.getNode().getName() + ": " + entry.getStatus()
                    + ", assumes " + entry.getAssumedChoices());
            if (entry.getStatus() == BestPlan.Status.BEST_FOR_EACH_RESULT) {
                for (BestPlan.Result result : entry.getResults()) {
                    System.out.println("  " + result.getGiven() + ": best " + result.getBest());
                }
            } else {
                System.out.println("  " + Arrays.toString(rounded(entry.getValues())) + " " + entry.getBest());
            }
        }
    }

    private static double[] rounded(double[] values) {
        for (int i = 0; i < values.length; i++) {
            values[i] = Math.round(values[i] * 100) / 100.0;
        }
        return values;
    }
}
```

Run it the same way, with `examples/bn/net/oil-wildcatter.net`:

```text title="Output"
Test: EXPECTED_UTILITIES, assumes {}
  [22.5, 20.0] [yes]
Seismic: PROBABILITIES, assumes {Test=yes}
  [0.24, 0.35, 0.41] []
Drill: BEST_FOR_EACH_RESULT, assumes {Test=yes}
  {Seismic=closed}: best [yes]
  {Seismic=open}: best [yes]
  {Seismic=diffuse}: best [no]
```

- `Seismic` has its probabilities *if she tests*, and `getAssumedChoices()` says so.
- `Drill` has its best choice for each result of `Seismic`. A result with probability 0 is left out.
- Only the next decision is filled in. The decisions after it are `DECIDE_FIRST`, and `getDecision()` says which
  decision to make first. In a very large diagram every node can be `TOO_LARGE`: then there are no numbers from
  `BestPlan`, and `getDecision()` is null. It can help to enter what is already known, because there are fewer
  results then.
- From UnBBayes 4.54.0, decisions without an order between them are planned too, where the arcs show that the order makes no difference.
  `DecisionOrder.of(net.getNodes())` has the order that UnBBayes chose, and `getChosenText()` says which decision the plan starts
  with. Where the order can matter, `BestPlan.of` and `JunctionTreeAlgorithm.run()` refuse with a message that names the two decisions.
- If two choices are equally good, `getBest()` has both, and what follows is a `TIE`, without numbers.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- Change the cost of the test with `((UtilityNode) net.getNode("Cost")).getProbabilityFunction().setValue(0, -30)`
  before compiling, and see when testing stops being worth it.

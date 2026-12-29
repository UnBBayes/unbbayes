# Try subjective Bayesian networks with the API

This is [Try subjective Bayesian networks](sbn.md) without the editor: a Java program that opens the same
network with its counts, prints the opinions of the Opinion Table tab, compiles it with Monte-Carlo SBN and
asks what an alarm says about an intruder. Use it to run SBNs in your own programs.

*Em português: [Experimentar as redes bayesianas subjetivas com a API](../pt/sbn-api.md).*

!!! warning "Experimental"
    The SBN plug-in is **experimental**: it works for the steps below, but it has rough edges (see the
    [known issues](sbn.md#known-issues) of the GUI tutorial) and may change.

<!-- api-tutorial: plugin=unbbayes.prs.sbn.plugin main=SubjectiveNetwork args=modules/unbbayes.prs.sbn/plugin/examples/intruder.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed SBN ZIP,
     runs it and compares its output with the Output block, on every build (#504, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the SBN
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The SBN plug-in, `unbbayes.prs.sbn.plugin-<version>-dist.zip` from the same release, and the Learning plug-in
  1.17.0 or later, `unbbayes.learning-1.18.0-dist.zip` from Learning's own release, [learning-v1.18.0](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v1.18.0), both unzipped
  into the `plugins/` folder
  ([Install the SBN plug-in](sbn.md#install-the-sbn-plug-in)). The SBN folder's `examples/` has the network,
  `intruder.net` (described in [The network](sbn.md#the-network)).

## The program

Save it as `SubjectiveNetwork.java` in your UnBBayes folder.

```java title="SubjectiveNetwork.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.sbn.IOpinionTableBuilder;
import unbbayes.prs.sbn.IterativeJunctionTreeSBNAlgorithm;

/** Opens intruder.net with its counts, shows opinions, and asks what an alarm says about an intruder. */
public class SubjectiveNetwork {

    /** How many Monte Carlo runs to average after the evidence. */
    static final int RUNS = 10000;

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "intruder.net");

        // 1. Open the network with the reader that keeps the counts: NET (Dirichlet dist.)
        ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);

        // 2. The opinions the counts give, as in the Opinion Table tab
        printOpinions(net, "Intruder");
        printOpinions(net, "Alarm");

        // 3. Compile with Monte-Carlo SBN: each node gets an "uncertainty" state
        IterativeJunctionTreeSBNAlgorithm sbn = new IterativeJunctionTreeSBNAlgorithm();
        sbn.setSeed(1); // a fixed seed: the same opinions on every run
        sbn.setNet(net);
        sbn.run();
        System.out.println("After Compile:");
        printMarginals(net);

        // 4. The alarm is on. Monte Carlo: every run differs a little, so average many runs
        double[][] sums = new double[net.getNodeCount()][];
        for (int run = 0; run < RUNS; run++) {
            ProbabilisticNetwork fresh = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
            IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
            algorithm.setNet(fresh);
            algorithm.run();
            TreeVariable alarm = (TreeVariable) fresh.getNode("Alarm");
            alarm.addFinding(alarm.getStateIndex("on"));
            algorithm.propagate();
            for (int i = 0; i < fresh.getNodeCount(); i++) {
                TreeVariable node = (TreeVariable) fresh.getNodeAt(i);
                if (sums[i] == null) {
                    sums[i] = new double[node.getStatesSize()];
                }
                for (int s = 0; s < node.getStatesSize(); s++) {
                    sums[i][s] += node.getMarginalAt(s);
                }
            }
        }
        System.out.println("Given Alarm = on, average of " + RUNS + " runs, to the nearest 5 %:");
        for (int i = 0; i < net.getNodeCount(); i++) {
            Node node = net.getNodeAt(i);
            for (int s = 0; s < node.getStatesSize(); s++) {
                long nearest5 = 5 * Math.round(100 * sums[i][s] / RUNS / 5);
                System.out.println(String.format(Locale.ROOT, "  %-9s %-12s %3d %%", node.getName(),
                        node.getStateAt(s), nearest5));
            }
        }
    }

    /** Prints a node's opinion table: one column per state of its parents, uncertainty last. */
    private static void printOpinions(ProbabilisticNetwork net, String name) {
        IOpinionTableBuilder builder = IOpinionTableBuilder.newInstance();
        builder.loadProbabilityFunction(
                (IProbabilityFunction) net.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + name));
        PotentialTable opinions = (PotentialTable) builder.getOpinionTable();
        Node node = (Node) opinions.getVariableAt(0);
        int rows = node.getStatesSize();
        System.out.println("Opinions of " + name + ":");
        for (int column = 0; column < opinions.tableSize() / rows; column++) {
            StringBuilder line = new StringBuilder(opinions.getVariablesSize() > 1 ? "  " : " ");
            if (opinions.getVariablesSize() > 1) {
                Node parent = (Node) opinions.getVariableAt(1);
                line.append(String.format("%s = %-8s", parent.getName(), parent.getStateAt(column)));
            }
            for (int row = 0; row < rows; row++) {
                line.append(String.format(Locale.ROOT, " %s %.4f", node.getStateAt(row),
                        opinions.getValue(column * rows + row)));
            }
            System.out.println(line);
        }
    }

    /** Prints P(node = state) for every node and state, the uncertainty included. */
    private static void printMarginals(ProbabilisticNetwork net) {
        for (Node node : net.getNodes()) {
            for (int s = 0; s < node.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "  %-9s %-12s %6.2f %%", node.getName(),
                        node.getStateAt(s), 100 * ((TreeVariable) node).getMarginalAt(s)));
            }
        }
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by each plug-in's version (the names of their folders in
`plugins/`). The SBN plug-in also needs the Learning jar and the jars in its own `lib/` folder, so the class
path takes every jar under `plugins/`:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
javac -cp "$CP" SubjectiveNetwork.java
java -cp ".:$CP" SubjectiveNetwork plugins/unbbayes.prs.sbn.plugin-<version>/examples/intruder.net
```

On Windows, separate the class path with `;` instead of `:` and list the jars yourself. The program prints
log lines on the error output first; they are harmless. It takes a few seconds: it runs the network 10,000
times.

```text title="Output"
Opinions of Intruder:
  absent 0.5833 present 0.2500 uncertainty 0.1667
Opinions of Alarm:
  Intruder = absent   off 0.6667 on 0.1111 uncertainty 0.2222
  Intruder = present  off 0.2000 on 0.4000 uncertainty 0.4000
After Compile:
  Intruder  absent        56.01 %
  Intruder  present       25.87 %
  Intruder  uncertainty   18.12 %
  Alarm     off           55.08 %
  Alarm     on            31.19 %
  Alarm     uncertainty   13.73 %
  Dog       quiet         39.01 %
  Dog       barks         45.97 %
  Dog       uncertainty   15.03 %
Given Alarm = on, average of 10000 runs, to the nearest 5 %:
  Intruder  absent        20 %
  Intruder  present       35 %
  Intruder  uncertainty   45 %
  Alarm     off            0 %
  Alarm     on           100 %
  Alarm     uncertainty    0 %
  Dog       quiet         30 %
  Dog       barks         50 %
  Dog       uncertainty   25 %
```

The opinions of the first block are those of step 2 of [the GUI tutorial](sbn.md). After Compile, each node shows the
opinions that sampling gives with seed 1; the table of step 3 of that tutorial is their average over many runs. The last block is the table of step 4, rounded to the nearest 5 %: Monte Carlo
gives slightly different averages on every run, and this rounding makes the output the same each time.

## How it works

1. **Open the network.** `CountCompatibleNetIO` is the reader **NET (Dirichlet dist.)**. It reads the tables
   as counts and keeps them as network properties named `CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX` plus
   the node's name; the nodes' probability tables are the counts divided by their totals.
2. **Read the opinions.** `IOpinionTableBuilder` turns a count table into an opinion table, as the
   **Opinion Table** tab does: one column per state of the parents, each state's count divided by the total
   plus the number of states, and the uncertainty last.
3. **Compile.** `IterativeJunctionTreeSBNAlgorithm` is **Monte-Carlo SBN**. `run()` compiles a copy of the
   network, adds an `uncertainty` state to every node of yours and propagates once, so the nodes show their
   opinions before any evidence.
4. **Enter evidence and propagate.** `addFinding(state)` sets Alarm to on. `propagate()` draws 100 sets of
   tables from the counts (Dirichlet distributions), runs the junction tree with each, and turns the spread
   of the results into an opinion per node. The program does that 10,000 times, each on a fresh copy, and
   averages.

## Repeatable results

Since SBN 0.2.0 ([#561](https://github.com/UnBBayes/unbbayes/issues/561)) you can seed the sampling. Call
`setSeed` before `run()`, and the same network with the same evidence gives the same numbers on every run;
`setMaxIterations` sets how many sets of tables `propagate()` draws (100 by default):

```java
IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
algorithm.setSeed(42);
algorithm.setMaxIterations(1000);
algorithm.setNet(fresh);
algorithm.run();
```

With a seed, one run is enough where the program above averages 10,000. The GUI has no setting for these yet
([#296](https://github.com/UnBBayes/unbbayes/issues/296)).

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Learn a network from data with the API](learning-api.md): where counts can come from.

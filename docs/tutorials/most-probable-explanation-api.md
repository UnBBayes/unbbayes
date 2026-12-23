# Find the most probable explanation with the API

This is [Find the most probable explanation](most-probable-explanation.md) without the editor: a Java program
that opens the *Asia* network, enters a positive X-ray and asks the *JunctionTreeLPEAlgorithm* plug-in for the
most probable and the least probable explanation, with their probabilities. Use it to explain cases in your own
programs, or many cases at once.

*Em português: [Encontrar a explicação mais provável com a API](../pt/explicacao-mais-provavel-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm main=MostProbableExplanation args=examples/bn/net/asia.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed plug-in ZIP,
     runs it and compares its output with the Output block, on every build (#419, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the plug-in's
    ZIP (and the incremental junction tree ZIP it needs) into a fresh UnBBayes download, compiles the program on
    this page against it, runs it and checks that it prints exactly the output shown here. See
    [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar`, the `lib/` folder and `examples/bn/net/asia.net`.
- The plug-in and the incremental junction tree it is built on, unzipped into the `plugins/` folder
  ([Install the plug-in](most-probable-explanation.md#install-the-plug-in)). Their jars are
  `plugins/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-<version>/*.jar` and
  `plugins/unbbayes.prs.bn.incrementalJT-<version>/*.jar`.

## The program

Save it as `MostProbableExplanation.java` in your UnBBayes folder.

```java title="MostProbableExplanation.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;

/** Finds the most and the least probable explanation of a positive X-ray in the Asia network. */
public class MostProbableExplanation {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "asia.net");

        // 1. The probability of the evidence, X = yes, with the ordinary junction tree
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        JunctionTreeAlgorithm junctionTree = new JunctionTreeAlgorithm(net);
        junctionTree.run();
        xrayPositive(net, junctionTree);
        float evidence = net.PET();
        System.out.println(String.format(Locale.ROOT, "P(X = yes) = %.2f %%", 100 * evidence));

        // 2. The most probable explanation: the MAP algorithm over every node
        explain("Most probable explanation", new JunctionTreeMAPAlgorithm(), file, evidence);

        // 3. The least probable explanation that is still possible
        explain("Least probable explanation", new JunctionTreeLPEAlgorithm(), file, evidence);
    }

    /**
     * Compiles the network with the algorithm, enters X = yes and prints the explanation the algorithm finds,
     * with its probability.
     */
    private static void explain(String title, JunctionTreeMAPAlgorithm algorithm, File file, float evidence)
            throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        // enter the explanation as evidence, instead of marking its states as 100 % as the editor does
        algorithm.setToCalculateProbOfNonMPE(false);
        algorithm.setNetwork(net);
        algorithm.run();
        xrayPositive(net, algorithm);

        System.out.println(title + ", given X = yes:");
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            System.out.println(String.format("  %s = %-3s  (%s)", node.getName(),
                    node.getStateAt(node.getEvidence()), node.getDescription()));
        }
        // with every node set, the probability of the evidence is the probability of the explanation
        float joint = net.PET();
        System.out.println(String.format(Locale.ROOT, "  P(explanation, X = yes) = %.3g %%", 100 * joint));
        System.out.println(String.format(Locale.ROOT, "  P(explanation | X = yes) = %.3g %%",
                100 * joint / evidence));
    }

    /** Enters X = yes and propagates. */
    private static void xrayPositive(ProbabilisticNetwork net, JunctionTreeAlgorithm algorithm) {
        ProbabilisticNode xray = (ProbabilisticNode) net.getNode("X");
        xray.addFinding(0); // the states of X are yes, no
        algorithm.propagate();
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<lpe>` and `<ijt>` replaced by the plug-ins' versions (the names of their
folders in `plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-<lpe>/*:plugins/unbbayes.prs.bn.incrementalJT-<ijt>/*"
javac -cp "$CP" MostProbableExplanation.java
java -cp ".:$CP" MostProbableExplanation examples/bn/net/asia.net
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines and
the line `Current version returns only 1 MPE` on the error output; they are harmless
([#537](https://github.com/UnBBayes/unbbayes/issues/537)).

```text title="Output"
P(X = yes) = 11.03 %
Most probable explanation, given X = yes:
  X = yes  (Positive X-ray?)
  B = yes  (Has bronchitis)
  D = yes  (Dyspnoea?)
  A = no   (Visit to Asia?)
  S = yes  (Smoker?)
  L = yes  (Has lung cancer)
  T = no   (Has tuberculosis)
  E = yes  (Tuberculosis or cancer)
  P(explanation, X = yes) = 2.59 %
  P(explanation | X = yes) = 23.5 %
Least probable explanation, given X = yes:
  X = yes  (Positive X-ray?)
  B = yes  (Has bronchitis)
  D = no   (Dyspnoea?)
  A = yes  (Visit to Asia?)
  S = no   (Smoker?)
  L = yes  (Has lung cancer)
  T = yes  (Has tuberculosis)
  E = yes  (Tuberculosis or cancer)
  P(explanation, X = yes) = 7.35e-06 %
  P(explanation | X = yes) = 6.66e-05 %
```

These are the explanations of steps 3 and 4 of [the GUI tutorial](most-probable-explanation.md), and the same
probabilities, here with three significant digits.

## How it works

1. **The probability of the evidence.** The ordinary `JunctionTreeAlgorithm` compiles the network;
   `addFinding(0)` sets X to its first state, `yes`, `propagate()` updates the network, and `PET()` is the
   probability of all the evidence entered, here P(X = yes).
2. **The most probable explanation.** `JunctionTreeMAPAlgorithm` is **Maximum a Posteriori** in the editor's
   Global Option dialog. It compiles a junction tree that *maximizes* over the states instead of adding them up,
   so propagating the evidence finds the most likely state of every node *together*. With
   `setNodesToIgnore(nodes)` it considers only the other nodes (MAP), as unchecking nodes in the dialog does.
3. **The least probable explanation.** `JunctionTreeLPEAlgorithm`, **Junction Tree Least PE** in the dialog,
   *minimizes* instead, skipping the impossible combinations (probability 0).
4. **Two ways to show it.** By default (`setToCalculateProbOfNonMPE(true)`, the editor's way) each node's
   explanation state gets 100 % and the other states a relative value. With `false`, as here, the algorithm
   enters the explanation as evidence on every node and propagates: `getEvidence()` gives each node's state,
   and `PET()`, the probability of all the evidence, is the probability of the explanation together with
   X = yes. Divided by P(X = yes), it is the probability of the explanation once the X-ray is known.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Inference and learning algorithms](../reference/algorithms.md).

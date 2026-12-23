# Approximate inference with the API

This is [Approximate inference](approximate-inference.md) without the editor: a Java program that draws
10,000 cases from the *Asia* network by logic sampling, then estimates the probabilities given a positive
X-ray (`X = yes`) by likelihood weighting and by Gibbs sampling, prints each estimate next to the exact
value of the junction tree, and prints the check of the Gibbs chains. Unlike the editor, the API lets you fix the random seed, so the program prints the
same numbers on every run: the numbers of [the GUI tutorial](approximate-inference.md), whose screenshots use
the same seed.

*Em português: [Inferência aproximada com a API](../pt/inferencia-aproximada-api.md).*

<!-- api-tutorial: plugin=unbbayes.simulation.sampling.GibbsSampling,unbbayes.simulation.likelihoodweighting.inference main=ApproximateInference args=examples/bn/net/asia.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Gibbs and
     likelihood weighting ZIPs (each brings the Monte Carlo plug-in), runs it and compares its output with the
     Output block, on every build (#416, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the
    sampling plug-ins' ZIPs into a fresh UnBBayes download, compiles the program on this page against them,
    runs it and checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar`, the `lib/` folder, and the network `examples/bn/net/asia.net`.
- The three sampling plug-ins unzipped into the `plugins/` folder
  ([Install the sampling plug-ins](approximate-inference.md#install-the-sampling-plug-ins)). Their jars hold
  the samplers: `MatrixMonteCarloSampling` and `LikelihoodWeightingSampling` come with UnBBayes itself,
  `LikelihoodWeightingInference` with the likelihood weighting plug-in and `GibbsSampling` with the Gibbs
  plug-in.

## The program

Save it as `ApproximateInference.java` in your UnBBayes folder.

```java title="ApproximateInference.java"
import java.io.File;
import java.util.Locale;
import java.util.Random;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.simulation.sampling.GibbsSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Estimates the probabilities of the Asia network by sampling, and compares them with the exact ones. */
public class ApproximateInference {

    /** The seed of every sampler: the same seed gives the same numbers on every run. */
    static final long SEED = 417;

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "examples/bn/net/asia.net");

        // 1. Logic sampling: 10,000 cases drawn from the network, parents first
        ProbabilisticNetwork exactPrior = load(file);
        new JunctionTreeAlgorithm(exactPrior).run();
        ProbabilisticNetwork net = load(file);
        MatrixMonteCarloSampling logic = new MatrixMonteCarloSampling();
        logic.setRandom(new Random(SEED));
        logic.start(net, 10000);
        byte[][] cases = logic.getSampledStatesMatrix();
        System.out.println("Logic sampling, " + cases.length + " cases: P(yes) and the share of cases with yes");
        System.out.println(String.format("%-5s %8s %13s", "Node", "Exact", "In the cases"));
        for (int column = 0; column < logic.getSamplingNodeOrderQueue().size(); column++) {
            Node node = logic.getSamplingNodeOrderQueue().get(column);
            int yes = 0;
            for (byte[] c : cases) {
                if (c[column] == 0) { // state 0 is yes
                    yes++;
                }
            }
            System.out.println(String.format(Locale.ROOT, "%-5s %6.2f %% %11.2f %%", node.getName(),
                    100 * yes(exactPrior, node.getName()), 100.0 * yes / cases.length));
        }

        // 2. P(yes | X = yes): exact, by likelihood weighting (100,000 trials) and by Gibbs sampling (defaults)
        ProbabilisticNetwork exact = load(file);
        JunctionTreeAlgorithm junctionTree = new JunctionTreeAlgorithm(exact);
        junctionTree.run();
        enterXRay(exact);
        junctionTree.propagate();

        LikelihoodWeightingInference likelihoodWeighting = new LikelihoodWeightingInference();
        likelihoodWeighting.setNTrials(100000);
        LikelihoodWeightingSampling sampler = new LikelihoodWeightingSampling();
        sampler.setRandom(new Random(SEED));
        likelihoodWeighting.setLikelihoodWeightingSampler(sampler);
        ProbabilisticNetwork byLikelihoodWeighting = compileAndEnterXRay(file, likelihoodWeighting);

        GibbsSampling gibbs = new GibbsSampling(); // 4 chains, at most 1,000,000 trials
        gibbs.setRandom(new Random(SEED));
        ProbabilisticNetwork byGibbs = compileAndEnterXRay(file, gibbs);

        System.out.println();
        System.out.println("P(yes | X = yes)");
        System.out.println(String.format("%-5s %8s %13s %8s", "Node", "Exact", "Likelihood w.", "Gibbs"));
        for (Node node : exact.getNodes()) {
            if (!node.getName().equals("X")) {
                System.out.println(String.format(Locale.ROOT, "%-5s %6.2f %% %11.2f %% %6.2f %%", node.getName(),
                        100 * yes(exact, node.getName()), 100 * yes(byLikelihoodWeighting, node.getName()),
                        100 * yes(byGibbs, node.getName())));
            }
        }

        // 3. The check of the Gibbs chains: do they agree, and how precise is the estimate?
        System.out.println();
        System.out.println(String.format(Locale.ROOT, "Gibbs: %d chains of %d sweeps, largest R-hat %.3f,",
                gibbs.getChains(), gibbs.getSweepsPerChain(), gibbs.getLargestRHat()));
        System.out.println(String.format(Locale.ROOT, "largest standard error %.2f points, reliable: %b",
                100 * gibbs.getLargestStandardError(), gibbs.isReliable()));
    }

    /** What the editor does: Compile runs the algorithm, Propagate evidence runs it again with X = yes. */
    static ProbabilisticNetwork compileAndEnterXRay(File file, IInferenceAlgorithm algorithm) throws Exception {
        ProbabilisticNetwork net = load(file);
        algorithm.setNetwork(net);
        algorithm.run();
        enterXRay(net);
        algorithm.propagate();
        return net;
    }

    static void enterXRay(ProbabilisticNetwork net) {
        ((ProbabilisticNode) net.getNode("X")).addFinding(0); // state 0 is yes
    }

    static float yes(ProbabilisticNetwork net, String node) {
        return ((ProbabilisticNode) net.getNode(node)).getMarginalAt(0);
    }

    static ProbabilisticNetwork load(File file) throws Exception {
        return (ProbabilisticNetwork) new NetIO().load(file);
    }
}
```

## Compile and run it

In your UnBBayes folder, with each `<version>` replaced by the plug-in's version (the names of its folders in
`plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.simulation.montecarlo.sampling-<version>/*"
CP="$CP:plugins/unbbayes.simulation.likelihoodweighting.inference-<version>/*"
CP="$CP:plugins/unbbayes.simulation.sampling.GibbsSampling-<version>/*"
javac -cp "$CP" ApproximateInference.java
java -cp ".:$CP" ApproximateInference examples/bn/net/asia.net
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines on the
error output first; they are harmless.

```text title="Output"
Logic sampling, 10000 cases: P(yes) and the share of cases with yes
Node     Exact  In the cases
A       1.00 %        0.93 %
S      50.00 %       49.02 %
B      45.00 %       45.21 %
L       5.50 %        5.33 %
T       1.04 %        0.76 %
E       6.48 %        6.06 %
X      11.03 %       10.44 %
D      43.60 %       43.52 %

P(yes | X = yes)
Node     Exact Likelihood w.    Gibbs
B      50.63 %       50.34 %  50.67 %
D      64.08 %       63.57 %  63.97 %
A       1.32 %        1.38 %   1.31 %
S      68.78 %       69.25 %  68.75 %
L      48.87 %       48.82 %  48.70 %
T       9.24 %        9.29 %   9.06 %
E      57.60 %       57.63 %  57.50 %

Gibbs: 4 chains of 8448 sweeps, largest R-hat 1.000,
largest standard error 0.49 points, reliable: true
```

The first table is step 1 of [the GUI tutorial](approximate-inference.md); the second has its likelihood
weighting and Gibbs columns; the last two lines are the check of the Gibbs chains. The nodes come in a different order: the order of each sampler, or of the network
file.

## How it works

1. **Logic sampling.** `MatrixMonteCarloSampling.start(net, 10000)` draws 10,000 cases, parents before
   children. `getSampledStatesMatrix()` has one row per case and one column per node, in the order of
   `getSamplingNodeOrderQueue()`; each cell is a state index (0 is `yes` in *Asia*). The editor writes this
   matrix to a text file. It ignores evidence.
2. **Seeds.** Every sampler draws its random numbers from a `java.util.Random`, which `setRandom` replaces:
   `new Random(417)` makes the run repeatable. Without it, each run gives other numbers, within the
   tolerances the GUI page states.
3. **Likelihood weighting.** `LikelihoodWeightingInference` is the algorithm the editor runs when you choose
   **Likelihood weighting** in **Global Option**. `setNTrials` is the sample size of that dialog; the sampler
   that draws the cases is a `LikelihoodWeightingSampling`, set with `setLikelihoodWeightingSampler`.
4. **Gibbs.** `GibbsSampling` is both the sampler and the algorithm. By default it runs four chains
   (`setChains`), each started from a case that agrees with the evidence; each step draws a node together
   with its block (its children without evidence, and the other parents of its children with evidence). The
   first half of each chain is burn-in. `setSampleSize` is an upper limit on the steps of all chains together
   (1,000,000 by default): sampling stops earlier once the chains agree (largest R-hat at most 1.01) and every
   standard error is at most `getTargetStandardError()`, half a point. A sweep changes every node once.
5. **Compile and propagate.** Both are `IInferenceAlgorithm`s, used as the editor uses them: `setNetwork` and
   `run()` when you click **Compile**, then `addFinding` and `propagate()` when you enter `X = yes` and click
   **Propagate evidence**. Each call samples again; the marginals, `getMarginalAt(state)`, are the estimates.
6. **Is the answer reliable?** `isReliable()` is true when the largest R-hat is at most 1.05 and every
   standard error at most 2 points; `getLargestRHat()`, `getLargestStandardError()` and
   `getSweepsPerChain()` give the numbers. In the editor, an unreliable run shows a warning.
   `setChains(1)` runs the single chain of the old plug-in, which has no such check: on *Asia* it gives
   `L` 0 %, as its chain cannot leave `E = no` (#550).

The Gibbs column is within the tolerance of the exact one, and the chains agree. Why a single chain gets stuck
on *Asia*, and how the blocks and the check avoid it, is in
[the GUI tutorial](approximate-inference.md#3-gibbs-sampling)
([#550](https://github.com/UnBBayes/unbbayes/issues/550)).

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- Change `SEED`, or the sample sizes, and watch the estimates move around the exact values. Try
  `gibbs.setChains(1)` and watch `L` drop to 0 %.

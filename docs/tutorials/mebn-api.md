# A first MEBN query with the API

This is [A first MEBN model and query](mebn.md) without the editor: a Java program that opens the *Starship*
MTheory, loads the same situation, asks how much danger our starship ST0 is in at time T0, adds the finding
that ST3 is a freighter and asks again. Use it to query MTheories from your own programs, for example for many
situations at once. Two more programs use the SSBN algorithms of the
[Noisy-MAX](#another-ssbn-algorithm-noisy-max) and [Gibbs sampling](#another-ssbn-algorithm-gibbs-sampling)
plug-ins, another asks the same kind of question in a few lines with
[`HeadlessMebn`](#headless-queries-in-a-few-lines) (MEBN plug-in 1.22.0 and later), and the last one
[stops a query that takes too long](#stop-a-query-that-takes-too-long) (1.24.0 and later).

*Em português: [Um primeiro modelo MEBN e uma consulta com a API](../pt/mebn-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.mebn main=MebnQuery args=modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MEBN ZIP,
     runs it and compares its output with the Output block, on every build (#420, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the MEBN
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. It does the same for the
    [Noisy-MAX](#another-ssbn-algorithm-noisy-max) and [Gibbs sampling](#another-ssbn-algorithm-gibbs-sampling)
    programs, each on its own plug-in's ZIP. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The MEBN plug-in, `unbbayes.prs.mebn-<version>-dist.zip` from the same release, unzipped into the `plugins/`
  folder ([Install the MEBN plug-in](mebn.md#install-the-mebn-plug-in)). Its folder
  `plugins/unbbayes.prs.mebn-<version>/` has the MEBN classes in `unbbayes.prs.mebn-<version>.jar`, the
  libraries they need (PowerLoom, Protégé, Jena...) in `lib/`, and the example in
  `examples/mebn/StarTrek/` (described in [The model](mebn.md#the-model)).

## The program

Save it as `MebnQuery.java` in your UnBBayes folder.

```java title="MebnQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Opens the Starship MTheory, loads a situation and asks how dangerous it is for our own starship. */
public class MebnQuery {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        // 1. The MTheory (StarTrek.ubf, with StarTrek.owl next to it) and the situation (a PowerLoom file)
        MultiEntityBayesianNetwork mtheory =
                (MultiEntityBayesianNetwork) UbfIO.getInstance().load(new File(args[0]));
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        service.fillKnowledgeBase(mtheory, kb);
        kb.loadModule(new File(args[1]), true);
        // copy the situation's entities and findings into the MTheory, as Load Knowledge Base does
        int findings = 0;
        for (ResidentNode node : mtheory.getDomainResidentNodes()) {
            kb.fillFindings(node);
            findings += node.getRandomVariableFindingList().size();
        }
        System.out.println("Loaded " + mtheory.getObjectEntityContainer().getListEntityInstances().size()
                + " entities and " + findings + " findings.");

        // 2. The query DangerToSelf(ST0, T0): the SSBN for our starship at time T0
        Query query = service.createQuery(mtheory, "DangerToSelf", "ST0", "T0");
        SSBN ssbn = quietly(service, mtheory, kb, query);
        System.out.println("Situation 1, an SSBN of " + ssbn.getNetwork().getNodeCount() + " nodes:");
        print(ssbn);

        // 3. A new finding, StarshipClass(ST3) = Freighter, and the same query again
        ResidentNode starshipClass = mtheory.getDomainResidentNode("StarshipClass");
        ObjectEntityInstance st3 = mtheory.getObjectEntityContainer().getEntityInstanceByName("ST3");
        starshipClass.addRandomVariableFinding(new RandomVariableFinding(starshipClass,
                new ObjectEntityInstance[] { st3 }, state(starshipClass, "Freighter"), mtheory));
        query = service.createQuery(mtheory, "DangerToSelf", "ST0", "T0");
        ssbn = quietly(service, mtheory, kb, query);
        System.out.println("With StarshipClass(ST3) = Freighter:");
        print(ssbn);
    }

    /** Runs the query; old versions of the algorithm print a trace on standard output, so that is muted meanwhile. */
    private static SSBN quietly(MEBNQueryService service, MultiEntityBayesianNetwork mtheory, KnowledgeBase kb,
            Query query) throws Exception {
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return service.executeQuery(mtheory, kb, newGenerator(), Collections.singletonList(query));
        } finally {
            System.setOut(out);
        }
    }

    /** The default SSBN algorithm of the editor (Laskey's), with all its steps. */
    private static LaskeySSBNGenerator newGenerator() {
        LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
        LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
        generator.setBuilderStructure(BuilderStructureImpl.newInstance());
        return generator;
    }

    /** Prints the danger to our starship and the harm potential of each other starship, sorted by name. */
    private static void print(SSBN ssbn) {
        List<String> lines = new ArrayList<String>();
        for (Node node : ssbn.getNetwork().getNodes()) {
            if (!node.getName().startsWith("DangerToSelf") && !node.getName().startsWith("HarmPotential")) {
                continue;
            }
            ProbabilisticNode n = (ProbabilisticNode) node;
            for (int s = 0; s < n.getStatesSize(); s++) {
                lines.add(String.format(Locale.ROOT, "  %-22s %-6s %6.2f %%",
                        n.getName(), n.getStateAt(s), 100 * n.getMarginalAt(s)));
            }
        }
        Collections.sort(lines);
        for (String line : lines) {
            System.out.println(line);
        }
    }

    private static Entity state(ResidentNode node, String name) {
        for (StateLink link : node.getPossibleValueLinkList()) {
            if (link.getState().getName().equals(name)) {
                return link.getState();
            }
        }
        throw new IllegalArgumentException(node.getName() + " has no state " + name);
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
M=plugins/unbbayes.prs.mebn-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*" MebnQuery.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*" MebnQuery \
    $M/examples/mebn/StarTrek/StarTrek.ubf $M/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm
```

On Windows, separate the class path with `;` instead of `:`. Before its own lines, the program prints
`INFO` lines from the plug-in loader, and `log4j:WARN` and Protégé `INFO` lines on the error output; they are
harmless. To keep the loader's lines out of the standard output, add `-Dlog4j.configuration=file:/dev/null`
after `java`.

```text title="Output"
Loaded 16 entities and 36 findings.
Situation 1, an SSBN of 42 nodes:
  DangerToSelf__ST0_T0   Hi      13.75 %
  DangerToSelf__ST0_T0   Low      4.76 %
  DangerToSelf__ST0_T0   Medium   7.05 %
  DangerToSelf__ST0_T0   Un      74.43 %
  HarmPotential__st1_T0  absurd   0.00 %
  HarmPotential__st1_T0  false   95.00 %
  HarmPotential__st1_T0  true     5.00 %
  HarmPotential__st2_T0  absurd   0.00 %
  HarmPotential__st2_T0  false    0.00 %
  HarmPotential__st2_T0  true   100.00 %
  HarmPotential__st3_T0  absurd   0.00 %
  HarmPotential__st3_T0  false   51.77 %
  HarmPotential__st3_T0  true    48.23 %
  HarmPotential__st4_T0  absurd   0.00 %
  HarmPotential__st4_T0  false    9.19 %
  HarmPotential__st4_T0  true    90.81 %
With StarshipClass(ST3) = Freighter:
  DangerToSelf__ST0_T0   Hi      15.10 %
  DangerToSelf__ST0_T0   Low      5.83 %
  DangerToSelf__ST0_T0   Medium   8.00 %
  DangerToSelf__ST0_T0   Un      71.08 %
  HarmPotential__st1_T0  absurd   0.00 %
  HarmPotential__st1_T0  false   95.00 %
  HarmPotential__st1_T0  true     5.00 %
  HarmPotential__st2_T0  absurd   0.00 %
  HarmPotential__st2_T0  false    0.00 %
  HarmPotential__st2_T0  true   100.00 %
  HarmPotential__st3_T0  absurd   0.00 %
  HarmPotential__st3_T0  false   99.00 %
  HarmPotential__st3_T0  true     1.00 %
  HarmPotential__st4_T0  absurd   0.00 %
  HarmPotential__st4_T0  false    9.19 %
  HarmPotential__st4_T0  true    90.81 %
```

These are the probabilities of steps 3 and 4 of [the GUI tutorial](mebn.md), with every state. Two of the 42 nodes are helper nodes, which say in
which zone the starship ST0 counts. The window doesn't show them, and `ssbn.getHelperNodes()` lists them.

!!! note "74.51 % or 74.58 % instead of 74.43 %?"
    You have an earlier version of MEBN: 1.23.3 answers 74.51 %, and 1.23.2 and older answer 74.58 %. Their example model has a
    typing mistake in the script of `SRDistance`, so a sensor report says nothing about the distance of a ship
    ([#3149](https://github.com/UnBBayes/unbbayes/issues/3149)). Versions before 1.23.3 also change the order of the time steps when they
    load the situation ([#3311](https://github.com/UnBBayes/unbbayes/issues/3311)). MEBN 1.24.0 has neither fault.

## How it works

1. **Open the MTheory.** `UbfIO` reads the `.ubf` file and the PR-OWL file it names (`StarTrek.owl`, in the
   same folder) into a `MultiEntityBayesianNetwork`.
2. **Load the situation.** A query reads its facts from a knowledge base, here PowerLoom (`PowerLoomKB`).
   `MEBNQueryService.fillKnowledgeBase` puts the MTheory's entities and random variables into it,
   `loadModule` adds the situation file, and `fillFindings` copies each random variable's findings back into
   the MTheory, as **Load Knowledge Base** does. They are the findings of the findings pane.
3. **Query.** `createQuery` names a resident node and one entity per argument, in order.
   `executeQuery` fills the knowledge base again from the MTheory (so findings added since count), builds the
   SSBN with the generator, and compiles it. `LaskeySSBNGenerator` is the editor's **Default Algorithm**.
   The SSBN's nodes are ordinary `ProbabilisticNode`s, named `<RandomVariable>__<argument>_<argument>`.
   Old versions of the algorithm print a long trace on standard output
   ([#557](https://github.com/UnBBayes/unbbayes/issues/557)), so the program mutes it while the query runs.
4. **Add a finding.** A `RandomVariableFinding` (a random variable, its arguments and a state) added to the
   resident node is what **Add finding** in the findings pane creates. The next query sees it.

The editor's other SSBN algorithms are generators too: the next two programs use them.

## Another SSBN algorithm: Noisy-MAX

This is [section 5](mebn.md#5-another-ssbn-algorithm-noisy-max) of the GUI tutorial: the query **OR(a)** of
`or.ubf`, with the Default Algorithm and with **NoisyMaxSSBN**.

<!-- api-tutorial: plugin=unbbayes.prs.mebn.ssbn.noisymax main=MebnNoisyMax args=modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf -->
<!-- run-api-tutorials.sh runs this program on the installed Noisy-MAX ZIP, with the MEBN plug-in it needs (#691). -->

You need the MEBN Noisy-MAX plug-in, `unbbayes.prs.mebn.ssbn.noisymax-<version>-dist.zip`, unzipped into
`plugins/` next to the MEBN plug-in, and the Noisy-MAX plug-in for Bayesian networks it builds on,
`unbbayes.prs.bn.inference.extension.NoisyMax-<version>-dist.zip`. The MEBN Noisy-MAX folder's `examples/`
has `or.ubf` and `or.owl`. Save the program as `MebnNoisyMax.java`.

```java title="MebnNoisyMax.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.extension.noisyMax.NoisyMaxSSBNAlgorithm;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Asks OR(a) of or.ubf with the Default Algorithm and with NoisyMaxSSBN, and compares the two SSBNs. */
public class MebnNoisyMax {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        File file = new File(args[0]);
        query("Default Algorithm", file, new LaskeySSBNGenerator(parameters()));
        query("NoisyMaxSSBN", file, new NoisyMaxSSBNAlgorithm(parameters()));
    }

    /** Opens the MTheory afresh, builds the SSBN of OR(a) with the generator and prints it. */
    private static void query(String name, File file, LaskeySSBNGenerator generator) throws Exception {
        generator.setBuilderStructure(BuilderStructureImpl.newInstance());
        MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        SSBN ssbn;
        PrintStream out = System.out;   // the SSBN algorithm prints a trace on standard output: mute it
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            ssbn = service.executeQuery(mtheory, kb, generator,
                    Collections.singletonList(service.createQuery(mtheory, "OR", "a")));
        } finally {
            System.setOut(out);
        }
        List<String> names = new ArrayList<>();
        for (Node node : ssbn.getNetwork().getNodes()) {
            names.add(node.getName());
        }
        Collections.sort(names);
        ProbabilisticNode or = (ProbabilisticNode) ssbn.getNetwork().getNode("OR__a");
        System.out.println(name + ": an SSBN of " + names.size() + " nodes");
        for (String n : names) {
            System.out.println("  " + n);
        }
        List<String> parents = new ArrayList<>();
        for (Node parent : or.getParents()) {
            parents.add(parent.getName());
        }
        Collections.sort(parents);
        System.out.println("  OR__a's parents: " + String.join(", ", parents));
        System.out.println(String.format(Locale.ROOT, "  P(OR__a = Yes) = %.2f %%",
                100 * or.getMarginalAt(or.getStateIndex("Yes"))));
    }

    /** The steps of the editor's SSBN algorithms: all of them. */
    private static LaskeyAlgorithmParameters parameters() {
        LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
        return parameters;
    }
}
```

Compile and run it in your UnBBayes folder, with every plug-in jar on the class path:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
javac -cp "$CP" MebnNoisyMax.java
java -cp ".:$CP" MebnNoisyMax plugins/unbbayes.prs.mebn.ssbn.noisymax-<version>/examples/or.ubf
```

```text title="Output"
Default Algorithm: an SSBN of 4 nodes
  OR__a
  Parent__A
  Parent__B
  Parent__C
  OR__a's parents: Parent__A, Parent__B, Parent__C
  P(OR__a = Yes) = 87.50 %
NoisyMaxSSBN: an SSBN of 8 nodes
  Leak_Parent__A
  Leak_Parent__B
  Leak_Parent__C
  OR__a
  Parent__A
  Parent__B
  Parent__C
  Partition_Leak_Parent__B
  OR__a's parents: Leak_Parent__A, Partition_Leak_Parent__B
  P(OR__a = Yes) = 87.50 %
```

These are the SSBNs and the table of [section 5](mebn.md#5-another-ssbn-algorithm-noisy-max).
`NoisyMaxSSBNAlgorithm` is a `LaskeySSBNGenerator`: it builds the same SSBN, but compiles it with
`ICIFactorizationJunctionTreeAlgorithm` (from the Noisy-MAX plug-in for Bayesian networks, the
[Noisy-MAX API tutorial](noisy-max-api.md)). That algorithm finds the tables that are a Noisy-MAX, within the
error margin ε (`setProbErrorMargin`), and factors each into a chain of small nodes: a *Leak* node per parent,
and *Partition* nodes that combine them two at a time. OR then has two parents instead of three, and the same
probability.

## Another SSBN algorithm: Gibbs sampling

This is [section 6](mebn.md#6-another-ssbn-algorithm-gibbs-sampling) of the GUI tutorial: the queries
**OR(a)** and **DangerToSelf(ST0, T0)** with **Grounded Gibbs Sampling**, next to the exact answers of the
Default Algorithm.

<!-- api-tutorial: plugin=unbbayes.prs.mebn.simulation.sampling.GibbsSampling main=MebnGibbs args=modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm -->
<!-- run-api-tutorials.sh runs this program on the installed MEBN Gibbs ZIP, with the plug-ins it needs (#691). -->

You need the MEBN Gibbs plug-in, `unbbayes.prs.mebn.simulation.sampling.GibbsSampling-<version>-dist.zip`,
and the two it builds on, `unbbayes.simulation.sampling.GibbsSampling-<version>-dist.zip` and
`unbbayes.simulation.montecarlo.sampling-<version>-dist.zip`, unzipped into `plugins/` next to the MEBN
plug-in. `or.ubf` comes with the MEBN Noisy-MAX plug-in (above); the program only reads it. Save the program as
`MebnGibbs.java`.

```java title="MebnGibbs.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;
import java.util.Locale;
import java.util.Random;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingSSBNGenerator;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingWarning;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Answers OR(a) and DangerToSelf(ST0, T0) with Grounded Gibbs Sampling and with the exact algorithm. */
public class MebnGibbs {

    /** The sampler's seed: the same seed gives the same estimates on every run. */
    static final long SEED = 556L;

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        File or = new File(args[0]), starTrek = new File(args[1]), situation = new File(args[2]);
        compare(or, null, "OR", new String[] { "a" }, "OR__a = Yes", "Parent__A = Yes");
        compare(starTrek, situation, "DangerToSelf", new String[] { "ST0", "T0" }, "DangerToSelf__ST0_T0 = Un");
    }

    /** Runs a query with both algorithms and prints the probabilities of some "node = state". */
    private static void compare(File mtheory, File situation, String variable, String[] arguments,
            String... nodeStates) throws Exception {
        SSBN sampled = query(mtheory, situation, variable, arguments, gibbs());
        SSBN exact = query(mtheory, situation, variable, arguments, new LaskeySSBNGenerator(parameters()));
        System.out.println(variable + "(" + String.join(", ", arguments) + "), Gibbs warns: "
                + (warned(sampled) ? "yes" : "no"));
        for (String nodeState : nodeStates) {
            String[] parts = nodeState.split(" = ");
            System.out.println(String.format(Locale.ROOT, "  %-28s Gibbs %6.2f %%   exact %6.2f %%", nodeState,
                    percent(sampled, parts[0], parts[1]), percent(exact, parts[0], parts[1])));
        }
    }

    /** Grounded Gibbs Sampling, seeded and without its 10-second limit, so that every run gives the same. */
    private static LaskeySSBNGenerator gibbs() {
        GibbsSamplingSSBNGenerator generator = new GibbsSamplingSSBNGenerator(parameters());
        generator.getGibbsSampler().setRandom(new Random(SEED));
        generator.getGibbsSampler().setElapsedTimeMillis(Long.MAX_VALUE);
        return generator;
    }

    /** The steps of the editor's SSBN algorithms: all of them. */
    private static LaskeyAlgorithmParameters parameters() {
        LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
        return parameters;
    }

    /** Opens the MTheory afresh, loads the situation if there is one, and builds the SSBN of the query. */
    private static SSBN query(File file, File situation, String variable, String[] arguments,
            LaskeySSBNGenerator generator) throws Exception {
        generator.setBuilderStructure(BuilderStructureImpl.newInstance());
        MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        if (situation != null) {
            service.fillKnowledgeBase(mtheory, kb);
            kb.loadModule(situation, true);
            for (ResidentNode node : mtheory.getDomainResidentNodes()) {
                kb.fillFindings(node);
            }
        }
        PrintStream out = System.out;   // the SSBN algorithm prints a trace on standard output: mute it
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return service.executeQuery(mtheory, kb, generator,
                    Collections.singletonList(service.createQuery(mtheory, variable, arguments)));
        } finally {
            System.setOut(out);
        }
    }

    private static double percent(SSBN ssbn, String node, String state) {
        ProbabilisticNode n = (ProbabilisticNode) ssbn.getNetwork().getNode(node);
        return 100 * n.getMarginalAt(n.getStateIndex(state));
    }

    /** True if Gibbs added a warning that its estimates may be wrong (the chains did not agree in time). */
    private static boolean warned(SSBN ssbn) {
        if (ssbn.getWarningList() != null) {
            for (SSBNWarning warning : ssbn.getWarningList()) {
                if (warning instanceof GibbsSamplingWarning) {
                    return true;
                }
            }
        }
        return false;
    }
}
```

Compile and run it in your UnBBayes folder. It takes about ten seconds:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
M=plugins/unbbayes.prs.mebn-<version>/examples/mebn/StarTrek
javac -cp "$CP" MebnGibbs.java
java -cp ".:$CP" MebnGibbs plugins/unbbayes.prs.mebn.ssbn.noisymax-<version>/examples/or.ubf \
    $M/StarTrek.ubf $M/KnowledgeBase_Situation1.plm
```

```text title="Output"
OR(a), Gibbs warns: no
  OR__a = Yes                  Gibbs  87.62 %   exact  87.50 %
  Parent__A = Yes              Gibbs  50.00 %   exact  50.00 %
DangerToSelf(ST0, T0), Gibbs warns: no
  DangerToSelf__ST0_T0 = Un    Gibbs  74.45 %   exact  74.43 %
```

These are the numbers of the table in [section 6](mebn.md#6-another-ssbn-algorithm-gibbs-sampling).

- `GibbsSamplingSSBNGenerator` is **Grounded Gibbs Sampling**: a `LaskeySSBNGenerator` that builds the same
  SSBN, then estimates its probabilities with `getGibbsSampler()`, a `GibbsSampling` from the Gibbs plug-in for
  Bayesian networks, instead of compiling a junction tree.
- The editor has no seed option ([#551](https://github.com/UnBBayes/unbbayes/issues/551)), so its numbers
  change from run to run. A program can seed the sampler, `setRandom(new Random(seed))`, and lift its 10-second
  limit, `setElapsedTimeMillis(Long.MAX_VALUE)`: then the same seed gives the same numbers on every machine.
  The GUI tutorial's screenshots use this seed.
- When the chains do not agree in time, the SSBN's `getWarningList()` has a `GibbsSamplingWarning`, the
  warning the editor shows; its probabilities may then be off by more than 2 points.

## Headless queries in a few lines

From version 1.22.0 the MEBN plug-in has `HeadlessMebn`, which does the steps of the first program in one call:
it opens the MTheory and its situation file once, and each `query` builds the SSBN with the Default Algorithm and
returns, for each question, the states with their probabilities. No window opens, and the findings you pass count for
that call only. In 1.22.0, a query whose SSBN cannot be built can make later calls in the same program fail;
MEBN 1.23.0 fixes this ([#1771](https://github.com/UnBBayes/unbbayes/issues/1771)). Here it asks which kind of object `Obj1` is in the
*VehicleIdentification* example, first with the situation file alone, then with an image report that says the
object looks wheeled.

<!-- api-tutorial: plugin=unbbayes.prs.mebn main=HeadlessQuery args=modules/unbbayes.prs.mebn/examples/mebn/VehicleIdentification/VehicleIdentification.ubf modules/unbbayes.prs.mebn/examples/mebn/VehicleIdentification/VehicleIdentification.plm -->
<!-- run-api-tutorials.sh runs this program on the installed MEBN ZIP (#358). -->

You need only the MEBN plug-in, version 1.22.0 or later; the example is in its folder,
`examples/mebn/VehicleIdentification/`. Save the program as `HeadlessQuery.java`.

```java title="HeadlessQuery.java"
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/** Asks ObjectType(Obj1) of VehicleIdentification without a window, before and after a finding. */
public class HeadlessQuery {

    public static void main(String[] args) throws Exception {
        HeadlessMebn.Model model = HeadlessMebn.load(new File(args[0]), new File(args[1]));
        List<HeadlessMebn.Question> questions =
                Collections.singletonList(new HeadlessMebn.Question("ObjectType", "Obj1"));

        print("The situation file alone:", HeadlessMebn.query(model,
                Collections.<HeadlessMebn.Finding>emptyList(), questions));

        HeadlessMebn.Finding wheeled =
                new HeadlessMebn.Finding("ImageTypeReport", new String[] {"Rpt1"}, "Wheeled");
        print("With ImageTypeReport(Rpt1) = Wheeled:",
                HeadlessMebn.query(model, Arrays.asList(wheeled), questions));
    }

    private static void print(String title, HeadlessMebn.Result result) {
        System.out.println(title + " an SSBN of " + result.getSsbnNodes() + " nodes, "
                + result.getPrecision() + ":");
        for (HeadlessMebn.Answer answer : result.getAnswers()) {
            for (int i = 0; i < answer.getStates().size(); i++) {
                System.out.println(String.format(Locale.ROOT, "  %-20s %-11s %6.2f %%", answer.getSsbnNode(),
                        answer.getStates().get(i), 100 * answer.getMarginals()[i]));
            }
        }
    }
}
```

Compile and run it as [the first program](#compile-and-run-it), with its own name and files:

```sh
M=plugins/unbbayes.prs.mebn-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*" HeadlessQuery.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*" HeadlessQuery \
    $M/examples/mebn/VehicleIdentification/VehicleIdentification.ubf \
    $M/examples/mebn/VehicleIdentification/VehicleIdentification.plm
```

```text title="Output"
The situation file alone: an SSBN of 6 nodes, float32:
  ObjectType__Obj1     NonVehicle    3.28 %
  ObjectType__Obj1     Tracked      94.91 %
  ObjectType__Obj1     Wheeled       1.81 %
With ImageTypeReport(Rpt1) = Wheeled: an SSBN of 8 nodes, float32:
  ObjectType__Obj1     NonVehicle    1.27 %
  ObjectType__Obj1     Tracked      91.74 %
  ObjectType__Obj1     Wheeled       6.99 %
```

- **The same numbers as the editor.** `HeadlessMebn` uses the Default Algorithm, so the answers are the ones a
  query in the editor gives on the same core. They are `float32`, the junction tree's precision; the result says
  so (`getPrecision()`).
- **Errors have codes.** An unknown node, entity or state, a finding that contradicts the situation file, or an
  SSBN that cannot be built throws a `HeadlessMebnException` whose `getCode()` says which. Findings that the model
  rules out (their probability is zero, so the question has no posterior) are `IMPOSSIBLE_EVIDENCE`, with the
  question and the findings in the message; before MEBN 1.23.0 such a question was answered with all zeros. Since MEBN 2.0.0, all the
  findings are checked together, also those that don't bear on the question; if that check is too large to compute, the
  question is answered and a warning says so. A
  question with findings is also computed in double precision, because many findings that contradict each other can make
  `float32` wrong with no sign of it. Where the two differ by more than 1e-5, or `float32` gives 0 for a state that is
  possible, the double-precision one is the answer, and its `getPrecision()` says `float64`. (Without findings a state
  can still read 0 when it is only below about 1e-45; `doublePosterior(true)` gives it in double.) If that
  check cannot run, the code is `EVIDENCE_UNDERFLOW`.
- **Entities of one call.** `query` can also take entities that count for that call only: a map from each type's name to
  its entities' names, before the findings. For an ordered type, such as time steps, **the order you give is their
  order**, the first one first. They come after the steps that the model and its situation file already have. You can
  name the model's own steps too, but only in the model's order: another order is the error `BAD_ARGUMENTS`. Before MEBN
  1.24.0 the steps of a call had no order, and a question about a later step got the first step's answer
  ([#3550](https://github.com/UnBBayes/unbbayes/issues/3550)).
- **Steps without an order.** Steps that your program adds with `ObjectEntity.addInstance` have no order until
  you call `ObjectEntityInstanceOrdereable.link` with all steps of the type, the first one first. A step that a
  facts file uses but never declares has no place in the order either; declare each step with a line such as
  `(ASSERT (TIMESTEP_LABEL T4))`, the first one first. From MEBN 1.24.0 a question that needs the step before
  stops, and the message names the steps. In a call to `query` its code is `SSBN_FAILED`. Other questions are
  answered. A PR-OWL file (`.owl`) doesn't keep the order, so open the `.ubf` file beside it.
- **A `.ubf` file with something missing.** From MEBN 1.24.0, steps that the `.owl` file has and the `.ubf` file
  doesn't name stay in the model without an order. `getOpeningNotices()` on the opened
  `MultiEntityBayesianNetwork` names them, and says when the file ends too early; it is empty for a complete
  file. The same text goes to the error stream
  ([#3584](https://github.com/UnBBayes/unbbayes/issues/3584)).
- **Lines of the situation file that can't be used.** From MEBN 1.24.0, `result.getKnowledgeBaseProblems()` lists them, each with
  its number and the reason: for example a value that isn't one of the node's states, or two values for the same entities, of which
  neither is used. A file with another value than a finding on the model itself is the error `BAD_INPUT`, so a program that ran
  before can stop here ([#3388](https://github.com/UnBBayes/unbbayes/issues/3388)).
- **Warnings.** From MEBN 1.24.0, `result.getWarnings()` says what may make an answer wrong although it was computed, for example a
  table that names a variable its MFrag doesn't have ([#3472](https://github.com/UnBBayes/unbbayes/issues/3472)). Look at both
  lists before you trust an answer.
- **Limits of conditions.** The search for the entities that fulfil a condition can miss some, without a message or a warning:
  [What a condition can say](mebn.md#what-a-condition-can-say) says when
  ([#3595](https://github.com/UnBBayes/unbbayes/issues/3595)).
- **More in the result.** `result.toJson()` gives the whole answer as JSON, with the SSBN's size and SHA-256
  hashes of the model, the situation and the findings. `new HeadlessMebn.Options()` switches pruning off, caps
  the cells of the largest clique (`maxCells`, the guard to set on large models), sets a time limit or adds a
  double-precision posterior; pass it as the last argument of `query`.
- **From a shell.** `unbbayes.prs.mebn.ssbn.HeadlessMebnCli` reads the entities, findings and questions from a
  JSON file and prints the JSON result. The [library guide](../developer/library.md) describes it and the
  options.
- **What it does not read yet.** PR-OWL 2 files (step 2 of
  [#358](https://github.com/UnBBayes/unbbayes/issues/358)). A few shipped examples are unfinished
  models and answer no query; the error names what is missing ([#2480](https://github.com/UnBBayes/unbbayes/issues/2480)).

## Stop a query that takes too long

From version 1.24.0 a program can stop a query while it runs, for example after a time limit or when the user presses
a button. This program asks the first program's question twice: with a limit of 1 millisecond, so short that the query
always stops, and with a limit of 10 minutes, which it never reaches.

<!-- api-tutorial: plugin=unbbayes.prs.mebn main=StopQuery args=modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm -->
<!-- run-api-tutorials.sh runs this program on the installed MEBN ZIP (#3172). -->

You need only the MEBN plug-in, version 1.24.0 or later. Save the program as `StopQuery.java`.

```java title="StopQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.util.Debug;

/** Asks how dangerous the situation is for our own starship, and gives up when the answer takes too long. */
public class StopQuery {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        // 1. The MTheory and the situation, in a controller that needs no window
        MultiEntityBayesianNetwork mtheory =
                (MultiEntityBayesianNetwork) UbfIO.getInstance().load(new File(args[0]));
        ModelController controller = new ModelController(mtheory);
        quietly(() -> controller.loadFindings(new File(args[1])));
        System.out.println("The algorithm can be stopped: " + controller.isQueryCancellable());

        // 2. The same question with two time limits
        ask(controller, 1);
        ask(controller, 600_000);
    }

    /** Asks DangerToSelf(ST0, T0) and stops the query once the time is up. */
    private static void ask(ModelController controller, long milliseconds) throws Exception {
        List<Query> queries = Collections.singletonList(
                new MEBNQueryService().createQuery(controller.getModel(), "DangerToSelf", "ST0", "T0"));
        long start = System.nanoTime();
        BooleanSupplier timeIsUp = () -> System.nanoTime() - start > milliseconds * 1_000_000;
        System.out.println("With a limit of " + milliseconds + " ms:");
        try {
            SSBN ssbn = quietly(() -> controller.query(queries, timeIsUp));
            ProbabilisticNode danger = (ProbabilisticNode) ssbn.getNetwork().getNode("DangerToSelf__ST0_T0");
            for (int s = 0; s < danger.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "  %-6s %6.2f %%",
                        danger.getStateAt(s), 100 * danger.getMarginalAt(s)));
            }
        } catch (QueryCancelledException e) {
            System.out.println("  stopped, no answer");
        }
    }

    /** Loading and the SSBN algorithm print a trace on standard output, so that is muted meanwhile. */
    private static <T> T quietly(Callable<T> work) throws Exception {
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return work.call();
        } finally {
            System.setOut(out);
        }
    }
}
```

Compile and run it as [the first program](#compile-and-run-it), with its own name:

```sh
M=plugins/unbbayes.prs.mebn-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*" StopQuery.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*" StopQuery \
    $M/examples/mebn/StarTrek/StarTrek.ubf $M/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm
```

```text title="Output"
The algorithm can be stopped: true
With a limit of 1 ms:
  stopped, no answer
With a limit of 600000 ms:
  Hi      13.75 %
  Low      4.76 %
  Medium   7.05 %
  Un      74.43 %
```

The second answer is the first program's: a stopped query leaves nothing behind, and the same model can be asked again.

- **The signal.** `ModelController.query` takes the questions and a `BooleanSupplier`. The algorithm calls it many
  times while it works, and stops with a `QueryCancelledException` the first time it returns `true`. So it must be
  quick. Any condition will do: here the time, in a window a `volatile` field that a **Cancel** button sets.
- **Which algorithms can stop.** `isQueryCancellable()` says whether the chosen one can. The Default Algorithm can.
  Noisy-MAX and Gibbs sampling can't yet: they ignore the signal and run to their end.
- **When it stops.** While the SSBN and its tables are built, almost at once. Two steps don't look at the signal:
  filling the knowledge base, before the SSBN, and compiling the network, after it
  ([#2913](https://github.com/UnBBayes/unbbayes/issues/2913)). If the time runs out during one of them, the query stops
  when that step ends. Compiling a large SSBN can take several seconds.
- **`HeadlessMebn` is different.** Its time limit (`timeoutMillis`) returns control to your program, but the query
  goes on in the background. The next call waits until the old query ends.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save Bayesian networks from Java.
- [Batch insertion of findings](../wiki/batch-insertion-of-findings-in-mebn.md): findings from a file.

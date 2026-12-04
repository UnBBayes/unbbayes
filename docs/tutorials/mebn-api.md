# A first MEBN query with the API

This is [A first MEBN model and query](mebn.md) without the editor: a Java program that opens the *Starship*
MTheory, loads the same situation, asks how much danger our starship ST0 is in at time T0, adds the finding
that ST3 is a freighter and asks again. Use it to query MTheories from your own programs, for example for many
situations at once.

<!-- api-tutorial: plugin=unbbayes.prs.mebn main=MebnQuery args=modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MEBN ZIP,
     runs it and compares its output with the Output block, on every build (#420, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the MEBN
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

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

    /** Runs the query; the SSBN algorithm prints a trace on standard output, so that is muted meanwhile. */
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

!!! note "`KnowledgeBase_Situation1.plm` not found?"
    MEBN plug-in zips up to version 1.20.18 leave this file out
    ([#569](https://github.com/UnBBayes/unbbayes/issues/569)). Download
    [KnowledgeBase_Situation1.plm](https://raw.githubusercontent.com/UnBBayes/unbbayes/main/modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm)
    into `$M/examples/mebn/StarTrek/`.

```text title="Output"
Loaded 16 entities and 36 findings.
Situation 1, an SSBN of 41 nodes:
  DangerToSelf__ST0_T0   Hi      13.91 %
  DangerToSelf__ST0_T0   Low      4.37 %
  DangerToSelf__ST0_T0   Medium   7.14 %
  DangerToSelf__ST0_T0   Un      74.58 %
  HarmPotential__st1_T0  absurd   0.00 %
  HarmPotential__st1_T0  false   95.00 %
  HarmPotential__st1_T0  true     5.00 %
  HarmPotential__st2_T0  absurd   0.00 %
  HarmPotential__st2_T0  false    0.00 %
  HarmPotential__st2_T0  true   100.00 %
  HarmPotential__st3_T0  absurd   0.00 %
  HarmPotential__st3_T0  false   38.79 %
  HarmPotential__st3_T0  true    61.21 %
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

These are the probabilities of steps 3 and 4 of [the GUI tutorial](mebn.md), with every state.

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
   The algorithm prints a trace on standard output
   ([#557](https://github.com/UnBBayes/unbbayes/issues/557)); the program mutes it while it runs.
4. **Add a finding.** A `RandomVariableFinding` (a random variable, its arguments and a state) added to the
   resident node is what **Add finding** in the findings pane creates. The next query sees it.

To use the Noisy-MAX algorithm of [section 5](mebn.md#5-another-ssbn-algorithm-noisy-max) instead, put the
Noisy-MAX plug-in's jars on the class path and replace `new LaskeySSBNGenerator(parameters)` by
`new unbbayes.prs.mebn.ssbn.extension.noisyMax.NoisyMaxSSBNAlgorithm(parameters)`.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save Bayesian networks from Java.
- [Batch insertion of findings](../wiki/batch-insertion-of-findings-in-mebn.md): findings from a file.

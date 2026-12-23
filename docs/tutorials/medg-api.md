# Try multi-entity decision graphs with the API

This is [Try multi-entity decision graphs](medg.md) without the editor: a Java program that opens the *fisher*
MEDG, loads the observed fish volumes, builds the situation-specific influence diagram for one decision, how much
fish to allow caught in the North Sea in 2015, and prints the expected utility of each choice. Use it to run
MEDG decisions from your own programs.

*Em português: [Experimentar os grafos de decisão multi-entidade com a API](../pt/medg-api.md).*

!!! warning "Experimental"
    The MEDG plug-in is **experimental**: it works for the steps below, but it has rough edges (see the
    [known issues](medg.md#known-issues) of the GUI tutorial) and may change.

<!-- api-tutorial: plugin=unbbayes.prs.medg main=MedgDecision args=modules/unbbayes.prs.medg/release-examples/fisher/fisher.ubf modules/unbbayes.prs.medg/release-examples/fisher/fisher.plm -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MEDG ZIP,
     runs it and compares its output with the Output block, on every build (#681, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the MEDG
    plug-in's ZIP, with the MEBN and Protégé plug-ins it needs, into a fresh UnBBayes download, compiles the
    program on this page against it, runs it and checks that it prints exactly the output shown here. See
    [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The MEDG plug-in and the two it needs, from the same release, unzipped into the `plugins/` folder
  ([Install the MEDG plug-in](medg.md#install-the-medg-plug-in)). The MEDG folder's `examples/fisher/` has the
  model, `fisher.ubf` and `fisher.owl`, and the observations, `fisher.plm` (described in
  [The model](medg.md#the-model)).

## The program

Save it as `MedgDecision.java` in your UnBBayes folder.

```java title="MedgDecision.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import unbbayes.io.medg.MEDGUBFIO2;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.medg.ssid.SSIDGeneratorBuilder;
import unbbayes.util.Debug;

/** Opens the fisher MEDG, loads the observed fish volumes and asks which catch volume to allow in 2015. */
public class MedgDecision {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        // 1. The MEDG (fisher.ubf, with fisher.owl next to it) and the observations (a PowerLoom file)
        MultiEntityBayesianNetwork medg = quietly(() -> (MultiEntityBayesianNetwork) new MEDGUBFIO2().load(
                new File(args[0])));
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        service.fillKnowledgeBase(medg, kb);
        kb.loadModule(new File(args[1]), true);
        int findings = 0;
        for (ResidentNode node : medg.getDomainResidentNodes()) {
            kb.fillFindings(node);
            findings += node.getRandomVariableFindingList().size();
        }
        System.out.println("Loaded " + medg.getObjectEntityContainer().getListEntityInstances().size()
                + " entities and " + findings + " findings.");

        // 2. The decision AllowableCatchVolume(NORTHSEA, YEAR2015): the situation-specific influence diagram
        List<Query> queries = new ArrayList<>();   // the SSID generator adds the utility nodes to this list
        queries.add(service.createQuery(medg, "AllowableCatchVolume", "NORTHSEA", "YEAR2015"));
        SSBN ssid = quietly(() -> service.executeQuery(medg, kb, new SSIDGeneratorBuilder().buildSSBNGenerator(),
                queries));
        ProbabilisticNetwork network = ssid.getProbabilisticNetwork();
        System.out.println("A situation-specific influence diagram of " + network.getNodeCount() + " nodes.");

        // 3. The expected utility of each catch volume, and what the observations say about the fish
        print(network, "AllowableCatchVolume__NORTHSEA_YEAR2015", "%.1f");
        print(network, "ActualFishVolume__NORTHSEA_YEAR2015", "%.4f");
    }

    /** Prints a node's states and values: expected utilities for a decision, probabilities otherwise. */
    private static void print(ProbabilisticNetwork network, String name, String format) {
        Node node = network.getNode(name);
        System.out.println(name + ":");
        for (int i = 0; i < node.getStatesSize(); i++) {
            System.out.println(String.format(Locale.ROOT, "  %-8s " + format, node.getStateAt(i),
                    ((TreeVariable) node).getMarginalAt(i)));
        }
    }

    interface Step<T> { T run() throws Exception; }

    /** Runs a step with standard output muted: the loader and the SSID algorithm print a trace there. */
    private static <T> T quietly(Step<T> step) throws Exception {
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return step.run();
        } finally {
            System.setOut(out);
        }
    }
}
```

## Compile and run it

In your UnBBayes folder:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
javac -cp "$CP" MedgDecision.java
java -cp ".:$CP" MedgDecision \
    plugins/unbbayes.prs.medg-<version>/examples/fisher/fisher.ubf \
    plugins/unbbayes.prs.medg-<version>/examples/fisher/fisher.plm
```

`<version>` is the MEDG plug-in's version, the end of its folder's name in `plugins/`. On Windows, separate the
class path with `;` instead of `:`. On the error output the program prints `log4j:WARN` lines, a stack trace
ending in "Could not use protege's ontology loader. Using OWLAPI instead..." (Protégé's own loader needs extra
Java options; the OWL API reads the file just as well), and PowerLoom "Clash occurred" lines. They are harmless.

```text title="Output"
Loaded 10 entities and 14 findings.
A situation-specific influence diagram of 19 nodes.
AllowableCatchVolume__NORTHSEA_YEAR2015:
  High     400.0
  Low      300.0
  Medium   301.0
ActualFishVolume__NORTHSEA_YEAR2015:
  High     0.0016
  Low      0.9966
  Medium   0.0018
  absurd   0.0000
```

These are the numbers of step 4 of [the GUI tutorial](medg.md).

## How it works

1. **Open the MEDG.** `MEDGUBFIO2` is the editor's **PR-OWL 2 Decision** reader: it reads the `.ubf` file and
   the PR-OWL 2 file it names (`fisher.owl`, in the same folder), decision and utility nodes included, into a
   `MultiEntityBayesianNetwork`. The PR-OWL definitions that file imports come from the plug-in's jar, not from
   the web.
2. **Load the observations.** As in an MEBN query ([the MEBN API tutorial](mebn-api.md)), PowerLoom
   (`PowerLoomKB`) holds the facts: `fillKnowledgeBase` puts the model's entities and random variables into it,
   `loadModule` adds `fisher.plm`, and `fillFindings` copies the findings back into the model.
3. **Build the influence diagram.** `SSIDGeneratorBuilder` is the editor's **SSID generator**. Given a decision
   node, it builds the situation-specific influence diagram (SSID): the decisions, chance nodes and utility nodes
   the situation needs, here for the years 2012 to 2016. It adds the utility nodes to the list of queries, so the
   list must be one that can grow (an `ArrayList`). `executeQuery` builds and compiles the diagram.
4. **Read the results.** A decision node's values are the expected utility of each choice, given the
   observations; a chance node's are probabilities. Node names are `<RandomVariable>__<argument>_<argument>`,
   with the entities as the knowledge base spells them, in capitals (PowerLoom ignores case).

In this example the utility of a year depends only on the catch allowed (100 for High, 1 for Medium, 0 for Low),
so High always has the highest expected utility; the observations change the fish, not the choice. A model
whose utility also looks at `ActualFishVolume` would weigh the catch against the fish left.

## Next steps

- [A first MEBN query with the API](mebn-api.md): the same steps for a model without decisions.
- [Make a decision with an influence diagram](influence-diagrams-api.md): decisions in a single network.

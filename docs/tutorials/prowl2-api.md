# A PR-OWL 2 ontology with the API

In [A first MEBN model and query](mebn.md) the MTheory (the MEBN model) and the situation are two files: a
PR-OWL ontology and a PowerLoom knowledge base. *PR-OWL 2* puts both in one OWL 2 ontology. The MTheory's
random variables are tied to the ontology's classes and properties, and the situation is the ontology's own
individuals and facts, so an OWL reasoner answers the questions MEBN asks about it. The **PR-OWL 2 text mode**
plug-in reads such an ontology and runs MEBN queries on it without the editor. In this tutorial you query the
*Vehicle identification* ontology from a Java program, then with the plug-in's ready-made command. It takes
about fifteen minutes. Two more programs, at the end, do the same with the other PR-OWL 2 plug-ins:
[Protégé](#with-the-protégé-plug-in) and [PR-OWL 2 RL](#with-the-pr-owl-2-rl-plug-in).

*Em português: [Uma ontologia PR-OWL 2 com a API](../pt/prowl2-api.md).*

*The same query in the MEBN editor: [A PR-OWL 2 ontology in the MEBN editor](prowl2.md)
(em português: [Uma ontologia PR-OWL 2 no editor MEBN](../pt/prowl2.md)).*

<!-- api-tutorial: plugin=unbbayes.prs.mebn.ontology.prowl2.textmode main=Prowl2Query args=modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/VehicleIdentification/VehicleIdentification.owl -->
<!-- tutorial-test: unbbayes.docs.Prowl2PageTest -->
<!-- run-api-tutorials.sh compiles and runs the program below on the installed plug-in and compares its output
     with the Output block; Prowl2PageTest (text-mode module) runs the same query and checks the table of
     results (#421, #443). -->

!!! success "Checked by a test"
    On each build,
    [`Prowl2PageTest`](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/java/unbbayes/docs/Prowl2PageTest.java)
    runs the query again and checks the table of results, and `tools/plugin-check/run-api-tutorials.sh`
    compiles and runs the program on the installed plug-in and checks that it prints exactly the output shown
    here. It does the same for the Protégé and PR-OWL 2 RL programs, on those plug-ins' ZIPs. See
    [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- Two plug-ins from the same release, unzipped into the `plugins/` folder: the MEBN plug-in,
  `unbbayes.prs.mebn-<version>-dist.zip`, and the text-mode plug-in,
  `unbbayes.prs.mebn.ontology.prowl2.textmode-<version>-dist.zip`. The text-mode plug-in's folder,
  `plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-<version>/`, has its classes, the OWL API and the
  HermiT reasoner in `lib/`, and the example in `resources/VehicleIdentification/`.

## The ontology

`VehicleIdentification.owl`
([source](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/VehicleIdentification/VehicleIdentification.owl))
is a small surveillance problem. A sensor report says what kind of object it saw and how fast it moved; the
terrain and the weather of the region change how much the report can be trusted. The MTheory,
*VehiclesIdentification_MTheory*, has 6 MFrags and 12 random variables, such as **ObjectType(obj)** (tracked
vehicle, wheeled vehicle or not a vehicle), **ImageTypeReport(rpt)**, **MTI(rpt, t)** (the speed a moving
target indicator reports) and **TerrainType(rgn)**. The ontology also holds a situation: the report **Rpt1**
is about the object **Obj1** in the region **Rgn1**, the image says *Tracked*, the speed at T1 is *Slow*,
and the terrain is *VeryRough*. Keep `VehicleIdentification.ubf` and `catalog-v001.xml` next to it: the
first keeps the editor's layout, the second points the ontology's import of the PR-OWL 2 upper ontology to the
local copy `../pr-owl2.owl`, so nothing is downloaded.

What kind of object is Obj1? The query **ObjectType(Obj1)** builds an SSBN (a situation-specific Bayesian
network) of 7 nodes. The findings come from the ontology's facts; the answer is *Tracked* with 96.84 %:

| Node | Most likely state | Probability |
|---|---|---|
| ObjectType__Obj1 | Tracked | **96.84 %** |
| ImageTypeReport__Rpt1 | Tracked | 100.00 % |
| MTI__Rpt1_T1 | Slow | 100.00 % |
| TerrainType__Rgn1 | VeryRough | 100.00 % |
| Speed__Obj1_T1 | Slow | 72.08 % |
| Speed__Obj1_T0 | Medium | 50.38 % |
| Weather__Rgn1 | Clear | 79.25 % |

The three nodes at 100 % are the findings. Without them, the MTheory's prior for an object would be much less
sure: the report of a tracked image, moving slowly over very rough terrain, is what makes *Tracked* likely.

## The program

Save it as `Prowl2Query.java` in your UnBBayes folder. It does what the plug-in's command does (see
[The ready-made command](#the-ready-made-command)), and prints the result sorted, in percent.

```java title="Prowl2Query.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/** Opens a PR-OWL 2 ontology, uses the facts it holds as findings, and asks what kind of object Obj1 is. */
public class Prowl2Query {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        File owl = new File(args[0]);
        // 1. The MTheory, read from the OWL file (the .ubf next to it only keeps the editor's layout)
        MultiEntityBayesianNetwork mtheory = OWLAPICompatiblePROWL2IO.newInstance().loadMebn(owl);
        System.out.println("MTheory " + mtheory.getName() + ": " + mtheory.getMFragList().size() + " MFrags, "
                + mtheory.getDomainResidentNodes().size() + " random variables.");

        // 2. The knowledge base: the individuals and facts of the same ontology, reasoned over with OWL
        PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
        KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
        kb = runner.createKnowledgeBase(kb, mtheory);
        kb.loadModule(owl, true);
        kb = runner.fillFindings(mtheory, kb);

        // 3. The query ObjectType(Obj1); the SSBN algorithm prints a trace, so standard output is muted meanwhile
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        ProbabilisticNetwork ssbn;
        try {
            ssbn = runner.executeQueryLaskeyAlgorithm(
                    Collections.singletonList(runner.buildQuery(mtheory, "ObjectType", "Obj1")), kb, mtheory);
        } finally {
            System.setOut(out);
        }
        System.out.println("ObjectType(Obj1), an SSBN of " + ssbn.getNodeCount() + " nodes:");
        print(ssbn);
    }

    /** Prints every state of every node of the SSBN, in percent, sorted by node name. */
    private static void print(ProbabilisticNetwork ssbn) {
        List<String> lines = new ArrayList<String>();
        for (Node node : ssbn.getNodes()) {
            ProbabilisticNode n = (ProbabilisticNode) node;
            for (int s = 0; s < n.getStatesSize(); s++) {
                lines.add(String.format(Locale.ROOT, "  %-22s %-10s %6.2f %%",
                        n.getName(), n.getStateAt(s), 100 * n.getMarginalAt(s)));
            }
        }
        Collections.sort(lines);
        for (String line : lines) {
            System.out.println(line);
        }
    }
}
```

Three objects do the work:

- `OWLAPICompatiblePROWL2IO` reads the MTheory from the ontology with the OWL API.
- `PROWL2KnowledgeBaseBuilder` makes a knowledge base that answers MEBN's questions (which individuals exist,
  which facts hold) from the same ontology, with an OWL reasoner, instead of from a PowerLoom file.
- `PROWL2TextModeRunner` turns the knowledge base's facts into findings (`fillFindings`), builds the query
  (`buildQuery`) and runs Laskey's SSBN algorithm (`executeQueryLaskeyAlgorithm`), as the MEBN editor does.

## Compile and run it

In your UnBBayes folder, with each `<version>` replaced by the version of the plug-in (the name of its folder
in `plugins/`):

```sh
M=plugins/unbbayes.prs.mebn-<version>
T=plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*:$T/*:$T/lib/*" Prowl2Query.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*:$T/*:$T/lib/*" Prowl2Query \
    $T/resources/VehicleIdentification/VehicleIdentification.owl
```

On Windows, separate the class path with `;` instead of `:`. The libraries print a few `SLF4J` lines on the
error output; they are harmless.

```text title="Output"
MTheory VehiclesIdentification_MTheory: 6 MFrags, 12 random variables.
ObjectType(Obj1), an SSBN of 7 nodes:
  ImageTypeReport__Rpt1  NonVehicle   0.00 %
  ImageTypeReport__Rpt1  Tracked    100.00 %
  ImageTypeReport__Rpt1  Wheeled      0.00 %
  ImageTypeReport__Rpt1  absurd       0.00 %
  MTI__Rpt1_T1           Fast         0.00 %
  MTI__Rpt1_T1           Medium       0.00 %
  MTI__Rpt1_T1           NoReport     0.00 %
  MTI__Rpt1_T1           Slow       100.00 %
  MTI__Rpt1_T1           absurd       0.00 %
  ObjectType__Obj1       NonVehicle   1.14 %
  ObjectType__Obj1       Tracked     96.84 %
  ObjectType__Obj1       Wheeled      2.02 %
  ObjectType__Obj1       absurd       0.00 %
  Speed__Obj1_T0         Fast         0.00 %
  Speed__Obj1_T0         Medium      50.38 %
  Speed__Obj1_T0         Slow        49.62 %
  Speed__Obj1_T0         Stationary   0.00 %
  Speed__Obj1_T0         VeryFast     0.00 %
  Speed__Obj1_T0         absurd       0.00 %
  Speed__Obj1_T1         Fast         0.83 %
  Speed__Obj1_T1         Medium      26.85 %
  Speed__Obj1_T1         Slow        72.08 %
  Speed__Obj1_T1         Stationary   0.24 %
  Speed__Obj1_T1         VeryFast     0.00 %
  Speed__Obj1_T1         absurd       0.00 %
  TerrainType__Rgn1      OffRoad      0.00 %
  TerrainType__Rgn1      Road         0.00 %
  TerrainType__Rgn1      VeryRough  100.00 %
  TerrainType__Rgn1      absurd       0.00 %
  Weather__Rgn1          Clear       79.25 %
  Weather__Rgn1          Cloudy      20.75 %
  Weather__Rgn1          absurd       0.00 %
```

Every node has an *absurd* state. MEBN adds it to say "this random variable does not apply to these
arguments" (for example, the speed of something that is not an object); here it is always 0 %.

## The ready-made command

The plug-in has the same steps as a command, `PROWL2TextModeRunner`, that takes the ontology, the random
variable and its arguments:

```sh
java -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*:$T/*:$T/lib/*" unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner \
    $T/resources/VehicleIdentification/VehicleIdentification.owl ObjectType Obj1
```

It prints the SSBN algorithm's trace first, then each node with its probabilities as fractions, in the
SSBN's order, for example `State = Tracked, prob = 0.9683617` under `ObjectType(Obj1) (ObjectType__Obj1)`:
the same numbers as above. It answers one query per run. Use it to try a query on an ontology; use the API,
as in the program, to run several queries or to read the results in code.

## In the MEBN editor

With the text-mode plug-in installed, **File > Open** also opens PR-OWL 2 files in the MEBN editor, and the
same query there gives the same answer: see [A PR-OWL 2 ontology in the MEBN editor](prowl2.md).

## With the Protégé plug-in

The **PR-OWL 2 Protégé** plug-in has its own reader, **UnBBayes File with PR-OWL 2.0**, and its own knowledge
base, **Protégé reasoners (for PR-OWL 2)**, both built on the Protégé 4.1 editor it embeds
([The Protégé editor](prowl2.md#the-protégé-editor) in the GUI tutorial). This program asks the same question
with them: it opens `VehicleIdentification.ubf` from the plug-in's folder and prints each node's most probable
state.

<!-- api-tutorial: plugin=unbbayes.gui.mebn.ontology.protege main=ProtegeQuery jvm=--add-opens=java.base/java.security=ALL-UNNAMED,--add-opens=java.base/java.net=ALL-UNNAMED display=yes dir=download args=plugins/unbbayes.gui.mebn.ontology.protege-*/examples/VehicleIdentification/VehicleIdentification.ubf -->
<!-- run-api-tutorials.sh runs this program on the installed Protégé ZIP, with the MEBN plug-in it needs, in the
     download's folder and with a display (xvfb-run on CI): see the known issues (#691, #694). -->

You need the MEBN plug-in and the Protégé plug-in, `unbbayes.gui.mebn.ontology.protege-<version>-dist.zip`,
unzipped into `plugins/`. The Protégé folder has the plug-in's jar, Protégé's own bundles in `resources/`, and
the example in `examples/VehicleIdentification/`. Save the program as `ProtegeQuery.java`.

```java title="ProtegeQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.UbfIO2;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Opens VehicleIdentification.ubf with the Protégé plug-in and asks what kind of object Obj1 is. */
public class ProtegeQuery {

    public static void main(String[] args) {
        // Protégé sends System.err to its own log, and its threads keep Java running: report a failure on the
        // real error output and end with an exit code
        PrintStream err = System.err;
        try {
            run(args);
        } catch (Throwable t) {
            t.printStackTrace(err);
            System.exit(1);
        }
        System.exit(0);
    }

    private static void run(String[] args) throws Exception {
        Debug.setDebug(false);
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));   // the reader and the query print traces
        ProbabilisticNetwork ssbn;
        try {
            // 1. Open the MTheory with the reader "UnBBayes File with PR-OWL 2.0"
            MultiEntityBayesianNetwork mtheory =
                    (MultiEntityBayesianNetwork) UbfIO2.getInstance().load(new File(args[0]));
            // 2. The knowledge base "Protégé reasoners (for PR-OWL 2)", over the same ontology
            KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
            // 3. The query ObjectType(Obj1), with the Default Algorithm
            LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
            for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION,
                    LaskeyAlgorithmParameters.DO_BUILDER, LaskeyAlgorithmParameters.DO_PRUNE,
                    LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
                parameters.setParameterValue(step, "true");
            }
            MEBNQueryService service = new MEBNQueryService();
            service.setPolymorphismEnabled(true);   // Obj1 is an Object: a subclass of the argument's type
            SSBN result = service.executeQuery(mtheory, kb, new LaskeySSBNGenerator(parameters),
                    Collections.singletonList(service.createQuery(mtheory, "ObjectType", "Obj1")));
            ssbn = result.getProbabilisticNetwork();
        } finally {
            System.setOut(out);
        }

        // 4. Each node's most probable state, sorted by name; the findings are at 100 %
        System.out.println("An SSBN of " + ssbn.getNodeCount() + " nodes:");
        List<String> lines = new ArrayList<>();
        for (Node node : ssbn.getNodes()) {
            ProbabilisticNode n = (ProbabilisticNode) node;
            int best = 0;
            for (int s = 1; s < n.getStatesSize(); s++) {
                if (n.getMarginalAt(s) > n.getMarginalAt(best)) {
                    best = s;
                }
            }
            lines.add(String.format(Locale.ROOT, "  %-22s %-10s %6.2f %%", n.getName(), n.getStateAt(best),
                    100 * n.getMarginalAt(best)));
        }
        Collections.sort(lines);
        lines.forEach(System.out::println);
    }
}
```

Protégé's editor kit runs in an OSGi framework (Felix) that needs things a plain `java -cp` does not give it,
and that the editor gets from `unbbayes.sh` and the plug-in loader: the `--add-opens` options below, a display,
and a class path in the right order. The Protégé plug-in's own jar must come before the jars of its `lib/`
folder (it replaces some of their classes), and Protégé's bundles, in `resources/protege/`, must be there too.
Run it in your UnBBayes folder:

```sh
M=plugins/unbbayes.prs.mebn-<version>
P=plugins/unbbayes.gui.mebn.ontology.protege-<version>
CP="unbbayes.jar:lib/*:$M/*:$M/lib/*:$P/*:$P/lib/*:$(find $P/resources -name '*.jar' | tr '\n' ':'):$P/resources"
javac -cp "$CP" ProtegeQuery.java
java --add-opens java.base/java.security=ALL-UNNAMED --add-opens java.base/java.net=ALL-UNNAMED \
    -cp ".:$CP" ProtegeQuery $P/examples/VehicleIdentification/VehicleIdentification.ubf
```

It takes about twenty seconds. On a machine without a display, such as a server, run it under a virtual one,
`xvfb-run -a java ...`: without a display the reader cannot start Protégé and fails
([#694](https://github.com/UnBBayes/unbbayes/issues/694)). If the class path is in another order, Protégé opens
its welcome window and asks, in a window, where to find the PR-OWL 2 upper ontology, and the program waits.

```text title="Output"
An SSBN of 7 nodes:
  ImageTypeReport__Rpt1  Tracked    100.00 %
  MTI__Rpt1_T1           Slow       100.00 %
  ObjectType__Obj1       Tracked     96.84 %
  Speed__Obj1_T0         Medium      50.38 %
  Speed__Obj1_T1         Slow        72.08 %
  TerrainType__Rgn1      VeryRough  100.00 %
  Weather__Rgn1          Clear       79.25 %
```

The same SSBN as the program above, and the row of the table in
[The Protégé editor](prowl2.md#the-protégé-editor): 7 nodes, Tracked 96.84 %.

1. **Open.** `UbfIO2` is the reader **UnBBayes File with PR-OWL 2.0**. It starts Protégé's editor kit and
   loads the ontology the `.ubf` file names into it.
2. **The knowledge base.** `PROWL2KnowledgeBaseBuilder.buildKB(mtheory, null)` gives the knowledge base of
   **Protégé reasoners (for PR-OWL 2)**, with its default reasoner, HermiT, on the ontology the reader loaded.
3. **Query.** As in the program above, with `setPolymorphismEnabled(true)`: `Obj1` is declared an `Object`, a
   subclass of the argument's type.
4. **Exit.** Protégé's framework keeps threads running, and sends `System.err` to its own log; the program
   prints a failure on the real error output and ends with `System.exit`.

## With the PR-OWL 2 RL plug-in

The **PR-OWL 2 RL** plug-in keeps the situation in a triple store, GraphDB in
[the GUI tutorial](prowl2.md#pr-owl-2-rl), and asks it SPARQL queries. A program can give its knowledge base any
store that implements `unbbayes.triplestore.Triplestore`. This one puts the same three files in an in-memory
store (Sesame's `MemoryStore`, which the plug-in ships), so it needs no GraphDB, and asks whether
`procurement1` is suspicious.

<!-- api-tutorial: plugin=unbbayes.gui.mebn.prowl2rl main=Prowl2RlQuery jvm=--add-opens=java.base/java.security=ALL-UNNAMED,--add-opens=java.base/java.net=ALL-UNNAMED display=yes dir=download args=plugins/unbbayes.gui.mebn.prowl2rl-* -->

You need the MEBN, Protégé and PR-OWL 2 RL plug-ins, unzipped into `plugins/`. The RL folder,
`plugins/unbbayes.gui.mebn.prowl2rl-<version>/`, has the model and the situation in `examples/` and the PR-OWL 2
RL definitions in `pr-owl/`; the program takes that folder, and the folder itself goes on the class path, so
that the reader finds `pr-owl/pr-owl2rl.owl` there instead of fetching it from the web (#695). Save it as
`Prowl2RlQuery.java`.

```java title="Prowl2RlQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import org.openrdf.model.Literal;
import org.openrdf.model.URI;
import org.openrdf.model.Value;
import org.openrdf.query.Binding;
import org.openrdf.query.BindingSet;
import org.openrdf.query.QueryLanguage;
import org.openrdf.query.TupleQueryResult;
import org.openrdf.repository.RepositoryConnection;
import org.openrdf.repository.sail.SailRepository;
import org.openrdf.rio.RDFFormat;
import org.openrdf.sail.memory.MemoryStore;

import unbbayes.io.mebn.UbfIO2RL;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBase;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.triplestore.Triplestore;
import unbbayes.util.Debug;

/** Asks whether procurement1 is suspicious, with the PR-OWL 2 RL plug-in and an in-memory triple store. */
public class Prowl2RlQuery {

    public static void main(String[] args) {
        // Protégé sends System.err to its own log, and its threads keep Java running: report a failure on the
        // real error output and end with an exit code
        PrintStream err = System.err;
        try {
            run(args);
        } catch (Throwable t) {
            t.printStackTrace(err);
            System.exit(1);
        }
        System.exit(0);
    }

    private static void run(String[] args) throws Exception {
        Debug.setDebug(false);
        File folder = new File(args[0]);   // the plug-in's folder: examples/ and pr-owl/
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));   // the reader and the query print traces
        ProbabilisticNetwork ssbn;
        try {
            // 1. Open the model with the reader "UnBBayes File with PR-OWL 2 RL"
            MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO2RL.getInstance()
                    .load(new File(folder, "examples/FraudInPublicProcurement.ubf"));
            // 2. The knowledge base "Triplestore Reasoner", on a store in memory instead of GraphDB, with the
            //    three files the GUI tutorial loads into GraphDB
            TriplestoreKnowledgeBase kb = (TriplestoreKnowledgeBase) TriplestoreKnowledgeBase.getInstance(mtheory);
            kb.getTriplestoreController().setTriplestore(new MemoryTriplestore(
                    new File(folder, "pr-owl/pr-owl2rl.owl"),
                    new File(folder, "examples/FraudInPublicProcurement.owl"),
                    new File(folder, "examples/FraudInPublicProcurement-data.ttl")));
            // 3. The query isSuspiciousProcurement(procurement1), with the Default Algorithm
            LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
            for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION,
                    LaskeyAlgorithmParameters.DO_BUILDER, LaskeyAlgorithmParameters.DO_PRUNE,
                    LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
                parameters.setParameterValue(step, "true");
            }
            MEBNQueryService service = new MEBNQueryService();
            service.setPolymorphismEnabled(true);
            SSBN result = service.executeQuery(mtheory, kb, new LaskeySSBNGenerator(parameters),
                    Collections.singletonList(service.createQuery(mtheory, "isSuspiciousProcurement",
                            "procurement1")));
            ssbn = result.getProbabilisticNetwork();
        } finally {
            System.setOut(out);
        }

        // 4. P(true) of the query and of the reasons for suspicion
        System.out.println("An SSBN of " + ssbn.getNodeCount() + " nodes:");
        for (String node : new String[] { "isSuspiciousProcurement__procurement1", "ownsSuspendedEnterprise__person1",
                "isCompetitionCompromised__procurement1", "hasSuspiciousCommittee__procurement1",
                "hasRelatedParticipants__procurement1", "hasMemberRelatedToParticipant__procurement1" }) {
            ProbabilisticNode n = (ProbabilisticNode) ssbn.getNode(node);
            System.out.println(String.format(Locale.ROOT, "  P(%s = true) = %.2f %%", node,
                    100 * n.getMarginalAt(n.getStateIndex("true"))));
        }
    }

    /**
     * A triple store in memory (Sesame's MemoryStore), in place of a GraphDB repository: it loads RDF/XML and
     * Turtle files and answers the knowledge base's SPARQL queries.
     */
    static class MemoryTriplestore implements Triplestore {

        private final RepositoryConnection connection;

        MemoryTriplestore(File... files) throws Exception {
            SailRepository repository = new SailRepository(new MemoryStore());
            repository.initialize();
            connection = repository.getConnection();
            for (File file : files) {
                RDFFormat format = file.getName().endsWith(".ttl") ? RDFFormat.TURTLE : RDFFormat.RDFXML;
                connection.add(file, file.toURI().toString(), format);
            }
            // GraphDB's OWL 2 RL rules make every individual owl:sameAs itself; the queries rely on that
            connection.prepareUpdate(QueryLanguage.SPARQL,
                    "INSERT { ?x <http://www.w3.org/2002/07/owl#sameAs> ?x } WHERE { ?x a ?type . FILTER isIRI(?x) }")
                    .execute();
        }

        @Override
        public List<String[]> executeSelectQuery(String query) {
            List<String[]> rows = new ArrayList<>();
            try {
                TupleQueryResult result = connection.prepareTupleQuery(QueryLanguage.SPARQL, query).evaluate();
                while (result.hasNext()) {
                    BindingSet tuple = result.next();
                    List<String> row = new ArrayList<>();
                    for (Iterator<Binding> it = tuple.iterator(); it.hasNext();) {
                        Value value = it.next().getValue();
                        row.add(value instanceof URI ? value.toString() : ((Literal) value).getLabel());
                    }
                    rows.add(row.toArray(new String[0]));
                }
                result.close();
            } catch (Exception e) {
                throw new IllegalStateException(query, e);
            }
            return rows;
        }

        @Override
        public boolean executeAskQuery(String query) {
            try {
                return connection.prepareBooleanQuery(QueryLanguage.SPARQL, query).evaluate();
            } catch (Exception e) {
                throw new IllegalStateException(query, e);
            }
        }

        @Override public void setParameterValue(String parameter, String value) { }
        @Override public String getRepositoryURI() { return "memory:"; }
        @Override public boolean connectRemoteRepository() { return true; }
        @Override public boolean isConnected() { return true; }
        @Override public void shutdown() { }
        @Override public void iterateNamespaces() { }
    }
}
```

Compile and run it like the Protégé program, with the RL plug-in's jars and folder after the MEBN and Protégé
ones:

```sh
M=plugins/unbbayes.prs.mebn-<version>
P=plugins/unbbayes.gui.mebn.ontology.protege-<version>
R=plugins/unbbayes.gui.mebn.prowl2rl-<version>
CP="unbbayes.jar:lib/*:$M/*:$M/lib/*:$P/*:$P/lib/*:$(find $P/resources -name '*.jar' | tr '\n' ':'):$P/resources"
CP="$CP:$R/*:$R/lib/*:$R"
javac -cp "$CP" Prowl2RlQuery.java
java --add-opens java.base/java.security=ALL-UNNAMED --add-opens java.base/java.net=ALL-UNNAMED \
    -cp ".:$CP" Prowl2RlQuery plugins/unbbayes.gui.mebn.prowl2rl-<version>
```

```text title="Output"
An SSBN of 26 nodes:
  P(isSuspiciousProcurement__procurement1 = true) = 70.12 %
  P(ownsSuspendedEnterprise__person1 = true) = 100.00 %
  P(isCompetitionCompromised__procurement1 = true) = 0.28 %
  P(hasSuspiciousCommittee__procurement1 = true) = 0.87 %
  P(hasRelatedParticipants__procurement1 = true) = 0.22 %
  P(hasMemberRelatedToParticipant__procurement1 = true) = 0.22 %
```

The numbers are the GUI tutorial's: the query and its reasons for suspicion, with GraphDB or with this store.

1. **Open.** `UbfIO2RL` is the reader **UnBBayes File with PR-OWL 2 RL**.
2. **The store.** `TriplestoreKnowledgeBase.getInstance(mtheory)` is the **Triplestore Reasoner**; its
   controller's `setTriplestore` takes the store. The plug-in's own store, `SAILTriplestore`, connects to a
   GraphDB (or any Sesame) repository, as **Connect** does in the GUI. The in-memory store here loads the
   files; GraphDB also applies the OWL 2 RL rules, and the only inference these queries need from them, that
   each individual is `owl:sameAs` itself, the store adds with one SPARQL update.
3. **Query.** As above: `isSuspiciousProcurement(procurement1)`, with polymorphism.

## Known issues

- [#557](https://github.com/UnBBayes/unbbayes/issues/557): the SSBN algorithm prints a long trace on standard
  output; the program mutes it during the query.
- [#694](https://github.com/UnBBayes/unbbayes/issues/694): without a display, the Protégé plug-in's reader
  falls back to the OWL API and cannot read `VehicleIdentification.owl`; the Protégé program needs a display
  (or `xvfb-run`).
- [#695](https://github.com/UnBBayes/unbbayes/issues/695): without the RL plug-in's folder on the class path,
  the reader cannot find `pr-owl/pr-owl2rl.owl`, fetches it from pr-owl.org, gets a web page, and Protégé
  waits on a "Load Error" dialog. Put the folder on the class path, as above.

## Next steps

- [A PR-OWL 2 ontology in the MEBN editor](prowl2.md): the same query, in the editor.
- [A first MEBN model and query](mebn.md): MEBN in the editor, with a PR-OWL 1 MTheory and a PowerLoom
  situation.
- [The PR-OWL 2 text-mode plug-in](../wiki/the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md): the
  older notes on the plug-in's editor features.
- [PR-OWL](https://www.pr-owl.org/): the language, and the PR-OWL 2 upper ontology.

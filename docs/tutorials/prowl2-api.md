# A PR-OWL 2 ontology in text mode

In [A first MEBN model and query](mebn.md) the MTheory (the MEBN model) and the situation are two files: a
PR-OWL ontology and a PowerLoom knowledge base. *PR-OWL 2* puts both in one OWL 2 ontology. The MTheory's
random variables are tied to the ontology's classes and properties, and the situation is the ontology's own
individuals and facts, so an OWL reasoner answers the questions MEBN asks about it. The **PR-OWL 2 text mode**
plug-in reads such an ontology and runs MEBN queries on it without the editor. In this tutorial you query the
*Vehicle identification* ontology from a Java program, then with the plug-in's ready-made command. It takes
about fifteen minutes.

This page has no Portuguese version yet: the plug-in is used from code, and its editor part is not verified
(see [In the MEBN editor](#in-the-mebn-editor)).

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
    here. See [Tutorials](index.md) for the others.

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

With the text-mode plug-in installed, **File > Open** also opens PR-OWL 2 files in the MEBN editor. It asks
which reader to use: choose **UnBBayes File with PR-OWL 2 and structural reasoner**. The window then has two
more tabs, **Property2Node** (which OWL property each random variable stands for) and **Imports** (the
ontology's imports). For queries, select the knowledge base **PR-OWL 2 adaptive reasoner** in
**MEBN Options > Knowledge Base**. This part is not verified: the editor's answer to ObjectType(Obj1) is not
the one above, because it leaves out the report's findings
([#586](https://github.com/UnBBayes/unbbayes/issues/586)).

Two other plug-ins edit PR-OWL 2 ontologies with a graphical OWL editor: **PR-OWL 2** with Protégé 4.1
embedded (`unbbayes.gui.mebn.ontology.protege`) and **PR-OWL 2 RL** (`unbbayes.gui.mebn.prowl2rl`). Both
install and load, but neither can open a file today
([#585](https://github.com/UnBBayes/unbbayes/issues/585), [#156](https://github.com/UnBBayes/unbbayes/issues/156)),
so they have no tutorial until that is fixed.

## Known issues

- [#586](https://github.com/UnBBayes/unbbayes/issues/586): in the MEBN editor, the query of this page leaves
  out the report's findings (2 nodes and *Tracked* 80 %, instead of 7 nodes and 96.84 %).
- [#585](https://github.com/UnBBayes/unbbayes/issues/585): the Protégé PR-OWL 2 plug-in's `plugin.xml` names
  jars its zip does not ship, so opening a file fails with `NoClassDefFoundError`; PR-OWL 2 RL depends on it
  and fails the same way. Whether the embedded Protégé 4.1 runs on Java 21 is the next thing to check
  ([#156](https://github.com/UnBBayes/unbbayes/issues/156)).
- [#557](https://github.com/UnBBayes/unbbayes/issues/557): the SSBN algorithm prints a long trace on standard
  output; the program mutes it during the query.

## Next steps

- [A first MEBN model and query](mebn.md): MEBN in the editor, with a PR-OWL 1 MTheory and a PowerLoom
  situation.
- [The PR-OWL 2 text-mode plug-in](../wiki/the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md): the
  older notes on the plug-in's editor features.
- [PR-OWL](https://www.pr-owl.org/): the language, and the PR-OWL 2 upper ontology.

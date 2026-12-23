# Object-oriented networks with the API

This is [Object-oriented networks](oobn.md) without the editor: a Java program that opens the same Star Trek
classes, compiles the top class into a multiply-sectioned network (MSBN), enters the same evidence and reads the
same probabilities. Use it to build and query OOBNs in your own programs.

*Em português: [Redes orientadas a objetos com a API](../pt/redes-orientadas-a-objetos-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.oobn main=StarTrekOOBN args=modules/unbbayes.prs.oobn/examples/oobn/StarTrek/HarmPotentialST4T3.oobn -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed OOBN ZIP (with the
     MSBN ZIP it needs), runs it and compares its output with the Output block, on every build (#417, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the OOBN
    and MSBN plug-ins' ZIPs into a fresh UnBBayes download, compiles the program on this page against them,
    runs it and checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The OOBN and MSBN plug-ins, `unbbayes.prs.oobn-<version>-dist.zip` and `unbbayes.prs.msbn-<version>-dist.zip`
  from the same release, unzipped into the `plugins/` folder
  ([Install the OOBN plug-in](oobn.md#install-the-oobn-plug-in)). The OOBN folder's `examples/oobn/StarTrek/`
  has the classes, described in [The model](oobn.md#the-model).

## The program

Save it as `StarTrekOOBN.java` in your UnBBayes folder.

```java title="StarTrekOOBN.java"
import java.io.File;
import java.io.PrintStream;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IOOBNNode;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/** Opens the Star Trek OOBN, compiles it into an MSBN and asks it whether a ship may harm you. */
public class StarTrekOOBN {

    /** The nodes and states of StarShip0 the program prints. */
    private static final String[][] SHOWN = {
        { "Zone8_ZoneEShips", "C2" },
        { "StarShip0_OperatorSpecies", "Absurd" },
        { "StarShip0_OperatorSpecies", "Romulan" },
        { "StarShip0_OperatorSpecies", "Cardassian" },
        { "StarShip0_StarshipClass", "WarBird" },
        { "StarShip0_CloakMode", "True" },
        { "StarShip0_HarmPotential", "True" },
    };

    public static void main(String[] args) throws Exception {
        // The OOBN and MSBN plug-ins print debugging lines on standard output (#515): send them to the error output
        PrintStream out = System.out;
        System.setOut(System.err);

        // 1. Open the file; the classes it uses are read from the same folder
        File file = new File(args.length > 0 ? args[0] : "HarmPotentialST4T3.oobn");
        IObjectOrientedBayesianNetwork oobn = (IObjectOrientedBayesianNetwork) DefaultOOBNIO
                .newInstance(ObjectOrientedBayesianNetwork.newInstance("StarTrek")).load(file);
        IOOBNClass top = null;
        for (IOOBNClass oobnClass : oobn.getOOBNClassList()) {
            out.println("Class " + oobnClass.getClassName() + ": inputs " + names(oobnClass.getInputNodes())
                    + ", outputs " + names(oobnClass.getOutputNodes()));
            if (oobnClass.getClassName().equals("HarmPotentialST4T3")) {
                top = oobnClass;
            }
        }

        // 2. Compile the top class into an MSBN, one section per instance, then compile the MSBN
        SingleAgentMSBN msbn = (SingleAgentMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, top);
        Set<String> sections = new TreeSet<String>();
        for (int i = 0; i < msbn.getNetCount(); i++) {
            sections.add(msbn.getNetAt(i).getId());
        }
        out.println("Sections: " + sections);
        msbn.compile();

        // 3. The starship before any evidence: shift attention to its section and read it
        SubNetwork starship = section(msbn, "StarShip0");
        SubNetwork zone = section(msbn, "Zone8");
        msbn.shiftAttention(starship);
        float[] before = probabilities(starship);

        // 4. Two enemy ships in the zone: evidence in Zone8, then attention back on the starship
        msbn.shiftAttention(zone);
        ProbabilisticNode ships = (ProbabilisticNode) zone.getNode("Zone8_ZoneEShips");
        ships.addFinding(stateIndex(ships, "C2"));
        zone.updateEvidences();
        msbn.shiftAttention(starship);
        float[] after = probabilities(starship);

        out.println("StarShip0 before and after the evidence Zone8_ZoneEShips = C2:");
        out.println(String.format("%-26s %-11s %8s %10s", "Node", "State", "Before", "After"));
        for (int i = 0; i < SHOWN.length; i++) {
            out.println(String.format(Locale.ROOT, "%-26s %-11s %6.2f %% %8.2f %%", SHOWN[i][0], SHOWN[i][1],
                    100 * before[i], 100 * after[i]));
        }
    }

    /** The probabilities of the SHOWN states, read in a section. */
    private static float[] probabilities(SubNetwork section) {
        float[] p = new float[SHOWN.length];
        for (int i = 0; i < SHOWN.length; i++) {
            ProbabilisticNode node = (ProbabilisticNode) section.getNode(SHOWN[i][0]);
            p[i] = node.getMarginalAt(stateIndex(node, SHOWN[i][1]));
        }
        return p;
    }

    private static SubNetwork section(SingleAgentMSBN msbn, String id) {
        for (int i = 0; i < msbn.getNetCount(); i++) {
            if (msbn.getNetAt(i).getId().equals(id)) {
                return msbn.getNetAt(i);
            }
        }
        throw new IllegalArgumentException("no section " + id);
    }

    private static Set<String> names(Set<IOOBNNode> nodes) {
        Set<String> names = new TreeSet<String>();
        for (IOOBNNode node : nodes) {
            names.add(node.getName());
        }
        return names;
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

In your UnBBayes folder, with `<oobn>` and `<msbn>` replaced by the plug-ins' folders in `plugins/`
(`unbbayes.prs.oobn-<version>` and `unbbayes.prs.msbn-<version>`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/<oobn>/*:plugins/<msbn>/*" StarTrekOOBN.java
java -cp ".:unbbayes.jar:lib/*:plugins/<oobn>/*:plugins/<msbn>/*" StarTrekOOBN \
    plugins/<oobn>/examples/oobn/StarTrek/HarmPotentialST4T3.oobn
```

On Windows, separate the class path with `;` instead of `:`. The error output gets `log4j:WARN` lines and
the plug-ins' debugging lines ([#515](https://github.com/UnBBayes/unbbayes/issues/515)); they are harmless.

```text title="Output"
Class StarShip: inputs [StarShip_ZoneEShips, StarShip_ZoneFShips, Starship_DistFromOwn], outputs [CloakMode, HarmPotential, OperatorSpecies, StarshipClass]
Class Zone: inputs [CloakMode, ZoneMDPrev], outputs [ZoneEShips, ZoneFShips, ZoneMD, ZoneNature]
Class DistanceTimeslice: inputs [DistFromOwnPrev], outputs [DistFromOwn]
Class HarmPotentialST4T3: inputs [], outputs []
Sections: [DistanceTimeslice15, DistanceTimeslice18, DistanceTimeslice21, StarShip0, Zone8]
StarShip0 before and after the evidence Zone8_ZoneEShips = C2:
Node                       State         Before      After
Zone8_ZoneEShips           C2            2.41 %   100.00 %
StarShip0_OperatorSpecies  Absurd       86.07 %     0.19 %
StarShip0_OperatorSpecies  Romulan       2.72 %    24.59 %
StarShip0_OperatorSpecies  Cardassian    2.90 %    37.62 %
StarShip0_StarshipClass    WarBird       4.08 %    35.92 %
StarShip0_CloakMode        True          3.13 %    24.05 %
StarShip0_HarmPotential    True          8.12 %    57.45 %
```

The classes are those of [The model](oobn.md#the-model), and the probabilities those of step 4 of
[the GUI tutorial](oobn.md#4-two-enemy-ships).

## How it works

1. **Open.** `DefaultOOBNIO` reads the `.oobn` file and every class it names from the same folder, into an
   `IObjectOrientedBayesianNetwork`. Each `IOOBNClass` has its input nodes (`getInputNodes()`), its output nodes
   (`getOutputNodes()`) and all its nodes (`getAllNodes()`); in the top class, the instances are nodes of type
   `IOOBNNode.TYPE_INSTANCE`.
2. **Compile the class.** `OOBNToSingleAgentMSBNCompiler.compile(oobn, top)` does what the class list's compile
   button does: it builds a `SingleAgentMSBN` with one `SubNetwork` (section) per instance, whose nodes are
   named after the instance (`Zone8_ZoneEShips`). Sections that share nodes are linked through them.
   `msbn.compile()` builds the hypertree and the junction tree of each section, like the MSBN window's compile
   button.
3. **Read a section.** Only the active section is up to date. `shiftAttention(section)` makes another one
   active, carrying the evidence along the hypertree, as a click on a section does in the GUI.
4. **Enter evidence.** `addFinding(state)` and `updateEvidences()` on the active section, like a double-click in
   the evidence tree and **Propagate evidence**. The starship sees the evidence after the next
   `shiftAttention(starship)`.

The plug-ins write debugging lines to standard output ([#515](https://github.com/UnBBayes/unbbayes/issues/515)),
so the program keeps the real standard output in `out` and sends the rest to the error output.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Object-oriented networks](oobn.md): the classes and instances drawn in the editor.

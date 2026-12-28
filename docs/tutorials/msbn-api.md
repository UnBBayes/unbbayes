# Multiply-sectioned networks with the API

This is [Multiply-sectioned networks](msbn.md) without the editor: a Java program that opens the same folder of
sections, finds the nodes they share, compiles them, enters the same two pieces of evidence in two sections and
reads a third one after each. Use it to query MSBNs in your own programs.

*Em português: [Redes multisseccionadas com a API](../pt/redes-multisseccionadas-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.msbn main=StarTrekMSBN args=modules/unbbayes.prs.msbn/examples/msbn/starTrek -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MSBN ZIP, runs it
     and compares its output with the Output block, on every build (#418, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the MSBN
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The MSBN plug-in, `unbbayes.prs.msbn-<version>-dist.zip` from the same release, unzipped into the `plugins/`
  folder ([Install the MSBN plug-in](msbn.md#install-the-msbn-plug-in)). Its folder's `examples/msbn/starTrek/`
  has the sections, described in [The model](msbn.md#the-model).

## The program

Save it as `StarTrekMSBN.java` in your UnBBayes folder.

```java title="StarTrekMSBN.java"
import java.io.File;
import java.io.PrintStream;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;

/** Opens the Star Trek MSBN, enters evidence in two sections and reads a third one after each. */
public class StarTrekMSBN {

    /** The nodes and states of StarShip0 the program prints. */
    private static final String[][] SHOWN = {
        { "Zone8_ZoneEShips", "C2" },
        { "StarShip0_OperatorSpecies", "Cardassian" },
        { "DistanceTimeslice15_DistFromOwn", "Phaser2Range" },
        { "DistanceTimeslice15_DistFromOwn", "OutOfRange" },
        { "StarShip0_HarmPotential", "True" },
    };

    public static void main(String[] args) throws Exception {
        // The MSBN plug-in prints debugging lines on standard output (#515): send them to the error output
        PrintStream out = System.out;
        System.setOut(System.err);

        // 1. Open the folder: one section per .net file; nodes with the same name are shared
        SingleAgentMSBN msbn = DefaultMSBNIO.newInstance().loadMSBN(new File(args.length > 0 ? args[0] : "starTrek"));
        TreeMap<String, SubNetwork> sections = new TreeMap<String, SubNetwork>();
        for (int i = 0; i < msbn.getNetCount(); i++) {
            sections.put(msbn.getNetAt(i).getId(), msbn.getNetAt(i));
        }
        for (SubNetwork section : sections.values()) {
            out.println("Section " + section.getId() + ": " + nodes(section));
        }
        for (String a : sections.keySet()) {
            for (String b : sections.tailMap(a, false).keySet()) {
                Set<String> shared = nodes(sections.get(a));
                shared.retainAll(nodes(sections.get(b)));
                if (!shared.isEmpty()) {
                    out.println("Shared by " + a + " and " + b + ": " + shared);
                }
            }
        }

        // 2. Compile: the hypertree of sections, and a junction tree in each
        msbn.compile();
        SubNetwork starship = sections.get("StarShip0");
        msbn.shiftAttention(starship);
        float[][] p = new float[3][];
        p[0] = probabilities(starship);

        // 3. Two enemy ships in the zone: evidence in Zone8, then attention back on the starship
        evidence(msbn, sections.get("Zone8"), "Zone8_ZoneEShips", "C2");
        msbn.shiftAttention(starship);
        p[1] = probabilities(starship);

        // 4. Two time steps ago the ship was out of range: evidence in DistanceTimeslice21
        evidence(msbn, sections.get("DistanceTimeslice21"), "DistanceTimeslice21_DistFromOwn", "OutOfRange");
        msbn.shiftAttention(starship);
        p[2] = probabilities(starship);

        out.println("StarShip0 before any evidence, after ZoneEShips = C2, and after DistFromOwn = OutOfRange at time 21:");
        out.println(String.format("%-32s %-13s %8s %10s %10s", "Node", "State", "Before", "C2", "OutOfRange"));
        for (int i = 0; i < SHOWN.length; i++) {
            out.println(String.format(Locale.ROOT, "%-32s %-13s %6.2f %% %8.2f %% %8.2f %%", SHOWN[i][0],
                    SHOWN[i][1], 100 * p[0][i], 100 * p[1][i], 100 * p[2][i]));
        }
    }

    /** Shifts attention to a section and enters a finding in it. */
    private static void evidence(SingleAgentMSBN msbn, SubNetwork section, String nodeName, String state)
            throws Exception {
        msbn.shiftAttention(section);
        ProbabilisticNode node = (ProbabilisticNode) section.getNode(nodeName);
        node.addFinding(stateIndex(node, state));
        section.updateEvidences();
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

    private static Set<String> nodes(SubNetwork section) {
        Set<String> names = new TreeSet<String>();
        for (Node node : section.getNodes()) {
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

In your UnBBayes folder, with `<msbn>` replaced by the plug-in's folder in `plugins/`
(`unbbayes.prs.msbn-<version>`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/<msbn>/*" StarTrekMSBN.java
java -cp ".:unbbayes.jar:lib/*:plugins/<msbn>/*" StarTrekMSBN plugins/<msbn>/examples/msbn/starTrek
```

On Windows, separate the class path with `;` instead of `:`. The error output gets `log4j:WARN` lines and
the plug-in's debugging lines ([#515](https://github.com/UnBBayes/unbbayes/issues/515)); they are harmless.

```text title="Output"
Section DistanceTimeslice15: [DistanceTimeslice15_DistFromOwn, DistanceTimeslice18_DistFromOwn]
Section DistanceTimeslice18: [DistanceTimeslice18_DistFromOwn, DistanceTimeslice21_DistFromOwn]
Section DistanceTimeslice21: [DistanceTimeslice21_DistFromOwn, DistanceTimeslice21_DistFromOwnPrev]
Section StarShip0: [DistanceTimeslice15_DistFromOwn, StarShip0_CloakMode, StarShip0_HarmPotential, StarShip0_OperatorSpecies, StarShip0_StarshipClass, Zone8_ZoneEShips, Zone8_ZoneFShips]
Section Zone8: [Zone8_CloakMode, Zone8_ZoneEShips, Zone8_ZoneFShips, Zone8_ZoneMD, Zone8_ZoneMDPrev, Zone8_ZoneNature]
Shared by DistanceTimeslice15 and DistanceTimeslice18: [DistanceTimeslice18_DistFromOwn]
Shared by DistanceTimeslice15 and StarShip0: [DistanceTimeslice15_DistFromOwn]
Shared by DistanceTimeslice18 and DistanceTimeslice21: [DistanceTimeslice21_DistFromOwn]
Shared by StarShip0 and Zone8: [Zone8_ZoneEShips, Zone8_ZoneFShips]
StarShip0 before any evidence, after ZoneEShips = C2, and after DistFromOwn = OutOfRange at time 21:
Node                             State           Before         C2 OutOfRange
Zone8_ZoneEShips                 C2              2.41 %   100.00 %   100.00 %
StarShip0_OperatorSpecies        Cardassian      2.90 %    37.62 %    37.62 %
DistanceTimeslice15_DistFromOwn  Phaser2Range   22.14 %    22.14 %    13.60 %
DistanceTimeslice15_DistFromOwn  OutOfRange     18.81 %    18.81 %    43.93 %
StarShip0_HarmPotential          True            8.12 %    57.45 %    36.33 %
```

The sections and shared nodes are those of [The model](msbn.md#the-model), and the probabilities those of
[the GUI tutorial](msbn.md#5-the-ship-was-out-of-range).

## How it works

1. **Open.** `DefaultMSBNIO.loadMSBN(folder)` reads every `.net` file of the folder as a `SubNetwork` (a
   section) of a `SingleAgentMSBN`. Files without the `.net` extension are skipped. Sections are linked by the
   nodes they share, which have the same name in both files; a shared node's real table is in one section, and
   the other sections give it a uniform one.
2. **Compile.** `compile()` checks the sections, links them into a tree (the *hypertree*, rooted at the first
   section), triangulates them so that they agree on what they share, builds a junction tree in each one and
   makes their beliefs consistent. `compile(section)` does the same and makes that section the active one.
3. **Shift attention.** `shiftAttention(section)` makes that section the active one. A likelihood on a node that
   it shares moves to it, so that it can be changed there.
4. **Enter evidence.** `addFinding(state)` and `updateEvidences()` in the active section, as a double-click in
   the evidence tree and **Propagate evidence** do. Every section is then up to date with the evidence of all
   sections, in whatever order it was entered: the evidence on `DistanceTimeslice21` reaches StarShip0 through
   DistanceTimeslice18 and DistanceTimeslice15. If it can't all be true, `updateEvidences()` throws an
   `ImpossibleEvidenceException`.
5. **Take evidence back.** `resetEvidence()` on the node and `updateEvidences()` take back one finding, also one
   that was entered in another section on a shared node. `clearFindings()` of the MSBN takes back all.

The plug-in writes debugging lines to standard output ([#515](https://github.com/UnBBayes/unbbayes/issues/515)),
so the program keeps the real standard output in `out` and sends the rest to the error output.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Multiply-sectioned networks](msbn.md): the same steps in the editor.

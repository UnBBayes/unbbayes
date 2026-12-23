# Open and save other formats with the API

This is [Open and save other formats](file-formats-tutorial.md) without the editor: a Java program that opens a
network made with [Netica](https://www.norsys.com/) (`.dne`), saves it as XMLBIF (`.xml`), as NET compressed with
GZIP (`.net.gz`) and as Netica again, opens each saved file and checks that the probabilities are the same. Use it
to convert networks between formats in your own programs, or in a batch.

*Em português: [Abrir e salvar outros formatos com a API](../pt/formatos-de-arquivo-api.md).*

<!-- api-tutorial: plugin=core main=ConvertFormats args=release-examples/bn/dne/Threat_Assessment.dne target/api-tutorials/file-formats-converted -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the core download (plugin=core:
     these readers and writers are part of it, no ZIP), runs it and compares its output with the Output block, on
     every build (#412, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) unzips the UnBBayes
    download, compiles the program on this page against it, runs it and checks that it prints exactly the output
    shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder. Nothing else: the readers and writers of these formats are in
  `unbbayes.jar`, and the download's `plugins/` folder already has the plug-ins that show them in the editor
  (`unbbayes.io.DneIO`, `unbbayes.io.XMLBIFIO`, `unbbayes.io.GZIPNetIO`).
- The example `examples/bn/dne/Threat_Assessment.dne`, which is in the download.

## The program

Save it as `ConvertFormats.java` in your UnBBayes folder.

```java title="ConvertFormats.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.GZIPNetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Opens a Netica .dne network, saves it as XMLBIF, as NET in GZIP and as Netica again, opens each saved file and
 * checks that the probabilities after compiling are the same.
 */
public class ConvertFormats {

    /** The probabilities to compare: P(node = state). */
    static final String[][] SHOWN = { { "Threat", "High" }, { "AttackProfile", "Aggresive" },
            { "IFF", "Garbled" }, { "IDPlatform", "Airliner" } };

    public static void main(String[] args) throws Exception {
        File dne = new File(args.length > 0 ? args[0] : "examples/bn/dne/Threat_Assessment.dne");
        File folder = new File(args.length > 1 ? args[1] : "converted");
        folder.mkdirs();

        // 1. Open the Netica file and compile it
        ProbabilisticNetwork net = (ProbabilisticNetwork) new DneIO().load(dne);
        System.out.println("Opened " + dne.getName() + ": network " + net.getName() + ", "
                + net.getNodeCount() + " nodes");
        StringBuilder nodes = new StringBuilder(String.format(Locale.ROOT, "%-27s", "File"));
        StringBuilder states = new StringBuilder(String.format(Locale.ROOT, "%-27s", ""));
        for (String[] shown : SHOWN) {
            nodes.append(String.format(Locale.ROOT, " %13s", shown[0]));
            states.append(String.format(Locale.ROOT, " %13s", "= " + shown[1]));
        }
        System.out.println(nodes);
        System.out.println(states.toString().replaceAll("\\s+$", ""));
        show(dne.getName(), net);

        // 2. Save it in each format, open the saved file with the same class, compile it again
        BaseIO[] writers = { new XMLBIFIO(), new GZIPNetIO(), new DneIO() };
        String[] names = { "Threat_Assessment.xml", "Threat_Assessment.net.gz", "Threat_Assessment_copy.dne" };
        for (int i = 0; i < writers.length; i++) {
            File saved = new File(folder, names[i]);
            writers[i].save(saved, net);
            ProbabilisticNetwork back = (ProbabilisticNetwork) writers[i].load(saved);
            show(saved.getName(), back);
        }
    }

    /** Compiles the network and prints one line: the file name and the probabilities of SHOWN. */
    static void show(String label, ProbabilisticNetwork net) {
        new JunctionTreeAlgorithm(net).run();
        StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "%-27s", label));
        for (String[] shown : SHOWN) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNode(shown[0]);
            int state = -1;
            for (int s = 0; s < node.getStatesSize(); s++) {
                if (node.getStateAt(s).equals(shown[1])) {
                    state = s;
                }
            }
            line.append(String.format(Locale.ROOT, " %11.2f %%", 100 * node.getMarginalAt(state)));
        }
        System.out.println(line);
    }
}
```

## Compile and run it

In your UnBBayes folder:

```sh
javac -cp "unbbayes.jar:lib/*" ConvertFormats.java
java -cp ".:unbbayes.jar:lib/*" ConvertFormats examples/bn/dne/Threat_Assessment.dne converted
```

On Windows, separate the class path with `;` instead of `:`. The program may print some `log4j:WARN` lines on
the error output; they are harmless. It writes the three files into the folder `converted`.

```text title="Output"
Opened Threat_Assessment.dne: network Threat_Assessment_v3, 13 nodes
File                               Threat AttackProfile           IFF    IDPlatform
                                   = High   = Aggresive     = Garbled    = Airliner
Threat_Assessment.dne             33.55 %       26.00 %       28.85 %       15.37 %
Threat_Assessment.xml             33.55 %       26.00 %       28.85 %       15.37 %
Threat_Assessment.net.gz          33.55 %       26.00 %       28.85 %       15.37 %
Threat_Assessment_copy.dne        33.55 %       26.00 %       28.85 %       15.37 %
```

These are the numbers of [the GUI tutorial](file-formats-tutorial.md#2-compile-it): every format gives the same
probabilities.

## How it works

1. **One class per format.** Each format has a class in the package `unbbayes.io` that implements `BaseIO`:
   `load(File)` reads a network and `save(File, Graph)` writes one. `DneIO` is Netica's `.dne`, `XMLBIFIO` is
   UnBBayes's XMLBIF (it reads versions 0.4 to 0.6 and writes 0.6), and `GZIPNetIO` is the Hugin `.net` format
   compressed with GZIP. `NetIO` is the plain `.net`. The editor uses the same classes, through the plug-ins in
   its `plugins/` folder, and picks one from the file's extension.
2. **Netica, both ways.** From Java, `DneIO.save` writes a Netica file that `DneIO.load` reads back, as the last
   line shows. The editor does not offer it yet: its **Save as...** refuses a `.dne` name (see
   [the GUI tutorial](file-formats-tutorial.md#5-what-about-saving-as-netica)).
3. **Same probabilities.** `JunctionTreeAlgorithm` compiles each network; `getMarginalAt(state)` is the
   probability of a state. The four lines agree to the last decimal, so the tables survived every format.

## Next steps

- [File formats](../reference/file-formats.md): what each format keeps and loses.
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.

# Diagnose with the metaphor API

This is the medical part of [Try the metaphor plug-ins](metaphor.md) without the window: a Java program that
opens the same heart-disease network, checks the same findings in the metaphor's tree, and reads the
diagnoses and the report's findings. Use it to put a metaphor's questions and answers in your own program.

<!-- api-tutorial: plugin=unbbayes.metaphor main=MetaphorDiagnosis args=examples/bn/net/Cardio7Final4.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Medical Metaphor
     ZIP, runs it and compares its output with the Output block, on every build (#505, #443). -->

!!! warning "Experimental"
    The metaphor plug-ins are experimental ([#422](https://github.com/UnBBayes/unbbayes/issues/422)): their
    classes may change.

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the Medical
    Metaphor plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it
    and checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar`, the `lib/` folder, and the example `examples/bn/net/Cardio7Final4.net`
  (described in [The network](metaphor.md#the-network)).
- The Medical Metaphor plug-in, `unbbayes.metaphor-<version>-dist.zip` from the same release, unzipped into the
  `plugins/` folder ([Install the plug-ins](metaphor.md#install-the-plug-ins)). Its jar,
  `plugins/unbbayes.metaphor-<version>/unbbayes.metaphor-<version>.jar`, has the metaphor's classes.

## The program

Save it as `MetaphorDiagnosis.java` in your UnBBayes folder.

```java title="MetaphorDiagnosis.java"
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.metaphor.MetaphorTree;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Enters findings in the medical metaphor's tree and reads the likely diagnoses, as its window does. */
public class MetaphorDiagnosis {

    public static void main(String[] args) throws Exception {
        // the names are in Portuguese: print them in UTF-8 whatever the console's default
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");

        // 1. Open the network and compile it, as the metaphor's open button does
        File file = new File(args.length > 0 ? args[0] : "Cardio7Final4.net");
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        net.compile();
        // findings are the "description" nodes, diagnoses the "explanation" nodes with more than one state
        List<ProbabilisticNode> diagnoses = new ArrayList<ProbabilisticNode>();
        for (Node node : net.getExplanationNodes()) {
            if (node.getStatesSize() > 1) {
                diagnoses.add((ProbabilisticNode) node);
            }
        }
        out.println(net.getDescriptionNodes().size() + " findings, " + diagnoses.size() + " diagnoses.");

        // 2. The tree of findings the window shows; nothing checked yet
        MetaphorTree tree = new MetaphorTree(net);
        float[] before = diagnose(tree, diagnoses);

        // 3. A child with Down syndrome: check "Sim" (yes), as a left click in the tree does
        tree.setCheck(finding(net, "Síndrome de Down"), 0, MetaphorTree.CHECK_YES);
        float[] down = diagnose(tree, diagnoses);

        // 4. And an ECG with a left anterior hemiblock
        tree.setCheck(finding(net, "ECG com padrão de hemibloqueio anterior esquerdo"), 0, MetaphorTree.CHECK_YES);
        float[] ecg = diagnose(tree, diagnoses);

        out.println("P(diagnosis), with no findings, with Down syndrome, and with the ECG too:");
        for (int i = 0; i < diagnoses.size(); i++) {
            out.println(String.format(Locale.ROOT, "%-7s %-34s %6.2f %% %6.2f %% %6.2f %%",
                    diagnoses.get(i).getName(), diagnoses.get(i).getDescription(),
                    100 * before[i], 100 * down[i], 100 * ecg[i]));
        }

        // 5. The likely diagnoses (50 % or more), with the findings their report quotes
        for (int i = 0; i < diagnoses.size(); i++) {
            if (ecg[i] >= 0.5f) {
                ProbabilisticNode diagnosis = diagnoses.get(i);
                out.println("Likely: " + diagnosis.getDescription() + ". Its report quotes:");
                for (Object key : diagnosis.getPhrasesMap().getKeys()) {
                    ExplanationPhrase phrase = (ExplanationPhrase) diagnosis.getPhrasesMap().get(key);
                    if (phrase.getPhrase().trim().length() > 0
                            && phrase.getEvidenceType() != ExplanationPhrase.EXCLUSIVE_EVIDENCE_TYPE) {
                        out.println("  " + phrase.getNode());
                    }
                }
            }
        }
    }

    /** Enters the tree's checks as evidence, as the diagnosis button does; returns P(first state) of each. */
    private static float[] diagnose(MetaphorTree tree, List<ProbabilisticNode> diagnoses) throws Exception {
        tree.propagate();
        float[] yes = new float[diagnoses.size()];
        for (int i = 0; i < yes.length; i++) {
            yes[i] = diagnoses.get(i).getMarginalAt(0);
        }
        return yes;
    }

    /** The finding with this label (the text the tree shows). */
    private static Node finding(ProbabilisticNetwork net, String label) {
        for (Node node : net.getDescriptionNodes()) {
            if (node.getDescription().equals(label)) {
                return node;
            }
        }
        throw new IllegalArgumentException("No finding " + label);
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
javac -encoding UTF-8 -cp "unbbayes.jar:lib/*:plugins/unbbayes.metaphor-<version>/*" MetaphorDiagnosis.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.metaphor-<version>/*" MetaphorDiagnosis \
    examples/bn/net/Cardio7Final4.net
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines on
the error output first; they are harmless.

```text title="Output"
31 findings, 8 diagnoses.
P(diagnosis), with no findings, with Down syndrome, and with the ECG too:
DSAV    Defeito do Septo Atrioventricular    0.01 %  30.01 %  95.00 %
CIA     Comunicação Interatrial              0.01 %   0.01 %   0.01 %
CIV     Comunicação Interventricular         0.01 %   0.01 %   0.01 %
PCA     Persistência do Canal Arterial       0.01 %   0.01 %   0.01 %
FALLOT  Tetralogia de Fallot                 0.02 %   0.02 %   0.02 %
EAO     Estenose Aórtica                     0.01 %   0.01 %   0.01 %
COAO    Coarctação da Aorta                  0.03 %   0.03 %   0.03 %
EP      Estenose Pulmonar                   30.00 %  30.00 %  30.00 %
Likely: Defeito do Septo Atrioventricular. Its report quotes:
  Síndrome de Down
  ECG com padrão de hemibloqueio anterior esquerdo
  RX com cardiomegalia
```

These are the numbers of the table in [step 4 of the GUI tutorial](metaphor.md#4-add-a-second-finding), and
the findings its report quotes in step 5.

## How it works

1. **Open and compile.** `NetIO` reads the `.net` file and `compile()` builds the junction tree, as the
   metaphor's open button does. The findings are the network's *description* nodes,
   `getDescriptionNodes()`; the diagnoses its *explanation* nodes, `getExplanationNodes()`. The report skips
   diagnoses with a single state, and so does the program.
2. **The tree.** `MetaphorTree` is the tree of the **Entrada de evidencias** tab, a Swing `JTree` that the
   program never shows. It finds each finding in the network's hierarchy by its label.
3. **Check findings.** `setCheck(node, state, MetaphorTree.CHECK_YES)` marks a state *yes*, as a left click
   does; `CHECK_NO` marks it *no*, as a right click does. State 0 of each finding is *Sim*.
4. **Diagnose.** `propagate()` enters the checks as evidence (a *yes* as a finding, *no* states as zeros) and
   propagates, as the diagnosis button does. It throws an exception if the checks are impossible. Each
   diagnosis's probability is then `getMarginalAt(state)`.
5. **The report.** Each diagnosis keeps its report's sentences, `ExplanationPhrase`, in `getPhrasesMap()`: the
   finding it is about, `getNode()`, its kind, `getEvidenceType()` (trigger, necessary, complementary,
   exclusive...), and its text, `getPhrase()`. The window shows the non-exclusive ones for a likely diagnosis
   and the exclusive ones, under **Por que não?**, for an unlikely one.

Run it with other findings: their labels are in the tree of the window, or in the `tree = ...` line of the
`.net` file.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Try the metaphor plug-ins](metaphor.md): the same steps in the window, and the AFIN metaphor.

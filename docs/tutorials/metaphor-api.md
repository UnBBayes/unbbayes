# The metaphor plug-ins with the API

This is the medical part of [Try the metaphor plug-ins](metaphor.md) without the window: a Java program that
opens the same heart-disease network, checks the same findings in the metaphor's tree, and reads the
diagnoses and the report's findings. Use it to put a metaphor's questions and answers in your own program. A
second program, at the end, does the same with [the AFIN metaphor](#the-afin-metaphor).

*Em português: [Os plug-ins de metáfora com a API](../pt/metafora-api.md).*

<!-- api-tutorial: plugin=unbbayes.metaphor main=MetaphorDiagnosis args=examples/bn/net/Cardio7Final4.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Medical Metaphor
     ZIP, runs it and compares its output with the Output block, on every build (#505, #443). -->

!!! warning "Experimental"
    The metaphor plug-ins are experimental ([#422](https://github.com/UnBBayes/unbbayes/issues/422)): their
    classes may change.

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the Medical
    Metaphor plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it
    and checks that it prints exactly the output shown here; the same for the AFIN program, on the AFIN
    Metaphor's ZIP. See [Tutorials](index.md) for the others.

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

## The AFIN metaphor

This is [step 6 of the GUI tutorial](metaphor.md#6-the-afin-metaphor), the AFIN metaphor, without its window:
a program that opens `asia.net`, checks *yes* under **Positive X-ray?** and **Dyspnoea?** in the AFIN tree, and
prints the **Highest probability values** list, before and after.

<!-- api-tutorial: plugin=unbbayes.metaphor.afin main=AfinDiagnosis args=examples/bn/net/asia.net -->
<!-- run-api-tutorials.sh runs this program on the installed AFIN Metaphor ZIP (#691). -->

You need the AFIN Metaphor plug-in, `unbbayes.metaphor.afin-<version>-dist.zip`, unzipped into `plugins/`. Its
jar has the AFIN classes; its `lib/` folder has the Medical Metaphor's jar, `unbbayes.metaphor.jar`, which they
build on. The network, `examples/bn/net/asia.net`, comes with the UnBBayes download. Save the program as
`AfinDiagnosis.java`.

```java title="AfinDiagnosis.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.metaphor.afin.AFINMetaphorTree;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Checks two findings in the AFIN metaphor's tree and lists each variable's most probable state. */
public class AfinDiagnosis {

    public static void main(String[] args) throws Exception {
        // 1. Open the network and compile it, as the AFIN window's open button does
        File file = new File(args.length > 0 ? args[0] : "asia.net");
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        net.compile();

        // 2. The tree of the Finding entry tab: every variable of the network, nothing checked yet
        AFINMetaphorTree tree = new AFINMetaphorTree(net);
        System.out.println(net.getNodeCount() + " variables. With no findings:");
        printHighest(tree, net);

        // 3. Check "yes" under Positive X-ray? and under Dyspnoea?, as a left click in the tree does
        check(tree, net, "Positive X-ray?", "yes");
        check(tree, net, "Dyspnoea?", "yes");
        System.out.println("With Positive X-ray? = yes and Dyspnoea? = yes:");
        printHighest(tree, net);
    }

    /** Marks a state of the variable with this label "yes" in the tree. */
    private static void check(AFINMetaphorTree tree, ProbabilisticNetwork net, String label, String state) {
        for (Node node : net.getNodes()) {
            if (node.getDescription().equals(label)) {
                for (int s = 0; s < node.getStatesSize(); s++) {
                    if (node.getStateAt(s).trim().equals(state)) {
                        tree.setCheck(node, s, AFINMetaphorTree.CHECK_YES);
                        return;
                    }
                }
            }
        }
        throw new IllegalArgumentException("No variable " + label + " with a state " + state);
    }

    /**
     * Enters the checks as evidence and propagates, as "Obtains the result" does, then prints what the
     * "Highest probability values" list shows: for each variable, the states with 50 % or more.
     */
    private static void printHighest(AFINMetaphorTree tree, ProbabilisticNetwork net) throws Exception {
        tree.propagate();
        for (Node node : net.getNodes()) {
            ProbabilisticNode variable = (ProbabilisticNode) node;
            for (int s = 0; s < variable.getStatesSize(); s++) {
                if (variable.getMarginalAt(s) >= 0.5f) {
                    System.out.println(String.format(Locale.ROOT, "  %-24s %-4s %6.2f %%",
                            variable.getDescription(), variable.getStateAt(s).trim(), 100 * variable.getMarginalAt(s)));
                }
            }
        }
    }
}
```

Compile and run it in your UnBBayes folder:

```sh
A=plugins/unbbayes.metaphor.afin-<version>
javac -cp "unbbayes.jar:lib/*:$A/*:$A/lib/*" AfinDiagnosis.java
java -cp ".:unbbayes.jar:lib/*:$A/*:$A/lib/*" AfinDiagnosis examples/bn/net/asia.net
```

```text title="Output"
8 variables. With no findings:
  Positive X-ray?          no    88.97 %
  Has bronchitis           no    55.00 %
  Dyspnoea?                no    56.40 %
  Visit to Asia?           no    99.00 %
  Smoker?                  yes   50.00 %
  Smoker?                  no    50.00 %
  Has lung cancer          no    94.50 %
  Has tuberculosis         no    98.96 %
  Tuberculosis or cancer   no    93.52 %
With Positive X-ray? = yes and Dyspnoea? = yes:
  Positive X-ray?          yes  100.00 %
  Has bronchitis           yes   68.19 %
  Dyspnoea?                yes  100.00 %
  Visit to Asia?           no    98.60 %
  Smoker?                  yes   78.56 %
  Has lung cancer          yes   62.13 %
  Has tuberculosis         no    88.61 %
  Tuberculosis or cancer   yes   72.87 %
```

The second list is the table of [step 6](metaphor.md#6-the-afin-metaphor). With no findings, Smoker? is at
50 % for both states, so the list shows it twice.

`AFINMetaphorTree` is a `MetaphorTree` (above) that shows every variable of the network, not only the
findings of the network's hierarchy. `setCheck` and `propagate()` work as
in the Medical Metaphor. The window's **Highest probability values** list is each variable's states at 50 % or
more, in the network's order; the program prints the same.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Try the metaphor plug-ins](metaphor.md): the same steps in the window, and the AFIN metaphor.

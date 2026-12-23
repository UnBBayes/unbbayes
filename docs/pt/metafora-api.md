# Os plug-ins de metáfora com a API

Esta é a parte médica de [Experimentar os plug-ins de metáfora](metafora.md) sem a janela: um programa Java que
abre a mesma rede de cardiopatias, marca os mesmos achados na árvore da metáfora e lê os diagnósticos e os
achados do laudo. Use-o para pôr as perguntas e respostas de uma metáfora no seu próprio programa. Um segundo
programa, no fim, faz o mesmo com [a metáfora AFIN](#a-metáfora-afin).

*In English: [The metaphor plug-ins with the API](../tutorials/metaphor-api.md).*

<!-- api-tutorial: plugin=unbbayes.metaphor main=MetaphorDiagnosis args=examples/bn/net/Cardio7Final4.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Medical Metaphor
     ZIP, runs it and compares its output with the Output block, on every build (#505, #443). -->

!!! warning "Experimental"
    Os plug-ins de metáfora são experimentais ([#422](https://github.com/UnBBayes/unbbayes/issues/422)): suas
    classes podem mudar.

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in Medical Metaphor num download novo do UnBBayes, compila o programa desta página sobre ele, executa-o
    e confere que ele imprime exatamente a saída mostrada aqui; o mesmo para o programa AFIN, sobre o ZIP do
    AFIN Metaphor. Veja os outros em [Tutoriais](../tutorials/index.md).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases),
  descompactado: `unbbayes.jar`, a pasta `lib/` e o exemplo `examples/bn/net/Cardio7Final4.net`
  (descrito em [A rede](metafora.md#a-rede)).
- O plug-in Medical Metaphor, `unbbayes.metaphor-<version>-dist.zip` da mesma release, descompactado na pasta
  `plugins/` ([Instalar os plug-ins](metafora.md#instalar-os-plug-ins)). O jar dele,
  `plugins/unbbayes.metaphor-<version>/unbbayes.metaphor-<version>.jar`, tem as classes da metáfora.

## O programa

Salve-o como `MetaphorDiagnosis.java` na sua pasta do UnBBayes.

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

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em
`plugins/`):

```sh
javac -encoding UTF-8 -cp "unbbayes.jar:lib/*:plugins/unbbayes.metaphor-<version>/*" MetaphorDiagnosis.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.metaphor-<version>/*" MetaphorDiagnosis \
    examples/bn/net/Cardio7Final4.net
```

No Windows, separe o class path com `;` em vez de `:`. O programa imprime primeiro algumas linhas
`log4j:WARN` na saída de erro; elas são inofensivas.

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

São os números da tabela do [passo 4 do tutorial da janela](metafora.md#4-acrescentar-um-segundo-achado), e
os achados que o laudo dele cita no passo 5.

## Como funciona

1. **Abrir e compilar.** `NetIO` lê o arquivo `.net` e `compile()` monta a árvore de junção, como faz o botão
   de abrir da metáfora. Os achados são os nós de tipo *descrição* da rede, `getDescriptionNodes()`; os
   diagnósticos, os nós de tipo *explicação*, `getExplanationNodes()`. O laudo ignora diagnósticos com um só
   estado, e o programa também.
2. **A árvore.** `MetaphorTree` é a árvore da aba **Entrada de evidencias**, um `JTree` do Swing que o
   programa nunca mostra. Ela encontra cada achado na hierarquia da rede pelo rótulo.
3. **Marcar achados.** `setCheck(node, state, MetaphorTree.CHECK_YES)` marca um estado como *sim*, como faz o
   clique esquerdo; `CHECK_NO` marca como *não*, como faz o clique direito. O estado 0 de cada achado é *Sim*.
4. **Diagnosticar.** `propagate()` insere as marcas como evidências (um *sim* como achado, os estados *não*
   como zeros) e propaga, como faz o botão de diagnóstico. Ele lança uma exceção se as marcas forem
   impossíveis. A probabilidade de cada diagnóstico é então `getMarginalAt(state)`.
5. **O laudo.** Cada diagnóstico guarda as frases do seu laudo, `ExplanationPhrase`, em `getPhrasesMap()`: o
   achado de que trata, `getNode()`, o tipo, `getEvidenceType()` (*Trigger*, *Essencial*, *Complementar*,
   exclusiva...: os nomes que o laudo mostra), e o texto, `getPhrase()`. A janela mostra as não exclusivas para um diagnóstico provável e
   as exclusivas, em **Por que não?**, para um não provável.

Execute-o com outros achados: os rótulos deles estão na árvore da janela, ou na linha `tree = ...` do arquivo
`.net`.

## A metáfora AFIN

Este é o [passo 6 do tutorial da janela](metafora.md#6-a-metáfora-afin), a metáfora AFIN, sem a janela dela:
um programa que abre `asia.net`, marca *yes* sob **Positive X-ray?** e **Dyspnoea?** na árvore AFIN e imprime
a lista **Highest probability values** (Ocorrências com maiores probabilidades), antes e depois.

<!-- api-tutorial: plugin=unbbayes.metaphor.afin main=AfinDiagnosis args=examples/bn/net/asia.net -->
<!-- run-api-tutorials.sh runs this program on the installed AFIN Metaphor ZIP (#691). -->

Você precisa do plug-in AFIN Metaphor, `unbbayes.metaphor.afin-<version>-dist.zip`, descompactado em
`plugins/`. O jar dele tem as classes AFIN; a pasta `lib/` dele tem o jar do Medical Metaphor,
`unbbayes.metaphor.jar`, sobre o qual elas são construídas. A rede, `examples/bn/net/asia.net`, vem com o
download do UnBBayes. Salve o programa como `AfinDiagnosis.java`.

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

Compile e execute na sua pasta do UnBBayes:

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

A segunda lista é a tabela do [passo 6](metafora.md#6-a-metáfora-afin). Sem achados, Smoker? fica em 50 % nos
dois estados, então a lista o mostra duas vezes.

`AFINMetaphorTree` é uma `MetaphorTree` (acima) que mostra todas as variáveis da rede, não só os achados da
hierarquia da rede. `setCheck` e `propagate()` funcionam como na Medical Metaphor. A lista
**Highest probability values** da janela são os estados de cada variável com 50 % ou mais, na ordem da rede; o
programa imprime o mesmo.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes em Java.
- [Experimentar os plug-ins de metáfora](metafora.md): os mesmos passos na janela, e a metáfora AFIN.

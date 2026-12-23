# Encontrar a explicação mais provável com a API

Esta é a página [Encontrar a explicação mais provável](explicacao-mais-provavel.md) sem o editor: um programa
Java que abre a rede *Asia*, insere um raio X positivo e pede ao plug-in *JunctionTreeLPEAlgorithm* a
explicação mais provável e a menos provável, com suas probabilidades. Use-o para explicar casos nos seus
próprios programas, ou muitos casos de uma vez.

*In English: [Find the most probable explanation with the API](../tutorials/most-probable-explanation-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm main=MostProbableExplanation args=examples/bn/net/asia.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed plug-in ZIP,
     runs it and compares its output with the Output block, on every build (#419, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in (e o ZIP da árvore de junção incremental de que ele precisa) num download novo do UnBBayes, compila
    o programa desta página com ele, executa-o e confere que ele imprime exatamente a saída mostrada aqui. Veja
    os outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar`, a pasta `lib/` e `examples/bn/net/asia.net`.
- O plug-in e a árvore de junção incremental sobre a qual ele é construído, descompactados na pasta `plugins/`
  ([Instale o plug-in](explicacao-mais-provavel.md#instale-o-plug-in)). Os jars deles são
  `plugins/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-<version>/*.jar` e
  `plugins/unbbayes.prs.bn.incrementalJT-<version>/*.jar`.

## O programa

Salve-o como `MostProbableExplanation.java` na sua pasta do UnBBayes.

```java title="MostProbableExplanation.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;

/** Finds the most and the least probable explanation of a positive X-ray in the Asia network. */
public class MostProbableExplanation {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "asia.net");

        // 1. The probability of the evidence, X = yes, with the ordinary junction tree
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        JunctionTreeAlgorithm junctionTree = new JunctionTreeAlgorithm(net);
        junctionTree.run();
        xrayPositive(net, junctionTree);
        float evidence = net.PET();
        System.out.println(String.format(Locale.ROOT, "P(X = yes) = %.2f %%", 100 * evidence));

        // 2. The most probable explanation: the MAP algorithm over every node
        explain("Most probable explanation", new JunctionTreeMAPAlgorithm(), file, evidence);

        // 3. The least probable explanation that is still possible
        explain("Least probable explanation", new JunctionTreeLPEAlgorithm(), file, evidence);
    }

    /**
     * Compiles the network with the algorithm, enters X = yes and prints the explanation the algorithm finds,
     * with its probability.
     */
    private static void explain(String title, JunctionTreeMAPAlgorithm algorithm, File file, float evidence)
            throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        // enter the explanation as evidence, instead of marking its states as 100 % as the editor does
        algorithm.setToCalculateProbOfNonMPE(false);
        algorithm.setNetwork(net);
        algorithm.run();
        xrayPositive(net, algorithm);

        System.out.println(title + ", given X = yes:");
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            System.out.println(String.format("  %s = %-3s  (%s)", node.getName(),
                    node.getStateAt(node.getEvidence()), node.getDescription()));
        }
        // with every node set, the probability of the evidence is the probability of the explanation
        float joint = net.PET();
        System.out.println(String.format(Locale.ROOT, "  P(explanation, X = yes) = %.3g %%", 100 * joint));
        System.out.println(String.format(Locale.ROOT, "  P(explanation | X = yes) = %.3g %%",
                100 * joint / evidence));
    }

    /** Enters X = yes and propagates. */
    private static void xrayPositive(ProbabilisticNetwork net, JunctionTreeAlgorithm algorithm) {
        ProbabilisticNode xray = (ProbabilisticNode) net.getNode("X");
        xray.addFinding(0); // the states of X are yes, no
        algorithm.propagate();
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<lpe>` e `<ijt>` trocados pelas versões dos plug-ins (os nomes das pastas deles
em `plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-<lpe>/*:plugins/unbbayes.prs.bn.incrementalJT-<ijt>/*"
javac -cp "$CP" MostProbableExplanation.java
java -cp ".:$CP" MostProbableExplanation examples/bn/net/asia.net
```

No Windows, separe o class path com `;` em vez de `:`. O programa imprime algumas linhas `log4j:WARN` e a linha
`Current version returns only 1 MPE` na saída de erro; elas são inofensivas
([#537](https://github.com/UnBBayes/unbbayes/issues/537)).

```text title="Output"
P(X = yes) = 11.03 %
Most probable explanation, given X = yes:
  X = yes  (Positive X-ray?)
  B = yes  (Has bronchitis)
  D = yes  (Dyspnoea?)
  A = no   (Visit to Asia?)
  S = yes  (Smoker?)
  L = yes  (Has lung cancer)
  T = no   (Has tuberculosis)
  E = yes  (Tuberculosis or cancer)
  P(explanation, X = yes) = 2.59 %
  P(explanation | X = yes) = 23.5 %
Least probable explanation, given X = yes:
  X = yes  (Positive X-ray?)
  B = yes  (Has bronchitis)
  D = no   (Dyspnoea?)
  A = yes  (Visit to Asia?)
  S = no   (Smoker?)
  L = yes  (Has lung cancer)
  T = yes  (Has tuberculosis)
  E = yes  (Tuberculosis or cancer)
  P(explanation, X = yes) = 7.35e-06 %
  P(explanation | X = yes) = 6.66e-05 %
```

São as explicações dos passos 3 e 4 do [tutorial com o editor](explicacao-mais-provavel.md), com as mesmas
probabilidades, aqui com três algarismos significativos.

## Como funciona

1. **A probabilidade da evidência.** O `JunctionTreeAlgorithm` comum compila a rede; `addFinding(0)` põe X no
   primeiro estado, `yes`, `propagate()` atualiza a rede, e `PET()` é a probabilidade de toda a evidência
   inserida, aqui P(X = yes).
2. **A explicação mais provável.** `JunctionTreeMAPAlgorithm` é o **Máximo a Posteriori** do diálogo **Opções
   Globais** do editor. Ele compila uma árvore de junção que *maximiza* sobre os estados em vez de somá-los,
   então propagar a evidência encontra o estado mais provável de cada nó *em conjunto*. Com
   `setNodesToIgnore(nodes)`, ele considera só os outros nós (MAP), como desmarcar nós no diálogo.
3. **A explicação menos provável.** `JunctionTreeLPEAlgorithm`, a **Árvore de Junção - LPE** do diálogo,
   *minimiza* em vez disso, pulando as combinações impossíveis (probabilidade 0).
4. **Duas formas de mostrá-la.** Por padrão (`setToCalculateProbOfNonMPE(true)`, o jeito do editor), o estado
   de cada nó na explicação fica com 100 % e os outros estados com um valor relativo. Com `false`, como aqui, o
   algoritmo insere a explicação como evidência em todos os nós e propaga: `getEvidence()` dá o estado de cada
   nó, e `PET()`, a probabilidade de toda a evidência, é a probabilidade da explicação junto com X = yes.
   Dividida por P(X = yes), é a probabilidade da explicação depois de conhecido o raio X.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java.
- [Inference and learning algorithms](../reference/algorithms.md) (em inglês).

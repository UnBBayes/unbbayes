# Escolher a árvore de junção incremental com a API

Esta é a página [Escolher a árvore de junção incremental](arvore-de-juncao-incremental.md) em código Java, onde o
reaproveitamento da árvore de junção funciona hoje. O programa compila a rede *Pathfinder*, edita-a duas vezes e
compila de novo depois de cada edição com o mesmo algoritmo: uma vez ele reaproveita a árvore de junção, a outra
compila do zero. Use-o em programas que editam e recompilam redes grandes.

*In English: [The incremental junction tree with the API](../tutorials/incremental-junction-tree-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.bn.incrementalJT main=IncrementalCompile args=examples/bn/net/Pathfinder.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed plug-in ZIP,
     runs it and compares its output with the Output block, on every build (#419, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in num download novo do UnBBayes, compila o programa desta página com ele, executa-o e confere que ele
    imprime exatamente a saída mostrada aqui. Veja os outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`. O zip não inclui a rede de exemplo: baixe o
  [`Pathfinder.net`](https://raw.githubusercontent.com/UnBBayes/unbbayes/v4.48.85/examples/bn/net/Pathfinder.net) do GitHub
  (ou a [página do arquivo](https://github.com/UnBBayes/unbbayes/blob/v4.48.85/examples/bn/net/Pathfinder.net)) e salve-o na sua pasta do UnBBayes, como `examples/bn/net/Pathfinder.net` abaixo,
  ou mude o caminho.
- O plug-in, versão 1.0.4 ou posterior, descompactado na pasta `plugins/`
  ([Instale o plug-in](arvore-de-juncao-incremental.md#instale-o-plug-in)). O jar dele é
  `plugins/unbbayes.prs.bn.incrementalJT-<version>/*.jar`. (A versão 1.0.3 reaproveita a árvore de junção também
  depois da segunda edição, e erra as probabilidades:
  [#578](https://github.com/UnBBayes/unbbayes/issues/578).)

## O programa

Salve-o como `IncrementalCompile.java` na sua pasta do UnBBayes.

```java title="IncrementalCompile.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Compiles Pathfinder, edits it twice, and recompiles with the incremental junction tree after each edit. */
public class IncrementalCompile {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "Pathfinder.net");
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm();
        algorithm.setToHaltOnDynamicJunctionTreeFailure(true); // fail loudly instead of compiling from scratch
        System.out.println(net.getNodeCount() + " nodes; the junction tree is reused above "
                + algorithm.getDynamicJunctionTreeNetSizeThreshold() + " nodes");

        // 1. Compile once, as the editor's Compile button does
        compile(algorithm, net, "First compile");

        // 2. Remove a finding you no longer use, the patient's age, and compile again
        net.removeNode(net.getNode("AGE"));
        compile(algorithm, net, "Without AGE");

        // 3. Add a new test for Hodgkin's disease, a child of the diagnosis, and compile again
        addHodgkinTest(net);
        compile(algorithm, net, "With HD_test");
        ProbabilisticNode test = (ProbabilisticNode) net.getNode("HD_test");
        System.out.println(String.format(Locale.ROOT, "  P(HD_test = positive) = %.2f %%", 100 * test.getMarginalAt(0)));

        // 4. The same edits compiled from scratch by the ordinary junction tree give the same probabilities
        ProbabilisticNetwork fresh = (ProbabilisticNetwork) new NetIO().load(file);
        fresh.removeNode(fresh.getNode("AGE"));
        addHodgkinTest(fresh);
        new JunctionTreeAlgorithm(fresh).run();
        System.out.println(String.format(Locale.ROOT, "Largest difference from a compile from scratch: %.4f",
                largestDifference(net, fresh)));
    }

    /**
     * Resets the evidence, sets the network and runs the algorithm, as the editor does, then tells whether the
     * algorithm reused the junction tree of the previous compile.
     */
    static void compile(IncrementalJunctionTreeAlgorithm algorithm, ProbabilisticNetwork net, String title) {
        IJunctionTree before = net.getJunctionTree();
        net.resetEvidences();
        algorithm.setNetwork(net);
        algorithm.run();
        IJunctionTree after = net.getJunctionTree();
        System.out.println(title + ": " + after.getCliques().size() + " cliques, "
                + (before == null ? "new junction tree" : before == after ? "junction tree reused" : "compiled from scratch"));
    }

    /** Adds the node HD_test (positive, negative), a child of Fault, the diagnosis. */
    static void addHodgkinTest(ProbabilisticNetwork net) throws Exception {
        ProbabilisticNode test = new ProbabilisticNode();
        test.setName("HD_test");
        test.appendState("positive");
        test.appendState("negative");
        test.getProbabilityFunction().addVariable(test);
        net.addNode(test);
        Node fault = net.getNode("Fault");
        net.addEdge(new Edge(fault, test));
        // positive in 90 % of the Hodgkin's disease diagnoses (their names end with HD), 5 % of the others
        PotentialTable table = test.getProbabilityFunction();
        for (int diagnosis = 0; diagnosis < fault.getStatesSize(); diagnosis++) {
            float positive = fault.getStateAt(diagnosis).endsWith("HD") ? 0.9f : 0.05f;
            table.setValue(new int[] { 0, diagnosis }, positive);
            table.setValue(new int[] { 1, diagnosis }, 1 - positive);
        }
    }

    /** @return the largest difference between the probabilities of the nodes of two networks */
    static double largestDifference(ProbabilisticNetwork a, ProbabilisticNetwork b) {
        double largest = 0;
        for (Node node : b.getNodes()) {
            ProbabilisticNode expected = (ProbabilisticNode) node;
            ProbabilisticNode actual = (ProbabilisticNode) a.getNode(node.getName());
            for (int i = 0; i < expected.getStatesSize(); i++) {
                largest = Math.max(largest, Math.abs(expected.getMarginalAt(i) - actual.getMarginalAt(i)));
            }
        }
        return largest;
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em `plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.prs.bn.incrementalJT-<version>/*"
javac -cp "$CP" IncrementalCompile.java
java -cp ".:$CP" IncrementalCompile examples/bn/net/Pathfinder.net
```

No Windows, separe o class path com `;` em vez de `:`. O programa pode imprimir algumas linhas `log4j:WARN` na
saída de erro; elas são inofensivas.

```text title="Output"
135 nodes; the junction tree is reused above 100 nodes
First compile: 118 cliques, new junction tree
Without AGE: 118 cliques, junction tree reused
With HD_test: 118 cliques, compiled from scratch
  P(HD_test = positive) = 20.89 %
Largest difference from a compile from scratch: 0.0000
```

## Como funciona

1. **A primeira compilação.** `IncrementalJunctionTreeAlgorithm` compila como a árvore de junção comum e guarda
   uma cópia da rede, porque o Pathfinder tem mais de `getDynamicJunctionTreeNetSizeThreshold()` nós (100; mude
   com `setDynamicJunctionTreeNetSizeThreshold`). `compile` chama `setNetwork` e `run()` no mesmo algoritmo a cada
   vez, como o editor faz.
2. **Reaproveitamento.** Na vez seguinte, `run()` compara a rede com essa cópia e, se puder, muda só a parte da
   árvore de junção que a edição tocou. Remover `AGE`, um achado do qual nada depende, é uma edição assim: o objeto
   da árvore de junção é o mesmo depois da compilação.
3. **Compilar do zero.** Desde a versão 1.0.4, ela compila do zero quando a edição muda a tabela de um nó,
   acrescenta um arco ou acrescenta um nó com pais, como `HD_test` aqui: o reaproveitamento errava nesses casos
   ([#578](https://github.com/UnBBayes/unbbayes/issues/578)). A comparação com o `JunctionTreeAlgorithm` comum,
   com as mesmas edições a partir de uma cópia nova da rede, mostra que as probabilidades batem.
4. **Falhas.** Se o reaproveitamento falha, `run()` compila do zero sem avisar.
   `setToHaltOnDynamicJunctionTreeFailure(true)` faz ele lançar uma exceção em vez disso, para você ver a falha.
   No editor, o reaproveitamento sempre falha assim ([#582](https://github.com/UnBBayes/unbbayes/issues/582)), e
   é por isso que o editor não fica mais rápido.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java.
- [Inference and learning algorithms](../reference/algorithms.md) (em inglês).

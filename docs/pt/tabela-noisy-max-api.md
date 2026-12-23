# Preencher uma tabela com Noisy-MAX com a API

Esta é a página [Preencher uma tabela com Noisy-MAX](tabela-noisy-max.md) sem o editor: um programa Java que abre
a rede *Fever*, dá um número por causa, deixa o plug-in *NoisyMax* preencher a tabela inteira de Fever e pergunta
qual causa explica melhor uma febre. Use-o para montar tabelas de nós com muitos pais nos seus próprios programas.

*In English: [Fill a table with Noisy-MAX with the API](../tutorials/noisy-max-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.bn.inference.extension.NoisyMax main=NoisyMaxFever args=modules/unbbayes.prs.bn.inference.extension.NoisyMax/examples/Fever.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed plug-in ZIP,
     runs it and compares its output with the Output block, on every build (#419, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in num download novo do UnBBayes, compila o programa desta página com ele, executa-o e confere que ele
    imprime exatamente a saída mostrada aqui. Veja os outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in, descompactado na pasta `plugins/`
  ([Instale o plug-in](tabela-noisy-max.md#instale-o-plug-in)). O jar dele é
  `plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<version>/*.jar`, e a rede de exemplo é
  `plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<version>/examples/Fever.net`.

## O programa

Salve-o como `NoisyMaxFever.java` na sua pasta do UnBBayes.

```java title="NoisyMaxFever.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;

/** Fills the table of Fever from one number per cause with Noisy-MAX, then asks which cause explains a fever. */
public class NoisyMaxFever {

    /** The causes, and the probability that each one alone gives a fever. */
    static final String[] CAUSES = { "Cold", "Flu", "Malaria" };
    static final float[] FEVER_IF_ONLY = { 0.4f, 0.8f, 0.9f };

    public static void main(String[] args) throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
                new File(args.length > 0 ? args[0] : "Fever.net"));
        ProbabilisticNode fever = (ProbabilisticNode) net.getNode("Fever");
        PotentialTable table = fever.getProbabilityFunction();

        // 1. One number per cause: the column where only that cause is present (state yes, index 1)
        for (int c = 0; c < CAUSES.length; c++) {
            int[] cell = new int[table.getVariablesSize()]; // every parent at its first state, no
            cell[table.getVariableIndex(net.getNode(CAUSES[c]))] = 1;
            cell[0] = 1; // Fever = yes
            table.setValue(cell, FEVER_IF_ONLY[c]);
            cell[0] = 0; // Fever = no
            table.setValue(cell, 1 - FEVER_IF_ONLY[c]);
        }

        // 2. Noisy-MAX fills in every other column
        new SimpleICICPTConverter(Distribution.NOISY_MAX).forceCPTToIndependenceCausalInfluence(table);
        System.out.println("P(Fever = yes | Cold, Flu, Malaria):");
        for (int i = 0; i < table.tableSize(); i++) {
            int[] cell = table.getMultidimensionalCoord(i);
            if (cell[0] != 1) {
                continue; // print only the Fever = yes cells
            }
            System.out.println(String.format(Locale.ROOT, "  %-3s %-3s %-3s  %.3f", state(table, cell, "Cold"),
                    state(table, cell, "Flu"), state(table, cell, "Malaria"), table.getValue(i)));
        }

        // 3. Compile, then enter Fever = yes
        JunctionTreeAlgorithm junctionTree = new JunctionTreeAlgorithm(net);
        junctionTree.run();
        System.out.println(String.format(Locale.ROOT, "P(Fever = yes) = %.2f %%", 100 * fever.getMarginalAt(1)));
        fever.addFinding(1);
        junctionTree.propagate();
        System.out.println("Given Fever = yes:");
        for (String cause : CAUSES) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNode(cause);
            System.out.println(String.format(Locale.ROOT, "  P(%s = yes) = %.2f %%", cause,
                    100 * node.getMarginalAt(1)));
        }
    }

    /** @return the state of the named parent in a cell of the table */
    private static String state(PotentialTable table, int[] cell, String name) {
        for (int v = 1; v < table.getVariablesSize(); v++) {
            INode variable = table.getVariableAt(v);
            if (variable.getName().equals(name)) {
                return variable.getStateAt(cell[v]);
            }
        }
        throw new IllegalArgumentException(name);
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em `plugins/`):

```sh
PLUGIN="plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<version>"
CP="unbbayes.jar:lib/*:$PLUGIN/*"
javac -cp "$CP" NoisyMaxFever.java
java -cp ".:$CP" NoisyMaxFever "$PLUGIN/examples/Fever.net"
```

No Windows, separe o class path com `;` em vez de `:`. O programa pode imprimir algumas linhas `log4j:WARN` na
saída de erro; elas são inofensivas.

```text title="Output"
P(Fever = yes | Cold, Flu, Malaria):
  no  no  no   0.000
  no  no  yes  0.900
  no  yes no   0.800
  no  yes yes  0.980
  yes no  no   0.400
  yes no  yes  0.940
  yes yes no   0.880
  yes yes yes  0.988
P(Fever = yes) = 19.77 %
Given Fever = yes:
  P(Cold = yes) = 68.74 %
  P(Flu = yes) = 41.76 %
  P(Malaria = yes) = 4.65 %
```

É a tabela do passo 3 do [tutorial com o editor](tabela-noisy-max.md) e as probabilidades do passo 4.

## Como funciona

1. **Um número por causa.** A tabela de Fever tem Fever como primeira variável e os pais depois dela, então uma
   célula é um array de índices de estados, o de Fever primeiro. Para cada causa, o programa escreve o número
   dela na coluna em que só aquela causa está em `yes` (índice 1) e os outros pais em `no` (índice 0), e 1 menos
   esse número na célula `no`. São as células que a aba **Noisy Min/Max/XOR/Add** escreve.
2. **O Noisy-MAX preenche o resto.** `SimpleICICPTConverter` com `Distribution.NOISY_MAX` é o que o botão
   **Confirmar** (*Confirm*) da aba executa. `forceCPTToIndependenceCausalInfluence` lê as colunas com uma só
   causa e calcula todas as outras a partir delas: a febre só falta se cada causa presente falhar sozinha.
   `NOISY_MIN`, `NOISY_XOR` e `NOISY_ADD` são as outras distribuições da aba.
3. **Inferência.** Agora a tabela é uma tabela comum: `JunctionTreeAlgorithm` compila a rede,
   `getMarginalAt(1)` é a probabilidade de `yes`, e `addFinding(1)` com `propagate()` insere Fever = yes.
   `ICIFactorizationJunctionTreeAlgorithm`, o **Junction Tree with ICI** do editor, pode substituí-lo (crie-o
   sem argumentos, depois chame `setNetwork(net)`); ele dá as mesmas probabilidades.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java.
- [Inference and learning algorithms](../reference/algorithms.md) (em inglês).

# Experimentar as redes bayesianas subjetivas com a API

Esta é a página [Experimentar as redes bayesianas subjetivas](sbn.md) sem o editor: um programa Java que abre
a mesma rede com as suas contagens, mostra as opiniões da aba Opinion Table, compila a rede com Monte-Carlo SBN
e pergunta o que um alarme diz sobre um intruso. Use-o para rodar SBNs nos seus próprios programas.

*In English: [Try subjective Bayesian networks with the API](../tutorials/sbn-api.md).*

!!! warning "Experimental"
    O plug-in SBN é **experimental**: funciona nos passos abaixo, mas tem arestas (veja os
    [problemas conhecidos](sbn.md#problemas-conhecidos) do tutorial com a interface) e pode mudar.

<!-- api-tutorial: plugin=unbbayes.prs.sbn.plugin main=SubjectiveNetwork args=modules/unbbayes.prs.sbn/plugin/examples/intruder.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed SBN ZIP,
     runs it and compares its output with the Output block, on every build (#504, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in SBN num download novo do UnBBayes, compila o programa desta página com ele, executa-o e confere que
    ele mostra exatamente a saída daqui. Veja os outros em [Tutoriais](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes, da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in SBN, `unbbayes.prs.sbn.plugin-<version>-dist.zip` da mesma release, e o plug-in de aprendizagem
  1.17.0 ou mais novo, `unbbayes.learning-1.18.0-dist.zip` da release própria dele,
  [learning-v1.18.0](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v1.18.0), os dois
  descompactados na pasta `plugins/` ([Instale o plug-in SBN](sbn.md#instale-o-plug-in-sbn)). A pasta
  `examples/` do SBN tem a rede, `intruder.net` (descrita em [A rede](sbn.md#a-rede)).

## O programa

Salve-o como `SubjectiveNetwork.java` na sua pasta do UnBBayes.

```java title="SubjectiveNetwork.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.sbn.IOpinionTableBuilder;
import unbbayes.prs.sbn.IterativeJunctionTreeSBNAlgorithm;

/** Opens intruder.net with its counts, shows opinions, and asks what an alarm says about an intruder. */
public class SubjectiveNetwork {

    /** How many Monte Carlo runs to average after the evidence. */
    static final int RUNS = 10000;

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "intruder.net");

        // 1. Open the network with the reader that keeps the counts: NET (Dirichlet dist.)
        ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);

        // 2. The opinions the counts give, as in the Opinion Table tab
        printOpinions(net, "Intruder");
        printOpinions(net, "Alarm");

        // 3. Compile with Monte-Carlo SBN: each node gets an "uncertainty" state
        IterativeJunctionTreeSBNAlgorithm sbn = new IterativeJunctionTreeSBNAlgorithm();
        sbn.setSeed(1); // semente fixa: as mesmas opiniões a cada execução
        sbn.setNet(net);
        sbn.run();
        System.out.println("After Compile:");
        printMarginals(net);

        // 4. The alarm is on. Monte Carlo: every run differs a little, so average many runs
        double[][] sums = new double[net.getNodeCount()][];
        for (int run = 0; run < RUNS; run++) {
            ProbabilisticNetwork fresh = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
            IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
            algorithm.setNet(fresh);
            algorithm.run();
            TreeVariable alarm = (TreeVariable) fresh.getNode("Alarm");
            alarm.addFinding(alarm.getStateIndex("on"));
            algorithm.propagate();
            for (int i = 0; i < fresh.getNodeCount(); i++) {
                TreeVariable node = (TreeVariable) fresh.getNodeAt(i);
                if (sums[i] == null) {
                    sums[i] = new double[node.getStatesSize()];
                }
                for (int s = 0; s < node.getStatesSize(); s++) {
                    sums[i][s] += node.getMarginalAt(s);
                }
            }
        }
        System.out.println("Given Alarm = on, average of " + RUNS + " runs, to the nearest 5 %:");
        for (int i = 0; i < net.getNodeCount(); i++) {
            Node node = net.getNodeAt(i);
            for (int s = 0; s < node.getStatesSize(); s++) {
                long nearest5 = 5 * Math.round(100 * sums[i][s] / RUNS / 5);
                System.out.println(String.format(Locale.ROOT, "  %-9s %-12s %3d %%", node.getName(),
                        node.getStateAt(s), nearest5));
            }
        }
    }

    /** Prints a node's opinion table: one column per state of its parents, uncertainty last. */
    private static void printOpinions(ProbabilisticNetwork net, String name) {
        IOpinionTableBuilder builder = IOpinionTableBuilder.newInstance();
        builder.loadProbabilityFunction(
                (IProbabilityFunction) net.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + name));
        PotentialTable opinions = (PotentialTable) builder.getOpinionTable();
        Node node = (Node) opinions.getVariableAt(0);
        int rows = node.getStatesSize();
        System.out.println("Opinions of " + name + ":");
        for (int column = 0; column < opinions.tableSize() / rows; column++) {
            StringBuilder line = new StringBuilder(opinions.getVariablesSize() > 1 ? "  " : " ");
            if (opinions.getVariablesSize() > 1) {
                Node parent = (Node) opinions.getVariableAt(1);
                line.append(String.format("%s = %-8s", parent.getName(), parent.getStateAt(column)));
            }
            for (int row = 0; row < rows; row++) {
                line.append(String.format(Locale.ROOT, " %s %.4f", node.getStateAt(row),
                        opinions.getValue(column * rows + row)));
            }
            System.out.println(line);
        }
    }

    /** Prints P(node = state) for every node and state, the uncertainty included. */
    private static void printMarginals(ProbabilisticNetwork net) {
        for (Node node : net.getNodes()) {
            for (int s = 0; s < node.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "  %-9s %-12s %6.2f %%", node.getName(),
                        node.getStateAt(s), 100 * ((TreeVariable) node).getMarginalAt(s)));
            }
        }
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão de cada plug-in (os nomes das pastas deles em
`plugins/`). O plug-in SBN também precisa do jar da aprendizagem e dos jars da sua própria pasta `lib/`, então
o class path pega todos os jars de `plugins/`:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
javac -cp "$CP" SubjectiveNetwork.java
java -cp ".:$CP" SubjectiveNetwork plugins/unbbayes.prs.sbn.plugin-<version>/examples/intruder.net
```

No Windows, separe o class path com `;` em vez de `:` e liste os jars você mesmo. O programa mostra antes
linhas de log na saída de erro; elas são inofensivas. Ele leva alguns segundos: roda a rede 10.000 vezes.

```text title="Output"
Opinions of Intruder:
  absent 0.5833 present 0.2500 uncertainty 0.1667
Opinions of Alarm:
  Intruder = absent   off 0.6667 on 0.1111 uncertainty 0.2222
  Intruder = present  off 0.2000 on 0.4000 uncertainty 0.4000
After Compile:
  Intruder  absent        56.01 %
  Intruder  present       25.87 %
  Intruder  uncertainty   18.12 %
  Alarm     off           55.08 %
  Alarm     on            31.19 %
  Alarm     uncertainty   13.73 %
  Dog       quiet         39.01 %
  Dog       barks         45.97 %
  Dog       uncertainty   15.03 %
Given Alarm = on, average of 10000 runs, to the nearest 5 %:
  Intruder  absent        20 %
  Intruder  present       35 %
  Intruder  uncertainty   45 %
  Alarm     off            0 %
  Alarm     on           100 %
  Alarm     uncertainty    0 %
  Dog       quiet         30 %
  Dog       barks         50 %
  Dog       uncertainty   25 %
```

As opiniões do primeiro bloco são as do passo 2 [do tutorial com a interface](sbn.md). Depois de compilar, cada nó
mostra as opiniões que a amostragem dá com a semente 1; a tabela do passo 3 daquele tutorial é a média delas em
muitas execuções. O último bloco é a tabela do passo 4, arredondada para os 5 % mais
próximos: o Monte Carlo dá médias um pouco diferentes a cada execução, e esse arredondamento deixa a saída
igual todas as vezes.

## Como funciona

1. **Abra a rede.** `CountCompatibleNetIO` é o leitor **NET (Dirichlet dist.)**. Ele lê as tabelas como
   contagens e as guarda como propriedades da rede, com o nome `CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX`
   mais o nome do nó; as tabelas de probabilidade dos nós são as contagens divididas pelos seus totais.
2. **Leia as opiniões.** `IOpinionTableBuilder` transforma uma tabela de contagens numa tabela de opiniões,
   como a aba **Opinion Table** faz: uma coluna por estado dos pais, a contagem de cada estado dividida pelo
   total mais o número de estados, e a incerteza por último.
3. **Compile.** `IterativeJunctionTreeSBNAlgorithm` é o **Monte-Carlo SBN**. `run()` compila uma cópia da
   rede, acrescenta um estado `uncertainty` a cada nó seu e propaga uma vez, então os nós já mostram as
   opiniões antes de qualquer evidência.
4. **Insira a evidência e propague.** `addFinding(state)` põe Alarm em on. `propagate()` sorteia 100
   conjuntos de tabelas a partir das contagens (distribuições de Dirichlet), roda a árvore de junção com cada
   um e transforma a dispersão dos resultados numa opinião por nó. O programa faz isso 10.000 vezes, cada vez
   numa cópia nova, e tira a média.

## Resultados repetíveis

Desde o SBN 0.2.0 ([#561](https://github.com/UnBBayes/unbbayes/issues/561)) você pode fixar a semente da
amostragem. Chame `setSeed` antes de `run()`, e a mesma rede com a mesma evidência dá os mesmos números a cada
execução; `setMaxIterations` define quantos conjuntos de tabelas `propagate()` sorteia (100 por padrão):

```java
IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
algorithm.setSeed(42);
algorithm.setMaxIterations(1000);
algorithm.setNet(fresh);
algorithm.run();
```

Com uma semente, uma execução basta onde o programa acima tira a média de 10.000. A interface ainda não tem
opção para isso ([#296](https://github.com/UnBBayes/unbbayes/issues/296)).

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes em Java.
- [Aprender uma rede a partir de dados com a API](aprendizagem-api.md): de onde as contagens podem vir.

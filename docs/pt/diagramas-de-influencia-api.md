# Tomar uma decisão com um diagrama de influência com a API

Esta é a página [Tomar uma decisão com um diagrama de influência](diagramas-de-influencia.md) sem o editor: um
programa Java que abre o diagrama de influência do *oil wildcatter* (o prospector de petróleo), compila o
diagrama, lê a utilidade esperada de cada opção da primeira decisão, entra essa decisão e depois encontra a
melhor segunda decisão para cada resultado do teste sísmico. Use-o para resolver diagramas de influência nos
seus próprios programas, ou para experimentar muitos custos e probabilidades de uma vez.

*In English: [Make a decision with the API](../tutorials/influence-diagrams-api.md).*

<!-- api-tutorial: plugin=core main=MakeADecision args=examples/bn/net/oil-wildcatter.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the UnBBayes download (no
     plug-in), runs it and compares its output with the Output block, on every build (#413, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) descompacta um
    download novo do UnBBayes, compila o programa desta página com ele, executa o programa e confere que ele
    imprime exatamente a saída mostrada aqui. Veja os outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar`, a pasta `lib/` e `examples/bn/net/oil-wildcatter.net`. Os diagramas de influência fazem
  parte do próprio UnBBayes: não há plug-in para instalar.

## O programa

Salve-o como `MakeADecision.java` na sua pasta do UnBBayes.

```java title="MakeADecision.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/** Solves the oil wildcatter influence diagram: test first, then drill only on a good result. */
public class MakeADecision {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "oil-wildcatter.net");

        // 1. Compile: the expected utility of each option of the first decision, Test
        JunctionTreeAlgorithm algorithm = open(file);
        ProbabilisticNetwork net = algorithm.getNet();
        print(net, "Test");

        // 2. Decide to test, then read the expected utility of each option of Drill
        decide(algorithm, "Test", "yes");
        print(net, "Drill");

        // 3. For each result of the test: its probability, and the best option of Drill
        TreeVariable seismic = (TreeVariable) net.getNode("Seismic");
        for (int result = 0; result < seismic.getStatesSize(); result++) {
            String name = seismic.getStateAt(result);
            JunctionTreeAlgorithm afterTest = open(file);
            decide(afterTest, "Test", "yes");
            double probability = ((TreeVariable) afterTest.getNet().getNode("Seismic")).getMarginalAt(result);
            decide(afterTest, "Seismic", name);
            TreeVariable drill = (TreeVariable) afterTest.getNet().getNode("Drill");
            int best = drill.getMarginalAt(0) >= drill.getMarginalAt(1) ? 0 : 1;
            System.out.println(String.format(Locale.ROOT, "Seismic = %-7s (%.2f %%): Drill = %s (%.2f vs %.2f)",
                    name, 100 * probability, drill.getStateAt(best), drill.getMarginalAt(best),
                    drill.getMarginalAt(1 - best)));
        }
    }

    /** Opens the influence diagram and compiles it with the junction tree. */
    private static JunctionTreeAlgorithm open(File file) throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
        JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
        algorithm.run();
        return algorithm;
    }

    /** Enters a state of a decision or chance node as a finding, and propagates. */
    private static void decide(JunctionTreeAlgorithm algorithm, String node, String state) {
        TreeVariable variable = (TreeVariable) algorithm.getNet().getNode(node);
        for (int i = 0; i < variable.getStatesSize(); i++) {
            if (variable.getStateAt(i).equals(state)) {
                variable.addFinding(i);
            }
        }
        algorithm.propagate();
    }

    /** Prints the expected utility of each option of a decision node. */
    private static void print(ProbabilisticNetwork net, String decision) {
        TreeVariable node = (TreeVariable) net.getNode(decision);
        StringBuilder line = new StringBuilder("Expected utility of " + decision + ":");
        for (int i = 0; i < node.getStatesSize(); i++) {
            line.append(String.format(Locale.ROOT, "  %s = %.2f", node.getStateAt(i), node.getMarginalAt(i)));
        }
        System.out.println(line);
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes:

```sh
javac -cp "unbbayes.jar:lib/*" MakeADecision.java
java -cp ".:unbbayes.jar:lib/*" MakeADecision examples/bn/net/oil-wildcatter.net
```

No Windows, separe o class path com `;` em vez de `:`. O programa imprime algumas linhas `log4j:WARN` na saída
de erro; elas são inofensivas.

```text title="Output"
Expected utility of Test:  yes = 22.50  no = 20.00
Expected utility of Drill:  yes = 10.00  no = -10.00
Seismic = closed  (24.00 %): Drill = yes (77.50 vs -10.00)
Seismic = open    (35.00 %): Drill = yes (22.86 vs -10.00)
Seismic = diffuse (41.00 %): Drill = no (-10.00 vs -40.49)
```

São os números dos passos 3 a 5 do [tutorial com o editor](diagramas-de-influencia.md): testar primeiro, depois
perfurar numa estrutura fechada (*closed*) ou aberta (*open*), e não numa difusa (*diffuse*).

## Como funciona

1. **Compilar.** `NetIO` lê o arquivo `.net`, com os nós de decisão e de utilidade, num
   `ProbabilisticNetwork`. `JunctionTreeAlgorithm.run()` o compila; num diagrama de influência, ele também
   resolve as decisões, da última para a primeira. Os nós de decisão são `DecisionNode`s e os nós de chance
   `ProbabilisticNode`s, ambos `TreeVariable`s: `getMarginalAt(i)` é uma probabilidade num nó de chance e a
   utilidade esperada da opção `i` num nó de decisão. Uma opção com a qual as evidências são impossíveis dá 0 ali, o
   que não é uma utilidade esperada: `OptionWeights.impossible(net)` diz quais são, então deixe-as de fora antes de
   procurar a melhor. Enquanto outra decisão está em aberto, um número também pode estar errado se parte das evidências
   depende dela. `MissingUtilities.of(net)` diz quais são as decisões cujos números você não deve usar, cada uma com o
   motivo (`getText`). Se `MissingUtilities.findingsBelow(decisao)` não estiver vazia, os números dessa decisão respondem
   a um "e se", e nenhuma opção é a melhor.
2. **Decidir.** Uma decisão é entrada como uma evidência: `addFinding(i)` no nó de decisão, depois
   `propagate()`. O mesmo vale para uma observação, como o resultado do teste. Desde o UnBBayes 4.53.0,
   `addFinding(i, true)` exclui a opção `i` de uma decisão e deixa as outras em aberto, e
   `OptionWeights.impossible(net)` também diz qual é. Uma verossimilhança em uma decisão é recusada.
   Entre as decisões e observações na ordem em que acontecem, e leia cada decisão depois de entrar as decisões e observações antes dela: antes disso, o número de
   uma opção é a maior utilidade esperada que ainda se pode alcançar ficando com ela desde já, não importa o que se
   descubra antes.
3. **Uma execução por resultado do teste.** O programa abre o diagrama de novo para cada resultado, como
   **Reiniciar as crenças** (*Reset beliefs*) faz no editor, decide testar, lê a probabilidade do resultado,
   entra o resultado e compara as duas opções de `Drill`.

## O melhor plano numa chamada só

O programa acima entra cada resultado por conta própria. `BestPlan.of(net)` faz isso por você, numa cópia: a sua rede
e as evidências dela não mudam, e você não precisa compilá-la antes.

```java title="BestPlanExample.java"
import java.io.File;
import java.util.Arrays;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.BestPlan;

/** Prints what follows from the best choice of the first open decision. */
public class BestPlanExample {

    public static void main(String[] args) throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(args[0]));
        for (BestPlan.Entry entry : BestPlan.of(net).getEntries()) {
            System.out.println(entry.getNode().getName() + ": " + entry.getStatus()
                    + ", assumes " + entry.getAssumedChoices());
            if (entry.getStatus() == BestPlan.Status.BEST_FOR_EACH_RESULT) {
                for (BestPlan.Result result : entry.getResults()) {
                    System.out.println("  " + result.getGiven() + ": best " + result.getBest());
                }
            } else {
                System.out.println("  " + Arrays.toString(rounded(entry.getValues())) + " " + entry.getBest());
            }
        }
    }

    private static double[] rounded(double[] values) {
        for (int i = 0; i < values.length; i++) {
            values[i] = Math.round(values[i] * 100) / 100.0;
        }
        return values;
    }
}
```

Execute do mesmo jeito, com `examples/bn/net/oil-wildcatter.net`:

```text title="Output"
Test: EXPECTED_UTILITIES, assumes {}
  [22.5, 20.0] [yes]
Seismic: PROBABILITIES, assumes {Test=yes}
  [0.24, 0.35, 0.41] []
Drill: BEST_FOR_EACH_RESULT, assumes {Test=yes}
  {Seismic=closed}: best [yes]
  {Seismic=open}: best [yes]
  {Seismic=diffuse}: best [no]
```

- `Seismic` tem as probabilidades *se ela testar*, e `getAssumedChoices()` diz isso.
- `Drill` tem a melhor escolha para cada resultado de `Seismic`. Um resultado com probabilidade 0 fica de fora.
- Só a próxima decisão é preenchida. As decisões depois dela ficam como `DECIDE_FIRST`, e `getDecision()` diz qual
  decisão tomar primeiro. Num diagrama muito grande, todos os nós podem ficar como `TOO_LARGE`: nesse caso,
  `BestPlan` não dá números, e `getDecision()` devolve null. Pode ajudar informar o que já se sabe, porque assim
  há menos resultados.
- A partir do UnBBayes 4.54.0, decisões sem uma ordem entre elas também entram no plano, quando os arcos mostram que a ordem não faz diferença.
  `DecisionOrder.of(net.getNodes())` traz a ordem que o UnBBayes escolheu, e `getChosenText()` diz (em inglês) com que decisão o
  plano começa. Quando a ordem pode importar, `BestPlan.of` e `JunctionTreeAlgorithm.run()` recusam, com uma mensagem que cita as
  duas decisões.
- Se duas escolhas são igualmente boas, `getBest()` traz as duas, e o que vem depois é um `TIE`, sem números.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java.
- Mude o custo do teste com `((UtilityNode) net.getNode("Cost")).getProbabilityFunction().setValue(0, -30)`
  antes de compilar, e veja quando testar deixa de valer a pena.

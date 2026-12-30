# Perguntar sobre um número com a API

Um programa Java que constrói uma pequena rede com um **nó numérico**, a temperatura de um forno, e pergunta se o forno está com
defeito: primeiro depois de uma medição, depois de um alarme e, por fim, depois de fumaça. Ele mostra quando uma resposta é exata e
quando é aproximada.

*In English: [Ask about a number with the API](../tutorials/numeric-nodes-api.md).*

<!-- api-tutorial: plugin=core main=OvenTemperature -->
<!-- tutorial-test: unbbayes.docs.NumericNodesPageTest -->

!!! success "Conferido por um teste"
    Em cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) compila o programa desta página com um
    download novo do UnBBayes, executa o programa e confere se ele imprime exatamente a saída mostrada aqui. O
    `NumericNodesPageTest` calcula o valor exato sem a rede.

## Do que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes, versão 4.53.0 ou mais nova, da [versão no GitHub](https://github.com/UnBBayes/unbbayes/releases),
  descompactado. Os nós numéricos fazem parte do próprio UnBBayes: nenhum plug-in é necessário.

[Nós numéricos](nos-numericos.md) diz o que eles são e o que não podem fazer.

## O modelo

| Nó | O que diz |
|---|---|
| Faulty (com defeito) | 5 % dos fornos têm defeito |
| Temperature (temperatura) | Em torno de 60 °C, desvio padrão 5. Num forno com defeito, em torno de 85, desvio padrão 10 |
| Alarm (alarme) | Começa em 80 °C |
| Smoke (fumaça) | Mais provável quanto mais quente: 50 % a 90 °C |

## O programa

Salve-o como `OvenTemperature.java` na sua pasta do UnBBayes.

```java title="OvenTemperature.java"
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** An oven that may be faulty, its temperature, which is a number, an alarm and a smoke detector. */
public class OvenTemperature {

    static final List<String> YES_NO = List.of("true", "false");
    static final Map<ProbabilisticNode, NumericFinding> NOTHING = Map.of();

    final ProbabilisticNetwork network = new ProbabilisticNetwork("oven");
    final ProbabilisticNode faulty;
    final ProbabilisticNode temperature;
    final ProbabilisticNode alarm;
    final ProbabilisticNode smoke;

    /** Builds the model. The number of steps changes how it is calculated, not what it says. */
    OvenTemperature(int steps) throws Exception {
        // 1. An ordinary node: 5 % of the ovens are faulty
        faulty = add("Faulty", YES_NO);
        faulty.getProbabilityFunction().setValue(0, 0.05f);
        faulty.getProbabilityFunction().setValue(1, 0.95f);

        // 2. A numeric node: its distribution depends on Faulty
        NumericType celsius = NumericType.parse("Real").withUnit("°C");
        temperature = add("Temperature", List.of("not calculated yet"), faulty);
        temperature.setNumericPart(NumericPart.numeric(celsius,
                NumericParser.numeric("case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }", celsius,
                        ParentTypes.of(Map.of(), Map.of("Faulty", YES_NO))),
                Collections.emptyList(), steps));

        // 3. Two nodes with states below it: one compares the temperature with a limit, one uses its value
        ParentTypes parents = ParentTypes.of(Map.of("Temperature", celsius), Map.of());
        alarm = add("Alarm", YES_NO, temperature);
        alarm.setNumericPart(NumericPart.discrete(
                NumericParser.discrete("case { Temperature >= 80 -> true; else -> false }", YES_NO, parents)));
        smoke = add("Smoke", YES_NO, temperature);
        smoke.setNumericPart(NumericPart.discrete(
                NumericParser.discrete("bernoulli(logistic(0.2 * Temperature - 18))", YES_NO, parents)));

        // 4. Choose the steps and calculate the tables
        NumericTables.compute(network);
    }

    private ProbabilisticNode add(String name, List<String> states, ProbabilisticNode... parents) throws Exception {
        ProbabilisticNode node = new ProbabilisticNode();
        node.setName(name);
        states.forEach(node::appendState);
        node.getProbabilityFunction().addVariable(node);
        network.addNode(node);
        for (ProbabilisticNode parent : parents) {
            network.addEdge(new Edge(parent, node));
        }
        return node;
    }

    /** Asks with what is known of the numbers and, unless it is null, a node that was seen to be true. */
    NumericEvidence ask(Map<ProbabilisticNode, NumericFinding> numbers, ProbabilisticNode seen) throws Exception {
        NumericEvidence question = NumericEvidence.of(network, numbers); // works on a copy of the network
        JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(question.getNetwork());
        algorithm.run();
        question.enter();
        if (seen != null) {
            ((ProbabilisticNode) question.copyOf(seen)).addFinding(0);
        }
        algorithm.propagate();
        question.check(algorithm); // throws an exception if the findings can't all be true
        return question;
    }

    static void print(String text, NumericEvidence question, ProbabilisticNode node) {
        System.out.printf(Locale.ROOT, "%-44s %6.2f %%  %s%n", text, 100 * question.beliefs(node)[0],
                question.precision(node));
    }

    public static void main(String[] args) throws Exception {
        OvenTemperature oven = new OvenTemperature(32);

        NumericEvidence before = oven.ask(NOTHING, null);
        NumericSummary summary = before.summary(oven.temperature);
        NumericSummary.End[] ends = summary.between(0.9);
        System.out.printf(Locale.ROOT, "Temperature: %.2f on average, 9 of 10 between %.1f and %.1f%n",
                summary.average(), ends[0].getValue(), ends[1].getValue());
        print("Alarm", before, oven.alarm);

        NumericEvidence at75 = oven.ask(Map.of(oven.temperature, NumericFinding.value(75)), null);
        print("Faulty, if Temperature is 75", at75, oven.faulty);
        NumericEvidence range = oven.ask(Map.of(oven.temperature, NumericFinding.range(70, 80)), null);
        print("Faulty, if Temperature is from 70 to 80", range, oven.faulty);
        print("Faulty, if there is an alarm", oven.ask(NOTHING, oven.alarm), oven.faulty);

        for (int steps : new int[] { 4, 32, 128 }) {
            OvenTemperature again = new OvenTemperature(steps);
            print("Faulty, if there is smoke, " + steps + " steps", again.ask(NOTHING, again.smoke), again.faulty);
        }

        // 5. A .net file keeps the numbers
        File file = new File("oven.net");
        new NetIO().save(file, oven.network);
        ProbabilisticNetwork opened = (ProbabilisticNetwork) new NetIO().load(file);
        NumericPart part = ((ProbabilisticNode) opened.getNode("Temperature")).getNumericPart();
        System.out.println("From oven.net: " + part.getType() + ", " + part.getDistribution());
    }
}
```

Compile e execute ali:

```bash
javac -cp "unbbayes.jar:lib/*" OvenTemperature.java
java -cp "unbbayes.jar:lib/*:." OvenTemperature
```

No Windows, separe o class path com `;` em vez de `:`.

```text title="Output"
Temperature: 61.25 on average, 9 of 10 between 51.9 and 72.6
Alarm                                          3.46 %  exact
Faulty, if Temperature is 75                  58.96 %  exact
Faulty, if Temperature is from 70 to 80       35.90 %  exact
Faulty, if there is an alarm                  99.91 %  exact
Faulty, if there is smoke, 4 steps            83.07 %  approximate: Smoke uses the value of Temperature
Faulty, if there is smoke, 32 steps           81.77 %  approximate: Smoke uses the value of Temperature
Faulty, if there is smoke, 128 steps          82.13 %  approximate: Smoke uses the value of Temperature
From oven.net: Real, case { Faulty = true -> normal(mean: 85, sd: 10); else -> normal(mean: 60, sd: 5) }
```

## Confira uma resposta à mão

A temperatura é 75. Quão provável é um forno com defeito?

1. **Quanto 75 combina com um forno com defeito:** está 1 desvio padrão abaixo de 85, então a densidade é
   0,3989 × e^(−1/2) / 10 = 0,024197.
2. **Quanto combina com um forno bom:** está 3 acima de 60, então a densidade é 0,3989 × e^(−9/2) / 5 = 0,000886.
3. **Pese cada uma pela frequência desses fornos:** 0,05 × 0,024197 = 0,001210, e 0,95 × 0,000886 = 0,000842.
4. **A parte da primeira:** 0,001210 / (0,001210 + 0,000842) = **58,96 %**, como diz o programa.

## Como funciona

1. **O nó numérico.** `NumericType` é o tipo, e `NumericParser.numeric` lê o texto da distribuição. `ParentTypes` diz ao leitor o que
   são os pais. `NumericPart` junta tudo com o número de passos.
2. **Os filhos.** `NumericParser.discrete` lê o texto de um nó com estados.
3. **As tabelas.** `NumericTables.compute` escolhe os passos e calcula todas as tabelas. Se você mudar a rede depois, use
   `NumericEdit`, que atualiza as tabelas.
4. **Uma pergunta.** `NumericEvidence.of` faz uma cópia da rede para o que você sabe sobre os números. Compile a cópia, chame
   `enter()`, acrescente o que mais foi visto em `copyOf(node)`, propague e chame `check`. Depois leia `beliefs`, `precision` e
   `summary`. A sua própria rede não muda.
5. **O arquivo.** `NetIO` salva a rede com as distribuições e a abre de novo; `XMLBIFIO` faz o mesmo com `.xml`.
   [Uma versão mais antiga](nos-numericos.md#arquivos) abre o arquivo só com estados.

## Exata ou aproximada

- **Alarm** só compara a temperatura com 80, e 80 é o fim de um passo. Essas respostas são **exatas** (*exact*), com qualquer número
  de passos.
- **Smoke** usa o próprio valor. Depois que se vê fumaça, a resposta é **aproximada** (*approximate*), e o rótulo diz qual nó e qual
  número a deixam assim. O valor exato é 82,10 %, calculado por integração numérica. Com 32 passos, o programa diz 81,77 %.

Se o seu programa calcula ele mesmo uma tabela a partir do valor de um número, sem pôr fórmula no nó, diga ao Core quais
pais ele usou: `node.setValuesUsed("Temperature")` (Core 5.0). As respostas que dependem dessa tabela passam a contar
como aproximadas, como acima. Isso não muda nenhuma probabilidade e não é salvo com a rede.

Para mostrar a resposta de um número na sua própria janela, use `unbbayes.gui.NumberAnswerPanel` (Core 5.0). Ele tem a
curva, a média, os *9 de cada 10 casos*, a chance de um valor ou mais e, quando a resposta não é exata, o motivo. Nada
pode ser observado nele. Chame `showNumber(node)` depois de compilar a rede e `refresh()` depois de cada cálculo.

## Próximos passos

- [Nós numéricos](nos-numericos.md): como os passos são escolhidos e o que não é possível.
- [Tomar uma decisão com um diagrama de influência com a API](diagramas-de-influencia-api.md): decisões e utilidades.

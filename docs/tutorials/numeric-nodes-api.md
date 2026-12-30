# Ask about a number with the API

A Java program that builds a small network with a **numeric node**, the temperature of an oven, and asks whether the oven is faulty:
first after a measurement, then after an alarm, then after smoke. It shows when an answer is exact and when it is approximate.

*Em português: [Perguntar sobre um número com a API](../pt/nos-numericos-api.md).*

<!-- api-tutorial: plugin=core main=OvenTemperature -->
<!-- tutorial-test: unbbayes.docs.NumericNodesPageTest -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) compiles the program on this page against a
    fresh UnBBayes download, runs it and checks that it prints exactly the output shown here. `NumericNodesPageTest` calculates the
    exact value without the network.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download, version 4.53.0 or later, from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped.
  Numeric nodes are part of UnBBayes itself: no plug-in is needed.

[Numeric nodes](../user-guide/numeric-nodes.md) says what they are and what they can't do.

## The model

| Node | What it says |
|---|---|
| Faulty | 5 % of the ovens are faulty |
| Temperature | Around 60 °C, standard deviation 5. In a faulty oven around 85, standard deviation 10 |
| Alarm | Starts at 80 °C |
| Smoke | More probable the hotter it is: 50 % at 90 °C |

## The program

Save it as `OvenTemperature.java` in your UnBBayes folder.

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

Compile and run it there:

```bash
javac -cp "unbbayes.jar:lib/*" OvenTemperature.java
java -cp "unbbayes.jar:lib/*:." OvenTemperature
```

On Windows, separate the class path with `;` instead of `:`.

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

## Check one answer by hand

The temperature is 75. How probable is a faulty oven?

1. **How well 75 fits a faulty oven:** it is 1 standard deviation below 85, so the density is 0.3989 × e^(−1/2) / 10 = 0.024197.
2. **How well it fits a good one:** it is 3 above 60, so the density is 0.3989 × e^(−9/2) / 5 = 0.000886.
3. **Weigh each with how common such ovens are:** 0.05 × 0.024197 = 0.001210, and 0.95 × 0.000886 = 0.000842.
4. **The share of the first:** 0.001210 / (0.001210 + 0.000842) = **58.96 %**, as the program says.

## How it works

1. **The numeric node.** `NumericType` is its type, and `NumericParser.numeric` reads the text of its distribution. `ParentTypes`
   tells the parser what the parents are. `NumericPart` puts them together with the number of steps.
2. **Its children.** `NumericParser.discrete` reads the text for a node with states.
3. **The tables.** `NumericTables.compute` chooses the steps and calculates every table. If you change the network later, use
   `NumericEdit`, which brings the tables up to date.
4. **A question.** `NumericEvidence.of` makes a copy of the network for what you know about the numbers. Compile the copy, call
   `enter()`, add what else was seen on `copyOf(node)`, propagate, and call `check`. Then read `beliefs`, `precision` and `summary`.
   Your own network doesn't change.
5. **The file.** `NetIO` saves the network with its distributions and opens it again; `XMLBIFIO` does the same for `.xml`.
   [An older version](../user-guide/numeric-nodes.md#files) opens the file with states only.

## Exact or approximate

- **Alarm** only compares the temperature with 80, and 80 is the end of a step. These answers are **exact**, with any number of steps.
- **Smoke** uses the value itself. Once smoke is seen, the answer is **approximate**, and the label names the node and the number that
  make it so. The exact value is 82.10 %, calculated by numerical integration. With 32 steps the program says 81.77 %.

If your program computes a table itself from the value of a number, and puts no formula in the node, tell Core which
parents it used: `node.setValuesUsed("Temperature")` (Core 5.0). Answers that depend on that table then count as
approximate, as above. It changes no probability and isn't saved with the network.

To show one number's answer in your own window, use `unbbayes.gui.NumberAnswerPanel` (Core 5.0). It has the curve, the
average, *9 of 10 cases*, the chance of a value or more and, for an answer that isn't exact, the reason. Nothing can be
observed in it. Call `showNumber(node)` after the network is compiled, and `refresh()` after each calculation.

## Next steps

- [Numeric nodes](../user-guide/numeric-nodes.md): how the steps are chosen, and what isn't possible.
- [Make a decision with the API](influence-diagrams-api.md): decisions and utilities.

# Numbers in a MEBN model

From MEBN 1.26.0 a resident node can stand for a **number**, such as a temperature, an age or an amount. You write how the number is
distributed, enter what was measured, and get an average back. MEBN needs Core 4.53.0 or later for it.

*Em português: [Números em um modelo MEBN](../pt/mebn-numeros.md).*

<!-- tutorial-test: unbbayes.docs.MebnNumbersPageTest -->

!!! success "Checked by a test"
    Every script and every answer on this page is computed again on each build, by
    [`MebnNumbersPageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/MebnNumbersPageTest.java).

To try it, follow [step 10 of the MEBN tutorial](../tutorials/mebn.md#10-ask-about-a-number). This page uses the same example: a server
room has a cooling system that may be broken, and sensors that measure the temperature with a small error.

| Node | What it is | Depends on |
|---|---|---|
| `Cooling(r)` | `works` or `broken` | |
| `Temperature(r)` | a number: the temperature of room *r*, in °C | `Cooling(r)` |
| `Reading(s)` | a number: what sensor *s* shows, in °C | `Temperature` of the room where *s* is |
| `Alarm(r)` | true or false | `Reading` of every sensor in room *r* |

You find it in the folder of the MEBN plug-in, in `examples/mebn/ServerRoom/`.

**You don't make groups of values yourself.** UnBBayes splits a number into calculation steps when it builds the network of a question.
[Numeric nodes](numeric-nodes.md) explains the steps, the shapes and the answers; they are the same in an ordinary network.

## The type of a number

| Part | Example | Needed? |
|---|---|---|
| Type | `Real` for any number, `Int` for whole numbers | yes |
| Lowest and highest value | `Real[-50..150]`, `Int[0..inf]` | no |
| Unit | °C | no |
| Number of steps | 64 | no: 32 |
| Ends of steps that you want | 25, 30 | no |

A number has no states in the model.

**To make a node a number,** click it in the editor. In the page of its states, click the button with the small curve, **A number**. Fill in
what you know, and click **Make it a number**. If the node has states or findings that would go away, a question names them first. The table
stays as it is, so write it again for a number. The same page changes a number later, with **Change**. The ends of steps have no field there:
they are kept as the file or [a program](#from-a-program) gives them.

## The table of a number

It is a script in [LPD 2](lpd2.md). Its first word is `lpd2`.

**One shape for each case.** A room with broken cooling is warmer:

```lpd
lpd2                      // Temperature(r)
case {
  Cooling(r) = works -> normal(mean: 22, sd: 2);
  else -> normal(mean: 30, sd: 3)
}
```

**A shape that follows another number.** A sensor shows the temperature of its room, give or take 2 °C:

```lpd
lpd2                      // Reading(s)
truncate(normal(mean: mean { r : Temperature(r) }, sd: 2), -50, 150)
```

- **`truncate`** cuts a shape off at two limits. `Reading` has the type `Real[-50..150]`, and a normal distribution has no ends. Without
  `truncate`, a message tells you to write it.
- **`mean { r : … }` is needed although a sensor is in only one room.** The script doesn't know that: *r* isn't an argument of
  `Reading(s)`, so it could stand for several rooms. The average over one room is its temperature.

**A probability for each interval,** when you have no shape:

```lpd
lpd2                      // Age(p)
bins { 0..18: 0.2, 18..65: 0.6, 65..inf: 0.2 }
```

Nothing is known inside such an interval. So other tables can compare `Age` with 18 or 65, but not with 40, and can't use its value in a
formula.

| You write | What it is |
|---|---|
| `normal(mean: 22, sd: 2)` | the bell curve: average 22, standard deviation 2 |
| `uniform(low: 10, high: 20)` | all values from 10 to 20 are equally probable |
| `truncate(…, -50, 150)` | another shape, cut off at two limits |
| `bins { 0..18: 0.2, … }` | a probability for each interval |

For a type with whole numbers, take `uniform` or `bins`: `normal` gives numbers with decimals.

## A table that reads a number

**It compares the number with a limit.** The alarm goes off if a sensor shows more than 30 °C:

```lpd
lpd2                      // Alarm(r)
case {
  any { s : Reading(s) > 30 } -> true;
  else -> false
}
```

**It uses the value in a formula.** The warmer the room, the more probable is smoke:

```lpd
lpd2                      // Smoke(r)
bernoulli(logistic(0.5 * Temperature(r) - 18))
```

**It uses a set of numbers.** This sign is on if the average of the readings is above 25 °C:

```lpd
lpd2                      // Warm(r)
case {
  mean { s : Reading(s) } > 25 -> true;
  else -> false
}
```

`sum`, `min` and `max` work in the same way. The number can be in the same MFrag or, as an input node, in another one.

**`Reading(s) = 30` is refused for a `Real`,** because a number with decimals is never exactly 30. Write `Reading(s) > 30`, or give two limits.

## Findings

A finding is **one number**, in the node's unit: `28.4`. MEBN calculates with that value itself, not with the step around it.
So many readings cost nothing.

In a knowledge base file (`.plm`), it is a plain number:

```text
(ASSERT (= (READING S1) 28.4))
```

| You enter | What happens |
|---|---|
| A number outside the type, such as 200 for `Reading` | It is refused. In a file, the line is left out and listed with its reason |
| **A range**, such as *from 28 to 30* | **It isn't possible yet** ([#4150](https://github.com/UnBBayes/unbbayes/issues/4150)). Add a node that compares the number with the limits, and enter a finding for that node |
| Probabilities instead of a value | It is refused for a number. Use a node for the measurement, as `Reading` is here |
| Findings that can't be true together | The question stops with a message, whatever it asks (see below) |

**All your findings are checked together.** If they can't all be true, every question stops with a message, also one that
doesn't depend on them. For example, S3 shows 31 °C, and you also enter that `Alarm(R1)` is false. The alarm depends only on the readings,
so these two can't both be true, and a question about `Cooling(R1)` stops with the message too. If checking all the findings is too large to
compute, the question is answered and a warning says that they weren't checked together. Only the Default Algorithm checks them; with
another one, the question is answered with that warning.

Only the PowerLoom knowledge base, the usual one, stores numbers. Those of the PR-OWL 2 plug-ins and the triplestore can't yet.

## The answer

Room R1 has three sensors. S1 shows 28.4 °C and S2 shows 27.1 °C. Then S3 shows 29.3 °C:

| Question | Without S3 | With S3 | Label |
|---|---|---|---|
| Is the cooling broken? | 50.4 % | 72.7 % | approximate |
| `Temperature(R1)`, average | 27.0 °C | 28.0 °C | approximate |
| `Temperature(R1)`, 9 of 10 cases | 24.4 to 29.9 °C | 25.7 to 30.1 °C | approximate |

Without any reading, the cooling is broken with 10 %, and the average is 22.8 °C.

**Each answer in a model with numbers is *exact* or *approximate*,** and says why. It is approximate here because `Reading` uses the
value of `Temperature`, and nobody observed that. [Exact and approximate answers](numeric-nodes.md#exact-and-approximate-answers) says more.
The right values here are 50.6 % and 73.3 %, calculated without UnBBayes.

### When an answer needs more steps

**Precise measurements far from what was expected need more steps.** Take a model where broken cooling is rarer (5 %) and hotter
(32 °C, standard deviation 4), and the sensors are good to 1 °C. Two of them show 29.5 °C and 30.2 °C:

| Steps of `Temperature` | The cooling is broken | Average |
|---|---|---|
| 32 | 48.1 % | 27.9 °C |
| 64 | 79.7 % | 29.0 °C |
| 128 | 95.6 % | 29.9 °C |
| **The right answer** | **95.7 %** | **29.9 °C** |

The first two are far off. With few steps near 30 °C, one of them holds nearly all of the probability. The answer about
`Temperature` then has a warning about a **wide step**; the answer about `Cooling` has only its label. The warning can stay when the answer
is good: here it is still there with 128 steps.

**So ask again with twice as many steps.** If the answer changes, take more. The example has 64 for that reason.

The most is 1000 steps. Type `1000` in the editor: `1,000` is refused, and `1.000` is read as 1.

## When a question stops

A table can get too large. MEBN then stops before it calculates, and the message says how large the table is and what helps. It never
takes fewer steps without saying so. It names a number of steps only if it expects that number to fit in memory too, so it sometimes
names none: observing some of the numbers still helps. Only numbers that **nobody observed** count
([#4158](https://github.com/UnBBayes/unbbayes/issues/4158) is about the last row):

| What | What fits | What helps |
|---|---|---|
| A formula with the values of several numbers, such as a `mean` over sensors | three with 32 steps each | observe one, or take fewer steps |
| A number behind [a link that nobody knows](mebn-unknown-links.md), used in a formula | three candidates with 32 steps each | a finding for the link |
| Comparisons with several numbers, as in `Alarm` | about 20 | observe some |

## Files and versions

- **`.ubf` keeps everything.** MEBN 1.25.0 and older refuse the file of a model with a number, and never read it wrongly. A model without
  a number is saved as before.
- **Open the `.ubf` file, not the `.owl` file beside it.** The `.owl` file alone doesn't have the type; a message names the nodes.
- **A saved answer takes its observed numbers again.** *Save generated SSBN* saves the network of an answer as an ordinary network, which has no
  findings. Each observed number has its own table there, so the file answers right with any of them entered
  ([#4212](https://github.com/UnBBayes/unbbayes/issues/4212)). The exception: if nodes below a number were calculated at its value, or if numbers
  disagree too much for two tables to hold, the file is right only with them entered. Then a message says so and names them.
- **PR-OWL 2 can't hold a number yet.** Saving stops before anything is written.
- **Only the *Default Algorithm* answers questions about such a model.** Noisy-MAX, Gibbs sampling and the others refuse them and name the node.

## From a program

`HeadlessMebn` takes the number as text and gives the average, the range and the label. The rest of the program is in
[Headless queries in a few lines](../tutorials/mebn-api.md#headless-queries-in-a-few-lines).

```java
HeadlessMebn.Finding reading = new HeadlessMebn.Finding("Reading", new String[] {"S3"}, "29.3");
HeadlessMebn.Question question = new HeadlessMebn.Question("Temperature", "R1");
HeadlessMebn.Answer answer = HeadlessMebn.query(model, Arrays.asList(reading), Arrays.asList(question))
        .getAnswers().get(0);
System.out.println(answer.getAverage());                    // 28.0095…
System.out.println(Arrays.toString(answer.getNineOfTen())); // the two ends of 9 of 10 cases
System.out.println(answer.getLabel() + ": " + answer.getLabelReason());
```

`getWideStep()` gives the wide step, or null if there is none.

## What isn't possible yet

- A finding that is a range ([#4150](https://github.com/UnBBayes/unbbayes/issues/4150)).
- A number in a context node, such as *only sensors above 30 °C*.
- A number that its parents fix, such as `2 * Load(r)`. Write the formula in the table that uses it.
- A decision or a utility node that depends on a number.
- Changing a number in the MEBN 2.0 editor, which is a preview. It shows and keeps the type
  ([#4151](https://github.com/UnBBayes/unbbayes/issues/4151)).

## Next steps

- [Ask about a number](../tutorials/mebn.md#10-ask-about-a-number): the example in the window.
- [MEBN tables in LPD 2](lpd2.md): the language of the scripts.
- [The design note](../research/design/mebn-numeric-nodes.md): the rules and the measurements behind them.

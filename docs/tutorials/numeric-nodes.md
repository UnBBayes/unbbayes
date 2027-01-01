# A network with a number, classic window

*Using the new window of UnBBayes 5? Follow [the steps for the new window](numeric-nodes-5.md). This page is
for UnBBayes 4 and for the classic window of 5.*

You build a small network about a machine: its load and its temperature are numbers, not states. You say how the temperature depends
on the load and on a fault, set an alarm at 90 °C, and ask what a reading of 88 °C means. It takes about fifteen minutes.

*Em português: [Montar uma rede com um número](../pt/nos-numericos-na-janela.md).
From Java code: [Ask about a number with the API](numeric-nodes-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md), version 4.53.0 or later, and read
[Your first Bayesian network](../get-started/first-network.md): this page uses the same buttons. There is no plug-in to install.
[Numeric nodes](../user-guide/numeric-nodes.md) is the guide to everything they can do.

<!-- tutorial-test: unbbayes.docs.NumericTutorialPageTest -->
!!! success "Checked by a test"
    [`NumericTutorialPageTest`](../../src/test/java/unbbayes/docs/NumericTutorialPageTest.java) builds this network on each build and
    calculates the numbers of section 8 again. It also calculates the exact values there without UnBBayes.

## The story

A machine runs under a **load**, usually around 60 kW. The more load, the hotter it gets. One machine in ten has a **fault**, and then
it is hot whatever the load is. An **alarm** starts at 90 °C.

| Node | Values | What you know |
|---|---|---|
| Load | a number, 0 to 100 kW | around 60, standard deviation 15 |
| Faulty | yes, no | 10 % of the machines |
| Temperature | a number, 0 to 200 °C | faulty: around 95, standard deviation 10. Otherwise 40 plus half of the load, standard deviation 5 |
| Alarm | on, off | on from 90 °C up |

**The finished network comes with UnBBayes,** if you want to see it first or skip the building: choose **File > Open Example...**, pick
*Machine temperature* and press **Open**. [Section 8](#8-ask) asks it questions.

## 1. Make Load a number

1. Choose **File > New... > BN**. An empty network opens in edit mode.
2. Click **Insert probabilistic variable** in the toolbar, then click the drawing area.
3. Type `Load` in **Name** and press **Enter**.
4. Beside the name, under **Values**, choose **A number**. The tab **Distribution** now stands where **Table** was, and the node already
   works: it goes from 0 to 100, with a normal distribution of average 50 and standard deviation 20. A sentence says that these are
   starting numbers.
5. Type `kW` in **Unit**, `60` in **Average** and `15` in **Std. dev.**

Each field counts when you leave it or press **Enter**. There is nothing to confirm, and **Undo** takes a change back. Above the fields
you read two things: that no value falls outside the lowest and the highest, and what the standard deviation means here.

> ✓ Kept between 0 and 100 kW<br>
> Std. dev. 15: about 2 in 3 values fall between 45 and 75.

![Load is a number from 0 to 100 kW with average 60 and standard deviation 15, and its curve stands beside the fields](../assets/tutorials/numeric-nodes/light/01-load.png#only-light)
![Load is a number from 0 to 100 kW with average 60 and standard deviation 15, and its curve stands beside the fields](../assets/tutorials/numeric-nodes/dark/01-load.png#only-dark)

The picture marks the average at 59.8, not at 60. The scale cuts off a little more above 100 than below 0, so the average moves down a
little.

## 2. Add Faulty

Faulty is an ordinary node with states.

1. Insert another node and name it `Faulty`.
2. In the first column of its table, double-click `false`, type `yes` and press **Enter**. Change `true` to `no` in the same way.
3. Type `0.1` for **yes** and `0.9` for **no**.

## 3. Make Temperature a number that depends on both

1. Insert a third node, name it `Temperature` and choose **A number**.
2. Type `200` in **Highest** and `°C` in **Unit**. The average moves to 100 and the standard deviation to 40, because they are still
   the starting numbers.
3. Click **Insert edge** and drag from `Faulty` to `Temperature`, then from `Load` to `Temperature`.
4. Select `Temperature`. Below its distribution it says *Not used yet: Faulty, Load.* The arcs are there, but the distribution doesn't
   mention these nodes yet.

## 4. Give the faulty machine a line of its own

1. Click **Add a case**. A line appears above the first one, which is now called **Otherwise**. Under **When**, the new line says
   **Faulty = yes**.
2. In this new line, type `95` in **Average** and `10` in **Std. dev.**

**The first line that matches is used,** and **Otherwise** is for all the rest. **Used for** says how often that is: there are two cases,
faulty or not, and each line is used for *1 case*.

To change the condition of a line, click it under **When**. A small list opens with the node, *is* or *is not*, and the state. For a
number such as Load it offers *below*, *from … up* and *between*. **Done** closes it.

## 5. Use the load in a formula

1. In the line **Otherwise**, type `40 + 0.5 * Load` in **Average**. When you type the `L`, a list offers `Load`: press **Enter** to
   take it, or go on typing.
2. Type `5` in **Std. dev.**

The sentence *Not used yet* is gone. The picture beside the lines has a curve for each of them: **Otherwise** at 70 and **Faulty = yes**
at 95. A formula has no single curve, so the picture takes the average load and says so: *when Load is 60 kW*.

![Temperature has a line for Faulty = yes and the line Otherwise with the formula 40 + 0.5 * Load, and a curve for each line](../assets/tutorials/numeric-nodes/light/02-temperature.png#only-light)
![Temperature has a line for Faulty = yes and the line Otherwise with the formula 40 + 0.5 * Load, and a curve for each line](../assets/tutorials/numeric-nodes/dark/02-temperature.png#only-dark)

**Try a mistake.** Change `Load` to `Laod` and leave the field. Your text stays, with an outline around it, and the line at the top says
*A name in the formula isn't known.* The network goes on with the last formula that was right. Press **Use Load**, and all is well again.

![The formula 40 + 0.5 * Laod has an outline, and the line at the top offers the button Use Load](../assets/tutorials/numeric-nodes/light/03-mistake.png#only-light)
![The formula 40 + 0.5 * Laod has an outline, and the line at the top offers the button Use Load](../assets/tutorials/numeric-nodes/dark/03-mistake.png#only-dark)

## 6. See it as text

Click **As text**. The same distribution is now written in the language that the files use:

```text
case {
  Faulty = yes ->
    truncate(normal(mean: 95, sd: 10), 0, 200);
  else ->
    truncate(normal(mean: 40 + 0.5 * Load, sd: 5), 0, 200)
}
```

`truncate(…, 0, 200)` is the scale: nothing below 0 or above 200. You can change the text here too. **As lines** goes back.

## 7. Add the alarm

Alarm has states, and its chances change at 90 °C.

1. Insert another node to the right of `Temperature` and name it `Alarm`.
2. Click **Insert edge** and drag from `Temperature` to `Alarm`. Then select `Alarm`. Instead of a table with a column for each
   calculation step, you see **By limits**: the chances of each state, below and above a value of Temperature.
3. The names of the states stand above the chances. Click `false`, type `on` and press **Enter**. Change `true` to `off` in the same way.
4. Click **Add a limit**. The line becomes two lines with the same chances, *below 100 °C* and *from 100 °C up*. Type `90` in place of
   `100`.
5. In the line *below 90 °C*, type `0` under **on**. The other state gets the rest: **off** is 100 %. In the line *from 90 °C up*, **on**
   is already 100 %.

![Alarm by limits: below 90 °C it is off, from 90 °C up it is on, and the picture shows the limit on the curves of Temperature](../assets/tutorials/numeric-nodes/light/04-alarm.png#only-light)
![Alarm by limits: below 90 °C it is off, from 90 °C up it is on, and the picture shows the limit on the curves of Temperature](../assets/tutorials/numeric-nodes/dark/04-alarm.png#only-dark)

The picture shows the temperature before anything is observed, with a line at the limit and the most likely state on each side.

## 8. Ask

Click **Compile Bayesian Network** in the toolbar. The card of a number shows its curve, with a mark at the average. The list on the left
has the average and **9 of 10 cases**: the range that holds the value in nine of ten cases.

![The compiled network: Load and Temperature have curves with an average, and the alarm is on with 7.84 %](../assets/tutorials/numeric-nodes/light/06-compiled.png#only-light)
![The compiled network: Load and Temperature have curves with an average, and the alarm is on with 7.84 %](../assets/tutorials/numeric-nodes/dark/06-compiled.png#only-dark)

**What does an alarm mean?** In the list, double-click **on** under `Alarm`, then click **Propagate evidence**.

| | Nothing observed | The alarm is on |
|---|---|---|
| Faulty is yes | 10 % | ≈ 88.18 % |
| Load, average | 59.8 kW | ≈ 63.1 kW |
| Temperature, average | ≈ 72.4 °C | ≈ 99.2 °C |
| Temperature, 9 of 10 cases | ≈ 56 to 95 °C | ≈ 91 to 113 °C |
| Alarm is on | ≈ 7.84 % | 100 % |

![With the alarm on, Faulty is yes with 88.18 %, and the curve of Temperature starts at 90 °C](../assets/tutorials/numeric-nodes/light/07-alarm-on.png#only-light)
![With the alarm on, Faulty is yes with 88.18 %, and the curve of Temperature starts at 90 °C](../assets/tutorials/numeric-nodes/dark/07-alarm-on.png#only-dark)

The fault explains most alarms, and the load only a few: its average hardly moves. The curve of Temperature now starts at 90 °C.

**≈ means close, not exact.** UnBBayes calculates a number in steps, 32 of them here. The formula of Temperature uses the value of Load,
which nobody observed, so within a step it takes one load for the whole step. The exact values are 7.88 % for the alarm and 87.72 % for a
fault when it is on. More steps usually bring the answer closer: that is the field **Steps**, in the tab **Accuracy** of a number.
[The guide](../user-guide/numeric-nodes.md#accuracy) says more.

**What does 88 °C mean?** That is too cool for an alarm, but is the machine all right?

1. Choose **Edit > Undo**. The alarm isn't observed any more.
2. Double-click `Temperature`, on its card or in the list. A small window shows the curve, the average and the chance of a value or more:
   90 °C or more has 7.8 %. Under **≈ Close, not exact** you read why.
3. Choose **It is**, type `88` and press **Enter**. The answers change at once.

![The small window about Temperature with 88 °C observed: Faulty is yes with 36.9 %, and the average load is 75.2 kW](../assets/tutorials/numeric-nodes/light/09-88-degrees.png#only-light)
![The small window about Temperature with 88 °C observed: Faulty is yes with 36.9 %, and the average load is 75.2 kW](../assets/tutorials/numeric-nodes/dark/09-88-degrees.png#only-dark)

88 °C can come from a fault or from a high load. Now look at the load: double-click `Load`, choose **It is**, type `60` and press **Enter**.

| | Temperature is 88 °C | The load is 60 kW too |
|---|---|---|
| Faulty is yes | ≈ 36.9 % | 96.59 % |
| Load, average | ≈ 75.2 kW | 60 kW |

![With 88 °C and 60 kW observed, Faulty is yes with 96.59 %, without the sign ≈](../assets/tutorials/numeric-nodes/light/10-88-degrees-60-kw.png#only-light)
![With 88 °C and 60 kW observed, Faulty is yes with 96.59 %, without the sign ≈](../assets/tutorials/numeric-nodes/dark/10-88-degrees-60-kw.png#only-dark)

The load doesn't explain the heat, so a fault does. Now there is no **≈**: every number that a formula uses was observed, so the answer is
exact. You can check it by hand:

- With a fault, the average is 95 °C and the standard deviation 10. The curve at 88 °C is 0.031225 high, times 10 % is 0.0031225.
- Without one, they are 70 °C and 5. The curve there is 0.00012238 high, times 90 % is 0.00011014.
- 0.0031225 / (0.0031225 + 0.00011014) = 96.59 %.

## 9. Save it

Choose **File > Save as...** and type `machine.net`. `.net` and `.xml` keep the numbers and the distributions.
[Files](../user-guide/numeric-nodes.md#files) says what an older UnBBayes does with such a file.

If something still needs correcting, such as the name in section 5, UnBBayes asks before it saves, and says what the file gets.

## Next steps

- [Numeric nodes](../user-guide/numeric-nodes.md): everything a line can say, how the answer is calculated, and what isn't possible.
- [Ask about a number with the API](numeric-nodes-api.md): a similar model from a Java program.

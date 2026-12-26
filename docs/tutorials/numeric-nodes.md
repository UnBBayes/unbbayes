# Build a network with a number in it

You build a small network about a machine: its load and its temperature are numbers, not states. You say how the temperature depends
on the load and on a fault, set an alarm at 90 °C, and ask what a reading of 88 °C means. It takes about fifteen minutes.

*Em português: [Montar uma rede com um número](../pt/nos-numericos-na-janela.md).
From Java code: [Ask about a number with the API](numeric-nodes-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md), version 4.53.0 or later, and read
[Your first Bayesian network](../get-started/first-network.md): this page uses the same buttons. There is no plug-in to install.
[Numeric nodes](../user-guide/numeric-nodes.md) is the guide to everything they can do.

## The story

A machine runs under a **load**, usually around 60 kW. The more load, the hotter it gets. One machine in ten has a **fault**, and then
it is hot whatever the load is. An **alarm** starts at 90 °C.

| Node | Values | What you know |
|---|---|---|
| Load | a number, 0 to 100 kW | around 60, standard deviation 15 |
| Faulty | yes, no | 10 % of the machines |
| Temperature | a number, 0 to 200 °C | faulty: around 95, standard deviation 10. Otherwise 40 plus half of the load, standard deviation 5 |
| Alarm | on, off | on from 90 °C up |

## 1. Make Load a number

1. Choose **File > New... > BN**. An empty network opens in edit mode.
2. Click **Insert probabilistic variable** in the toolbar, then click the drawing area.
3. Type `Load` in **Name** and press **Enter**.
4. Beside the name, under **Values**, choose **A number**. The tab **Distribution** now stands where **Table** was, and the node already
   works: it goes from 0 to 100, with a normal distribution of average 50 and standard deviation 20. A sentence says that these are
   starting numbers.
5. Type `kW` in **Unit**, `60` in **Average** and `15` in **Std. dev.**

Each field counts when you leave it or press **Enter**. There is nothing to confirm, and **Undo** takes a change back. Under the fields
you read what the standard deviation means here:

> Std. dev. 15: about 2 in 3 values fall between 45 and 75.

The line at the top says *✓ Kept between 0 and 100 kW*: no value falls outside the lowest and the highest.

!!! failure "Gap: picture 1"
    Load with its distribution and its curve.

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

!!! failure "Gap: picture 2"
    The two lines and the two curves.

**Try a mistake.** Change `Load` to `Laod` and leave the field. Your text stays, with an outline around it, and the line at the top says
*A name in the formula isn't known.* The network goes on with the last formula that was right. Press **Use Load**, and all is well again.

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

!!! failure "Gap: waits for part E2 of #2804"
    Insert `Alarm` with the states `on` and `off`, draw the arc from Temperature, choose **By limits**, and set the limit at 90: below it
    *off*, from 90 °C up *on*. With a picture.

## 8. Ask

!!! failure "Gap: waits for parts A1 and A2 of #4031"
    Compile, and read the average and *9 of 10 cases* of Temperature. Then two questions: the temperature is 88 °C; and it is 88 °C under
    a load of 60 kW. The second answer is exact, and is checked by hand here. The page also says what ≈ means on the first one. With
    pictures.

## 9. Save it

Choose **File > Save as...** and type `machine.net`. `.net` and `.xml` keep the numbers and the distributions.
[Files](../user-guide/numeric-nodes.md#files) says what an older UnBBayes does with such a file.

## Next steps

- [Numeric nodes](../user-guide/numeric-nodes.md): everything a line can say, how the answer is calculated, and what isn't possible.
- [Ask about a number with the API](numeric-nodes-api.md): a similar model from a Java program.

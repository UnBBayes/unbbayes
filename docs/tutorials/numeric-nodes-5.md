# A network with numbers (UnBBayes 5)

*Using UnBBayes 4, or the classic window? Follow [the steps for the classic window](numeric-nodes.md).*

*Em português: [Uma rede com números (UnBBayes 5)](../pt/nos-numericos-5.md).*

A node does not need a list of states: it can be a number. In about fifteen minutes you build a model of a
machine, whose load and temperature are numbers, add an alarm at 90 °C, and ask what a reading of 88 °C means.
You need [UnBBayes 5 installed](../get-started/install.md). It helps to read
[your first network](../get-started/first-network-5.md) before.

!!! note "UnBBayes 5.0 isn't out yet"
    This page is for the new window of UnBBayes 5.0, which isn't released yet.
    <!-- Remove this box before the 5.0.0 tag (#5136). -->

<!-- tutorial-test: unbbayes.docs.NumericTutorial5PageTest -->

!!! success "Checked by a test"
    [`NumericTutorial5PageTest`](../../src/test/java/unbbayes/docs/NumericTutorial5PageTest.java) builds this network on each build and
    calculates the numbers of the two tables again.

## The story

A machine runs under a **load**, usually around 60 kW. The more load, the hotter it gets. One machine in ten
is **faulty**, and then it is hot whatever the load is. An **alarm** starts at 90 °C.

## 1. Make Load a number

1. Press **New**. Choose **Chance** above the drawing, then click the drawing. On the right, type `Load` in
   **Name** and press **Enter**.
2. Under **Values**, choose **A number**. A question says what this takes away (the states and their table):
   press **Make it a number**.
3. Press **Edit table** on the right. A number has no table to type: it has a **distribution**. Type `kW` in
   **Unit**, `60` in **Average** and `15` in **Std. dev.**, pressing **Enter** after each.

## 2. Add Faulty

Choose **Chance**, click the drawing and name the node `Faulty`. It keeps the states *yes* and *no*. Press
**Edit table**, type `0.1` for **yes** and `0.9` for **no**, and press **Enter**.

## 3. Make Temperature depend on both

1. Add a third node, name it `Temperature`, choose **A number** and press **Make it a number**.
2. Choose **Arc** and drag from `Faulty` to `Temperature`. Choose **Arc** again and drag from `Load` to
   `Temperature`.
3. Choose **Select**, click `Temperature` and press **Edit table**. Type `200` in **Highest** and `°C` in
   **Unit**.
4. Click **Add a case**. A line for **Faulty = yes** appears above the line **Otherwise**. In it, type `95`
   in **Average** and `10` in **Std. dev.**
5. In the line **Otherwise**, type `40 + 0.5 * Load` in **Average** and `5` in **Std. dev.** A formula uses
   the short name of a node, and a point before the decimals.

![The distribution of Temperature: one line for a faulty machine and one with the formula, each with its curve](../assets/tutorials/numbers-5/light/2-temperature.png#only-light)
![The distribution of Temperature: one line for a faulty machine and one with the formula, each with its curve](../assets/tutorials/numbers-5/dark/2-temperature.png#only-dark)

**As text** shows the same distribution in the language that files keep:

```text
case {
  Faulty = yes ->
    truncate(normal(mean: 95, sd: 10), 0, 200);
  else ->
    truncate(normal(mean: 40 + 0.5 * Load, sd: 5), 0, 200)
}
```

## 4. Add the alarm

1. Add a node to the right and name it `Alarm`. Keep its states *yes* and *no*.
2. Choose **Arc** and drag from `Temperature` to `Alarm`. Choose **Select**, click `Alarm` and press
   **Edit table**. Because its parent is a number, you give chances **By limits**.
3. Click **Add a limit**. Type `90` in place of `100`. Type `0` under **yes** in the line *below*, and `100`
   under **yes** in the line *from 90 °C up*, pressing **Enter** after each. The other state gets the rest.

![The table of Alarm by limits: off below 90 °C and on from 90 °C up](../assets/tutorials/numbers-5/light/3-alarm.png#only-light)
![The table of Alarm by limits: off below 90 °C and on from 90 °C up](../assets/tutorials/numbers-5/dark/3-alarm.png#only-dark)

## 5. Ask what an alarm means

Press **See beliefs**. Load and Temperature show curves with their averages.

![The network in Beliefs: curves for Load and Temperature, and the alarm on with 7.8 %](../assets/tutorials/numbers-5/light/4-beliefs.png#only-light)
![The network in Beliefs: curves for Load and Temperature, and the alarm on with 7.8 %](../assets/tutorials/numbers-5/dark/4-beliefs.png#only-dark)

On `Alarm`, click **yes**.

![With the alarm on, Faulty is yes with 88.2 % and the curve of Temperature starts at 90 °C](../assets/tutorials/numbers-5/light/5-alarm-on.png#only-light)
![With the alarm on, Faulty is yes with 88.2 % and the curve of Temperature starts at 90 °C](../assets/tutorials/numbers-5/dark/5-alarm-on.png#only-dark)

| | Nothing observed | The alarm is on |
|---|---|---|
| Faulty is yes | 10 % | ≈ 88.2 % |
| Load, average | 59.8 kW | ≈ 63.1 kW |
| Temperature, average | ≈ 72.4 °C | ≈ 99.2 °C |
| Alarm is yes | ≈ 7.8 % | 100 % |

The fault explains most alarms, and the load only a few. **≈ means close, not exact:** UnBBayes calculates a
number in steps.

## 6. Say what you measured

1. Click **Clear evidence**. Double-click `Temperature`. On the right, beside **It is**, type `88` and press
   **Enter**.

![Temperature observed at 88 °C: Faulty is yes with 36.9 %](../assets/tutorials/numbers-5/light/6-88.png#only-light)
![Temperature observed at 88 °C: Faulty is yes with 36.9 %](../assets/tutorials/numbers-5/dark/6-88.png#only-dark)

2. Double-click `Load`, type `60` beside **It is** and press **Enter**.

![Temperature 88 °C and load 60 kW: Faulty is yes with 96.6 %](../assets/tutorials/numbers-5/light/7-60.png#only-light)
![Temperature 88 °C and load 60 kW: Faulty is yes with 96.6 %](../assets/tutorials/numbers-5/dark/7-60.png#only-dark)

| | Temperature is 88 °C | The load is 60 kW too |
|---|---|---|
| Faulty is yes | ≈ 36.9 % | 96.6 % |
| Load, average | ≈ 75.2 kW | 60 kW |

88 °C can come from a fault or from a high load. Once you know the load is ordinary, a fault is what is left.

## 7. Save it and open it again

1. Press **Save**, name the file `machine.net` and press **Save**.
2. Close its tab with the **×** beside the name. An open file is not read again.
3. Press **Open…** and choose `machine.net`. The numbers, their units and the limits come back.

![The saved file opened again: Load from 0 to 100 kW and Temperature from 0 to 200 °C](../assets/tutorials/numbers-5/light/8-reopened.png#only-light)
![The saved file opened again: Load from 0 to 100 kW and Temperature from 0 to 200 °C](../assets/tutorials/numbers-5/dark/8-reopened.png#only-dark)

`.net` and `.xml` keep numbers and their distributions; not every format does.
[Files](../user-guide/numeric-nodes.md#files) says what the others do.

## Next

[Numeric nodes](../user-guide/numeric-nodes.md) says everything a line can hold, and
[the API tutorial](numeric-nodes-api.md) asks a similar model from Java.

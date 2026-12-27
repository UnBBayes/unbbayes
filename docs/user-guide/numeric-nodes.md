# Numeric nodes: a node whose values are numbers

A temperature, a price or a number of days doesn't have states: it has a value. A **numeric node** keeps that value and says how
it is distributed. From Core 4.53.0 a network can have numeric nodes beside ordinary ones.

*Em português: [Nós numéricos: um nó cujos valores são números](../pt/nos-numericos.md).*

To try it, [build a network with a number in it](../tutorials/numeric-nodes.md) in the window, or
[ask about a number with the API](../tutorials/numeric-nodes-api.md). Most examples here use the model of the second page: an oven that
may be faulty, its temperature, an alarm and a smoke detector.

## What a numeric node is

It has three parts:

| Part | What it says | Example |
|---|---|---|
| Type | Real or whole numbers, perhaps with a range and a unit | `Real`, `Int[0..10]`, `Real[0..200]` |
| Distribution | How probable the values are, for each combination of its parents | `normal(60, 5)`: average 60, standard deviation 5 |
| Calculation steps | The intervals that UnBBayes calculates with | from 52.5 to 53.6 |

The type and the distribution are your model. The steps are only how the answer is calculated.

The distribution can depend on the parents. A faulty oven is hotter:

```text
case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }
```

**The distributions of the first version** are `normal(mean, sd)`, `uniform(low, high)`, `truncate(…, low, high)`, which cuts another
one off at two limits, and `bins { … }`, where you write a probability for each interval.

**A node with states can depend on a number** in three ways:

- **It compares the number with a limit:** `case { Temperature >= 80 -> true; else -> false }`.
- **It uses the value in a formula:** `bernoulli(logistic(0.2 * Temperature - 18))`. The hotter it is, the more probable is smoke.
- **It has a table that you fill in,** with one column for each step.

## When to use one

- **Use a numeric node** when you know a distribution, when you observe the value itself, or when you want an average or a chance such
  as *100 or more*.
- **Use a node with states** when only a few groups matter, such as *low* and *high*, or when all you have is a table for them.

## In the network window

[Build a network with a number in it](../tutorials/numeric-nodes.md) shows these steps on one example, a machine with its load and its
temperature.

### Make a node a number

Select a chance node and choose **Values: A number**, beside its name. The tab **Distribution** takes the place of **Table**. The node
works at once: from 0 to 100, normal, average 50, standard deviation 20.

| Field | What it means |
|---|---|
| **Lowest**, **Highest** | The ends of the scale. No value falls outside them. Leave one empty if there is no limit |
| **Unit** | Shown beside the values, such as °C |
| **Whole numbers only** | For counts. *Normal* gives numbers with decimals, so you can't choose both: take *Uniform* first |
| **Shape** | *Normal*, with **Average** and **Std. dev.**, or *Uniform*, with **From** and **To** |

- **A field counts when you leave it** or press **Enter**. **Undo** takes the change back.
- **The average can move.** If an end of the scale cuts off a visible part, the line at the top gives the average that comes out. With 10
  and a standard deviation of 20, from 0 to 100: *Kept between 0 and 100, the average becomes 20.2*.
- **A number with a probability for each interval,** `bins { … }`, has no fields in the window yet. Write it under
  [As text](#as-text), for example `bins { 0..30: 0.2, 30..60: 0.3, 60..100: 0.5 }`. The intervals stay inside the scale, and the
  probabilities add up to 1.
- **From states to a number, or back,** UnBBayes asks first if numbers that you typed would go away, and names them.

### A line for each case

When a number depends on other nodes, **Add a case** gives it one more line.

- **The first line that matches is used.** **Otherwise** is always last. Drag a line to move it, or press **Alt** with an arrow key.
- **When** holds the condition. For a node with states: *is* or *is not*. For a number: *below*, *from … up* or *between*. **Add a
  condition** joins one more with *and*.
- ***Between 20 and 50* includes 20 and leaves out 50.** With *Whole numbers only* both ends count: *between 3 and 5* is 3, 4 and 5.
- **Used for** counts the cases, which are the combinations of the states above. *Part of 3 cases* means that a condition on a number
  decides within them. *Never used* means that the lines above take everything.

The picture has a curve for each line, up to four.

**Show all 12 cases** opens a table with a row for each combination of the states above.

- **Select several rows to change them together.** Copy and paste work with a spreadsheet. If what you paste doesn't fit, nothing is
  pasted, and a message says why.
- **The lists above the table** choose which cases you see. More than 200 come in pages.
- **Join equal cases into lines** goes back to the lines, with as few as UnBBayes finds.
- **The link is grey** while something needs correcting, with more than 20,000 cases, or if a line has a condition on a number, because a
  table can't show that. Its tooltip says which.

### A formula

**Average**, **Std. dev.**, **From** and **To** take a number or a formula, such as `40 + 0.5 * Load`.

- **It uses the names of the numbers above,** as they stand in **Name**. While you type, a list offers them. A node with states can't be
  in a formula: use it under **When**.
- **The decimal sign is a point** in every language. A plain number can have the sign of your own language.
- **The picture** shows a formula at the average of the nodes it uses, and says which value that is.

### As text

**As text** shows the distribution in the language of this page and of the files; **As lines** goes back. The text is used when you leave
it, or with **Ctrl+Enter** (**⌘+Enter** on a Mac).

- **A text can say more than the lines,** for example `or`:
  `case { Faulty = yes or Load < 20 -> normal(95, 10); else -> normal(40 + 0.5 * Load, 5) }`. *As lines* is grey then, and a sentence
  says why.
- **The scale holds here too.** On a scale from 0 to 200, UnBBayes writes `normal(95, 10)` as
  `truncate(normal(mean: 95, sd: 10), 0, 200)`.
- **Comments go away,** because the file doesn't keep them.

### When something is wrong

- **What you typed stays,** with an outline, and the line at the top says what is wrong. If UnBBayes can tell what you meant, a button
  corrects it, such as **Use Load**.
- **The network keeps the last numbers that were right.** *Compile* doesn't calculate until you have corrected the text: it takes you
  there.
- **If a node or a state above goes away,** the lines that name it stay, marked, with **Remove this line**. The network goes on without
  them. If *Otherwise* or a text names it, the node has the starting numbers of its scale until you correct it.

**A file gets what the network uses,** so what still needs correcting isn't in it. That is why UnBBayes asks:

- **Before it saves:** the question names what the file gets for each node, such as *Temperature: without 2 of its 4 lines*. **Correct
  first** saves nothing and takes you to the place. **Save anyway** saves, and what you typed stays in the window until you close it.
- **Before the window closes,** if only what needs correcting isn't in the file. **Close anyway** loses it.
- **Before UnBBayes quits,** the question about unsaved networks says it too.

![The question before saving: the file gets the last numbers that the network could use for Temperature](../assets/tutorials/numeric-nodes/light/08-save-question.png#only-light)
![The question before saving: the file gets the last numbers that the network could use for Temperature](../assets/tutorials/numeric-nodes/dark/08-save-question.png#only-dark)

### States that depend on a number

Draw an arc from the number to a node with states, such as from Temperature to Alarm, and select that node. A switch above its chances has
two ways.

**By limits:** the chances change at a value of the number.

- **Add a limit** splits the last line and copies its chances, so nothing changes until you type. Type the value, then the chances.
- **Each line adds up to 100 %.** With two states, the other one gets the rest. With more, a line that doesn't add up is marked.
- **The names of the states** stand above the chances: click one to change it. **+** and **−** beside **Values** add and remove a state.
- **Other nodes above** go under **When**. **Add a case** gives a case its own limits.
- **The value at the limit counts as above it:** the lines say *below 90 °C* and *from 90 °C up*.
- **A limit outside the scale** changes nothing, and a sentence says so.

![Alarm by limits: below 90 °C it is off, from 90 °C up it is on](../assets/tutorials/numeric-nodes/light/04-alarm.png#only-light)
![Alarm by limits: below 90 °C it is off, from 90 °C up it is on](../assets/tutorials/numeric-nodes/dark/04-alarm.png#only-dark)

**My own table:** one column for each calculation step, for when you have a table already. Changing to it and back changes no chance.

- **The number above keeps its steps** while the table is there, and the title line says so.
- **By limits is off** when the table changes with more than one number, when a column doesn't add up to 1, or when it would need more than
  40 lines. Its tooltip says which.

**As text** can also give the chances by a formula, such as `bernoulli(logistic(0.2 * Temperature - 18))` for states called *true* and
*false*. There are no fields for such a curve yet. *By limits* is off then, because lines can't show a formula. *My own table* asks
first, because the formula goes away.

### Beliefs and evidence

After *Compile*, a number shows what is believed about it, not its calculation steps.

- **The card** has the curve, with a mark at the average, and both ends of what is shown. With *Whole numbers only* it has bars.
- **The list on the left** has the average and **9 of 10 cases**: the range that holds the value in nine of ten cases.
- **A number with `bins { … }`** has flat steps and no average, because nothing is known inside an interval. The list says which one is most
  likely.
- **≈** stands wherever an answer is [close and not exact](#exact-and-approximate-answers), also at nodes with states.

![The compiled network: Load and Temperature have curves with an average](../assets/tutorials/numeric-nodes/light/06-compiled.png#only-light)
![The compiled network: Load and Temperature have curves with an average](../assets/tutorials/numeric-nodes/dark/06-compiled.png#only-dark)

**To ask or to observe,** double-click the number, on its card or in the list, or select it and press **Enter**. A small window opens:

- **Chance of … or more** gives the chance of a value that you type.
- **It is** observes a value, and **From … to** a range. One end may stay empty: *from 80* is 80 or more. Press **Enter**, or leave the
  field, and the answers change at once.
- **Nothing yet** takes it back.
- **For a number with `bins { … }`** you choose the ends from lists, and a value that you type counts as its whole interval.
- **≈ Close, not exact** says which number makes the answer approximate, and in how many steps it is calculated.

![The small window about Temperature with 88 °C observed: a green line at 88, and a dashed curve from before](../assets/tutorials/numeric-nodes/light/09-88-degrees.png#only-light)
![The small window about Temperature with 88 °C observed: a green line at 88, and a dashed curve from before](../assets/tutorials/numeric-nodes/dark/09-88-degrees.png#only-dark)

**When a value or a range of a number was observed,** the curve from before stays as a dashed line. A green line stands at the value, or a
green band over the range. The list has what was observed, as it was typed.

- **If it can't be used, nothing changes,** and a sentence says why: it is outside the scale, for example, or can't be true together with
  the rest.
- **Undo** and **Redo** in the menu **Edit** take evidence back and repeat it, for all kinds of nodes.
- **The probability of the evidence** isn't shown when a number with decimals was observed at one value, because one exact value has none.

**! one wide step** on the card, in place of ≈, means that the answer can be far off. A formula sees only the average of each step, so it
goes wrong when most of the answer is in one step. This happens after an observation far from what was expected.

- **The small window** says *! This can be far off*, and which step it is.
- **Add steps there** makes the steps around the answer finer, and keeps your evidence. It changes the network: **Steps** in the tab
  *Accuracy* goes up. One **Undo** takes it back.
- **How much it can matter:** a temperature is around 80 °C, and a thermometer that is about 2 °C off shows 130 °C. Then *9 of 10 cases*
  says 108 to 124 °C before, and 126 to 132 °C after. The second is right.
- **There is no button** when another node has its own table for these steps, or when more steps would make a table too large.

### Accuracy

**You never have to open it.** The tab **Accuracy** beside **Distribution** says how many numbers UnBBayes calculates for this node, and
has the field **Steps**, from 1 to 1,000. It starts at 32. More steps bring the answers closer and take longer.

![The tab Accuracy of Temperature: 2,048 numbers to calculate, and 32 in the field Steps](../assets/tutorials/numeric-nodes/light/05-accuracy.png#only-light)
![The tab Accuracy of Temperature: 2,048 numbers to calculate, and 32 in the field Steps](../assets/tutorials/numeric-nodes/dark/05-accuracy.png#only-dark)

- **If the table would get too large,** nothing changes. The line at the top gives the size and the limit, and a sentence says how many
  steps fit.
- **An arc that makes a table too large** is refused. The message names the numbers above that can get fewer steps.
- **There can be more steps than you asked for,** because a step also ends at each limit that is used. For whole numbers there can be
  fewer: from 0 to 10 there are only 11 values. A sentence says so.
- **Steps is grey** while another node has its own table for them, or when the number has `bins { … }`.

## How the steps are chosen

1. **Every limit that a child compares the number with** is the end of a step. The alarm's 80 is one.
2. **The ends that you ask for** are added, and never moved.
3. **UnBBayes fills up to 32 steps** (you can ask for another number), so that each one is about as probable as the others.

The steps of a node with `bins { … }` are the intervals that you wrote, and no others.

## What you can say about the number

| What you know | Example | What happens |
|---|---|---|
| The value | Temperature is 75 | UnBBayes calculates with 75 itself, not with the step around it |
| A range | from 70 to 80 | It may end inside a step |
| A step | the step from 52.5 to 53.6 | As for a state of any other node |

The network and its tables don't change: a value or a range counts for one question.

## Exact and approximate answers

Each answer has one of two labels.

- **Exact:** the answer is the model's own, apart from the rounding of the computer.
- **Approximate:** the steps can have changed the answer. Often it's only a little, but the label doesn't say how much. More steps
  usually bring it closer, though not always.

**What makes an answer approximate** is a child that uses the value of a number, when that value wasn't observed and the child can
affect the answer. Within a step, UnBBayes then calculates with one value for the whole step. A child that only compares the number
with a fixed limit, such as 80, loses nothing. Comparing two numbers with each other can make the answer approximate.

Knowing only a range isn't the same as observing the value. With whole numbers, nothing is lost if each step is a single number.

| Is the oven faulty, if… | Label | 4 steps | 32 steps | 128 steps | Exact value |
|---|---|---|---|---|---|
| there is an alarm | exact | 99.91 % | 99.91 % | 99.91 % | 99.91 % |
| the temperature is 75 | exact | 58.96 % | 58.96 % | 58.96 % | 58.96 % |
| there is smoke | approximate | 83.07 % | 81.77 % | 82.13 % | 82.10 % |

With smoke, the usual 32 steps are 0.33 percentage points off, and 4 steps are 0.97 off. The exact value was calculated without
UnBBayes, by numerical integration. **In another model it can be much more,** above all if only a few steps
hold nearly all of the probability after what was observed. In a long chain of numbers, observations far from what was expected do
that easily. To see how much the steps matter, ask again with more of them.

**An average and a chance** have the label of the answer. One **end of *9 of 10 cases*** can also be approximate because hardly any
value is probable near it: then a tiny difference moves it far, and more steps don't help.

## With the assistant or an MCP client

The assistant in UnBBayes and any program connected to the [MCP server](mcp.md) (1.4.0 or later) can make a node a number, change it and
ask about it. Say what you know in your own words, such as *a good oven is around 60 °C, give or take 5*. The
[MCP tutorial](../tutorials/mcp.md#12-a-number-is-the-oven-faulty) builds this oven.

| Tool | What it does here |
|---|---|
| `set_distribution` | gives a node its distribution. With `type` the node becomes a number; without it, a node with states gets its table from a formula |
| `set_evidence`, `query` | take a value, `{"value": 75}`, or a range, `{"range": [70, 80]}` |
| `describe_network`, `get_cpt` | show the distribution, the type and the unit |

One undo takes a change back, with every table that followed from it. **A child's table that you filled in keeps the steps where they
are.** A change that would move them is refused, and the message names the child. A table that nobody filled in yet follows the steps.

## Files

**`.net` and `.xml` keep everything:** the type, the distribution, the steps and the tables. The steps are saved as ordinary states, and
the rest goes into extra lines.

| What you do | What happens |
|---|---|
| Open the file in a version before 4.53.0 | It opens, as a network with states, and gives the same probabilities for them |
| **Save it there** | **The numbers are lost:** the file then has only states and tables. Keep a copy of your own file |
| Save as `.dne` (Netica) | The window doesn't offer this format. The assistant, an MCP client or a program gets a refusal, because the format has no place for a distribution. Save as `.net` or `.xml` |
| Change a distribution in the file with a text editor | The tables are calculated again when the file is opened, and a warning names the nodes |

If UnBBayes can't read a distribution, for example one from a later version, the file still opens. The node then has the states and the
table of the file, and a warning says so. If you save the file after that, the distribution is gone.

## Which algorithms can calculate a number

**Only *Junction tree* can.** It is the one that UnBBayes uses when you haven't chosen another. The others would take the steps of a number
for ordinary states, so they refuse any network with a table that comes from a distribution. That includes the algorithms of the plug-ins,
such as *Maximum a Posteriori*, *Likelihood weighting* and *Gibbs*. Nothing changes in your network, and the message names the
algorithm and a node:

> "Maximum a Posteriori" can't calculate this network, because the table of Temperature comes from a distribution. Only "Junction tree"
> can do that.
>
> Open Global Option (the gear in the toolbar), choose "Junction tree" under Inference Algorithm and press Confirm. Then compile the
> network again.

A program that calls an algorithm's `run()` itself gets no such message. It can call
`DistributionRefusedException.check(network, algorithm)` first, which throws the exception if the algorithm can't calculate the
network. The class is in `unbbayes.prs.bn.numeric`.

**The sampling windows** (*Logic Sampling*, *Gibbs Sampling* and *Likelihood Weighting Sampling*) don't refuse a number. They write it as
the calculation step it falls in, such as `65..67.05`, and not as a single value.

***Evaluate* doesn't open for a network with a number.** It says which node is the number: *Evaluate works only when every node has
states.*

## What isn't possible

UnBBayes refuses these with a message, and changes nothing:

| What | The message | What to do |
|---|---|---|
| A distribution that can leave the range | `Temperature: normal(mean: 85, sd: 10) can leave the range of Real[0..200]. Write truncate(normal(mean: 85, sd: 10), 0, 200) if that is what you mean.` | Write what it suggests |
| A number fixed by its parents | `X: The value 2 * W is fixed by the parents, so it has no density. …` | Write the formula in the child that uses it |
| A decision or a utility below a number | `Stop: a decision can't use the number Temperature yet. Put a node with states between them.` | Put such a node between them. A decision *above* a number works |
| A limit inside an interval of `bins { … }` | `Age: Old needs an edge at 40, but nothing is known inside a bin of bins { ... }. The edges there are 0, 30, 60.` | Write an interval that ends there |
| A table that is too large | `Sum: its table would have 16,777,216 cells: 64 (Sum) x 64 (A) x 64 (B) x 64 (C). …` | Fewer steps or fewer parents |
| A value outside the range | `Temperature: 250 is not a value of type Real[0..200].` | Check the value |

UnBBayes never lowers the number of steps without saying so. It also refuses findings that can't all be true, such as a temperature
of 75 together with an alarm that starts at 80.

## Next steps

- [Build a network with a number in it](../tutorials/numeric-nodes.md): in the window, step by step.
- [Ask about a number with the API](../tutorials/numeric-nodes-api.md): build this model and ask it questions.
- [Numbers in a MEBN model](mebn-numbers.md): the same for a model with many entities.
- [The design of numeric nodes](../design/lpd2.md#part-a-the-numeric-node): the rules and the measurements behind them.

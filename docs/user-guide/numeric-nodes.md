# Numeric nodes: a node whose values are numbers

A temperature, a price or a number of days doesn't have states: it has a value. A **numeric node** keeps that value and says how
it is distributed. From Core 4.53.0 a network can have numeric nodes beside ordinary ones.

*Em português: [Nós numéricos: um nó cujos valores são números](../pt/nos-numericos.md).*

To try it, follow [Ask about a number with the API](../tutorials/numeric-nodes-api.md). The examples here use its model: an oven
that may be faulty, its temperature, an alarm and a smoke detector.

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
| Save as `.dne` (Netica) | It is refused, because the format has no place for a distribution. Save as `.net` or `.xml` |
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

A program that calls an algorithm's `run()` itself gets no such message. It can ask `DistributionRefusedException.check(network, algorithm)`
first.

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

- [Ask about a number with the API](../tutorials/numeric-nodes-api.md): build this model and ask it questions.
- [The design of numeric nodes](../design/lpd2.md#part-a-the-numeric-node): the rules and the measurements behind them.

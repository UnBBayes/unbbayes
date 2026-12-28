# LPD 2: one language for MEBN distributions, model files and numeric nodes

**Status:** Design agreed on #2869 (D1 to D8; Core has confirmed Part A). Built so far: Part B's parser and formatter (#3162), checker (#3163), compiler (#2594) and translator (#3164), without `noisy_or`, `noisy_max`, `bins`, named distributions, and `sum`, `mean`, `min`, `max` and `mode` over a set. [The guide](../user-guide/lpd2.md) says how to use it · **Issue:** #2597 — **Updated:** 2026-12-24

An **LPD** (local probability distribution) is the script that says how a MEBN node depends on its parents. This
note defines its next version, **LPD 2**. The same language covers the text format for whole models (#1213) and the
numeric variables that Core is about to gain.

- **Part A, the numeric node.** Core 4.52.0 (#2803) and 4.53.0 (#2804) wait on it.
- **Part B, the language.** The syntax tree (#2602), counting (#2594) and counting chains (#2593) build on it.

It is a design. The status line says which parts have code.

## Problem

- **Expressiveness.** Today's script can say "some parent is in this state" and "all are", but not "two or more".
  It has no independent causes (noisy-or) and no numbers, so continuous quantities can't be modelled.
- **Size.** Every script becomes a full table, exponential in the number of parent instances, even when only a count
  matters.
- **Hidden behaviour.** Some scripts don't mean what they appear to say
  ([what today's scripts really mean](#what-todays-scripts-really-mean)).
- **Three grammars.** Counting, the text format (#1213) and numeric nodes would each bring their own expression syntax
  if designed apart.

## Goals and non-goals

- **Goals**
  - One expression language for an LPD script, a node in a model file, and a numeric node in a plain network.
  - Continuous parents of discrete and of continuous children, each with a stated way to answer.
  - Every answer says whether it is exact. Every node says how it was compiled. Nothing falls back silently.
  - Every script that compiles today can be translated, and gives the same table.
- **Non-goals**
  - Exact linear-Gaussian inference, sampling, and learning numeric nodes. They have their own releases; this note only
    makes sure the model can hold them.
  - User-defined aggregates and lifted inference.
  - The layout of editors and curves (#2804).

---

## Part A. The numeric node

### The model

A numeric node has a **type**, a **distribution** and **bins**. The first two are the model. The bins are how today's
discrete engine answers it.

| Part | What it holds |
|---|---|
| Type | `Real` or `Int`, an optional range (`Real[0..200]`), an optional unit |
| Distribution | A named family whose parameters are expressions over the parents, chosen by a `case` over discrete conditions |
| Bins | Edges `e0 < e1 < … < eK`. Each edge records its origin: `threshold`, `user` or `automatic` |

**In Core, a numeric node is a discrete node that also knows its type and distribution.** Its states are its bins, and
its table is computed from the distribution. The junction tree, d-separation and the file readers therefore keep
working without a new node kind. The table is a cached result: it is rebuilt when the distribution, the parents or any
edge involved changes, and it is never edited by hand.

**A child may still have an ordinary, hand-written table on a numeric parent,** with one column per bin. Such a child
**fixes the parent's edges**. A new threshold, a new bin count or any other change that would move an edge is refused, and
the message names the child whose table would no longer fit. A table that says the same for every bin, such as one that
nobody filled in yet, fits any bins: it follows them.

Conventions, fixed here because every layer depends on them:

- **Bins are closed on the left:** `[e, next)`. The last bin includes its upper end when that is finite.
- **An open range** gives open tail bins, `(-inf, e1)` and `[e, +inf)`.
- **`Int` edges are whole numbers,** and `X <= 3` is stored as `X < 4`. So the last edge of `Int[0..10]` is 11, and
  `X = 10` can have a bin of its own.
- **`normal(mean, sd)` takes the standard deviation.** The old `ContinuousNode` stores a variance; its converter takes
  the square root.
- **A range is a hard limit.** A family that can leave the range must be truncated explicitly:
  `truncate(normal(85, 10), 0, 200)`. Otherwise the checker reports an error and suggests that text. Mass is never cut
  off or piled at the end silently.

### Named distributions

Every numeric family gives Core five functions: cumulative probability, density (or mass, for `Int`), quantile, mean and
support. `bins { … }` is the exception: it knows only its edges and their probabilities.
`bernoulli` and `categorical` describe discrete children, so they need none of the five. `bernoulli(p)` gives `p` to the
state `true` and the rest to `false`. `categorical` lists one probability per state, in the order the node declares them.

| Stage | Families |
|---|---|
| First (#2803) | `normal(mean, sd)`, `uniform(low, high)`, `truncate(d, low, high)`, `bins { … }` (probabilities given per bin). For a discrete child: `bernoulli(p)` and `categorical([ … ])`, with the links `logistic`, `probit` and `softmax` |
| Later | `lognormal`, `exponential`, `gamma`, `beta`, `triangular`, `student_t`, `weibull`, `poisson`, `binomial` |

Arguments may be named, and the formatter writes the names: `normal(mean: 85, sd: 10)`.

### Continuous parents, in both directions

| Child | How it is written | First release | Later |
|---|---|---|---|
| Continuous, linear in its parents | `Z ~ normal(c0 + c1*X1 + c2*X2, sd)` | bins, **approximate** | **exact** (Lauritzen–Jensen junction tree), where no discrete node depends on a numeric one |
| Continuous, any other form | `Z ~ normal(exp(X1) / X2, sd)` | bins, **approximate** | sampling |
| Discrete, by thresholds | `Y = case { X < 3.5 -> low; X < 7 -> mid; else -> high }` | bins with edges at 3.5 and 7, **exact** under [the rule below](#when-an-answer-is-exact) | — |
| Discrete, by a link | `Y ~ bernoulli(logistic(a*X + b))`, `bernoulli(probit(a*X + b))`, `categorical(softmax([a1*X + b1, a2*X + b2, 0]))` | bins, **approximate** | sampling |
| Mixtures of truncated exponentials or polynomials | not in the language | — | exact only for the fitted curve, so it would be labelled approximate |

A discrete parent picks the coefficients through `case`:

```lpd
lpd2
case {
  IsFaulty(m) -> truncate(normal(mean: 85, sd: 10), 0, 200);
  else        -> truncate(normal(mean: 60 + 0.5 * Load(m), sd: 5), 0, 200)
}
```

### Why there are two labels and not three

The plan was a third label, **bounded**: compute an interval guaranteed to contain the answer.
[Experiment 2B](../research/evaluation/bounded-discretization.md) (#2603) tested it.

- The intervals were **sound**: they never missed the true value, in 288 settings with a link.
- They were **too wide**: with up to 64 bins, no setting kept all three queries within 0.01.
- With a **threshold on a bin edge, the width was zero** at every bin count.

So the first release has two labels, **exact** and **approximate**, and shows no interval beside an approximate answer
(the Uber TL's ruling on #2803). The checker still knows how to compute the rows, so the route can return with its own
plan:

- **Logistic and probit** are monotone, so a row's extremes are at the bin's edges. A tail bin uses the limit.
- **Softmax** needs one more step. `P(i | x) = 1 / Σ_j exp((a_j − a_i)·x + b_j − b_i)` is one over a convex function of
  `x`. So its minimum over a bin is at an edge. Its maximum is at an edge, or at the single point where the derivative
  of that sum is zero, which bisection finds.
- **What such rows bound:** the probabilities of discrete states and of bins. They don't bound a mean or a percentile
  unless the extremes inside each bin are carried too.

### When an answer is exact

An answer about the states of a discrete node, or about whole bins of a numeric node, is **exact** (to float precision)
when, for every table that can affect it:

1. each numeric parent of that table is either observed at a point, or read by it only through comparisons with
   constants that are edges of that parent's bins; and
2. every numeric node with evidence is observed at a point, or its evidence covers whole bins.

"Can affect" is the interval answers' test: a virtual parent added to the table's node is not d-separated from the
query, given the evidence. Every other answer is **approximate**.

The rule looks at each table and what it reads, because that is where the error comes from:

- **A threshold on an edge loses nothing.** The table depends on the parent only through its bin.
- **A parent observed at a point loses nothing.** The table is evaluated at that value.
- **Any other use of a numeric parent is approximate, even when the child is observed.** An observed logistic child is
  the main case of experiment 2B.
- **A range that ends inside a bin loses nothing.** It splits the bin, for that calculation only.
- **A bin that is one whole number loses nothing.** If every bin of a parent is one, using its value is exact.
- **A finding that names a bin isn't an observed value,** so it doesn't d-separate a node from the ones above it. An observed
  child that uses the value still says where in the bin it is, and so something about the parents.
- **With a decision that isn't made yet,** the test for "can affect" is wider: every table above the query, a utility or a
  finding. The choice depends on all of them. Expected utilities use the same set.

One function gives the label, `AnswerPrecision`. It also names the child and the number that make an answer approximate.

The Research lead wrote this rule and checked it against direct integration on 400 random small networks. A numeric
parent read by a threshold agreed within 1e-9, both with point evidence and with a threshold child. An approximate
case can be far off: 0.30 in the worst bin for an observed probit child in
experiment 2B, with 8 equal-width bins and two tails
([`results.json`](https://github.com/UnBBayes/unbbayes/blob/main/docs/research/evaluation/bounded-discretization/results.json),
`rep_estimate_worst_err`).

**Comparing two numeric nodes** (`X < Y`) is not a comparison with a constant, so it is approximate. If `Y` is observed at
`y0`, it becomes one: it is exact when `y0` is an edge of `X`'s bins, and approximate otherwise.

### Point evidence

Evidence `X = x0` enters as a **density**: the engine weighs each parent configuration by `f(x0 | parents)` and evaluates
the children at `x0`. This is Bayes' rule. Replacing `x0` by "somewhere in its bin" was clearly worse in experiment
2B: off by up to 0.135 with 4 equal-width bins and by 0.0005 to 0.005 with 64 to 128. With the equal-probability bins this
note chooses, it was off by up to 0.042 with 64 bins and 0.021 with 128, for evidence in the tail.

| Case | What happens |
|---|---|
| `Real` with a density | As above. `P(e)` is a density, so it is not shown as a probability |
| `Int` | Uses the probability of the value, so `P(e)` stays a probability |
| A value fixed by the parents (`X = 2 * W`) | Doesn't arise in #2803, which refuses such a node. Later: refused, because there is no density. Families also require a standard deviation above 0 |
| `bins { … }` | The value counts as its bin; a value on an edge belongs to the bin that starts there. A child's condition such as `X <= 30` still uses the value itself. Refused if another case of the same distribution gives the value a density |
| Outside the range, or density 0 for every parent configuration | An error for impossible evidence, never a row of zeros |
| Total weight too small to trust | Computed again with logarithms in double precision. If that isn't possible, an error, never a row of zeros. See below |

**Densities are scaled before they reach the tables.** A density can be very large or extremely small, and the tables are
`float`. Unscaled, it could vanish and return [0, 0] with no error, as in #2792. So each row of densities is computed in
logarithms, divided by its largest value, and the factor is kept. The posterior doesn't change. The rows of observed nodes
with the **same parents** are first added in logarithms and then scaled once, so that two readings that disagree can't
cancel each other to zero.

**An answer that is too extreme to compute is never shown.** Observed nodes with *different* parents can still disagree so
strongly that their product leaves the range of `float`. The answer can be wrong before that product reaches zero, because
some terms are lost while others survive. On 4.50.0, a total weight of 1e-44 gave 0.286 where 0.25 is right, and 1e-36
was still right ([measured on #2803](https://github.com/UnBBayes/unbbayes/issues/2803#issuecomment-8008186314)). So the
engine tracks the **total weight** left after scaling:

- **The total covers the whole query.** It is the product of every factor that the engine divides out on the way, not the
  last one, and it is kept as a logarithm (#2916).
- **Below 1e-20, the propagation is repeated with logarithms in double precision** if a number was too small for a
  `float`, as for any contradicting findings (#2923). The repeated pass takes the logarithms of the densities, of the
  bins and of the children's probabilities, not the numbers in the tables. They are logarithms from the start, because beyond
  38 standard deviations the probability of a bin is 0 in double precision too. So there is no lower limit: two readings that
  make each other improbable by a factor of e^-12500 still give the right answer.
- **A formula counts as it is calculated.** `1 - logistic(x)` is 0 from about `x = 37` on, in every table. Write
  `logistic(-x)`, which keeps its digits.
- **No answer, with a message:** in a network with decisions, or without enough memory for the second pass, such findings are
  "too improbable to compute with". That is a different message from impossible evidence, where a density really is 0.
  Zeros are never shown.
- **An open decision needs more than the total.** A value can be ordinary under one option and very improbable under another. The
  second option's numbers are then lost, and its expected utility would read 0. So the findings are checked under each option,
  together with what is known when the decision is made. Below 1e-20 under any of them, there is the message. A decision that is
  made isn't refused because of the other options, and an option under which the findings are impossible doesn't count.
  Neither does something known before the decision that is itself below 1e-20 without the findings, unless the option as a whole
  is below 1e-20: it adds nothing that counts to an expected utility.

**The stored tables are never touched.** The scaled densities, and the children's rows at `x0`, belong to the query.
Clearing the evidence gives the original tables back, and a file saved while evidence is set holds the original tables.

### Averages, percentiles and chances

Whatever was observed below a number, an exact answer depends on it only through its bin. So inside a bin, each combination of the
parents keeps the shape of its own distribution. `NumericSummary` calculates with those shapes, and its answers are the model's own:

- **An average** has the label of the answer.
- **A chance** such as *115 or more* has it too, also when 115 isn't an edge.
- **A percentile** has it too, if it is **firm**: calculated at *p* − 0.000001 and at *p* + 0.000001, it moves by at most 1 % of the
  distance between the two ends of *9 of 10*. For whole numbers, it must be the same number. Otherwise it is **approximate**, and
  the reason is its own: hardly any value is probable there. More bins don't help. Each end has its own label.
- **With a possible row that is `bins { … }`,** there is no average and no percentile, so there is no label. At the edges, a chance
  keeps the label of the answer.
- **A standard deviation** is approximate until it is calculated in the same way. An observed number has none.
- **A distribution without an average,** such as some `student_t` later, has *no average*, never a number.

**Why an end can move.** The tables are floats, so 0.05 isn't exactly 0.05. Between two separate groups, that is enough. With 95 %
normal(60, 5) and 5 % normal(130, 5), the upper end of *9 of 10* is 96. With a millionth less or more, it is 83.7 or 109.5. With 4 %
in the second group, it is 71.6 and firm.

The Research lead wrote this rule ([#2803](https://github.com/UnBBayes/unbbayes/issues/2803#issuecomment-8031826808)). In 12,000
random networks, each calculated with 3 and with 40 bins, the *exact* chances agreed within 0.0000002, the averages
within 0.000004 and the firm ends within 0.00004, on numbers from about −10 to 60.

### Range evidence

Evidence that `X` is from 80 to 92, both included, is calculated on a copy of the network (`NumericEvidence`), like a value.
The ends of the range become edges there, so the evidence covers whole bins.

- **The network itself doesn't change,** and neither does a file saved while the evidence is set. The other edges stay where
  they are, and the answer adds the parts of a split bin up again.
- **A child's hand-written table** says the same for every value in a bin, so both parts use the same column.
- **In `bins { … }`,** a range that ends inside a bin is refused, and the message names the edges.
- **If the split makes a table too large,** it is refused with its size.

### Evidence and labels in the actions

The actions, which the assistant, MCP and the web use, take both kinds of evidence:

| Evidence | JSON |
|---|---|
| Temperature is 85 | `{"value": 85}` |
| Temperature is from 80 to 92, both included | `{"range": [80, 92]}`; an open end is `null` |

- **It stays true when the bins move,** because it doesn't name a bin. Evidence with one weight for each bin is removed then, with a
  note: *it was entered for other bins of Temperature*.
- **In a network with a number, every answer comes from the copy,** also without evidence on a number. Other networks are calculated
  as before, and their answers have no new fields.
- **`precision`** is `exact` or `approximate`: on each probability, on the expected utilities, and on each finding of
  `evidence_impact`, where both of its numbers must be exact. **`approximateBecause`** names the reason: *Reading uses the value of
  Temperature*.
- **A number also has `average` and `nineOfTen`,** whose two ends have a label each. Where nothing is known inside the bins, it has
  neither. **`wideBin`** is the bin that holds more than half of the belief when evidence uses the number's value.
- **`probabilityOfEvidence` has its own label,** `probabilityOfEvidencePrecision`, with
  `probabilityOfEvidenceApproximateBecause` and a note when it is approximate. It is exact if no table of a node with evidence, or of
  one above it, uses the value of a number that has only bins.
- **`probabilityOfEvidence` is `null`,** with a note and without a label, when a number that isn't whole was observed at a value.
- **`evaluate`** has one label for all its numbers: they follow from the probabilities of the target and the evidence together, so one
  table that loses something is enough. A number as evidence says in which bin it is. With a sample the label is always
  `approximate`. The reason names the bins too if they add an error, because `standardError` is the error of the sample only.
- **`bounds` refuses a network with a number,** naming it.
- **While a decision is open,** findings that are too improbable to calculate under one of its options are refused in every action.
  The message says to choose an option.

The descriptions of the actions don't name these forms until an action can make a number: before that, nobody can use them.

### Choosing the bins

1. Every constant that a child compares the node with becomes an edge.
2. The user's edges are added. They are never moved.
3. Automatic edges fill up to the requested number of bins (**32** by default), at equal probability under the node's own
   distribution before evidence, **with its parents taken as independent**. In experiment 2B, equal-probability bins gave
   narrower intervals than equal-width ones for few bins and for steep links.

For a numeric parent, a child's row uses the parent's mean within the bin (the median, if the mean doesn't exist). 2B
measured that estimate at about 1e-4 from the truth, at worst, for `P(Y = 1)` with 64 bins. That is a measurement on
its test networks, not a guarantee.

**Why 32.** In 2B's data, 32 equal-probability bins kept `P(Y)` and the worst bin within 0.0003, and 64 within 0.0001. But a
numeric child with three numeric parents has about 1 million cells with 32 bins and 17 million with 64. 2B hardly covers
chains of numeric nodes, so #2803 measured one (below).

**Why the parents are taken as independent.** Otherwise the whole network would have to be compiled before any table exists.
It doesn't change which answers are exact, but dependent parents make the bins less even. In Core's test, `B` is almost a
copy of `A` (correlation 0.995). The largest of 32 bins then has a probability of 0.090 for a child with mean `A + B`, and
0.091 for one with mean `A - B`, where 0.031 would be even. The probability of being above 1 was still within 0.0003 of the
closed form. The same network always gets the same edges, whatever order its nodes and arcs were added in.

**A chain of numeric nodes, measured: 32 stays.** Each number is normal around the one before, in chains of 10 and 40 steps, against
the closed form. The table has the largest error of the probability of being below an edge, for 40 steps:

| Chain | Question | 16 bins | 32 bins | 64 bins |
|---|---|---|---|---|
| `normal(X, 1)` | the last number, nothing observed | 0.0069 | 0.0029 | 0.0016 |
| | the last number, each one with a reading (median of 20 runs) | 0.0236 | 0.0070 | 0.0018 |
| `normal(0.8 * X, 0.6)` | nothing observed | 0.0014 | 0.0007 | 0.0004 |
| | with readings | 0.0047 | 0.0013 | 0.0009 |
| `normal(X, 0.1)`, small steps | nothing observed | 0.0073 | 0.0059 | 0.0035 |
| | with readings | 0.0416 | 0.0186 | 0.0057 |
| Largest table | | 256 cells | 1,024 | 4,096 |

- **A single run can be much worse than the median.** In 11 of the 120 runs with readings and 32 bins, the answer had a `wideBin`, and
  the average was up to 12 standard deviations off. In the other 109, without that warning, it was at most about 0.25 standard
  deviations off, and a probability at most 0.19. The two worst of these, 0.19 and 0.11, are both in the chain with small steps, after
  only 10 steps.
- **64 bins don't cure that:** 4 of 120 runs still had a wide bin, with the average up to 10 standard deviations off. The bins are placed
  before the evidence, so readings far from what was expected fall into the outermost one.
- **What 64 as the default would cost:** a number with three numeric parents would be over the table limit below, and every number over
  the actions' limit of 50 states. Whoever needs more bins for one node can ask for them.

The program, the runs and how to repeat them are in
[`numeric-chains/`](https://github.com/UnBBayes/unbbayes/tree/main/docs/research/performance/numeric-chains).

**`bins { … }` has only the edges its author wrote.** An outer bin without an end is written
`-inf..13` or `41..inf`. Nothing is known inside such a bin, so it can't be split and gets no
automatic edges. A child that compares the node with a constant that isn't one of those edges is **refused**, and the
message lists the edges. For the same reason, the first release also refuses a child that uses the node's value in a
formula or a link, because that needs a mean inside each bin.

Tables grow with the product of the bin counts, so #2803 needs a table budget in Core. (The existing one,
`SSBNTableBudget`, belongs to MEBN.) A table over budget is refused with its size. The bin count is never reduced silently.

**The limit is 2^22 cells (4,194,304) for one table,** about 16 MB. The system property
`unbbayes.numeric.maxTableCells` changes it. It says nothing about the whole network: the junction tree multiplies tables
that share parents, so a network can be too large to compile although each of its tables is under the limit.

**Nothing recalculates a table by itself.** Whoever changes a distribution, an arc, a parent's states or a table further up
calls `NumericEdit`, which brings everything up to date as one step with undo. If something can't be calculated, nothing
changes. The language names parents, so a renamed parent or state is also renamed in its children's distributions.

**The actions do this in the same undo step as the change,** wherever they run: `NetworkSession.record` calls it for every
edit that a table can depend on. They refuse what would contradict a distribution: writing numbers into a calculated table,
editing the states of a number (they're its bins), and removing a parent that a distribution uses. If a bin with evidence is
gone afterwards, the evidence is removed and the result says so.

**A child's hand-written table holds the bins of its numeric parents.** Automatic edges then stay where they are, also when
a change further up would now put them elsewhere, or would give a whole number more or fewer of them. A change that needs
an edge that isn't there, or asks for another number of bins, is refused, and the message names the child. Only a table that differs from one bin to
another does this. One that is the same for all of them, as after a new arc, is resized with the bins, in the same undo step.

**A decision or a utility node can't have a numeric parent yet.** The best choice would change at the edge of a bin and not
where it should. It is refused: a node with states goes between them. A decision *above* a number works.

**A bin's name is its state's name:** `3.5..7` for the real numbers from 3.5 to below 7, `-inf..3.5` for an open tail,
`4..6` for the whole numbers 4, 5 and 6, and `4` for 4 alone.

### The answer

One shape for discrete, numeric and interval answers (#1335):

| Field | Meaning |
|---|---|
| `point` | The probability of each state or bin |
| `label` | `exact` or `approximate`: is the point the model's answer? |
| `method` | `junction-tree`, `bins`; later `linear-gaussian`, `sampling` |
| `edges`, `bins` | Numeric nodes: the edges used and their number |
| `lower`, `upper` | Present only when an interval was computed |
| `width_source` | Why there is a width: `table-ranges` today; `bins` and `sampling` are reserved |
| `interval_method` | `exact` or `outer`, as [interval answers](interval-answers.md) define them |

`label` and `interval_method` answer different questions, so they stay separate fields. Interval answers refuse
continuous nodes, and in the first release every network with a numeric node. A later one can lift that where the label would
be `exact`. An interval on top of an approximate point would look like a guarantee it isn't.

### In a file

The bins are the node's ordinary states and the table is its ordinary table, so a version that knows nothing of numeric nodes
opens the file. The numeric part is text, one attribute each:

| Attribute | On | Holds |
|---|---|---|
| `UnBBayes_Distribution` | every node with a calculated table | the distribution, in this language |
| `UnBBayes_Number_Type` | numeric nodes | `Real`, `Int` or either with a range |
| `UnBBayes_Number_Unit` | numeric nodes, if there is one | the unit |
| `UnBBayes_Number_Bins` | numeric nodes | how many bins were asked for |
| `UnBBayes_Number_Own_Edges` | numeric nodes, if there are any | the edges that the user asked for |
| `UnBBayes_Number_Edges` | numeric nodes | the edges in use; `:threshold` or `:user` after one that isn't automatic |

- **`.net`:** quoted attributes of the node. Older readers skip an attribute that they don't know (checked with 4.50.0 and 4.52.0).
- **XMLBIF:** the same names in one comment, `UnBBayes_Numeric_Nodes`, as JSON. Older readers refuse an unknown element, but skip a
  comment.
- **`.dne`:** refuses the network, unless the caller says that the states are enough.

**When a file is opened,** every table is calculated and compared with the file's. If they agree within 1e-6, the file's own numbers
and edges stay, so that saving again changes nothing, also on another computer. Otherwise the calculated table counts, with a
warning. A distribution that can't be read is left out, with those that use its node as a number, and a warning names each.
So does a warning for each name in the XMLBIF note that no node has, such as a node that was renamed outside UnBBayes.

### What Core must provide

This is the contract for #2803. Class names are Core's choice, but no new class starts with `Continuous`, so that nobody
confuses it with the old one.

- [ ] A numeric type (real or integer, range, unit) and edges with their origin, on a node that every discrete engine
      still accepts.
- [ ] The five functions of a family, for the first families in the table.
- [ ] `bernoulli` and `categorical`, with `logistic`, `probit` and `softmax`, for a discrete child of a numeric parent.
- [ ] Parameters as expression trees over parents. Core owns the small numeric expression evaluator, and MEBN reuses it.
- [ ] A small parser for Part A's forms, in exactly [Part B's syntax](#grammar): numeric expressions, `case`, the families
      and the links. MEBN's parser calls it, so each form has one parser. A file holds the distribution as this text.
- [ ] Parents in a plain network, which have no arguments, are written as a bare name: `0.5 * Load`. A name that isn't
      simple goes in back-quotes: `` `Oil temperature` ``. A discrete parent is compared with a state: `IsFaulty = true`.
- [ ] Point, range and bin evidence. Point evidence is a scaled density, and the refusals above name their reason.
- [ ] The total-weight check above, for every query with point evidence and for no other: the total in
      double precision or as a logarithm, and the second calculation in double precision.
- [ ] Point evidence never changes a stored table. Test: the tables are identical after setting and clearing it, and in a
      file saved while it is set.
- [ ] A change that would move the edges under a child's hand-written table is refused, naming the child.
- [ ] A size check of its own, before a table is built. Today's budget (`SSBNTableBudget`) is MEBN's, not Core's.
- [ ] The exact-or-approximate rule above, as one function that every surface calls.
- [ ] Files: the bins are saved as ordinary states and the numeric part as extra attributes, so an older UnBBayes
      opens the network as a discrete one. The documentation says that saving it there **loses the numeric part**. The
      released versions can't be changed to prevent that.
- [ ] Tests against 2B's closed-form networks, including the threshold and the point-evidence cases, and these, each
      against a closed form or direct integration:
    - an observed logistic child: labelled **approximate**;
    - a numeric parent read by a threshold: labelled **exact**;
    - a logistic child that can't affect the answer: labelled **exact**;
    - a range that ends inside a bin, above a threshold: labelled **exact**;
    - point evidence far in a tail: an answer, not zeros;
    - two observed nodes with the same parent that disagree strongly: the right answer;
    - two that disagree strongly and have different parents: the right answer or "too extreme to compute", never zeros;
    - a case just above the limit: the right answer;
    - several steps that are each above the limit, with a total below it: the right answer;
    - 240 ordinary readings along a chain, which take the total below the limit: the right answer.

**The old classes.** `ContinuousNode` stays readable. Its converter to a numeric node isn't in #2803; it gets its own later
issue. The claim in #2595 is confirmed,
with one correction: the empty `propagate()` is in `GaussianMixture`, not in `ContinuousNode`. It holds only a "to do"
comment, so evidence has no effect there.

---

## Part B. The language

### By example

```lpd
lpd2
// StarTrek: danger from other ships. st, s, t are the MFrag's variables.
let n = count { st : OperatorSpecies(st) = Cardassian and HarmPotential(st, t) };
let un = 0.90 + min(0.10, 0.025 * n);
case {
  n >= 1 -> { Un: un, Hi: (1 - un) * 0.8, Medium: (1 - un) * 0.2, Low: 0 };
  any { st : HarmPotential(st, t) } -> { Un: 0.1, Hi: 0.2, rest };
  else -> { Low: 1 }
}
```

```lpd
lpd2
// Independent causes: one number per cause, and a leak.
noisy_or {
  leak: 0.001,
  for sen where Monitors(sen, b) : Triggered(sen) -> 0.30,
  for p : In(p, b) and Smokes(p) -> 0.05
}
```

### The rules behind the syntax

- **Sets, then aggregates.** A group of parents reaches the child only through an aggregate. The list is closed:
  `any`, `all`, `count`, `sum`, `mean`, `min`, `max`, `mode`.
- **`{ variables where D : C }`.** `where` says which instances are considered, and `:` says what is asked of them.
  `all` needs the difference: `all { st where IsClose(st) : Friendly(st) }`. A set ranges over
  the instances for which **every parent it names is in the network**. A set that names no parent, as in `any { st }`,
  ranges over the instances that have some parent.
- **`all` over nothing is true, and `any` over nothing is false,** as in logic. So `all { x : C }` always equals
  `not any { x : not C }`, and rewriting one as the other never changes a script. Today's `if all` is false over nothing,
  so the translator adds a test.
- **An `all` that had nothing to check is reported.** "All nearby ships are friendly, so it's safe" is also true with no
  ship nearby. The compile report names the node and the instance, and the guide shows the safer form beside `all`:
  `any { st } and all { st : Friendly(st) }`. There is no report where such an `any` over nothing already makes the whole
  `and` false.
- **The other aggregates over nothing.** `count` and `sum` are 0. `mean`, `min`, `max` and `mode` have no answer, so they
  are errors unless the script guards the case, for example with `count { … } >= 1`.
- **A condition outside a set needs its parents too.** If a parent that it names outside a set isn't in the network, the condition
  doesn't hold, also with `not` or `or`, and the compile report has a warning. In `case`, the next arm is tried. In `noisy_or` and
  `noisy_max`, that cause doesn't count. To let one side of an `or` decide alone, write two arms.
- **A number that needs such a parent is an error only where it's used:** in a `let`, a probability or a formula of an arm that can be
  reached. So a condition on the parent protects the arm behind it.
- **`case` is total.** The first true guard wins, and `else` is required.
- **Rows add up.** A state left out has probability 0, and the row must sum to 1 within 1e-6. `rest` gives the remainder
  to the states left out, in equal shares. `normalize { … }` rescales a row. Nothing else changes a number the author
  wrote.
- **Parents are always written with their arguments** in a MEBN script, so a reader can see which instance is meant. A
  plain network has no instances, so there a parent is a bare name.
- **`~` or `=`.** `X ~ …` gives a distribution. `X = …` says that the value is determined. The checker verifies that every
  branch is a single state, or a number or formula for a numeric node: `X = 2 * W`.
- **`X = 2 * W` is in the language, but #2803 refuses it,** with the reason: a value fixed by its parents has no density. The
  message suggests writing the formula in the child that uses it, or giving `X` a small standard deviation.
- **Types.** Boolean, a list of states, an entity type, `Real`, `Int`. The checker rejects unknown states ([except entities](#entities-the-model-doesnt-have-yet)), comparisons
  between different types, and branches that aren't distributions. A Boolean node keeps the states its model declares,
  so `absurd` is there when the model has it.

### Entities the model doesn't have yet

A script may name an entity, as in `Location(s) = L1`, before the knowledge base that has `L1` is loaded. So the checker warns
while the script is written, and the decision comes when the network is built. The order of loading then doesn't matter.

An entity counts as **there** if, when the network is built, the model or its knowledge base has it, or it comes with the
question or in a finding. In the table, `Location` is a parent whose type is the entity type `Place`, and `L1` isn't there.

| In the script | While writing | When the network is built |
|---|---|---|
| `Location(s) = L1` | a warning, with a similar name if there is one | false, and the compile report has a warning |
| `Location(s) != L1` | the same warning | true, and the same warning |
| `Location(s) = L1 or Location(s) = L2` | the same warning | only `L2` counts, and the same warning |
| A row that gives `L1` a probability, or a branch that is `L1` itself | the same warning | the question stops with an error |
| `Location(s) = M1`, where `M1` is an entity of another type, a node or an MFrag | an error that says what `M1` is | the same error |

- **`!=` and `not` agree:** `Location(s) != L1` gives the same as `not Location(s) = L1`.
- **This is about the entity, not the parent.** In a set, an instance whose `Location` isn't in the network is left out, as
  [the rules](#the-rules-behind-the-syntax) say, whether or not `L1` is there.
- **A row always stops the question,** also if the probability is 0, and also in an arm that no case reaches. Otherwise the same
  script would work or stop depending on the evidence. The message names the node, the entity, its type and the line.
- **Why a condition may go on and a row may not:** no ship can be at a place that doesn't exist, so the condition has an answer. A
  row would give probability to a state that doesn't exist, and leaving it out would change the author's numbers (D6).
- **Types that can't grow stay strict.** A wrong name for a Boolean or for a list of states is an error at once.
- **The cost:** a misspelled entity in a condition is only a warning, so the warning must be easy to see and suggest the right
  name.

### Grammar

`{ … }` is repetition and `[ … ]` is optional. Quoted text is literal. White space and `//` comments are free.

```text
script    = "lpd2" body
body      = { let } dist
let       = "let" name "=" expr ";"
dist      = case | row | "normalize" row | noisy | bins | family | state
          | expr                                              (only after "=" on a numeric node)
case      = "case" "{" arm { ";" arm } [ ";" ] "}"          (the last arm is "else")
arm       = ( cond | "else" ) "->" body
row       = "{" entry { "," entry } "}"
entry     = state ":" expr | "rest"
noisy     = "noisy_or"  "{" "leak" ":" expr { "," cause } "}"
          | "noisy_max" "{" "leak" ":" row  { "," cause } "}"
cause     = [ "for" vars [ "where" cond ] ":" ] cond "->" ( expr | row )
bins      = "bins" "{" range ":" expr { "," range ":" expr } "}"
family    = name "(" [ arg { "," arg } ] ")"                (a named distribution)
arg       = [ name ":" ] ( expr | family | list )
list      = "[" expr { "," expr } "]"

cond      = and { "or" and }
and       = not { "and" not }
not       = "not" not | "(" cond ")" | "true" | "false" | quantified | compare | parent
quantified = ( "any" | "all" ) condset
compare   = expr ( "=" | "!=" | "<" | "<=" | ">" | ">=" ) expr
condset   = "{" vars [ "where" cond ] [ ":" cond ] "}"
valueset  = "{" vars [ "where" cond ] ":" expr "}"
vars      = var { "," var }
var       = name [ "in" type ]

expr      = term { ( "+" | "-" ) term }
term      = unary { ( "*" | "/" ) unary }
unary     = [ "-" | "+" ] atom
atom      = number | "(" expr ")" | aggregate | parent | call | "parent_count" | name
aggregate = "count" condset | ( "sum" | "mean" | "min" | "max" | "mode" ) valueset
call      = function "(" expr { "," expr } ")"               (min max abs exp log sqrt logistic probit softmax)
parent    = name "(" [ name { "," name } ] ")"
range     = signed ".." signed
signed    = [ "-" ] ( number | "inf" )
name      = letter { letter | digit | "_" } | "`" any text "`"
```

- **Names.** Keywords are lower case. A letter is `a` to `z` or `A` to `Z`. Back-quotes allow any name, so a state called
  `rest` or `1.5 L` still works. A name with an accent needs them too, and has an error message of its own that says so.
- **Reserved words.** `let`, `case`, `else`, `normalize`, `rest`, `noisy_or`, `noisy_max`, `for`, `where`, `in`, `bins`,
  `any`, `all`, `and`, `or`, `not`, `true`, `false` and `parent_count` need back-quotes when they are names. The states
  `true` and `false` don't.
- **Numbers have no exponent.** Write `0.00001`, not `1e-5`.
- **An open end.** The limits of `truncate` can be `inf` and `-inf`, as in `truncate(normal(85, 10), 0, inf)`. Nowhere else is `inf` a number.
- **Aggregate names aren't reserved.** `count`, `sum`, `mean`, `min`, `max` and `mode` are special only before `{`. So
  `normal(mean: 85, …)`, `min(a, b)` and a node called `count` all work.
- **Two notes for the parser.** After `(`, the text may be a condition or an expression, as in `(a or b)` and
  `(n + 1) * 2 > 4`, so the parser must look past the closing parenthesis to decide. And `0..200` is a range: the lexer must
  not read `0.` as a number there.
- **A lone name after `=`** can be a state or a formula. The node's declared type decides.
- **Which name is which.** `parent`, `call` and `family` look alike. The checker resolves them by name: first the
  model's nodes, then the built-in list. A model node that shares a built-in's name wins, with a warning.
  A bare name compared with a discrete parent is read as that parent's state.
- **Variables.** Outside a set, only the node's own arguments can be used: another variable can stand for several
  entities. The arguments of a parent are variables, never entities.
  Where a parent has one of the node's own arguments, a script can't write another of them: for a parent `Near(x, y)` of
  a node with the arguments `x` and `y`, `Near(y, x)` is an error.

### The text format for models (#1213)

A model file declares types and fragments. A node's body is the `body` rule above, so there is one parser.

```text
model     = "mebn2" name { typedecl | entity | mfrag | finding }
typedecl  = "type" name [ "=" "{" state { "," state } "}" ] ";"
entity    = "entity" name { "," name } ":" type ";"
mfrag     = "mfrag" name "{" { vardecl | context | input | resident } "}"
vardecl   = "vars" name ":" type { "," name ":" type } ";"
context   = "context" formula ";"
input     = "input" parent { "," parent } ";"
resident  = "resident" parent ":" type ( "~" | "=" ) body [ "default" body ] ";"
type      = "Boolean" | name | "{" state { "," state } "}"
          | ( "Real" | "Int" ) [ "[" range "]" ] [ "unit" string ] [ "edges" list ]
finding   = "finding" parent "=" ( state | signed ) ";"
formula   = cond, plus "implies", "iff", "exists" var ":" formula and "forall" var ":" formula
```

```lpd
mebn2 Machines
type Machine;
type Load_level = { light, heavy };
entity m1, m2: Machine;
mfrag Heat {
  vars m: Machine;
  resident IsFaulty(m): Boolean ~ { true: 0.02, false: 0.98 };
  resident Load(m): Real[0..100] unit "%" ~ uniform(0, 100);
  resident Temperature(m): Real[0..200] unit "C" ~ case {
    IsFaulty(m) -> truncate(normal(mean: 85, sd: 10), 0, 200);
    else -> truncate(normal(mean: 60 + 0.5 * Load(m), sd: 5), 0, 200)
  };
  resident Alarm(m): { off, on } = case { Temperature(m) < 90 -> off; else -> on };
}
finding IsFaulty(m2) = false;
```

- **`default`** is the distribution used when the context isn't met. The learner's exporter sets it on purpose (#2174),
  so the format must carry it.
- **Left to #1213:** layout positions, links to OWL properties, and comments that survive a round trip.
- **PR-OWL 2** keeps storing the script as a string. A numeric node declares an OWL datatype (`xsd:double` or
  `xsd:integer`) with `minInclusive` and `maxInclusive` for its range. Bin edges are an annotation. Today's reader
  accepts only Boolean datatypes, so this needs reader work (#2595).

### What today's scripts really mean

Read in `Compiler.java` on main (`8b1e2d88d`). The translator has to reproduce each of these.

| Behaviour today | In LPD 2 |
|---|---|
| `if all` over no instance is **false** | `any { x : C } and all { x : C }`: if there is an instance and `C` holds for all, it holds for one |
| A parent counts for a clause if **any one** of its variables is in the clause's list | One alternative per matching parent, joined by `or` |
| A name matches no parent through the clause's variables | Only that comparison is `false`, with a warning. So `~` makes it true |
| A name does match, but it is written with arguments that have none of the clause's variables | The whole clause is `false`, with a warning |
| A named parent has **no instance in this network** | Only that comparison is false, and the rest still decides. LPD 2 differs on purpose: see below |
| `CARDINALITY(x)` counts the matches of the nearest enclosing clause over `x`, and is **0** if there is none | `let n = count { … }` on that clause's condition, or 0 |
| `CARDINALITY()` is the number of parents | `parent_count` |
| Undeclared states share what is left, equally | `rest` |
| The filled table is normalised | `normalize { … }`, unless the row is known to sum to 1, as `{ A: n / 10, B: 1 - n / 10 }` is |
| A state may use another state's value: `Low = 1 - Un` | `let`, in dependency order |

**The second row changes the meaning of a shipped example.** LahoreBombing's `LocationConstraint` says a person can't be
in two places:

```text
if any agt.loc1 have ( AgentAt = true ) [ if any agt.loc2 have ( AgentAt = true ) [ impossible = .99999, …
```

Both parents, `AgentAt(agt, loc1)` and `AgentAt(agt, loc2)`, contain `agt`, so each clause matches either one. We
checked by running it with each place at probability 0.5. The engine gives P(impossible) = 0.75 ("either place"), while
"both places" would give 0.25. The translator keeps 0.75 and warns. Correcting the example is a separate decision.

**The last row is where LPD 2 breaks with today.** Take `if any st have ( ~ CloakMode = true )` in a zone with no ship. The
engine drops `CloakMode`, and its negation is true, so the clause **holds although there is no ship**. If one ship had
the parent and another didn't, the second would be left out instead: the meaning changes with the data. In LPD 2 the set
is empty, so `any` is false. No golden table of a shipped model depends on this.

### Translating old scripts

1. **Parse** the old script into the syntax tree (#2602).
2. **Resolve** each parent written without arguments, using the MFrag's inputs, and bind each `CARDINALITY`.
3. **Rewrite** with the table above and print it as LPD 2.
4. **Compare.** Both scripts must give the same table, within 1e-6, for the model's own queries. (Tables are `float`, so
   a stricter limit would only measure rounding.)

**The translator also warns when a script *can* change,** even if step 4 finds no difference, because the user's next
network may be the one with a missing parent. The test needs only the script: a condition can change only if it has a
`~`, or an `|` between different parents (or different inputs of one parent). In the comparison below, every script that
differed is flagged by this test. It flags 15 of the repository's 245 valid scripts.

**Nothing is translated behind the user's back.** A script without the `lpd2` marker keeps its current meaning. **The old
front end stays through every minor release,** because scripts are a file format. It can go only in a major release, after
the notice period in [versioning](versioning.md). If a script fails step 4, it stays as it is and the
report names it.

**The test set** must be wider than today's golden tables. We matched tables to nodes by name:

- The stored tables exercise **173 of the 190** distinct scripts in the golden cases. **13 of the 56** cases store no
  table.
- The repository's model files hold **249** distinct scripts in all. The others belong to models that no golden case
  loads.

So the set needs additions. #2602 has started them, with script-level tables (#2865):

- [x] The learner's exported scripts, including #2174's count nodes. They must translate without a warning.
- [x] One small case per row of the table above, including a named parent with no instance.
- [x] Rare shapes: `Parent(x,y) = Parent(v,w)`, a condition on a variable (`x = a`), `CARDINALITY` after `if all`.

**What is built (#3164).** `Lpd2Translator` does steps 1 to 3 for one script. `LpdTranslation` does step 4 for a model and its
questions, and `HeadlessMebnCli --to-lpd2` runs it and saves the translation in a new file. Five details:

- **A condition outside a set.** If the clause's parents have only the node's own variables, no set is needed: `Alert(s)`. LPD 2
  takes such a condition as false when a parent isn't in the network, so the warning's test covers it too.
- **A name that isn't an entity of the model now** makes an old script invalid: it doesn't compile. So it isn't translated, and the
  report gives the compiler's message. `LpdTranslation` and the command line translate with the entities of the knowledge base file
  and of the call on the model.
- **The scripts of the repository.** All 226 valid scripts in the 77 model files that the MEBN plug-in reads translate, and 10 of them get
  the warning. A test checks this. In the PR-OWL 2 files we ran it once by hand: 63 of 64 scripts translate, and 6 get the warning.
  The other one is the table of a utility node, `UtilitySea`, whose numbers add up to 0.
- **What isn't translated:** a plug-in's function, text between quotes, a state that gets two values, `UNIFORM()` for a node
  whose states are entities, unless each entry of the row has it (the script would keep today's number of entities), and a
  condition whose names can be read in more than 64 ways.
- **Comments.** The old language has none: `//` is an error in it. LPD 2 has them, and `Lpd2Formatter.format(String)` keeps them.

**A first check.** We wrote a throw-away translator and an evaluator that reads only the translated text. A patched copy
of today's compiler recorded each ground node and its table, and we compared the two. Tables with more than 3,000
columns were compared on 3,000 random ones.

| Set | Tables | Equal |
|---|---|---|
| The golden cases (179 scripts) | 2,423 | all |
| #2865's script cases and 21 more like them | 39 | all |
| 17 probe scripts on StarTrek's `ZoneMD`, for names without a matching parent | 1,326 | 918; all 1,326 with today's rule for missing parents |

- **The worst difference among equal tables is 6e-8,** which is `float` rounding.
- **All 408 differences** are in networks where a named parent has no instance.
- **The golden cases alone aren't enough.** We broke the translator's rules one at a time. The golden tables missed the
  rules for `all` over nothing, `CARDINALITY()`, `rest`, and names that don't match; the other two sets caught them.
- **The grammar** has a place for 245 of the repository's 249 scripts. The other four aren't valid today either: one is
  empty, and three have no final `else`.
- **Not covered:** scripts of models that no golden case loads were translated and parsed, but their tables weren't
  compared. The evaluator is a prototype, so #2602's own comparison is still needed.

### Counting, and #2174's count nodes

The learner's exporter already writes a small count by hand. A **hub count** node has the states `zero`, `one` and
`many`, and several features share it. LPD 2 writes the same thing as `count`, and the compiler chooses the cap:

- **The cap** is the smallest number beyond which the result can't change. `n >= 2` needs 2. `min(0.10, 0.025 * n)`
  needs 4. #2174's `MIN(MAX(CARDINALITY(y) - 1; 0); 1)` needs 2. If no cap follows, the full count is kept.
- **Sharing.** Two nodes that count the same condition over the same instances use one chain, as two features share one
  hub count.
- **"All the others."** `count { y where y != x : C }` would need its own chain for each `x`. #2174 avoids that: it counts
  everyone, with the cap raised by one, and subtracts `x` itself. The compiler does the same.
- **Several parents per instance.** For `A(x) = a and B(x) = b`, a yes/no node per instance comes first, and the chain
  counts those.

An exported model keeps its hub count nodes. They are ordinary nodes and translate unchanged. Whether the compiler
builds chains is #2593's decision. Hand-written chains gave the same answers and removed the exponential table on three
models ([#1218](https://github.com/UnBBayes/unbbayes/issues/1218#issuecomment-8007444067)); deriving a chain from a script is
still to be shown. The language doesn't depend on it:
without chains, the same script fills a table.

### The compile report

Before the network is built, the compiler states for each node what it will do:

| Route | When | Size for N instances, k states |
|---|---|---|
| `table` | Anything without a better route | exponential in N |
| `chain` | `any`, `all`, `count` and the other aggregates over a bounded type (#2593) | at most (cap + 1)² · k per step, N steps |
| `noisy` | `noisy_or`, `noisy_max` | linear in N |
| `bins` | Numeric nodes, and children that read them | the product of the bin counts |
| `refused` | Over the table budget | the size it would have had |

```json
{ "node": "OR", "route": "table", "cells": "2 * 2^N",
  "reason": "chains are not enabled", "warnings": [] }
```

This is the noisy-MAX example `or.ubf`: 30 parents give 2^31 cells, which today's table budget refuses.

- **Before grounding,** `cells` is a formula in the number of instances. **After grounding,** the report adds the real
  number and the network's largest clique, because small tables can still join into a large clique.
- **No silent fallback.** A node that misses a better route says why, in `reason`.
- **Vacuous `all`.** After grounding, `warnings` lists each node instance where an `all` was true because there was
  nothing to check.
- **Instances left out.** `warnings` also lists each instance that a set left out because a parent it names isn't in the
  network, with that parent's name. For example, in `all { st : A(st) and B(st) }` a ship without `B` is left out, and
  the `all` can be true without it.
- **Short for any network** (#3786). Nodes with the same script line share one warning, which names the first ones and says how
  many more there are. Warnings about an entity that the model doesn't have come first.
- **Diagnostics** share the format: line, column, a stable code, a message and, where there is one, a fix. A check
  reports every error it finds, not just the first. The MCP server can return the same report, so an assistant can
  repair its own script. Two mistakes need especially clear messages, because they kept coming back in the authoring
  pilot (R6): a wrong instance name, and a missing final `else`.

### The syntax tree expected from #2602

#2602 builds the tree for today's grammar, and LPD 2 adds to it. Nodes are immutable, hold no evaluation state, and
carry their position in the text.

| Tree node | Today | LPD 2 adds |
|---|---|---|
| `Script`, `Let` | the script; a variable set before a nested `if` | the language marker |
| `Case(arms, otherwise)`, `Arm(guard, body)` | `if … else if … else`; a nested `if` is a `Case` inside an `Arm` | — |
| `Row(entries)` | `[ a = …, b = … ]`; undeclared states are **not** filled in by the parser | `rest`, `normalize` |
| `Quantified(kind, varset, generators, where, head)` | kinds `ANY` and `ALL`; `varset` as written, `generators` and `where` empty | generators, `where`, the other aggregates |
| `And`, `Or`, `Not`, `Compare(left, op, right)` | `op` is only `=` | the other operators |
| `ParentRef(name, args)` | `args` is null when written without arguments | always present |
| `VariableRef`, `StateLiteral`, `NumberLiteral` | as written | — |
| `Binary`, `Negate`, `Call(name, args)` | arithmetic, `MIN`, `MAX`, `UNIFORM`, plug-in functions | more functions |
| `StateValue(state)`, `Cardinality(varset)` | `1 - Un`; `CARDINALITY(st)` | not used: `let` and `count` replace them |
| `Family`, `Noisy`, `Bins` | — | new |

Three points matter most to #2602:

- `kind` is an open list, not a yes/no flag.
- The parser keeps what the author wrote. Resolving arguments and binding `CARDINALITY` are later steps.
- The checker and the evaluator read the tree and never change it.

---

## Key decisions

- **D1. One language for scripts, model files and numeric nodes.** Designing them apart gives several parsers for the
  same expressions.
- **D2. A numeric node is a discrete node with a type and a distribution.** Every engine and file reader works from the
  start, and exact linear-Gaussian inference can later read the distribution instead of the bins.
- **D3. Two labels, exact and approximate.** The bounded route was measured (#2603) and is too wide.
- **D4. Point evidence enters as a scaled density.** It is Bayes' rule, and it removes the error of rounding to a bin.
- **D5. LPD 2 is a new syntax with a marker, not an extension of the old one.** Old scripts carry hidden behaviour that
  new scripts shouldn't inherit.
- **D6. The author's numbers are never changed silently.** `rest`, `normalize` and `truncate` make each adjustment
  visible.
- **D7. A closed list of aggregates.** Each one can be compiled through a small running value.
- **D8. A set covers only instances whose named parents exist.** Today a missing parent is sometimes ignored and
  sometimes excludes the instance. The translator warns about every script that this can affect, and leaves
  a script as it is if its tables differ. The same holds for a condition outside a set.
- **D9. A missing entity is a warning in a condition and an error in a row,** decided when the network is built
  ([ruling on #2594](https://github.com/UnBBayes/unbbayes/issues/2594#issuecomment-8037792308)).

| Option for D5 | For | Against |
|---|---|---|
| **New syntax, marked (chosen)** | Clean meaning; old files are untouched | Two front ends until a major release |
| Extend today's grammar | No translator | Keeps every behaviour in the table above |
| Adopt an existing language (BLOG, ProbLog) | Known to some users | None covers MFrags, contexts and PR-OWL |

| Option for D2 | For | Against |
|---|---|---|
| **Discrete node plus numeric type (chosen)** | Reuses the engine, the files and the displays | A table to keep in step with the distribution |
| Extend the old `ContinuousNode` | Exists | The junction tree refuses it; Gaussian only; no evidence |
| A new node kind | Clean separation | Every engine, reader and editor needs a new case |

## Risks and open questions

- **Risk: the syntax suits us but not its authors.** The LLM authoring pilot (R6) has reported, and it isn't strong
  enough to choose between this syntax and today's. So the choice rests on this review, not on evidence about authors.
  The tree and Part A don't depend on it.
- **Risk: "approximate" is read as "wrong", or ignored.** The label goes with every answer on every surface, and 2B's
  measured errors belong in the documentation.
- **Risk: a translated table differs in a case no test covers.** Old scripts stay on the old front end unless their user
  converts them, and conversion compares the tables first.
- **Settled by the Uber TL on #2869:** an approximate answer carries a label and needs no `approx` keyword, because a keyword
  that nearly every script needs tells the reader nothing. The default is 32 bins.

## Plan

| Phase | Builds | Done when |
|---|---|---|
| Part A approved | #2803, then #2804 | The contract's checklist passes |
| Now | #2602: the syntax tree on today's grammar, and the wider test set | Golden tables unchanged |
| Part B approved | LPD 2's parser, checker, formatter and translator | Every test script translates and gives the same table |
| Next | Counting (#2594); chains if #2593's measurements support them; noisy-or; the compile report | Each has its own issue |
| Later | The text format's reader and writer (#1213); [numeric MEBN nodes](../research/design/mebn-numeric-nodes.md) (#2595); exact linear-Gaussian inference | Placed by the Uber TL and Rommel |

## Sources

- The first-order language ideas come from two internal surveys, whose cited papers haven't all been read directly.
  Nothing here is claimed as new.
- Lauritzen and Jensen's algorithm (2001) is named as the later exact method. Its details belong in that release's note.
- Measurements: [bounded discretization](../research/evaluation/bounded-discretization.md). Interval answers:
  [their design note](interval-answers.md).

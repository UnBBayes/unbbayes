# Numbers in a MEBN model

**Status:** In review — **Issue:** [#2595](https://github.com/UnBBayes/unbbayes/issues/2595) — **Updated:** 2026-12-26 —
**Owner:** MEBN team · implementer 1

**Context.** Core 4.53.0 has numeric nodes: a temperature, an age or an amount is a number, and Core splits it into steps to calculate
with it ([LPD 2 and numeric nodes](../../design/lpd2.md), Part A). A MEBN model can only have states. This note says how a MEBN
model gets numbers, in MEBN 1.26.0. MEBN Learning 0.5.0 ([#3398](https://github.com/UnBBayes/unbbayes/issues/3398)) needs them.

**In short**

- **MEBN calculates nothing itself.** It writes each node of the network in the language that Core reads. Steps, tables, evidence, averages
  and the label *exact* or *approximate* are Core's.
- **An observed number goes into the formulas as a number.** So 40 sensors with readings are no problem.
- **A number that is only compared, as in `Temperature(s) > 30`,** reaches the child through a small helper node. The answer is exact, and
  16 sensors without readings take milliseconds.
- **Only one case stays small:** a formula with the values of several numbers that nobody observed. Three fit, and four for a yes/no node
  if there is memory. With more, the question stops and the message says why.
- **A file with a number has a new version,** so an older MEBN refuses it and never reads it wrongly.

The example, used in the whole note:

```text
Season(r)       ~ { hot: 0.3, cold: 0.7 }
Temperature(s)  : Real[-50..150], °C       (s: a sensor, in the room r)
Room(r)         : Real, °C                 depends on the Temperature of all sensors in r
Alarm(r)        : true, false              depends on the same
```

## 1. The type and the file

**A resident node has one more kind of value,** *a number*, beside Boolean, a list of states and an entity type. It has:

| Part | Example | Needed? |
|---|---|---|
| Type, with the lowest and highest value | `Real[-50..150]`, `Int`, `Int[0..inf]` | yes; without limits, any number |
| Unit | `°C` | no |
| Number of steps | 24 | no; Core's 32 |
| Edges of its own | 25, 30 | no |

It is Core's `NumericType`, so MEBN and Core can't disagree about what a type means. Such a node has no states in the model. The steps belong
to the network of one question and are never saved.

**In `.ubf`,** the parts are lines of the node, with Core's names for them:

```text
Node=Temperature
Type=DomainResidentNode
...
Number_Type="Real[-50..150]"
Number_Unit="&#176;C"
Number_Bins=24
Number_Own_Edges="25, 30"
```

- **Numbers are in quotes and keep all their digits:** 12.000000000000002 comes back as the same number.
- **A letter outside ASCII is written as a code,** because a `.ubf` file has the encoding of the computer that saved it.
- **The table's script** stays where it is today, in the `.owl` file beside it.

**An older MEBN.** A model with a number is saved as version 0.05. We tried a file with that version in MEBN 1.25.0: it isn't
offered to the `.ubf` reader, and the reader refuses it with *File version is incompatible*. A model **without** a number is saved as version
0.04, exactly as today, so old and new versions can still exchange it.

**If somebody opens only the `.owl` file,** the type is missing. MEBN 1.26.0 then says that the node is a number and that the `.ubf` file has
its type.

**PR-OWL 2** can't hold a number yet. Before it saves, UnBBayes says which nodes would lose their type and offers to save `.ubf` instead. A
program that saves without a window gets an error.

## 2. What a script can say

The forms are those of [the language](../../design/lpd2.md): `normal`, `uniform`, `truncate`, `bins { … }` and `case`. A table that belongs to
a number, or that reads one, must be in the new language. The old one has no way to name a number, and says so.

```lpd
lpd2                                              // Temperature(s)
case { Season(r) = hot -> truncate(normal(mean: 30, sd: 4), -50, 150);
       else -> truncate(normal(mean: 22, sd: 5), -50, 150) }
```

```lpd
lpd2                                              // Room(r): a formula with values
normal(mean: mean { s : Temperature(s) }, sd: 2)
```

```lpd
lpd2                                              // Alarm(r): only comparisons
case { any { s : Temperature(s) > 30 } -> true; else -> false }
```

**It makes no difference whether the number is in the same MFrag or in another one.** In another one, it is an input node, as today. Nodes over
time work too: `normal(mean: Temperature(s, tprev), sd: 1)`.

**New in this release:** `bins`, the named distributions, and `sum`, `mean`, `min` and `max` over a set. They exist in the language, but
nothing calculates them yet. `mode` and `noisy_or` stay for later.

**Not in this release:**

- a number in a context node, such as *only sensors above 30*;
- a number that its parents fix, `X = 2 * W`: Core refuses it, and the message suggests what to write;
- a decision or a utility node that depends on a number: Core refuses it.

### Several parents of the same kind

A set is written out when the network is built: `mean { s : Temperature(s) }` becomes `(T1 + T2 + T3) / 3`. Three rules keep the tables
small.

**Rule 1: an observed number goes into the formula as a number.** With readings 24 and 25 and one sensor without a reading, `Room` gets
`normal((24 + 25 + T3) / 3, 2)`, and its only parent is `T3`. The observed sensors stay in the network with their own tables, so
their readings still say something about `Season`.

- *Why it is right:* once `T1` = 24 is known, `Room` depends on `T1` only through that value.
- *Why it is needed:* Core calculates all tables **before** it looks at the evidence. Ten sensors as parents would need 2 × 10^15 cells, also if
  all of them were observed.

**Rule 2: a number that is only compared gets a helper node.** `Alarm` needs to know only on which side of 30 each temperature is. So MEBN adds,
for each sensor without a reading, a node with two states, *below 30* and *30 or more*, and `Alarm` depends on those.

- The helper has one state for each range between the constants of that script: two constants give three states.
- The rest of the script then works as with ordinary states, with `any`, `all`, `count` and conditions on other nodes.
- 30 is an edge of the steps, so nothing is lost and the answer is **exact**.
- Helpers aren't shown, as those of counting chains aren't today.
- If the script also uses the *value* of that number, it gets no helper, because then the number is a parent anyway.

**Rule 3: a largest or smallest value compared with a constant is an *any* or an *all*.** `max { s : Temperature(s) } > 30` means the same as
`any { s : Temperature(s) > 30 }`, and `max { … } <= 30` the same as `all { s : Temperature(s) <= 30 }`. With `min` it is the other way round. As it
stands, it would be approximate: 0.0615 with two sensors, where 0.0579 is right. **Over an empty set** nothing changes: `max` over nothing is
still an error. The rule is used only if the members of the set don't depend on the state of another node.

**What is left** is a formula with the values of numbers that nobody observed. Its table is the product of all their steps:

| Unobserved numbers in one formula, 32 steps each | Table of a number | Table of a yes/no node |
|---|---|---|
| 1 | 1,024 | 64 |
| 2 | 32,768 | 2,048 |
| 3 | 1,048,576 | 65,536 |
| 4 | 33,554,432: refused | 2,097,152 |
| 5 | refused | 67,108,864: refused |

A chain of partial sums would be small, but each link would add an error of its own. That needs a measurement first, so it isn't in this release.

### When the context isn't known or doesn't hold

This works as for nodes with states:

- **The context doesn't hold:** the number has its default distribution, the last `else` of its script, also if that is `bins { … }`.
- **It isn't known whether a context node holds:** the distribution becomes a `case` over that node, with the default in the other arm.
- **It isn't known which entity a link points to,** such as the weather of a flight: the distribution becomes a `case` with one arm for
  each entity it can be. The answer is then the average over them, as today.

### Measured on Core 4.53.0

Hand-written networks in the form that MEBN would write, against the closed form. Steps: 32.

**Alarm if any of *n* sensors is above 30**, nothing observed, sensor *i* being `normal(20 + i, 5)` for *i* from 0:

| Sensors | Right | Numbers as parents | With helpers |
|---|---|---|---|
| 2 | 0.0578630 | 0.0578631, exact | 0.0578630, exact |
| 4 | 0.1814060 | 0.1814059, exact, 340 ms | 0.1814058, exact, 1 ms |
| 5 | 0.2756013 | refused: 67 million cells | 0.2756011, exact, 1 ms |
| 16 | 0.9999116 | not tried | 0.9999118, exact, 34 ms |

**Observed numbers in the formula.** All sensors have a reading, and so does a meter `normal(Room, 1)`. `Room` is normal around the mean
of the sensors, one degree higher in the hot season. The question is the probability of the hot season:

| Sensors | Right | Numbers as parents | Values in the formula |
|---|---|---|---|
| 1 | 0.23701 | 0.23694 | 0.23659 |
| 2 | 0.14830 | 0.14829, 92 ms | 0.14803, 2 ms |
| 3 | 0.11661 | 0.11661, 2.5 s | 0.11647, 2 ms |
| 10 | 0.97250 | refused | 0.97250, 3 ms |

- **All of the second table is *approximate*,** because the meter uses the value of `Room`. The two ways differ a little, because `Room` gets other
  steps.
- **A bad case stays bad.** With 40 sensors, the meter's reading was 5 standard deviations away from what they say. The average of `Room` came
  out as 33.4, and 29.3 is right. Core knows this case, *one step holds nearly everything*, and MEBN shows its warning
  ([section 5](#5-the-answer)).

## 3. Who chooses the steps

**Core does, each time a network is built.** The author of a model can say more, but needn't:

1. Every constant that a script compares the number with becomes an edge.
2. The node's own edges are added, if it has any.
3. Core adds edges up to the number of steps, 32 or the node's own, with equal probability before the evidence.

- **`bins { … }` has only the edges that its author wrote.** Core refuses a comparison with a number between them.
- **The same question on the same data always gets the same steps.** Other data can give other steps, so an *approximate* answer can change in
  its last digits for that reason too. An *exact* one can't.

**The table above is Core's limit.** MEBN's own can be lower: 1,048,576 cells on a computer with little memory.

**When a table is too large,** the question stops before anything is calculated. MEBN counts the cells from the sets and never takes fewer steps by itself.
Both limits hold, MEBN's (`unbbayes.mebn.maxTableCells`) and Core's (4,194,304 cells). The message names what can help:

> **Room(R1) can't be calculated.** Its formula uses the value of 4 temperatures that nobody observed: S3, S4, S7 and S9. With 32 steps each, its table
> would have 33,554,432 cells, and the limit is 4,194,304. What helps: observe one of them, or give Temperature 16 steps.

It offers a number of steps only if that number is enough. The compile report has the route `bins` for these nodes, as the language's design says.

## 4. Findings

**A finding is one number,** in the node's unit: 28.4. A finding with two ends, *from 80 to 92*, comes later: such a number isn't known, so the step that
leaves out nodes without influence would need a rule of its own.

**In the window,** the list of values becomes a field for a number, with the unit beside it. It follows Core's rules for a decimal comma or point. A
number that the type doesn't have is refused at once: *Temperature goes from -50 to 150 °C.*

**In a `.plm` file,** it is a plain number, and the node's function has the range `NUMBER`:

```text
(DEFFUNCTION TEMPERATURE ((?ARG_0 SENSOR_LABEL) (?RANGE NUMBER)))
(ASSERT (= (TEMPERATURE S1) 28.4))
```

We tried this with PowerLoom:

- 28.4, -3, 30 and 12.000000000000002 come back as they were written. 0.00001234567890123 comes back as `1.234567890123E-5`, which is the same number.
- `INTEGER` as the range accepts 7.5 without a word. So MEBN checks the type itself, and uses `NUMBER` for whole numbers too.

**When a file is loaded,** a line whose value isn't a number, or is outside the limits, is left out and listed with its reason, as other lines are today.

**An uncertain finding** (probabilities for each state) can't be given to a number, as in Core. The message suggests a node for the reading, such as
`normal(mean: Temperature(s), sd: 1)`. In this release it is also refused for a node with states if the network has a number.

**For programs,** `HeadlessMebn.Finding` takes the number as its text, `28.4`.

## 5. The answer

**All of it is Core's:** `NumericEvidence` calculates, `AnswerPrecision` gives the label, and `NumericSummary` the average and the ends of *9 of 10*.

| | In the window | In `HeadlessMebn.Answer` |
|---|---|---|
| The belief | Core's curve and panel | the steps, with their probabilities |
| Average, *9 of 10*, chance of a value or more | Core's panel | `average`, `nineOfTen` |
| Exact or approximate | ≈ and the reason | `label`, `labelReason` |
| One step holds nearly everything | Core's warning | `wideStep` |

- **Nodes with states have the label too,** in a network with a number.
- **The field is called `label`,** because `Answer` already has a `precision`, which says `float` or `double`.
- **For `bins { … }`,** there is no average and no *9 of 10*, as in Core.
- **A network without a number** is calculated as today, and its answers have no new fields.
- **A reason names the node as the model does:** *Reading(M1) uses the value of Room(R1)*. It never names a helper.

**An observed number is fixed in the network window.** Its value is already in the formulas of its children, so it can't be cleared or changed there. The panel
says so: *28.4 °C, from the findings of the model. To change it, change the finding and ask again.* Other nodes can be observed there as today.

**Only the usual way of building a network knows numbers.** The other algorithms, and sampling, refuse a model with a number and name the node.

## 6. What MEBN Learning 0.5.0 needs

Agreed with MEBN Learning · implementer 1
([answer on #2595](https://github.com/UnBBayes/unbbayes/issues/2595#issuecomment-8099589706)).

**A column of numbers becomes two nodes:** the number, with the learned table as `bins`, and its group, with the learner's names as states.

```lpd
lpd2                                              // Age(p): Int, learned
case { Works(p) = true -> bins { -inf..13: 0.2, 13..41: 0.5, 41..inf: 0.3 };
       else -> bins { -inf..13: 0.6, 13..41: 0.3, 41..inf: 0.1 } }
```

```lpd
lpd2                                              // Age_group(p)
case { Age(p) < 13 -> up_to_12; Age(p) < 41 -> above_12_up_to_40; else -> above_40 }
```

All other tables read `Age_group` and stay as they are learned, in the old language too. Counting chains keep working for them. We tried such a pair on
Core: the groups have the right probabilities, the label is *exact*, and a finding of 12 counts for the lower group.

| The learner needs | Answer |
|---|---|
| `Int` or `Real` without limits; the next double above a cut as an edge | yes; section 1 |
| A finding on the group, when only that is known | yes, it is an ordinary node |
| A parent in a linked row | yes, through an input node |
| A link without a finding | yes, the average over all rows it could point to |
| The last `else` as the default, also with `bins` | yes |
| Probabilities with 9 decimals that don't add up to the last bit | yes; Core allows a difference of 0.000001 |
| Models without numbers saved as before, for the frozen studies | yes, version 0.04 |

So the learned table goes on the **number**, and the group follows from it. The other direction, the table on the group and the number inside it, gives the same
probabilities. We prefer the first, because someone who opens the model finds what was learned where they look for it. *The Research lead decides this in the
review.*

## 7. The parts, and their order

No part merges before Core 4.53.0 is on Maven Central.

| Part | What | After | Done when |
|---|---|---|---|
| **A** | Core 4.53.0 as the minimum, with the update of `NewProbabilitiesTest`. The type of a node, `.ubf` 0.05, the PR-OWL 2 notice. A question to a model with a number says that it can't be answered yet | #3946, which changes the same reader | Files open again with the same numbers; a model without numbers is saved byte for byte as before |
| **B** | The language: the checker knows numbers, distributions, `bins` and the sets | A | Every form of section 2 is accepted or refused with its message |
| **C** | The network and the answer without a window: the three rules, contexts, the size check, labels | B | The tables of this note come out of real models; the comparison below passes |
| **D** | Findings: `.plm`, the list of problems, the knowledge base | A, #3498 and #3264, which change the same code | A file with numbers is saved and loaded without a change |
| **E** | The window: the type, the finding, the answer | C, D | The Product designer has approved it |
| **F** | A guide page, a tutorial step and an example, in English and Portuguese | E | They are on `main` |

- **B and D can be built at the same time.** MEBN Learning can start with C and D; it doesn't need E.
- **The main test of C** builds random small models, writes each one's network a second time with **all** numbers as parents, and compares. Exact answers must
  agree within 0.000001. This tests the three rules and not only the examples.

## Decisions

- **D1. MEBN writes Core's language and has no numbers of its own.** One place decides about steps, evidence and labels.
- **D2. Observed numbers go into the formulas.** Otherwise a few sensors with readings are too many.
- **D3. Comparisons go through helper nodes.** They stay exact and keep the table small.
- **D4. A new file version, only for models with a number.** An older MEBN refuses such a file and doesn't guess.
- **D5. Too large is an error with a way out,** never fewer steps without a word.
- **D6. The first version takes a number as a finding, not a range.**

| Option for D2 | For | Against |
|---|---|---|
| **The value in the formula (chosen)** | Any number of readings; fast | The value is fixed in the network window |
| Numbers as parents, always | The window can clear the evidence | 4 sensors are too many, also with readings |
| As parents if the table fits, else the value | Both | Two ways that differ in the last digits, so one more reading could change how the others are calculated |

## Questions for the reviews

**For the Research lead**

1. Rule 1: is it enough that the number is observed at a value? For `bins { … }` too, where the value counts as its step but a child's condition uses the
   value itself?
2. Rule 2: does the label stay right when the helper stands between the number and its child?
3. Rule 3: do you agree with the condition on the set?
4. Section 6: should the learned table be on the number or on the group?

**For the Uber TL**

1. The current editor gets fixes only, and the new one comes with MEBN 2.0. I propose the smallest thing that works in the current one: the choice *A number*
   with limits, unit and steps where the states are, and the table as text, which is there already. Is that right?
2. May D6 wait for a later release?

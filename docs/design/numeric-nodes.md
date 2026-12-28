# Numeric nodes in the window: UX spec

**Status:** In review; the direction was approved by Rommel on 2026-12-24 — **Issues:** #2804 (this work), #2803 (the engine), #2914 (old nodes) — **Updated:** 2026-12-24 — **Owner:** Org · Product designer

**Context.** Some things are numbers: a temperature, a load, an age. Today people cut them into states by hand, because the
old *continuous* node can't be added any more, and a network that has one doesn't compile.

**Goal.** Someone who can fill in a normal table can also add a number, say how it depends on other nodes, observe it, and read
the answer, without knowing how it is calculated.

**In short**

- **A number is an ordinary chance node** whose values are *A number* and not *States*.
- **Its distribution has one line for each case,** where the table of other nodes is.
- **In the beliefs it is a curve,** with its average, where 9 of 10 cases fall, and the chance of passing a value.
- **What the person observed is never changed.** The calculation adapts to it.
- **≈ marks an answer that is close and not exact.** An exact answer has no mark.
- **It comes first to the window of UnBBayes 4.x,** with Core 4.53.0, and moves to the window of [Core 5.0](core-5.md).

How it is calculated, and the language of the formulas, are in [LPD 2 and numeric nodes](lpd2.md), Part A. This page follows it.

## What Rommel decided

"Yes to numeric nodes" (2026-12-24, [#2804](https://github.com/UnBBayes/unbbayes/issues/2804)): this direction, in today's window first.

An independent reviewer looked at the design, and a reviewer of the Core team checked the [list of functions](#where-every-function-goes) against the code.
Neither drew it. The Core reviewer then read this page too, and the Uber TL ruled on its engine questions ([#3386](https://github.com/UnBBayes/unbbayes/pull/3386)). All findings are answered here.

## Words

One word for one thing, everywhere:

| Word | Meaning | In the design note |
|---|---|---|
| **A number** | The node's values are numbers | numeric node |
| **Lowest, Highest** | The ends of its scale. Each may be empty | range |
| **Limit** | A value where the chances of another node change | threshold |
| **Calculation steps** | The pieces in which UnBBayes calculates. Only under *Accuracy* | bins |
| **Shares you fill in** | A shape made of the person's own steps, with a chance for each | `bins { … }` |
| **≈**, *close, not exact* | An approximate answer. Screen readers say *approximate* | approximate |

*Bin, edge, threshold, discretization* and *density* never appear in the window.

## Make a node a number

![A node that was just made a number, with numbers that already work](../assets/design/numeric-nodes/light/10-first.png#only-light)
![A node that was just made a number, with numbers that already work](../assets/design/numeric-nodes/dark/10-first.png#only-dark)

- **Values** is a choice in the node's panel: **States** or **A number**.
- **It works at once:** 0 to 100, normal, average 50, standard deviation 20. While nobody has typed a distribution, the average
  is the middle of the scale and the standard deviation a fifth of its length. They stop following when the person types one of them, or when an end is empty.
- **Without anything it depends on,** the distribution is one line, without *When*.
- **Std. dev.** is explained with the node's own numbers: *about 2 in 3 values fall between 30 and 70*. The sentence is for the line that has the focus, or the first one with plain numbers.
- **When an end cuts off a visible part,** the average that is typed isn't the average that comes out. With 10 and 20 on a scale from 0 to 100, it is 20.2. If the difference is more than 1 % of the scale, the title line says so: *Kept between 0 and 100, the average becomes 20.2*. The sentence with *2 in 3* is always calculated from what is kept.
- **An empty Lowest or Highest** means that there is no end on that side. Then nothing is kept inside, and the title line doesn't say *Kept between*.

![From states to a number: what goes away, before it happens](../assets/design/numeric-nodes/light/11-replace.png#only-light)
![From states to a number: what goes away, before it happens](../assets/design/numeric-nodes/dark/11-replace.png#only-dark)

**From states to a number, or back,** asks first only when numbers that somebody typed would go away. It names them. The main button keeps things as they are. *Undo* brings everything back. A new node with an untouched
table changes at once. Every table that came from a file counts as typed, because a file doesn't say who typed it. A line in another node that names the old states stays, and is marked until it has a new condition.

## The distribution

![The distribution of Temperature in the Core 5.0 window](../assets/design/numeric-nodes/light/01-distribution.png#only-light)
![The distribution of Temperature in the Core 5.0 window](../assets/design/numeric-nodes/dark/01-distribution.png#only-dark)

![The same in UnBBayes 4.x, above the network, where the table is today](../assets/design/numeric-nodes/light/20-today-distribution.png#only-light)
![The same in UnBBayes 4.x, above the network, where the table is today](../assets/design/numeric-nodes/dark/20-today-distribution.png#only-dark)

**In 4.x** the tab *Distribution* stands where *Table* is, with *Accuracy* beside it. The line to the right of the tabs is the title line of 5.0: it says that all is well, or what is wrong, with the button that corrects it. **Name** is the short
name that formulas and files use: only letters, digits and `_`. **Description** is the long one, such as *Faulty?*. A formula with a long name gets the short one as its correction.

- **The first line that matches is used.** Lines can be dragged, or moved with Alt+↑ and Alt+↓. **Otherwise** is always last and can't be removed.
- **When** opens a small list: a node, *is* or *is not*, and a state; for a number, *below*, *from … up* or *between*. **Add a condition** joins one more with *and*. *or* is only for **As text**. A line keeps its conditions when the list closes with **Done** or when you click elsewhere; Esc leaves them as they were.
- **Average** and **Std. dev.** take a number or a formula. A formula uses the short names of the nodes it depends on. While someone types, a list offers them: those that begin like the word, by their short or their long name. The first one is chosen; Enter, Tab or a click puts it in, the arrows choose another, and Esc closes the list. The list never opens without typing, and a whole word of the language, such as *or*, offers nothing, so that Enter after it starts a new line. If the chosen name is there already, Enter and Tab do what they always do. A click elsewhere closes the list. The focus stays in the field, so a screen reader hears the chosen name as the field's description: *Names that fit: Load, 1 of 2*.
- **The decimal sign** in a formula is a point in every language, as in the file, because the comma separates things there. A plain number may be typed with either. Where a point separates thousands, a number such as *1.000* that is typed in a formula is refused, as it is alone: it would be 1. The sentence gives both ways to type it, and *1.0* or *14.1250* is accepted, so the button for a comma writes such a number. In a formula from a file it is right.
- **Shape:** *Normal*, *Uniform* and *Shares you fill in*. The fields beside it change with the shape: *From* and *To* for uniform.
- **With *Whole numbers only*,** *Normal* is grey, because it gives numbers with decimals. While a line uses it, the box *Whole numbers only* is grey for the same reason. Shapes made for counting, such as Poisson, come in a later release.
- **The picture** shows one curve for each line, up to four, with formulas calculated at the average of the nodes they use. A line under it says which values those are, and which part of the scale is shown. If a line isn't used at that value, because its conditions don't allow it or a line above takes it, its curve has the nearest one at which it is, and its name says so. A line above takes a value if its other conditions are always met there; else the value is still possible in other cases, and stays. A line that is never used has no curve. Up to two curves have their names above their tops; without room there, and with more curves, the names are a list, each with its average, so that the colour isn't the only sign. With more lines than curves, *Otherwise* and the line that the user is in have theirs, then the first others. While a text is wrong, the picture still shows what the network uses. When only several lines together take a value away, or one line has conditions on two numbers, its curve can still be there.
- **In a narrow window** the scale is one row above the lines. If the picture has no room beside them either, it is below them, with the names to its right. That a limit can be left empty is then the tooltip of *Lowest* and *Highest*.
- **It applies when a field is left.** *Undo* takes it back. There is no *Confirm*.

![Two nodes with states and one number above: four lines for 12 cases](../assets/design/numeric-nodes/light/12-several.png#only-light)
![Two nodes with states and one number above: four lines for 12 cases](../assets/design/numeric-nodes/dark/12-several.png#only-dark)

**Each line says how many cases it is used for.** A line that is used for none, because earlier lines take them all, says *never used* in the
warning colour. That is allowed.

**A case is one combination of the states above.** A line with a condition on a number, such as *Load below 50*, covers only a part of a case: *part of 3 cases*. A line after such a line gets only the rest of those cases, so it can say *part of* too. It says *never used* only when lines without such a condition take everything before it.

![All 12 cases in a table](../assets/design/numeric-nodes/light/13-all-cases.png#only-light)
![All 12 cases in a table](../assets/design/numeric-nodes/dark/13-all-cases.png#only-dark)

**Show all 12 cases** opens every combination as a line, the way Core shows a large table. **Join equal cases into lines** goes back. If the
person changed nothing, the lines are exactly those from before. The button is off when a line has a condition on a number, because a table can't show that; its tooltip says so. With more than 200 cases the table comes in pages, as Core's large tables do, and the lists at the top show a part of it.

![All cases in UnBBayes 4.x, in a window of its own](../assets/design/numeric-nodes/light/28-today-all-cases.png#only-light)
![All cases in UnBBayes 4.x, in a window of its own](../assets/design/numeric-nodes/dark/28-today-all-cases.png#only-dark)

**As text** shows the same distribution in the language of the [design note](lpd2.md). Both sides stay in step. A text that the lines can't show, for example one
with *or*, stays a text: the lines are off, and one sentence says why.

- **It takes the place of the lines,** beside the scale and the picture, and **As lines** goes back. Looking at the other side changes nothing, so there is nothing to undo. A node keeps the side that was chosen while its window is open. While something is wrong, the link to the other side is grey.
- **It is used when the text is left,** or with ⌘+Enter (Ctrl+Enter). Then it is written again in the form of the file, a case on one line or two. Comments (`//`) go away, because the file doesn't keep them.
- **The scale holds for the text too.** `normal(50, 20)` becomes `truncate(normal(mean: 50, sd: 20), 0, 100)` on a scale from 0 to 100, as in the lines, and follows when an end changes. A `truncate` with other numbers stays as it is typed.
- **A mistake** is said in the title line, with the text from there on, or with the wrong name and a button for a close one. The caret goes to the place, and the wrong part has a line under it: the word, or the rest of the line from where the text can't be read, or the last word if something is missing after it.
- **The panel follows the caret,** because the text can be higher than the panel.
- **Undo** (⌘Z, Ctrl+Z) in the text first takes back what was typed there since it was last used, a word at a time. When nothing of that is left, it takes back the last change of the network, as elsewhere. *Redo* does the same the other way.
- **Names are offered here too:** all nodes it depends on, and after *Type =* the states of Type.
- **Numbers have a decimal point here** in every language, and a sentence says so where the language has a comma. *1.000* is refused as in a formula.
- **While lines can't show it, there is no picture.**

## States that depend on a number

Three ways, with a sentence that says what each one means:

| Way | The sentence | For |
|---|---|---|
| **By limits** | The chances change at a value of Temperature | Any number of states |
| **By a curve** | The chance grows little by little with Temperature | Two states and one number whose steps have a shape inside, so not *Shares you fill in*. Otherwise it is off, and its tooltip says why |
| **My own table** | One column for each calculation step | Someone who has a table already |

![By limits: each side has its own chances](../assets/design/numeric-nodes/light/02-limits.png#only-light)
![By limits: each side has its own chances](../assets/design/numeric-nodes/dark/02-limits.png#only-dark)

![The same in UnBBayes 4.x](../assets/design/numeric-nodes/light/24-today-limits.png#only-light)
![The same in UnBBayes 4.x](../assets/design/numeric-nodes/dark/24-today-limits.png#only-dark)

![Three states, and a second node above](../assets/design/numeric-nodes/light/14-three-states.png#only-light)
![Three states, and a second node above](../assets/design/numeric-nodes/dark/14-three-states.png#only-dark)

Each line adds up to 100 %, and typing works as in Core's table: with two states the other one fills in. **Add a limit** splits the
last step and copies its chances, so nothing changes until a number is typed.

- **The names of the states** stand above the chances. Typing there renames a state (it looks like a field under the mouse and with the focus), and **+** and **−** add and remove one, as in a table. A new state starts at 0 %. If a removed state had a chance, its lines don't add up any more, and they stay marked until you say where the chance goes.
- **With two states,** the other one gets the rest. With more, a line that doesn't add up is marked: *This line adds up to 110%, not 100%.*
- **A limit** must be above the one before it. One outside the scale is right, but does nothing, and a sentence says so. That happens when the number above gets another scale, for example. **Add a limit** is off when no value is left for one. For whole numbers, *between* counts both ends.
- **Other nodes above** go under *When*, and each case has its own limits. **Add a case** is there only if such a node exists.
- **The picture** is the number above, before anything is observed, with a line at each limit. The shaded part belongs to the line that has the focus, or to the last one. The words are the most likely state on each side, and the sentence below says it for that line. A limit outside the picture stands at that edge with an arrow: *150 →*.
- **As text** shows the same in the language of the files. A formula from a file that these lines can't show stays a text, and nothing changes it but you. Then no part of the switch is selected, *By limits* is off, and *My own table* asks first.
- **When a node above goes away,** the lines that name it stay, marked, as for a number.

![By a curve, from two points](../assets/design/numeric-nodes/light/03-formula.png#only-light)
![By a curve, from two points](../assets/design/numeric-nodes/dark/03-formula.png#only-dark)

**The curve needs two points:** where the chance is 50 %, and where it is 90 %. If the second value is below the first, the curve falls. The list before the points chooses the state. At first it is the first state of the node. The points give the formula:

```text
P(yes | x) = logistic(a·x + b),  a = ln 9 / (x90 − x50),  b = −a · x50
x50 = 95, x90 = 106  →  a = 0.19975, b = −18.976
As text, for the states yes and no:   categorical(softmax([0.19975 * Temp - 18.976, 0]))
When the curve is for no:             categorical(softmax([0, 0.19975 * Temp - 18.976]))
```

- **The file keeps all digits.** The window shows them rounded. With one digit, points at 2000 and 3000 would give 88 % and not 90 %.
- **Both values equal** is refused: *The two values must be different.*
- **From text back to points:** the two forms above, and `bernoulli(logistic(…))` for states called *true* and *false*, with one number and a slope that isn't 0. Any other text stays a text.

**The headings** of one's own table have short ends, *54 to 56.2*: less than a tenth of a step from the real end. An end that somebody typed, such as the limit 1013.25, stays as it is. So does an end that has no other end beside it.

**My own table** fixes the steps of the number above it. The title line says so: *Temperature keeps these 8 steps while this table is here.*

- **From limits to a table and back** no chance changes: the table starts with the numbers of the lines, and columns with the same numbers become one line again. Only a formula asks first, because a table can't bring it back.
- **By limits is off** when the table changes with more than one number, when a column doesn't add up to 1, or when it would need more than 40 lines. Its tooltip says which.
- **A table that is the same for every value** keeps no steps. It opens as one line with *any value*.

## Beliefs

![Beliefs: a curve on each card, and the panel of Temperature](../assets/design/numeric-nodes/light/05-beliefs.png#only-light)
![Beliefs: a curve on each card, and the panel of Temperature](../assets/design/numeric-nodes/dark/05-beliefs.png#only-dark)

![The same in UnBBayes 4.x, with a small window](../assets/design/numeric-nodes/light/21-today-beliefs.png#only-light)
![The same in UnBBayes 4.x, with a small window](../assets/design/numeric-nodes/dark/21-today-beliefs.png#only-dark)

- **The card** has the curve, a mark at the average, the average in words, and both ends of what is shown.
- **With *Whole numbers only*,** there is one bar for each number, or for equal groups of numbers when there are more than 60. Bars of groups touch each other, so an equal chance looks like one even area.
- **What is shown** is the part of the scale where the values are: from the value with 0.1 % below it to the one with 0.1 % above it, rounded outwards. If that isn't the whole scale, the panel says so. It is chosen without evidence and stays while evidence is added, so curves can be compared. Only if an end of the *9 of 10 cases* falls outside does it grow, so that a card never shows an empty scale. A value observed outside it stands as a green arrow at that edge, with the value in words.
- **The panel** has the average, where 9 of 10 cases fall, and **Chance of … or more** for a value the person types. It starts with the first limit, if there is one.
- **In 4.x** a double-click on the node, in the tree or on the canvas, opens a small window with the same content, or *Enter*. It stays open and follows the selected number. It never covers the node it belongs to. The tree has the average and the 9 of 10 cases.

### Where the numbers come from

**The engine answers one question: how probable is a value below `v`?** Everything on the card and in the panel comes from it. A step can't be taken as flat inside: the outer ones are wide, and nearly all their values are at one end.

```text
below(v)   = Σ p[k] for the steps before v
           + Σ over the rows r with p[r, k] > 0:  p[r, k] · P_r(e[k] ≤ X < v) / P_r(e[k] ≤ X < e[k+1])
             the probability of a value less than v; v itself isn't in it
             k: the step that holds v, from e[k] to e[k+1]
             p[r, k]: the belief that row r and step k hold together, with the evidence
             P_r: row r's own distribution, the one the table was filled with

curve      height at v = Σ over the rows r:  w_r(v) · P_r(v − h ≤ X < v + h) / 2h     h: 1/240 of what is shown
             w_r: the straight line through w[r, k] = p[r, k] / P_r(e[k] ≤ X < e[k+1]) at m_r[k], never below 0
average    Σ p[r, k] · m_r[k]                                   m_r[k]: the average of row r inside step k
9 of 10    from the v with below(v) = 0.05 to the one with 0.95
chance ≥ v 1 − below(v)
shown      from the v with below(v) = 0.001 to the one with 0.999, without evidence

whole numbers only
bar        at n = Σ over the rows r:  w_r(n) · P_r(n)
9 of 10    from the smallest n with below(n + 1) ≥ 0.05 to the smallest with below(n + 1) ≥ 0.95
```

- **The fraction uses the engine's `probability(low, high)`,** not a difference of two cumulative values. Far out, that difference is 0 and the fraction can't be calculated: for example, a machine that isn't faulty, with a load of 60 and *From 115* observed.
- **The curve and the bars have a rule of their own,** because `below(v)` gives a row one weight in a whole step and another in the next. With evidence, a curve from it jumps where two steps meet, and can show a hill that isn't there. So the weight follows a straight line from step to step, and goes on beyond the first and the last. It stops where a jump is real, and starts again behind it: at a limit in a formula or in a line of another node, at the ends of an observed range, and at the ends of all steps when there is evidence below another node's own table with a column for each step. An end from *Accuracy* or from **Add steps there** only makes the calculation finer, so the line goes on across it. In the machine with the alarm on, the curve of Load is then at most 5 % of its height away from the right one. If one wide step holds most of the belief, the curve can be further away, as the average is too: then *one wide step* says so. Only the picture uses this rule. Without evidence it changes nothing.
- **It works in an open first or last step,** because each row knows its own distribution there. `p[r, k]` is a belief about the node and its parents together. They always share a clique of the junction tree, so no new belief has to be calculated.
- **With evidence *from 80 to 92*,** the numbers come from the calculation's own copy, where the steps are split. So nothing above 92 is drawn.
- **Without a junction tree** there are no beliefs about a node with its parents, and the engine says that it has no answer. The card then has flat steps and no average, as for [Shares you fill in](#shares-you-fill-in), and the panel says *This way to calculate gives only the steps.* In the first version it doesn't come up, because the other ways refuse a numeric node.
- **Time:** the card has 0.1 s. Measured, a curve of 240 values takes about 50 ms for 1,000 combinations of the parents, which is two numeric parents with 32 steps each. The largest table has 131,072 combinations. There it takes 7 s, the *9 of 10* 2 s and the average 0.7 s. So above 1,024 combinations, all this is calculated outside the window's thread, and the average comes first.

![Whole numbers only: one bar for each number](../assets/design/numeric-nodes/light/30-whole-numbers.png#only-light)
![Whole numbers only: one bar for each number](../assets/design/numeric-nodes/dark/30-whole-numbers.png#only-dark)

Checked with a small script on the machine, with a limit at 90. *Flat* is what the first version of this page asked for:

| Question | Flat, 32 steps | This rule, 8 steps | This rule, 32 steps | Fine grid |
|---|---|---|---|---|
| Nothing observed: 9 of 10 cases | 55.4 to 95.6 | 55.8 to 95.1 | 55.6 to 95.3 | 55.6 to 95.3 |
| Nothing observed: 110 °C or more | 2.8 % | 0.67 % | 0.67 % | 0.67 % |
| Alarm is on: 9 of 10 cases | 90.7 to 187.4 | 90.6 to 112.8 | 90.6 to 112.6 | 90.6 to 112.6 |
| Alarm is on: 110 °C or more | 35.8 % | 8.8 % | 8.5 % | 8.5 % |

### Shares you fill in

![A number whose steps the person filled in: flat steps, and no average](../assets/design/numeric-nodes/light/23-shares.png#only-light)
![A number whose steps the person filled in: flat steps, and no average](../assets/design/numeric-nodes/dark/23-shares.png#only-dark)

**Nothing is known inside such a step,** so UnBBayes makes nothing up:

- The card has flat steps and names the most likely one. A small box and the tree do the same: *5 to 10, 40.0 %*.
- There is no average and no *9 of 10*, and the panel says why. A screen reader hears *Most likely 5 to 10 years, 40.0 percent*.
- **Chance of … or more** and **From … to** offer only the ends of its steps, in lists.
- **It is** takes any value on the scale, and the value counts as its whole step: 8.4 years gives the same answers as *5 to 10*, because nothing that depends on this number can see more than the step. A value at an end counts as the step that starts there, and the highest value as the last step.
- **The value stays as typed,** in the panel, on the card and in the file, with the words *counts as 5 to 10*.
- A formula or a curve in another node can't use it: *Machine age has no value inside its steps, so a formula can't use it. Use limits at 0, 5, 10 or 20.*

### When one step holds nearly everything

![A reading of 130 °C falls in the last step, which goes from 108 to 200 °C](../assets/design/numeric-nodes/light/29-one-step.png#only-light)
![A reading of 130 °C falls in the last step, which goes from 108 to 200 °C](../assets/design/numeric-nodes/dark/29-one-step.png#only-dark)

**A formula sees only the average of each step.** So when evidence below a number falls in a wide step, the answer can be far off, and ≈ says too little. Example: a temperature around 80 (standard deviation 15), and a reading of it with standard deviation 2. *9 of 10 cases*:

| Reading | Right | 32 steps | After **Add steps there** |
|---|---|---|---|
| 105 °C | 101.3 to 107.8 | 100.6 to 107.6 | 101.3 to 107.2, with 53 steps |
| 120 °C | 116.0 to 122.6 | 108.3 to 124.3 | 115.9 to 122.6, with 67 steps |
| 130 °C | 125.9 to 132.4 | 108.3 to 124.3 | 125.7 to 132.4, with 67 steps |

- **When:** one step holds more than half of the belief about a number, and a node with evidence below it uses the number's *value*. A limit, such as the alarm's, is always the end of a step, so nothing is said there. The engine decides it in one function, so that files, the web and AI tools can say it too.
- **The card** says *! one wide step* in place of ≈. **The panel** says how wide it is, above the numbers.
- **Add steps there** cuts the fullest step and the two beside it into 8 parts each, and again until no step holds more than half. That took two or three rounds in the seven readings tried. A first or last step with no end gets 7 new ends instead: the first as far away as the step beside it is wide, and each one after that twice as far from the one before. The new ends stand in *Accuracy* as the person's own.
- **The button also raises *Steps*** by the number of new ends. The engine fills up *to* that number and counts the person's own ends, so with *Steps* still at 32 the new ends would push out the automatic ones: the reading of 130 would be right, and a later reading of 80 would give 54.9 to 98.4 in place of 76.7 to 83.3. One *Undo* takes back both, the ends and the number.
- **Without the button:** when another node has a table of its own for these steps, they can't change. Then only the text stands there. The same when more steps make a table too large.

### What do you know about it?

![A value was observed: 88 °C](../assets/design/numeric-nodes/light/06-value.png#only-light)
![A value was observed: 88 °C](../assets/design/numeric-nodes/dark/06-value.png#only-dark)

![Only two ends are known: 80 to 92 °C](../assets/design/numeric-nodes/light/07-between.png#only-light)
![Only two ends are known: 80 to 92 °C](../assets/design/numeric-nodes/dark/07-between.png#only-dark)

![The same in UnBBayes 4.x](../assets/design/numeric-nodes/light/22-today-between.png#only-light)
![The same in UnBBayes 4.x](../assets/design/numeric-nodes/dark/22-today-between.png#only-dark)

- **It is** a value, or **From … to** two values. One end may stay empty: *From 90* means 90 or more.
- **Evidence stays as typed.** If 92 isn't the end of a calculation step, the steps are split there for this answer only, on a copy. The network, its file and the tables stay as they are, also when another node has a table of its own for these steps. The panel says that this happened.
- **If the split makes a table too large,** the evidence isn't used, and the panel says so: *With ends at 80 and 92, Temperature is too large to calculate.* **Use 24 steps** is the way out. When another node has a table of its own for these steps, their number can't change. Then the way out is the nearest ends that exist: **Use 79 to 94**. The answer never gets less close without a word.
- **In 4.x the small window never changes the network.** Steps and the ends of the scale are changed in edit mode. The one exception is **Add steps there** ([When one step holds nearly everything](#when-one-step-holds-nearly-everything)), which keeps the evidence.
- **With *Whole numbers only*,** both ends count: *From 3 to 5* is 3, 4 or 5. The same holds for *between* in a line.
- **Not a value** (*not this state*, which Core has for states) isn't there for a number. *From … to* with one empty end says most of it.
- **While a decision above it is open,** a number can't be observed, as for nodes with states: *Decide Cool? first.*
- **Uncertain evidence** isn't there, because the engine has none for numbers. For a reading that can be wrong, a node *Reading* that depends on the number does the same. With few steps it can be far off; [the panel says so](#when-one-step-holds-nearly-everything).
- **On the card** there is nothing to click to observe a number. A click opens the panel.

### Close, not exact

- **≈** stands on the card, and in front of the number in small boxes, lists and the tree. The panel has it once, with the reason. The one function of #2803 decides it, for every place, also for expected utilities and the best choice.
- **An average and a chance have the label of the answer,** as a node with states has. So a number has ≈ only when a formula uses a value that nobody observed.
- **An end of *9 of 10 cases* can be approximate when the rest of the answer is exact.** That happens where hardly any value is probable, such as between two separate groups: a tiny change moves the end far. Then ≈ stands only at that end, and the reason says how far it can move. More steps don't help, so nothing suggests them. When the answer is approximate anyway, its own reason comes first.
- **The status line** explains each sign that is shown, once: *! can be far off · ≈ is close, not exact*. It isn't there in a network without approximate answers.
- **No size of the error is shown,** because the engine doesn't give one.
- **The probability of the evidence** isn't shown when a real number is observed at a value. *How it was calculated…* says: *There is no probability here, because one exact value of Temperature has none.*

![A larger network: small boxes and one open card](../assets/design/numeric-nodes/light/18-large-network.png#only-light)
![A larger network: small boxes and one open card](../assets/design/numeric-nodes/dark/18-large-network.png#only-dark)

**A larger network** follows Core's rule: small boxes with the most likely state or the average, and one open card. Boxes and cards never overlap.

## Accuracy

![Accuracy: how many steps, and where one always ends](../assets/design/numeric-nodes/light/04-accuracy.png#only-light)
![Accuracy: how many steps, and where one always ends](../assets/design/numeric-nodes/dark/04-accuracy.png#only-dark)

![The same in UnBBayes 4.x, in a tab](../assets/design/numeric-nodes/light/26-today-accuracy.png#only-light)
![The same in UnBBayes 4.x, in a tab](../assets/design/numeric-nodes/dark/26-today-accuracy.png#only-dark)

- **Nobody has to open it.** The panel has only one line, *32 calculation steps*.
- **In 4.53.0** the tab has the size, **Steps** and one sentence. The picture and one's own ends come with piece 5 of the [plan](#plan).
- **Steps** goes from 1 to 1,000. A number that doesn't fit stays in the field, marked, and the network keeps the steps it had. The tab stays open after *Undo*, and another node opens with its distribution.
- **Steps is off** when another node has its own table for them, or when the person filled in shares. The sentence says which, and that *By limits* in that node frees the steps, if it can be chosen.
- **Steps** is the number to fill up to. **A step always ends at** lists the values: the person's own with ×, and those that another node needs without it, with the name of that node.
- **The title line has the size of the table,** so the price of more steps is visible before it is paid.

![A node that is too large to calculate](../assets/design/numeric-nodes/light/17-too-large.png#only-light)
![A node that is too large to calculate](../assets/design/numeric-nodes/dark/17-too-large.png#only-dark)

![The same in UnBBayes 4.x](../assets/design/numeric-nodes/light/27-today-too-large.png#only-light)
![The same in UnBBayes 4.x](../assets/design/numeric-nodes/dark/27-today-too-large.png#only-dark)

**Too large, in 4.53.0.** A change that makes a table too large isn't done: another number of steps, or a new arc. The message names the node, its size and the limit. For an arc it also names the numbers whose *Steps* can change. For another number of steps it says how many fit. The button that gives all nodes involved fewer steps can come later.

**Too large, in the new window.** The line above the network names the node, its size and the limit. The panel has two ways out, and the button does the first for all nodes involved. It offers the largest of 24, 16, 12 or 8 steps that fits. UnBBayes never takes fewer steps by itself. The network can be saved like this. A network whose tables all fit can still be too large together: then Core's own message for that comes.

## When something is wrong

![A name in a formula that isn't known](../assets/design/numeric-nodes/light/15-wrong-formula.png#only-light)
![A name in a formula that isn't known](../assets/design/numeric-nodes/dark/15-wrong-formula.png#only-dark)

![The same in UnBBayes 4.x](../assets/design/numeric-nodes/light/25-today-wrong.png#only-light)
![The same in UnBBayes 4.x](../assets/design/numeric-nodes/dark/25-today-wrong.png#only-dark)

![A value above the highest one](../assets/design/numeric-nodes/light/16-outside.png#only-light)
![A value above the highest one](../assets/design/numeric-nodes/dark/16-outside.png#only-dark)

The rule is the one of [Core's table](core-5.md): the text stays, the field has an outline, the title line says what is wrong, and a button corrects it if that is clear. No message box. The network can be saved. *See beliefs* then
stays in the model and opens this place. In 4.x, *Compile* does the same. The value outside looks the same there, in the small window.

**When a parent, a state or a short name changes:**

| Change | What happens |
|---|---|
| A short name | Formulas and lines follow |
| A state's name | Lines follow |
| A node above changes from states to a number, or back | The same as when a state goes away |
| A parent or a state goes away | Lines and formulas that name it keep their text and are marked, with **Remove this line**. All others stay. A formula in *Otherwise* or a text can only be corrected |
| A new parent | Nothing changes until a line or a formula uses it. The panel says *Load isn't used yet* |

**While something is marked,** the network goes on with the lines that are right. If *Otherwise* is marked, or a text, it has the starting numbers of the scale until then, and there is no picture. *Compile* waits. Undoing the change above takes the marks away, and doing it again brings them back. The status line says which distributions need correcting, with **Show**.

**A saved file has what the network has,** so marked lines and a text with a mistake aren't in it. *Save* and *Save as…* ask first (piece 4), and name for each node what the file gets: the lines that are left, starting numbers, the last state with the chance that is missing to 100 %, or else the last numbers that the network could use. The count of lines is only for lines that nobody changed since: while something is marked, no other change reaches the network either. **Correct first** is the main button; it saves nothing and opens the place. After **Save anyway** the question comes again only when the marks have changed, or when the window closes after saving. Closing the window asks too, if only the marks aren't in the file. Quitting names such a window in its question, without a box to tick, because saving wouldn't keep the marks either; then *Keep working* is the main button. *Correct first* ends the quit. A text without *Enter* counts as typed in all three.

## Where every function goes

The list was checked against the code by a reviewer of the Core team, who didn't draw the design. **No function is dropped.**

**Making a numeric node**

| Today | New design |
|---|---|
| There is no way to add one: the button was taken out | Add a **Chance** node and choose **A number** ([Make a node a number](#make-a-node-a-number)). In UnBBayes 4.x the choice is **Values**, beside the name ([The distribution](#the-distribution)) |
| A new node of the old kind had average 0 and variance 1 | It works at once: 0 to 100, normal, average 50, standard deviation 20 ([Make a node a number](#make-a-node-a-number)). These follow **Lowest** and **Highest** until you type your own |
| Average, variance, and one multiplier for each numeric parent | **Average** takes a number or a formula, such as `40 + 0.5 * Load` ([The distribution](#the-distribution)). **Std. dev.** replaces the variance, and the line under it says what it means |
| A list for each parent with states. Together they choose **one combination of all parents**, each with its own numbers | One line for each case, with **and** ([The distribution](#the-distribution)), or every combination in a table |
| Only the normal distribution | Normal, uniform, or **Shares you fill in**: your own steps, with a chance for each. More shapes come later |
| No lowest, highest or unit | **Lowest**, **Highest**, **Unit** and **Whole numbers only**, with one bar for each number ([Where the numbers come from](#where-the-numbers-come-from)). **Lowest and Highest can stay empty**, as in every old node; then nothing is cut off. |
| A node with states can't depend on a number | It can: by limits ([States that depend on a number](#states-that-depend-on-a-number)), by a curve, or with your own table, which has a column for each step |
| *Confirm* saves only the combination that is showing. Choosing another one **discards what you typed**, without asking, and there is no Undo step | No button: it applies when you leave the field, and **Undo** takes it back |
| The distribution can't be written as text | **As text**, in the same language as MEBN's |
| From states to a number: not possible | It asks first if you had typed numbers, and names what goes away, also in other nodes ([Make a node a number](#make-a-node-a-number)). A new node with an untouched table changes without a question |

**Changing what it depends on**

| Today | New design |
|---|---|
| Adding or removing an arc, or a state of a parent, silently sets **every** average to 0, every variance to 1 and every multiplier to 0 (#3393, to be fixed for old nodes too) | Everything that doesn't name the parent stays. A line or a formula that names a parent or a state that is gone keeps its text, marked as in [When something is wrong](#when-something-is-wrong), with **Remove this line**. |
| Allowed parents: chance nodes and continuous nodes. Others are refused with a message | Chance nodes of both kinds. A **decision** above a number works like a parent with states; the engine was tried with it. A **decision** or a **utility** node that depends on a number is refused, with the reason: *A decision can't use a number yet. Put a node with states between them.* |
| A continuous node can only have continuous children | States and numbers can depend on it |

**Beliefs**

| Today | New design |
|---|---|
| No card and no result in the window: a network with one continuous node **doesn't compile**, and says *Junction tree cannot handle continuous nodes…* | The curve and the average on the card, and more in the panel ([Beliefs](#beliefs)) |
| In text mode, *Gaussian Mixture* prints an average and a variance: `C2=7.7,34.11`. It is marked as out of date, and evidence doesn't change its numbers | It stays as it is for old nodes. For the new ones, text mode prints the average, the standard deviation and the chance of each step. Taking *Gaussian Mixture* away would need its own yes from Rommel. |
| Evidence isn't possible in the window, because the network doesn't compile. In text mode it is accepted and changes nothing | **It is…** for a value ([What do you know about it?](#what-do-you-know-about-it)), **From… to…** for a part of the scale. What you type is never changed. When you filled in shares, a value counts as its whole step ([Shares you fill in](#shares-you-fill-in)). For an old node, text mode says that its evidence changes nothing |
| Uncertain evidence: not possible | Not in the first version: the engine has no such evidence for numbers. For a reading that can be wrong, add a node *Reading* that depends on the number. When it falls in one wide step, the panel says so, with **Add steps there** ([When one step holds nearly everything](#when-one-step-holds-nearly-everything)) |
| Nothing says how good an answer is | A quiet **≈** on each answer that is close and not exact, and why in the panel. Nothing on an exact one. An end of *9 of 10 cases* can have its own. Screen readers say *approximate* |
| The probability of the evidence is shown for states | Not shown when a real number is observed, because it isn't a probability there. *How it was calculated…* says so. With **Whole numbers only** it is shown |
| A network with many nodes | Small boxes and one open card, as Core draws them ([Close, not exact](#close-not-exact)) |

**What happens to nodes from before**

| Today | New design |
|---|---|
| An old `.xml` file opens, its continuous nodes can be changed, and it saves again | **The same form stays**, also in the windows of Core 5.0 and 5.1, until the converter is there (#2914), and after that for a node it can't convert. Nobody loses a file. |
| A variance of 0 is accepted, so a node can be a plain formula of others | The new node needs a standard deviation above 0. An old node with 0 keeps the old form, and the converter says why. |
| Old files, the form, the web editor and the Assistant use the **variance** | The converter takes the square root, and says so once: *The numbers look different because UnBBayes now shows the standard deviation, not the variance.* |
| **Naive Bayes** in Data Mining makes a node with an average and a standard deviation for each class. Core's window shows them | They are still shown as today. Then the converter turns each one into a numeric node with one line for each class. Not in #2914 yet. That such a network can't be opened again as `.xml` is a bug of today (#3392). |
| A Netica file (`.dne`) with levels opens as states: *0To10, 10To20* | The same. Offering these levels as **Shares you fill in** is for later, and has no issue yet. |
| A `.net` file with a *continuous node* doesn't open: a raw error. The documentation says that it does | A bug of today, to be fixed by itself (#3391) |

**Files, printing and the rest**

| Today | New design |
|---|---|
| `.xml` keeps everything. `.net` and `.dne` refuse to save a continuous node | A numeric node is saved in `.net` and `.xml` as states with extra lines. An older UnBBayes opens it as states, and **loses the numbers if it saves the file**. The documentation says so. `.dne` keeps the states only. The desktop doesn't offer to save it (that waits for a check in Netica, #83), so it has no question; `save_network` refuses, naming the node. |
| Name, description, colour, size, alignment, distribution on the canvas | The same as for every chance node |
| *Print table* prints only the words *Mean* and *Variance* | It prints the lines of the distribution, as in [The distribution](#the-distribution) |
| The web editor shows the distribution, read-only, and says that beliefs need the desktop program | The same for old nodes. New ones wait for #3361, and a web release doesn't take Core 4.53.0 before that is decided. |
| The Assistant and other tools can read a continuous node, and refuse to change or observe it | The same for old nodes. New ones: read, change and observe with #3360, with the same words for what is refused. |
| *Evaluate a network* refuses | The window still refuses in the first version, and says so. The action `evaluate` answers, with its label. Sampling, sensitivity and interval answers refuse a numeric node too, naming it. |
| Object-oriented networks: *not implemented yet* | The same |
| The old plug-in for continuous nodes (PROGNOS) can't be built | These nodes replace it. In MEBN they come with #2595 |

**What UnBBayes refuses, and its words**

| Today | New design |
|---|---|
| Text that isn't a number: *The values must be real numbers.* | In a field for a number: *Type a number.* Your text stays, with an outline. |
| — | A name that isn't known, in a formula ([When something is wrong](#when-something-is-wrong)), with a button if one name is close |
| — | Lowest above highest: *The lowest value must be below the highest.* Both fields get the outline |
| — | A value outside the lowest and the highest ([When something is wrong](#when-something-is-wrong)). Nothing is observed, and the evidence from before stays |
| — | *From* above *to*: *This isn't used. The first number must be the smaller one.* **Swap them** |
| — | A table that is too large ([Accuracy](#accuracy)). UnBBayes never takes fewer steps by itself: you press the button |
| — | A limit that would change a table you filled in: *Alarm has its own table with a column for each step, so the steps can't change. Edit the table of Alarm first.* |
| — | A limit that isn't an end of your own shares: *Load has steps that end at 20, 50 and 80 only. Use one of them.* The same for evidence that ends inside such a step |
| — | Evidence that is impossible: Core's own page and words |
| — | A value outside a scale with one end only: *This isn't used. Load has no value below 0 kW.* |
| — | Evidence too extreme to calculate: *These observations are so unlikely together that UnBBayes can't calculate a reliable answer.* The beliefs from before stay |
| — | Evidence whose ends make a table too large: *With ends at 80 and 92, Temperature is too large to calculate.* **Use 24 steps** |
| — | A value while a decision above it is open: *Decide Cool? first.* |
| — | A formula or a curve that uses a node with shares: *Machine age has no value inside its steps, so a formula can't use it. Use limits at 0, 5, 10 or 20.* |
| — | A curve with the same value twice: *The two values must be different.* |
| A negative variance is accepted | *The standard deviation must be above 0.* |

**Planned, and where it goes**

| Planned | Where it goes |
|---|---|
| Web editor (#3361), with the old nodes of #971 and #1211 | The same words, card and panel. Not drawn yet: it gets its own pictures. Old nodes stay read-only there until they are converted |
| MCP, for AI agents (#3360) | The same words for what is refused, and the sign *approximate* with every such answer |
| The converter for old nodes (#2914), Core 5.2 | Nothing converts by itself, and opening a file asks nothing. The old form gets a button, **Make it a number…**, which shows what changes first. The file on the disk doesn't change until you save |
| Core 5.2: value of information (#1041) | Refused when the question is about a number: the engine measures it over states. A number that could be observed is left out of the list, and a line says so |
| Core 5.2: do-intervention (#1042) | *Set it to a value*, in the same place as **It is**. ≈ stands where the answer is close, as everywhere: Alarm, which only has a limit, stays exact |
| Core 5.2: choosing the way to calculate (#1044) | The junction tree works. The others are refused, naming the node, until each has its own rule |
| Core 5.2: most likely combination (#1003), and *MPE* and *LPE* of today's LPE plug-in | Refused at first. Core does it, from 4.53.0, for every way of calculating that doesn't say it can handle numbers, so plug-ins installed today are covered. The most likely step depends on how the steps are cut, so it would mislead |
| Core 5.2: joint questions (#303) | They ask about *from … to* for a number, not about one exact value. An exact value as evidence works |
| Core 5.2: removing a node and keeping its effect (#275) | Refused at first for a number above a formula: the result usually isn't one of the shapes |
| Learning from columns of numbers | Not in Learning 2.0. The design note gives it its own release; it has no issue yet |
| Three real examples with measurements (#1306) | They test these screens. To be tried on paper before the lines are built |
| MEBN: numeric resident nodes (#2595) | The same distribution lines in the MEBN editor's panel, where **When** may also use the MFrag's other nodes |
| Exact answers for straight-line formulas | Nothing new on the screen: the sign ≈ goes away |
| Answers by sampling | A choice in *Options › Calculation*, as Core's other ways to calculate |
| More shapes: lognormal, exponential, gamma, beta, triangular, Student's t, Weibull, Poisson, binomial | More names in the list **Shape**. The two fields beside it change with the shape |
| Interval answers (#1335) with numeric nodes | Only where the answer is exact. Never an interval beside ≈ |
| Networks over time (#1182, #289) | Not designed. A numeric node there is a chance node like the others |

## Words, English and Portuguese

| English | Português |
|---|---|
| Values: States · A number | Valores: Estados · Um número |
| Lowest · Highest · Unit · Whole numbers only | Mínimo · Máximo · Unidade · Só números inteiros |
| Leave one empty if there is no limit. | Deixe vazio se não houver limite. |
| When · Shape · Average · Std. dev. · Otherwise | Quando · Forma · Média · Desvio · Senão |
| Normal · Uniform · Shares you fill in | Normal · Uniforme · Parcelas que você preenche |
| Add a case · Show all 12 cases · Join equal cases into lines | Adicionar um caso · Mostrar os 12 casos · Juntar casos iguais em linhas |
| Distribution of Temperature · 12 cases, all filled in · All · When Load is 60 kW | Distribuição de Temperatura · 12 casos, todos preenchidos · Todos · Quando Carga é 60 kW |
| Select several cases to change them together. Copy and paste work with a spreadsheet. The curves show 40 to 130 °C. | Selecione vários casos para alterá-los juntos. Copiar e colar funcionam com uma planilha. As curvas mostram de 40 a 130 °C. |
| 4 of 12 cases · Curve | 4 de 12 casos · Curva |
| Cases 1 to 200 of 2,025 · Previous cases · Next cases | Casos 1 a 200 de 2.025 · Casos anteriores · Próximos casos |
| A line has a condition on a number. A table can't show that. | Uma linha tem uma condição sobre um número. Uma tabela não mostra isso. |
| A table shows up to 20,000 cases. | Uma tabela mostra até 20.000 casos. |
| Lines can't show this distribution, and a table can't either. | As linhas não mostram esta distribuição, e uma tabela também não. |
| Nothing was pasted · Row 3 has drill, but the table has saw there. Copy the cases in the order of the table. | Nada foi colado · A linha 3 tem furadeira, mas a tabela tem serra ali. Copie os casos na ordem da tabela. |
| Row 3 has Gamma, which isn't a shape here. Use Normal or Uniform. | A linha 3 tem Gamma, que não é uma forma daqui. Use Normal ou Uniforme. |
| You copied 14 rows, but there are only 12 from the selected cell on. | Você copiou 14 linhas, mas só há 12 a partir da célula selecionada. |
| You copied more columns than there are from the selected cell on. | Você copiou mais colunas do que há a partir da célula selecionada. |
| Used for · 1 case · 6 cases · never used | Vale para · 1 caso · 6 casos · nunca usada |
| The first line that matches is used. Drag a line to move it. | Vale a primeira linha que combina. Arraste uma linha para movê-la. |
| Std. dev. 10: about 2 in 3 values fall between 85 and 105. | Desvio 10: cerca de 2 em cada 3 valores ficam entre 85 e 105. |
| These are starting numbers. They follow the lowest and the highest until you type your own. | Estes são números iniciais. Eles acompanham o mínimo e o máximo até você digitar os seus. |
| ✓ Kept between 0 and 200 °C | ✓ Mantida entre 0 e 200 °C |
| By limits · By a curve · My own table | Por limites · Por uma curva · Minha própria tabela |
| The chances change at a value of Temperature. | As chances mudam em um valor de Temperatura. |
| The chance grows little by little with Temperature. | A chance cresce aos poucos com a Temperatura. |
| below · from 90 °C up · any value · Add a limit | abaixo de · de 90 °C para cima · qualquer valor · Adicionar um limite |
| ✓ Every line adds up to 100% | ✓ Cada linha soma 100% |
| 80 to · Remove this limit · Remove this case | 80 a · Remover este limite · Remover este caso |
| How the chances are given · How likely each state is · Where the chances change | Como as chances são dadas · Quão provável é cada estado · Onde as chances mudam |
| Name of the state. Type to change it. | Nome do estado. Digite para alterá-lo. |
| The last value that counts | O último valor que conta |
| A chance is from 0% to 100%. · This line adds up to 110%, not 100%. | Uma chance vai de 0% a 100%. · Esta linha soma 110%, e não 100%. |
| No value is left for another limit here. | Não sobra valor para mais um limite aqui. |
| This limit must be above the one before it. | Este limite precisa ser maior que o anterior. |
| Temperature goes from 0 to 200 °C, so the limit 300 changes nothing. | Temperatura vai de 0 a 200 °C, então o limite 300 não muda nada. |
| This table changes with more than one number. Lines with limits would be harder to read. | Esta tabela muda com mais de um número. Linhas com limites seriam mais difíceis de ler. |
| Each column must add up to 1 first. · This table would need more than 40 lines. | Primeiro, cada coluna precisa somar 1. · Esta tabela precisaria de mais de 40 linhas. |
| Temperature keeps these 8 steps while this table is here. | Temperatura mantém estes 8 passos enquanto esta tabela existir. |
| Temperature and Load keep their steps while this table is here. | Temperatura e Carga mantêm seus passos enquanto esta tabela existir. |
| Change the table of Alarm by hand? · Keep the formula | Alterar a tabela de Alarme à mão? · Manter a fórmula |
| Its formula goes away. The table keeps the numbers that the formula gave. Undo brings the formula back. | A fórmula dela é apagada. A tabela mantém os números que a fórmula deu. Desfazer traz a fórmula de volta. |
| The lines are off, because they can't show a formula for the chances. | As linhas estão desligadas, porque não podem mostrar uma fórmula para as chances. |
| from 300 °C up: Temperature never gets there | de 300 °C para cima: Temperatura nunca chega lá |
| Otherwise, 80 to 90 °C: warning is most likely | Senão, 80 a 90 °C: o mais provável é aviso |
| Lines can't show a formula for the chances. | As linhas não podem mostrar uma fórmula para as chances. |
| Change to Limits · Change to Own Table (in *Undo*) | Mudar para Limites · Mudar para Tabela Própria (em *Desfazer*) |
| The average is 72.4 °C. In 9 of 10 cases it is between 56 and 95 °C. | A média é 72,4 °C. Em 9 de cada 10 casos, fica entre 56 e 95 °C. |
| The average is now 75.2 kW. It was 59.8 kW. In 9 of 10 cases it is between 46 and 95 kW. | A média agora é 75,2 kW. Era 59,8 kW. Em 9 de cada 10 casos, fica entre 46 e 95 kW. |
| Between 80 and 92 °C, the average is now 84.4 °C. It was 72.1 °C. · With 90 °C or more, the average is now … | Entre 80 e 92 °C, a média agora é 84,4 °C. Era 72,1 °C. · Com 90 °C ou mais, a média agora é … |
| It is 88 °C. Before any evidence, the average was 72.1 °C. | É 88 °C. Antes de qualquer evidência, a média era 72,1 °C. |
| - - - before any evidence · The curve shows only 40 to 130 °C. | - - - antes de qualquer evidência · A curva mostra só de 40 a 130 °C. |
| Temperature uses the value of Load in a formula. UnBBayes calculates it in 32 steps. · UnBBayes calculates Load in 32 steps. | Temperatura usa o valor de Carga em uma fórmula. O UnBBayes o calcula em 32 passos. · O UnBBayes calcula Carga em 32 passos. |
| This isn't used. The first number must be the smaller one. | Isto não é usado. O primeiro número deve ser o menor. |
| Swap them · Use 79 to 94 °C | Trocar os dois · Usar 79 a 94 °C |
| Chance of 90 °C or more | Chance de 90 °C ou mais |
| What do you know about it? · Nothing yet · It is · From … to | O que você já sabe? · Nada ainda · É · De … a |
| ≈ Close, not exact | ≈ Próximo, não exato |
| ≈ This end isn't firm · ≈ These ends aren't firm | ≈ Este extremo não é firme · ≈ Estes extremos não são firmes |
| Hardly any value falls between 84 and 109 °C, so this end could be anywhere in there. 9 of 10 cases fall between the two ends either way. | Quase nenhum valor fica entre 84 e 109 °C, por isso este extremo pode estar em qualquer ponto dali. De qualquer forma, 9 de cada 10 casos ficam entre os dois extremos. |
| This end could be 3 or 4: a tiny change in a probability decides which. 9 of 10 cases fall between the two ends either way. | Este extremo pode ser 3 ou 4: uma mudança mínima em uma probabilidade decide qual. De qualquer forma, 9 de cada 10 casos ficam entre os dois extremos. |
| The average is 63.5 °C. In 9 of 10 cases it is between 52 and ≈ 96 °C. | A média é 63,5 °C. Em 9 de cada 10 casos, fica entre 52 e ≈ 96 °C. |
| Temperature uses the value of Load in a formula. UnBBayes calculates it in 32 steps. For this answer, a calculation step also ends at 80 and at 92. Your network didn't change. | Temperatura usa o valor de Carga em uma fórmula. O UnBBayes o calcula em 32 passos. Para esta resposta, um passo de cálculo também termina em 80 e em 92. Sua rede não mudou. |
| For this answer, a calculation step also ends at 80 and at 92. Your network didn't change. | Para esta resposta, um passo de cálculo também termina em 80 e em 92. Sua rede não mudou. |
| 32,768 numbers to calculate · 1 number to calculate | 32.768 números para calcular · 1 número para calcular |
| UnBBayes calculates with numbers in steps, like a ruler. With more steps, the answers are closer and take longer. | O UnBBayes calcula números em passos, como em uma régua. Com mais passos, o resultado fica mais próximo e demora mais. |
| Temperature has 34 steps now, because a step must also end at each limit that is used. | Temperatura tem 34 passos agora, porque um passo também precisa terminar em cada limite usado. |
| Age has 11 steps now. There are no more to make. | Idade tem 11 passos agora. Não há como fazer mais. |
| Alarm has its own table with a column for each step, so the steps can't change. They can if you choose By limits in Alarm. | Alarme tem uma tabela própria com uma coluna para cada passo, então os passos não podem mudar. Eles podem se você escolher Por limites em Alarme. |
| Alarm and Stops have their own tables with a column for each step, so the steps can't change. They can if you choose By limits in each of them. | Alarme e Paradas têm tabelas próprias com uma coluna para cada passo, então os passos não podem mudar. Eles podem se você escolher Por limites em cada uma delas. |
| Age has steps of its own, each with its chance, so their number can't change here. | Idade tem passos próprios, cada um com sua chance, então o número deles não pode mudar aqui. |
| Type a whole number from 1 to 1000. · Temperature still has 32 steps. Up to 976 fit. | Digite um número inteiro de 1 a 1000. · Temperatura ainda tem 32 passos. Cabem até 976. |
| Fewer steps make it smaller. Change Steps under Accuracy, in Load, Pressure or Temperature, and try again. | Com menos passos, o tamanho diminui. Mude Passos em Precisão, em Carga, Pressão ou Temperatura, e tente de novo. |
| Accuracy · 32 calculation steps · A step always ends at | Precisão · 32 passos de cálculo · Um passo sempre termina em |
| Temperature is too large to calculate: 33.6 million numbers. The limit is 4.2 million. | Temperatura é grande demais para calcular: 33,6 milhões de números. O limite é 4,2 milhões. |
| ! A name in the formula isn't known · Use Load | ! Um nome na fórmula é desconhecido · Usar Carga |
| This isn't used. Temperature goes from 0 to 200 °C. · Change the highest value | Isto não é usado. Temperatura vai de 0 a 200 °C. · Mudar o valor máximo |
| This isn't used. Load has no value below 0 kW. · … no value above 100 kW. | Isto não é usado. Carga não tem valor abaixo de 0 kW. · … não tem valor acima de 100 kW. |
| Load has steps that end at 20, 50 and 80 only. Use one of them. | Carga tem passos que terminam só em 20, 50 e 80. Use um deles. |
| Load has steps that end at 50 only. Use 50, or leave that end empty. | Carga tem passos que terminam só em 50. Use 50 ou deixe esse extremo vazio. |
| Load has only one step, so a part of it can't be observed. | Carga tem um passo só, então não dá para observar só uma parte. |
| In Load, use from 20, 50 or 80, and to 19, 49 or 79. · In Load, use from 20, or to 19. | Em Carga, use de 20, 50 ou 80, e até 19, 49 ou 79. · Em Carga, use de 20, ou até 19. |
| With ends at 80 and 92, Temperature is too large to calculate. · With an end at 90, … | Com extremos em 80 e 92, Temperatura é grande demais para calcular. · Com um extremo em 90, … |
| These observations are so unlikely together that UnBBayes can't calculate a reliable answer. | Estas observações são tão improváveis juntas que o UnBBayes não consegue calcular uma resposta confiável. |
| Decide Cool? first. | Decida Resfriar? primeiro. |
| observed · from 80 to 92 °C · 90 °C or more · 92 °C or less | observado · de 80 a 92 °C · 90 °C ou mais · 92 °C ou menos |
| Most likely 5 to 10 years: 40.0%. | O mais provável é 5 a 10 anos: 40,0%. |
| There is no average, because you filled in the chance of each step and nothing inside it. | Não há média, porque você preencheu a chance de cada passo e nada dentro dele. |
| ! one wide step | ! um passo largo |
| ! This can be far off · Most of the answer is in one step, 108 to 200 °C. With more steps there it gets closer. · Add steps there | ! Pode estar longe do certo · A maior parte da resposta está em um só passo, de 108 a 200 °C. Com mais passos ali, ela fica mais próxima. · Acrescentar passos ali |
| Canceled. Some steps were added already. Undo takes them back. | Cancelado. Alguns passos já foram acrescentados. Desfazer os retira. |
| A value counts as its whole step. · counts as 5 to 10 years | Um valor conta como o passo inteiro. · conta como 5 a 10 anos |
| "Maximum a Posteriori" can't calculate this network, because the table of Temperature comes from a distribution. Only "Junction tree" can do that. | "Máximo a Posteriori" não consegue calcular esta rede, porque a tabela de Temperatura vem de uma distribuição. Só "Árvore de Junção" consegue fazer isso. |
| This network can't be evaluated, because Temperature is a number. Evaluate works only when every node has states. | Esta rede não pode ser avaliada, porque Temperatura é um número. Avaliar só funciona quando todos os nós têm estados. |
| No bounds: Temperature is a number, and bounds exist only when every node has states. | Sem limites: Temperatura é um número, e só há limites quando todos os nós têm estados. |
| This way to calculate gives only the steps. | Esta forma de calcular só dá os passos. |
| This node is a number. This version can show it but not change it. | Este nó é um número. Esta versão pode mostrá-lo, mas não mudá-lo. |
| Kept between 0 and 100, the average becomes 20.2 | Mantida entre 0 e 100, a média passa a ser 20,2 |
| part of 3 cases | parte de 3 casos |
| is · is not · below · from … up · between … and | é · não é · abaixo de · de … para cima · entre … e |
| The last value that counts | O último valor que conta |
| Add a condition · Done · Remove this line · Remove this condition | Adicionar uma condição · Pronto · Remover esta linha · Remover esta condição |
| Load below 50 kW · Load from 50 kW up · Load between 20 and 50 kW | Carga abaixo de 50 kW · Carga de 50 kW para cima · Carga entre 20 e 50 kW |
| Laod isn't a node that Temperature depends on. A formula can use: Load. Compiling waits until it is right. | Temperatura não depende de um nó chamado Crga. Uma fórmula pode usar: Carga. A compilação espera até ela estar certa. |
| when Load is 60 kW · The picture shows only 50 to 130 °C. · The picture shows 4 of 6 lines. | quando Carga é 60 kW · A figura mostra só de 50 a 130 °C. · A figura mostra 4 de 6 linhas. |
| Line 2 of 4, used for 2 cases · Line 2 of 4, never used | Linha 2 de 4, vale para 2 casos · Linha 2 de 4, nunca usada |
| Age has states, so a formula can't use it. Use it under When. | Idade tem estados, por isso uma fórmula não pode usar esse nó. Use-o em Quando. |
| In a formula, the decimal sign is a point. · Use 0.5 | Em uma fórmula, o sinal decimal é um ponto. · Usar 0.5 |
| The formula can't be read from here on: ) + 1 · Something is missing at the end of the formula. | Não é possível ler a fórmula a partir daqui: ) + 1 · Falta alguma coisa no fim da fórmula. |
| A line names Type, but this node doesn't depend on it. | Uma linha usa Tipo, mas este nó não depende dele. |
| A line names the state press, but Type doesn't have it. | Uma linha usa o estado prensa, mas Tipo não tem esse estado. |
| The values of Type have changed. Choose its condition again. | Os valores de Tipo mudaram. Escolha a condição dele de novo. |
| A decision can't use a number yet. Put a node with states between them. | Uma decisão ainda não pode usar um número. Ponha um nó com estados entre eles. |
| A utility node can't use a number yet. Put a node with states between them. | Um nó de utilidade ainda não pode usar um número. Ponha um nó com estados entre eles. |
| Alarm wasn't pasted: its distribution uses Temperature, which isn't in this network. | Alarme não foi colado: a distribuição dele usa Temperatura, que não está nesta rede. |
| Alarm wasn't pasted: its distribution uses nodes that aren't in this network: Temperature, Load. | Alarme não foi colado: a distribuição dele usa nós que não estão nesta rede: Temperatura, Carga. |
| Alarm wasn't pasted: its table was filled in for other calculation steps than Temperature has in this network. | Alarme não foi colado: a tabela dele foi preenchida para passos de cálculo diferentes dos que Temperatura tem nesta rede. |
| And 3 more. | E mais 3. |
| With this change, the table of Temperature couldn't be calculated. | Com esta mudança, não seria possível calcular a tabela de Temperatura. |
| Temperature uses the value of Load in a formula. · Load has only a probability for each interval, so Temperature can only compare it with an end of an interval. | Temperatura usa o valor de Carga em uma fórmula. · Carga só tem uma probabilidade para cada intervalo. Por isso, Temperatura só pode fazer comparações com a ponta de um intervalo. |
| Temperature needs a limit at 60 for Load, and that is inside an interval. | Temperatura precisa de um limite em 60 para Carga, e ele fica dentro de um intervalo. |
| The probabilities of the intervals of Load must add up to 1. · Now they add up to 1.2. | As probabilidades dos intervalos de Carga devem somar 1. · Agora elas somam 1,2. |
| An interval of Load goes below its lowest or above its highest value. · Change the interval, or the lowest or the highest value. | Um intervalo de Carga passa do mínimo ou do máximo. · Mude o intervalo, ou o mínimo ou o máximo. |
| Load would almost never be between 0 and 100. · Check the average, and the lowest and the highest value. | Carga quase nunca ficaria entre 0 e 100. · Confira a média, o mínimo e o máximo. |
| The standard deviation of Temperature must always be above 0. · It can be -19.1 here. | O desvio padrão de Temperatura deve ser sempre maior que 0. · Aqui ele pode ser -19,1. |
| A formula alone gives Temperature only one value. · For values around it, write for example normal(0.5 * Load, 0.01). | Só com uma fórmula, Temperatura tem um único valor. · Para ter valores em torno dele, escreva por exemplo normal(0.5 * Carga, 0.01). |
| (whole numbers) For values around it, write uniform with the lowest and the highest value that it can have. | (números inteiros) Para ter valores em torno dele, escreva uniform com o menor e o maior valor que ele pode ter. |
| The arc from Temperature to Alarm can't be deleted: the distribution of Alarm uses Temperature. | O arco de Temperatura para Alarme não pode ser excluído: a distribuição de Alarme usa Temperatura. |
| The arc from Temperature to Alarm can't be inverted: the distribution of Alarm uses Temperature. | O arco de Temperatura para Alarme não pode ser invertido: a distribuição de Alarme usa Temperatura. |
| Temperature can't be deleted: the distribution of Alarm uses it. | Temperatura não pode ser excluído: a distribuição de Alarme usa esse nó. |
| Temperature can't be deleted: the distributions of these nodes use it: Alarm, Load. | Temperatura não pode ser excluído: as distribuições destes nós usam esse nó: Alarme, Carga. |
| The table of Alarm is calculated from its distribution, so it can't be changed by hand. | A tabela de Alarme é calculada a partir da distribuição, por isso não pode ser mudada à mão. |
| Temperature is a number: its states are its calculation steps. They can't be added, removed or renamed. | Temperatura é um número: seus estados são os passos de cálculo. Não é possível adicionar, remover nem renomear esses passos. |
| Arc not deleted · Nothing was deleted · Nothing was changed | Arco não excluído · Nada foi excluído · Nada foi alterado |
| Make Faulty? a number? · Keep the states · Make it a number | Transformar Defeito? em número? · Manter os estados · Transformar em número |
| This takes away: · its states, yes and no · the numbers in its table · Undo brings everything back. | Isto remove: · os estados sim e não · os números da tabela · Desfazer traz tudo de volta. |
| The lines of Temperature that use Faulty? stay, marked, until you correct them. | As linhas de Temperatura que usam Defeito? ficam, marcadas, até você corrigir. |
| The distribution of Temperature needs correcting now. · Show | A distribuição de Temperatura precisa ser corrigida. · Mostrar |
| The distributions of Temperature and Load need correcting now. · Show | As distribuições de Temperatura e Carga precisam ser corrigidas. · Mostrar |
| The network goes on without the marked lines. Compiling waits until they are right. | A rede continua sem as linhas marcadas. A compilação espera até elas estarem certas. |
| Removes the line “Type = press and Age = old”. | Remove a linha “Tipo = prensa e Idade = velha”. |
| Save what the network uses now? | Salvar o que a rede usa agora? |
| A file can't keep lines or texts that still need correcting. It gets what the network uses now: | Um arquivo não guarda linhas nem textos que ainda precisam ser corrigidos. Ele recebe o que a rede usa agora: |
| Temperature: without 2 of its 4 lines · Temperature: starting numbers, not yours · Temperature: the last numbers that the network could use | Temperatura: sem 2 das suas 4 linhas · Temperatura: números iniciais, não os seus · Temperatura: os últimos números que a rede pôde usar |
| Alarm: the missing chance goes to its last state, warning | Alarme: a chance que falta vai para o último estado, aviso |
| What you typed stays in this window until you close it. | O que você digitou fica nesta janela até você fechá-la. |
| Then the window closes, and what needs correcting is lost. | Depois a janela fecha, e o que precisa ser corrigido se perde. |
| Correct first · Save anyway | Corrigir antes · Salvar mesmo assim |
| Close without correcting? | Fechar sem corrigir? |
| What still needs correcting in Temperature isn't saved. A file can't keep it. | O que ainda precisa ser corrigido em Temperatura não está salvo. Um arquivo não guarda isso. |
| Correct first · Close anyway · Cancel | Corrigir antes · Fechar mesmo assim · Cancelar |
| Keep working · Quit anyway | Continuar trabalhando · Sair mesmo assim |
| Two states of Faulty? can't have the same name, because the distribution of Temperature names them. | Dois estados de Defeito? não podem ter o mesmo nome, porque a distribuição de Temperatura usa os nomes deles. |
| Alarm wasn't pasted: with the calculation steps of Temperature that its table was filled in for, the table of Load couldn't be calculated. | Alarme não foi colado: com os passos de cálculo de Temperatura para os quais a tabela dele foi preenchida, não dá para calcular a tabela de Carga. |
| in Alarm, the different numbers for each value of Faulty?: their average stays | em Alarme, os números diferentes para cada valor de Defeito?: fica a média deles |
| Give Load states? · its scale and its distribution · Keep the number · Give it states | Dar estados a Carga? · a escala e a distribuição · Manter o número · Dar estados |
| Faulty? can't change: the distribution of Temperature uses it. | Defeito? não pode mudar: a distribuição de Temperatura usa esse nó. |
| A continuous node of the old kind can't use a number. | Um nó contínuo do tipo antigo não pode usar um número. |
| Type a number. · Type a whole number. · Type the number without a sign for thousands. | Digite um número. · Digite um número inteiro. · Digite o número sem separador de milhar. |
| 14.125 can be read in two ways. Type 14.1250 or 14125. | 14.125 pode ser lido de duas formas. Digite 14.1250 ou 14125. |
| The lowest value must be below the highest. · The standard deviation must be above 0. | O valor mínimo deve ser menor que o máximo. · O desvio padrão deve ser maior que 0. |
| The first number must be the smaller one. · This number can't be below the lowest or above the highest. | O primeiro número deve ser o menor. · Este número não pode ficar abaixo do mínimo nem acima do máximo. |
| Wear isn't used yet. · Not used yet: Wear, Age. | Ainda sem uso: Desgaste. · Ainda sem uso: Desgaste, Idade. |
| Load isn't a node that Temperature depends on. Compiling waits until this is right. | Temperatura não depende de um nó chamado Carga. A compilação espera até isso estar certo. |
| Your text stays here, but it isn't used yet. Compiling waits until it is right. | Seu texto fica aqui, mas ainda não é usado. A compilação espera até ele estar certo. |
| As text · As lines · The distribution as text | Como texto · Como linhas · A distribuição como texto |
| Shows the distribution in the language of the files. A text can say more than the lines, for example “or”. | Mostra a distribuição na linguagem dos arquivos. Um texto pode dizer mais do que as linhas, por exemplo “or”. |
| Correct what is marked first. | Corrija antes o que está marcado. |
| Used when you leave the text, or with ⌘+Enter | Vale quando você sai do texto, ou com ⌘+Enter |
| In the text, the decimal sign is a point: 0.5. | No texto, o sinal decimal é um ponto: 0.5. |
| The lines are off, because they can't show “or”. | As linhas estão desligadas, porque não podem mostrar “or”. |
| … a case inside a case · probabilities that are typed one by one · this use of truncate · one of the conditions | … um case dentro de outro · probabilidades digitadas uma a uma · este uso de truncate · uma das condições |
| The text can't be read from here on: ) + 1 · Something is missing at the end of the text. | Não é possível ler o texto a partir daqui: ) + 1 · Falta alguma coisa no fim do texto. |
| A name in the text isn't known. | Um nome no texto é desconhecido. |
| Laod isn't a node that Temperature depends on. The text can use: Type, Load. Compiling waits until it is right. | Temperatura não depende de um nó chamado Crga. O texto pode usar: Tipo, Carga. A compilação espera até ele estar certo. |
| Age has states. Compare it with one of them, as in Age = new. | Idade tem estados. Compare com um deles, como em Idade = nova. |
| Age has no state called odl. · Use old | Idade não tem um estado chamado vleha. · Usar velha |
| A number can't have lognormal. Use normal, uniform, truncate or case. | Um número não pode ter lognormal. Use normal, uniform, truncate ou case. |
| Names that fit: Load, 1 of 2 (for a screen reader) | Nomes que combinam: Carga, 1 de 2 (para um leitor de tela) |
| A normal distribution gives numbers with decimals. For whole numbers, use another shape. | Uma distribuição normal dá números com decimais. Para números inteiros, use outra forma. |

*Desvio* stands for *desvio padrão*, which is the tooltip.

## Accessibility

- **The curve has a description:** the two sentences of the panel, *The average is 72.4 °C. In 9 of 10 cases it is between 56 and 95 °C.* Before and after evidence, both.
- **Tab** goes through a line from left to right, then to the next. **Alt+↑** and **Alt+↓** move the line. A screen reader hears *Line 2 of 4, used for 2 cases*.
- **The steps** in the picture of *Accuracy* can't be reached with the keyboard. The list beside it has the same values, each with a button to remove it.
- **Never colour alone:** the observed node has a check mark, a wrong field a sentence, and the dashed line its words.
- **In the picture with several curves,** each has its words beside it.
- **≈** is read as *approximate*, and ✓ in a title line as nothing, because the words follow.
- **Contrast** follows Core's colours: 4.5:1 for text, 3:1 for lines and curves.

## How it is built

The window has no numbers of its own. Everything comes from the node's `NumericPart` (#2803), and every change makes a new one, because it can't be changed.

```mermaid
classDiagram
    direction LR
    class NumericPart {
        <<exists, #2803>>
        type, distribution, steps
    }
    class CaseLines {
        <<Presentation Model>>
        +from(distribution) CaseLines
        +toDistribution() NodeDistribution
        +usedFor(line) int
        +problems() List
    }
    class DistributionPanel {
        <<view>>
        lines, text, picture
    }
    class NumericSummary {
        <<value>>
        +below(value) double
        +average() double
        +between(share) End[]
        +getPrecision() AnswerPrecision
        +chanceFrom(value) double
        +isKnownInside() boolean
        +getWideStep() double[]
    }
    class CalculatedNumbers {
        <<engine>>
        +of(network) CalculatedNumbers
        +summary(node) NumericSummary
    }
    class WindowAnswer {
        <<one for each window>>
        +getNumber(node) NumberAnswer
        +isApproximate(node) boolean
    }
    class NumberAnswer {
        <<value>>
        average, 9 of 10, picture
    }
    class NumberCard {
        <<view>>
    }
    class EvidenceTree {
        <<view>>
    }
    class KnownPanel {
        <<view>>
    }
    class NumberWindow {
        <<Core 4.x>>
        +open(node)
        +follow(node)
    }
    class AddedSteps {
        <<Command, on both histories>>
        +takeBack()
        +putBack()
        +undo()
    }
    class EditNumericNode {
        <<Command>>
        +apply()
        +undo()
    }
    DistributionPanel --> CaseLines
    CaseLines ..> NumericPart : reads
    DistributionPanel --> EditNumericNode : on leaving a field
    EditNumericNode --> NumericPart : replaces
    NumericSummary ..> NumericPart : rows, steps and beliefs
    CalculatedNumbers ..> NumericSummary : makes
    WindowAnswer --> CalculatedNumbers : nothing observed of a number
    WindowAnswer --> ObservedNumbers : a value or a range was observed
    ObservedNumbers --> NumericEvidence : a copy, with all other evidence too
    NumericEvidence ..> NumericSummary : makes, from a copy
    WindowAnswer --> NumberAnswer : one for each number
    NumberAnswer ..> NumericSummary : reads
    NumberCard --> WindowAnswer
    EvidenceTree --> WindowAnswer
    KnownPanel --> WindowAnswer
    NumberWindow --> KnownPanel : over the canvas, beside the card
    KnownPanel ..> AddedSteps : Add steps there
    AddedSteps --> NumericPart : more ends and more steps
```

- **`NumericSummary` belongs beside the engine,** because it needs the rows' distributions, the beliefs about a node with its parents, and the copy that holds the evidence. For *Shares you fill in* its `average()` is NaN, `between()` is null, `below()` answers only at the ends of steps, and `isKnownInside()` is false. `NumericEvidence.summary(node)` makes one. `getPrecision()` is the label of the average and the chances. Each end from `between()` has its own `isExact()`, and the two numbers for the sentence about an end that isn't firm. `getWideStep()` has the step that [holds nearly everything](#when-one-step-holds-nearly-everything).
- **`WindowAnswer` holds the window's present answer,** so that the card, the tree and the small window always say the same. `SENController` renews it after every calculation, also one that the assistant asked for. While nothing is observed of a number, `CalculatedNumbers` reads the beliefs from the window's own junction tree, so nothing is calculated twice. It also keeps what was observed of numbers, because a node can't: a value isn't a state.
- **`ObservedNumbers` calculates an observed value or range** on the copy of `NumericEvidence`, together with all other evidence of the window: states, likelihoods and new probabilities, which are fitted again. Then it writes the beliefs into the nodes, where the window reads them. If there is no answer, the window goes on showing what it showed.
- **`KnownPanel` is an ordinary panel** without a network window of its own, so the new window can use it as it is. In Core 4.x, `NumberWindow` holds it over the canvas, in the first corner where it doesn't cover the card of its number, and goes to the number that is selected.
- **`EnteredEvidence` is all evidence of the window at one moment.** `SENController` keeps one for each answer, so *Undo* and *Redo* in a compiled window go from answer to answer, for states as for numbers. Compiling starts this list again. `NumberRefusals` has the words for what can't be observed.
- **`AddedSteps` is what *Add steps there* did,** and it is on two histories. In the compiled window it is a step between two answers with the same evidence, so *Undo* there takes back the ends and the number of steps, compiles again and enters the evidence again. It is also an edit of the network, for *Undo* in edit mode. If the first one took it back, the second passes over it. If a round fails or is canceled, that round is taken back and the evidence stays.
- **A long curve comes later:** with more than 1,024 combinations of the parents' states, of all numbers together, another thread calculates it. The average comes first.
- **`CaseLines` and `NumericSummary` don't know Swing.** They are tested without a window. The web editor (#3361) and MCP (#3360) use the same rules.
- **The panels are ordinary Swing panels without a window around them,** so 4.x puts them in its split pane and in a small window, and 5.0 in its columns. Nothing is drawn twice.
- **`EditNumericNode`** goes through the actions of [the action layer](../research/design/action-layer.md), so *Undo* works as for a table.
- **`NumberEditing` is between them in the window of 4.x:** it decides what is asked and refused, and keeps a wrong text with its node. `NumberOrStates` changes states to a number and back. Text that was typed and not applied yet is applied before another node is shown, and before *Compile*, *Undo* and *Save*.
- **A child with its own table,** when the node above changes from states to a number or back: its columns don't fit the new values, so it keeps their average, the same for all. The question names it if the columns differ.
- **A child with states whose distribution names the node** has marked lines too, as a number has. On a canvas that shows numbers and can't change them, as for an OOBN class, the node above can't be deleted, cut, turned or changed between states and a number, and the message says which distribution uses it.
- **1,000 or 1.000** is refused where that sign separates thousands, because it could be 1 or 1000.
- **The old form** (`ContinuousNormalDistributionPane`) stays for old nodes and for those of Naive Bayes.

## Plan

For **Core 4.53.0**, in the window of 4.x (#2804), after #2803. **Core refuses every way of calculating that doesn't say it can handle numbers,** and names the node and the way: *"Maximum a Posteriori" can't calculate this network, because the table of Temperature comes from a distribution. Only "Junction tree" can do that.* (Built in #3847.) So a plug-in installed today is refused too, without a new release of it. **Each other refusal is built in the piece that makes it possible.** *Values* had a start-up setting until piece 4 was in; now it always shows. *By a curve* and *Shares you fill in* come in a later release: a file that has them opens, calculates and shows them.

| Piece | Builds | Done when |
|---|---|---|
| 0 | `NumericSummary` with `below(v)`, and the function that says when one step holds too much, in the engine | On the machine, with nothing observed, with Alarm on, with 80 to 92 °C and with an empty highest value, at 8 and at 32 steps: the average and the *9 of 10* are within 0.5 % of the scale of direct integration, and the chance of 110 °C or more within 0.5 points. Also: whole numbers; *From 115* on a machine that isn't faulty; a decision still open, and one made. A reading of 130 is reported, a limit isn't, and after adding steps neither is. After adding steps for 130, a reading of 80 still gives 76.7 to 83.3. The time for the largest table allowed is measured |
| 1 | A numeric node on a canvas that can't change it, as for an OOBN class: its states and its table are read-only, and a line says *This node is a number. This version can show it but not change it.* | A file with a numeric node opens, shows this and is saved without a change |
| 1 | *Values*, the scale, one line without *When*, and the change from states, with their refusals: not a number, the ends, the standard deviation, a decision or a utility node under a number | A new node becomes a number and back; the question comes only when typed numbers would go away; Undo restores the network exactly |
| 2 | Four parts. First all lines, and what is wrong in a formula. Then the picture. Then *As text*, and the names offered while a formula is typed. Then lines marked when a node above goes away, and *All cases*, in two pull requests | Lines → text → lines gives the same lines, in a test with random distributions; what the lines can't show stays a text |
| 3 | States that depend on a number, the three ways, with their refusals | The example gives the numbers of the pictures within 0.5 points; the curve keeps its two points through a file, also at 2000 and 3000 |
| 4 | Card, tree, small window, the three kinds of evidence and what they refuse, ≈, *one wide step*, *too large* with its button and the field *Steps*, *Shares you fill in*; the questions before saving or closing with something marked | A card is ready in 0.1 s for a node with three numbers above it, or draws its curve later. Saving or closing never loses marked lines or a wrong text without a question. `save_network` refuses `.dne`, naming the node. Evidence reads back exactly as typed; after clearing it, the saved file is the same byte for byte |
| 5 | The rest of the tab *Accuracy*: the picture and one's own ends | A limit of another node can't be removed; the size in the title line is the real one |
| 6 | *Print table*, text mode, and what is shown when *Evaluate*, sampling, sensitivity, interval answers, *MPE* or *LPE* is refused | Each has a test with a numeric node. The refusal itself is in Core (#2803, part 4), and its test uses the LPE plug-in as published |
| 7 | Tutorial and user guide, English and Portuguese | A new user builds the machine and observes 88 °C from the tutorial alone |

Piece 5 and the rest of 6 can come one release later, but not the refusals in 6. For **Core 5.0** the same panels move to the new window. **The old form** for old continuous nodes must keep working in the windows of 4.53.0, 5.0 and 5.1: the converter comes with Core 5.2.

**Not in this plan:** the ranges of a Netica file as shares, and everything in the web editor (#3361). A web release must not take Core 4.53.0 before #3361 says what it does with a numeric node.

## Risks

- **People read ≈ as "wrong".** The words are *close, not exact*, and the documentation shows the measured errors of #2803.
- **People trust an average too much.** A curve with two hills has an average where almost no values are. That is why the curve always stands beside it, and never the average alone in a card.
- **An older UnBBayes loses the numbers when it saves the file.** It can't be prevented there. The documentation and the release note say so.
- **The numbers in the pictures aren't UnBBayes's.** They come from a fine grid, and with 32 steps they can differ a little.
- **The three real examples of #1306** come after these screens. They may show that a common need is missing, so they should be tried on paper before piece 2.

## Open questions

| Question | Who | Until then |
|---|---|---|
| Adding the steps by itself, on the copy, when one step holds too much: wanted, as an issue of its own after 4.53.0 (Uber TL). How? | Core team | The person presses **Add steps there**. The button stays afterwards too, because it also improves the saved network |
| Which file formats save a numeric node? | Core team, #2803 | `.net` and `.xml` |
| The nodes of Naive Bayes in the converter | PM, #2914 | They stay as they are |

## About the pictures

They are Swing components painted off screen, not a working program. The machine and the workshop are invented examples. Their numbers were calculated by adding up over a fine grid, and an independent reviewer calculated the main ones again. The curves show 40 to 130 °C; the rule above gives 40 to 120. Source: `tools/design-mockups/NumericMockups.java`.

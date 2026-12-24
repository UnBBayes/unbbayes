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
Neither drew it. Their findings are answered here.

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
- **An empty Lowest or Highest** means that there is no end on that side. Then nothing is kept inside, and the title line doesn't say *Kept between*.

![From states to a number: what goes away, before it happens](../assets/design/numeric-nodes/light/11-replace.png#only-light)
![From states to a number: what goes away, before it happens](../assets/design/numeric-nodes/dark/11-replace.png#only-dark)

**From states to a number, or back,** asks first only when numbers that somebody typed would go away, in this node or in another. It names
them. The main button keeps things as they are. *Undo* brings everything back. A new node with an untouched table changes at once.

## The distribution

![The distribution of Temperature in the Core 5.0 window](../assets/design/numeric-nodes/light/01-distribution.png#only-light)
![The distribution of Temperature in the Core 5.0 window](../assets/design/numeric-nodes/dark/01-distribution.png#only-dark)

![The same in UnBBayes 4.x, above the network, where the table is today](../assets/design/numeric-nodes/light/20-today-distribution.png#only-light)
![The same in UnBBayes 4.x, above the network, where the table is today](../assets/design/numeric-nodes/dark/20-today-distribution.png#only-dark)

- **The first line that matches is used.** Lines can be dragged, or moved with Alt+↑ and Alt+↓. **Otherwise** is always last and can't be removed.
- **When** opens a small list: a node, *is* or *is not*, and a state; for a number, *below*, *from … up* or *between*. **and** adds one more. *or* is only for **As text**.
- **Average** and **Std. dev.** take a number or a formula. A formula uses the short names of the nodes it depends on. While someone types, a list offers them.
- **The decimal sign** in a formula is a point in every language, as in the file, because the comma separates things there. A plain number may be typed with either.
- **Shape:** *Normal*, *Uniform* and *Shares you fill in*. The fields beside it change with the shape: *From* and *To* for uniform.
- **The picture** shows one curve for each line, up to four, with formulas calculated at the average of the nodes they use. A line under it says which values those are, and which part of the scale is shown.
- **It applies when a field is left.** *Undo* takes it back. There is no *Confirm*.

![Two nodes with states and one number above: four lines for 12 cases](../assets/design/numeric-nodes/light/12-several.png#only-light)
![Two nodes with states and one number above: four lines for 12 cases](../assets/design/numeric-nodes/dark/12-several.png#only-dark)

**Each line says how many cases it is used for.** A line that is used for none, because earlier lines take them all, says *never used* in the
warning colour. That is allowed.

![All 12 cases in a table](../assets/design/numeric-nodes/light/13-all-cases.png#only-light)
![All 12 cases in a table](../assets/design/numeric-nodes/dark/13-all-cases.png#only-dark)

**Show all 12 cases** opens every combination as a line, the way Core shows a large table. **Join equal cases into lines** goes back. If the
person changed nothing, the lines are exactly those from before.

**As text** shows the same distribution in the language of the [design note](lpd2.md). Both sides stay in step. A text that the lines can't show, for example one
with *or*, stays a text: the lines are off, and one sentence says why.

## States that depend on a number

Three ways, with a sentence that says what each one means:

| Way | The sentence | For |
|---|---|---|
| **By limits** | The chances change at a value of Temperature | Any number of states |
| **By a curve** | The chance grows little by little with Temperature | Two states and one number. Otherwise it is off, and its tooltip says to use *As text* |
| **My own table** | One column for each calculation step | Someone who has a table already |

![By limits: each side has its own chances](../assets/design/numeric-nodes/light/02-limits.png#only-light)
![By limits: each side has its own chances](../assets/design/numeric-nodes/dark/02-limits.png#only-dark)

![Three states, and a second node above](../assets/design/numeric-nodes/light/14-three-states.png#only-light)
![Three states, and a second node above](../assets/design/numeric-nodes/dark/14-three-states.png#only-dark)

Each line adds up to 100 %, and typing works as in Core's table: with two states the other one fills in. **Add a limit** splits the
last step and copies its chances, so nothing changes until a number is typed.

![By a curve, from two points](../assets/design/numeric-nodes/light/03-formula.png#only-light)
![By a curve, from two points](../assets/design/numeric-nodes/dark/03-formula.png#only-dark)

**The curve needs two points:** where the chance is 50 %, and where it is 90 %. If the second value is below the first, the curve falls. The points give the formula:

```text
P(yes | x) = logistic(a·x + b),  a = ln 9 / (x90 − x50),  b = −a · x50
x50 = 95, x90 = 106  →  a ≈ 0.2, b ≈ −19  →  logistic(0.2 * Temp - 19)
```

**My own table** fixes the steps of the number above it. The title line says so: *Temperature keeps these 8 steps while this table is here.*

## Beliefs

![Beliefs: a curve on each card, and the panel of Temperature](../assets/design/numeric-nodes/light/05-beliefs.png#only-light)
![Beliefs: a curve on each card, and the panel of Temperature](../assets/design/numeric-nodes/dark/05-beliefs.png#only-dark)

![The same in UnBBayes 4.x, with a small window](../assets/design/numeric-nodes/light/21-today-beliefs.png#only-light)
![The same in UnBBayes 4.x, with a small window](../assets/design/numeric-nodes/dark/21-today-beliefs.png#only-dark)

- **The card** has the curve, a mark at the average, the average in words, and both ends of what is shown.
- **What is shown** is the part of the scale where the values are: from the step where the first 0.1 % ends to the one where the last 0.1 % starts, rounded outwards. If that isn't the whole scale, the panel says so. It doesn't change while evidence is added, so curves can be compared.
- **The panel** has the average, where 9 of 10 cases fall, and **Chance of … or more** for a value the person types. It starts with the first limit, if there is one.
- **In 4.x** a double-click on the node, in the tree or on the canvas, opens a small window with the same content, or *Enter*. It stays open and follows the selected number. It never covers the node it belongs to. The tree has the average and the 9 of 10 cases.

All of it comes from the probabilities `p[k]` of the steps, which go from `e[k]` to `e[k+1]`:

```text
curve      height of step k = p[k] / (e[k+1] − e[k]), joined through the middles of the steps
average    Σ p[k] · m[k]                       m[k]: the average inside step k, from the engine
9 of 10    from q(0.05) to q(0.95)             q: walk through the steps, straight inside a step
chance ≥ v Σ p[k] for the steps above v, plus the part above v of the step that holds v
```

An open first or last step has no middle and no length. There the curve ends at the outer 0.1 %.

### What do you know about it?

![A value was observed: 88 °C](../assets/design/numeric-nodes/light/06-value.png#only-light)
![A value was observed: 88 °C](../assets/design/numeric-nodes/dark/06-value.png#only-dark)

![Only two ends are known: 80 to 92 °C](../assets/design/numeric-nodes/light/07-between.png#only-light)
![Only two ends are known: 80 to 92 °C](../assets/design/numeric-nodes/dark/07-between.png#only-dark)

![The same in UnBBayes 4.x](../assets/design/numeric-nodes/light/22-today-between.png#only-light)
![The same in UnBBayes 4.x](../assets/design/numeric-nodes/dark/22-today-between.png#only-dark)

- **It is** a value, or **From … to** two values. One end may stay empty: *From 90* means 90 or more.
- **Evidence stays as typed.** If 92 isn't the end of a calculation step, the steps are split there for this answer only. The network, its file and the tables stay as they are, and clearing the evidence takes the split away. The panel says that this happened. ***To be confirmed by the Uber TL for #2803.*** If the engine can't do it, the answer is less close, and the sentence under ≈ says that and nothing else changes.
- **A node with the shape *Shares you fill in*** can't be observed at a value: nothing is known inside a step. *It is* is off, and its tooltip says why. *From … to* works.
- **Uncertain evidence** isn't there, because the engine has none for numbers. For a reading that can be wrong, a node *Reading* that depends on the number does the same.
- **On the card** there is nothing to click to observe a number. A click opens the panel.

### Close, not exact

- **≈** stands on the card, in front of numbers in the tree of 4.x, and in the panel with the reason. The one function of #2803 decides it, for every place.
- **An average, a 9 of 10 and a chance of passing a value** have their own label in the engine. A card has ≈ if any number on it is approximate.
- **The status line** explains the sign once: *≈ is close, not exact*. It isn't there in a network without approximate answers.
- **No size of the error is shown,** because the engine doesn't give one.
- **The probability of the evidence** isn't shown when a real number is observed at a value. *How it was calculated…* says: *There is no probability here, because one exact value of Temperature has none.*

![A larger network: small boxes and one open card](../assets/design/numeric-nodes/light/18-large-network.png#only-light)
![A larger network: small boxes and one open card](../assets/design/numeric-nodes/dark/18-large-network.png#only-dark)

**A larger network** follows Core's rule: small boxes with the most likely state or the average, and one open card. Boxes and cards never overlap.

## Accuracy

![Accuracy: how many steps, and where one always ends](../assets/design/numeric-nodes/light/04-accuracy.png#only-light)
![Accuracy: how many steps, and where one always ends](../assets/design/numeric-nodes/dark/04-accuracy.png#only-dark)

- **Nobody has to open it.** The panel has only one line, *32 calculation steps*.
- **Steps** is the number to fill up to. **A step always ends at** lists the values: the person's own with ×, and those that another node needs without it, with the name of that node.
- **The title line has the size of the table,** so the price of more steps is visible before it is paid.

![A node that is too large to calculate](../assets/design/numeric-nodes/light/17-too-large.png#only-light)
![A node that is too large to calculate](../assets/design/numeric-nodes/dark/17-too-large.png#only-dark)

**Too large.** The line above the network names the node, its size and the limit. The panel has two ways out, and the button does the first for all nodes involved. It offers the largest of 24, 16, 12 or 8 steps that fits. UnBBayes never takes fewer steps by itself. The network can be saved like this. A network whose tables all fit can still be too large together: then Core's own message for that comes.

## When something is wrong

![A name in a formula that isn't known](../assets/design/numeric-nodes/light/15-wrong-formula.png#only-light)
![A name in a formula that isn't known](../assets/design/numeric-nodes/dark/15-wrong-formula.png#only-dark)

![A value above the highest one](../assets/design/numeric-nodes/light/16-outside.png#only-light)
![A value above the highest one](../assets/design/numeric-nodes/dark/16-outside.png#only-dark)

The rule is the one of [Core's table](core-5.md): the text stays, the field has an outline, the title line says what is wrong, and a button corrects it if that is clear. No message box. The network can be saved. *See beliefs* then
stays in the model and opens this place. In 4.x, *Compile* does the same.

**When a parent, a state or a short name changes:**

| Change | What happens |
|---|---|
| A short name | Formulas and lines follow |
| A state's name | Lines follow |
| A parent or a state goes away | Lines and formulas that name it keep their text and are marked, with **Remove this line**. All others stay |
| A new parent | Nothing changes until a line or a formula uses it. The panel says *Load isn't used yet* |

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
| No lowest, highest or unit | **Lowest**, **Highest**, **Unit** and **Whole numbers only**. **Lowest and Highest can stay empty**, as in every old node; then nothing is cut off. |
| A node with states can't depend on a number | It can: by limits ([States that depend on a number](#states-that-depend-on-a-number)), by a curve, or with your own table, which has a column for each step |
| *Confirm* saves only the combination that is showing. Choosing another one **discards what you typed**, without asking, and there is no Undo step | No button: it applies when you leave the field, and **Undo** takes it back |
| The distribution can't be written as text | **As text**, in the same language as MEBN's |
| From states to a number: not possible | It asks first if you had typed numbers, and names what goes away, also in other nodes ([Make a node a number](#make-a-node-a-number)). A new node with an untouched table changes without a question |

**Changing what it depends on**

| Today | New design |
|---|---|
| Adding or removing an arc, or a state of a parent, silently sets **every** average to 0, every variance to 1 and every multiplier to 0 | Everything that doesn't name the parent stays. A line or a formula that names a parent or a state that is gone keeps its text, marked as in [When something is wrong](#when-something-is-wrong), with **Remove this line**. |
| Allowed parents: chance nodes and continuous nodes. Others are refused with a message | Chance nodes of both kinds. A **decision** as a parent works like a parent with states. A **utility** node that depends on a number is refused, with the reason: *A utility node can't use a number yet. Put a node with states between them.* |
| A continuous node can only have continuous children | States and numbers can depend on it |

**Beliefs**

| Today | New design |
|---|---|
| No card and no result in the window: a network with one continuous node **doesn't compile**, and says *Junction tree cannot handle continuous nodes…* | The curve and the average on the card, and more in the panel ([Beliefs](#beliefs)) |
| In text mode, *Gaussian Mixture* prints an average and a variance: `C2=7.7,34.11`. It is marked as out of date, and evidence doesn't change its numbers | It stays as it is for old nodes. For the new ones, text mode prints the average, the standard deviation and the chance of each step. Taking *Gaussian Mixture* away would need its own yes from Rommel. |
| Evidence isn't possible in the window, because the network doesn't compile. In text mode it is accepted and changes nothing | **It is…** for a value ([What do you know about it?](#what-do-you-know-about-it)), **From… to…** for a part of the scale. What you type is never changed |
| Uncertain evidence: not possible | Not in the first version: the engine has no such evidence for numbers. For a reading that can be wrong, add a node *Reading* that depends on the number |
| Nothing says how good an answer is | A quiet **≈** on each answer that is close and not exact, and why in the panel. Nothing on an exact one. Screen readers say *approximate* |
| The probability of the evidence is shown for states | Not shown when a real number is observed, because it isn't a probability there. *How it was calculated…* says so. With **Whole numbers only** it is shown |
| A network with many nodes | Small boxes and one open card, as Core draws them ([Close, not exact](#close-not-exact)) |

**What happens to nodes from before**

| Today | New design |
|---|---|
| An old `.xml` file opens, its continuous nodes can be changed, and it saves again | **The same form stays** until the converter is there (#2914), and after that for a node it can't convert. Nobody loses a file. |
| A variance of 0 is accepted, so a node can be a plain formula of others | The new node needs a standard deviation above 0. An old node with 0 keeps the old form, and the converter says why. |
| Old files, the form, the web editor and the Assistant use the **variance** | The converter takes the square root, and says so once: *The numbers look different because UnBBayes now shows the standard deviation, not the variance.* |
| **Naive Bayes** in Data Mining makes a node with an average and a standard deviation for each class. Core's window shows them | They are still shown as today. Then the converter turns each one into a numeric node with one line for each class. Not in #2914 yet. |
| A Netica file (`.dne`) with levels opens as states: *0To10, 10To20* | The same. **A number** then offers these levels as **Shares you fill in**. |
| A `.net` file with a *continuous node* doesn't open: a raw error. The documentation says that it does | A bug of today, to be fixed by itself |

**Files, printing and the rest**

| Today | New design |
|---|---|
| `.xml` keeps everything. `.net` and `.dne` refuse to save a continuous node | A numeric node is saved in `.net` and `.xml` as states with extra lines. An older UnBBayes opens it as states, and **loses the numbers if it saves the file**. The documentation says so. `.dne` keeps the states only, and asks first. |
| Name, description, colour, size, alignment, distribution on the canvas | The same as for every chance node |
| *Print table* prints only the words *Mean* and *Variance* | It prints the lines of the distribution, as in [The distribution](#the-distribution) |
| The web editor shows the distribution, read-only, and says that beliefs need the desktop program | The same for old nodes. For new ones until #3361: the curve and the lines, read-only, and never the 32 states as a table to edit. |
| The Assistant and other tools can read a continuous node, and refuse to change or observe it | The same for old nodes. New ones: read, change and observe with #3360, with the same words for what is refused. |
| *Evaluate a network* refuses | Still refuses in the first version, and says so. Sampling, sensitivity and interval answers refuse a numeric node too, naming it. |
| Object-oriented networks: *not implemented yet* | The same |
| The old plug-in for continuous nodes (PROGNOS) can't be built | These nodes replace it. In MEBN they come with #2595 |

**What UnBBayes refuses, and its words**

| Today | New design |
|---|---|
| Text that isn't a number: *The values must be real numbers.* | In a field for a number: *Type a number.* Your text stays, with an outline. |
| — | A name that isn't known, in a formula ([When something is wrong](#when-something-is-wrong)), with a button if one name is close |
| — | Lowest above highest: *The lowest value must be below the highest.* Both fields get the outline |
| — | A value outside the lowest and the highest ([When something is wrong](#when-something-is-wrong)). Nothing is observed, and the evidence from before stays |
| — | *From* above *to*: *The first number must be the smaller one.* **Swap them** |
| — | A table that is too large ([Accuracy](#accuracy)). UnBBayes never takes fewer steps by itself: you press the button |
| — | A limit that would change a table you filled in: *Alarm has its own table with a column for each step, so the steps can't change. Edit the table of Alarm first.* |
| — | A limit that isn't an end of your own shares: *Load has steps that end at 20, 50 and 80 only. Use one of them.* |
| — | Evidence that is impossible: Core's own page and words |
| — | Evidence too extreme to calculate: *These observations are so unlikely together that UnBBayes can't calculate a reliable answer.* The beliefs from before stay |
| A negative variance is accepted | *The standard deviation must be above 0.* |

**Planned, and where it goes**

| Planned | Where it goes |
|---|---|
| Web editor (#3361) | The same words, card and panel. Not drawn yet: it gets its own pictures |
| MCP, for AI agents (#3360) | The same words for what is refused, and the sign *approximate* with every such answer |
| The converter for old nodes (#2914), Core 4.54.0 | A question when an old file opens: what changes, **Convert a copy** and **Keep as it is**. The file on the disk doesn't change until you save |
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
| Used for · 1 case · 6 cases · never used | Vale para · 1 caso · 6 casos · nunca usada |
| The first line that matches is used. Drag a line to move it. | Vale a primeira linha que combina. Arraste uma linha para movê-la. |
| Std. dev. 10: about 2 in 3 values fall between 85 and 105. | Desvio 10: cerca de 2 em cada 3 valores ficam entre 85 e 105. |
| These are starting numbers. They follow the lowest and the highest until you type your own. | Estes são números iniciais. Eles acompanham o mínimo e o máximo até você digitar os seus. |
| ✓ Kept between 0 and 200 °C | ✓ Mantida entre 0 e 200 °C |
| By limits · By a curve · My own table | Por limites · Por uma curva · Minha própria tabela |
| The chances change at a value of Temperature. | As chances mudam em um valor da Temperatura. |
| The chance grows little by little with Temperature. | A chance cresce aos poucos com a Temperatura. |
| below · from 90 °C up · any value · Add a limit | abaixo de · de 90 °C para cima · qualquer valor · Adicionar um limite |
| The average is 72.4 °C. In 9 of 10 cases it is between 56 and 95 °C. | A média é 72,4 °C. Em 9 de cada 10 casos, fica entre 56 e 95 °C. |
| Chance of 90 °C or more | Chance de 90 °C ou mais |
| What do you know about it? · Nothing yet · It is · From … to | O que você já sabe? · Nada ainda · É · De … a |
| ≈ Close, not exact | ≈ Próximo, não exato |
| For this answer, a calculation step also ends at 80 and at 92. Your network didn't change. | Para esta resposta, um passo de cálculo também termina em 80 e em 92. Sua rede não mudou. |
| Accuracy · 32 calculation steps · A step always ends at | Precisão · 32 passos de cálculo · Um passo sempre termina em |
| Temperature is too large to calculate: 33.6 million numbers. The limit is 4.2 million. | Temperatura é grande demais para calcular: 33,6 milhões de números. O limite é 4,2 milhões. |
| ! A name in the formula isn't known · Use Load | ! Um nome na fórmula é desconhecido · Usar Carga |
| This isn't used. Temperature goes from 0 to 200 °C. · Change the highest value | Isto não é usado. Temperatura vai de 0 a 200 °C. · Mudar o valor máximo |
| Make Faulty? a number? · Keep the states · Make it a number | Transformar Defeito? em número? · Manter os estados · Transformar em número |

*Desvio* stands for *desvio padrão*, which is the tooltip.

## Accessibility

- **The curve has a description:** the two sentences of the panel, *The average is 72.4 °C. In 9 of 10 cases it is between 56 and 95 °C.* Before and after evidence, both.
- **Tab** goes through a line from left to right, then to the next. **Alt+↑** and **Alt+↓** move the line. **Delete** on the handle removes it. A screen reader hears *Line 2 of 4, used for 2 cases*.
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
        +average() double
        +between(share) double[]
        +chanceFrom(value) double
        +approximate() boolean
    }
    class NumberCard {
        <<view>>
    }
    class KnownPanel {
        <<view>>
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
    NumericSummary ..> NumericPart : steps and beliefs
    NumberCard --> NumericSummary
    KnownPanel --> NumericSummary
```

- **`CaseLines` and `NumericSummary` don't know Swing.** They are tested without a window. The web editor (#3361) and MCP (#3360) use the same rules.
- **The panels are ordinary Swing panels without a window around them,** so 4.x puts them in its split pane and in a small window, and 5.0 in its columns. Nothing is drawn twice.
- **`EditNumericNode`** goes through the actions of [the action layer](../research/design/action-layer.md), so *Undo* works as for a table.
- **The old form** (`ContinuousNormalDistributionPane`) stays for old nodes and for those of Naive Bayes.

## Plan

For **Core 4.53.0**, in the window of 4.x (#2804), after #2803:

| Piece | Builds | Done when |
|---|---|---|
| 1 | *Values*, the scale, one line without *When*, and the change from states | A new node becomes a number and back; the question comes only when typed numbers would go away; Undo restores the network exactly |
| 2 | All lines, *All cases*, the picture, *As text* | Lines → text → lines gives the same lines, in a test with random distributions; what the lines can't show stays a text |
| 3 | States that depend on a number, the three ways | The example gives the numbers of the pictures within 0.5 points; the curve's formula matches its two points |
| 4 | Card, tree, small window, the three kinds of evidence, ≈ | `NumericSummary` agrees with direct integration on the example; evidence reads back exactly as typed |
| 5 | *Accuracy*, *too large*, and all that can be wrong | Each refusal in *What UnBBayes refuses, and its words* has a test for its words |
| 6 | Tutorial and user guide, English and Portuguese | A new user builds the machine and observes 88 °C from the tutorial alone |

If piece 5 is late, *Accuracy* can wait, but the refusals can't. For **Core 5.0** the same panels move to the new window.

## Risks

- **People read ≈ as "wrong".** The words are *close, not exact*, and the documentation shows the measured errors of #2803.
- **People trust an average too much.** A curve with two hills has an average where almost no values are. That is why the curve always stands beside it, and never the average alone in a card.
- **An older UnBBayes loses the numbers when it saves the file.** It can't be prevented there. The documentation and the release note say so.
- **The numbers in the pictures aren't UnBBayes's.** They come from a fine grid, and with 32 steps they can differ a little.

## Open questions

| Question | Who | Until then |
|---|---|---|
| Can the engine split the steps for one answer, also when a child has its own table? | Uber TL, #2803 | Drawn as yes |
| Does a decision node as a parent work in the engine? | Uber TL, #2803 | Refused with a reason if not: *Temperature can't depend on a decision yet* |
| Which file formats save a numeric node? | Core team, #2803 | `.net` and `.xml` |
| The nodes of Naive Bayes in the converter | PM, #2914 | They stay as they are |

## About the pictures

They are Swing components painted off screen, not a working program. The machine and the workshop are invented examples. Their numbers were calculated by adding up over a fine grid, and an independent reviewer calculated the main ones again. Source: `tools/design-mockups/NumericMockups.java`.

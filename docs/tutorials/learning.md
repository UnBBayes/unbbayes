# Learn a network from data

You give UnBBayes a table of 1,000 patients of a chest clinic and it learns a Bayesian network from it: first
which variables depend on which (the *structure*), then the probability tables. You then use the learned
network like any other: enter evidence and read the updated probabilities. It takes about ten minutes.

*Em português: [Aprender uma rede a partir de dados](../pt/aprendizagem.md).
Without the editor, from Java code: [Learn a network from data with the API](learning-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md): the data come from the same *Asia* network.

<!-- tutorial-test: unbbayes.docs.LearningPageTest -->
<!-- The test learns from the same file with the dialog's default settings (LearnerDefaults), then reads the
     edges table and the probabilities table from this page and from docs/pt/aprendizagem.md and checks them
     (#414, #443, #1086, #1906). -->

!!! success "Checked by a test"
    The learned edges and every probability on this page are recomputed from `Chest_Clinic.txt` on each build
    by [`LearningPageTest`](../../modules/unbbayes.learning/src/test/java/unbbayes/docs/LearningPageTest.java),
    so the numbers you see are the numbers UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the Learning plug-in

Learning is a plug-in. From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.learning-<version>-dist.zip` and unzip it into the `plugins/` folder of your UnBBayes folder. Start
UnBBayes again: the **Tools** menu now has **Learning**, **TAN**, **BAN** and **Virtual Evidence Learning**.

- **File > Open** of a network still opens it in the network editor, with no question about which reader to
  use. Before version 1.15.0 the plug-in asked "NET or NET (Dirichlet dist.)" for every `.net` file
  ([#1852](https://github.com/UnBBayes/unbbayes/issues/1852)). The Dirichlet reader now takes only the `.net`
  files that have count tables.
- The Learning windows follow the language of UnBBayes, English or Portuguese, and open centred on the UnBBayes
  window, which owns them ([#492](https://github.com/UnBBayes/unbbayes/issues/492)). The pictures of this page
  are in English; the [Portuguese tutorial](../pt/aprendizagem.md) shows the same windows in Portuguese.
- Since version 1.16.0 the four menu items have icons drawn as SVG
  ([#1806](https://github.com/UnBBayes/unbbayes/issues/1806)): they stay sharp at any display scale and follow
  the light or dark theme, as the core's own icons do.

![The Tools menu with the four Learning items, Virtual Evidence Learning, BAN, TAN and Learning, each with its icon](../assets/tutorials/learning-menu/light/tools-menu.png#only-light)
![The Tools menu with the four Learning items, Virtual Evidence Learning, BAN, TAN and Learning, each with its icon](../assets/tutorials/learning-menu/dark/tools-menu.png#only-dark)

## The data

The plug-in folder has the example `examples/Chest_Clinic.txt`
(`plugins/unbbayes.learning-<version>/examples/` in your UnBBayes folder,
[`modules/unbbayes.learning/examples/Chest_Clinic.txt`](../../modules/unbbayes.learning/examples/Chest_Clinic.txt)
in the source code). It is a text file with one patient per line and one column per variable, separated by
spaces or tabs; the first line has the variable names, in Portuguese:

```text
Asia      Tuberculose  Fumante        Cance          TbOrca         XRay           Bronquite      Dispneia
No_Visit    Absent     Smoker         Absent         False          Normal         Present        Present
No_Visit    Absent     Smoker         Absent         False          Normal         Absent         Absent
...
```

The plug-in also reads **CSV with a header row** (`.csv`, or any file whose first line has commas), as a
spreadsheet saves it. An empty cell is a missing value, and spaces inside a value become `_`, so the state
`No visit` is read as `No_visit`. A code such as `-99` for "unknown" is read as a state, not as missing: blank it
out first, or, from Java, declare it with `CsvDataSet.read(reader, "?", Set.of("-99"))`, which also counts each
column's missing values ([#1308](https://github.com/UnBBayes/unbbayes/issues/1308)).

A value is read as written, a plus sign included: `+1` and `-1` are two states named `+1` and `-1`. Before
version 1.15.0, `+1` was read as a state named `0.0`, and the rest of that row moved one column
([#1539](https://github.com/UnBBayes/unbbayes/issues/1539)).

| Column | Variable of *Asia* | States |
|---|---|---|
| Asia | A, visit to Asia | `No_Visit`, `Visit` |
| Tuberculose | T, tuberculosis | `Absent`, `Present` |
| Fumante | S, smoker | `Smoker`, `NonSmoker` |
| Cance | L, lung cancer | `Absent`, `Present` |
| TbOrca | E, tuberculosis or cancer | `False`, `True` |
| XRay | X, X-ray | `Normal`, `Abnormal` |
| Bronquite | B, bronchitis | `Present`, `Absent` |
| Dispneia | D, dyspnoea | `Present`, `Absent` |

The variables are those of the *Asia* network, so you can compare what UnBBayes learns with that network. The states of each variable are the values found in its column.

## 1. Choose the data and the variables

1. Choose **Tools > Learning**.
2. In the file dialog, open `Chest_Clinic.txt`.
3. The first dialog asks *Is this a compacted file (one column counts how many times each row occurs)?* This
   file has no such column: click **No**. (For a compacted file, click **Yes** and choose the count column; a
   column named `tot` or `count` comes chosen. That column is then not listed as a variable.)

![The question "Is this a compacted file?" with Yes and No buttons](../assets/tutorials/learning/light/01-compacted.png#only-light)
![The question "Is this a compacted file?" with Yes and No buttons](../assets/tutorials/learning/dark/01-compacted.png#only-dark)

4. The next dialog lists the columns, all checked: each checked column becomes a node. Keep them all and click
   **OK**.

![The UnBBayes - Learning dialog: the eight columns of Chest_Clinic.txt, all checked, and an OK button](../assets/tutorials/learning/light/02-variables.png#only-light)
![The UnBBayes - Learning dialog: the eight columns of Chest_Clinic.txt, all checked, and an OK button](../assets/tutorials/learning/dark/02-variables.png#only-dark)

## 2. Choose the algorithm

The next dialog sets how the structure is learned.

![The algorithm dialog: the variable order on the left; Scoring, GES and BIC on the right; Up, Down, Relations and Continue buttons; below them, greyed out, the PC-stable limit with its "No limit (may be slow)" option and the bootstrap options](../assets/tutorials/learning/light/03-algorithm.png#only-light)
![The algorithm dialog: the variable order on the left; Scoring, GES and BIC on the right; Up, Down, Relations and Continue buttons; below them, greyed out, the PC-stable limit with its "No limit (may be slow)" option and the bootstrap options](../assets/tutorials/learning/dark/03-algorithm.png#only-dark)

- **Paradigm**: *Scoring* searches for the structure with the best score; *IC* uses tests of conditional
  independence instead (algorithms PC-stable and PC-stable-DAG; see [PC-stable](#pc-stable) below). The
  older CBL-A and CBL-B are no longer in this list; they remain in the [API](learning-api.md).
- **Algorithm**: *GES*, the default, searches over equivalence classes instead of networks and needs no
  variable order; *GES_DAG* does the same search and picks one network of the class (see [GES](#ges) below).
  *K2* adds parents to each variable in turn, as long as the score improves; *B* adds the
  best arc anywhere in the network at each step. *HillClimbing* also deletes and reverses arcs and needs no
  order; *Tabu* goes on past the point where hill climbing stops, accepting a few worse steps to find a
  better network. *MMHC* first finds which variables are linked at all with independence tests, then
  hill climbs only among those links (see [MMHC](#mmhc) below).
- **Metric**: the score. *MDL* (minimum description length) rewards fitting the data and penalises
  complex tables; *GH* and *GHS* are Bayesian scores. *BIC*, the default, is MDL in natural logarithms, *AIC* penalises
  less and keeps more arcs, *BDEU* is a Bayesian score that gives equivalent networks the same score, and
  *K2* is GH in natural logarithms. The algorithm K2 keeps a parent only if it raises the score by more
  than 10 to the power of its parameter (1 by default). The natural-log scores are 2.3 times the base-10
  ones, so the same threshold is easier to pass and K2 may keep more arcs with them than with MDL or GH.
- **Variable order** (the list on the left): K2 only lets a variable have parents that come before it in this
  list. Select a variable and click **Up** or **Down** to move it. **Relations** lets you require arcs.
  K2 is the algorithm to choose when you know such an order, causes before effects. If you choose K2 and
  don't move any variable, UnBBayes warns that K2 will use the file's column order, which you haven't chosen,
  and offers **Use GES with BIC**, **Run K2 anyway** or **Set the order**.
- **Average over bootstrap resamples** (*Tabu* and *HillClimbing* only): learns the structure many times, on
  resamples of the data, and keeps the arcs most of them agree on. See [Bootstrap averaging](#bootstrap-averaging)
  below.

GES doesn't need the order, so you can leave the list as it is. Keep the defaults, **Scoring**, **GES** and
**BIC**, and click **Continue**.

Since version 1.16.0 ([#883](https://github.com/UnBBayes/unbbayes/issues/883)), *HillClimbing*, *Tabu* and *GES*
choose between two moves whose scores differ by less than 1e-9 in a fixed order, so rounding noise
never picks between networks that fit the data equally well, and the same data give the same network on every
computer. On data with such near-ties the network can differ from the one version 1.15.0 learned.

## 3. Check the learned structure

UnBBayes learns the structure and shows it in the **Edit the Learned Network** dialog. You can still add arcs
here with the first toolbar button. Since core 4.50.0 the dialog opens wide enough for the whole network
([#491](https://github.com/UnBBayes/unbbayes/issues/491)).

![The Edit the Learned Network dialog: the learned nodes, every arc with an arrow, two of them dashed, and two toolbar buttons](../assets/tutorials/learning/light/04-structure.png#only-light)
![The Edit the Learned Network dialog: the learned nodes, every arc with an arrow, two of them dashed, and two toolbar buttons](../assets/tutorials/learning/dark/04-structure.png#only-dark)

The Cance → Dispneia arc passes behind XRay: there is no arc into or out of XRay other than TbOrca → XRay. Drag XRay
down to see the arc on its own ([#2484](https://github.com/UnBBayes/unbbayes/issues/2484)).

The learned edges:

| From | To | Learned as |
|---|---|---|
| Cance | TbOrca | arc |
| Tuberculose | TbOrca | arc |
| TbOrca | XRay | arc |
| Bronquite | Dispneia | arc |
| Cance | Dispneia | arc |
| Cance | Fumante | dashed arc |
| Fumante | Bronquite | dashed arc |

**Dashed arcs.** GES returns an *equivalence class*: the networks that fit any data equally well. The five
solid arcs point the same way in every network of the class. Cance–Fumante and Fumante–Bronquite don't: the
data can't tell which way they point. The probability tables need a direction for every arc, so UnBBayes
picks one network of the class, the same one it gives from Java: Cance → Fumante → Bronquite. It draws those
two arcs dashed, and holding the mouse over one says why. You don't have to do anything with them.

You can reverse a dashed arc with a click. Click Cance → Fumante, for example, and it becomes Fumante → Cance:
smoking then causes cancer and bronchitis, as in the *Asia* network, and the network is still in the class,
so it fits the data exactly as well. The one thing the data rule out is pointing both dashed arcs at Fumante,
which would make smoking a common effect of cancer and bronchitis; if your clicks take the network out of the
class like that, UnBBayes warns you when you go on, and learns the tables anyway
([#1906](https://github.com/UnBBayes/unbbayes/issues/1906)). The rest of this page keeps the network as it
comes. Reversing Cance → Fumante changes the probabilities of section 4 a little: the tables are learned with a small prior count, which adds
up differently when the arc points the other way.

Compare the edges with the *Asia* network, `A → T`, `S → L`, `S → B`, `T → E`, `L → E`, `E → X`, `B → D` and
`E → D`:

- six of its eight arcs are found, two of them as undirected edges;
- `Asia → Tuberculose` is missing: only 11 of the 1,000 patients visited Asia, too few to show that the
  visit matters;
- `Cance → Dispneia` takes the place of `TbOrca → Dispneia`: tuberculosis is so rare in the data that
  "tuberculosis or cancer" is almost always the same as "cancer", and the data can't tell them apart.

More data, or a **Relations** constraint, fixes both. Learning finds what the data support, not
necessarily the true causes.

If you know an order, as here (the columns already go from causes to effects: visit to Asia, tuberculosis,
smoking, cancer, then their effects), K2 is the other way: choose **K2** and **MDL**, answer **Run K2
anyway** to the warning, and K2 learns the same seven connections, each with an arrow: the solid arcs as
above, and the two dashed ones pointing away from Fumante, the other network of the class mentioned above.

## 4. Learn the probabilities and use the network

Click the second toolbar button, **Rebuild net structure and return to edit mode**. UnBBayes learns each
probability table from the counts in the data and opens the network, named **learned net**, already compiled:
the evidence tree on the left, the nodes with their probabilities on the right.

![The learned net window, compiled: every node with the probabilities of its states](../assets/tutorials/learning/light/05-learned.png#only-light)
![The learned net window, compiled: every node with the probabilities of its states](../assets/tutorials/learning/dark/05-learned.png#only-dark)

Now a patient's X-ray is abnormal. In the evidence tree, under **XRay**, double-click **Abnormal**, then click
**Propagate evidence**.

![After XRay = Abnormal and Propagate evidence: Cance is Present with 46.17%](../assets/tutorials/learning/light/06-xray.png#only-light)
![After XRay = Abnormal and Propagate evidence: Cance is Present with 46.17%](../assets/tutorials/learning/dark/06-xray.png#only-dark)

| Node | State | Before | Given XRay = Abnormal |
|---|---|---|---|
| Asia | Visit | 1.10 % | 1.10 % |
| Tuberculose | Present | 0.70 % | 4.81 % |
| Fumante | Smoker | 48.67 % | 62.80 % |
| Cance | Present | 5.89 % | **46.17 %** |
| TbOrca | True | 6.45 % | 51.50 % |
| XRay | Abnormal | 12.13 % | 100.00 % |
| Bronquite | Present | 43.92 % | 47.98 % |
| Dispneia | Present | 41.63 % | 58.20 % |

The learned network gives answers close to the *Asia* network of
[Your first Bayesian network](../get-started/first-network.md#4-enter-evidence-and-read-the-posteriors), which
gives 48.87 % for lung cancer after a positive X-ray. The visit to Asia doesn't change, though: without the
`Asia → Tuberculose` arc, the learned network can't reason from tuberculosis back to the visit.

To keep the network, choose **File > Save as...** and save it as a `.net` file.

**The note *learned from a file*.** From version 1.18.0 of the plug-in, the network has a note with the names of the
columns you used and a random number. It doesn't have the file's name, the number of rows or any value. With the note, a
later version of the Assistant can ask you before an online model sees a network learned from your data. **The Assistant
doesn't ask yet.** UnBBayes 4.52 doesn't save the note either, so it is gone when you open the network again. A later
version saves it with the network. The names of the columns then stay in the note, also after you delete their nodes.
Before you share a network, open its file in a text editor and search for `FromFile`.

**Missing values.** A data file marks a missing value with `?` (the plug-in's `examples` folder has
`contact-lenses_missing.txt`). The probability tables are then learned with EM over the whole network: each
round propagates every incomplete row through the network and counts what its known values make likely, until
the tables stop changing. So a row with an unknown parent still counts, by what its other values say about that
parent. This is the EM of `ParameterFitter` ([Learn a network from data with the API](learning-api.md)); Tools > Learning
uses it since version 1.14.10 of the plug-in (issue [#803](https://github.com/UnBBayes/unbbayes/issues/803)).
The structure search still fills in missing values one family at a time. `Chest_Clinic.txt` has no missing
values, so the numbers above don't change.

## PC-stable

*PC-stable* (paradigm *IC*) removes the arc between two variables when a G-squared test finds them
independent given some of their neighbours, then orients arcs only where the data decide the direction
(v-structures and Meek's rules). The **Parameter** box is the significance level: leave it empty for 0.05,
or type a smaller value such as 0.01 to keep more arcs. The result is the *equivalence class*: an arc whose
direction the data cannot tell is drawn dashed, pointing the way of one network of the class, and you can
reverse it ([section 3](#3-check-the-learned-structure)). *PC-stable-DAG* also picks one network of the class,
and draws all its arcs solid. The result does not
depend on the order of the variables. PC-stable needs more data than the scores do: on this Asia example it
finds the true structure only from about 100,000 rows, because visiting Asia changes tuberculosis, and
tuberculosis changes "either", only a little. A test needs at least 5 rows for each of its
degrees of freedom before it can keep an arc, so on wide data with few rows PC-stable drops arcs it has too
little data for, and finishes in seconds where it could run for more than half an hour. The window shows this limit under the
algorithm list; tick **No limit (may be slow)** to test every pair anyway, or type `0.01, rows=10` in the
**Parameter** box for another limit (`rows=0` is the same as no limit).

![The algorithm dialog with the paradigm IC and PC-stable chosen: below the algorithm list the PC-stable limit, 5 rows per degree of freedom, and its "No limit (may be slow)" option are enabled](../assets/tutorials/learning/light/07-pcstable.png#only-light)
![The algorithm dialog with the paradigm IC and PC-stable chosen: below the algorithm list the PC-stable limit, 5 rows per degree of freedom, and its "No limit (may be slow)" option are enabled](../assets/tutorials/learning/dark/07-pcstable.png#only-dark)

## GES

*GES* (greedy equivalence search, paradigm *Scoring*) adds arcs while the score rises, then removes them
while the score rises, but it moves between *equivalence classes*, the sets of networks that fit any data
equally well, instead of between single networks. Like PC-stable it returns the class: an arc whose
direction the data cannot tell is given a direction that adds no new v-structure, the same in the dialog and
from Java ([#1672](https://github.com/UnBBayes/unbbayes/issues/1672),
[#1906](https://github.com/UnBBayes/unbbayes/issues/1906)), and the dialog draws it dashed so you can reverse
it. *GES_DAG* also picks one network of the class, and draws all its arcs solid. GES is the dialog's default
since version 1.15.0 of the plug-in ([#1083](https://github.com/UnBBayes/unbbayes/issues/1083));
[section 3](#3-check-the-learned-structure) shows its dashed arcs on this tutorial's data. Use a score that gives equivalent networks the same
score: *BIC*, *MDL*, *AIC* or *BDEU* (not *GH* or *K2*). The **Parameter** box may hold `maxMoves=N` to stop
after N steps, and `turning=0` to leave out the turning phase; leave it empty otherwise. Since version 1.16.0
of the plug-in ([#1091](https://github.com/UnBBayes/unbbayes/issues/1091)), after adding and removing edges GES
also tries reversing each arc the class compels, and repeats the three phases while any of them improves the
score, so it can leave a class where adding and removing edges alone get stuck. It also re-scores only the
moves near the last change, which makes it several times faster on networks of Alarm's size. The variable order does not matter, and the **Relations** button's
required and forbidden arcs are kept. On data sampled from the Asia network, GES with BIC finds the true
class from about 50,000 rows; on the 37-variable Alarm network it finds 44 of the 46 arcs from 10,000 rows,
in a fraction of a second.

## MMHC

*MMHC* (max-min hill climbing, paradigm *Scoring*, [#832](https://github.com/UnBBayes/unbbayes/issues/832))
combines both approaches. First, for each variable, G-squared
tests find its candidate neighbours: the variables that stay dependent on it whatever subset of the others
is held fixed. Two variables can be joined only if each is a candidate of the other. Then hill climbing
with the chosen **Metric** adds, deletes and reverses arcs, but only between joined variables. The search
is much smaller, and on small samples usually more accurate: on 2,000 cases of the 37-variable Alarm
network it finds a structure 22 arc changes from the true one with BDEU, where hill climbing over every
arc is 63 changes away. Required and forbidden arcs (**Relations**) still hold; a required arc is kept
even if the tests did not join its variables.

The **Parameter** box takes options separated by commas: `alpha=0.01` sets the tests' significance level
(0.05 by default; smaller keeps fewer links), `maxCond=3` limits how many variables a test may hold fixed,
and `tabu=10` runs tabu search instead of hill climbing. Leave it empty for the defaults.

## Bootstrap averaging

One run gives one network, and some of its arcs may be there only because of the particular cases that
happened to be in the file. *Bootstrap averaging* ([#1863](https://github.com/UnBBayes/unbbayes/issues/1863))
learns the structure many times, each time from a *resample* of the data (as many cases as the file has, drawn
with replacement, so some cases come twice and others not at all), and keeps the connections that appear in
most of the learned networks. Each arc points the way most of those networks point it; an arc the data
cannot orient is given a direction that adds no new v-structure, and you can still reverse it in the next
dialog.

Tick **Average over bootstrap resamples** in the algorithm dialog. It is offered for *Tabu* and
*HillClimbing*, with the **Metric** and **Parameter** you chose, and greyed out for the other algorithms.
Three options:

- **Resamples** (default 50): how many networks to learn. More resamples give steadier results and take
  longer.
- **Arc-strength threshold** (default 0.5): the share of the networks a connection must appear in to be
  kept, from 0 up to (not including) 1. 0.5 keeps the connections found in more than half; a higher value
  keeps fewer arcs, the ones the data are surest of.
- **Seed** (default 1): the seed of the random draws. The same data, options and seed always give the same
  network; change it to see how much the result depends on the draws.

It costs about *resamples* times one run: the progress bar counts the resamples, and **Cancel run** stops
the run and leaves you in the dialog, with nothing learned. A compacted file counts each row as many times as
its count column says, so it gives the same network as the same data written out in full. Bootstrap
averaging needs complete data: with missing values (`?`), untick it.

On the [learning benchmark](../developer/learning-benchmark.md) of 28 December 2026, with 10,000 cases, tabu search with BIC and
bootstrap averaging over 50 resamples (threshold 0.5, the defaults here) came a little closer to the true network than tabu search run
once on the largest network, Alarm (37 variables): 20.7 arc changes away against 23.0. On Insurance (27 variables) the two were level
(28.3 and 28.7), and on Sachs (11 variables) averaging was further away (17.3 against 6.3). GES with BIC, the default learner, was closer than both on
Alarm (9.0) and Insurance (27.3). Each number is a mean over 3 seeds
([results](../developer/learning-benchmark-results.md)). On Alarm, averaging took 6.5 seconds instead of 0.1.

The [API](learning-api.md#how-sure-is-each-arc-bootstrap-arc-strength) gives the same networks (the window runs
`BootstrapArcStrength` over the same search), and also each arc's strength and direction, so you can see how sure
the data are about each one.

## Train a network with uncertain clues

**Tools > Virtual Evidence Learning** fills in the tables of a network that you already have, from records in which each clue is
a number instead of a state: the chance, from 0 to 1, that the clue is true. Such numbers come, for example, from a detector.
The network needs an arc from the class to each clue. The CSV file has the class in its first column:

```text
Kind,Fast,Large
car,0.9,0.2
car,0.7,0.1
truck,0.2,0.95
```

Each record is a case of its own. For a class state with *n* records, the learned probability that a clue is true is
(1 + the sum of its numbers) / (2 + *n*); here P(Fast is true | Kind = car) = (1 + 0.9 + 0.7) / (2 + 2) = 0.65. The tables that the
network had before don't count.

**Which state counts as true.** The state whose whole name is *true*, *t*, *yes*, *1*, *verdadeiro*, *sim*, *present* or
*presente*, if the clue has exactly one such state; capitals don't matter. *1* counts only beside *0*, and *t* only beside *f*,
when the clue has just those two states. Otherwise, for example with *low* and *high*, the
window asks once, before it changes any table, and names each such clue with the state that its numbers will count for: the
first state that has *true* in its name or is named *T* or *yes*, else the last state. If that is the wrong state, choose *Cancel* and rename the right one to
*true* ([#4532](https://github.com/UnBBayes/unbbayes/issues/4532)). A Java program gets a warning instead, and can name the
state with `setTrueState`. An empty cell, or a value that isn't a number from 0 to 1, is skipped and listed in a message.

**The menu command works from version 1.18.1.** In every version before, it stopped with an error right after the network was
chosen ([#4521](https://github.com/UnBBayes/unbbayes/issues/4521)). **If you trained a network from a Java program** with a version
before 1.18.1, train it again: the numbers of all records of a class were multiplied, which gave wrong tables without a message
([#4238](https://github.com/UnBBayes/unbbayes/issues/4238)).

## Learn from a program or an assistant

Since version 1.16.0 ([#1088](https://github.com/UnBBayes/unbbayes/issues/1088)) the same learning is also three
actions of the core's action layer, the calls that the MCP server, the Assistant and Java programs share:
`load_data` reads this tutorial's file (or a CSV file), `learn_network` learns the structure and the tables, as
this dialog does, and `fit_cpts` learns only the tables of a network you already have, such as one you drew.
Without a prior, `fit_cpts` adds one case to every cell of a table, as this dialog does; its `pseudocount` sets
another number, such as `1e-6` to get almost the plain frequencies of the data
([#2451](https://github.com/UnBBayes/unbbayes/issues/2451)). The
[API tutorial](learning-api.md#learn-through-the-action-layer) runs the three actions on `Chest_Clinic.txt`.

## Next steps

- [Learn a network from data with the API](learning-api.md): the same steps from Java code.
- [Learning](../wiki/unbbayes-learning.md): the other algorithms, TAN and BAN, missing values and compacted
  files.
- [Inference and learning algorithms](../reference/algorithms.md).

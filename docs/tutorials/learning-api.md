# Learn a network from data with the API

This is [Learn a network from data](learning.md) without the editor: a Java program that reads the same 1,000
patients, learns the structure and the probability tables with the same settings, and asks the learned network
the same question. Use it to learn networks in your own programs, or from many data files at once.

*Em português: [Aprender uma rede a partir de dados com a API](../pt/aprendizagem-api.md).*

<!-- api-tutorial: plugin=unbbayes.learning main=LearnFromData args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Learning ZIP,
     runs it and compares its output with the Output block, on every build (#414, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the Learning
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The Learning plug-in, `unbbayes.learning-<version>-dist.zip` from the same release, unzipped into the
  `plugins/` folder ([Install the Learning plug-in](learning.md#install-the-learning-plug-in)). Its jar,
  `plugins/unbbayes.learning-<version>/unbbayes.learning-<version>.jar`, has the learning classes, and its
  `examples/` folder has the data, `Chest_Clinic.txt` (described in [The data](learning.md#the-data)).

## The program

Save it as `LearnFromData.java` in your UnBBayes folder.

```java title="LearnFromData.java"
import java.io.File;
import java.util.Locale;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Learns a Bayesian network from Chest_Clinic.txt, then asks it a question. */
public class LearnFromData {

    public static void main(String[] args) throws Exception {
        // 1. Read the data: one case per line, one column per variable, the names in the first line
        File data = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(data, null);
        System.out.println("Read " + reader.getCaseNumber() + " cases of "
                + reader.getVariablesList().size() + " variables.");

        // 2. Learn the structure with K2 and the MDL metric on the column order (Tools > Learning
        //    defaults to GES with BIC since Learning 1.15.0, #1083)
        TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
        learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
                reader.getCaseNumber(), reader.isCompacted());
        learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "K2", "MDL", "" });
        learner.buildNet(true);

        // 3. Learn the probability tables of that structure from the same data
        learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(),
                reader.getRepeatingRows(), reader.getCaseNumber());
        ProbabilisticNetwork net = learner.getLearnedNet();
        System.out.println("Learned arcs:");
        for (Edge arc : net.getEdges()) {
            System.out.println("  " + arc.getOriginNode().getName() + " -> " + arc.getDestinationNode().getName());
        }

        // 4. Compile: the probability of every state before any evidence
        JunctionTreeAlgorithm inference = new JunctionTreeAlgorithm(net);
        inference.run();
        float[][] before = new float[net.getNodeCount()][];
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            before[i] = new float[node.getStatesSize()];
            for (int s = 0; s < node.getStatesSize(); s++) {
                before[i][s] = node.getMarginalAt(s);
            }
        }

        // 5. Enter an abnormal X-ray and propagate it
        ProbabilisticNode xray = (ProbabilisticNode) net.getNode("XRay");
        xray.addFinding(stateIndex(xray, "Abnormal"));
        inference.propagate();

        System.out.println("Probabilities before and after the evidence XRay = Abnormal:");
        System.out.println(String.format("%-12s %-10s %8s %10s", "Node", "State", "Before", "After"));
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            for (int s = 0; s < node.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "%-12s %-10s %6.2f %% %8.2f %%",
                        node.getName(), node.getStateAt(s), 100 * before[i][s], 100 * node.getMarginalAt(s)));
            }
        }
    }

    private static int stateIndex(ProbabilisticNode node, String state) {
        for (int i = 0; i < node.getStatesSize(); i++) {
            if (node.getStateAt(i).equals(state)) {
                return i;
            }
        }
        throw new IllegalArgumentException(node.getName() + " has no state " + state);
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*" LearnFromData.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*" LearnFromData \
    plugins/unbbayes.learning-<version>/examples/Chest_Clinic.txt
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines on
the error output first; they are harmless.

```text title="Output"
Read 1000 cases of 8 variables.
Learned arcs:
  Fumante -> Cance
  Cance -> TbOrca
  Tuberculose -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
  Cance -> Dispneia
Probabilities before and after the evidence XRay = Abnormal:
Node         State        Before      After
Asia         No_Visit    98.90 %    98.90 %
Asia         Visit        1.10 %     1.10 %
Tuberculose  Absent      99.30 %    95.22 %
Tuberculose  Present      0.70 %     4.78 %
Fumante      Smoker      48.70 %    62.93 %
Fumante      NonSmoker   51.30 %    37.07 %
Cance        Absent      94.02 %    53.44 %
Cance        Present      5.98 %    46.56 %
TbOrca       False       93.47 %    48.14 %
TbOrca       True         6.53 %    51.86 %
XRay         Normal      87.79 %     0.00 %
XRay         Abnormal    12.21 %   100.00 %
Bronquite    Present     43.92 %    48.02 %
Bronquite    Absent      56.08 %    51.98 %
Dispneia     Present     41.67 %    58.36 %
Dispneia     Absent      58.33 %    41.64 %
```

This program learns with **K2** and MDL; the [GUI tutorial](learning.md) learns with **GES** and BIC, the default
of **Tools > Learning** since Learning 1.15.0. So the two give different results, and each is right for its own
algorithm: GES leaves Cance — Fumante and Fumante — Bronquite undirected (dashed arcs in
[step 3](learning.md#3-check-the-learned-structure)), and after XRay = Abnormal it gives Cance = Present 46.17 %
([step 4](learning.md#4-learn-the-probabilities-and-use-the-network)) where this program gives 46.56 %. Compare a
run of this program with the Output above, and the editor with its own steps. Choosing *Scoring*, *K2* and *MDL* in
the GUI's algorithm dialog runs the same learner as this program (it passes the same four strings, see step 2 of
*How it works* below). To learn with GES from code, see
[GES: search over equivalence classes](#ges-search-over-equivalence-classes) below ([#2572](https://github.com/UnBBayes/unbbayes/issues/2572)).

## How it works

1. **Read the data.** `TextModeConstructionController` reads the file: the first line gives the variable
   names, every other line a case. It makes one `LearningNode` per column, whose states are the values in that
   column, and a matrix of state indexes. The second argument, `null` here, can be a network whose nodes fix
   the states each variable may take. Since version 1.15.0 it also reads comma-separated files with a header
   row; see [Read a CSV file](#read-a-csv-file).
2. **Learn the structure.** `TextModeLearningToolkit` is the learning code of **Tools > Learning** without
   its dialogs. `setParadigmAlgorithmMetricParam` takes the choices of the algorithm dialog: the paradigm
   (`Scoring` or `IC`), the algorithm (`K2`, `B`, `HillClimbing`, `Tabu`, `GES`, `GES_DAG` or `MMHC`; `CBL-A`,
   `CBL-B`, `PC-stable` or `PC-stable-DAG` for IC; since version 1.15.0, CBL-B without a variable order orients
   its edges so that no directed cycle appears, [#391](https://github.com/UnBBayes/unbbayes/issues/391)), the metric (`MDL`, `GH`, `GHS`, `BDEU`, `BIC`, `AIC` or `K2`) and a
   parameter (empty for the default). K2 follows the order of the columns and keeps a parent only if the score
   rises by more than 10 to the power of the parameter; `BIC`, `AIC` and `K2` are natural logarithms, 2.3 times the base-10 `MDL` and `GH`, so the same
   threshold lets more arcs through. See [Choose the score and the search](#choose-the-score-and-the-search).
   `buildNet(true)` adds the arcs to the learning nodes. In code nothing is chosen for you: the program
   passes the four strings. **Tools > Learning** starts on GES with BIC since version 1.15.0, the best single
   learner on the benchmark, and warns before running K2 on a variable order nobody chose
   ([#1083](https://github.com/UnBBayes/unbbayes/issues/1083)). This program keeps K2 because the order of
   Chest_Clinic.txt's columns follows the causes. Undirected edges, which GES, PC-stable and CBL-B leave
   when the data can't tell a direction, come out of `buildNet` oriented as one DAG of their equivalence
   class, with no new v-structure ([#1672](https://github.com/UnBBayes/unbbayes/issues/1672)).
3. **Learn the probabilities.** `runParameterLearning` fills each node's table from the counts in the data,
   as the **Rebuild net structure and return to edit mode** button does. Until then every table is uniform.
   `getLearnedNet()` is the result, an ordinary `ProbabilisticNetwork`: save it with `new NetIO().save(file, net)`.
4. **Compile.** `JunctionTreeAlgorithm.run()` builds the junction tree and computes every marginal,
   `getMarginalAt(state)`.
5. **Enter evidence and propagate.** `addFinding(state)` sets XRay to Abnormal and `propagate()` updates the
   marginals, as **Propagate evidence** does.

To try another algorithm, change the four strings: for example `{ "Scoring", "B", "GHS", "" }`.

## Read a CSV file

Since version 1.15.0 the reader takes comma-separated files with a header row
([#1084](https://github.com/UnBBayes/unbbayes/issues/1084)). A file is read as CSV when its name ends in `.csv` or
its first line has a comma, so `new TextModeConstructionController(new File("survey.csv"), null)` works as it
does for a `.txt` file. `CsvDataSet` (in `unbbayes.learning.io`) turns the CSV into the whitespace table the
learners read. It follows RFC 4180 quoting, drops Excel's byte order mark, and turns spaces inside a value into
`_`, so `"No visit"` becomes the state `No_visit`. An empty field is a missing value. Other markers, such as
`-99` or `NA`, count as missing only when you declare them
([#1308](https://github.com/UnBBayes/unbbayes/issues/1308)); a category such as `None` stays a state unless declared.
`CsvDataSet.read` counts each column's missing values, which helps before you learn.

<!-- api-tutorial: plugin=unbbayes.learning main=ReadCsv -->

```java title="ReadCsv.java"
import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Set;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.io.CsvDataSet;
import unbbayes.prs.bn.LearningNode;

/** Reads a comma-separated file with a header row, with -99 declared as a missing value. */
public class ReadCsv {

    public static void main(String[] args) throws Exception {
        // a small export: a quoted value with a space, an empty field, and -99 for "not asked"
        String csv = "Visit,Smoker,Cancer\n"
                + "\"No visit\",yes,absent\n"
                + "Visit,no,absent\n"
                + "\"No visit\",,present\n"
                + "Visit,yes,-99\n";
        File file = File.createTempFile("survey", ".csv");
        file.deleteOnExit();
        Files.write(file.toPath(), csv.getBytes(StandardCharsets.UTF_8));
        Set<String> missing = Collections.singleton("-99");

        // 1. What the reader will make of it: missing values per column
        CsvDataSet.Reading reading = CsvDataSet.read(new StringReader(csv), "?", missing);
        System.out.println("Missing values: " + reading.getMissingCounts());

        // 2. Read it for learning: the header names the variables
        TextModeConstructionController reader = new TextModeConstructionController(
                CsvDataSet.open(file, "?", missing), null);
        System.out.println("Read " + reader.getCaseNumber() + " cases");
        for (LearningNode variable : reader.getVariablesList()) {
            StringBuilder states = new StringBuilder();
            for (int s = 0; s < variable.getStatesSize(); s++) {
                states.append(s == 0 ? "" : ", ").append(variable.getStateAt(s));
            }
            System.out.println("  " + variable.getName() + ": " + states);
        }
    }
}
```

```text title="Output"
Missing values: {Visit=0, Smoker=1, Cancer=1}
Read 4 cases
  Visit: No_visit, Visit
  Smoker: yes, no
  Cancer: absent, present
```

Missing values are not states: the learners skip them, and `ParameterFitter` uses EM for them (next section).

## Add what you know: constraints, priors, counts and missing values

Data alone often aren't enough: rare cases are missing, and a search can point arcs the wrong way. When you
(or a language model) know something about the domain, give it to the learner. The second program learns from
the same file with four kinds of knowledge (issue [#737](https://github.com/UnBBayes/unbbayes/issues/737)):

- **Arc constraints.** `StructureConstraints` holds arcs the network must have (`require`), arcs it must not
  have (`forbid`, or `forbidEither` for both directions) and an order of the variables, either total
  (`setOrder`) or in tiers (`addTier`): no arc may go from a later tier to an earlier one. Hill climbing
  applies all of them; K2 applies the arcs and takes its variable order from the tiers. Give them to
  `TextModeLearningToolkit.setStructureConstraints`, or to `new LocalSearchToolkit(false, ..., constraints)`
  (hill climbing) and `new K2(..., constraints)` directly. The old `HillClimbing` class is deprecated since
  1.15.0 and goes in 2.0.0 ([#889](https://github.com/UnBBayes/unbbayes/issues/889)): it learns the same
  networks. Other algorithms reject them.
- **A prior from a network's tables.** `ParameterFitter` learns the tables of a fixed structure. With
  `setPrior(network, weight)` each table column is a Dirichlet prior made of that network's numbers, worth
  `weight` cases: the fitted probability is `(count + weight × prior) / (cases + weight)`. With few cases the
  result stays near the prior; as cases grow, the data win. The prior network may be the network being fitted.
  The default is add-one smoothing, as **Tools > Learning** does; `setUniformPrior(0)` gives plain frequencies.
- **Counts.** `fitFromCounts(node, counts)` sets a table from a table of counts, one row per parent
  configuration (the first parent's state changes fastest), with the same prior. `fit(columns, rows, counts)`
  also takes a count per row, so the result of a `GROUP BY` query is data too.
- **Missing values.** In `fit`, a missing value is `-1` in the matrix (`?`, empty or `null` in rows of state
  names). Rows with missing values are filled in by EM: each round propagates every distinct incomplete row
  through the network with its current tables and adds the expected counts, until the tables stop changing.
  The report says how many rows had missing values and how many rounds EM took, and `getCounts(node)` gives
  the counts each table was made from. **Tools > Learning** and `TextModeLearningToolkit.runParameterLearning`
  use this same EM for their tables (issue [#803](https://github.com/UnBBayes/unbbayes/issues/803)), and save
  these counts as the network's count tables.

<!-- api-tutorial: plugin=unbbayes.learning main=LearnWithKnowledge args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="LearnWithKnowledge.java"
import java.io.File;
import java.util.Arrays;
import java.util.Locale;

import unbbayes.learning.ParameterFitter;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Learns Chest_Clinic.txt with what an expert knows: arc constraints, a prior, counts, missing values. */
public class LearnWithKnowledge {

    public static void main(String[] args) throws Exception {
        File data = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(data, null);
        int[] counts = reader.isCompacted() ? reader.getRepeatingRows() : null;

        // 1. What we know before looking at the data: causes before effects, and two arcs
        StructureConstraints knowledge = new StructureConstraints()
                .addTier(Arrays.asList("Asia", "Fumante"))
                .addTier(Arrays.asList("Tuberculose", "Cance", "Bronquite"))
                .addTier(Arrays.asList("TbOrca"))
                .addTier(Arrays.asList("XRay", "Dispneia"))
                .require("Asia", "Tuberculose")    // too rare in the data to be found
                .forbid("Cance", "Dispneia");      // breathlessness comes through TbOrca

        // 2. Hill climbing with BDeu, under that knowledge, then the tables from the data
        TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
        learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
                reader.getCaseNumber(), reader.isCompacted());
        learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "HillClimbing", "BDEU", "" });
        learner.setStructureConstraints(knowledge);
        learner.buildNet(true);
        learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(),
                reader.getRepeatingRows(), reader.getCaseNumber());
        ProbabilisticNetwork net = learner.getLearnedNet();
        System.out.println("Learned arcs:");
        for (Edge arc : net.getEdges()) {
            System.out.println("  " + arc.getOriginNode().getName() + " -> " + arc.getDestinationNode().getName());
        }

        // 3. The data alone say little about tuberculosis after a visit to Asia: 10 visits, no case
        ParameterFitter fitter = new ParameterFitter(net);
        fitter.setUniformPrior(0);                 // maximum likelihood
        fitter.fit(reader.getVariablesList(), reader.getMatrix(), counts);
        print(net, "Data alone (maximum likelihood)");

        // 4. An expert says 5% after a visit, and that this is worth 20 cases
        ProbabilisticNode tb = (ProbabilisticNode) net.getNode("Tuberculose");
        tb.getProbabilityFunction().setValue(new int[] { state(tb, "Present"), state(net, "Asia", "Visit") }, 0.05f);
        tb.getProbabilityFunction().setValue(new int[] { state(tb, "Absent"), state(net, "Asia", "Visit") }, 0.95f);
        fitter.setPrior(net, 20);                  // the network's current numbers are the prior
        System.out.println(fitter.fit(reader.getVariablesList(), reader.getMatrix(), counts));
        print(net, "Data with the expert's prior");

        // 5. A published table of counts for XRay given TbOrca (False, then True; Normal before Abnormal)
        fitter.setUniformPrior(1);
        fitter.fitFromCounts("XRay", new double[][] { { 950, 50 }, { 2, 98 } });
        ProbabilisticNode xray = (ProbabilisticNode) net.getNode("XRay");
        System.out.println(String.format(Locale.ROOT, "P(XRay = Abnormal | TbOrca = True) = %.4f from counts",
                xray.getProbabilityFunction().getValue(new int[] { state(xray, "Abnormal"), state(net, "TbOrca", "True") })));

        // 6. Missing values: hide smoking in every third case; EM fills it in from the other columns
        int[][] partial = new int[reader.getMatrix().length][];
        int fumante = reader.getVariablesList().get(2).getPos();
        for (int row = 0; row < partial.length; row++) {
            partial[row] = reader.getMatrix()[row].clone();
            if (row % 3 == 0) {
                partial[row][fumante] = -1;
            }
        }
        fitter.setUniformPrior(1);
        System.out.println(fitter.fit(reader.getVariablesList(), partial, counts));
        ProbabilisticNode smoker = (ProbabilisticNode) net.getNode("Fumante");
        System.out.println(String.format(Locale.ROOT, "P(Fumante = Smoker) = %.4f with a third of it hidden",
                smoker.getProbabilityFunction().getValue(new int[] { state(smoker, "Smoker") })));
    }

    private static void print(ProbabilisticNetwork net, String title) {
        ProbabilisticNode tb = (ProbabilisticNode) net.getNode("Tuberculose");
        float present = tb.getProbabilityFunction().getValue(
                new int[] { state(tb, "Present"), state(net, "Asia", "Visit") });
        System.out.println(String.format(Locale.ROOT, "%s: P(Tuberculose = Present | Asia = Visit) = %.4f",
                title, present));
    }

    private static int state(ProbabilisticNetwork net, String node, String state) {
        return state((ProbabilisticNode) net.getNode(node), state);
    }

    private static int state(ProbabilisticNode node, String state) {
        for (int i = 0; i < node.getStatesSize(); i++) {
            if (node.getStateAt(i).equals(state)) {
                return i;
            }
        }
        throw new IllegalArgumentException(node.getName() + " has no state " + state);
    }
}
```

Compile and run it as the first program, with `LearnWithKnowledge` in place of `LearnFromData`.

```text title="Output"
Learned arcs:
  Asia -> Tuberculose
  Fumante -> Cance
  Cance -> TbOrca
  Tuberculose -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
  TbOrca -> Dispneia
Data alone (maximum likelihood): P(Tuberculose = Present | Asia = Visit) = 0.0000
Fitted 8 tables from 1000 rows
Data with the expert's prior: P(Tuberculose = Present | Asia = Visit) = 0.0333
P(XRay = Abnormal | TbOrca = True) = 0.9706 from counts
Fitted 8 tables from 1000 rows; 334 rows with missing values, EM converged in 6 iterations
P(Fumante = Smoker) = 0.4952 with a third of it hidden
```

What the output shows:

1. With the causal tiers, the arc from Asia and the forbidden arc from Cance to Dispneia, hill climbing learns
   the eight arcs of the network the data came from. K2 without them, in the first program, missed
   Asia -> Tuberculose and drew Cance -> Dispneia.
2. Ten patients visited Asia and none had tuberculosis, so the data alone say 0%.
3. The expert's 5%, worth 20 cases, against 0 of 10 cases: (0 + 20 × 0.05) / (10 + 20) = 3.33%.
4. From the published counts, 98 of 100, with add-one smoothing: (98 + 1) / (100 + 2) = 97.06%.
5. With smoking hidden in 334 cases, EM estimates 49.5% smokers; all 1,000 cases give 48.7%.

`ParameterFitter` changes the network's tables in place, and leaves it compiled when EM ran. Its `Report`
lists the nodes fitted, the columns that matched no node, and any node whose prior fell back to uniform
because the prior network has other parents or states for it.

## Choose the score and the search

Since issue [#829](https://github.com/UnBBayes/unbbayes/issues/829) the scores and the local searches are also
classes of their own, for programs that hold their data as arrays of state indexes:

- **Scores** (`unbbayes.learning.score`). `Scores.parse` reads `BIC`, `AIC`, `K2` or `BDEU` (`BDEU:10` sets
  the equivalent sample size). They are natural logarithms, larger is better, as in bnlearn and pgmpy. A
  `DataScore` scores a `DiscreteData` table (one column per variable, optional row weights) and keeps every
  family's score in a cache, so a search rescores only what a move changes. `-1` marks a missing value, and
  a row with one is left out of every family (`getDroppedRowCount` says how many), so all families are
  scored on the same rows. Fill missing values in first if you need those rows.
  MDL is BIC and GH is K2 in base-10 logarithms; the old names still work in `setParadigmAlgorithmMetricParam`.
- **Searches** (`unbbayes.learning.search`). `TabuSearch` applies the best move that is not tabu, even a
  worse one, and returns the best network it saw; `HillClimbingSearch` climbs and, with `setRestarts`,
  perturbs the best network with a few random moves and climbs again. Both take the `StructureConstraints`
  above, a parent limit, a start network and candidate parents. The result has the parents, the score and
  the score after every move (`getTrace`).

```java
DiscreteData data = new DiscreteData(names, arities, rows, null); // rows[r][c]: state index; rows with -1 are left out
DecomposableScore bic = new DataScore(data, Scores.parse("BIC"));
SearchResult tabu = new TabuSearch(bic).setTabuSize(10).setMaxNoImprovement(10)
        .setConstraints(constraints).setMaxParents(4).search();
SearchResult climb = new HillClimbingSearch(bic).setRestarts(10).setPerturbation(3).setSeed(1).search();
System.out.println(tabu);              // score, arcs and moves
int[][] parents = tabu.getParents();   // parents[i]: the parents of column i
```

In `TextModeLearningToolkit` the same searches are the algorithm `Tabu`, and `HillClimbing` with options in
the parameter: `{ "Scoring", "Tabu", "BIC", "tabu=10, maxNoImprovement=10" }` or
`{ "Scoring", "HillClimbing", "BDEU:10", "restarts=10, perturb=3, seed=1" }`. Without options, `HillClimbing`
gives the same networks as before, with each node's parents in the same order. On 2,000 cases sampled from the Alarm network, tabu search with BIC ends at -20,544 against
hill climbing's -20,688, and its network is 27 arc changes from Alarm's instead of 42.

Since 1.16.0 ([#883](https://github.com/UnBBayes/unbbayes/issues/883)) hill climbing, tabu search and GES
replace the best move found so far only by one that beats it by more than 1e-9. Scores that are equal in exact
arithmetic, such as BDeu's for two equivalent networks, can differ in the last bits of a `double`; the fixed
order now decides between such moves, not the noise, so the result is the same on every platform. On data with
such near-ties the networks can differ from 1.15.0's: on 5,000 cases sampled from Asia, hill climbing's
structural Hamming distance to the true network went from 2 to 1 with BDeu, and from 9 to 1 with MDL.

## PC-stable without the toolkit

The PC-stable learner (`unbbayes.learning.constraint`) also works on a plain matrix of state indexes, and
returns the equivalence class (a CPDAG) instead of changing learning nodes:

```java
// rows[r][v] is the state index of variable v in row r (-1 if missing); arities[v] its number of states
ContingencyTest test = new ContingencyTest(rows, arities, null, ContingencyTest.Statistic.G_SQUARED);
PCStable pc = new PCStable(test, Arrays.asList(names)).setAlpha(0.01);
Pdag cpdag = pc.learn();
System.out.println(cpdag.getEdges());        // e.g. [A -- T, B -> D, ...]; "--" is undirected
Pdag dag = cpdag.toDag().getDag();           // one DAG of the class, every edge directed
```

`ContingencyTest` is the G-squared or chi-squared test of conditional independence, with the degrees of
freedom adjusted for empty cells; `pc.getSepset("A", "E")` gives the set that separated two variables.
On wide or sparse data, bound the cost: `pc.setMinRowsPerDegreeOfFreedom(5)` treats a test with fewer than
5 rows per degree of freedom as "not enough data" (independence), as the learning dialog does, and
`pc.setMaxConditioningSize(3)` stops at conditioning sets of 3 variables. `PCStable` sets neither by default.

If you score the same data too, build the test from the `DiscreteData` of the scores
([#888](https://github.com/UnBBayes/unbbayes/issues/888), since 1.16.0), so tests and scores count the same rows
with the same weights:

```java
DiscreteData data = new DiscreteData(names, arities, rows, weights);  // weights: row counts, or null
ContingencyTest test = ContingencyTest.fromData(data, ContingencyTest.Statistic.G_SQUARED);
```

`DiscreteData` has already left out the rows with a missing value (`data.getRows()`, `data.getWeights()`), so
every test counts the same complete rows as every score; a test built from the plain matrix instead skips only
the rows missing one of the variables it tests. MMHC builds its tests and its score this way from one
`DiscreteData`. The p-values of both statistics come from commons-math3's chi-squared distribution.

## GES: search over equivalence classes

Greedy equivalence search (issue [#830](https://github.com/UnBBayes/unbbayes/issues/830), Chickering 2002)
moves between Markov equivalence classes instead of networks: it inserts arcs while the score rises, then
deletes them while it rises, and returns the class as a CPDAG, the same `Pdag` type PC-stable returns. It
works with any `DecomposableScore`; use a score-equivalent one (`BIC`, `AIC` or `BDEU`). It takes the
`StructureConstraints` above and a parent limit, and breaks ties by variable name, so the column order does
not matter.

```java
DecomposableScore bic = new DataScore(data, Scores.parse("BIC"));
GreedyEquivalenceSearch.Result ges = new GreedyEquivalenceSearch(bic)
        .setConstraints(constraints)             // optional
        .search();
System.out.println(ges.getCpdag().getEdges()); // e.g. [A -- T, B -> D, ...]; "--" is undirected
Pdag dag = ges.getDag();                       // one DAG of the class
double[] trace = ges.getTrace();               // the score after every Insert, Delete and Turn
```

Since 1.16.0 ([#1091](https://github.com/UnBBayes/unbbayes/issues/1091)) GES has a turning phase: after the
forward (Insert) and backward (Delete) phases it reverses compelled arcs while that raises the score, and runs
the three phases again until a round makes no step (`getTurns()`, `getRounds()`). `setTurning(false)` gives
Chickering's two phases, once each. GES also caches its operators: after a step only the targets whose
neighbourhood changed are enumerated and scored again (`getOperatorsReused()`), with the same result as
`setOperatorCaching(false)`. On Alarm with 1,000 rows it scores about 14,000 operators instead of 90,000.

In `TextModeLearningToolkit` it is the algorithm `GES` or `GES_DAG`, with any metric. `AlgorithmController`
leaves the class's undirected edges as mutual parents for `GES`, and `buildNet` then orients them as one DAG
of the class (since 1.15.0, [#1672](https://github.com/UnBBayes/unbbayes/issues/1672)); `GES_DAG` gives
that DAG directly; the parameter may be `maxMoves=N` and `turning=0` (no turning phase). Parents the variables already
have are kept as required arcs. On data sampled from Alarm (37 variables, 10,000 cases), GES with BIC
finds 44 of the 46 edges with 4 extra in about 0.15 seconds, and ends at a higher BIC than hill climbing
and tabu search.

## MMHC without the toolkit

`MaxMinHillClimbing` (`unbbayes.learning.search`, issue [#832](https://github.com/UnBBayes/unbbayes/issues/832))
learns a skeleton with max-min parents and children (`MaxMinParentsChildren`, G-squared tests), then runs
hill climbing or tabu search with any score above, adding arcs only inside the skeleton:

```java
MaxMinHillClimbing mmhc = new MaxMinHillClimbing(names, arities, rows, null) // null: no row counts
        .setAlpha(0.05).setScore(Scores.parse("BDEU:10")).setTabu(true)
        .setConstraints(constraints);
SearchResult result = mmhc.learn();
boolean[][] skeleton = mmhc.getSkeleton();   // [x][y]: whether the tests joined x and y
System.out.println(result + ", " + mmhc.getTestCount() + " tests");
```

Rows with a missing value are left out of both phases. In `TextModeLearningToolkit` it is the algorithm
`MMHC`, with options such as `{ "Scoring", "MMHC", "BIC", "alpha=0.01, tabu=10" }` (`maxCond=N` limits the
conditioning sets). On 2,000 cases of Alarm it scores about 180 families where hill climbing over every
arc scores over 3,000, and its network is 25 arc changes from Alarm's with BIC instead of 36.

## How sure is each arc? Bootstrap arc strength

One data set gives one learned network, but not how much each arc depends on the particular cases that
happened to be in the file. The bootstrap answers that ([#833](https://github.com/UnBBayes/unbbayes/issues/833)):
`BootstrapArcStrength` draws many resamples of the data (as many cases as the file has, with replacement), learns
a structure from each, and counts how often each pair of variables is connected (the *strength*) and, when it
is, how often the arc points each way (the *direction*). These are the numbers of R bnlearn's `boot.strength`.
The connections found in more than half of the networks make the *averaged network*.
The algorithm dialog of Tools > Learning learns the averaged network too, for tabu search and hill climbing
([Bootstrap averaging](learning.md#bootstrap-averaging)); `AveragedNetworkLearner` gives the same network from code.

<!-- api-tutorial: plugin=unbbayes.learning main=BootstrapArcs args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="BootstrapArcs.java"
import java.io.File;
import java.util.Locale;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.UnBBayesLearner;
import unbbayes.learning.bootstrap.ArcStrength;
import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.learning.bootstrap.BootstrapArcStrength;

/** How sure are the data about each arc? Learns 200 networks from resamples of Chest_Clinic.txt. */
public class BootstrapArcs {

    public static void main(String[] args) throws Exception {
        // 1. Read the data, as in LearnFromData, and keep it as a table of state indexes
        File file = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(file, null);
        Dataset data = Dataset.fromLearningData(reader.getVariablesList(), reader.getMatrix(),
                reader.getRepeatingRows(), reader.isCompacted());

        // 2. Learn with K2 and MDL (in the file's column order) on 200 resamples drawn with seed 1
        ArcStrengths strengths = new BootstrapArcStrength(UnBBayesLearner.k2(), data)
                .setReplicates(200).setSeed(1).run();

        // 3. Each connection seen in at least 10% of the networks, in its more frequent direction;
        //    "--" when both directions are equally frequent
        System.out.println(String.format("%-26s %8s %10s", "Arc", "Strength", "Direction"));
        for (ArcStrength arc : strengths.list()) {
            boolean tie = arc.getDirection() == 0.5;
            if (arc.getStrength() >= 0.1 && (arc.getDirection() > 0.5 || tie && arc.getFrom().compareTo(arc.getTo()) < 0)) {
                System.out.println(String.format(Locale.ROOT, "%-26s %8.2f %10.2f",
                        arc.getFrom() + (tie ? " -- " : " -> ") + arc.getTo(), arc.getStrength(), arc.getDirection()));
            }
        }

        // 4. The averaged network: the connections found in more than half of the networks
        Dag averaged = strengths.averagedNetwork(0.5);
        System.out.println("Averaged network:");
        for (int[] arc : averaged.arcs()) {
            boolean undirected = averaged.hasEdge(arc[0], arc[1]);
            if (!undirected || arc[0] < arc[1]) {
                System.out.println("  " + averaged.getName(arc[0]) + (undirected ? " -- " : " -> ")
                        + averaged.getName(arc[1]));
            }
        }
    }
}
```

Compile and run it as `LearnFromData` above, with `BootstrapArcs` in place of `LearnFromData`. It takes under a
second. The output:

```text title="Output"
Arc                        Strength  Direction
Bronquite -> Dispneia          1.00       1.00
Cance -> TbOrca                1.00       0.99
TbOrca -> XRay                 1.00       0.99
Fumante -> Bronquite           1.00       0.51
Cance -- Fumante               0.99       0.50
Tuberculose -> TbOrca          0.98       1.00
Cance -> Dispneia              0.56       1.00
TbOrca -> Dispneia             0.43       1.00
Averaged network:
  Tuberculose -> TbOrca
  Fumante -- Cance
  Fumante -> Bronquite
  Cance -> TbOrca
  Cance -> Dispneia
  TbOrca -> XRay
  Bronquite -> Dispneia
```

How to read it:

- **Strength 1.00** means every one of the 200 networks has the connection: the data are sure of it.
- **Asia → Tuberculose is missing**: it is in fewer than 10% of the networks. With 11 visits to Asia in 1,000
  patients, the data cannot show the link, whatever the search.
- **Dyspnoea's second parent is uncertain**: `Cance → Dispneia` (0.56) and `TbOrca → Dispneia` (0.43) share the
  networks between them, because tuberculosis is so rare that "tuberculosis or cancer" is almost "cancer". A
  single run shows one of the two arcs and hides the doubt; here the doubt shows up as two medium strengths.
- **Direction** is counted on each network's equivalence class (as bnlearn does), so it says what the *data*
  decide. `Fumante → Bronquite` comes out of K2 that way every time, because Fumante is earlier in the file, but
  its direction is 0.51: the data cannot tell it from `Bronquite → Fumante`. A direction near 1, as for
  `Bronquite → Dispneia`, comes from a v-structure the data do show. `Cance -- Fumante` is undecided (0.50),
  so the averaged network leaves it undirected.

Options: `setReplicates` (default 200), `setSeed` (default 1; the same seed gives the same result),
`setSampleSize` (cases per resample), `setOrder` (the variable order for K2) and `setCpdag(false)` to count the
arcs as the learner returns them. Any learner works: `UnBBayesLearner.b()`, `tabuBic()`, `hillClimbingBdeu()`, or
your own `StructureLearner`. `averagedNetwork(t)` keeps the connections with strength above `t`, in their more
frequent direction; if those directions would close a cycle, the weakest arc of the cycle is left undirected.
`averagedNetwork(t, 0.75)` orients only the arcs whose direction is above 0.75 and leaves the others undirected,
which avoids v-structures the data do not show (see the benchmark page).
`writeCsv` writes the whole table. The data must be complete: a missing value stops `Dataset.fromLearningData`.
How well the strengths match the truth on the benchmark networks is on the
[learning benchmark](../developer/learning-benchmark.md#bootstrap-arc-strength) page.

## Stop a search that runs too long

Since version 1.15.0, `K2` and the old `HillClimbing` class can be stopped while they search
([#1687](https://github.com/UnBBayes/unbbayes/issues/1687)). Give the constructor a `CancelFlag`, and call
`cancel()` on it from any thread. The search checks the flag before every score, so it stops within one score.
Then the constructor throws `LearningCancelledException`, an unchecked exception. Before it throws, it puts
every variable's parent list back as it was, so no half-learned network is left behind. Interrupting the thread
that runs the search has the same effect, so an executor with a timeout needs no flag:

```java
CancelFlag flag = new CancelFlag();
Future<?> run = executor.submit(() -> new K2(variables, matrix, counts, cases, "MDL", "", compacted, null, flag));
// ... later, from the user interface or a timer:
flag.cancel();          // or run.cancel(true), which interrupts the thread
```

The program below cancels the flag before the search starts, so its output is always the same. Then it runs the
search with no flag (`null`) to the end.

<!-- api-tutorial: plugin=unbbayes.learning main=CancelLearning args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="CancelLearning.java"
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import unbbayes.learning.CancelFlag;
import unbbayes.learning.K2;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.prs.Node;

/** Stops a K2 search with a CancelFlag, then runs it to the end. */
public class CancelLearning {

    public static void main(String[] args) throws Exception {
        File data = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(data, null);
        List<Node> variables = new ArrayList<Node>(reader.getVariablesList());

        // 1. A flag that is already cancelled: the search stops at its first score
        CancelFlag flag = new CancelFlag();
        flag.cancel();
        try {
            new K2(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),
                    "MDL", "", reader.isCompacted(), null, flag);
        } catch (LearningCancelledException cancelled) {
            System.out.println(cancelled.getMessage() + "; arcs left behind: " + arcs(variables));
        }

        // 2. No flag (null): the search runs to the end
        new K2(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),
                "MDL", "", reader.isCompacted(), null, null);
        System.out.println("K2 finished with " + arcs(variables) + " arcs");
    }

    private static int arcs(List<Node> variables) {
        int arcs = 0;
        for (Node variable : variables) {
            arcs += variable.getParents().size();
        }
        return arcs;
    }
}
```

```text title="Output"
The learning was cancelled; arcs left behind: 0
K2 finished with 7 arcs
```

**Tools > Learning** has its own **Cancel run** button for bootstrap runs; see the
[Learning tutorial](learning.md#bootstrap-averaging).

### Give a search a time budget

Since 1.16.0 ([#1090](https://github.com/UnBBayes/unbbayes/issues/1090)) hill climbing, tabu search, GES and MMHC
take a `LearningBudget`: a deadline, plus an optional `CancelFlag`. A cancel and a deadline end a run differently:

- **The deadline passes:** the search stops at its next check and **returns the best network it has so far**.
  `isStoppedEarly()` on the result says so. That network is valid: it is acyclic, it keeps the required arcs,
  and it has no forbidden arc.
- **The flag is cancelled, or the thread is interrupted:** the search throws `LearningCancelledException`, as
  above.

The searches check the budget before every candidate move, scored operator or independence test, so a run usually
goes past its deadline by about one such unit. Some work between the checks is not bounded: GES still finishes
enumerating its operators and applies the constraints' orientations at the end. A budget that has already run out
(`ofMillis(0)`) gives the start network, with the required arcs.

Since 1.17.0, interrupting the thread also stops hill climbing, tabu search, GES and MMHC with
`LearningCancelledException`, even with no budget set. Before, only K2 and the old `HillClimbing` class saw an
interrupt.

```java
CancelFlag flag = new CancelFlag();                  // optional: cancel() still throws
LearningBudget budget = LearningBudget.ofSeconds(30).withCancelFlag(flag);
SearchResult result = new HillClimbingSearch(bic).setBudget(budget).search();
if (result.isStoppedEarly()) {
    System.out.println("time is up; best so far: " + result);
}
GreedyEquivalenceSearch.Result ges = new GreedyEquivalenceSearch(bic)
        .setBudget(LearningBudget.ofSeconds(30)).search();   // ges.isStoppedEarly()
SearchResult mmhc = new MaxMinHillClimbing(names, arities, rows, null)
        .setBudget(LearningBudget.ofSeconds(30)).learn();     // one budget for the skeleton and the search
```

Since 1.17.0, K2 takes it through `K2.withBudget(...)`, which returns the run, so `isStoppedEarly()` can be read. When the deadline
passes, the variables K2 finished keep the parents it chose, and the ones it had not reached keep their start. The
toolkits and `AlgorithmController` have the same overloads: a constructor that ends with a `LearningBudget`, and
`AlgorithmController.isStoppedEarly()`. The other algorithms (`AlgorithmController.supportsBudget` says which) run
without a deadline. The bootstrap (`BootstrapArcStrength.setBudget`) checks the budget between resamples. The first
resample always runs, and then the strengths are over the resamples it finished (`ArcStrengths.isStoppedEarly()`,
`getReplicates()`).

The deadline starts when the budget is made, so make a new budget for each run. One budget that several steps
share bounds their time together. MMHC stops in its skeleton phase if the deadline passes there: no arc may be
added then, and the result is the start network.

## One request, one run, one result (preview)

!!! note "Preview"
    The classes in `unbbayes.learning.api` are new in Learning 1.18.0 and can still change until Learning 2.0.

These classes do all the steps above in the same way for every method: read the data, say what you know, learn, see how
sure each arc is, correct the arcs and make the network. None of them needs a window.

<!-- api-tutorial: plugin=unbbayes.learning main=LearnAndReview args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="LearnAndReview.java"
import java.io.File;
import java.util.Locale;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.*;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Learns the arcs of Chest_Clinic.txt, says how sure each one is, and corrects them. */
public class LearnAndReview {

    public static void main(String[] args) throws Exception {
        // 1. The data: a table with the names in its first row
        LearningData data = LearningData.read(new File(args.length > 0 ? args[0] : "Chest_Clinic.txt"));

        // 2. What to learn, and what you already know. The rest keeps the recommended values
        LearningRequest request = LearningRequest.of(data)
                .knowledge(new StructureConstraints().require("Asia", "Tuberculose").forbid("XRay", "Cance"))
                .resamples(200) // the default; 0 finds only the arcs, which is much faster
                .build();

        // 3. Learn. Another thread can call run.stopAndKeep() or run.cancel()
        LearningRun run = new LearningRun(request);
        run.setListener(progress -> {
            if (progress.getResamplesDone() % 100 == 0) {
                System.out.println(progress);
            }
        });
        LearningResult result = run.learn();
        System.out.println("Arcs:");
        for (LearnedArc arc : result.getArcs()) {
            System.out.println(String.format(Locale.ROOT, "  %s -> %s  %.0f%%%s", arc.getFrom(), arc.getTo(),
                    100 * arc.getStrength().getAsDouble(),
                    arc.isRequired() ? ", required" : arc.isOpen() ? ", could point either way" : ""));
        }
        System.out.println("Left out:");
        for (LeftOutPair pair : result.getLeftOut()) {
            if (pair.getStrength() >= 0.05) {
                System.out.println(String.format(Locale.ROOT, "  %s -> %s  %.0f%%", pair.getFrom(), pair.getTo(),
                        100 * pair.getStrength()));
            }
        }

        // 4. Correct it, and make the network
        ReviewModel review = new ReviewModel(result);
        review.leaveOutBelow(0.8);
        review.direct("Fumante", "Bronquite");
        ProbabilisticNetwork network = review.createNetwork();
        System.out.println("After the review:");
        for (LearnedArc arc : review.getArcs()) {
            System.out.println("  " + arc.getFrom() + " -> " + arc.getTo() + (arc.isOpen() ? ", could point either way" : ""));
        }
        System.out.println(network.getNodeCount() + " variables, " + network.getEdges().size() + " arcs");
    }
}
```

It takes about two seconds. The output:

```text title="Output"
DATA
ARCS
SHARES: 0 of 200
SHARES: 100 of 200
SHARES: 200 of 200
Arcs:
  Asia -> Tuberculose  100%, required
  Cance -> Fumante  73%, could point either way
  Tuberculose -> TbOrca  100%
  Cance -> TbOrca  100%
  TbOrca -> XRay  100%
  Fumante -> Bronquite  100%, could point either way
  Cance -> Dispneia  51%
  Bronquite -> Dispneia  100%
Left out:
  TbOrca -> Dispneia  48%
  TbOrca -> Fumante  15%
  XRay -> Fumante  13%
  Cance -> Bronquite  5%
After the review:
  Asia -> Tuberculose
  Tuberculose -> TbOrca
  Cance -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
8 variables, 6 arcs
```

How to read it:

- **The arcs** come from all the rows. **The percentage** says in how many of the 200 resamples the two variables were
  connected, in either direction. It says nothing about the direction.
- **Could point either way:** the data and what you know fit the other direction just as well.
- **Left out:** pairs that some resamples connected, but that have no arc.
- **`leaveOutBelow(0.8)`** took out *Cance → Fumante* (73%) and *Cance → Dispneia* (51%). A lower value brings them back.
  An arc that you required, drew or directed always stays. Confirming an arc that isn't open changes nothing, so that
  arc can still go. `review.undo()` takes back one step.
- **`review.checkDirections()`** says whether the arcs still fit the data as well as the learned ones, after you turned
  some. If they don't, it names the variables in the way and has directions that fit. `useDirectionsThatFit()` takes them.
- **`review.getCompeting(arc)`** gives the variables that could have been the parent instead. *Cance → Dispneia* competes
  with *TbOrca → Dispneia*, because the columns TbOrca and Cance differ in only 6 of the 1,000 rows.
- **`comesBefore("Fumante", "Cance")`,** beside `require` and `forbid`, only rules out the arc back. `request.check()` finds
  what you require and what comes before what when they make a circle, and names its variables.

More choices:

- **Large data:** 200 resamples take about as long as finding the arcs 200 times. Use fewer, or `resamples(0)` for the
  arcs alone. `run.stopAndKeep()`, from any thread, returns what is there so far. `run.cancel()` makes `learn()` throw a
  `LearningCancelledException`.
- **No percentages:** `result.getNoShares()` says why. For example, resamples need rows without missing values.
- **Another method:** `.method(LearningMethod.TABU)`, for example. `request.check()` tells you which choices the method
  doesn't use, and what would stop the run.
- **A column that counts the rows:** `LearningData.from(file).countColumn("count").read()`.

## Learn through the action layer

Since Learning 1.16.0 the same learning runs as three actions of the core's
[action layer](../developer/action-layer.md#learning-from-data), the calls the MCP server, the Assistant and
the web service share ([#1088](https://github.com/UnBBayes/unbbayes/issues/1088)). Each takes and returns
JSON, and errors come back as a `code` and a hint, never as an exception:

- `load_data` keeps a data set in the session, read from a file (`path`: a `.csv` file with a header row, or the
  learning text format of `Chest_Clinic.txt`) or given inline (`columns` and `rows`). `missing` lists values that
  mean missing, such as `-99`. A session reads files only in the folders it allows (`session.setFileAccess`).
- `learn_network` learns a structure and its tables from it. It accepts `algorithm` (GES by default, `K2`,
  `HillClimbing`, `Tabu` or `MMHC`), `order`, `required_arcs` and `forbidden_arcs`, and opens the result in the session.
  Since 1.17.0 ([#1090](https://github.com/UnBBayes/unbbayes/issues/1090)) it also accepts `time_limit_seconds`: the
  whole call's time, the session's learning limit by default. The search gets 80% of it, and when that runs out it
  keeps the best network it has found (see [Give a search a time budget](#give-a-search-a-time-budget)). The result
  then says `"stopped_early": true`, and the network is still a whole one, with every table. The option needs core
  4.51.0 or later: core 4.50.0's `learn_network` refuses it with the code `invalid_arguments` and learns nothing. On
  that core, leave the option out; the search then has no deadline of its own. With `MMHC`, a time limit that is too
  short can give a network with no arcs, or only the required ones: when the time runs out in its first phase, the
  tests, it hasn't added any arc yet.
- `fit_cpts` learns the tables of the network open now and keeps its structure. Use it for a structure you or a
  language model drew; `prior_weight` keeps the current tables as a prior worth that many cases per row. Without a
  prior, every cell gets one case of smoothing, so no probability is 0 for want of a case; `pseudocount` sets
  another number (`1e-6` is close to the plain frequencies, for comparing with another tool's maximum-likelihood fit).

You don't register anything: with the Learning jar on the class path, `ActionRegistry.standard()` finds the
learner and adds the three actions. The search stops at its deadline with what it has, so `learn_network` fails with
the code `timeout` only if the whole call still runs past `time_limit_seconds` (the session's learning limit, 120 s
by default, `session.setLearnTimeoutSeconds`). The session is then left as it was.

<!-- api-tutorial: plugin=unbbayes.learning main=LearnWithActions args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="LearnWithActions.java"
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/** Learns a network through the action layer: load_data, learn_network, fit_cpts and query. */
public class LearnWithActions {

    public static void main(String[] args) throws Exception {
        // the Learning jar is on the class path, so the standard registry has the learning actions
        ActionRegistry actions = ActionRegistry.standard();
        NetworkSession session = new NetworkSession();

        // 1. load_data: a file whose first line names the columns, then one case per line
        //    (inline data works too: "columns" and "rows" in place of "path")
        String file = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt").getAbsolutePath();
        JSONObject data = new JSONObject().put("name", "chest").put("path", file);
        System.out.println(run(actions, session, "load_data", data).getSummary());

        // 2. learn_network: K2 with a causal order, and one arc ruled out
        JSONObject learn = new JSONObject().put("algorithm", "K2")
                .put("order", new JSONArray("[\"Asia\", \"Fumante\", \"Tuberculose\", \"Cance\", \"Bronquite\","
                        + " \"TbOrca\", \"XRay\", \"Dispneia\"]"))
                .put("forbidden_arcs", new JSONArray("[[\"Asia\", \"Bronquite\"]]"));
        JSONObject learned = run(actions, session, "learn_network", learn).getData();
        JSONArray arcs = learned.getJSONArray("arcs");
        for (int i = 0; i < arcs.length(); i++) {
            System.out.println("  " + arcs.getJSONArray(i).getString(0) + " -> " + arcs.getJSONArray(i).getString(1));
        }

        // 3. fit_cpts: learn the tables again, the current ones worth 10 cases per row
        System.out.println(run(actions, session, "fit_cpts", new JSONObject().put("prior_weight", 10)).getSummary());

        // 4. query: the chance of cancer (column Cance) for a smoker
        JSONObject query = new JSONObject().put("targets", new JSONArray().put("Cance"))
                .put("evidence", new JSONObject().put("Fumante", "Smoker"));
        JSONObject cancer = run(actions, session, "query", query).getData().getJSONArray("posteriors").getJSONObject(0);
        int present = cancer.getJSONArray("states").toList().indexOf("Present");
        System.out.printf("P(Cance = Present | Fumante = Smoker) = %.3f%n",
                cancer.getJSONArray("probabilities").getDouble(present));
    }

    private static ActionResult run(ActionRegistry actions, NetworkSession session, String name, JSONObject args) {
        ActionResult result = actions.run(session, name, args);
        if (!result.isOk()) {
            throw new IllegalStateException(result.toString());
        }
        return result;
    }
}
```

```text title="Output"
Loaded chest from Chest_Clinic.txt: 1000 rows of 8 variables.
  Fumante -> Cance
  Cance -> TbOrca
  Tuberculose -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
  Cance -> Dispneia
Fitted 8 tables from chest (1000 rows, the current tables worth 10 cases per row).
P(Cance = Present | Fumante = Smoker) = 0.099
```

The order keeps every arc pointing from cause to effect. K2 finds no arc out of `Asia`: in this sample, a visit to
Asia changes the chance of tuberculosis too little to pay for the extra table.

## Which classes you can build on: the public API

Since Learning 1.17.0 ([#1720](https://github.com/UnBBayes/unbbayes/issues/1720)), the classes that other modules
build on carry the `@PublicApi` mark (`unbbayes.learning.PublicApi`). Within a major version of Learning their public
and protected members stay as they are, so code written against them keeps compiling. A new member may appear, but
none is removed or changed before Learning 2.0.0. The marked classes are:

- the scores in `unbbayes.learning.score`: `DecomposableScore`, `LocalScore`, `BDeuScore`, `BayesianDirichletScore`,
  `CachedDecomposableScore` and `DiscreteData`;
- `unbbayes.learning.StructureConstraints`, the required and forbidden arcs and the order;
- `unbbayes.learning.io.LearningDataSetIO`, which reads data files.

Everything else in the module is internal and may change in any release. The mark is kept at run time, so a
program or a build check can ask for it:

```java
import unbbayes.learning.PublicApi;
import unbbayes.learning.score.BDeuScore;
import unbbayes.learning.search.HillClimbingSearch;

System.out.println(BDeuScore.class.isAnnotationPresent(PublicApi.class));          // true: safe to build on
System.out.println(HillClimbingSearch.class.isAnnotationPresent(PublicApi.class)); // false: internal, may change
```

The module's own tests keep the promise: `PublicApiTest` compares each marked class's signatures with
`src/test/resources/unbbayes/learning/public-api.txt` and fails on any difference.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Learning](../wiki/unbbayes-learning.md): TAN, BAN, missing values and compacted files.

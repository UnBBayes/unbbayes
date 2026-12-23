# Learn a decision tree with the API

This is [Learn a decision tree with UnBMiner](data-mining.md) without the editor: a Java program that reads the
same 14 days of weather, learns the same ID3 decision tree, measures how many days it classifies right and
decides for a new day. Use it to learn trees in your own programs, or from many data files at once.

*Em português: [Aprender uma árvore de decisão com a API](../pt/mineracao-de-dados-api.md).*

!!! warning "Experimental"
    The data-mining plug-in is **experimental**: this program works and is tested, but the plug-in's API is
    old and some of it is broken (see [Known issues](data-mining.md#known-issues)).

<!-- api-tutorial: plugin=unbbayes.datamining main=LearnDecisionTree args=modules/unbbayes.datamining/examples/weather.nominal.arff -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed data-mining ZIP,
     runs it and compares its output with the Output block, on every build (#507, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the
    data-mining plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it,
    runs it and checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The data-mining plug-in, `unbbayes.datamining-<version>-dist.zip`, and the Learning plug-in it needs,
  `unbbayes.learning-<version>-dist.zip`, from the same release, unzipped into the `plugins/` folder
  ([Install the data-mining plug-in](data-mining.md#install-the-data-mining-plug-in)). The data-mining jar,
  `plugins/unbbayes.datamining-<version>/unbbayes.datamining-<version>.jar`, has the classes, and its
  `examples/` folder has the data, `weather.nominal.arff` (described in [The data](data-mining.md#the-data)).

## The program

Save it as `LearnDecisionTree.java` in your UnBBayes folder.

```java title="LearnDecisionTree.java"
import java.io.File;

import unbbayes.datamining.classifiers.decisiontree.Id3;
import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.Attribute;
import unbbayes.datamining.datamanipulation.Instance;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.datamining.evaluation.Evaluation;

/** Learns an ID3 decision tree from weather.nominal.arff, evaluates it and classifies a new day. */
public class LearnDecisionTree {

    public static void main(String[] args) throws Exception {
        // 1. Read the data: an ARFF file, one day per line; the last attribute, play, is the class
        File file = new File(args.length > 0 ? args[0] : "weather.nominal.arff");
        ArffLoader loader = new ArffLoader(file, -1);
        while (loader.getInstance()) {
            // reads one instance per call, until the end of the file
        }
        InstanceSet days = loader.getInstanceSet();
        days.setClassIndex(days.numAttributes() - 1);
        System.out.println("Read " + days.numInstances() + " days of " + days.numAttributes()
                + " attributes; the class is " + days.getClassAttribute().getAttributeName() + ".");

        // 2. Learn the tree, as the Learn button of Select Program > ID3 Classifier does
        Id3 id3 = new Id3();
        id3.buildClassifier(days);
        System.out.println("Decision tree:" + id3);

        // 3. Evaluate it on the same days: how many does it classify right?
        Evaluation evaluation = new Evaluation(days, id3);
        evaluation.evaluateModel(id3, days);
        System.out.println();
        System.out.println("Correctly classified: " + evaluation.correct() + " of " + evaluation.numInstances());
        int[][] matrix = evaluation.getConfusionMatrix();
        Attribute play = days.getClassAttribute();
        for (int actual = 0; actual < matrix.length; actual++) {
            for (int predicted = 0; predicted < matrix[actual].length; predicted++) {
                System.out.println("  play = " + play.value(actual) + ", classified as " + play.value(predicted)
                        + ": " + matrix[actual][predicted]);
            }
        }

        // 4. Classify a new day: sunny, cool, humid and windy
        Instance day = new Instance(days.numAttributes());
        day.setInstanceSet(days);
        String[] values = { "sunny", "cool", "high", "TRUE" };
        for (int i = 0; i < values.length; i++) {
            day.setValue(i, days.getAttribute(i).indexOfValue(values[i]));
        }
        day.setClassMissing();
        day.setWeight(1);
        System.out.println();
        System.out.println("A sunny, cool, humid, windy day: play = " + play.value(id3.classifyInstance(day)));
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-ins' versions (the names of their folders in
`plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.datamining-<version>/*:plugins/unbbayes.datamining-<version>/lib/*:plugins/unbbayes.learning-<version>/*"
javac -cp "$CP" LearnDecisionTree.java
java -cp ".:$CP" LearnDecisionTree plugins/unbbayes.datamining-<version>/examples/weather.nominal.arff
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines on
the error output first; they are harmless.

```text title="Output"
Read 14 days of 5 attributes; the class is play.
Decision tree:
outlook = rainy
| windy = FALSE: play = yes (3.0)
| windy = TRUE: play = no (2.0)
outlook = overcast: play = yes (4.0)
outlook = sunny
| humidity = normal: play = yes (2.0)
| humidity = high: play = no (3.0)

Correctly classified: 14 of 14
  play = yes, classified as yes: 9
  play = yes, classified as no: 0
  play = no, classified as yes: 0
  play = no, classified as no: 5

A sunny, cool, humid, windy day: play = no
```

This is the tree of step 2 of [the GUI tutorial](data-mining.md#2-learn-the-tree), printed one branch per
line: `|` marks a level, and the number in brackets is the number of days that reach the leaf. The new day
ends at the leaf of step 3.

## How it works

1. **Read the data.** `ArffLoader` reads an ARFF file one instance per call of `getInstance()`, and
   `getInstanceSet()` returns them all. `TxtLoader` does the same for text files with a header line. The GUI
   asks for each attribute's type first (the Attribute Type Chooser); without it, the types come from the
   ARFF header. `setClassIndex` says which attribute is the class: here the last one, `play`.
2. **Learn the tree.** `Id3.buildClassifier` builds the tree by information gain, as the Learn button does;
   `toString()` prints it and `getTree()` returns it as a Swing `JTree`, which the Inference tab shows.
   `C45` (same package) works the same way and also takes numeric attributes.
3. **Evaluate.** `Evaluation` counts the right and wrong classifications and fills the confusion matrix
   (rows: the true class; columns: the class given). Here it tests the tree on the days it learned from, so
   it gets all 14 right: ID3 grows the tree until every branch is pure. Test on days the tree has not seen to
   learn how well it generalizes. Call `evaluateModel(classifier, data)`, with the data:
   `evaluateModel(classifier)` prints a debug line ([#521](https://github.com/UnBBayes/unbbayes/issues/521)).
4. **Classify a new day.** An `Instance` holds one value index per attribute (`indexOfValue` turns a value's
   name into its index) plus a weight, and knows its attributes through `setInstanceSet`. The class is left
   missing; `classifyInstance` walks the tree and returns the index of the class.

To try naive Bayes instead, replace `Id3` with `unbbayes.datamining.classifiers.NaiveBayes`, but read
[#516](https://github.com/UnBBayes/unbbayes/issues/516) first: its probabilities are wrong.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.
- [Learn a network from data with the API](learning-api.md): learn a Bayesian network instead of a tree.

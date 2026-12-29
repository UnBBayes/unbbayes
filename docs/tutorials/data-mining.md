# Learn a decision tree with UnBMiner

!!! warning "Experimental"
    The data-mining plug-in (UnBMiner) is **experimental**: it works for the steps on this page, but parts of
    it are old, untranslated or broken (see [Known issues](#known-issues)). It is tested like the supported
    plug-ins, so the numbers below are right, but expect rough edges.

UnBMiner is the data-mining workbench of UnBBayes: decision trees, naive Bayes, Bayesian-network learning,
neural networks and tools to prepare and evaluate data. On this page you give it 14 days of weather and
whether a game was played on each, and it learns an ID3 decision tree that tells when to play. Then you walk
the tree to decide for a new day. It takes about five minutes.

*Em português: [Aprender uma árvore de decisão com o UnBMiner](../pt/mineracao-de-dados.md).
Without the editor, from Java code: [Learn a decision tree with the API](data-mining-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md).

<!-- tutorial-test: unbbayes.docs.DataMiningPageTest -->
<!-- The test reads the same file, recomputes the gains table and learns the tree with ID3, then reads both
     tables from this page and from docs/pt/mineracao-de-dados.md and checks them (#507, #443). -->

!!! success "Checked by a test"
    The information gains and the learned tree on this page are recomputed from `weather.nominal.arff` on
    each build by
    [`DataMiningPageTest`](../../modules/unbbayes.datamining/src/test/java/unbbayes/docs/DataMiningPageTest.java),
    so the numbers you see are the numbers UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the data-mining plug-in

UnBMiner is a plug-in, and it needs the Learning plug-in. From the
[GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.datamining-<version>-dist.zip` and `unbbayes.learning-<version>-dist.zip` and unzip both into the
`plugins/` folder of your UnBBayes folder. Start UnBBayes again (`unbbayes.sh`, or `unbbayes.bat` on
Windows): the **Tools** menu now has **Data Mining Project**.

### Find the plug-in

Open the **Tools** menu: **Data Mining Project** has its own icon, a database with a magnifying glass, next to the Learning plug-in's items. Since the data-mining plug-in 1.3.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![The Tools menu with Data Mining Project and its icon](../assets/tutorials/data-mining/light/00-menu.png#only-light)
![The Tools menu with Data Mining Project and its icon](../assets/tutorials/data-mining/dark/00-menu.png#only-dark)

## The data

The plug-in folder has the example `examples/weather.nominal.arff`
(`plugins/unbbayes.datamining-<version>/examples/` in your UnBBayes folder,
[`modules/unbbayes.datamining/examples/weather.nominal.arff`](../../modules/unbbayes.datamining/examples/weather.nominal.arff)
in the source code). It is the classic "play golf" data set in the ARFF format of Weka: a header that names
each attribute and its values, then one day per line.

```text
@attribute outlook {sunny, overcast, rainy}
@attribute temperature {hot, mild, cool}
@attribute humidity {high, normal}
@attribute windy {TRUE, FALSE}
@attribute play {yes, no}

@data
sunny,hot,high,FALSE,no
sunny,hot,high,TRUE,no
overcast,hot,high,FALSE,yes
...
```

There are 14 days: the game was played on 9 and not on 5. The last attribute, `play`, is the *class*, the
one the tree learns to predict from the other four.

## 1. Open UnBMiner and the ID3 classifier

1. Choose **Tools > Data Mining Project**. The **UnBMiner** window opens inside UnBBayes, with its own
   menus: **Select Program** lists its tools.

    ![The UnBMiner window, empty, with the menus Select Program, View, Global Options, Window and Help](../assets/tutorials/data-mining/light/01-unbminer.png#only-light)
    ![The UnBMiner window, empty, with the menus Select Program, View, Global Options, Window and Help](../assets/tutorials/data-mining/dark/01-unbminer.png#only-dark)

2. Choose **Select Program > ID3 Classifier**. The **Id3 Classifier** window opens.
3. Click its first toolbar button, **Open a file**, and open `weather.nominal.arff`.
4. The **Attribute Type Chooser** shows the first lines of the file and the type of each attribute: all are
   *nominal* (a fixed list of values), which is what ID3 needs. Click **OK**.

    ![The Attribute Type Chooser over the Id3 Classifier window: a type and a String check box per attribute, the first days of the file, OK and Cancel](../assets/tutorials/data-mining/light/02-types.png#only-light)
    ![The Attribute Type Chooser over the Id3 Classifier window: a type and a String check box per attribute, the first days of the file, OK and Cancel](../assets/tutorials/data-mining/dark/02-types.png#only-dark)

5. The **Attributes** tab shows the class, **play**, with its values *yes* and *no*, and the other four
   attributes. **Select Class** picks the class; keep **play**.

    ![The Attributes tab: Select Class = play; Class = play with yes and no; the attributes outlook, temperature, humidity and windy](../assets/tutorials/data-mining/light/03-attributes.png#only-light)
    ![The Attributes tab: Select Class = play; Class = play with yes and no; the attributes outlook, temperature, humidity and windy](../assets/tutorials/data-mining/dark/03-attributes.png#only-dark)

## 2. Learn the tree

Click the second toolbar button, **Learn a decision tree** (or **Learning > Learn Decision Tree**). UnBMiner
learns the tree and shows it in the **Inference** tab.

![The Inference tab: the learned tree, with outlook at the root](../assets/tutorials/data-mining/light/04-tree.png#only-light)
![The Inference tab: the learned tree, with outlook at the root](../assets/tutorials/data-mining/dark/04-tree.png#only-dark)

ID3 builds the tree from the top. At each node it splits on the attribute with the highest *information
gain*: how much knowing that attribute reduces the uncertainty (the entropy) about the class. Over all 14
days the gains are:

| Attribute | Information gain (bits) |
|---|---|
| outlook | 0.247 |
| temperature | 0.029 |
| humidity | 0.152 |
| windy | 0.048 |

So `outlook` is at the root. Then ID3 does the same inside each branch, with only the days of that branch,
until every day in a branch has the same class. The learned tree has five leaves:

| Branch | Decision | Days |
|---|---|---|
| outlook = rainy, windy = FALSE | play = yes | 3 |
| outlook = rainy, windy = TRUE | play = no | 2 |
| outlook = overcast | play = yes | 4 |
| outlook = sunny, humidity = normal | play = yes | 2 |
| outlook = sunny, humidity = high | play = no | 3 |

The number in brackets after each leaf in the window is the number of days that reach it; together they are
the 14 days. Temperature is not in the tree: once you know the outlook, the wind and the humidity, it adds
nothing.

## 3. Decide for a new day

Tomorrow will be sunny, cool, humid and windy. Will they play?

On the right of the **Inference** tab, UnBMiner shows the branches of the selected node as buttons. Click
**outlook = sunny**, then **humidity = high**. The tree reaches the leaf **play = no (3.0)**, and the
**Messages** pane at the bottom lists the steps. Temperature and wind don't matter for a sunny day.
**Back** goes up one level.

![The tree walked to humidity = high: the leaf play = no (3.0) in red, a Back button, and the steps in Messages](../assets/tutorials/data-mining/light/05-walk.png#only-light)
![The tree walked to humidity = high: the leaf play = no (3.0) in red, a Back button, and the steps in Messages](../assets/tutorials/data-mining/dark/05-walk.png#only-dark)

To keep the tree, choose **File > Save Model ...**: it saves an `.id3` file that **File > Open Model ...**
reads back.

## 4. Train a neural network on the same days

UnBMiner can also learn a *neural network* from the same file. Its training chart shows how the network's
error falls as it learns.

1. In the UnBMiner window, choose **Select Program > Neural Network**. The **Backpropagation Neural Network**
   window opens.
2. Click its first toolbar button (*Open file*), open `weather.nominal.arff` again, and click **OK** in the dialog
   of attribute types. The **Settings** tab shows the class, **play**, its values and the other attributes,
   with the learning rate, the momentum and the activation function on the left. Keep the defaults.

![The Backpropagation Neural Network window, Settings tab: Learning Rate 0.3, Momentum 0.2, Activation Function Sigmoid; Class = play with yes and no; the attributes outlook, temperature, humidity and windy](../assets/tutorials/data-mining/light/06-nn-settings.png#only-light)
![The Backpropagation Neural Network window, Settings tab: Learning Rate 0.3, Momentum 0.2, Activation Function Sigmoid; Class = play with yes and no; the attributes outlook, temperature, humidity and windy](../assets/tutorials/data-mining/dark/06-nn-settings.png#only-dark)

3. Click the second toolbar button (*Learn data*). UnBMiner trains the network and opens the **Training Chart**
   tab: the mean squared error of each *epoch* (one pass over the 14 days). The error starts near 0.25 and
   falls close to 0 within the first hundred epochs; training stops after 400 epochs, the default training time
   (**Options > Advanced Options...**). The starting weights are random, so your curve differs a little.

![The Training Chart tab: Mean Square Error X Epoch, a curve falling from about 0.25 to nearly 0, over 400 epochs](../assets/tutorials/data-mining/light/07-nn-chart.png#only-light)
![The Training Chart tab: Mean Square Error X Epoch, a curve falling from about 0.25 to nearly 0, over 400 epochs](../assets/tutorials/data-mining/dark/07-nn-chart.png#only-dark)

The chart is UnBMiner's own and follows the light or dark theme (since the data-mining plug-in 1.3.0; it used
to be a white PtPlot chart in both themes). Its buttons fit the axes to the points, reset them, toggle the grid
and print the chart. The **Inference** tab then classifies a new day with the trained network.

## The other UnBMiner tools

The **Select Program** menu has more tools. They used to have a JavaHelp help of their own, which was removed
in 4.37.57 ([#449](https://github.com/UnBBayes/unbbayes/issues/449)); their **Help** buttons now open this
site. In short:

| Tool (Select Program) | What it does |
|---|---|
| **Instances InitializePreprocessors** (the preprocessor; the name is a bug, [#517](https://github.com/UnBBayes/unbbayes/issues/517)) | Prepares a data set before learning: choose the attributes to keep, discretize numeric attributes into intervals of equal width or equal frequency, and sample the instances. Saves the result as ARFF or text. |
| **ID3 Classifier** | This page. Learns a decision tree by information gain; nominal attributes only (discretize numeric ones first). |
| **C4.5 Classifier** | ID3's successor: splits on the *gain ratio*, which does not favour attributes with many values; handles numeric attributes (it picks a threshold) and missing values, and prunes the tree with a confidence level to avoid overfitting. |
| **Naive Bayes Classifier** | Learns P(class) and P(attribute \| class) for each attribute from counts, assuming the attributes independent given the class, and classifies by the most probable class. Shows the model as a Bayesian network. See [Known issues](#known-issues). |
| **Bayesian Learning** | Learns a whole Bayesian network (structure and tables) from the data. It opens the Learning plug-in's dialogs, as **Tools > Learning** does: see [Learn a network from data](learning.md). UnBMiner's own older version never worked and was removed ([#381](https://github.com/UnBBayes/unbbayes/issues/381)). |
| **Combinatorial Neural Model** | CNM: a neural network whose hidden layer has one neuron per combination of input values. Training rewards and punishes the combinations that point to each class; the strong ones become readable *if ... then* rules with a confidence and a support. |
| **Neural Network** | A multilayer perceptron trained by *backpropagation*: the error at the outputs flows back to adjust the weights, with a learning rate, momentum, an activation function and a stopping criterion you set. |
| **Evaluation** | Measures a saved model on a data set: correctly and incorrectly classified instances with confidence limits, the confusion matrix, and per-class rates (true and false positives, precision, recall). **Batch Evaluation** does it for many models and files. |

## Missing values

Write `?` where a value is missing, in an ARFF or a text file. A word in a numeric column is an error that names its
line and column. Since this release a gap is never read as a value; what each tool does with it:

| Tool | A gap in the data |
|---|---|
| **Preprocessor** (discretization) | Stays missing: the intervals come from the values there are. *Frequency (single bin for zeros)* is the exception: it makes `?` an interval of its own. |
| **Naive Bayes** and **Combinatorial Neural Model** | The missing clue is left out. |
| **Neural Network** | The missing clue adds nothing to the inputs; the normalization uses the values there are. |
| **ID3** | Does not learn from a data set with a gap and says so. To classify a row with a gap, it follows every branch, each counting for as many rows as it was learned from. |
| **C4.5** | Learns from data with gaps, and classifies a row with a gap as ID3 does. |

A row whose class is missing is left out of training.

## Known issues

- [#516](https://github.com/UnBBayes/unbbayes/issues/516): the naive Bayes classifier gets its probabilities
  wrong: the Laplace correction is added once per value instead of once per attribute, so P(class) and
  P(attribute | class) don't add up to 1 (P(play = yes) is 0.625 and P(play = no) 0.333 on this data). Its
  classifications are skewed accordingly.
- [#519](https://github.com/UnBBayes/unbbayes/issues/519): the **Attribute Type Chooser** is too narrow: it
  cuts its labels and types (*nomi...*) and hides the last column; scroll it.
- [#523](https://github.com/UnBBayes/unbbayes/issues/523): the **Help** buttons open the algorithms reference,
  which says nothing about UnBMiner; this page is the closer match.
- Evaluating a model prints a debug line with the time (`instância = 0 hora = ...`, with a broken character)
  on the console ([#521](https://github.com/UnBBayes/unbbayes/issues/521)).

## Next steps

- [Learn a decision tree with the API](data-mining-api.md): the same steps from Java code, plus an evaluation.
- [Learn a network from data](learning.md): learning a Bayesian network, which UnBMiner's Bayesian Learning
  uses.

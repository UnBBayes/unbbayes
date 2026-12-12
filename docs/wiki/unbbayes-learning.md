<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [UnBBayes-Learning](https://sourceforge.net/p/unbbayes/wiki/UnBBayes-Learning/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2020-11-19  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked against the code ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Built Learning 1.3.2-SNAPSHOT from the `modules/` tree (PR #161) with `mvn -DskipTests package assembly:single`, unzipped it into the `plugins/` folder of a core 4.22.19-SNAPSHOT build (`main` e7f4fa50e), on Java 21 and macOS. The plug-in loads with no dependency errors, and K2, B, CBL-A and CBL-B learned networks from the plug-in's example files through its text-mode API (`TextModeConstructionController`, `TextModeLearningToolkit`). The wizard itself (menus, windows, labels) was checked in code only, not clicked through.

**Contents**

- [Using the UnBBayes-Learning plug-in](#using-the-unbbayes-learning-plug-in)
  - [Starting/running the plug-in](#startingrunning-the-plug-in)
    - [Choosing the data file](#choosing-the-data-file)
    - [Selecting the algorithm and providing the parameters](#selecting-the-algorithm-and-providing-the-parameters)
    - [Adjusting the BN structure before parameter learning](#adjusting-the-bn-structure-before-parameter-learning)

# Using the UnBBayes-Learning plug-in

The UnBBayes-Learning plug-in provides support for the following Bayesian network (BN) learning features:

1. Algorithms for BN structure learning, which includes:
    * Scoring algorithms, like the greedy algorithm K2 and B, with some options for different metrics/scores, like MDL, GH, and GHS. 
        * The greedy algorithm also has support for missing values (marked as "?" in data), which is handled with Expectation Maximization (EM) algorithm.
    * Greedy equivalence search (GES), which searches over equivalence classes and returns one, like PC-stable.
    * Algorithms which explore conditional independence (CBL-A, CBL-B and PC-stable).
2. General parameter learning on discrete nodes, based on Dirichlet distribution. This is triggered automatically after structure learning.
3. Tree-Augmented Naive-Bayes (TAN) learning, combined with the structure/parameter learning algorithms shown above.
4. Bayes net Augmented Naive-Bayes (BAN) learning, also combined with the structure/parameter learning algorithms shown above.

The binary distribution is `unbbayes.learning-<version>-dist.zip` in the [GitHub releases](https://github.com/UnBBayes/unbbayes/releases); older versions are at <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Learning/>. Please, use the newest release (this page was written for version 1.2.2 of the Learning plug-in and version 4.22.18 of the UnBBayes core; the screenshots show that version).

General instructions on how to install a plug-in of UnBBayes can be found in the [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials wiki page](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) (this one is for installing the MEBN plug-in, but the same instructions should hold for the Learning plug-in).

The source code is imported under `modules/unbbayes.learning` by [PR #144](https://github.com/UnBBayes/unbbayes/pull/144). To build it from source (a newer version than the published binary: 1.3.2-SNAPSHOT in its `pom.xml`), follow [Building a plug-in](building-a-plug-in-with-eclipse.md) with `modules/unbbayes.learning` in place of `modules/unbbayes.prs.mebn`. In that folder, `mvn -DskipTests package assembly:single` makes `target/unbbayes.learning-<version>-dist.zip`. Unzip it into the `plugins` folder of UnBBayes: it adds `unbbayes.learning-<version>`, `unbbayes.io.CountCompatibleNetIO` and `unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm`. The zip also has example data files in `unbbayes.learning-<version>/examples/` (for example `Chest_Clinic.txt`, `contact-lenses.txt`, and `contact-lenses_missing.txt` with missing values).

Please, note that this plug-in was originally developed in Brazilian Portuguese, and the English translation may not be complete/consistent yet.

## Starting/running the plug-in


The UnBBayes-Learning plug-in can be started by either opening a text (.txt) file, or by choosing **Learning** in the **Tools** menu, as shown in the following screenshot. A GUI wizard will pop-up.

![StartLearning.PNG](unbbayes-learning/StartLearning.PNG)

The plug-in also adds *TAN*, *BAN* and *Virtual Evidence Learning* to the **Tools** menu. *TAN* and *BAN* show a similar wizard, so these will be omitted in this wiki page.


### Choosing the data file

The text file should contain one data set per row, with values separated by tabs or spaces (the example files use spaces), so names and states can't contain spaces. The first row should contain the labels/names of the random variables, and the other rows are the possible states of the respective random variables, similarly to the following table.

Var1 | Var2 | Var3 | ...
---------- | ---------- | ------  | ------  
Data (1st set)      | Data (1st set)     | Data (1st set) | ... 
Data  (2nd set) | Data  (2nd set)   | Data (2nd set) | ... 
...      | ...       | ...  | ...


Missing data can be represented with a "?", as shown in the table below. 
Please, notice that not all algorithms/implementations in this plug-in support missing data.
Missing data are handled with Expectation Maximization (EM) algorithm.

Var1 | Var2 | Var3 | ...
---------- | ---------- | ------  | ------  
Data (1st set)      | ?     | ? | ... 
? | Data  (2nd set)   | Data (2nd set) | ... 
...      | ...       | ...  | ...

After choosing a text file, the plug-in will show a checklist of random variables to consider.
All unmarked variables will not be included in the resulting Bayes net.

![VariablesToConsider.PNG](unbbayes-learning/VariablesToConsider.PNG)


The wizard will also ask you whether the data set is *compressed* or not.
A compressed data set contains a special column called *tot* indicating the number of times this row repeats in the data, as shown in the following table:

Var1 | Var2 | Var3 | ... | tot
---------- | ---------- | ------  | ------  | ------  
Data (1st set)      | Data (1st set)     | Data (1st set) | ... | 3   
Data  (2nd set) | Data  (2nd set)   | Data (2nd set) | ...  | 28
...      | ...       | ...  | ...


![CompactedFile.PNG](unbbayes-learning/CompactedFile.PNG)


Choose **yes** if the data file you chose contains this column with the number of repetitions. Otherwise, choose **no**.

!!! warning "Not checked"
    Learning from a compressed file (with a *tot* column) was not run: it needs the wizard. The text-mode API fails on the example `contact-lenses3.txt` (`IllegalArgumentException: variablesVector.size() != data[0].length` in `TextModeConstructionController`), so this check could not be done without the GUI.


### Selecting the algorithm and providing the parameters

Once the data file is read by the plug-in, the wizard will show the general learning algorithm form, as shown in the following screen capture: 

![ChooseAlgorithm.PNG](unbbayes-learning/ChooseAlgorithm.PNG)


The type of arguments requested in this form are:

* **Paradigm**: this is the general classification of the BN structure learning algorithm. Possible options are:
    * *Scoring* (shown as "Ponctuation" in older versions and in the screenshot above): this is the option for scoring algorithms. Implementations/algorithms under this paradigm generally support EM (missing values).
    * *IC* : this is the option for algorithms which explore conditional independence.  Implementations/algorithms under this paradigm generally do **not** support EM (missing values). This class of algorithms usually perform statistical tests (such as mutual information or chi-square tests) to determine presence of arcs.
* **Algorithm**: this option may differ accordingly to the chosen paradigm.
    * If *Scoring* is chosen, then you may choose *K2* (original greedy scoring algorithm), *B* (Buntine's generalization of K2), *HillClimbing*, *Tabu*, *GES* (greedy equivalence search; returns the equivalence class, with undirected arcs as in CBL-B; use BIC, MDL, AIC or BDEU) or *GES_DAG* (the same, with every arc oriented).
    * If *IC* is chosen, then you may choose *CBL-A* (computes mutual information of pairs of variables), *CBL-B* (can infer the order of the variables), *PC-stable* (G-squared tests at the significance level in the parameter box, 0.05 if empty; returns the equivalence class, with undirected arcs as in CBL-B) or *PC-stable-DAG* (the same, with every arc oriented).
* **Metric**: this option is available in *Scoring* algorithms. This can be used to choose the formula to be used for the scoring. Possible options are:
    * *MDL* : Minimum Description Length.
    * *GH* :  the logarithm of the metric used in the original *K2* algorithm
    * *GHS* : a Stirling log version of GH.
* **Ordenation**: some algorithms require explicit order of variables. You can specify it here and make changes by pressing the *"Up"* or *"Down"* buttons.
* **Relations** : you may also explicitly specify the required arcs by pressing this button. Arcs specified here will be automatically included (instead of learned from data) in the resulting Bayes net.
* **Parameter**: this is a field to enter some parameters which are details of implementation. Usually, leaving this in blank should work. In general, negative values like "-1" or "-2" will result in more strict (but slower) structure learning. Using positive large values here usually result in BNs with no arcs learned. Some combinations of algorithms and metrics may work better with values between 0 and 1, though. The best value to put here depends on the size and complexity (e.g., number of rows, number of attributes, correlation, covariance, etc.) of the data as well.


### Adjusting the BN structure before parameter learning

After pressing the "*Continue*" button, the GUI will show the structure learned so far. 
The user may add/remove arcs or revert the direction (by clicking on existing arcs) before the plug-in starts parameter learning. 

Finally, pressing the "*Rebuild net structure*" button (an icon with a triangle and a thunder) should trigger parameter learning and redirect you to the default BN editor.

Some algorithms may require the BN to be fully connected, so you may need to manually add arcs to guarantee that there is no disconnected node/variable in the model.

The learned structure can also contain a cycle: in the check above, CBL-B on `contact-lenses.txt` (no ordering given) learned age → contact → astigmatism → age, and the network could not be compiled. Remove or reverse one of those arcs here.


![EditNetStructure.PNG](unbbayes-learning/EditNetStructure.PNG)

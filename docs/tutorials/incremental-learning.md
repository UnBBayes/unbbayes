# Update a network with new data

You learned a network from the 1,000 patients of a chest clinic. Now 500 new patients arrive, from a clinic
where half the patients visited Asia and tuberculosis is common among them. The Incremental Learning plug-in
checks the new cases against the counts it stored last time, changes the structure where the data changed,
and learns new probability tables. It takes about fifteen minutes.

*Em português: [Atualizar uma rede com dados novos](../pt/aprendizagem-incremental.md).
Without the editor, from Java code: [Update a network with new data with the API](incremental-learning-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and do
[Learn a network from data](learning.md): this tutorial starts from the network learned there.

<!-- tutorial-test: unbbayes.docs.IncrementalLearningPageTest -->
<!-- The test runs the two updates with the same files, then reads the added arcs, the probabilities and the
     probabilities given Asia = Visit from this page and from docs/pt/aprendizagem-incremental.md (#415, #443). -->

!!! success "Checked by a test"
    The added arcs and every probability on this page are recomputed from the example files on each build by
    [`IncrementalLearningPageTest`](../../modules/unbbayes.learning.incrementalLearning/src/test/java/unbbayes/docs/IncrementalLearningPageTest.java),
    so the numbers you see are the numbers UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the Incremental Learning plug-in

Incremental Learning is a plug-in, and it needs the Learning plug-in. From the
[GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.learning-<version>-dist.zip` and `unbbayes.learning.incrementalLearning-<version>-dist.zip` and unzip
both into the `plugins/` folder of your UnBBayes folder. Start UnBBayes again: the **Tools** menu now has
**Incremental Learning**, next to **Learning**.

**File > Open** of a network still opens it in the network editor. Before version 1.2.6, with this plug-in
installed, it asked "There was a conflict between modules/plugins" and offered *Incremental Learning* or
*Probabilistic Network* ([#1943](https://github.com/UnBBayes/unbbayes/issues/1943)). Incremental Learning now
opens its files only from **Tools > Incremental Learning**.

## How it works

Incremental learning keeps a **frontier set**: for each node, the counts of the data for its current parents
and for each small change of them (one parent more, one parent less). Each update:

1. compares the new cases with the stored counts, node by node. If a node's counts look the same (a
   Kolmogorov-Smirnov-like test), its parents stay;
2. otherwise picks, among the stored changes of that node's parents, the one with the best score, as long as
   it makes no cycle. The score is MDL, on the stored and the new cases together;
3. learns the probability tables of the new structure from the new cases, and stores the counts of the new
   cases as the next frontier set.

So the first update of a network has nothing to compare with: it only stores the counts. You save the frontier
set (a `.obj` file) next to the network and give both to the next update.

## The data

The plug-in folder has, among other examples, these three files (`plugins/unbbayes.learning.incrementalLearning-<version>/examples/`
in your UnBBayes folder, [`modules/unbbayes.learning.incrementalLearning/examples/`](../../modules/unbbayes.learning.incrementalLearning/examples/)
in the source code):

| File | What |
|---|---|
| `Chest_Clinic_learned.net` | The network of [Learn a network from data](learning.md), learned from `Chest_Clinic.txt` with GES and BIC, with its dashed arc Cance → Fumante reversed to Fumante → Cance, as that page shows; this is the same network as K2 and MDL on the column order. If you saved yours, you can use it instead. |
| `Chest_Clinic.txt` | The 1,000 patients it was learned from (described in [The data](learning.md#the-data)). |
| `Chest_Clinic_new_cases.txt` | 500 new patients, same columns. |

The new patients were drawn at random from the *Asia* network with two changes: half of them visited Asia
(1.1 % in `Chest_Clinic.txt`), and 30 % of those have tuberculosis (5 % in *Asia*).

## 1. Store the counts of the first data

1. Choose **Tools > Incremental Learning**.
2. The first file dialog, **Choose the network file**, asks for the network to update: open
   `Chest_Clinic_learned.net`.

![The file dialog "Choose the network file"](../assets/tutorials/incremental-learning/light/01-network-file.png#only-light)
![The file dialog "Choose the network file"](../assets/tutorials/incremental-learning/dark/01-network-file.png#only-dark)

3. The second, **Choose the frontier set**, asks for the counts of the last update. There are none yet: click
   **Cancel**.

![The file dialog "Choose the frontier set", with Open and Cancel](../assets/tutorials/incremental-learning/light/02-frontier-set.png#only-light)
![The file dialog "Choose the frontier set", with Open and Cancel](../assets/tutorials/incremental-learning/dark/02-frontier-set.png#only-dark)

4. The third, **Choose the training set**, asks for the data: open `Chest_Clinic.txt`, the data the network
   was learned from.

![The file dialog "Choose the training set"](../assets/tutorials/incremental-learning/light/03-training-set.png#only-light)
![The file dialog "Choose the training set"](../assets/tutorials/incremental-learning/dark/03-training-set.png#only-dark)

5. As in [Learn a network from data](learning.md#1-choose-the-data-and-the-variables), answer **No** to
   *Is this a compacted file (one column counts how many times each row occurs)?*, then keep every column
   (**OK**).
6. The **Edit the Learned Network** dialog shows the structure: the same arcs as the network, since there was
   nothing to compare with. Some nodes are out of sight to the right: scroll, or enlarge the dialog
   ([#491](https://github.com/UnBBayes/unbbayes/issues/491)). Click the second toolbar button,
   **Rebuild net structure and return to edit mode**.

![The Edit the Learned Network dialog with the arcs of the learned network](../assets/tutorials/incremental-learning/light/04-structure.png#only-light)
![The Edit the Learned Network dialog with the arcs of the learned network](../assets/tutorials/incremental-learning/dark/04-structure.png#only-dark)

7. The network opens, compiled, as **learned net**, and a save dialog asks where to save it,
   **Save the network file**: save it as `clinic.net`.

![The learned net window behind the dialog "Save the network file"](../assets/tutorials/incremental-learning/light/05-save-network.png#only-light)
![The learned net window behind the dialog "Save the network file"](../assets/tutorials/incremental-learning/dark/05-save-network.png#only-dark)

8. The last dialog, **Save the frontier set**, saves the counts: save them as `clinic.obj`.

![The dialog "Save the frontier set"](../assets/tutorials/incremental-learning/light/06-save-frontier-set.png#only-light)
![The dialog "Save the frontier set"](../assets/tutorials/incremental-learning/dark/06-save-frontier-set.png#only-dark)

## 2. Update the network with the new cases

1. Close the **learned net** window and choose **Tools > Incremental Learning** again.
2. Open `clinic.net` as the network file, `clinic.obj` as the frontier set and `Chest_Clinic_new_cases.txt`
   as the training set. Answer **No** to the compacted-file question and keep every column (**OK**).
3. The **Edit the Learned Network** dialog now shows two new arcs, into Asia and into Tuberculose. Click
   **Rebuild net structure and return to edit mode**.

![The Edit the Learned Network dialog with the arcs Tuberculose to Asia and Dispneia to Tuberculose](../assets/tutorials/incremental-learning/light/07-structure.png#only-light)
![The Edit the Learned Network dialog with the arcs Tuberculose to Asia and Dispneia to Tuberculose](../assets/tutorials/incremental-learning/dark/07-structure.png#only-dark)

The update adds these arcs and keeps the seven others:

| From | To |
|---|---|
| Tuberculose | Asia |
| Dispneia | Tuberculose |

Asia, Tuberculose, TbOrca and XRay failed the test: their new counts differ from the stored ones. Asia and
Tuberculose got a new parent; TbOrca and XRay kept theirs, which still scored best.

- `Tuberculose → Asia`: in the new cases, tuberculosis and a visit to Asia go together. The arc points from
  tuberculosis to the visit, not from cause to effect: both directions say the same dependence, and learning
  only sees the dependence.
- `Dispneia → Tuberculose`: in the *Asia* network, tuberculosis causes dyspnoea through TbOrca, but the
  learned network has no arc from TbOrca to Dispneia (see
  [Check the learned structure](learning.md#3-check-the-learned-structure)), so this arc puts the dependence
  back.

4. Save the network as `clinic-updated.net` and the frontier set as `clinic-updated.obj`.

![The updated network: Asia Visit 51.37 %, Tuberculose Present 13.66 %](../assets/tutorials/incremental-learning/light/08-updated.png#only-light)
![The updated network: Asia Visit 51.37 %, Tuberculose Present 13.66 %](../assets/tutorials/incremental-learning/dark/08-updated.png#only-dark)

The tables of the updated network are learned from the 500 new cases only
([#567](https://github.com/UnBBayes/unbbayes/issues/567)):

| Node | State | Before | After the new cases |
|---|---|---|---|
| Asia | Visit | 1.10 % | 51.37 % |
| Tuberculose | Present | 0.70 % | 13.66 % |
| Fumante | Smoker | 48.70 % | 47.61 % |
| Cance | Present | 5.98 % | 4.96 % |
| TbOrca | True | 6.53 % | 17.28 % |
| XRay | Abnormal | 12.21 % | 22.09 % |
| Bronquite | Present | 43.92 % | 45.63 % |
| Dispneia | Present | 41.67 % | 48.23 % |

*Before* is the network of [Learn a network from data](learning.md#4-learn-the-probabilities-and-use-the-network).

## 3. Ask about a patient who visited Asia

In the evidence tree, under **Asia**, double-click **Visit**, then click **Propagate evidence**.

![After Asia = Visit and Propagate evidence: Tuberculose is Present with 25.43 %](../assets/tutorials/incremental-learning/light/09-visit.png#only-light)
![After Asia = Visit and Propagate evidence: Tuberculose is Present with 25.43 %](../assets/tutorials/incremental-learning/dark/09-visit.png#only-dark)

| Node | State | Before, given Asia = Visit | After, given Asia = Visit |
|---|---|---|---|
| Tuberculose | Present | 0.70 % | 25.43 % |

Before the update, the network had no arc at Asia, so a visit told it nothing about tuberculosis. The updated
network gives 25.43 %, close to the 30 % the new patients were drawn with; 500 cases leave some error.

## Known issues

- [#491](https://github.com/UnBBayes/unbbayes/issues/491): the **Edit the Learned Network** dialog is too small for
  the network; scroll or enlarge it.
- [#492](https://github.com/UnBBayes/unbbayes/issues/492): the toolbar buttons of **Edit the Learned Network** and
  the **learned net** title stay in English in the Portuguese interface.
- [#567](https://github.com/UnBBayes/unbbayes/issues/567): the tables and the saved frontier set come from the
  last batch of cases only, not from all the cases seen so far.
- Before Incremental Learning 1.2.5, an update could give two nodes each other as parents
  ([#543](https://github.com/UnBBayes/unbbayes/issues/543)), saved the old network instead of the updated one
  ([#544](https://github.com/UnBBayes/unbbayes/issues/544)), and its save dialogs said **Open**
  ([#545](https://github.com/UnBBayes/unbbayes/issues/545)).

## Next steps

- [Update a network with new data with the API](incremental-learning-api.md): the same steps from Java code.
- [Learning](../wiki/unbbayes-learning.md): the other learning algorithms.
- [Inference and learning algorithms](../reference/algorithms.md).

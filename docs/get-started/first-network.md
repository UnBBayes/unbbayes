# Your first network, classic window

*Using the new window of UnBBayes 5? Follow [the steps for the new window](first-network-5.md). This page is
for UnBBayes 4 and for the classic window of 5.*

This tutorial uses *Asia*, the classic chest-clinic network of Lauritzen and Spiegelhalter (1988). You open
it from the examples, look at its nodes, states and probability tables, compile it, enter evidence and read
the updated probabilities. It takes about ten minutes. The last part shows how to build a network like it
from scratch.

*Em português: [Sua primeira rede bayesiana](../pt/primeira-rede.md).*

Before you start, [install and run UnBBayes](install.md).

The screenshots follow the light or dark look of this site; switch with the toggle at the top of the
page. UnBBayes has both themes too: the sun (**Light theme**) and moon (**Dark theme**) buttons in its toolbar.

<!-- tutorial-test: unbbayes.docs.FirstNetworkPageTest -->
<!-- The test reads the tables of sections 3 and 4 and the command-line output from this page and from
     docs/pt/primeira-rede.md, and checks every number against UnBBayes (#152, #410). -->

!!! success "Checked by a test"
    Every probability on this page is recomputed from `examples/bn/net/asia.net` on each build by
    [`FirstNetworkPageTest`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java), so the numbers
    you see are the numbers UnBBayes gives. See [Tutorials](../tutorials/index.md) for the others.

## The story

> A patient comes to a chest clinic with shortness of breath (*dyspnoea*). Dyspnoea can be caused by
> tuberculosis, lung cancer or bronchitis, or by none of them. A recent visit to Asia raises the chance of
> tuberculosis; smoking raises the chance of lung cancer and of bronchitis. A chest X-ray does not tell
> tuberculosis from lung cancer.

The network has eight nodes, each with the states `yes` and `no`:

| Node | Description | Parents |
|---|---|---|
| A | Visit to Asia? | |
| S | Smoker? | |
| T | Has tuberculosis | A |
| L | Has lung cancer | S |
| B | Has bronchitis | S |
| E | Tuberculosis or cancer | T, L |
| X | Positive X-ray? | E |
| D | Dyspnoea? | B, E |

An arc (arrow) goes from each parent to its child: `A → T`, `S → L`, `S → B`, `T → E`, `L → E`,
`E → X`, `B → D` and `E → D`.

## 1. Open the example

If your version has **File > Open Example...**, choose it, pick *Chest clinic* and press **Open**. While no network is
open, one click on *Chest clinic* in the middle of the window does the same. The example opens as a copy: **Save** asks
where to keep it.

![The main window with no network open: start a new network, open one, or try Chest clinic, Oil wildcatter or Car buyer](../assets/open-example/1-start-en-light.png#only-light)
![The main window with no network open: start a new network, open one, or try Chest clinic, Oil wildcatter or Car buyer](../assets/open-example/1-start-en-dark.png#only-dark)

In an older version, open the file:

1. Choose **File > Open...**.
2. Go to the `examples/bn/net/` folder of your UnBBayes folder and open `asia.net`.

Or start UnBBayes with the file: `java -jar unbbayes.jar -gui -n examples/bn/net/asia.net`.

The same network is in [`examples/bn/net/asia.net`](../../examples/bn/net/asia.net) in the
source code, and in XMLBIF format in `examples/bn/xml-bif/asia.xml`.

**Or open it from the gallery.** Choose **File > Open from Gallery...**, pick *Asia (chest clinic)* in the list and press **Open**. UnBBayes shows the model's credit, source and licence first, downloads the file from its source on your computer, checks it against its pinned SHA-256 and opens it. See [Open a model from the gallery](../user-guide/open-from-gallery.md) (available from UnBBayes 4.50.0).

![The Open from Gallery window with Asia selected: its credit, source and licence on the right](../assets/gallery-desktop/open-from-gallery-en.png#only-light)
![The Open from Gallery window with Asia selected: its credit, source and licence on the right](../assets/gallery-desktop/open-from-gallery-en-dark.png#only-dark)

**Or download it from the gallery.** On [Download a model from the gallery](../gallery/index.md), press **Download .net** in the *Asia (chest clinic)* entry. Then choose **File > Open...**, go to your downloads folder and open `asia.net`. It opens in older versions too: checked back to UnBBayes 4.22. It is the same network; the file also credits its authors and its source in the network's properties.

![The Asia entry on the gallery's download page: its size, the Download .net and Source buttons, and its credit](../assets/tutorials/first-network-gallery/light/gallery-download.png#only-light)
![The Asia entry on the gallery's download page: its size, the Download .net and Source buttons, and its credit](../assets/tutorials/first-network-gallery/dark/gallery-download.png#only-dark)

![File > Open... with asia.net selected in the downloads folder](../assets/tutorials/first-network-gallery/light/gallery-download-open.png#only-light)
![File > Open... with asia.net selected in the downloads folder](../assets/tutorials/first-network-gallery/dark/gallery-download-open.png#only-dark)

A window titled **Chest-clinic [asia.net]** opens in *edit mode*: each node is a rounded box with its name,
and the arcs are arrows.

![The Asia network open in edit mode: eight nodes, A, S, T, L, B, E, X and D, joined by arrows](../assets/tutorials/first-network/light/01-open.png#only-light)
![The Asia network open in edit mode: eight nodes, A, S, T, L, B, E, X and D, joined by arrows](../assets/tutorials/first-network/dark/01-open.png#only-dark)


## 2. Nodes, states and probability tables

Click a node to select it. Its name and description appear in the **Name** and **Description** fields, and
its *conditional probability table* (CPT) appears in the **Table** tab above the drawing. If a node is out
of sight (`X` and `D` are at the bottom), scroll or maximize the window.

![Node D selected: its name and description at the top, and its probability table with one column per combination of B and E](../assets/tutorials/first-network/light/02-table.png#only-light)
![Node D selected: its name and description at the top, and its probability table with one column per combination of B and E](../assets/tutorials/first-network/dark/02-table.png#only-dark)


- A node without parents has a single row: its *prior* probabilities. `A` (Visit to Asia?) is `yes` with
  probability 0.01; `S` (Smoker?) is `yes` with 0.5.
- A node with parents has one column for each combination of its parents' states. Each column adds up to 1.
  The table of `D` (Dyspnoea?), whose parents are `B` and `E`:

    | D | B = yes, E = yes | B = yes, E = no | B = no, E = yes | B = no, E = no |
    |---|---|---|---|---|
    | yes | 0.9 | 0.8 | 0.7 | 0.1 |
    | no | 0.1 | 0.2 | 0.3 | 0.9 |

  Read the first column as: *if the patient has bronchitis and tuberculosis or cancer, the probability of
  dyspnoea is 0.9*.
- `E` (Tuberculosis or cancer) is a logical OR: it is `yes` with probability 1 when `T` or `L` is `yes`,
  and 0 otherwise.

The other tables:

| Node | Probability of `yes` |
|---|---|
| T | 0.05 if A = yes, 0.01 if A = no |
| L | 0.1 if S = yes, 0.01 if S = no |
| B | 0.6 if S = yes, 0.3 if S = no |
| X | 0.98 if E = yes, 0.05 if E = no |

To change a probability, double-click its cell in the table, type the new value and press **Enter**. The
**+** (Add state) and **−** (Remove state) buttons next to the Name field add and remove states of the
selected node.

## 3. Compile

Click the **Compile Bayesian Network** button in the window's toolbar (hover over the buttons to see their
names). UnBBayes builds a *junction tree*, the structure it uses to compute probabilities, and switches to
*compiled mode*:

- on the left, the *evidence tree* lists every node by its name (`X`, `B`, ...) with the probability of each
  state in percent and a bar (`yes 11.03%`);
- on the right, the network, each node drawn as a box with its states, their probabilities and bars.

![Compiled mode: the evidence tree on the left and the network on the right, every node showing the probabilities of yes and no](../assets/tutorials/first-network/light/03-compiled.png#only-light)
![Compiled mode: the evidence tree on the left and the network on the right, every node showing the probabilities of yes and no](../assets/tutorials/first-network/dark/03-compiled.png#only-dark)

Before any evidence, these are the prior probabilities of `yes`:

| Node | P(yes) |
|---|---|
| A Visit to Asia? | 1.00 % |
| S Smoker? | 50.00 % |
| T Has tuberculosis | 1.04 % |
| L Has lung cancer | 5.50 % |
| B Has bronchitis | 45.00 % |
| E Tuberculosis or cancer | 6.48 % |
| X Positive X-ray? | 11.03 % |
| D Dyspnoea? | 43.60 % |

To go back and edit the network, click **Return to edit mode**.

## 4. Enter evidence and read the posteriors

The patient's X-ray is positive.

1. In the evidence tree, under **X**, double-click the state **yes**. It becomes `yes 100%`, and `X` gets a
   check mark and a green border: it has evidence (a *finding*). The other nodes do not change yet.
2. Click **Propagate evidence** (or press Ctrl + P).

Every probability is updated given the evidence: these are the *posterior* probabilities.

| Node | P(yes) before | P(yes \| X = yes) |
|---|---|---|
| T Has tuberculosis | 1.04 % | **9.24 %** |
| L Has lung cancer | 5.50 % | **48.87 %** |
| B Has bronchitis | 45.00 % | **50.63 %** |
| E Tuberculosis or cancer | 6.48 % | 57.60 % |
| S Smoker? | 50.00 % | 68.78 % |
| D Dyspnoea? | 43.60 % | 64.08 % |
| A Visit to Asia? | 1.00 % | 1.32 % |

![After X = yes and Propagate evidence: T is 9.24%, L 48.87%, B 50.63%](../assets/tutorials/first-network/light/04-xray.png#only-light)
![After X = yes and Propagate evidence: T is 9.24%, L 48.87%, B 50.63%](../assets/tutorials/first-network/dark/04-xray.png#only-dark)

A positive X-ray makes lung cancer about nine times more likely, and also raises tuberculosis. Bronchitis
changes less: the X-ray does not depend on it, only on smoking, which the X-ray makes more likely.

Add more evidence the same way. The patient also has dyspnoea (`D = yes`), and then says they recently
visited Asia (`A = yes`):

| Node | X = yes | X = yes, D = yes | X = yes, D = yes, A = yes |
|---|---|---|---|
| T Has tuberculosis | 9.24 % | 11.39 % | **39.17 %** |
| L Has lung cancer | 48.87 % | 62.13 % | **44.43 %** |
| B Has bronchitis | 50.63 % | 68.19 % | 62.88 % |
| E Tuberculosis or cancer | 57.60 % | 72.87 % | 81.38 % |
| S Smoker? | 68.78 % | 78.56 % | 70.20 % |

The visit to Asia makes tuberculosis much more likely, and lung cancer *less* likely, although nothing was
said about smoking: tuberculosis now *explains away* the X-ray. This reasoning in both directions, from
causes to effects and back, is what a Bayesian network does.

![With X, D and A all yes: T rises to 39.17% and L falls to 44.43%](../assets/tutorials/first-network/light/05-explaining-away.png#only-light)
![With X, D and A all yes: T rises to 39.17% and L falls to 44.43%](../assets/tutorials/first-network/dark/05-explaining-away.png#only-dark)


To start over, click **Reset beliefs** (Ctrl + R), which removes all evidence. To remove the evidence of
one node only, click its name in the evidence tree, then click **Remove evidence of selected node**
(Ctrl + Shift + R); the probabilities are updated at once.

## 5. Build it yourself

To create the network from scratch:

1. **File > New... > BN** opens an empty network in edit mode.
2. Click **Insert probabilistic variable** in the toolbar, then click the drawing area to place a node.
   A new node is named `C` followed by a number and has the states `false` and `true`.
3. With the node selected, type its name (for example `A`) in **Name** and press **Enter**, then its
   description (`Visit to Asia?`) in **Description** and press **Enter**. To rename a state, double-click
   it in the first column of the table, type `yes` (or `no`) and press **Enter**; use **+** and **−** for
   more or fewer states.
4. Click **Insert edge**, then drag from a parent to its child (for example from `A` to `T`). The child's
   table gets a column for each state of the new parent.
5. Fill in each table with the numbers above. Each column must add up to 1. A new node's table starts
   with `false` = 1 and `true` = 0.
6. Compile, and compare your probabilities with the ones on this page.
7. Save with **File > Save as...** and type a file name ending in `.net`. The `.net` format (Hugin) keeps
   nodes, states, tables and positions; XMLBIF (`.xml`) and `.net.gz` are also available. See
   [File formats](../reference/file-formats.md) for what each format keeps.
8. Close the network's window. If you changed something after saving, UnBBayes asks first: **Save**, **Don't
   save** or **Cancel**. Compiling and evidence are not changes, because a file doesn't hold them.

![Save changes to asia.net? Cancel, Don't save, Save](../assets/unsaved-changes/close-en-light.png#only-light)
![Save changes to asia.net? Cancel, Don't save, Save](../assets/unsaved-changes/close-en-dark.png#only-dark)

When you quit, UnBBayes asks once about every network with changes. Leave **Save it** checked for the ones you
want to keep.

![Quit UnBBayes? asia.net and ChestClinic.net have changes that aren't saved, each with Save it checked. Keep working, Save and quit](../assets/unsaved-changes/quit-en-light.png#only-light)
![Quit UnBBayes? asia.net and ChestClinic.net have changes that aren't saved, each with Save it checked. Keep working, Save and quit](../assets/unsaved-changes/quit-en-dark.png#only-dark)

## 6. Try a bigger model

Asia has eight nodes. UnBBayes also comes with five larger models from the
[gallery](../gallery/list.md), in `examples/gallery/bnlearn/`. *Insurance* has 27 nodes and 52 arcs. It
estimates the costs of a car-insurance claim from the driver, the car and where it is kept (model by
J. Binder, D. Koller, S. Russell and K. Kanazawa, 1997).

1. Choose **File > Open...**, go to `examples/gallery/bnlearn/` and open `insurance.net`.
2. Compile.
3. In the evidence tree, open **Age** and double-click **Adolescent**, then click **Propagate evidence**.
4. Open **Accident** and compare its states with the ones before the finding:

| Accident | Before | Age = Adolescent |
|---|---:|---:|
| None | 71.59 % | 58.09 % |
| Mild | 8.85 % | 12.59 % |
| Moderate | 8.03 % | 11.80 % |
| Severe | 11.53 % | 17.52 % |

Nothing was entered about how the teenager drives, yet the chance of no accident drops by more than 13
points. In this model, age sets the driver's risk aversion and skill, these set the driving quality, and
driving quality is one of the causes of Accident.

![Insurance compiled, with Age = Adolescent: the evidence tree on the left shows the beliefs of Accident](../assets/tutorials/first-network-bigger/light/06-insurance.png#only-light)
![Insurance compiled, with Age = Adolescent: the evidence tree on the left shows the beliefs of Accident](../assets/tutorials/first-network-bigger/dark/06-insurance.png#only-dark)

The other four are Sachs, CHILD, Hailfinder and Win95pts. [Gallery models](../gallery/list.md) lists
their sources and credits.

## Check it from the command line

UnBBayes also runs without the editor. Write the evidence in a text file, one `NODE: STATE` per line:

```text title="evidence.txt"
# the X-ray is positive
X: yes
```

Then run, in the UnBBayes folder (see [command-line options](install.md#command-line-options)):

```sh
java -jar unbbayes.jar -n examples/bn/net/asia.net -i evidence.txt -q T -q L -q B
```

```text
T=0.092410885,0.9075892
L=0.48871142,0.51128864
B=0.5063262,0.49367386
```

Each line gives the probabilities of the states `yes` and `no`: P(T = yes | X = yes) = 0.0924,
P(L = yes | X = yes) = 0.4887, P(B = yes | X = yes) = 0.5063, the numbers of step 4. This output was
checked against the current code on every build, and 4.22.18 (2020) gives the same numbers.

## Next steps

- Open the other examples in `examples/bn/`, for example `alarm.net` in `net/` or `WetGrass.xml` in `xml-bif/`.
- [The Bayesian network editor](../user-guide/editor.md): every menu, button and shortcut.
- [Modelling](../modelling/index.md): MEBN/PR-OWL, learning and sampling.
- [Developer](../developer/index.md): do the same from Java code with
  [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md).

## Reference

S. L. Lauritzen and D. J. Spiegelhalter (1988). Local computations with probabilities on graphical
structures and their application to expert systems. *Journal of the Royal Statistical Society, Series B*,
50(2), 157–224.

# A first MEBN model and query

A Bayesian network has a fixed set of nodes. A *Multi-Entity Bayesian Network* (MEBN) is a template instead: an
*MTheory* says how any starship, zone or sensor report relates to the others, and UnBBayes builds a Bayesian
network for the situation at hand, the *situation-specific Bayesian network* (SSBN), when you ask a question.
In this tutorial you open the *Starship* MTheory, load a situation with five starships, ask how much danger our
own starship is in, then add one finding and ask again. It takes about fifteen minutes.

*Em português: [Um primeiro modelo MEBN e uma consulta](../pt/mebn.md).
Without the editor, from Java code: [A first MEBN query with the API](mebn-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md): an SSBN is an ordinary Bayesian network, read
the same way.

<!-- tutorial-test: unbbayes.docs.MebnPageTest -->
<!-- MebnPageTest opens the same MTheory, loads the same situation, adds the same finding and checks the
     findings table and the probabilities table of this page and of docs/pt/mebn.md. MebnNoisyMaxPageTest
     (Noisy-MAX module) checks the Noisy-MAX table (#420, #443), MebnGibbsPageTest (MEBN Gibbs module) the
     Gibbs table (#556). -->

!!! success "Checked by a test"
    The findings and every probability on this page are recomputed from `StarTrek.ubf` on each build by
    [`MebnPageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/MebnPageTest.java), and the
    Noisy-MAX table by
    [`MebnNoisyMaxPageTest`](../../modules/unbbayes.prs.mebn.ssbn.noisymax/src/test/java/unbbayes/docs/MebnNoisyMaxPageTest.java),
    and the Gibbs table by
    [`MebnGibbsPageTest`](../../modules/unbbayes.prs.mebn.simulation.sampling.GibbsSampling/src/test/java/unbbayes/docs/MebnGibbsPageTest.java)
    (with a fixed seed), so the numbers you see are the numbers UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the MEBN plug-in

MEBN is a plug-in. From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.prs.mebn-<version>-dist.zip` and unzip it into the `plugins/` folder of your UnBBayes folder. Start
UnBBayes again: **File > Open** now opens `.ubf` files (MTheories), and the tool bar has a button for a new
MEBN. The last two sections also use the **MEBN Noisy-MAX** plug-in
(`unbbayes.prs.mebn.ssbn.noisymax-<version>-dist.zip`) and the **MEBN Gibbs** plug-in
(`unbbayes.prs.mebn.simulation.sampling.GibbsSampling-<version>-dist.zip`), installed the same way.
MEBN Gibbs needs two more plug-ins, which you install the same way: the Gibbs sampling plug-in
(`unbbayes.simulation.sampling.GibbsSampling-<version>-dist.zip`) and the one it needs, Monte Carlo sampling
(`unbbayes.simulation.montecarlo.sampling-<version>-dist.zip`). If one of them is missing, **Grounded Gibbs Sampling**
is not in the **SSBN Algorithm** list, and UnBBayes shows a notice at start-up that names the missing plug-in:
unzip its ZIP too and start UnBBayes again.

![The notice at start-up: Gibbs sampling cannot be used, because it needs the Monte Carlo sampling plug-in](../assets/tutorials/mebn/light/missing-plugin.png#only-light)
![The notice at start-up: Gibbs sampling cannot be used, because it needs the Monte Carlo sampling plug-in](../assets/tutorials/mebn/dark/missing-plugin.png#only-dark)

You can also unzip plug-ins into **`~/.unbbayes/plugins`**, a folder of your own in your home folder, which UnBBayes
creates the first time it starts. Plug-ins there stay when you replace the installation. Put each plug-in in only one
of the two folders: a second copy is refused.

### Find the plug-in

Open **File > New...**: **MEBN** has its own icon, an MFrag; the same icon is on its tool-bar button. Since MEBN 1.21.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![File > New... with BN and MEBN and their icons](../assets/tutorials/mebn/light/00-menu.png#only-light)
![File > New... with BN and MEBN and their icons](../assets/tutorials/mebn/dark/00-menu.png#only-dark)

## The model

The plug-in folder has the example `examples/mebn/StarTrek/`
(`plugins/unbbayes.prs.mebn-<version>/examples/mebn/StarTrek/` in your UnBBayes folder,
[`modules/unbbayes.prs.mebn/examples/mebn/StarTrek`](../../modules/unbbayes.prs.mebn/examples/mebn/StarTrek)
in the source code). Our starship meets other starships in deep space. Each one may be cloaked, may be a
freighter or a warbird, and may be at torpedo or phaser range. Its *harm potential* depends on these; the
*danger to self* of our starship depends on the harm potential of all the others, however many there are.

- `StarTrek.ubf` and `StarTrek.owl`: the MTheory, in PR-OWL. Keep the two files together.
  From MEBN 1.24.0, a `.ubf` file that was cut off, for example by a broken copy, opens with a message that says
  what is missing ([#3584](https://github.com/UnBBayes/unbbayes/issues/3584)).
- `KnowledgeBase_Situation1.plm`: a situation, in PowerLoom's language: the starships ST0 (ours) to ST4, three
  zones, four sensor reports, time steps T0 to T3, and what is known about them.

## 1. Open the MTheory

Choose **File > Open...** and open `StarTrek.ubf`. The MEBN editor shows the *MTheory tree* on the left: the
MTheory, its *MFrags* (fragments) and, under each, its nodes. In the tree, double-click **DangerToSelf_MFrag**.

![The MEBN editor with DangerToSelf_MFrag open: three context nodes isA, IsOwnStarship and not s = st, the input nodes OperatorSpecies and HarmPotential, and the resident node DangerToSelf(s, t)](../assets/tutorials/mebn/light/01-mtheory.png#only-light)
![The MEBN editor with DangerToSelf_MFrag open: three context nodes isA, IsOwnStarship and not s = st, the input nodes OperatorSpecies and HarmPotential, and the resident node DangerToSelf(s, t)](../assets/tutorials/mebn/dark/01-mtheory.png#only-dark)

An MFrag has three kinds of nodes:

- **resident** nodes (yellow, rounded) are the random variables the MFrag defines, here **DangerToSelf(s, t)**,
  with its probability table;
- **input** nodes (grey) are random variables defined in another MFrag and used here as parents:
  **HarmPotential(st, t)** of every other starship *st*;
- **context** nodes (green) say when the MFrag applies: *s* is our own starship (**IsOwnStarship(s)**) and *st*
  is another one (**¬(s = st)**).

## 2. Load the situation

The MTheory knows no starship yet. The first button right of **KB: Default** is **Load Knowledge Base**: click
it, open `KnowledgeBase_Situation1.plm`, and UnBBayes says it loaded.

![The message "Knowledge Base was successfully loaded" over the MEBN editor](../assets/tutorials/mebn/light/02-kb-loaded.png#only-light)
![The message "Knowledge Base was successfully loaded" over the MEBN editor](../assets/tutorials/mebn/dark/02-kb-loaded.png#only-dark)

Click **OK**. The fifth button above the tree, **Show findings editing pane**, lists every random variable with
its number of findings in blue; select one to see them below. For **StarshipClass(st)**: ST2 is a warbird and
ST1 a freighter. Drag the divider above **Description** down to see the whole list.

![The findings pane: every random variable with its number of findings; StarshipClass(st) selected, with StarshipClass(ST2) = WarBird and StarshipClass(ST1) = Freighter below](../assets/tutorials/mebn/light/03-findings.png#only-light)
![The findings pane: every random variable with its number of findings; StarshipClass(st) selected, with StarshipClass(ST2) = WarBird and StarshipClass(ST1) = Freighter below](../assets/tutorials/mebn/dark/03-findings.png#only-dark)

The random variables with findings:

| Random variable | Findings |
|---|---|
| CloakMode | 3 |
| DistFromOwn | 4 |
| IsOwnStarship | 5 |
| ItExists | 5 |
| SRClass | 3 |
| SRDistance | 3 |
| StarshipClass | 2 |
| StarshipZone | 4 |
| Subject | 3 |
| ZoneMD | 2 |
| ZoneNature | 2 |

## 3. Ask a question

How much danger is our starship ST0 in at time T0? Click the first button of the tool bar, **Execute Query**.
Select **DangerToSelf(s, t)** and click the green arrow.

![The Query dialog: "Select a random variable:" and the list of random variables, DangerToSelf(s, t) selected; a red Close button and a green arrow](../assets/tutorials/mebn/light/04-query-node.png#only-light)
![The Query dialog: "Select a random variable:" and the list of random variables, DangerToSelf(s, t) selected; a red Close button and a green arrow](../assets/tutorials/mebn/dark/04-query-node.png#only-dark)

Choose the arguments: **ST0** for the starship (argument 0) and **T0** for the time step (argument 1). Then
click the last button, **Execute Query**.

![The Query dialog: "Select the arguments' values:", Starship_label ST0 and TimeStep_label T0; Back, Close and Execute Query buttons](../assets/tutorials/mebn/light/05-query-arguments.png#only-light)
![The Query dialog: "Select the arguments' values:", Starship_label ST0 and TimeStep_label T0; Back, Close and Execute Query buttons](../assets/tutorials/mebn/dark/05-query-arguments.png#only-dark)

UnBBayes builds the SSBN: one node for each random variable of each entity the question needs, with the
findings entered (a green tick), and compiles it. The query node, **DangerToSelf__ST0_T0**, is last in the tree
on the left.

![The SSBN, compiled: nodes such as ZoneNature__Z1, ZoneFShips__z1, StarshipClass__ST2 with their probabilities; the tree on the left ends with DangerToSelf__ST0_T0, Un 74.43%](../assets/tutorials/mebn/light/06-ssbn.png#only-light)
![The SSBN, compiled: nodes such as ZoneNature__Z1, ZoneFShips__z1, StarshipClass__ST2 with their probabilities; the tree on the left ends with DangerToSelf__ST0_T0, Un 74.43%](../assets/tutorials/mebn/dark/06-ssbn.png#only-dark)

The danger is *Un*acceptable with 74.43 % (column **Situation 1** below). The harm potential of each other
starship tells why: ST2 is a cloaked warbird at torpedo range (100 %), ST4 is cloaked at phaser range
(90.81 %), and nothing is known about the class of ST3 (48.23 %). ST1 is a freighter (5 %).

!!! note "74.58 % instead of 74.43 %?"
    You have MEBN 1.23.1 or earlier. The example model of those versions has a typing mistake in the script of
    `SRDistance`, so a sensor report says nothing about the distance of a ship. MEBN 1.24.0 corrects it
    ([#3149](https://github.com/UnBBayes/unbbayes/issues/3149)).

## 4. Add a finding and ask again

A new sensor report says ST3 is a freighter. Go back with **Return to edit mode** (the pencil in the SSBN's
tool bar), open the findings pane again, select **StarshipClass(st)** and click the pencil below the list,
**Edit findings of selected node**. Choose **ST3** as the argument and **Freighter** as the state, then click
**+** (**Add finding**).

![The findings pane editing StarshipClass: argument ST3 (Starship), State Freighter; a Back and an Add finding button](../assets/tutorials/mebn/light/07-new-finding.png#only-light)
![The findings pane editing StarshipClass: argument ST3 (Starship), State Freighter; a Back and an Add finding button](../assets/tutorials/mebn/dark/07-new-finding.png#only-dark)

Run the same query again, **DangerToSelf** with **ST0** and **T0**.

![The new SSBN: StarshipClass__ST3 is Freighter with a green tick, HarmPotential__st3_T0 true 1%, DangerToSelf__ST0_T0 Un 71.08%](../assets/tutorials/mebn/light/08-ssbn-freighter.png#only-light)
![The new SSBN: StarshipClass__ST3 is Freighter with a green tick, HarmPotential__st3_T0 true 1%, DangerToSelf__ST0_T0 Un 71.08%](../assets/tutorials/mebn/dark/08-ssbn-freighter.png#only-dark)

| Node | State | Situation 1 | With ST3 = Freighter |
|---|---|---|---|
| DangerToSelf__ST0_T0 | Un | 74.43 % | **71.08 %** |
| DangerToSelf__ST0_T0 | Hi | 13.75 % | 15.10 % |
| DangerToSelf__ST0_T0 | Medium | 7.05 % | 8.00 % |
| DangerToSelf__ST0_T0 | Low | 4.76 % | 5.83 % |
| HarmPotential__st1_T0 | true | 5.00 % | 5.00 % |
| HarmPotential__st2_T0 | true | 100.00 % | 100.00 % |
| HarmPotential__st3_T0 | true | 48.23 % | **1.00 %** |
| HarmPotential__st4_T0 | true | 90.81 % | 90.81 % |

ST3 is now almost harmless, but the danger drops only a little: the cloaked warbird ST2 and the cloaked ST4
are still there. The SSBN was rebuilt for the new situation; the MTheory did not change. Some node names
spell an entity in lower case (`st3`) and others in upper case (`ST3`); they are the same starship
([#558](https://github.com/UnBBayes/unbbayes/issues/558)).

**If the findings can't all be true**, there is no answer to show. MEBN 1.24.0 and later say so in a message; earlier
versions show 0 for every state, with no message. Your findings stay. Until you remove or change one of them, the other
nodes show their probabilities without any findings, and the status line says so. To see it, open `StarTrek_Laxmi.ubf`
with the situation `KB_Laxmi.plm`, both in the StarTrek examples, and ask **OperatorSpecies** for **ST0**: the situation
says Romulan, which that model rules out.

## 5. Another SSBN algorithm: Noisy-MAX

The **MEBN Noisy-MAX** plug-in adds an SSBN algorithm for random variables that combine many parents with a
maximum (an OR is the maximum of true/false values). Instead of one table over all parents, it splits the
combination into a chain of small nodes. It needs the Noisy-MAX plug-in installed (see
[Install the MEBN plug-in](#install-the-mebn-plug-in)).

The Noisy-MAX plug-in folder has the example `examples/or.ubf`: **OR(x)** is the OR of **Parent(y)** over all
entities *y*, and the MTheory has three, **a**, **b** and **c**, each Parent being *Yes* with 50 %.

1. Open `or.ubf`. Click **Execute Query**, select **OR(x)**, choose **a** and execute: P(OR = Yes) =
   1 − 0.5 × 0.5 × 0.5, from an SSBN of the three parents and OR.

    ![The SSBN of OR(a): Parent__A, Parent__B and Parent__C at 50% each, all parents of OR__a, Yes 87.5%](../assets/tutorials/mebn-noisy-max/light/01-or-default.png#only-light)
    ![The SSBN of OR(a): Parent__A, Parent__B and Parent__C at 50% each, all parents of OR__a, Yes 87.5%](../assets/tutorials/mebn-noisy-max/dark/01-or-default.png#only-dark)

2. Click **Return to edit mode**, then **Open MEBN Options** (the gear of the tool bar). In the tab
   **SSBN Algorithm**, select **NoisyMaxSSBN** and click **Confirm**. The parameter ε is the error margin
   below which a table counts as a Noisy-MAX.

    ![The MEBN Options dialog, SSBN Algorithm tab: the algorithms Bayes-Ball Algorithm, Default Algorithm and NoisyMaxSSBN, NoisyMaxSSBN selected; the parameter ε 5.0E-5; Confirm and Cancel](../assets/tutorials/mebn-noisy-max/light/02-options.png#only-light)
    ![The MEBN Options dialog, SSBN Algorithm tab: the algorithms Bayes-Ball Algorithm, Default Algorithm and NoisyMaxSSBN, NoisyMaxSSBN selected; the parameter ε 5.0E-5; Confirm and Cancel](../assets/tutorials/mebn-noisy-max/dark/02-options.png#only-dark)

3. Run the same query again. The answer is the same, but the SSBN has a *Leak* node under each parent and a
   *Partition* node that combines two of them, so OR has two parents instead of three.

    ![The SSBN with NoisyMaxSSBN: Leak_Parent__A, B and C under the parents, Partition_Leak_Parent__B combining B and C, and OR__a with Yes 87.5%](../assets/tutorials/mebn-noisy-max/light/03-or-noisy-max.png#only-light)
    ![The SSBN with NoisyMaxSSBN: Leak_Parent__A, B and C under the parents, Partition_Leak_Parent__B combining B and C, and OR__a with Yes 87.5%](../assets/tutorials/mebn-noisy-max/dark/03-or-noisy-max.png#only-dark)

| Algorithm | Nodes in the SSBN | P(OR__a = Yes) |
|---|---|---|
| Default Algorithm | 4 | 87.50 % |
| NoisyMaxSSBN | 8 | 87.50 % |

With three parents the default table is small anyway. With many parents, a table over all of them grows
exponentially, while the Noisy-MAX chain grows linearly; that is when this algorithm pays off.

## 6. Another SSBN algorithm: Gibbs sampling

The **MEBN Gibbs** plug-in adds the SSBN algorithm **Grounded Gibbs Sampling**: it builds the same SSBN, then
*estimates* the probabilities by sampling instead of computing them exactly. Gibbs sampling redraws part of the
network at a time, given the rest. When a node is a deterministic function of its parents, like OR, redrawing
one node at a time cannot leave a state, so the plug-in redraws a node together with the nodes it is tied to
(*block* moves). It runs **4 chains** from different starting states that agree with the findings, drops the
first half of each chain (*burn-in*), and stops when the chains agree (*R-hat*) and the estimates are precise
enough, after at most 2,000,000 steps or 10 seconds. If that is not enough, it warns that the probabilities
may be wrong. It needs the Gibbs plug-in installed (see [Install the MEBN plug-in](#install-the-mebn-plug-in));
the [approximate inference tutorial](approximate-inference.md#3-gibbs-sampling) explains the method on a
Bayesian network.

1. Open `or.ubf`. Click **Open MEBN Options**; in the tab **SSBN Algorithm**, select
   **Grounded Gibbs Sampling** and click **Confirm**.

    ![The MEBN Options dialog, SSBN Algorithm tab: the algorithms in one row, Grounded Gibbs Sampling selected; Confirm and Cancel](../assets/tutorials/mebn-gibbs/light/01-options.png#only-light)
    ![The MEBN Options dialog, SSBN Algorithm tab: the algorithms in one row, Grounded Gibbs Sampling selected; Confirm and Cancel](../assets/tutorials/mebn-gibbs/dark/01-options.png#only-dark)

2. Click **Execute Query**, select **OR(x)**, choose **a** and execute. The SSBN is the one of the default
   algorithm, and the probabilities are close to the exact ones. The parents show exactly 50 %: Gibbs redraws
   each parent together with OR, and averages the probabilities of each draw rather than counting states.

    ![The SSBN of OR(a) with Gibbs sampling: Parent__A, Parent__B and Parent__C 50%, OR__a Yes 87.62%](../assets/tutorials/mebn-gibbs/light/02-or-gibbs.png#only-light)
    ![The SSBN of OR(a) with Gibbs sampling: Parent__A, Parent__B and Parent__C 50%, OR__a Yes 87.62%](../assets/tutorials/mebn-gibbs/dark/02-or-gibbs.png#only-dark)

3. Open `StarTrek.ubf`, load `KnowledgeBase_Situation1.plm` as in step 2, choose **Grounded Gibbs Sampling**
   again (each MTheory window keeps its own algorithm) and ask the question of step 3, **DangerToSelf** with
   **ST0** and **T0**. After a few seconds the SSBN appears, with no warning, and **DangerToSelf__ST0_T0** is
   close to the exact answer of step 3.

    ![The Starship SSBN with Gibbs sampling: in the list, DangerToSelf__ST0_T0 Hi 13.73%, Low 4.63%, Medium 7.02%, Un 74.62%; no warning](../assets/tutorials/mebn-gibbs/light/03-starship.png#only-light)
    ![The Starship SSBN with Gibbs sampling: in the list, DangerToSelf__ST0_T0 Hi 13.73%, Low 4.63%, Medium 7.02%, Un 74.62%; no warning](../assets/tutorials/mebn-gibbs/dark/03-starship.png#only-dark)

| Query | Node = state | Gibbs | Exact | Gibbs warns |
|---|---|---|---|---|
| OR(a) | OR__a = Yes | 87.62 % | 87.50 % | no |
| OR(a) | Parent__A = Yes | 50.00 % | 50.00 % | no |
| DangerToSelf(ST0, T0) | DangerToSelf__ST0_T0 = Un | 74.62 % | 74.43 % | no |

*Exact* is the Default Algorithm. Sampling is random, so your numbers will differ a little; a run without a
warning is within **2 percentage points** of the exact value. Over 20 runs the largest difference was 0.8
points on `or.ubf` and 0.4 points on the Starship query, which took 2 to 8 seconds. The Default Algorithm is
exact and fast on SSBNs of this size; Gibbs sampling pays off when the SSBN is too large for exact inference.
If Gibbs does warn (for example, when it hits the 10-second limit before the chains agree), the warning gives
the largest R-hat and standard error, and the probabilities may be off by more than 2 points.

**When an SSBN is too large.** A node's table has a cell for each combination of its states and its parents'
states, so it doubles with each two-state parent: with 30 entities, `OR__a` reads 30 `Parent` nodes, and one table for it
would need 2^31 cells. Before it builds any table, a query checks every node's table against a budget that follows the heap (its size
over 2,048 bytes a cell, and at least 1,048,576 cells: 4,194,304 on an 8 GB heap).

MEBN 1.24.0 and later can give a node over that budget a **chain** of small tables instead of the large one, with the same
answer. A chain is possible when all the conditions of the script are over the same variables, as in
`if any y have (...) [...] else if any y have (...) [...]`. A script with one condition over `y` and another over `x` can't
have one yet.

In the network, the node then has helper nodes, such as `OR__a__chain1`, one after the other. Each reads the parents of one
entity and passes on what the script needs to know so far. **The arrows from the parents go to the helper nodes, not to
`OR__a`, and that is correct.** The description of a helper node says which node it belongs to. A saved network has them too.

If the node can't have a chain, the query stops at once with an error that names the node, its size, the budget and the heap,
and says why there is no chain. It also stops if the estimated junction tree is over 100,000,000 cells, and names the largest
clique.
Query with fewer entities, add findings that narrow the parents, or raise a budget by starting UnBBayes with
`-Dunbbayes.mebn.maxTableCells=<cells>` or `-Dunbbayes.mebn.maxJunctionTreeCells=<cells>` (0 turns the check off).
`-Dunbbayes.mebn.countingChains=off` turns the chains off.

## 7. Find the mistakes in a script

The probability table of a resident node is a script, and **Compile** checks it. MEBN 1.24.0 and later show every
mistake at once; earlier versions stop at the first one. Return to edit mode, double-click **DangerToSelf(s, t)** in
the MTheory tree and click **Edit Table**, the grid button of the **Resident Node** panel that opens. In the script
editor, replace the script with this one and click **Compile**:

```text
if any st have ( Operatorspecies = Klingon ) [
  Un = 1 - Hgih,
  Hi = .2
] else [
  Un = "a"
]
```

![The script editor with the message "Errors in the script: 3" and the three errors; Operatorspecies is selected in the script](../assets/tutorials/mebn-script/light/01-errors.png#only-light)
![The script editor with the message "Errors in the script: 3" and the three errors; Operatorspecies is selected in the script](../assets/tutorials/mebn-script/dark/01-errors.png#only-dark)

The first mistake is selected in the script, and the list gives the place of each one:

| Line | Column | Mistake |
|---|---|---|
| 1 | 18 | `Operatorspecies` is not a parent of the node; the message suggests `OperatorSpecies`. |
| 2 | 12 | `Hgih` has no value: it is `Hi` misspelt. |
| 5 | 8 | `"a"` is text, and a probability is a number. |

A script can also compile and still not say what you meant. Compile this one:

```text
[
  Un = .5,
  Hgih = .5
]
```

![The message "The script compiles, with warnings: 1": Hgih is not a state of DangerToSelf, so it is a variable, and nothing uses it](../assets/tutorials/mebn-script/light/02-warning.png#only-light)
![The message "The script compiles, with warnings: 1": Hgih is not a state of DangerToSelf, so it is a variable, and nothing uses it](../assets/tutorials/mebn-script/dark/02-warning.png#only-dark)

A name that is not a state is a variable, so `Hi` does not get the .5 you wrote for it: the states without a probability
(`Hi`, `Low` and `Medium`) share it equally. The warning says that nothing uses `Hgih` and lists the states.
You also get a warning for a name after `any` or `all` that is not a variable of the MFrag, when the condition reads a
parent with arguments: such a name matches none of them. A parent in the condition also gets a warning when none of its
variables stands after `any` or `all`. In `any t have (OperatorSpecies = Klingon)`, `OperatorSpecies` needs `st`, and
without it the comparison is always false.

From MEBN 1.24.0 a query warns about such a name too, when its answer uses the table. Earlier versions left the old name in
the tables when you renamed a variable, so a file saved with one of them can have it. Correct the name in the table, and ask
again.

Click **OK**, then **Exit**. **Compile** does not change the model; only **Save** does.

**Close the model's window** when you are done. If you changed the model, for example with **Save** in the table's window,
UnBBayes asks whether to save its file, with the [same question as for a network](../get-started/first-network.md). Evidence
and queries aren't changes, because the model's file doesn't have them. This needs MEBN 1.24.0 and UnBBayes 4.52.0 or later;
older versions close without asking.

!!! quote "Cite the MEBN and PR-OWL work"
    For work that uses MEBN or PR-OWL in UnBBayes, cite the 2010 chapter:

    > Carvalho, R. N., Laskey, K. B., Costa, P. C. G., Ladeira, M., Santos, L. L., & Matsumoto, S. (2010). UnBBayes: Modeling uncertainty for plausible reasoning in the Semantic Web. In G. Wu (Ed.), *Semantic Web* (pp. 1–28). InTech. https://doi.org/10.5772/7315

    ```bibtex
    @incollection{carvalho2010unbbayes,
      author    = {Carvalho, Rommel N. and Laskey, Kathryn B. and Costa, Paulo C. G. and Ladeira, Marcelo and
                   Santos, Laecio L. and Matsumoto, Shou},
      title     = {{UnBBayes}: Modeling Uncertainty for Plausible Reasoning in the {Semantic Web}},
      booktitle = {Semantic Web},
      editor    = {Wu, Gang},
      publisher = {InTech},
      year      = {2010},
      pages     = {1--28},
      doi       = {10.5772/7315},
      isbn      = {978-953-7619-54-1}
    }
    ```

    For UnBBayes in general, see [Cite UnBBayes](../project/cite.md).

## Known issues

- [#666](https://github.com/UnBBayes/unbbayes/issues/666): MEBN Options lists the SSBN algorithms in a random
  order, in one row that cuts the last name; scroll the row to see them all.
- [#667](https://github.com/UnBBayes/unbbayes/issues/667): in the dark theme, the button bar of the warning
  dialog is white and **Close** is hard to read.
- MEBN Gibbs plug-in versions up to 0.0.2 give wrong probabilities when a node is a deterministic function
  of its parents (0 % or 100 % on `or.ubf`), and fail on the Starship query
  ([#556](https://github.com/UnBBayes/unbbayes/issues/556)). Version 0.1.3 answers the Starship query
  76 % to 79 % with a warning that the estimate is not reliable
  ([#675](https://github.com/UnBBayes/unbbayes/issues/675)); 0.1.4 fixes both.
- The Gibbs sampler has no seed option, so its numbers change from run to run
  ([#551](https://github.com/UnBBayes/unbbayes/issues/551)).
- [#558](https://github.com/UnBBayes/unbbayes/issues/558): SSBN node names spell some entities in lower case
  (`HarmPotential__st3_T0` next to `StarshipClass__ST3`); the window title spells the file in lower case.
- [#569](https://github.com/UnBBayes/unbbayes/issues/569): MEBN plug-in zips up to version 1.20.18 leave out
  `KnowledgeBase_Situation1.plm`. If it is not in `examples/mebn/StarTrek/`, download
  [KnowledgeBase_Situation1.plm](https://raw.githubusercontent.com/UnBBayes/unbbayes/main/modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm)
  into that folder.
- [#573](https://github.com/UnBBayes/unbbayes/issues/573): in the dark theme, some MEBN text is hard to read
  (the Description box, the findings counts, the argument labels of the Query dialog).
- The MEBN buttons have icons and no text; hover over a button to see its name.

## Next steps

- [A first MEBN query with the API](mebn-api.md): the same query from Java code.
- [Installing the MEBN plug-in](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md):
  links to the older tutorials, on building an MTheory.
- [LPD script](../wiki/unbbayes-mebn-lpd-script.md): how resident nodes define their probability tables.
- [Batch insertion of findings](../wiki/batch-insertion-of-findings-in-mebn.md).

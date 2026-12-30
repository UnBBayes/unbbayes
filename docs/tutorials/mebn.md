# A first MEBN model and query

A Bayesian network has a fixed set of nodes. A *Multi-Entity Bayesian Network* (MEBN) is a template instead: an
*MTheory* says how any starship, zone or sensor report relates to the others, and UnBBayes builds a Bayesian
network for the situation at hand, the *situation-specific Bayesian network* (SSBN), when you ask a question.
In this tutorial you open the *Starship* MTheory, load a situation with five starships, ask how much danger our
own starship is in, then add one finding and ask again. It takes about fifteen minutes. Sections 5 to 10 go further: two
other algorithms, the mistakes in a script, changing the model, a table that counts, and a number.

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
MEBN. Sections 5 and 6 also use the **MEBN Noisy-MAX** plug-in
(`unbbayes.prs.mebn.ssbn.noisymax-<version>-dist.zip`) and the **MEBN Gibbs** plug-in
(`unbbayes.prs.mebn.simulation.sampling.GibbsSampling-<version>-dist.zip`), installed the same way.
MEBN Noisy-MAX also needs the Noisy-MAX plug-in for ordinary networks
(`unbbayes.prs.bn.inference.extension.NoisyMax-<version>-dist.zip`).
MEBN Gibbs needs two more plug-ins, which you install the same way: the Gibbs sampling plug-in
(`unbbayes.simulation.sampling.GibbsSampling-<version>-dist.zip`) and the one it needs, Monte Carlo sampling
(`unbbayes.simulation.montecarlo.sampling-<version>-dist.zip`). If one of them is missing, the algorithm
is not in the **SSBN Algorithm** list, and UnBBayes shows a notice at start-up that names the missing plug-in:
unzip its ZIP too and start UnBBayes again.

![The notice at start-up: Gibbs sampling cannot be used, because it needs the Monte Carlo sampling plug-in](../assets/tutorials/mebn/light/missing-plugin.png#only-light)
![The notice at start-up: Gibbs sampling cannot be used, because it needs the Monte Carlo sampling plug-in](../assets/tutorials/mebn/dark/missing-plugin.png#only-dark)

You can also unzip plug-ins into **`~/.unbbayes/plugins`**, a folder of your own in your home folder, which UnBBayes
creates the first time it starts. Plug-ins there stay when you replace the installation. If a plug-in
is in both folders, the newest copy loads; before Core 4.53.0, put each plug-in in only one of them.

### Find the plug-in

Open **File > New...**: **MEBN** has its own icon, an MFrag; the same icon is on its tool-bar button. Since MEBN 1.21.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![File > New... with BN and MEBN and their icons](../assets/tutorials/mebn/light/00-menu.png#only-light)
![File > New... with BN and MEBN and their icons](../assets/tutorials/mebn/dark/00-menu.png#only-dark)

### The new editor

From MEBN 2.0, the plug-in also holds a new editor. It is off until you choose it: in **MEBN Options**, in the tab **Miscellaneous**, clear
**Open models in the classic editor**. The models that you open or create from then on use the new editor. The steps below use the classic one
([#2967](https://github.com/UnBBayes/unbbayes/issues/2967)).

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
  Files saved with MEBN 1.25.0 or later end with the line `% End of file`, so every cut is noticed
  ([#3615](https://github.com/UnBBayes/unbbayes/issues/3615)). In older files, two kinds of cut open without a message: one right after the
  heading of the last part, and one between two ordered types, which leaves the second type without an order.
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
  is another one (**¬(s = st)**). [Step 8](#what-a-condition-can-say) says what else a condition can say.

## 2. Load the situation

The MTheory knows no starship yet. The first button right of **KB: Default** is **Load Knowledge Base**: click
it, open `KnowledgeBase_Situation1.plm`, and UnBBayes says it loaded.

A message also names each entity of your own file whose name can't be used. The knowledge base keeps some words for itself, such as
`type`, so those aren't loaded. `true`, `false` and names with a `:` before a `#`, such as `a:#7`, are loaded, but a question that reaches one of them fails. A line about a name such as `?7` isn't loaded: it is a variable there,
and would hold for every entity.

Two entities can't have instances with the same name, such as a town `N1` and a region `N1`. A file that has one is refused, with
a message that names it and both entities: rename one of the two.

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

!!! note "A message about StarshipZone"
    From MEBN 1.26.0 the answer comes with a message, because the situation doesn't say in which zone our own ship ST0 is. Every zone then counts.
    [When nobody knows a link](../user-guide/mebn-unknown-links.md) explains it.

!!! note "74.51 % or 74.58 % instead of 74.43 %?"
    You have an earlier version of MEBN: 1.23.3 answers 74.51 %, and 1.23.2 and older answer 74.58 %. Their example model has a
    typing mistake in the script of `SRDistance`, so a sensor report says nothing about the distance of a ship
    ([#3149](https://github.com/UnBBayes/unbbayes/issues/3149)). Versions before 1.23.3 also change the order of the time steps when they
    load the situation ([#3311](https://github.com/UnBBayes/unbbayes/issues/3311)). MEBN 1.24.0 has neither fault.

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
says Romulan, which that model rules out. Since MEBN 2.0.0, every other question with that situation says so too, because
all the findings are checked together.

**Many findings that contradict each other, but can all be true,** can still give wrong numbers in this window, with no message
([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)). [`HeadlessMebn`](mebn-api.md#headless-queries-in-a-few-lines) checks its
answers for this, so use it when a model has many such reports.

**Uncertain evidence** needs the option **Enable soft/likelihood evidence (under test)** of **MEBN Options**, which is off by
default. Don't use a likelihood on one node and new probabilities on another in the same question: one of the two can count as the
other kind, with no message. New probabilities on several nodes may not end on the numbers you typed either
([#3482](https://github.com/UnBBayes/unbbayes/issues/3482)).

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

    ![The MEBN Options dialog, SSBN Algorithm tab: the algorithms Default Algorithm and NoisyMaxSSBN, NoisyMaxSSBN selected; the parameter ε 1.0E-6; Confirm and Cancel](../assets/tutorials/mebn-noisy-max/light/02-options.png#only-light)
    ![The MEBN Options dialog, SSBN Algorithm tab: the algorithms Default Algorithm and NoisyMaxSSBN, NoisyMaxSSBN selected; the parameter ε 1.0E-6; Confirm and Cancel](../assets/tutorials/mebn-noisy-max/dark/02-options.png#only-dark)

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
   **ST0** and **T0**. After a few seconds the SSBN appears, with no warning about the sampling, and **DangerToSelf__ST0_T0** is
   close to the exact answer of step 3.

    ![The Starship SSBN with Gibbs sampling: in the list, DangerToSelf__ST0_T0 Hi 13.75%, Low 4.76%, Medium 7.04%, Un 74.45%; no warning](../assets/tutorials/mebn-gibbs/light/03-starship.png#only-light)
    ![The Starship SSBN with Gibbs sampling: in the list, DangerToSelf__ST0_T0 Hi 13.75%, Low 4.76%, Medium 7.04%, Un 74.45%; no warning](../assets/tutorials/mebn-gibbs/dark/03-starship.png#only-dark)

| Query | Node = state | Gibbs | Exact | Gibbs warns |
|---|---|---|---|---|
| OR(a) | OR__a = Yes | 87.62 % | 87.50 % | no |
| OR(a) | Parent__A = Yes | 50.00 % | 50.00 % | no |
| DangerToSelf(ST0, T0) | DangerToSelf__ST0_T0 = Un | 74.45 % | 74.43 % | no |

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
answer:

- **Conditions over one variable**, as in `if any y have (...) [...] else if any y have (...) [...]`.
- **Conditions over different variables, from MEBN 1.27.0 on**, as in `if any y have (...) [...] else if any z have (...) [...]`,
  also one inside the other.
- **Not possible yet:** one condition that compares parents over different variables, such as `A(y)` and `B(z)` in
  `if any y.z have ( A = Yes & B = Yes )`. A chain would have to read pairs of entities.
  The same holds for a condition with `&` or `|` that reads one parent twice for the same entity, such as `A(s, y)` and `A(t, y)` in
  `if any y have ( A = Yes & B = Yes )`.

A large model can still be refused after that, because its junction tree is too large.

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

## 8. Rename and delete

A model changes while you build it. From MEBN 1.24.0 the editor keeps the rest of the model right when you rename something, and
asks before a deletion that affects other nodes.

**Rename a variable.** In the tree, double-click **DangerToSelf_MFrag**. In the MFrag, click the green node
**isA(st,Starship)**, the variable for the other starship. Its name shows above the MFrag: change **st** to **x** and press
Enter. The conditions and the input nodes show the new name at once. The table of **DangerToSelf(s, t)** has it too: its first
line now starts with `if any x have`.

![DangerToSelf_MFrag after the rename: the variable x with the type Starship above it, the context nodes isA(x,Starship) and not s = x, and the input nodes OperatorSpecies(x) and HarmPotential(x,t)](../assets/tutorials/mebn-change/light/01-renamed.png#only-light)
![DangerToSelf_MFrag after the rename: the variable x with the type Starship above it, the context nodes isA(x,Starship) and not s = x, and the input nodes OperatorSpecies(x) and HarmPotential(x,t)](../assets/tutorials/mebn-change/dark/01-renamed.png#only-dark)

Ask the question of step 3 again, **DangerToSelf** with **ST0** and **T0**. Load the situation first if you opened the model
again. A new name changes nothing in the answer:

| State of DangerToSelf__ST0_T0 | With st | With x | With x, but st in the table |
|---|---|---|---|
| Un | 74.43 % | 74.43 % | 10.00 % |
| Hi | 13.75 % | 13.75 % | 20.00 % |
| Medium | 7.05 % | 7.05 % | 30.00 % |
| Low | 4.76 % | 4.76 % | 40.00 % |

The last column is what earlier versions answered, with no message: they left **st** in the table, so none of its conditions
matched a starship. It is also the answer for a file saved that way, but from MEBN 1.24.0 the query warns about it (step 7). The
same goes for a resident node: its new name goes to every table that uses the node. If the editor can't change a table, because it
has an error or the name could mean something else there, a message lists it
([#3253](https://github.com/UnBBayes/unbbayes/issues/3253), [#3472](https://github.com/UnBBayes/unbbayes/issues/3472)).

**Delete a node.** In the tree, open **Starship_MFrag**, right-click **OperatorSpecies(st)** and choose **Delete**. The
input node of DangerToSelf_MFrag stands for this node, so the editor asks first:

![The question before OperatorSpecies is deleted: the input node IX8 in DangerToSelf_MFrag, OperatorSpecies(x), stands for it and will be empty; Cancel and Delete anyway](../assets/tutorials/mebn-change/light/02-delete.png#only-light)
![The question before OperatorSpecies is deleted: the input node IX8 in DangerToSelf_MFrag, OperatorSpecies(x), stands for it and will be empty; Cancel and Delete anyway](../assets/tutorials/mebn-change/dark/02-delete.png#only-dark)

Click **Cancel**. The editor asks the same when you delete an MFrag or a variable that other nodes use, or take an argument off a
resident node. Before, it said nothing: the other nodes lost a part, and sometimes the model could not be saved any more
([#3245](https://github.com/UnBBayes/unbbayes/issues/3245), [#3323](https://github.com/UnBBayes/unbbayes/issues/3323), [#3384](https://github.com/UnBBayes/unbbayes/issues/3384), [#3406](https://github.com/UnBBayes/unbbayes/issues/3406)).

**Names.** A name can't start with a digit. An entity can't get the name of an MFrag, a node or
anything else in the model that isn't an entity; the editor says that the name is in use ([#3596](https://github.com/UnBBayes/unbbayes/issues/3596)).

### What a condition can say

A context node can compare with a state or an entity, as in `OperatorSpecies(st) = Klingon` or `s = ST0`, and can use ∀ (for all)
and ∃ (there exists). From MEBN 1.24.0 a question can use all of these, and a saved `.ubf` model keeps them; before, a question
that needed one stopped with an internal error, and parts of the condition were lost in the file
([#3545](https://github.com/UnBBayes/unbbayes/issues/3545), [#3548](https://github.com/UnBBayes/unbbayes/issues/3548)).

- **A model from an earlier version** can have conditions with a part missing. When you open it, a message lists them, and `…`
  shows each gap. Write what is missing and save the model. Until then, a question that needs such a condition stops and names it.
- **MEBN 1.24.0 can miss some entities.** When a condition has a variable that UnBBayes has to find the entities for, the search in
  1.24.0 can miss some, without a message, if the condition has "=" together with ∨, →, ↔ or ¬. The answer then uses fewer parents
  than it should. MEBN 1.25.0 finds them all ([#3595](https://github.com/UnBBayes/unbbayes/issues/3595)).
- **A state called `Unknown` can't be compared.** The name has its own meaning in PowerLoom, so such a condition is never known.
- **PR-OWL 2 models** can still lose parts of a condition when you save them ([#3564](https://github.com/UnBBayes/unbbayes/issues/3564)).

### Close the model

**Close the model's window** when you are done. If you changed the model, for example with **Save** in the table's window,
UnBBayes asks whether to save its file, with the [same question as for a network](../get-started/first-network.md). Evidence
and queries aren't changes, because the model's file doesn't have them. This needs MEBN 1.24.0 and UnBBayes 4.52.0 or later;
older versions close without asking.

## 9. Count the parents in a table

From MEBN 1.25.0 a table can be written in **LPD 2**, a new version of the script language. It can count: *two or more starships can
harm us* is one condition.

Open `StarTrek.ubf` and load the situation again, as in steps 1 and 2. In the tree, double-click **DangerToSelf(s, t)** and click
**Edit Table**. Replace the script with this one:

```lpd
lpd2
// Two or more starships that can harm us are worse than one.
let harmful = count { st : HarmPotential(st, t) };
case {
  harmful >= 2 -> { Un: 0.8, Hi: 0.2 };
  harmful = 1 -> { Un: 0.3, Hi: 0.3, rest };
  else -> Low
}
```

![The table editor of DangerToSelf with the script in LPD 2: the nodes on the left, the script on the right, and Save, Compile and Exit below](../assets/tutorials/mebn-lpd2/light/01-script.png#only-light)
![The table editor of DangerToSelf with the script in LPD 2: the nodes on the left, the script on the right, and Save, Compile and Exit below](../assets/tutorials/mebn-lpd2/dark/01-script.png#only-dark)

The first word, `lpd2`, says which language it is. `rest` gives what is left to `Medium` and `Low`, in equal shares.

Click **Compile**, then **Save** and **Exit**. Ask the question of step 3 again, **DangerToSelf** with **ST0** and **T0**:

| State of DangerToSelf__ST0_T0 | With LPD 2 |
|---|---|
| Un | 77.74 % |
| Hi | 20.45 % |
| Medium | 0.90 % |
| Low | 0.90 % |

![The SSBN of the question: DangerToSelf__ST0_T0 in the tree on the left with Hi 20.45%, Low 0.9%, Medium 0.9% and Un 77.74%](../assets/tutorials/mebn-lpd2/light/03-answer.png#only-light)
![The SSBN of the question: DangerToSelf__ST0_T0 in the tree on the left with Hi 20.45%, Low 0.9%, Medium 0.9% and Un 77.74%](../assets/tutorials/mebn-lpd2/dark/03-answer.png#only-dark)

ST2 can harm us for certain and ST4 with 90.81 % (step 3), so *two or more* is very probable. The answer differs from step 3 because
this table says something else, not because of the language.

[The LPD 2 guide](../user-guide/lpd2.md) has the rest: conditions, numbers, and what happens when a parent or an entity is missing.

## 10. Ask about a number

From MEBN 1.26.0 a node can stand for a number. The example here is another model: a server room has a cooling system that may be broken,
and three sensors measure the temperature, give or take 2 °C.

1. **Open the model.** Choose **File > Open...** and open `ServerRoom.ubf`, in the folder `examples/mebn/ServerRoom/` of the plug-in. In the
   tree, double-click **Room_MFrag**, then **Temperature(r)**. In the page at the left, the button with the small curve is **A number**. Below
   it is what the node is: any temperature, in °C, calculated in 64 steps. It has no states.

   ![The page of the node Temperature: Lowest and Highest are empty, Unit °C, Calculation steps 64, Whole numbers only is not checked; Room_MFrag at the right with Cooling(r) and Temperature(r)](../assets/tutorials/mebn-numbers/light/01-type.png#only-light)
   ![The page of the node Temperature: Lowest and Highest are empty, Unit °C, Calculation steps 64, Whole numbers only is not checked; Room_MFrag at the right with Cooling(r) and Temperature(r)](../assets/tutorials/mebn-numbers/dark/01-type.png#only-dark)

2. **Load the facts.** Load `ServerRoom.plm`, as in [step 2](#2-load-the-situation). Sensor S1 shows 28.4 °C and S2 shows 27.1 °C. S3 is in
   the same room, and nobody has read it yet.
3. **Ask** for **Cooling(r)** with **R1**, as in [step 3](#3-ask-a-question). The temperature of the room is in the same answer: its curve, its
   average, and the range that holds it in 9 of 10 cases, 24 to 30 °C.

   ![The answer with two sensors: Cooling__R1 broken 50.44%, Temperature__r1 as a curve with average 27.0 °C, Reading__S1 28.4 °C and Reading__S2 27.1 °C with green ticks](../assets/tutorials/mebn-numbers/light/02-two-sensors.png#only-light)
   ![The answer with two sensors: Cooling__R1 broken 50.44%, Temperature__r1 as a curve with average 27.0 °C, Reading__S1 28.4 °C and Reading__S2 27.1 °C with green ticks](../assets/tutorials/mebn-numbers/dark/02-two-sensors.png#only-dark)

4. **Enter what S3 shows.** Add the finding **Reading(s)** with **S3**, as in [step 4](#4-add-a-finding-and-ask-again). A number has no list of
   states: type `29.3` in **Value**, then click **+**. The line below the field says which values the sensor can show. `280` is refused:
   "Reading goes from -50 to 150 °C."

   ![The findings pane editing Reading: argument S3 (Sensor), Value 29.3 °C, and -50 to 150 °C below it](../assets/tutorials/mebn-numbers/light/03-finding.png#only-light)
   ![The findings pane editing Reading: argument S3 (Sensor), Value 29.3 °C, and -50 to 150 °C below it](../assets/tutorials/mebn-numbers/dark/03-finding.png#only-dark)

5. **Ask the same question again.** The range is now 26 to 30 °C.

   ![The answer with three sensors: Cooling__R1 broken 72.73%, Temperature__r1 with average 28.0 °C and a narrower curve, Reading__S3 29.3 °C with a green tick](../assets/tutorials/mebn-numbers/light/04-three-sensors.png#only-light)
   ![The answer with three sensors: Cooling__R1 broken 72.73%, Temperature__r1 with average 28.0 °C and a narrower curve, Reading__S3 29.3 °C with a green tick](../assets/tutorials/mebn-numbers/dark/04-three-sensors.png#only-dark)

| Answer | Two sensors | Three sensors |
|---|---|---|
| Cooling is broken | 50.4 % | 72.7 % |
| Average of Temperature | 27.0 °C | 28.0 °C |

Cooling breaks in 10 % of all rooms. Two readings around 28 °C make it an even chance, and the third one makes it probable.

**≈ means that an answer is close, not exact.** The exact values are 50.6 % and 73.3 %. Click a node with ≈, and the line at the bottom of
the window says why. [Numbers in a MEBN model](../user-guide/mebn-numbers.md) has the rest: how to write the table of a number, what a
finding can be, and when a question stops.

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
- Use version 0.1.4 or later of the MEBN Gibbs plug-in: older ones can give wrong probabilities.
- The Gibbs sampler has no seed option, so its numbers change from run to run
  ([#551](https://github.com/UnBBayes/unbbayes/issues/551)).
- [#558](https://github.com/UnBBayes/unbbayes/issues/558): SSBN node names spell some entities in lower case
  (`HarmPotential__st3_T0` next to `StarshipClass__ST3`).
- The MEBN buttons have icons and no text; hover over a button to see its name.

## Next steps

- [A first MEBN query with the API](mebn-api.md): the same query from Java code.
- [Installing the MEBN plug-in](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md):
  links to the older tutorials, on building an MTheory.
- [MEBN tables in LPD 2](../user-guide/lpd2.md): the language of step 9.
- [Numbers in a MEBN model](../user-guide/mebn-numbers.md): the guide for step 10.
- [LPD script](../wiki/unbbayes-mebn-lpd-script.md): how resident nodes define their probability tables.
- [Batch insertion of findings](../wiki/batch-insertion-of-findings-in-mebn.md).

# Influence diagrams

An influence diagram adds decisions and utilities to a Bayesian network. UnBBayes edits and compiles them
in the same window as Bayesian networks, and shows the *expected utility* of each option of each decision.
This page walks through the car-buyer example shipped with UnBBayes, then shows how to build a diagram.

*Em português: [Diagramas de influência](../pt/diagramas-de-influencia.md).*

!!! note "Screenshots pending (new look)"
    This page describes the editor on `main`. Screenshots will be added once the new look is merged; the
    colours and shapes of the decision and utility nodes may change with it
    ([#79](https://github.com/UnBBayes/unbbayes/issues/79)).

<!-- The numbers on this page (expected utilities, probabilities, text-mode output) are checked by
     src/test/java/unbbayes/docs/InfluenceDiagramPageTest.java. If you change them, change the test and
     docs/pt/diagramas-de-influencia.md too. -->

## The three kinds of node

| Node | Drawn as (on `main`) | States | Table |
|---|---|---|---|
| **Chance** node (probabilistic variable) | yellow ellipse | the possible values | probabilities given its parents |
| **Decision** node | orange rectangle | the options | none: a list of the options |
| **Utility** node | cyan diamond | none | one utility value for each combination of its parents' states |

Arcs mean different things depending on where they end:

- An arc **into a chance node** is a probabilistic dependency, as in a Bayesian network.
- An arc **into a decision node** is an *information arc*: the parent is known when the decision is
  taken.
- An arc **into a utility node** says which nodes the utility depends on.

The decisions must be taken in a fixed order, and the arcs must show it: there must be a directed path
through all the decision nodes (in the example, `D1` → `D2` → `D3`). If there is none, compiling stops
with the error *There is no ordenation of the decision variables*.

## The car-buyer example

Open [`examples/bn/net/car_buyer.net`](../../examples/bn/net/car_buyer.net) (**File > Open...**). A buyer
can test a used car before buying it. Select a node to see its name and description:

| Node | Description | Kind | States |
|---|---|---|---|
| `D1` | T1: Do test 1? | decision | `no test`, `steering`, `fuel/elect`, `transmission` |
| `C5` | R1: Test 1 result | chance | `no result`, `no defect`, `one defect`, `two defect` |
| `D2` | T2: Do test 2? | decision | `no test`, `differential` |
| `C6` | R2: Test 2 result | chance | `no result`, `no defect`, `one defect` |
| `D3` | B: Buy it? | decision | `do not buy`, `buy`, `buy guaranteed` |
| `C7` | CC:Condition | chance | `peach` (80%), `lemon` (20%) |
| `U4` | V:Profit | utility | |

The buyer first chooses a test (`D1`) and sees its result (`C5`), then chooses whether to do a second test
(`D2`) and sees its result (`C6`), then decides whether to buy (`D3`). The car's condition (`C7`) is
never observed directly. `U4` gives the profit for each combination of `D1`, `D2`, `D3` and `C7`: for
example, buying a peach with no test earns 60 and buying a lemon loses 100; each test has a cost.

The nodes overlap in this file: drag them apart, or maximize the window.

### Read the tables

- Select `D1`: the **Table** tab lists its four options, with no numbers.
- Select `U4`: its table has one row, **Utility**, and a column for each combination of its parents'
  states. The parents' states are the header rows, as in a probability table.
- Select `C5`: a probability table, one column for each combination of `D1` and `C7`. With `no test`,
  the result is always `no result`.

## Compile and read the expected utilities

Click **Compile Bayesian Network**. In the evidence tree on the left:

- **Decision nodes show the expected utility of each option**, not a percentage. For `D1`:

    | `D1` option | Expected utility |
    |---|---|
    | no test | 28 |
    | steering | 32.6 |
    | fuel/elect | 32.87 |
    | transmission | **42.8** |

    The best first step is to test the transmission: its expected profit, 42.8, assumes that the later
    decisions are also taken in the best way, knowing the results seen by then.

- **Chance nodes show probabilities** in percent, as in a Bayesian network: `C7` shows `peach: 80` and
  `lemon: 20`. Before you enter a decision, its options count as equally likely, so `C5` shows
  `no result: 25`: one of the four `D1` options gives no result.
- **Utility nodes are not listed.**

Read only the expected utilities of the **next** decision to take. The numbers shown for later decisions
(`D2`, `D3`) before you enter the earlier decisions and results are not the values to decide on.

## Follow the decisions

Enter each decision and each observed result as evidence, then propagate, in the order they happen:

1. Under `D1`, **double-click** `transmission`. The option shows `**` until you propagate. Click
   **Propagate evidence** (Ctrl + P). `D1` now shows 42.8 for `transmission` and 0 for the other options,
   and `C5` shows the chances of each result: `no defect` 80, `one defect` 20.
2. Say the test finds no defect. Under `C5`, double-click `no defect` and propagate. `D2` shows the
   expected utilities of the second decision, and the car is now more likely a peach (`C7`: `peach` 90).
3. Under `D2`, double-click `differential` and propagate. Under `C6`, double-click the result of the
   second test and propagate. `D3` shows the expected utility of each purchase option.

| After | Next decision | Expected utilities |
|---|---|---|
| `D1` = transmission, `C5` = no defect | `D2` | no test 34, **differential 44** |
| `D1` = transmission, `C5` = one defect | `D2` | **no test 38**, differential 18 |
| … `D2` = differential, `C6` = no result | `D3` | do not buy −14, **buy 46**, buy guaranteed 6 |
| … `D2` = differential, `C6` = no defect | `D3` | do not buy −14, buy −114, **buy guaranteed 26** |

**Reset beliefs** (Ctrl + R) removes all the decisions and results entered, as for a Bayesian network.

Only double-click works on a decision node. Right-clicking a decision state (the likelihood-evidence
gesture for chance nodes) shows an error on `main`
([#291](https://github.com/UnBBayes/unbbayes/issues/291)).

## Build an influence diagram

In a new network (**File > New... > BN**):

1. Click **Insert decision variable**, then click the canvas. The new node is named `D` followed by a
   number (for example `D2`) and has one option, `Action 0`. With the node selected, **+** (**Add
   state**) adds `Action 1`, `Action 2`, ...; rename options in the table like states.
2. Click **Insert utility variable**, then click the canvas. The new node is named `U` followed by a
   number and has a one-cell table, **Utility**.
3. Add chance nodes with **Insert probabilistic variable**, as in a Bayesian network.
4. With **Insert edge**, draw arcs from the nodes the utility depends on to the utility node, from the
   nodes known before a decision to that decision, and between the decisions in the order they are
   taken.
5. Select the utility node and fill its table: double-click a cell, type the value and press **Enter**.
   Utilities can be any number, negative too.
6. Click **Compile Bayesian Network**.

For example, a chance node `C1` (states `false`, `true`; the default table, `false` = 1) and a decision
`D2` (`Action 0`, `Action 1`), both parents of a utility node `U3` with the utilities 10 (`Action 0`,
`false`), −5 (`Action 0`, `true`), 0 (`Action 1`, `false`) and 3 (`Action 1`, `true`), compile to
`Action 0: 10` and `Action 1: 0`.

## Save and open

Influence diagrams are saved with decision and utility nodes in the `.net` format and in XMLBIF; the
Netica `.dne` reader on `main` reads chance nodes only. See [File formats](../reference/file-formats.md).
Influence diagrams in `.dne` are added in an open pull request
([#90](https://github.com/UnBBayes/unbbayes/pull/90)).

## From the command line and from code

Text mode prints the expected utilities of the decision nodes like probabilities, one value per option:

```sh
java -jar unbbayes-4.22.18.jar -n examples/bn/net/car_buyer.net
```

```text
D1=28.0,32.6,32.866722,42.800003
D2=34.800003,38.8
D3=0.0,28.0,24.0
C5=0.25,0.56666654,0.16666678,0.016666666
C6=0.955,0.032222204,0.012777801
C7=0.8,0.20000002
```

Decisions go into the evidence file like any finding. A state whose name has a space must be given by
its index (1 is the first state), because the evidence file cannot name it
([#292](https://github.com/UnBBayes/unbbayes/issues/292)):

```text title="evidence.txt"
D1: transmission
# C5 = no defect, the second state
C5: 2
```

```sh
java -jar unbbayes-4.22.18.jar -n examples/bn/net/car_buyer.net -i evidence.txt -q D2
```

```text
D2=34.0,44.000004
```

From Java, the decision nodes are `unbbayes.prs.id.DecisionNode`s; after compiling with the junction
tree algorithm, `getMarginalAt(i)` returns the expected utility of option `i`. See
[Using UnBBayes as a library](../developer/library.md).

## Known problems

- After any finding, the probability of the evidence of an influence diagram is 0, and the
  probabilities of chance nodes may not be normalised
  ([#193](https://github.com/UnBBayes/unbbayes/issues/193)).
- Right-clicking a decision state shows an error ([#291](https://github.com/UnBBayes/unbbayes/issues/291)).
- The evaluation dialog ([Evaluating a network](evaluation.md)) does not work on influence diagrams: it
  stops with an error ([#306](https://github.com/UnBBayes/unbbayes/issues/306)).

## Where this is in the code

| Part | Class |
|---|---|
| Decision and utility nodes | [`DecisionNode`](../../src/main/java/unbbayes/prs/id/DecisionNode.java), [`UtilityNode`](../../src/main/java/unbbayes/prs/id/UtilityNode.java), [`UtilityTable`](../../src/main/java/unbbayes/prs/id/UtilityTable.java) |
| Junction tree for influence diagrams | [`JunctionTreeID`](../../src/main/java/unbbayes/prs/id/JunctionTreeID.java), with [`JunctionTreeAlgorithm`](../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java) (decision order: `sortDecisionNodes`) |
| Inserting the nodes in the editor | [`SENController`](../../src/main/java/unbbayes/controller/SENController.java) (`insertDecisionNode`, `insertUtilityNode`) |

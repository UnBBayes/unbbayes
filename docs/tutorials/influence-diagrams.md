# Make a decision, classic window

*Using the new window of UnBBayes 5? Follow [the steps for the new window](influence-diagrams-5.md). This page
is for UnBBayes 4 and for the classic window of 5.*

A Bayesian network tells you how likely things are. An **influence diagram** also tells you what to *do*: it
adds **decision** nodes (the choices you can make) and **utility** nodes (what each outcome is worth), and
UnBBayes computes the **expected utility** of each choice. The best choice is the one with the highest
expected utility. This page solves a classic example, the *oil wildcatter*, in about ten minutes.

*Em português: [Tomar uma decisão com um diagrama de influência](../pt/diagramas-de-influencia.md).
Without the editor, from Java code: [Make a decision with the API](influence-diagrams-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md): this page uses the same buttons and the same
evidence tree. Influence diagrams are part of UnBBayes itself: there is no plug-in to install.

<!-- tutorial-test: unbbayes.docs.InfluenceDiagramPageTest -->
<!-- The test reads every table of this page and of docs/pt/diagramas-de-influencia.md and checks it against
     examples/bn/net/oil-wildcatter.net, compiled and propagated with the junction tree as the editor does (#413). -->

!!! success "Checked by a test"
    Every number on this page is read from `oil-wildcatter.net` or recomputed from it on each build by
    [`InfluenceDiagramPageTest`](../../src/test/java/unbbayes/docs/InfluenceDiagramPageTest.java),
    so what you see is what UnBBayes gives. See [Tutorials](index.md) for the others.

## The story

An oil wildcatter owns the drilling rights to a field and must decide whether to **drill**. The field may be
dry, wet or soaking. Before drilling, she can pay for a **seismic test**, which tells her the structure of
the ground: closed, open or diffuse. A closed structure is a good sign; a diffuse one, a bad sign. Is the
test worth its cost, and should she drill?

The example has six nodes:

- `Oil` (chance node, oval): the amount of oil, dry, wet or soaking;
- `Test` (decision node, rectangle): do the seismic test, yes or no;
- `Seismic` (chance node): the result of the test, closed, open or diffuse;
- `Drill` (decision node): drill, yes or no. Its parents `Test` and `Seismic` are *information arcs*: she
  decides to drill after she knows whether she tested and what the test said;
- `Cost` (utility node, diamond): the cost of the test;
- `Payoff` (utility node): what drilling gains or loses, given the amount of oil.

Before any test, the amount of oil is:

| Amount of oil | Probability |
|---|---|
| dry | 50 % |
| wet | 30 % |
| soaking | 20 % |

When she does the test, its result depends on the oil (each row adds up to 100 %; without the test, the result
says nothing):

| Oil | closed | open | diffuse |
|---|---|---|---|
| dry | 10 % | 30 % | 60 % |
| wet | 30 % | 40 % | 30 % |
| soaking | 50 % | 40 % | 10 % |

Drilling a dry hole loses money, a wet or soaking one gains some; not drilling gains nothing. The test has a
cost. In thousands of dollars, say:

| Drill | dry | wet | soaking |
|---|---|---|---|
| yes | -70 | 50 | 200 |
| no | 0 | 0 | 0 |

| Test | Cost |
|---|---|
| yes | -10 |
| no | 0 |

## 1. Open the example

If your version has **File > Open Example...**, choose it, pick *Oil wildcatter* and press **Open**. In an older version,
choose **File > Open...** and open `examples/bn/net/oil-wildcatter.net` from your UnBBayes folder
([`examples/bn/net/oil-wildcatter.net`](../../examples/bn/net/oil-wildcatter.net) in the source code).

![The oil wildcatter influence diagram in edit mode: ovals Oil and Seismic, rectangles Test and Drill, diamonds Cost and Payoff](../assets/tutorials/influence-diagrams/light/01-open.png#only-light)
![The oil wildcatter influence diagram in edit mode: ovals Oil and Seismic, rectangles Test and Drill, diamonds Cost and Payoff](../assets/tutorials/influence-diagrams/dark/01-open.png#only-dark)

The diagram opens in edit mode. Some names are cut short in the drawing (`Sei...` is `Seismic`, `Pa...` is
`Payoff`, [#625](https://github.com/UnBBayes/unbbayes/issues/625)); click a node to see its whole name.

## 2. Look at a utility table

Click the diamond `Payoff`. Its table appears above the drawing: one **utility** per combination of its
parents, `Drill` and `Oil`, the numbers of the table above. A chance node has a probability table instead, and a
decision node has none: you choose it.

![Payoff selected: its utility table, one utility per option of Drill and amount of oil](../assets/tutorials/influence-diagrams/light/02-payoff.png#only-light)
![Payoff selected: its utility table, one utility per option of Drill and amount of oil](../assets/tutorials/influence-diagrams/dark/02-payoff.png#only-dark)

To build your own diagram, the edit toolbar has **Insert decision variable** (rectangle) and **Insert utility
variable** (diamond) next to the chance node button; see [The Bayesian network editor](../user-guide/editor.md).

## 3. Compile: should she test?

Click **Compile Bayesian Network** in the toolbar. The evidence tree on the left shows probabilities for the
chance nodes and, for each decision node, the **expected utility** of each option, a number, not a
percentage:

![After Compile: the evidence tree shows the expected utility of each option of Test](../assets/tutorials/influence-diagrams/light/03-compiled.png#only-light)
![After Compile: the evidence tree shows the expected utility of each option of Test](../assets/tutorials/influence-diagrams/dark/03-compiled.png#only-dark)

| Test | Expected utility |
|---|---|
| yes | 22.5 |
| no | 20 |

Testing is better. These numbers already assume she will then make the best drilling decision for each test
result, and they count the cost of the test. Without a test, the best she can do is drill blind (the *no* row);
with it, she can skip the dry holes the test warns her about, which is worth more than the cost of the test.

Read the first decision first, and enter it before you read anything after it.

### What the numbers show before a decision is entered

Right after Compile, `Drill` and `Seismic` show numbers too, but they come *before* the test is decided:

- `Drill` shows 20 for *yes* and 0 for *no*. For a decision that comes later, the number of an option is the best
  expected utility you can still reach if you settle on this option now, whatever you learn before, and choose the best
  option everywhere else. If she settles on drilling now, a test can't change anything, so the best she can do is not to
  pay for it: 20. After `Test = yes` the same options are 10 and -10 (step 4).
- `Seismic` shows closed 28.67 %, open 34.17 %, diffuse 37.17 %. That is the average of "tested" (24, 35 and
  41 %) and "not tested" (one third each), as if she chose by tossing a coin. It is neither the result of the best plan (testing: 24, 35, 41 %)
  nor anything she could act on.

The numbers are not wrong for what they compute, they just answer another question. Only the first
decision of the diagram has numbers that are final after Compile (`Test`: 22.5 and 20). So:

- **Read a decision only after you have entered every decision and observation before it**, in the order of
  the story: `Test`, then `Seismic`, then `Drill`. After that, every number is right (steps 4 and 5).
- **Do not read the other nodes right after Compile** to choose a plan, and do not copy those numbers into a
  report.
- The editor does not mark these nodes as "not decided yet". From UnBBayes 4.52.0 a program can get the numbers of the
  best plan: see [The best plan in one call](influence-diagrams-api.md#the-best-plan-in-one-call). Showing them in the
  editor is planned ([#2993](https://github.com/UnBBayes/unbbayes/issues/2993)).

## 4. Decide to test

The wildcatter follows the advice. In the evidence tree, under **Test**, double-click **yes**, then click
**Propagate evidence**.

![After Test = yes: the probabilities of the test results, and the expected utilities of Drill](../assets/tutorials/influence-diagrams/light/04-test.png#only-light)
![After Test = yes: the probabilities of the test results, and the expected utilities of Drill](../assets/tutorials/influence-diagrams/dark/04-test.png#only-dark)

`Seismic` now shows how likely each result of the test is (the table in step 5). `Drill` shows:

| Drill | Expected utility, Test = yes |
|---|---|
| yes | 10 |
| no | -10 |

Both include the cost of the test, already paid. These are the values of drilling, or not, *whatever the test
says*: she has not read the result yet. That is the next step.

## 5. Read the test, then decide to drill

The test comes back **closed**. Under **Seismic**, double-click **closed** and click **Propagate evidence**.

![After Seismic = closed: drilling has the higher expected utility](../assets/tutorials/influence-diagrams/light/05-closed.png#only-light)
![After Seismic = closed: drilling has the higher expected utility](../assets/tutorials/influence-diagrams/dark/05-closed.png#only-dark)

Drilling is now worth much more than not drilling: a closed structure makes a dry hole less likely. She drills.

Had the test come back **diffuse**, the advice would change. Click **Reset beliefs** (it removes all the
evidence), double-click **yes** under **Test**, propagate, then double-click **diffuse** under **Seismic** and
propagate again:

![After Test = yes and Seismic = diffuse: not drilling has the higher expected utility](../assets/tutorials/influence-diagrams/light/06-diffuse.png#only-light)
![After Test = yes and Seismic = diffuse: not drilling has the higher expected utility](../assets/tutorials/influence-diagrams/dark/06-diffuse.png#only-dark)

Now not drilling is better: she loses only the cost of the test. Here are all three results (try **open**
yourself). *P(Seismic)* is the probability of the result once she decides to test, from step 4:

| Seismic | P(Seismic) | Drill = yes | Drill = no | Best decision |
|---|---|---|---|---|
| closed | 24 % | 77.5 | -10 | drill |
| open | 35 % | 22.86 | -10 | drill |
| diffuse | 41 % | -40.49 | -10 | don't drill |

This table is the whole plan: test, then drill unless the structure is diffuse. Weigh the best value of each
row by its probability and add them up: you get the expected utility of testing from step 3. That is how
UnBBayes solved the diagram.

### Options without a number

- **–** next to an option means that you chose another option of that decision, like **no** under **Test** once she
  tests.
- **impossible** means that the option can't be true together with the evidence. This diagram has no such case. Take a
  drug and a reaction that only the drug can cause: once the reaction is seen, *no drug* is impossible. It has no
  expected utility, so it can't be the best option.
  From UnBBayes 4.53.0 you can also rule out an option yourself, without choosing between the others: hold Ctrl (⌘ on a
  Mac), double-click it and propagate. If only one option is left, it counts as your choice, and the others show **–**.
- **?** means that the number can't be calculated yet, because another decision is still open and some of the evidence
  depends on it. This diagram has no such case either. The status line says what to do: make that decision, add evidence
  on what is known by then, or remove the evidence that depends on it.

### Evidence that depends on an open decision

Click **Reset beliefs**, double-click **closed** under **Seismic** without choosing anything under **Test**, and
propagate. `Test` still shows two numbers, but they answer a what-if: *if* the result is closed, how good was each option?
They don't say which option to choose. Each number counts only the cases that end with this evidence. An option can look
good because its bad cases are left out. So enter your decision first, and then what you see after it.

The other nodes count both options of `Test`, as if she had tossed a coin and not told you the result. But now the coin isn't
even any more: a closed result is more likely without the test (33 %) than with it (24 %), so *not tested* counts more. To see
the probabilities for one option, choose it.

### Two decisions without an order

This diagram has one decision after the other: `Test` leads to `Drill`, so the test comes first. Your own diagram can have
two decisions, A and B, with no arcs from one to the other. From UnBBayes 4.54.0:

- **Often the order makes no difference, and UnBBayes calculates the diagram.** That is so if A and B are in separate parts of
  the network (a utility that depends on both joins them), or if the same chance nodes are known at both. No arc is added
  to your network.
- **Otherwise the order can matter, and Compile asks for it.** Say you see a forecast before A, and what you earn depends on the
  forecast and on B. If A comes first, you know the forecast when you decide B. If B comes first, you don't. The message
  names the two decisions. Add an arc from the one you make first to the other. An arc from A to B means that B knows
  what A knew. If other decisions have no order either, the next message names them.
  UnBBayes looks only at the arcs, not at the numbers in the tables. So it also asks in some diagrams where the order would make
  no difference.

## Known issues

- [#625](https://github.com/UnBBayes/unbbayes/issues/625): the drawing cuts names of six letters or more
  (`Sei...`, `Pa...`).
- [#626](https://github.com/UnBBayes/unbbayes/issues/626): in compiled mode, decision and utility nodes show
  only their names in the drawing; read the expected utilities in the evidence tree.
- [#627](https://github.com/UnBBayes/unbbayes/issues/627): before a decision is entered, the nodes after it show
  numbers that do not use it; enter the decisions and observations in order (see "What the numbers show before a
  decision is entered" in step 3).
- [#291](https://github.com/UnBBayes/unbbayes/issues/291): right-clicking a state of a decision node in the
  evidence tree shows an error. Double-click instead.

## Next steps

- [Make a decision with the API](influence-diagrams-api.md): the same steps from Java code.
- Change the cost of the test (click `Cost` in edit mode, edit its table) and see when testing stops being
  worth it.
- [Inference and learning algorithms](../reference/algorithms.md).

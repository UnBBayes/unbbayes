# Make a decision (UnBBayes 5)

*Using UnBBayes 4, or the classic window? Follow [the steps for the classic window](influence-diagrams.md).*

*Em português: [Tomar uma decisão (UnBBayes 5)](../pt/diagramas-de-influencia-5.md).*

Should you pay for a test before you drill for oil? In about five minutes you open a model of that choice,
see which option is best, say what the test found, and change its price. You need
[UnBBayes 5 installed](../get-started/install.md). It helps to read
[your first network](../get-started/first-network-5.md) before.

!!! note "UnBBayes 5.0 isn't out yet"
    This page is for the new window of UnBBayes 5.0, which isn't released yet.
    <!-- Remove this box before the 5.0.0 tag (#5136). -->

<!-- tutorial-test: unbbayes.docs.InfluenceDiagram5PageTest -->

!!! success "Checked by a test"
    The expected values on this page are recomputed from `examples/bn/net/oil-wildcatter.net` on each build by
    [`InfluenceDiagram5PageTest`](../../src/test/java/unbbayes/docs/InfluenceDiagram5PageTest.java).

## The story

An oil wildcatter must decide whether to drill. The ground may be dry, wet or soaking with oil. Before that,
the wildcatter can pay for a **seismic test**, which says whether the structure below is closed (a good sign),
open, or diffuse (a bad sign). Money is in thousands.

A model of a choice is called an **influence diagram**. Beside the chance nodes of a network, it has
**decisions** (rectangles: what you choose) and **utilities** (diamonds: what you gain or pay).

## 1. Open the example

On the **Start** page, under **Try an example**, click **Oil wildcatter**. It opens in **Beliefs**, already
solved.

![The oil wildcatter in Beliefs: Seismic test shows 22.5 for yes, marked as best choice, and 20.0 for no](../assets/tutorials/decision-5/light/1-open.png#only-light)
![The oil wildcatter in Beliefs: Seismic test shows 22.5 for yes, marked as best choice, and 20.0 for no](../assets/tutorials/decision-5/dark/1-open.png#only-dark)

Each decision shows the **expected value** of each option: the average gain if you choose it and then do your
best. The **best choice** is marked.

| Seismic test? | Expected value |
|---|---:|
| yes | 22.5 |
| no | 20.0 |

So test. **Drill?** already says what to do after each result the test can give.

## 2. Say what you decided

On **Seismic test?**, click **yes**. A decision you have made is listed under **Evidence**, as an observation
is.

![After choosing yes for Seismic test](../assets/tutorials/decision-5/light/2-test.png#only-light)
![After choosing yes for Seismic test](../assets/tutorials/decision-5/dark/2-test.png#only-dark)

## 3. Say what the test found

On **Seismic structure**, click **closed**. **Drill?** now compares its two options for this ground.

![Seismic structure closed: Drill yes is the best choice, worth 77.5](../assets/tutorials/decision-5/light/3-closed.png#only-light)
![Seismic structure closed: Drill yes is the best choice, worth 77.5](../assets/tutorials/decision-5/dark/3-closed.png#only-dark)

Click **Clear evidence**, then **yes** on **Seismic test?** and **diffuse** on **Seismic structure**. Now it is
better not to drill.

![Seismic structure diffuse: not drilling is the best choice](../assets/tutorials/decision-5/light/4-diffuse.png#only-light)
![Seismic structure diffuse: not drilling is the best choice](../assets/tutorials/decision-5/dark/4-diffuse.png#only-dark)

| Seismic structure | Drill: yes | Drill: no | Best choice |
|---|---:|---:|---|
| closed | 77.5 | -10.0 | yes |
| open | 22.9 | -10.0 | yes |
| diffuse | -40.5 | -10.0 | no |

The -10 of not drilling is the price of the test, already paid.

## 4. Change the price of the test

How much is the test worth? Click **Clear evidence**, then **Model** at the top left. Click the diamond
**Cost of the test**, press **Edit table** on the right, type `-15` under **yes** and press **Enter**.

![The table of Cost of the test, with -15 for yes](../assets/tutorials/decision-5/light/5-cost.png#only-light)
![The table of Cost of the test, with -15 for yes](../assets/tutorials/decision-5/dark/5-cost.png#only-dark)

Press **See beliefs**. At 15 the test costs more than it brings, and the best choice is **no**.

![Seismic test now shows 17.5 for yes and 20.0 for no, the best choice](../assets/tutorials/decision-5/light/6-no-test.png#only-light)
![Seismic test now shows 17.5 for yes and 20.0 for no, the best choice](../assets/tutorials/decision-5/dark/6-no-test.png#only-dark)

| Price of the test | Test: yes | Test: no | Best choice |
|---|---:|---:|---|
| 10 | 22.5 | 20.0 | yes |
| 15 | 17.5 | 20.0 | no |

The example opened as a copy: close it without saving, and it stays as it was.

## Next

[The other tutorials](index.md), and [the same decision from Java code](influence-diagrams-api.md).

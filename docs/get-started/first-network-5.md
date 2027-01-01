# Your first Bayesian network (UnBBayes 5)

*Using UnBBayes 4, or the classic window? Follow [the steps for the classic window](first-network.md).*

*Em português: [Sua primeira rede bayesiana (UnBBayes 5)](../pt/primeira-rede-5.md).*

In about ten minutes you open a small medical network, say what you observed, read how the probabilities
change, and build a network of your own. You need [UnBBayes 5 installed](install.md). It opens with the new
window by default.

!!! note "UnBBayes 5.0 isn't out yet"
    This page is for the new window of UnBBayes 5.0, which isn't released yet.
    <!-- Remove this box before the 5.0.0 tag (#5136). -->

<!-- tutorial-test: unbbayes.docs.FirstNetwork5PageTest -->

!!! success "Checked by a test"
    Every probability on this page is recomputed from `examples/bn/net/asia.net` on each build by
    [`FirstNetwork5PageTest`](../../src/test/java/unbbayes/docs/FirstNetwork5PageTest.java).

## The story

A patient comes to a chest clinic short of breath (*dyspnoea*). It can come from tuberculosis, lung cancer
or bronchitis. A visit to Asia makes tuberculosis more likely; smoking makes lung cancer and bronchitis more
likely. A chest X-ray does not tell tuberculosis from lung cancer.

## 1. Open the example

On the **Start** page, under **Try an example**, click **Chest clinic**. It opens as a copy, in **Beliefs**:
every node already shows how probable each of its states is.

![The Chest clinic network in Beliefs: eight nodes, each with a bar for yes and no](../assets/tutorials/first-network-5/light/1-beliefs.png#only-light)
![The Chest clinic network in Beliefs: eight nodes, each with a bar for yes and no](../assets/tutorials/first-network-5/dark/1-beliefs.png#only-dark)

## 2. Say what you observed

Click a state on a node to say you observed it. The other numbers change at once.

1. On **Positive X-ray?**, click **yes**.

![Positive X-ray observed as yes: lung cancer rises to 48.9 %](../assets/tutorials/first-network-5/light/2-x-ray.png#only-light)
![Positive X-ray observed as yes: lung cancer rises to 48.9 %](../assets/tutorials/first-network-5/dark/2-x-ray.png#only-dark)

2. On **Dyspnoea?**, click **yes**.
3. On **Visit to Asia?**, click **yes**.

![Three observations, listed on the left: tuberculosis 39.2 %, lung cancer 44.4 %](../assets/tutorials/first-network-5/light/3-three-observations.png#only-light)
![Three observations, listed on the left: tuberculosis 39.2 %, lung cancer 44.4 %](../assets/tutorials/first-network-5/dark/3-three-observations.png#only-dark)

The probability of *yes* after each step:

| Node | Nothing observed | X-ray | + Dyspnoea | + Visit to Asia |
|---|---:|---:|---:|---:|
| Visit to Asia? | 1.0 % | 1.3 % | 1.4 % | observed |
| Smoker? | 50.0 % | 68.8 % | 78.6 % | 70.2 % |
| Has tuberculosis | 1.0 % | 9.2 % | 11.4 % | **39.2 %** |
| Has lung cancer | 5.5 % | **48.9 %** | 62.1 % | **44.4 %** |
| Has bronchitis | 45.0 % | 50.6 % | 68.2 % | 62.9 % |
| Tuberculosis or cancer | 6.5 % | 57.6 % | 72.9 % | 81.4 % |
| Positive X-ray? | 11.0 % | observed | observed | observed |
| Dyspnoea? | 43.6 % | 64.1 % | observed | observed |

The last step is *explaining away*: the visit to Asia makes tuberculosis a good explanation of the X-ray, so
lung cancer goes down, from 62.1 % to 44.4 %.

Each observation is listed under **Evidence** on the left, with a **×** that takes it back.
**Clear evidence** takes them all back.

## 3. Look inside the network

Click **Model** at the top left. This is where a network is edited. Click a node to see its name and states on
the right, and press **Edit table** there to see its numbers under the drawing.

![The same network in Model: the drawing and its editing tools](../assets/tutorials/first-network-5/light/4-model.png#only-light)
![The same network in Model: the drawing and its editing tools](../assets/tutorials/first-network-5/dark/4-model.png#only-dark)

## 4. Build a network of your own

Two nodes are enough: smoking and lung cancer.

1. Press **New** at the top.
2. Choose **Chance** above the drawing, then click the drawing. On the right, type `Smoker` in **Name** and
   press **Enter**.
3. Choose **Chance** again, click lower down, type `Has lung cancer` in **Name** and press **Enter**.
4. Choose **Arc**, then drag from *Smoker* to *Has lung cancer*.
5. Choose **Select**, click *Has lung cancer* and press **Edit table**. Type these numbers; each column must
   add up to 1. Press **Enter** after the last one.

| Has lung cancer | Smoker: yes | Smoker: no |
|---|---:|---:|
| yes | 0.1 | 0.01 |
| no | 0.9 | 0.99 |

![The table of Has lung cancer, with one column for each state of Smoker](../assets/tutorials/first-network-5/light/5-table.png#only-light)
![The table of Has lung cancer, with one column for each state of Smoker](../assets/tutorials/first-network-5/dark/5-table.png#only-dark)

6. Press **See beliefs**. With *Smoker* left at 50 % and 50 %, **Has lung cancer** shows yes 5.5 %, the same
   as in the clinic's network.

![The two nodes in Beliefs: Has lung cancer yes 5.5 %](../assets/tutorials/first-network-5/light/6-built.png#only-light)
![The two nodes in Beliefs: Has lung cancer yes 5.5 %](../assets/tutorials/first-network-5/dark/6-built.png#only-dark)

7. Press **Save** and give the file a name that ends in `.net`.

## Next

[Make a decision with an influence diagram](../tutorials/influence-diagrams.md), and the other
[tutorials](../tutorials/index.md).

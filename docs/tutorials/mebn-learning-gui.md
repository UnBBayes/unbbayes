# Check the learner on a model you know, in the UnBBayes window

<!-- #3024 (first #2583). Pictures and numbers: tools/docs-screenshots/MebnLearningCheck.java, which presses the window's own buttons, with seed 7. -->

*Do you still have 0.2.0, with the menu item "Learn MTheory from data... (preview)"? Read [this page as it was in 0.2.0](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.2.0/docs/tutorials/mebn-learning-gui.md).*

How far can you trust a model that was learned from data? One way to find out is to use a model whose answers you know. UnBBayes draws data from
it, puts the model aside, and learns a new one from that data alone. Then you compare the two.

This tutorial does that with an **MTheory** about identifying vehicles. The learned MTheory is an ordinary MEBN model: you can edit it and
ask it questions like any other.

*Em português: [Testar o aprendiz em um modelo que você conhece, na janela do UnBBayes](../pt/mebn-learning-na-janela.md).*

You can do the same with commands: [Learn an MTheory from data, end to end, without a window](mebn-learning-headless.md). To learn from data that
you already have, read [Learn an MTheory from your own data in the UnBBayes window](mebn-learning-own-data-window.md).

## What you need

1. **UnBBayes** 4.53.0 or later (but not 5.0), with the MEBN plug-in [1.26.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.26.0) or later ([Install](../get-started/install.md)). If `plugins`
   has an older one, such as `unbbayes.prs.mebn-1.25.0`, unzip the new one there and delete the older folder.
2. **The MEBN Learning plug-in.** Download `unbbayes.learning.mebn-0.5.0-dist.zip` from [its release](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-learning-v0.5.0).
   Unzip it into the `plugins` folder of your UnBBayes folder, and start UnBBayes. If it already has a folder `unbbayes.learning.mebn-…` of an older version, delete it first.
3. **[uv](https://docs.astral.sh/uv/getting-started/installation/),** a free installer for Python programs. The learning runs in a small separate
   program, which UnBBayes installs with it.
4. **The example.** Make a folder and save these four files in it. If your browser shows the text instead of saving it, use *Save page as*, and keep the name.
    - The model: [VehicleIdentification.ubf](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/examples/mebn/VehicleIdentification/VehicleIdentification.ubf) and
      [VehicleIdentification.owl](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/examples/mebn/VehicleIdentification/VehicleIdentification.owl). An MTheory is always these two files together.
    - Two **populations**, which name the things to draw data for:
      [one with 400 objects](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/modules/unbbayes.learning.mebn/samples/vehicle-identification-400.population.json) and
      [one with 60](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json).

In this model, each object is in a region and has reports about it. The region's terrain says something about the type of the object: a
tracked vehicle, a wheeled one, or no vehicle at all.

## Open the window

Choose **Tools > MEBN Learning...**.

![The start page: Learn from your own data, and Check the learner](../assets/tutorials/mebn-learning-own-data/light/01-start.png#only-light)
![The start page: Learn from your own data, and Check the learner](../assets/tutorials/mebn-learning-own-data/dark/01-start.png#only-dark)

The first time, a card says that the learning program is missing. Click **Install** and wait until the card goes away.
If you have an older program, such as 0.3.1, the card says *mebn-learning can be updated*, and the button is **Update to 0.5.0**.

Then click **Choose an MTheory…** and choose `VehicleIdentification.ubf`. If you have an MTheory open in UnBBayes, the window proposes that one. Five steps appear
on the left.

## 1. Set up: how much data

Click **Choose a population file…** and choose the one with 400 objects. Then type `7` as the **Seed**. The same seed gives the same data, so your numbers will be
those of this page.

![Set up: the model with 7 attributes and 8 arcs, 400 objects, seed 7](../assets/tutorials/mebn-learning-gui/light/02-setup.png#only-light)
![Set up: the model with 7 attributes and 8 arcs, 400 objects, seed 7](../assets/tutorials/mebn-learning-gui/dark/02-setup.png#only-dark)

The page already says what to expect: the model has 8 arcs, and the learner can express 6 of them. **Which 2 can't it express, and why?** names the others. For
example, the speed of an object depends on its own speed a moment before, and the learner has no arc from an attribute to itself.

The run gets a new folder next to the model. It never writes over another run.

Click **Draw data and learn**.

## 2. Learn: wait a little

The page shows four steps: draw the data, learn, write the MTheory, and compare it with the original. This took a little more than a minute, most of it for the
comparison. You can stop with **Cancel**, and go on with the same run later.

![Learn: the check finished, 4 of 6 arcs recovered, with the time of each step](../assets/tutorials/mebn-learning-gui/light/03-learn.png#only-light)
![Learn: the check finished, 4 of 6 arcs recovered, with the time of each step](../assets/tutorials/mebn-learning-gui/dark/03-learn.png#only-dark)

When it ends, the last step opens by itself, because it has the result. We'll read it first and then go back.

## 5. Compare: how close it got

![Compare: 4 of 6 arcs recovered, 3 differences](../assets/tutorials/mebn-learning-gui/light/04-compare.png#only-light)
![Compare: 4 of 6 arcs recovered, 3 differences](../assets/tutorials/mebn-learning-gui/dark/04-compare.png#only-dark)

**4 of 6 arcs recovered, 3 differences.** The table says what became of each arc:

- **Recovered:** four arcs are as in the original.
- **By another path:** the learner found that the terrain counts for the type of the object, but it goes from one to the other through 2 links instead of 1.
- **Missed:** `Weather → ImageTypeReport`. In 400 reports, the learner didn't find that the weather counts.
- **Added:** `ObjectType → MTI`. In the original, `MTI` depends on the speed. That is one of the two arcs that the learner can't express, so it used the type of the
  object, which the speed depends on.

The cards sum up the rest. On average, the learned probabilities are 5% away from the original's, and the answers to five questions are 7% apart. Hold the mouse over such a
number to see what it means.

**Open both MTheories** shows the original and the learned one in the MEBN editor. **Export report…** saves this page as a web page or as Markdown.

## 3. Review: see what came back

Click **Review** on the left. The picture has the learned model, with a mark on each difference.

![Review: the learned model as a picture, with the marks of the differences](../assets/tutorials/mebn-learning-gui/light/05-review.png#only-light)
![Review: the learned model as a picture, with the marks of the differences](../assets/tutorials/mebn-learning-gui/dark/05-review.png#only-dark)

Click an attribute to read about it on the right. **List** has the same in rows.

Stay with **ObjectType** and click **Ask about it**.

## 4. Ask: the same question to both

A missing arc sounds bad, but what matters is what the model answers. Here both models answer the same question: *what is object `o1`?*

![Ask: the answers of both models about ObjectType of o1, first without evidence and then with it](../assets/tutorials/mebn-learning-gui/light/06-ask.png#only-light)
![Ask: the answers of both models about ObjectType of o1, first without evidence and then with it](../assets/tutorials/mebn-learning-gui/dark/06-ask.png#only-dark)

1. **With nothing observed,** the original gives a tracked and a wheeled vehicle the same chance, 45%. The learned model leans to the wheeled one, with 51.9%. The answers are 7% apart.
2. Click **Ask both models** and wait 10 to 15 seconds. The question is asked again **with evidence**: the values that this run drew near the object. The terrain is very rough
   and the image shows a tracked vehicle. Now both models are almost sure that it's tracked: 97.7% and 96.2%. The answers are only 2% apart.

So this learned model is weaker when it knows little, and close to the original when it has evidence.

**New question…** asks about another attribute or another thing.

!!! tip "A model gave no answer?"
    The page says why. If the question is too large, more memory for Java can help. By default Java takes a quarter of your computer's memory. To let it use 4 GB:

    1. Close UnBBayes and open a terminal in your UnBBayes folder.
    2. On macOS and Linux, type `export JAVA_TOOL_OPTIONS=-Xmx4g` and then `./unbbayes.sh`. On Windows, in PowerShell,
       type `$env:JAVA_TOOL_OPTIONS = "-Xmx4g"` and then `.\unbbayes.bat`.

    The setting counts only for an UnBBayes started from that terminal window, not from its icon.

## Try it with less data

How much did the 400 objects help? Click **Set up**, choose the population with 60 objects, keep the seed, and click **Draw data and learn** again. This time there are 5
differences. Now go back to **Set up**:

![Set up: What more data buys, with 60 objects and with 400](../assets/tutorials/mebn-learning-gui/light/07-more-data.png#only-light)
![Set up: What more data buys, with 60 objects and with 400](../assets/tutorials/mebn-learning-gui/dark/07-more-data.png#only-dark)

**What more data buys** lists your runs on this model:

| Objects | Arcs recovered | Probabilities |
|---|---|---|
| 60 | 3 of 6 | 13% away |
| 400 | 4 of 6 | 5% away |

With more data, the learned probabilities come much closer, and one more arc comes back. One run per size is a hint and not a proof: click **New seed** and
run each size a few times.

## What to take with you

1. **Look at the answers, not only at the arcs.** A model with another structure can give nearly the same answers.
2. **Know what the learner can't express.** No amount of data brings those arcs back.
3. **Check before you trust.** A check with a population as large as your own tables shows what to expect from that much data.

**With a model of your own,** choose its `.ubf` and a population for it.
[sampling.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/sampling.md) says how to write one. Keep it small at first.

**Known limit, only with an UnBBayes before 4.51.1.** In the MEBN window, many strong findings that contradict each other can give a wrong
answer with no error ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)). A newer UnBBayes doesn't have this problem.

More about the numbers: [the same with commands](mebn-learning-headless.md#3-read-the-report) explains each part of the report.

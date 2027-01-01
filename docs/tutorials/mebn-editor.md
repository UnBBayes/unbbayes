# Your first model in the new MEBN editor

Build a model with two nodes, say what you saw, and ask a question. No earlier knowledge of MEBN is needed.

*Em português: [Seu primeiro modelo no novo editor MEBN](../pt/mebn-editor.md).*

!!! note "Get MEBN 2.0 first"
    This page is for the new editor of MEBN 2.0, which needs UnBBayes 5.0. MEBN 2.0 isn't out yet: you can try a
    release candidate, when there is one, from [the releases page](https://github.com/UnBBayes/unbbayes/releases). To use
    MEBN 1.x, follow [the MEBN quick start](../get-started/mebn-quick-start.md).

    **If a model opens in the classic editor** (no **Model** and **Map** at the top left), click **Open MEBN Options** on its
    tool bar, open the **Miscellaneous** tab, turn off **Open models in the classic editor** and click **Confirm**. Then make the
    model again: the switch counts for models that you open or create from then on.

!!! success "Checked by a test"
    On each build where it has a display, [`MebnEditorTutorialTest`](../../modules/unbbayes.prs.mebn.editor/src/test/java/unbbayes/gui/mebn/editor/MebnEditorTutorialTest.java)
    follows these steps with the editor's tools and checks the 64 %, the 10 % and the 59.5 %.

<!-- tutorial-test: unbbayes.gui.mebn.editor.MebnEditorTutorialTest -->
<!-- The test follows these steps in the editor, types the two scripts of this page and checks the answer. It also
     paints the pictures: -Dtutorial.pictures=<docs/assets/tutorials/mebn-editor>. -->

The model: a patient may have the flu, and the flu usually brings a fever. You see that Ana has a fever. How probable is
it that Ana has the flu?

A *multi-entity Bayesian network* (MEBN) says this once, for any patient. A piece of such a model is an **MFrag**. A
**resident** node is something the MFrag gives a probability to, and a **variable** stands for one entity, such as a patient.

## 1. Make a new model

In UnBBayes, open **File > New...** and choose **MEBN**. The page **New MTheory** opens. Click **Add an MFrag** on it: a new model opens in a tab beside the page, with its first MFrag. In the panel on the right, type the name `Flu`
and press Enter.

## 2. Add the type Patient

Open the **Entities** tab on the left and click **Add type**. Type `Patient` and press Enter.

## 3. Add a variable and two nodes

Go back to the **Model** tab. The tools are above the drawing.

1. Click **Variable**, then click on the drawing. In the panel, name it `p`, and check that its **Type** is **Patient**.
2. Click **Resident**, then click on the drawing. Name the node `HasFlu`. Next to **Arguments**, click **Edit…**, choose `p`,
   and go back with the arrow at the top of the panel. Its states are already `false`, `true` and `absurd`.
3. Add a second resident below it, name it `Fever`, and give it the argument `p` too.
4. Click **Arc** and drag from **HasFlu** to **Fever**.

![The MFrag Flu with the variable p and the nodes HasFlu and Fever, joined by an arc](../assets/tutorials/mebn-editor/light/1-model.png#only-light)
![The MFrag Flu with the variable p and the nodes HasFlu and Fever, joined by an arc](../assets/tutorials/mebn-editor/dark/1-model.png#only-dark)

## 4. Say how probable each state is

Click **Select**, click **HasFlu**, and click **Edit table**. The table opens under the drawing. Replace what is there with:

```lpd
lpd2
{ true: 0.1, false: 0.9 }
```

Click **Apply**: one patient in ten has the flu. Now click **Fever**, **Edit table**, type this, and click **Apply**:

```lpd
lpd2
case {
  HasFlu(p) -> { true: 0.8, false: 0.2 };
  else -> { true: 0.05, false: 0.95 }
}
```

A patient with the flu has a fever in 80 cases of 100, and one without it in 5. A state that you leave out, `absurd`
here, gets 0.

![The script of Fever under the drawing, with the words No problems above it](../assets/tutorials/mebn-editor/light/2-table.png#only-light)
![The script of Fever under the drawing, with the words No problems above it](../assets/tutorials/mebn-editor/dark/2-table.png#only-dark)

Click **Close**, and save the model with **File > Save**.

## 5. Say what you saw

1. In the **Entities** tab, click **Patient**, then **Add entity**. Type `Ana` and press Enter.
2. Open the **Evidence** tab and click **Fever**.
3. In the panel, choose **Ana** for `p` and **true** as the value, and click **Add**.

![The panel of Fever with the observation that Ana has a fever](../assets/tutorials/mebn-editor/light/3-evidence.png#only-light)
![The panel of Fever with the observation that Ana has a fever](../assets/tutorials/mebn-editor/dark/3-evidence.png#only-dark)

## 6. Ask

Click **Ask…** at the top right. Choose **HasFlu(p)**, choose **Ana** for `p`, and click **Ask**.

![The answer: HasFlu(Ana) is true with 64.0 percent](../assets/tutorials/mebn-editor/light/4-answer.png#only-light)
![The answer: HasFlu(Ana) is true with 64.0 percent](../assets/tutorials/mebn-editor/dark/4-answer.png#only-dark)

**Ana has the flu with 64.0 %.** Before you saw the fever it was 10 %. The fever is 16 times more probable with the flu than
without it, so it raises the flu a lot; but flu is rare to begin with, so it isn't certain.

To try more: click **Model** at the top left, add a patient `Bia`, say nothing about her, and ask about her. The answer is 10 %: what you saw about Ana
says nothing about Bia.

## 7. See the whole model

Click **Map** at the top left, then **Full MTheory** in the Map's bar. Each MFrag is a frame with all its nodes and arcs, as
papers draw an MTheory. This model has one.

![The full MTheory: the frame of the MFrag Flu with its condition and its two nodes](../assets/tutorials/mebn-editor/light/5-full-mtheory.png#only-light)
![The full MTheory: the frame of the MFrag Flu with its condition and its two nodes](../assets/tutorials/mebn-editor/dark/5-full-mtheory.png#only-dark)

- **Show** hides the variables and the states. **Arrange** places the frames wide, for a screen, or tall, for a page.
- Drag a frame by its name to move it, or select it and press Alt (⌥ on a Mac) with an arrow. *Save* keeps the places in a
  `.ubf` file, and **Undo** takes a move back.
- Double-click a node to open it in **Model**.

To try a model that is made, open one of MEBN's examples from **File > New...**. Most come with a question above **Ask**:
click it, and its evidence is loaded and the question is filled in. Then click **Ask**.

With more MFrags the drawing shows how a model is made. This is the StarTrek example, which has eight, and then the menu
**Show**:

![The full MTheory of StarTrek: eight frames](../assets/tutorials/mebn-editor/light/6-star-trek.png#only-light)
![The full MTheory of StarTrek: eight frames](../assets/tutorials/mebn-editor/dark/6-star-trek.png#only-dark)

![The menu Show, with Variables and States](../assets/tutorials/mebn-editor/light/7-star-trek-show.png#only-light)
![The menu Show, with Variables and States](../assets/tutorials/mebn-editor/dark/7-star-trek-show.png#only-dark)

## 8. Try an example with evidence

So far you said what you saw by hand. The examples also come with *evidence*, saved sets of what was seen.
If your model keeps its facts in its own ontology, as a PR-OWL 2 model can, **File > Save** saves loaded evidence too;
use **Clear** before saving to leave it out.

1. Choose **File > Open example…**, click **Star Trek** and then **Open**.
2. Under the drawing the line says *This example comes with evidence.* Click **Show** there, or **Knowledge base: empty**
   at the top right.
3. Under **Evidence for this example**, click **One starship, distance unknown**: the starship ST4 and a friendly ship are
   in your zone.

    ![The menu Knowledge base with the sets of evidence of the Star Trek example](../assets/tutorials/mebn-editor/light/8-evidence-list.png#only-light)
    ![The menu Knowledge base with the sets of evidence of the Star Trek example](../assets/tutorials/mebn-editor/dark/8-evidence-list.png#only-dark)

4. Click **Ask…**, choose **HarmPotential(st, t)**, choose **ST4** for `st` and **T1** for `t`, and click **Ask**.

![The answer about HarmPotential of ST4 at T1](../assets/tutorials/mebn-editor/light/9-star-trek-answer.png#only-light)
![The answer about HarmPotential of ST4 at T1](../assets/tutorials/mebn-editor/dark/9-star-trek-answer.png#only-dark)

**ST4 can harm you with a probability of 59.5 %.**

For a model of your own, the same menu lists the evidence files in the model's folder and the ones used last with it, and
**Load evidence…** opens any other file.

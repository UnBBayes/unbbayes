# Ask more of your network in the browser

[Your first network in the browser](web.md) took you from the start page to a network of your own. This
tutorial uses the web editor's other tools on the Sprinkler and Chest clinic examples: undo and redo, the dark
theme, Find, soft evidence, evidence files, scenarios, analysis and the evaluation of a network. It takes about
twenty minutes. The second part, [Build, organise and share in the browser](web-build.md), covers influence
diagrams, folders, files and the rest.

*Em português: [Pergunte mais à sua rede no navegador](../pt/tutorial-web-evidencias.md).*

Open <http://localhost:8080/> (or <https://web.unbbayes.org>), and click **Sprinkler** under **Examples**.
The numbers below are the ones the editor shows for that example.

## 1. Undo, redo and the dark theme

1. Click the arc from **Cloudy** to **Sprinkler**, and press Delete. The arc is gone, and Wet drops from 64.7% to 59.9%
   because Sprinkler no longer depends on the clouds.
2. Click **Undo** in the top bar (⌘Z / Ctrl+Z). The arc is back, and Wet is at 64.7% again. **Redo** (⇧⌘Z / Ctrl+Y)
   takes it away again. Every edit is one step, so Undo also restores a table or a node you deleted.
3. Click the moon in the top bar for the dark theme. The sun brings the light theme back. Hover over any button, or
   tab to it, to see what it does and its shortcut.

![The arc from Cloudy to Sprinkler deleted: Undo is now available](../assets/tutorials/web-evidence/1-arc-deleted.png)

![The network in the dark theme](../assets/tutorials/web-evidence/1-dark.png)

## 2. Find, and the list of shortcuts

1. Click **Find** (⌘K / Ctrl+K) and type `Rain`. Find lists what you can do with the node: go to it, edit its
   table, enter soft or conditional evidence, see its evidence impact, test what is d-separated from it, or print its table.
2. Press Esc, then press **?** for the list of every keyboard shortcut.

![Find, with Rain typed](../assets/tutorials/web-evidence/2-find.png)

![The keyboard shortcuts](../assets/tutorials/web-evidence/2-shortcuts.png)

## 3. Soft evidence

Sometimes you did not see a state, you only saw something that makes it more likely. That is soft evidence.

1. In the evidence panel on the left, click the gauge next to **Rain** (**Soft evidence on Rain…**).
2. Give **Yes** the weight 3 and **No** the weight 1. A weight says how likely what you saw is if the node is in
   that state, and only the ratio matters.
3. Click **Apply**. Rain moves to 75.0% yes, and Wet to 78.2%. The card says *soft evidence*.

![The soft evidence dialog: weights 3 and 1](../assets/tutorials/web-evidence/3-soft.png)

![Rain at 75.0% after the soft evidence](../assets/tutorials/web-evidence/3-soft-applied.png)

The dialog has a second kind, **Target probabilities (Jeffrey's rule)**: instead of weights you give the
probability each state should end up with. Click **Clear evidence**, open the dialog again and pick it to see it.

![The soft evidence dialog in Jeffrey's rule mode](../assets/tutorials/web-evidence/3-jeffrey.png)

## 4. Conditional likelihood

A finding can depend on another node. Open Find, type `Wet` and choose **Conditional likelihood…**. Pick the
nodes the finding depends on under **Given** (they must share a clique with Wet, such as its parents), then give a
weight for each state of Wet in every combination of those nodes' states. **Apply** sends it.

![The conditional likelihood dialog for Wet](../assets/tutorials/web-evidence/4-conditional.png)

## 5. Evidence files and scenarios

1. Click clear evidence, then click **yes** on **Wet**. P(evidence) is 0.6471.
2. In the evidence panel, click **Save evidence**. The findings are written to a file you can **Load evidence…**
   later, in this or another network with the same nodes. Only observed states fit the file; the editor says what
   was left out.
3. The **Order** list above the nodes sorts them by graph position, alphabetically, evidence first or in the file's order.
4. Open the analysis panel (**Show the analysis panel** on the tool rail) and its **Scenarios** tab. Click **Load CSV…**
   and pick a file whose header names the nodes and whose rows give one state each, for example:

   ```text
   Rain,Sprinkler
   yes,no
   no,yes
   yes,yes
   ```

5. Tick the nodes you want to read (Cloudy and Wet) and click **Run scenarios**. Each row is run on its own, without
   the evidence on the network: row 1 gives P(Cloudy = yes) = 87.8%. **Download results** saves the table as CSV.

![A scenarios run: three rows, two nodes](../assets/tutorials/web-evidence/5-scenarios.png)

## 6. Analysis: impact, independence, check and junction tree

With **Wet = yes** observed, open the other tabs of the analysis panel.

- **Evidence impact.** Pick the target **Rain** and click **Explain**. Rain went from 50.0% to 70.8%, and the table
  shows each finding's share and the path it takes: Wet ← Rain.
- **Independence.** Tick **Sprinkler in X**, **Rain in Y** and **Cloudy in Z**, and click **Test**: the answer says
  whether X and Y are d-separated given Z.
- **Check.** **Check network** looks for tables left at their defaults, rows that don't sum to 1, unnamed states, isolated nodes
  and more, and says whether the network compiles. It changes nothing.
- **Junction tree.** **Compile and show** displays the cliques and the compilation log, as the desktop does. Click a
  clique to ring its nodes.

![Evidence impact on Rain](../assets/tutorials/web-evidence/6-impact.png)

![d-separation: Sprinkler and Rain given Cloudy](../assets/tutorials/web-evidence/6-independence.png)

![The Check tab](../assets/tutorials/web-evidence/6-check.png)

![The junction tree and its compilation log](../assets/tutorials/web-evidence/6-tree.png)

## 7. How good is the evidence? Evaluate network

Go back to the start page and open **Chest clinic (Asia)**. This is the desktop's *Evaluate network*: how well
observing some nodes would identify the true state of a target.

1. Open the analysis panel (**Show the analysis panel** on the tool rail) and its **Evaluation** tab.
2. Choose the target **L** (lung cancer). Tick **Evidence** for **X** and **S**, and choose the **Exact** method (the other
   method samples, and shows a standard error).
3. Click **Evaluate**. The probability of correct classification (PCC) is 78.2%. The confusion matrix shows what
   the evidence points to for each true state, and the table ranks the evidence nodes by their *marginal improvement*, the PCC points lost if you drop the node: X is
   worth 26.3 points and S 5.8.
4. A **Cost** per node, and a **Condition** that fixes a node's state, are optional; the guide's
   [Analysis](../user-guide/web-editor.md#more-tools-for-evidence-and-nodes) section describes them.

![The evaluation of L from X and S: PCC 78.2%](../assets/tutorials/web-evidence/7-evaluation.png)

## What next

- [Build, organise and share in the browser](web-build.md): influence diagrams, folders, colours, explanation nodes,
  copy and paste, file formats, print, a large network, and using a server from an AI assistant.
- The [user guide](../user-guide/web-editor.md) describes every part of the editor.

# Your first network in the browser

The web editor is UnBBayes's network editor in your browser, with the same numbers as the desktop
program. This tutorial takes you from the start page to a network of your own: you open the chest
clinic example and watch evidence move the beliefs, then build the sprinkler network from scratch,
fill its tables, name it, export it, and delete and restore it. It takes about fifteen minutes. The
[user guide](../user-guide/web-editor.md) describes every part of the editor.

*Em português: [Sua primeira rede no navegador](../pt/tutorial-web.md).*

Before you start, run the web editor on your computer: unzip the release's compose file and run
`docker compose up`, or run `java -jar unbbayes-web-1.1.0.jar` with Java 21 (see
[Start it](../user-guide/web-editor.md#start-it)). Then open <http://localhost:8080/>.

**Or try it online** at <https://web.unbbayes.org>: nothing to install. There, anyone with a network's link can open
and edit it, so keep private models off it, and deleting is turned off, so skip step 10.

## 1. The start page

The start page has **New network**, **Open a file…** (or drop a file on the page), four examples, and
your recent networks (on a public server, only those this browser opened). Under the connection line are the versions of the web editor and of the
core. On the public copy, a note under them says what that site counts and stores, with a link, **What it counts
and stores**, to the user guide's Privacy section; a server you run yourself sends nothing and shows no such note.

![The start page: new network, open a file, examples and the networks on this server](../assets/tutorials/web/1-start.png)

## 2. Open the chest clinic

1. Click **Chest clinic (Asia)** under **Examples**. The editor opens a copy of it.
2. Each node is a card with its states and belief bars. The evidence panel on the left lists the same
   beliefs, node by node. Lung cancer (L) starts at 5.5%.

![The chest clinic in the editor, with no evidence](../assets/tutorials/web/2-asia.png)

Opening the same example again later in this browser reopens this copy, as long as you have not edited it. The copy is yours alone: other visitors who open the same example get copies of their own, and never see your evidence or edits.

## 3. Enter evidence and watch the beliefs

1. On the card of X (the X-ray), click **yes**. A check mark shows that X is observed.
2. Every other node is updated: lung cancer (L) rises from 5.5% to 48.9%, and tuberculosis (T) from
   1.0% to 9.2%. The status bar shows the probability of the evidence, P(evidence) = 0.1103.
3. Click **yes** again to clear it, or **Clear evidence** in the top bar to clear all of it.
   Alt-click a state to rule it out instead.

![X observed as yes: the beliefs of every node are updated](../assets/tutorials/web/3-evidence.png)

## 4. Start a network of your own

Now build the sprinkler network: whether the grass is wet depends on the sprinkler and the rain, and
both depend on whether it is cloudy.

1. Click the UnBBayes logo to go back to the start page, then click **New network**.
2. Click the chance node tool (N) on the rail at the left, then click the canvas. A node named Node1
   appears.
3. Click the node's title to open its inspector on the right. Type `Cloudy` in **Name** and click
   **Save**. Its states are already `yes` and `no`; to change them, edit them under **States** and
   click **Apply states**.

![The first node, Cloudy, and its inspector](../assets/tutorials/web/4-first-node.png)

## 5. Add the other nodes and the arcs

1. Add three more chance nodes the same way: `Sprinkler`, `Rain` and `WetGrass`.
2. To add an arc, drag from the dot at the bottom of one node to the top of another. Add
   Cloudy → Sprinkler, Cloudy → Rain, Sprinkler → WetGrass and Rain → WetGrass.
3. Click **Auto layout** (L) on the rail. The network is arranged in layers.

![The four nodes and their arcs, after auto layout](../assets/tutorials/web/5-arcs.png)

## 6. Fill the tables

Open each node's inspector and fill its **Probability table**: one row per state, one column per
combination of the parents' states. Click **Apply table** for each.

| Node | Table |
|---|---|
| Cloudy | yes 0.5, no 0.5 (the new node's table already is) |
| Sprinkler | given Cloudy = yes: 0.1, 0.9; given Cloudy = no: 0.5, 0.5 |
| Rain | given Cloudy = yes: 0.8, 0.2; given Cloudy = no: 0.2, 0.8 |
| WetGrass | yes: 0.99, 0.9, 0.9, 0 and no: 0.01, 0.1, 0.1, 1, for Sprinkler and Rain = (yes, yes), (yes, no), (no, yes), (no, no) |

**Normalize table** makes each column add up to 1, and **Uniform** starts a table again.

![The table of WetGrass, filled in](../assets/tutorials/web/6-table.png)

## 7. Ask the network

Click **yes** on WetGrass: the grass is wet. Which explains it better, the sprinkler or the rain?
Rain rises from 50% to 70.8% and Sprinkler from 30% to 43.0%, so rain is the likelier cause.
P(evidence) = 0.6471 is the probability that the grass is wet at all.

![WetGrass observed as yes](../assets/tutorials/web/7-evidence.png)

## 8. Name your network

Your network is called Untitled. Click its name in the top bar (or press F2), type `My sprinkler`, and
press Enter. Esc cancels. The rename is one edit: **Undo** takes it back.

![Renaming the network from its title](../assets/tutorials/web/8-rename.png)

## 9. Export it

Click **Export** in the top bar. **Export .net** downloads the network as a Hugin file, which the
desktop program opens. The menu also has `.net.gz`, XMLBIF `.xml`, Netica `.dne`, pictures of the
network (SVG and PNG), and **Print network…**.

![The Export menu](../assets/tutorials/web/9-export.png)

## 10. Delete it, and restore it

1. Click the UnBBayes logo to go back to the start page. Your network is in the list.
2. Click **Delete** on its row and confirm. Only the browser that made a network can delete it, and an
   example's copy that nobody has edited can't be deleted.
3. The row now offers **Restore**: a deleted network can be restored for a few days (7 by default).
   Click it, and the network is back.

![Deleting a network: the confirmation](../assets/tutorials/web/10-delete.png)

![The deleted network's row offers Restore](../assets/tutorials/web/11-restore.png)

## What next

- The [user guide](../user-guide/web-editor.md) covers the rest: soft evidence, the inspector, influence
  diagrams, the command palette (⌘K / Ctrl+K), analysis, and the editor's
  [known limits](../user-guide/web-editor.md#known-limits).
- The **Oil wildcatter** example is an influence diagram, with decision and utility nodes;
  [Make a decision with an influence diagram](influence-diagrams.md) explains it, in the desktop
  program.
- Found a problem? [Open an issue](https://github.com/UnBBayes/unbbayes/issues) and include the
  versions shown on the start page.

# Your first network in the browser

The web editor is UnBBayes's network editor in your browser, with the same numbers as the desktop
program. This tutorial takes you from the start page to a network of your own: you open the chest
clinic example and watch evidence move the beliefs, then build the sprinkler network from scratch,
fill its tables, name it, export it, and delete and restore it. Where you can sign in, you then keep the
network in your account and share it. It takes about twenty minutes. The
[user guide](../user-guide/web-editor.md) describes every part of the editor.

*Em português: [Sua primeira rede no navegador](../pt/tutorial-web.md).*

Before you start, run the web editor on your computer: unzip the release's compose file and run
`docker compose up`, or run `java -jar unbbayes-web-1.3.0.jar` with Java 21 (see
[Start it](../user-guide/web-editor.md#start-it)). Then open <http://localhost:8080/>.

**Or try it online** at <https://web.unbbayes.org>: nothing to install. Look at the right end of its top bar:

- **With a Sign in button,** you work as a guest until you use it. Only this browser can open the networks you make, and
  they are kept for 7 days after your last edit. Step 11 keeps one for good and shares it.
- **Without one,** anyone with a network's link can open and edit it, so keep private models off it. Deleting is
  turned off, so skip step 10, and step 11 too.

## 1. The start page

The start page has **New network**, **Open a file…** (or drop a file on the page), four examples, and
your recent networks (on a public server, only those this browser opened). Where you can sign in, the examples are in the
**Gallery** tab, next to the tab with your networks. Under the connection line are the versions of the web editor and of the
core. On the public copy, a note under them says what that site counts and stores, with a link, **What it counts
and stores**, to the user guide's Privacy section; a server you run yourself sends nothing and shows no such note.

![The start page: new network, open a file, examples and the networks on this server](../assets/tutorials/web/1-start.png)

Since 1.3.0, **Browse the gallery** is always on this page, also when you have networks of your own, and **From a URL…**,
below the cards, opens a file from any address.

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
4. Look at the colours: since 1.3.0 every belief bar has one colour, the most likely state is blue, and green
   means only that you observed something.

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

## 11. Sign in, and share your network

This step needs a server with sign-in: its top bar has a **Sign in** button. A server you run yourself has none unless you
[turn sign-in on](../developer/web-hosting.md#sign-in-on-your-own-server), so skip the step there.

1. On the start page, a line at the top says that you're using UnBBayes as a guest. Click **Sign in to keep them**.

    ![The start page of a guest: the line at the top, and My sprinkler in the list](../assets/tutorials/web/12-guest.png#only-light)
    ![The start page of a guest: the line at the top, and My sprinkler in the list](../assets/tutorials/web/12-guest-dark.png#only-dark)

2. Click **Continue with Google** or **Continue with GitHub**, and sign in there. UnBBayes keeps your name and an ID from
    Google or GitHub, not your e-mail address and no password.

    ![The sign-in dialog. This server also offers a sign-in of its own, Example University](../assets/tutorials/web/13-sign-in.png#only-light)
    ![The sign-in dialog. This server also offers a sign-in of its own, Example University](../assets/tutorials/web/13-sign-in-dark.png#only-dark)

3. Back in UnBBayes, a dialog asks which of the networks you made here you want to keep. Leave **My sprinkler** ticked. Your copy of
    the chest clinic is in the list too: untick it if you don't need it. Then click the **Keep** button.

    ![The dialog that asks which networks to keep](../assets/tutorials/web/14-keep.png#only-light)
    ![The dialog that asks which networks to keep](../assets/tutorials/web/14-keep-dark.png#only-dark)

4. My sprinkler is now in **My networks**. It no longer expires, and it opens in every browser where you sign in.

    ![My networks, with My sprinkler](../assets/tutorials/web/15-my-networks.png#only-light)
    ![My networks, with My sprinkler](../assets/tutorials/web/15-my-networks-dark.png#only-dark)

5. Click **Share** in its row. Leave **Can view** as it is, click **New link**, then **Copy**. Copy it now: the
    link is shown only this once.

    ![The Share dialog with a new link](../assets/tutorials/web/16-share.png#only-light)
    ![The Share dialog with a new link](../assets/tutorials/web/16-share-dark.png#only-dark)

6. Send the link to somebody, or open it in a private window to see what they see. The network opens without signing in. People who
    sign in can click **Join** to find it later under **Shared with me**. The line next to the button says what you will see of them.

    ![What Bruno sees: Ana's network, and the Join button](../assets/tutorials/web/17-join.png#only-light)
    ![What Bruno sees: Ana's network, and the Join button](../assets/tutorials/web/17-join-dark.png#only-dark)

Since 1.3.0, **Link copied** appears in the **Share** window itself, and no message lies over an open window.
With this link people can look at the network but not change it. To try evidence, they open a copy of their own. If you change
your mind, open **Share** again and click **Revoke** next to the link. The guide has the rest:
[Guests and accounts](../user-guide/web-editor.md#guests-and-accounts).

**Was this only a try?** Click your name at the top, then **Account and sign-in**. **Delete account…**, at the end of the page, deletes the account and
all its networks (since 1.3.0, the start page then confirms it at the top until you close the message), and that [can't be undone](../user-guide/web-editor.md#delete-your-account).

## What next

- The [user guide](../user-guide/web-editor.md) covers the rest: soft evidence, the inspector, influence
  diagrams, the command palette (⌘K / Ctrl+K), analysis, and the editor's
  [known limits](../user-guide/web-editor.md#known-limits).
- The **Oil wildcatter** example is an influence diagram, with decision and utility nodes;
  [Make a decision with an influence diagram](influence-diagrams.md) explains it, in the desktop
  program.
- Found a problem? [Open an issue](https://github.com/UnBBayes/unbbayes/issues) and include the
  versions shown on the start page.

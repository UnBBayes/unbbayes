# The web editor

The web editor is UnBBayes's network editor in your browser. It uses the same core as the desktop
program, so its numbers are the desktop's. The downloads run on your own computer and listen on that computer only, with no
sign-in unless you turn it on. There is also a public copy, below. Em português: [O editor web](../pt/editor-web.md).
New to it? Start with the tutorial [Your first network in the browser](../tutorials/web.md).

!!! tip "Try it online"
    A public copy runs at <https://web.unbbayes.org>, with nothing to install. If its top bar has a **Sign in** button, your networks
    are private: [Guests and accounts](#guests-and-accounts) says what you can do with and without signing in. If it has none,
    anyone with a network's link can open and edit it, so don't put anything private there, and deleting is turned off. Its list
    of networks never shows those of other visitors (#1332). This copy counts visits
    with GoatCounter, which uses no cookies: it sends only a fixed page name, never a network's link, name or content.
    The hosting sets one technical cookie, `GAESA` (session affinity), for 30 days, and the editor keeps your
    recent networks and which ones you own in this browser's local storage.
    Copies you run yourself send nothing.

## What's new in 1.3.0

Not published yet. It repairs the [known limits of 1.2.0](#known-limits-of-120).

- **Delete your account without taking a shared network from the others** (#3825): give it to somebody who can edit it, or delete it for everybody.
  **Download my data** saves everything the account holds in one file. [Delete your account](#delete-your-account) has the steps.
- **Netica files:** evidence saved in the file counts in the answers, and the page shows what the reader says about a file, for example
  that a node has no probability table. Up to 1.2.0 it opened such files without a word (#4185).
- **Influence diagrams:** an option that the evidence rules out says **impossible** (#3490), and with several
  decisions each one shows the best expected utility you can still reach (#3531).
  A **?** marks a decision whose values can't be told yet, because evidence depends on another open decision (#3528).
- **Corrected numbers in influence diagrams** (#3488, #3491): up to 1.2.0, P(evidence) and the probabilities of the chance nodes were wrong while a decision was open and
  evidence depended on it (an observed state could show 50%), and a utility with no connection to the decision wasn't counted.
  If you used such numbers from 1.2.0 or earlier, open the network again and check them.
- **You can rule out one option of a decision** (#3675), and the others stay open.
- **New probabilities on several nodes** (#3494): each node ends on the numbers you gave. Before, they could end far from them.
- **Show a network to a class** (#3888): the owner can let everybody else only watch, and later let them work in the same network.
  [With a class](#with-a-class) has the steps.
- **Browse the gallery** (#4042) on the start page is always there, also when you have networks of your own. **From a URL…**, below the cards, opens a file from any address.
- **On a phone, the network comes first** (#3658): the evidence panel starts closed. **Show the evidence panel**, a button on the left, opens it.
- **On a phone or a tablet, choosing a node keeps the network in sight** (#3745): [one panel at a time](#on-a-phone-or-a-tablet) opens under the network or beside it.
- **Evaluation** (#3803): a target state that can't happen no longer lowers the PCC, and the exact method works with it.

## What's new in 1.2.1

- **Moving nodes with the arrow keys** (#4038) is saved, like moving them with the mouse.
- **Your last changes survive a reload** (#3809), also without an account, and the status bar says when a change isn't saved yet:
  [When a change isn't saved yet](#when-a-change-isnt-saved-yet).

### Known limits of 1.2.1

The [limits of 1.2.0](#known-limits-of-120) stay, except the two that 1.2.1 repairs (moving a node with the arrow keys, and changes lost by a reload). Also:

- A connection that hangs is noticed only when the browser reports it or you reload the page. Your changes wait in the browser until then.
- A tab that was offline while your account was deleted doesn't say so (#3848). Close it.

## What's new in 1.2.0

- **Sign in, and your networks are yours** (#1347, #1349). On a server with sign-in, a network belongs to the account that made it, and nobody
  else can open it until you share it. You sign in with Google, GitHub or what else the server offers. UnBBayes gets no password and keeps no
  e-mail address. [Step 11 of the tutorial](../tutorials/web.md#11-sign-in-and-share-your-network) shows the way in, and
  [Guests and accounts](#guests-and-accounts) has the rest.
- **Try it without an account** (#1348). A guest has up to 3 networks, each kept for 7 days after the last edit, and can keep them by signing in.
- **Share a network** (#1349) with a link to view or to edit, with or without an end date. People who sign in can join. You see who they are, change what
  they may do, or remove them. Whoever may only view can open a copy of their own to try evidence.
- **My networks, Shared with me and Gallery** (#1349) are tabs of the start page. A deleted network can be restored for 7 days.
- **Delete your account** (#3824) yourself, with all its networks, on the [account page](#delete-your-account).
- **API tokens** (#1352) let a script or the Python client work with your networks, to read or also to write:
  [step 7 of the REST tutorial](../tutorials/web-rest.md#7-on-a-server-with-sign-in-use-a-token).
- **Your edits survive a lost sign-in** (#3075, #3376): they stay in the browser for 30 days and are made when you sign in again, but
  never over something that somebody else changed since.
- **On a phone** (#3645) the editor no longer scrolls sideways, and the **⋯** menu has the commands that don't fit in the top bar:
  [try it](../tutorials/web-build.md#10-on-a-phone). **Fit the network on screen** (#3638) shows every node, with a free edge around them.
- **More people behind one internet connection** (#3592): limits count each person, and an editor that finds no room says so and connects by itself later.
- **Open a gallery model or a file on the web** (#1800): **From the gallery or a URL…**, on the start page and in the **File** menu. Each model shows its licence
  and its source first. [Step 4 of the tutorial](../tutorials/web-build.md#4-bring-files-in-take-them-out-print) opens one.
- **Influence diagrams:** a decision already made says which option was chosen (#3521), and with several decisions a utility is left out less often (#3531).
  These numbers can change from 1.1.0. [Known limits](#known-limits-of-120) says when they can still be wrong.
- **For operators:** sign-in is off until you [turn it on](../developer/web-hosting.md#sign-in-on-your-own-server), and with it off
  the server works as before. The update adds tables to the database, so make a backup first.

### Known limits of 1.2.0

Web 1.1.0 has these limits too. Version 1.3.0 repairs them.

- **New probabilities on several nodes.** If the nodes depend on each other, they can end far from the numbers you typed (#3494). One such node ends on its numbers.
- **Evidence while a decision is open.** If the evidence depends on the decision, its probability and those of the other nodes can be wrong (#3488). Make the decision first.
- **An option that the evidence rules out** shows an expected utility of 0 and can be marked as the best one (#3490). Check whether the option is possible with your evidence.
- **Several open decisions.** Expected utilities can be wrong, with evidence (#3528) and sometimes without (#3531). Make the decisions in their order, and enter what is known by then.
- **Ruling out one option of a decision** is refused with a message that the evidence is too improbable (#3675), although other options are left. No wrong number is shown. Choose an option instead.
- **A utility with no connection to a decision** isn't counted (#3491). The best option stays the same.
- **Evaluation:** a target state that can't happen counts as never recognized, so the PCC is too low, and the exact method fails (#3803). Remove that state first.
- **Moving a node with the arrow keys** isn't saved (#4038): others see it in its old place, and so do you after the next change or a reload. After using the keys, drag the node a little with the mouse, and its new place is saved.
- **A connection that hangs** (#3809). The page can go on saying *Connected* although your last changes are still waiting in it. They are sent once the connection works again, but reloading or closing the page before that loses them. If *Updating beliefs…* stays in the status line after a change, wait until it goes away.

## What's new in 1.1.0

- **A REST API for scripts** (#1315, #1463 to #1467). `/api/v1` is the public, versioned contract that scripts and the
  Python client build on: the network calls, plus `POST /api/v1/networks/{id}/actions/{action}` for every action of
  the editor and the MCP tools. Errors say what to do next (`code`, `message`, `hint`), reads send an `ETag`, and edits
  accept `If-Match` and an `Idempotency-Key`, so a retry never applies an edit twice. The tutorial
  [Script your network with the REST API](../tutorials/web-rest.md) walks through it. v1 is on for a server you
  run yourself and off on the public copy until sign-in exists.
- **Networks with continuous nodes open** (#1206 to #1208), read-only: the editor draws them and the inspector shows
  each continuous node's distribution. Edit them in the desktop program
  ([Build, organise and share](../tutorials/web-build.md#9-a-network-with-continuous-nodes), step 9).
- **Undo brings the network back as it was** (#1209, #1210, #1395), for a batch of edits too: deleting an arc, setting
  a table, changing states or deleting a node.
- **Apple-silicon Macs and Arm servers** run the container image natively (#2180): it is published for linux/amd64
  and linux/arm64.
- **Fixes:** Back from the editor no longer leaves the start page stuck on "Working…" (#2162); a snapshot remembers
  which tables are defaults (#1225); `create_network` and `new_network` take the same names as `rename_network`
  (#1296); the jar and the container start without warnings you did not cause (#2103, #2181).
- **For operators:** `GET /api/info` shows the commit the server was built from (#1392) and how many networks it
  stores against its limit (#2154); learning actions are offered only when `UNBBAYES_WEB_LEARNING=on` (#2188); the
  public copy's start page links the Privacy section below (#2137).
- **Released versions only.** Web 1.1.0 is built on core 4.50.0 and the MCP module 1.2.2.

## What's new in 1.0.0

1.0.0 is the first final release of the web editor. It has everything the release candidates had, which
you can read about below, plus these changes since the first candidate (rc1):

- **Your work is private to you on the public copy.** The start page no longer lists other visitors'
  networks (#1332, #1882), and opening an example gives every visitor a copy of their own, so strangers never
  see your evidence or edits (#1879). The start page's list says what it holds: on a public server it reads
  "Your recent networks (this browser)" and an empty list says another browser or device will not show them (#1918).
  Operators of public servers: read the [security note](../project/security-web-network-list.md).
- **A new network starts quietly.** A network with no nodes shows no alert about beliefs, because it has none
  yet (#1881).
- **The hosted copy opens networks behind a proxy.** The live channel works behind Cloud Run's TLS, and the
  server lists its own origin as allowed (#1866).
- **AI assistants** (ChatGPT, Claude) can use a server over MCP at `/mcp` with a bearer token (#851).
- **Visit counting** on the public copy uses no cookies of its own and never sees a network's link, name or content (#1398).
- **Released versions only.** The release is built on core 4.48.85 and the MCP module 1.0.0, and
  `GET /api/info` shows the core version.

The full list, row by row, is the [web changelog](https://github.com/UnBBayes/unbbayes/blob/main/web/CHANGELOG.md).

## Start it

With Docker (Docker Desktop, or Docker Engine with Compose), from a copy of the repository:

```sh
cd web
docker compose up --build
```

Then open <http://localhost:8080/>. Networks are kept between runs; `docker compose down -v` deletes
them.

!!! warning "Apple-silicon Macs (M1 and later), Web 1.0.0 only"
    The 1.0.0 container image is built for linux/amd64 only, so `docker compose up` from the release's compose zip
    stops with "no matching manifest for linux/arm64/v8". Add `platform: linux/amd64` under the service in
    `compose.yaml` (or pass `--platform linux/amd64` to `docker run`); Docker then runs it under emulation, a little
    slower. The jar runs natively. Web 1.1.0 and later publish one image for linux/amd64 and linux/arm64 (#2180), so this step is not needed there.

Without Docker, with Java 21 or later, build the jar once and run it:

```sh
mvn -q -DskipTests install                          # the core, from the repository's root
cd web/server && mvn -q -DskipTests -Pclient package
java -jar target/unbbayes-web-server-*.jar          # http://localhost:8080/
```

Run this way, networks live in memory until you stop the program. The [web README](https://github.com/UnBBayes/unbbayes/tree/main/web)
has the details, including the settings (for example `unbbayes.web.max-nodes`, the most nodes a network
may have, 1000 by default).

## The home page

![The home page: new network, open a file, examples and the networks on this server](../assets/user-guide/web/home.png)

- **New network** starts an empty network.
- **Open a file…** (or drop a file on the page) imports a Hugin `.net`, a Netica `.dne` or an XMLBIF
  `.xml` file. If a Netica file was saved with evidence, it is entered and the answers count it. A message names the
  nodes, and **Clear evidence** takes it out.

  ![The message after opening a Netica file that has evidence](../assets/user-guide/web/netica-evidence.png)

- **Browse the gallery** shows ready-made networks: a click opens a copy of your own. Below them, **From the gallery or a URL…** opens one of 11 classic
  models, with its authors, licence and source, or a file at any `https` address. Your browser downloads it, never the server. **From a URL…**, below the
  cards, and the **File** menu of the editor open the same window. Up to 1.2.0, the card itself is called **From the gallery or a URL…**.
- **Examples** opens a copy of the chest clinic (Asia), the sprinkler, the oil wildcatter or Alarm.
  Every visitor gets a copy of their own, so what you enter or change is never seen by another visitor
  who opens the same example. Opening it again in this browser reopens your copy as long as you have not
  edited it, so the list doesn't fill up with copies. Where there is no sign-in, anyone you send a network's
  link to opens the same network, because the id in the link is the key. Where there is, the examples are in the
  **Gallery** tab, and you [share a network](#sharing-a-network) with a link made for that.
- The list below shows your recent networks, newest first, so you can find one again. On a public server
  it holds only the networks this browser opened (its heading says "Your recent networks (this browser)"):
  another browser or device does not show them. A server that lists its networks, such as one on your own
  computer, shows them all under "Networks on this server". Where you can sign in, the list has
  [tabs](#your-networks).
- **Delete** removes a network you made in this browser, after you confirm. The row then offers
  **Restore** for a few days (7 by default). An example's copy that nobody has edited can't be deleted,
  because others may have it open.
- Under the connection line, the start page shows the versions of the web editor and of the UnBBayes
  core it runs on. Include them when you report a problem.

![A deleted network's row offers Restore](../assets/user-guide/web/delete.png)

## The editor

![Asia with X observed as yes and A ruled out as yes](../assets/user-guide/web/editor.png)

- **Top bar:** the UnBBayes logo and name, which lead back to the home page; the network's name: click
  it, or press F2, to rename the network (Enter keeps the new name, Esc cancels); **Find** (⌘K / Ctrl+K),
  **Undo** and **Redo**, **Clear evidence**, **File** (New network, Open a file…), **Export**, the light or
  dark theme, and help. Hover over a button, or tab to it, to see what it does and its shortcut.
  In a narrow window the bar keeps the network's name, **Undo** and **Redo**, and the button with three dots
  (**More**) has the other commands. On a phone, **Undo** and **Redo** are in there too.
- **Tool rail** (left): select (V), chance node (N), decision node (D), utility node (U); show the
  evidence panel, the analysis panel and the nodes list; zoom and fit the network on screen.
  The browser remembers whether the evidence panel was open. On a phone it always starts closed, so that you see all of
  the network first, and what you do there doesn't change what you find on a wide screen.
- **Canvas:** each node is a card with its states and belief bars, in the desktop's colours. The bars have one
  colour, with the most likely state in blue. Green only means that you observed something, and uncertain evidence
  has a dashed green outline and *≈ soft evidence*. (Up to 1.2.0 the bars go from blue to green.)
  **Beliefs** and **Compact** switch between full cards and names only.
- **Status bar:** the connection, the size of the network, P(evidence) and a hint for the current tool.

![Renaming the network from its title in the top bar](../assets/user-guide/web/rename.png)

![The tooltip of the chance node tool](../assets/user-guide/web/tooltip.png)

To build a network, pick a node tool and click the canvas, or double-click the canvas. Drag from the
bottom of one node to the top of another to add an arc. Select a node or an arc and press Delete to
remove it. **Auto layout** (L) arranges the network.

Drag a node to move it. The arrow keys move the selected nodes too, in small steps, or in larger ones with Shift. Presses
in a row are one step for **Undo**.

Every edit can be undone with **Undo** (⌘Z / Ctrl+Z) and redone with **Redo** (⇧⌘Z / Ctrl+Y). If you open
the same network in two tabs, both see every change.

A large network can take a few minutes to open over a slow connection. What others change meanwhile is there once it is open.

In a very large network, an edit can be too large to undo in one step. Before you delete or cut that much, the
editor asks, and you can cancel and export the network first. After any other edit like that, it says that undo
starts again. A change that is itself too large isn't made, and the editor says so: make it in smaller steps, or use
the desktop app. The changes after it are saved as usual.

If the server refuses an edit, only that edit goes: **Undo** still takes back the ones before it.

### On a phone or a tablet

In a window narrower than 960 pixels the evidence panel, the analysis and the panel of the chosen node show one at a time, so that the
network keeps its room: beside it, or below it in a window narrower than 600 pixels.

- **Choose a node** by its name on the canvas, in the evidence panel or with **Find**: its panel opens, and the node stays in sight.
  On the canvas, zoom in with two fingers until you can read the names before you tap one.
- **The panel that you opened last is in sight.** The others wait: **Close**, or a tap on the empty canvas, brings back the evidence panel as you left it,
  with the same tab, the same place in the list and what you typed.
- **The buttons in the tool rail** bring a panel into sight, or hide the one that is.

### When a change isn't saved yet

Every change is saved on the server at once, and the status bar says **Connected**. If that takes longer than 2 seconds, it says
**Saving changes…**, or **Connecting… changes not saved yet** while the connection is lost. Until then nobody else sees the change.

- **You can reload or leave the page.** Changes that aren't saved yet stay in this browser and are made when you open the network here again.
  If one has waited longer than 2 seconds, the browser asks first whether you want to leave.
- **A change is made only if what it touches still looks as it did.** Otherwise a list says which changes couldn't be made, and why.
- **Whose changes they are:** those you made signed in wait for your account. Those made without an account wait for this browser.
- **After 30 days** they are deleted. If the browser can't store anything, it asks before you leave, because the changes would be lost.

## Evidence

- Click a state to observe it; click it again to clear it.
- Alt-click a state to rule it out (negative evidence); the state is struck through.
- **Soft evidence…** (on a node's gauge in the evidence panel, in its inspector, or in Find) gives each
  state a weight: how likely what you saw is if the node is in that state. Only the ratios matter.
- **Clear evidence** (⌘R / Ctrl+R) clears all of it.

The **Evidence** tab lists every node's beliefs, with the observed nodes first. Type in **Filter nodes**
(⌘L / Ctrl+L) to find a node by name or description.

![The soft evidence dialog for S](../assets/user-guide/web/soft-evidence.png)

## A node's inspector

Click a node's name to open its inspector on the right.

![The inspector of D: name, description, states, evidence and its probability table](../assets/user-guide/web/inspector.png)

- **Name** and **Description**, saved with **Save**.
- **States:** add, remove, rename and drag to reorder them, then **Apply states**. The tables of the node
  and its children follow.
- **Probability table**, in the desktop's orientation (**States as rows**) or turned (**States as
  columns**): one header row per parent, one column per combination of the parents' states. Each column
  must sum to 1. **Uniform**, **Normalize table** and **Zeros → uniform** work as on the desktop.
  **Apply table** sends it; **Reset** goes back to the network's table.
- **Folder** (chance nodes): the folder of the desktop's hierarchy the node is in. Pick one, or type a
  new path such as `Patient / Body`, then **Move to folder**; leave it empty for the top level. A folder
  with no node left goes away. The evidence panel groups the nodes by folder (a filter lists them flat),
  and `.net` files keep the folders.
- **Explanation** (chance nodes): tick **Explanation node** to make it an explanation node, as in the
  desktop's explanation properties. Write the **Explanation text**, then **Add phrase** for each other
  chance node whose evidence matters: pick the node, the evidence type (**Trigger**, **Necessary**,
  **Complementary**, **Exclusive** or **Not applicable**) and the phrase. **Save explanation** sends it;
  the card turns the explanation colour. Text and phrases are kept in `.net` files.

## Influence diagrams

Decision nodes (D) and utility nodes (U) build influence diagrams. A decision's card shows the expected
utility of each option, with the best one in bold. A utility node has one row of values per combination
of its parents' states, edited in its inspector. Observing a decision's option fixes that decision.
If two options are equally good, both are in bold.

For a decision that comes after another open one, the number of an option is the best expected utility you can still reach
if you settle on this option now, whatever you learn before, and choose the best option everywhere else. Make the decisions
in their order, and each one shows what to choose then.

An option that says **impossible** can't be true together with the evidence, so it has no expected utility.
Once you have observed one of its options, the others show **–**: nothing is computed for an option that wasn't chosen.
The option you chose is then marked as observed, like a state of any other node. It is no longer marked as the best one, because nothing is compared any more.
Options that show **?** have no number yet, because some of the evidence depends on another decision that is still open. The
status bar says what to do.

If some of the evidence depends on a decision that is still open, make that decision first. Until then, its numbers answer
a what-if and don't say which option to choose. Each number counts only the cases that end with this evidence. An option can
look good because its bad cases are left out. So no option is in bold or has a bar, and the status bar says why.

While a decision is open, the probabilities are those you'd have if the option had been picked at random, each one equally
likely, and you hadn't been told which. This goes for the other nodes and for the probability of the evidence. To see the
probabilities for one option, choose it.

![The oil wildcatter: expected utilities of Test and Drill](../assets/user-guide/web/influence-diagram.png)

## Find and the command palette

**Find** (⌘K / Ctrl+K, or ⌘F / Ctrl+F) finds a node by name or description and lists what you can do
with it: go to it, edit its table, enter soft evidence, clear its evidence, explain it. With nothing
typed it lists the editor's commands with their shortcuts. Press **?** for the list of shortcuts.

![The command palette](../assets/user-guide/web/palette.png)

## Analysis

The analysis panel (on the tool rail) has three tabs:

- **Evidence impact** explains why a probability moved: each finding's share of the change, and the paths
  it takes.
- **Independence** lists the nodes d-separated from a node, given the evidence.
- **Check** looks for problems: tables never filled in, columns that don't sum to 1, a network that does
  not compile.

Nodes that a result is about are ringed on the canvas.

![The evidence impact tab](../assets/user-guide/web/analysis.png)

## More tools for evidence and nodes

- **Evidence files.** In the **Evidence** tab, **Save evidence** writes the findings to a file and
  **Load evidence…** reads one back. Only observed states fit an evidence file; the dialog says what was left out.
  **Order** lists the nodes by graph position, alphabetically, evidence first, or in the file's order.
- **Conditional likelihood…** (a node's menu in Find or the inspector) gives evidence that depends on other
  nodes: pick the nodes it depends on, then a weight for each state in every combination of their states.
  Those nodes must share a clique with the node, such as its parents.
- **Soft evidence by Jeffrey's rule.** In the soft evidence dialog, choose *Kind of soft evidence* and give
  each state the probability it should end up with, given the other evidence.
  With several such nodes, each one ends on your numbers, and the rest of the network changes as little as possible.
  Other evidence is used first.
  In a large network this can take too long: after 20 seconds the server stops, says so and keeps your evidence as it was.
- **Analysis tabs.** *Junction tree* compiles the network and shows its cliques and the compilation log (click a
  clique to ring its nodes). *Scenarios* loads a CSV of cases, runs each row on its own and lets you download the
  probabilities as CSV. *Evaluation* is the desktop's Evaluate network: how well observing some nodes
  identifies a target's true state (PCC, mutual information and cost), exact or by sampling.
- **Node folders, colours and explanations.** The inspector has a **Folder** (type `Folder / Subfolder` to make
  one), a **Node color**, and an **Explanation node** switch with the explanation text and its phrases, as in
  the desktop. **Arrange** aligns or distributes two or more selected nodes in one undo step.
- The editor's bottom bar shows the versions of the web service and of the core it was built with: include
  them in a bug report.

## Copy, paste, export and print

- ⌘C / Ctrl+C, ⌘X / Ctrl+X and ⌘V / Ctrl+V copy, cut and paste the selected nodes with the arcs between
  them and their tables. Pasted nodes get new names (for example `S_copy`).
- **Export** downloads the network as `.net`, `.net.gz`, XMLBIF `.xml` or Netica `.dne` (without the
  evidence), or the picture of the network as SVG or PNG. Import reads the same formats.
- **Print network…** (⌘P / Ctrl+P) prints the whole network on white, fitted to the page; **Print
  table…** in Find prints a node's table.

## Guests and accounts

This part is about servers where you can sign in: their top bar has a **Sign in** button at the right end. The step-by-step way in is
[step 11 of the tutorial](../tutorials/web.md#11-sign-in-and-share-your-network). A server you run yourself has no sign-in unless you
[turn it on](../developer/web-hosting.md#sign-in-on-your-own-server).
On web.unbbayes.org, you must be at least 17 to make an account.

### Working as a guest

You can use the editor without signing in. Only the browser that made a guest's network can open it: its address doesn't
work anywhere else. These are the limits, unless the server's operator changed them:

| | As a guest | Signed in |
|---|---|---|
| Networks at a time | 3 | 200 |
| Nodes in a network | 50 | 1000 |
| Size of a file you open | 256 KB | 5 MB |
| Size of the tables when the network is compiled | 1 million cells | 10 million cells |
| How long a network is kept | 7 days after the last edit | until you delete it |
| Sharing, and API tokens | no | yes |

When you reach a limit, a dialog says which one, and nothing in your network changes. A deleted network doesn't count, so you can delete one
to make room. If you clear the browser's cookies, or close a private window, the networks you made there as a guest can't be opened any more.

![The dialog after a guest opened a file that is too large](../assets/user-guide/web/guest-limit.png#only-light)
![The dialog after a guest opened a file that is too large](../assets/user-guide/web/guest-limit-dark.png#only-dark)

### Signing in and out

Click **Sign in** and choose Google, GitHub or what else the server offers. UnBBayes keeps your name and an ID from there, not your e-mail
address and no password. If you made networks as a guest, a dialog asks which of them to **keep**. Those move to your account.
The others stay behind: you can't open them while you're signed in, and they are deleted 7 days after their last edit. **Keep…** on the start
page asks again.

The button with your name opens the account menu, with **Sign out** at its end. You stay signed in for up to 90 days, or until you haven't used the editor
for 14 days. If your sign-in ends while you edit, the editor says so. Changes that weren't saved yet stay in that browser for 30 days,
and are saved when you sign in with the same account and open the network. [When a change isn't saved yet](#when-a-change-isnt-saved-yet) has the rest.

### Your networks

The start page has three tabs:

- **My networks** has the networks you own. Type in **Search my networks** to find one by its name. **Share** and **Delete** are in its row. A
  deleted network stays in the list with **Restore** and the day it will be gone, 7 days later by default. While it is deleted, the people you shared
  it with can't open it.
- **Shared with me** has the networks of others that you joined, with the owner's name and what you may do.
- **Gallery** has the examples.

Under your own networks, **Opened in this browser** lists the networks you opened by a link and didn't join. Only that browser knows this
list, and **Clear list…** empties it.

### Sharing a network

A network in your account is private until you share it. Only its owner can. Click **Share** in the editor's top bar, or in the
network's row on the start page.

![The Share dialog: one link, and Bruno, who joined](../assets/user-guide/web/share.png#only-light)
![The Share dialog: one link, and Bruno, who joined](../assets/user-guide/web/share-dark.png#only-dark)

- **Links.** Choose **Can view** or **Can edit** and when the link ends, and click **New link**. Copy it at once, since it is shown only this
  once. Whoever has the link can open the network without signing in, so send it only to the people you mean. A network can have 20 links.
- **People.** Somebody who opened a link and signed in can click **Join**. They are then listed here, and the network stays
  open to them when the link ends. You can change what each person may do, or **Remove** them.
- **To keep somebody out,** revoke the links they may have *and* remove them under **People**. **Revoke** stops a link at once for everyone who
  opened it, but people who joined stay. Somebody you removed can come back with a link that still works.
- **View only.** Whoever can only view sees the beliefs and the tables but can't enter evidence. **View only** in the top bar has **Open a
  copy**: the copy is theirs, without the evidence, and the original stays as it is.
- **Earlier versions** (#3885). The server keeps every edit, including those of things that were removed later. You and the people who can edit can read the
  earlier versions, through the [REST API](../tutorials/web-rest.md) for example. Whoever can only view gets the network as it is now. To let somebody edit without
  the earlier versions, [export the network](#copy-paste-export-and-print), open the file as a new network, and share that one.

Everyone who has the network open sees each change at once, evidence included.

#### With a class

Since 1.3.0 you can show a network first and let the class work in it later (#3888). The tutorial
[Show a network to your class](../tutorials/web-class.md) goes through it with pictures. One link is enough:

1. Click **Share** and switch on **Everybody else only watches**. Now only you can change the network.
2. Make a link with **Can edit** that ends after the class, and send it to everybody. They see what you do at once, evidence included, and don't need an account.
3. When it is their turn, click **Others only watch** beside the network's name, and then **Switch off**. Everybody works in the same network.
   To go on showing, switch it on again.
4. After the class, **Revoke** the link, unless it has ended by itself.

Good to know:

- **It only takes away.** Links and roles stay as they are. When you switch it off, everybody can do what they could before, and no more.
- **It stays on until you switch it off,** also when you close the browser. **Find** (⌘K / Ctrl+K) has it too: **Let everybody else only watch** and **Let people edit again**.
- **What somebody was just doing** isn't saved over your work. A change that the server didn't have yet is listed on their page. What they typed in the node panel stays there,
  and they can apply it when they may edit again.
- **To try something alone,** a student clicks **View only** and **Open a copy**. The copy is theirs.
- **A large class behind one internet connection:** at most 60 editors can be open there at once, and people without an account can together make 100 edits a second.
  Whoever runs the server can [change these limits](https://github.com/UnBBayes/unbbayes/blob/main/docs/developer/web-limits.md).

### Your account

**Account and sign-in** in the account menu has five parts:

![The account page](../assets/user-guide/web/account.png#only-light)
![The account page](../assets/user-guide/web/account-dark.png#only-dark)

- **Name:** what the people you share with see.
- **Sign-in methods:** link a second one. If you lose your Google or GitHub account and have no other way in, nobody can open your
  UnBBayes account for you.
- **Sessions:** **Sign out everywhere** signs out this browser and all others. API tokens go on working until you revoke them.
- **Your data:** **Download my data** (#3825) saves a ZIP file. `data.json` holds your name, your sign-in methods, your API tokens (not their
  secrets), your networks with their share links and people, the deleted networks that can still be restored, and the networks shared with you. Each of
  your networks is a `.net` file under `networks/`, which UnBBayes opens. A `.net` file holds no evidence and not where table numbers came from (source,
  reference, range, counts), so `data.json` lists both with the network. Networks that others shared with you are listed, not included, with the date
  you joined. `data.json` also has your signed-in sessions (when you signed in and last used them). Your own edits are in `edits.json`, network by
  network, with their times. It doesn't say who else edited or what they did.
- **Delete account** (#3824): see below.

#### Delete your account

**Delete account…** can't be undone. A dialog first says what goes with the account, and you type your display name to confirm. If you signed in more than 10 minutes ago,
it asks you to sign in again.

- **To keep a copy,** click **Download my data** in the dialog first, or [export a network](#copy-paste-export-and-print).
- **A network that you shared** (#3825) has a row in the dialog. If somebody has **Can edit** there, you choose: give the network to that person, or delete
  it for everybody. Nothing is chosen for you, and the button works once every row has a choice. If nobody can edit it, it is deleted. To give it away instead,
  first give somebody **Can edit** under **Share**. The person you choose isn't asked first.
- **A network that you give away** stays as it is, with its people, share links and history. Its new owner sees a line that says so, and **Given to you** in
  **My networks**, until they close it. Those who open it see the new owner's name.
- **At once,** your name, the IDs from your sign-in providers, your share links (except those of networks you give away) and your API tokens are deleted. You leave the networks that others shared with you;
  what you changed there stays.
- **Your networks** close at once and can't be restored. The server deletes them for good after the number of days that the dialog says, 7 on the public copy.
- **You can sign in again** later with the same Google or GitHub account. You then get a new, empty account.
- **Another browser** that had no connection at that moment can still have changes that weren't saved. They can't be saved any more, and that browser forgets them
  after 30 days, when UnBBayes is next opened there. To remove them at once, delete this site's data in that browser.

![Deleting an account: a shared network goes to somebody who can edit it](../assets/user-guide/web/delete-account.png#only-light)
![Deleting an account: a shared network goes to somebody who can edit it](../assets/user-guide/web/delete-account-dark.png#only-dark)


### API tokens

With a token, a script or the Python client works with your networks as you, without your browser. Choose **API tokens** in the account menu, give the
token a name, choose what it can do (**read**, or also **write**) and when it expires, and click **Create token**. It is shown only once.

![Making a token](../assets/user-guide/web/tokens.png#only-light)
![Making a token](../assets/user-guide/web/tokens-dark.png#only-dark)

Keep it like a password: put it in the environment variable `UNBBAYES_TOKEN`, never in a notebook or a file that you share. A script sends it as
`Authorization: Bearer <token>` to `/api/v1`. **Revoke** ends a token at once. An account can have 20, each for a year at most.

### Networks from before accounts

Networks that a server had before it got sign-in belong to nobody yet. Whoever has the link can open and edit them until the date in the line
above the canvas. The public copy gives 90 days.

- **You made it, in this browser:** sign in and click **Claim it**. The network becomes private and yours, and its old link stops working for others.
- **You only have the link:** sign in and click **Save a copy to my account**. The copy has no evidence.

After the date the link stops working, and a network that nobody claimed is deleted 7 days later.

## Privacy

What the public copy at <https://web.unbbayes.org> counts and stores (the start page links here). Copies you run yourself send nothing.

- **Visit counting.** GoatCounter counts page views. It sets no cookie and receives only a fixed page name: never a network's link, name or content.
- **One technical cookie.** The hosting (Google Cloud Run) sets `GAESA`, for session affinity, for about 30 days. It carries no information about you.
- **Your browser's own storage.** Your recent networks, the keys to edit the ones you created, your copies of the examples, your display settings (theme, panels) and changes that weren't saved when you left the page (for 30 days at most) are kept in this browser's local storage only; your author name for the edit log is kept in the tab's session storage. None of it is sent anywhere else; the changes go to the server when you open the network again.
- **Where you can sign in,** the server also sets the cookies it needs to keep you signed in, to open your networks as a guest and to protect forms. What an account keeps, and for how
  long, is in the site's **Privacy notice**. The sign-in dialog and the account menu link to it.

## Known limits

- **Continuous nodes are read-only:** a network with continuous nodes opens and shows each node's distribution, but
  the web editor cannot change those nodes or compute beliefs for such a network yet; use the desktop program. You also
  can't delete a parent of a continuous node or change its states, or add or delete an arc of a continuous node: the
  editor says why, and nothing changes. (Up to 1.2.0, the message is in English and **Undo** can lose the earlier changes.)
- **Up to 1.2.0, deleting your account deletes your shared networks too.** You can't hand them over to somebody else there, or download everything in one step (#3825).
- **REST API v1 on the public copy:** only while sign-in is on there, with an [API token](#api-tokens). On a server without sign-in
  every REST caller is the same anonymous author, `rest`.
- **Not in the web editor yet:** learning from data and the plug-ins (MEBN, OOBN, MSBN, PRM and others)
  are only in the desktop program. The plan for the first release, and what is still missing compared
  with the desktop, is in [issue #974](https://github.com/UnBBayes/unbbayes/issues/974).
- **A server without sign-in** (the default) belongs on your own computer, or on a private network you trust. Anyone who can reach the
  server can read and change every network; only deleting is kept to the browser that made a network. To let others in, [turn sign-in
  on](../developer/web-hosting.md#sign-in-on-your-own-server).
  The jar and the compose file listen on `127.0.0.1` only, and the server refuses to start on another
  address unless you set `unbbayes.web.allow-remote=true`. The exception is the public copy (see
  **Try it online** at the top of this page): while it has no sign-in, anyone with a network's link
  can open and edit it, and deleting is turned off there. One internet connection is capped at 60 open
  editors and 60 new networks in a row, then 10 a minute. Its network list shows only curated gallery models, none yet
  (`UNBBAYES_WEB_LIST_NETWORKS=gallery`, from Web 1.0.0-rc5), so no one can find your networks by listing,
  but a link still opens its network. The start page also lists the networks your browser opened. If you run
  a server that others can reach, set it too: see the
  [security note](../project/security-web-network-list.md).
- **Safety limits:** the server caps the number of networks (200), how many editors one person and one
  internet connection have open, how fast one client creates or edits networks, the size of files, the storage it uses and the cost of compiling a network. Each limit is a
  setting; the list, the defaults and what happens past each one are in
  [docs/developer/web-limits.md](https://github.com/UnBBayes/unbbayes/blob/main/docs/developer/web-limits.md).

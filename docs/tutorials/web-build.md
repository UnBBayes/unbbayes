# Build, organise and share in the browser

This is the second part of the web editor's tutorials. [Your first network](web.md) builds a network, and
[Ask more of your network](web-evidence.md) asks it more. Here you use an influence diagram, organise a network with
folders, colours and an explanation, copy and paste nodes, bring files in and out, open a model from the gallery, open a large network, watch a second
tab follow your edits, drive a server from an AI assistant, open a network with continuous nodes, and use the editor on a phone. It takes about
twenty-five minutes.

*Em português: [Monte, organize e compartilhe no navegador](../pt/tutorial-web-construir.md).*

Open <http://localhost:8080/> (or <https://web.unbbayes.org>).

## 1. An influence diagram

1. Click **Oil wildcatter** under **Examples**. It has decision nodes (purple squares: **Test** and **Drill**), a
   utility node (pink diamonds: **Cost** and **Payoff**) and chance nodes (**Oil** and **Seismic**).
2. A decision's card shows the expected utility of each option, and the best one is in bold: testing is worth 22.5, not
   testing 20, and drilling is worth 20. Observing a decision's option (click it) fixes that decision, and the others update.
   Click **yes** on **Test**: **no** now shows a dash, because that option is no longer open, and drilling is worth 10. Click **yes** again to take it back.
3. Click the title of **Drill** to open its inspector. A utility node has a table with one row of values per
   combination of its parents' states, edited the same way as a probability table.

To add them to your own network, use the tool rail's decision (D) and utility (U) tools.

![The oil wildcatter: the expected utilities of Test and Drill](../assets/tutorials/web-build/1-oil.png)

![The inspector of the decision Drill](../assets/tutorials/web-build/1-decision.png)

## 2. Folders, colours, explanations and Arrange

Open **Chest clinic (Asia)** from the start page, then click the title of **L** to open its inspector.

1. **Folder.** Type `Patient / Lungs` and click **Move to folder**. Do the same for **B**. The evidence panel now
   groups L and B under *Patient* and *Lungs*, and `.net` files keep the folders. A folder with no node left goes away.
2. **Color.** The inspector's **Color** pick sets a node's color, and **Default color** takes it back.
3. **Explanation.** Tick **Explanation node**, write the **Explanation text** and click **Save explanation**: the card takes
   the explanation color. For other nodes, **Add phrase** attaches a phrase to each evidence that matters (Trigger,
   Necessary, Complementary, Exclusive or Not applicable), as in the desktop's explanation properties.
4. **Arrange.** Press ⌘A / Ctrl+A to select every node (or drag a box, or select two or more with a modifier), then open
   **Arrange** in the top bar to align them (left, centers, right, top, middles, bottom) or distribute them horizontally
   or vertically. It is one undo step.

![The evidence panel groups L and B in the folder Patient / Lungs](../assets/tutorials/web-build/2-folder.png)

![A node's explanation settings](../assets/tutorials/web-build/2-explanation.png)

![The Arrange menu, with every node selected](../assets/tutorials/web-build/2-arrange.png)

## 3. Copy, cut and paste

Click the node **S**, press ⌘C / Ctrl+C, then ⌘V / Ctrl+V. A copy named `S_copy` appears, with the arcs between the
copied nodes and its table. Cut (⌘X / Ctrl+X) moves nodes instead. Undo takes the paste back.

![S_copy next to S after a paste](../assets/tutorials/web-build/3-paste.png)

## 4. Bring files in, take them out, print

1. Click **Export** in the top bar. The menu offers `.net`, `.net.gz`, XMLBIF `.xml` and Netica `.dne` (the network,
   without its evidence), the picture of the network as SVG or PNG, and **Print network…** (⌘P / Ctrl+P), which prints
   the whole network on white, fitted to the page. **Print table…** in Find prints one node's table.
2. Go back to the start page, click **Open a file…** (or drop a file on the page) and pick `asia.net` from the
   repository's `examples/bn/net` folder. Import reads the same formats, and the editor lists any warnings from the file.
3. On the start page, click **Browse the gallery** and then, below the examples, **From the gallery or a URL…** (up to 1.2.0, the card itself has that
   name). The list has 11 classic models, each with its number of nodes, its licence and a link to its
   source. Click **Asia (chest clinic)**: the next page says who made the model and where it comes from. **Open model** opens a copy of your own.
   Seven of the models come with UnBBayes. The other four are marked **not stated**, because their source names no licence: if your browser can't get the
   file from there, the dialog asks you to download it from the source's page and then open it. UnBBayes checks that it is the expected file.
4. To open a file from the web, type its address under the list, for example
   `https://raw.githubusercontent.com/UnBBayes/unbbayes/main/examples/bn/net/asia.net`, and click **Open**. It must start with `https://` and end in `.net`,
   `.net.gz`, `.dne` or `.xml`. Nobody has checked such a file, so open only what you trust.

![The Export menu](../assets/tutorials/web-build/4-export.png)

![asia.net imported from a file](../assets/tutorials/web-build/4-imported.png)

![The gallery's models, and the field for an address](../assets/tutorials/web-build/4-gallery.png)

## 5. A large network

Open **Alarm** from the examples: 37 nodes and 46 arcs. It opens at once, and evidence still updates the beliefs while you
click. Click **High** on **HRBP** (the heart-rate blood-pressure sensor) and read the other beliefs move. The
cards shrink to fit; **Compact** shows only names, and zoom and fit are on the tool rail. A server also caps
file sizes and the cost of compiling, as the guide's [Known limits](../user-guide/web-editor.md#known-limits) says.

![Alarm, with 37 nodes](../assets/tutorials/web-build/5-alarm.png)

![Alarm with HRBP observed as High](../assets/tutorials/web-build/5-alarm-evidence.png)

## 6. A second tab follows you

Open the **Sprinkler** example, copy its address, and open it in a second tab. Click **yes** on **Wet** in the first tab:
the second tab updates at once, with P(evidence) = 0.6471. Every open editor of a network sees every change, so two
people can work on one network.

![The second tab after Wet = yes was set in the first](../assets/tutorials/web-build/6-second-tab.png)

## 7. From an AI assistant (MCP)

A server can serve AI assistants over MCP (the Model Context Protocol), at `/mcp`. It is off unless you set a token.
Start the server with one, and give the assistant the same token as a bearer token:

```bash
UNBBAYES_WEB_MCP_TOKEN=choose-a-long-random-string java -jar unbbayes-web-1.3.0.jar
```

The web server offers 31 tools (the same actions as the editor: building a network, evidence, `query`,
`expected_utilities` and so on). As a check with `curl`, ask the server to build a two-node network and query it:

```bash
curl -s http://localhost:8080/mcp \
  -H 'Authorization: Bearer choose-a-long-random-string' \
  -H 'Content-Type: application/json' -H 'Accept: application/json, text/event-stream' \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"create_network","arguments":{"name":"From_MCP","nodes":[{"name":"Rain","states":["yes","no"],"cpt":[0.2,0.8]},{"name":"Wet","states":["yes","no"],"parents":["Rain"],"cpt":[[0.9,0.1],[0.2,0.8]]}]}}}'
```

The answer carries the new network's `network` id. A second call to the `query` tool with
`{"network":"<id>","evidence":{"Wet":"yes"},"targets":["Rain"]}` answers *P(Rain | Wet = yes) = yes 0.529412, no 0.470588*.
Open `http://localhost:8080/?network=<id>` in the editor to see the same network. Without the token, `/mcp` answers 401.
To connect an assistant such as Claude or ChatGPT, see [Ask Claude for exact probabilities with UnBBayes](mcp.md).

## 8. Run your own server, and its limits

A server with no sign-in protects itself from one client using it up. By default it keeps at most 200 networks (the public copy is set to 1000), lets one
client create or delete ten a minute, caps a file at a few megabytes and refuses to compile a network whose junction
tree is too large. You change any limit when you start the server. As a test, start it with room for one network only:

```bash
java -jar unbbayes-web-1.3.0.jar --unbbayes.web.limits.networks=1
```

Create two networks (**New network** twice). The second is refused, and the start page shows the server's message under the buttons:
*The service refused it: this server already has 1 networks, the most it keeps Delete some networks.* A script sees it as status `507`
with the code `network_limit`; a client that goes too fast sees `429` with a `Retry-After` header. The server also
refuses to listen on a public address unless you say `--unbbayes.web.allow-remote=true`. ![The start page after the server refused a second network, started with a limit of 1](../assets/tutorials/web-build/8-limit.png)

The operator's table of every limit,
with its default, is in [Safety limits of the web server](../developer/web-limits.md).

## 9. A network with continuous nodes

Networks with continuous nodes (a mean and a variance instead of states) open in the web editor, read-only.

1. Download [CN.xml](https://raw.githubusercontent.com/UnBBayes/unbbayes/main/examples/bn/xml-bif/CN.xml), a network
   with three continuous nodes (C0, C1, C2) and one with states (C3), and open it with **Open a file…** on the start page.
2. Continuous nodes are drawn as rounded cards without belief bars. A note at the bottom says that beliefs for a
   network with continuous nodes need the UnBBayes desktop app. Click the title of **C2**: the inspector says
   *Continuous node*, and under **Distribution** it shows C2 as *k1 \* C0 + k2 \* C1 + N(mean, variance)*, with the
   mean, the variance and the multipliers for each state of C3. A note says the node is continuous and that the
   web editor shows it but cannot change it yet.

![C2 in the inspector: a continuous node, its distribution, and the read-only note](../assets/tutorials/web-build/9-continuous.png)

To change a continuous node, or to compute beliefs for such a network, open the file in the desktop program.

## 10. On a phone

Open the same address on your phone, or make the browser window narrow.

1. The network fills the screen. **Show the evidence panel**, a button on the left, opens the Evidence panel below it, and **Hide the evidence panel**,
   the button in its corner, closes it. (Up to 1.2.0, the panel is open at first and covers nearly everything.)
2. Zoom in with two fingers until you can read the names, and tap the name of a node: its panel opens below the network, and the node stays in sight.
   **Close**, in the panel's first line, brings back what was there before.
   (Up to 1.2.0, the panel covers the network.)
3. The top bar keeps the network's name. The button with three dots has the rest: **Find**, **Undo**, **Redo**, **Clear evidence**, **Arrange**,
   **File**, **Export**, the theme and **Help**.
4. If you lose sight of the network, tap **Fit the network on screen**, the last button on the left. Pinch to zoom in on a card.

![The editor on a phone, with the menu open](../assets/tutorials/web-build/10-phone.png)

## What next

- [Script your network with the REST API](web-rest.md) does from a script what these tutorials do by hand.
- The [user guide](../user-guide/web-editor.md) describes every part of the editor.
- [Make a decision with an influence diagram](influence-diagrams.md) explains the diagrams of step 1 in the desktop program.

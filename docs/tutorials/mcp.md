# Ask Claude for exact probabilities with UnBBayes

This tutorial takes you from nothing to a working setup in which an AI assistant (Claude Desktop or
Claude Code) builds, opens, saves and queries Bayesian networks with UnBBayes, and quotes the numbers
UnBBayes computes instead of guessing them. It takes about thirty minutes. The
[user guide](../user-guide/mcp.md) describes every tool, setting and limit; the
[install page](../developer/mcp-server.md) has the full reference.

*Em português: [Pergunte ao Claude com o UnBBayes](../pt/tutorial-mcp.md).*

!!! note "How the pictures were made"
    The two Claude Desktop pictures are real conversations. The Claude Code transcripts are real runs
    of the 1.0.0 server (long answers are shortened, nothing is edited otherwise). The UnBBayes
    pictures are the saved networks opened in the desktop editor.

## 1. Install

The server runs on your computer and reads and writes files only in one folder. Pick **one** of the
three ways below. Each ends with a check you can see.

### A. The zip, with Java inside (any assistant that speaks MCP)

1. Open the [releases page](https://github.com/UnBBayes/unbbayes/releases) and download the zip for your
   system: `unbbayes-mcp-<version>-macos-aarch64.zip` (Mac with Apple silicon), `-macos-x64.zip` (Intel Mac),
   `-linux-x64.zip` or `-windows-x64.zip`. These carry their own Java.
2. Unzip it somewhere that stays, for example `~/Applications/unbbayes-mcp`.
3. On a Mac, if the system refuses to run it because it came from the internet, run this once:

    ```sh
    xattr -dr com.apple.quarantine ~/Applications/unbbayes-mcp
    ```

4. Check that it starts:

    ```sh
    ~/Applications/unbbayes-mcp/unbbayes-mcp --help
    ```

    You should see the usage text, starting with `usage: java -Djava.awt.headless=true -jar unbbayes-mcp.jar --root DIR`.

### B. The Claude Desktop extension (one click)

1. Install **Java 17 or later** ([Temurin](https://adoptium.net) is a good choice). The extension does not
   carry Java.
2. Download `unbbayes-mcp-<version>.mcpb` from the releases page and open it (double-click). Claude Desktop shows
   an install dialog with the UnBBayes name, icon and version; confirm.
3. There is no folder to choose. The extension uses **`~/Documents/UnBBayes`**, and makes it the first
   time it starts, so the assistant sees that folder and not the rest of Documents. To change it, open
   Settings → Extensions → UnBBayes → **Networks folder**. The **Read-only** switch next to it keeps the
   assistant from changing or saving any network.
4. Start a new chat. You should see UnBBayes among the tools of the chat.

### C. Claude Code

With the zip from A unpacked, register the launcher and give it a folder for your networks:

```sh
mkdir -p ~/Documents/UnBBayes
claude mcp add unbbayes -- ~/Applications/unbbayes-mcp/unbbayes-mcp --root ~/Documents/UnBBayes
```

Start `claude` and type `/mcp`: `unbbayes` should be listed as connected.

!!! tip "Some examples to open"
    Copy [`asia.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/asia.net) and
    [`oil-wildcatter.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/oil-wildcatter.net)
    from the repository's `examples/` folder into your networks folder. Steps 3 and 6 use them.

## 2. Your first question

Ask a probability question and ask for UnBBayes by name. (Why by name? See
[step 7](#7-make-sure-claude-uses-unbbayes).)

> 1% of women screened have breast cancer. A mammogram detects 80% of cancers and gives a false
> positive for 9.6% of women without cancer. A woman tests positive. How likely is it that she has
> cancer? Use UnBBayes.

Here is a real answer from Claude Code. The lines starting with `[tool]` are the calls to UnBBayes:

```text
[tool] create_network {"name": "Mammography", "nodes": [{"name": "Cancer", "states": ["yes", "no"], ...}, {"name": "Mammogram", ...}]}
[tool] query {"evidence": {"Mammogram": "positive"}, "targets": ["Cancer"]}

There's about a 7.8% chance she has cancer. UnBBayes gives P(Cancer = yes | Mammogram = positive) = 0.0776.

I built a two-node network in UnBBayes (Cancer → Mammogram) from your numbers. It passed the
network check with no problems.

  Cancer = yes: 0.07764 (about 7.8%)    Cancer = no: 0.92236
  P(positive mammogram) = 0.10304

The test is fairly accurate, but the result is still low because cancer is rare. Out of 1,000
women, about 8 of the 10 with cancer test positive. About 95 of the 990 without cancer also test
positive, so roughly 92% of positive results are false alarms.
```

Most people answer "about 80%" or "about 75%". The exact answer is 7.8%. That is the point of the
server: the arithmetic is done by exact inference (the junction tree algorithm), not by the language
model.

In Claude Desktop the same conversation looks like this. "Used UnBBayes" is the row to look for: it
means the numbers came from the server. Click it to see the calls.

![Claude Desktop answering the two-mammograms question with UnBBayes: 7.76% after one positive test, 41.2% after two](../assets/mcp-tutorial/claude-desktop/mammogram-with-unbbayes.png)

### A second result, and one you aren't sure of

For this kind of question there is a shorter way than building a network: `bayes_update` (from MCP 1.1.0) takes the base rate
and one entry for each test result. Ask on, in the same chat:

> A second mammogram is positive too. How likely is cancer now? Then suppose the second picture is hard to read, and we are
> only 70% sure that it is positive. Use UnBBayes.

The calls for both parts:

```text
[tool] bayes_update {"prior": 0.01, "hypothesis": "Cancer", "results": [{"name": "Mammogram", "sensitivity": 0.8, "false_positive_rate": 0.096, "result": "positive"}, {"name": "Second", "sensitivity": 0.8, "false_positive_rate": 0.096, "result": "positive"}]}
[tool] set_evidence {"evidence": {"Second": {"soft": [0.7, 0.3]}}}
[tool] query {"targets": ["Cancer"]}
```

`bayes_update` answers with the chance after each result:

| What we know | Chance of cancer |
|---|---:|
| The base rate | 1% |
| The first mammogram is positive | 7.764% |
| The second one is positive too | 41.23% |
| We are 70% sure that the second one is positive | 29.41% |

The last row comes from `set_evidence` and `query`. `soft` gives the probability that a finding should end up with, here 70%
positive and 30% negative (Jeffrey's rule). In the network that `bayes_update` makes, a positive result is the state `yes`.
With several such nodes, each one ends on your numbers, and the rest of the network changes as little as possible. Other
evidence is used first. If this takes more than 20 seconds in a large network, the call stops with `timeout` and changes nothing.

- **Give every number yourself:** the base rate, and each test's sensitivity and false-positive rate. If one is missing, the
  assistant should ask you for it.
- **The answer names its assumption:** the two tests are independent, given whether she has cancer.

!!! success "Checked by a test"
    `McpTutorialBayesUpdateStepTest` runs the calls above and compares the results with the table, in English and in
    Portuguese.

## 3. Open an existing network

Ask about a network you already have (it must be inside your networks folder):

> Use UnBBayes: open asia.net. What is the probability of tuberculosis for someone who has visited
> Asia, and how does it change if their X-ray is also positive?

```text
[tool] open_network {"path": "asia.net"}
[tool] query {"targets": ["T"]}
[tool] query {"targets": ["T"], "evidence": {"A": "yes"}}
[tool] query {"targets": ["T"], "evidence": {"A": "yes", "X": "yes"}}

  Evidence                       P(Tuberculosis = yes)
  None (baseline)                1.04%
  Visited Asia                   5.0%
  Visited Asia + positive X-ray  33.8%

Visiting Asia makes tuberculosis about 5 times more likely than the baseline. A positive X-ray raises
it about 7 times more, to roughly 34%. It stays well below 50% because lung cancer could also explain
a positive X-ray.
```

To see the same network yourself, open `asia.net` in the [UnBBayes editor](../get-started/install.md),
compile it and enter *Visit to Asia = yes* and *Positive X-ray? = yes* in the evidence tree. The numbers match
the table above. (The picture enters only the X-ray, `X = yes`, so tuberculosis reads 9.2%.)

![asia.net in UnBBayes: the compiled network with X = yes entered](../assets/mcp-tutorial/asia/light/03-evidence.png#only-light)
![asia.net in UnBBayes: the compiled network with X = yes entered](../assets/mcp-tutorial/asia/dark/03-evidence.png#only-dark)

## 4. Build a network

You do not need a file to start. Describe the situation and give your numbers. The assistant uses
`new_network`, `add_node`, `add_edge` and `set_cpt` (or `create_network`, which does it in one call), then
compiles and queries. This is the same mammogram question with two tests, as the tool calls the assistant
makes:

| Step | Tool | What it does |
|---|---|---|
| 1 | `new_network` `{"name": "Mammogram_Screening"}` | an empty network |
| 2 | `add_node` ×3 | `Cancer` (yes, no), `Mammogram1` and `Mammogram2` (positive, negative) |
| 3 | `add_edge` ×2 | `Cancer → Mammogram1`, `Cancer → Mammogram2` |
| 4 | `set_cpt` ×3 | the 1% prior, and the 80% / 9.6% table for each test |
| 5 | `move_node` ×3 (optional) | lays the nodes out on the canvas |
| 6 | `compile` | "Compiled Mammogram_Screening: 3 nodes in 2 cliques." |
| 7 | `set_evidence` + `query` | `P(Cancer \| Mammogram1 = positive) = yes 0.07764`; after both: `yes 0.412269` |

The network states one assumption: given the disease, the two tests are independent. If two scans of the
same body are not, the second answer is lower. A good assistant says so, and Claude did in the
conversation above (it offered a shared cause such as breast density).

!!! warning "Numbers you did not give"
    The assistant must ask you for probabilities it does not have. A table it left at its default is
    flagged in every answer ("still defaults"), so you can tell when numbers are not yet yours.

## 5. Save it and open it again

> Save it for future use.

The assistant calls `save_network`, and the file lands in your networks folder (for the extension,
`~/Documents/UnBBayes`). Then, in a new chat or later:

> Can you open it from the file and test it again?

![Claude Desktop saving Mammogram_Screening.net and reopening it with the same answers](../assets/mcp-tutorial/claude-desktop/save-and-reopen.png)

The file is an ordinary Hugin `.net` file. Open it in the UnBBayes desktop editor, with the evidence
`Mammogram1 = positive` and `Mammogram2 = positive` entered, and you see the same 41.2%:

![The saved Mammogram_Screening network in UnBBayes, compiled, with both tests positive](../assets/mcp-tutorial/mammogram/light/03-evidence.png#only-light)
![The saved Mammogram_Screening network in UnBBayes, compiled, with both tests positive](../assets/mcp-tutorial/mammogram/dark/03-evidence.png#only-dark)

If you ask the assistant to record where your numbers came from, it saves a `.provenance.json` file
next to the network (the assistant offered this in the conversation above).

## 6. A decision: the oil wildcatter

An influence diagram has decisions and utilities as well as chances. Open `oil-wildcatter.net`
and ask what to do:

> Use UnBBayes: open oil-wildcatter.net. Should the wildcatter pay for the seismic test, and what
> should he do if the result is a diffuse structure?

```text
[tool] open_network {"path": "oil-wildcatter.net"}
[tool] expected_utilities {}
[tool] expected_utilities {"evidence": {"Test": "yes", "Seismic": "diffuse"}}

Yes, the wildcatter should pay for the seismic test. If the result is a diffuse structure, he should
not drill.

  Test?   Expected utility            Drill, after a diffuse result   Expected utility
  Yes     22.5                        Yes                             -40.49
  No      20.0                        No                              -10.00

Testing comes out 2.5 ahead, after the test's cost of 10. Drilling on a diffuse result loses about 30.5
more on average than walking away.
```

In the desktop editor the same network shows the decision and utility nodes. Enter *Test = yes* and
*Seismic = diffuse* and the drill decision's expected utilities are the ones above.

![oil-wildcatter.net in UnBBayes with Test = yes and Seismic = diffuse](../assets/mcp-tutorial/oil/light/03-evidence.png#only-light)
![oil-wildcatter.net in UnBBayes with Test = yes and Seismic = diffuse](../assets/mcp-tutorial/oil/dark/03-evidence.png#only-dark)

One thing to know: while a decision is open, all probabilities are those you'd have if its option had been picked at
random, each one equally likely, and you hadn't been told which. The answer says so.

## 7. Make sure Claude uses UnBBayes

Claude decides when to call a tool. For a question it thinks it can answer, it may reply from its own
knowledge and make **no** tool call, and then the numbers are not from UnBBayes. (In a Claude Desktop test of
the extension, Claude answered the mammogram question by its own arithmetic and made no calls; asking
"with UnBBayes" made it use the server.) Three ways to make it dependable:

- **Install the skill** (below). It is the best way for Claude Desktop.
- **Ask for it:** end the question with "use UnBBayes", or "with UnBBayes".
- **Say it once, for every chat:** add this line to your Claude preferences, or to a project's instructions:

    > For probability questions, use the UnBBayes tools.

Check every time: the answer should show "Used UnBBayes" in Claude Desktop, or `[tool]` lines in Claude Code.
From MCP 1.4.0 on, the server can also keep a [call log](../user-guide/mcp.md#settings). In Claude Desktop, open Settings →
Extensions → UnBBayes and type `~/Documents/unbbayes-calls.jsonl` under *Call log file*. Ask your question, then open that
file: it has one line for each tool Claude called. An empty file means that the numbers are not from UnBBayes.

### Install the skill

A skill is a short set of instructions that Claude loads when a question fits it. `unbbayes-probability` sends questions about
base rates, tests, risks and decisions to UnBBayes, also when you don't name it.

1. Download `unbbayes-probability-skill.zip` from the [releases page](https://github.com/UnBBayes/unbbayes/releases). It is next
   to the extension.
2. In Claude Desktop, open Settings → Capabilities → Skills → **Upload skill** and choose the zip.
3. Start a new chat and ask the question from step 2 without the words "Use UnBBayes". The answer should show "Used UnBBayes".

In our test of UnBBayes 1.1 with the skill, Claude Desktop called UnBBayes for all 8 questions that needed a probability, and for
none of the 4 that didn't. The [user guide](../user-guide/mcp.md#will-the-assistant-use-unbbayes-on-its-own) has the results.

### Start from a ready-made request

The server also offers three prompts: requests that are already written, where you fill in the blanks. They tell the
assistant to take every number from UnBBayes and to ask you for the ones it lacks.

| Prompt | What you give | What you get |
|---|---|---|
| `build_network` | a description of the situation | the variables and arcs to correct first, then the network and its answer |
| `explain_belief` | a network and a node | which finding moved the node's probability, and by how much |
| `compare_decisions` | a network with a decision, and evidence if you have any | the choices, from best to worst, with and without the evidence |

- **Claude Desktop:** they are in the **+** menu of the chat, under UnBBayes.
- **Claude Code:** type `/mcp__unbbayes__` and pick one. For the network of [step 6](#6-a-decision-the-oil-wildcatter):

    ```text
    /mcp__unbbayes__compare_decisions oil-wildcatter.net
    ```

    The answer should rank the choices by the expected utilities of step 6: 22.5 with the seismic test, 20.0 without it.

## 8. From ChatGPT and claude.ai

Claude Desktop and Claude Code start UnBBayes on your computer. ChatGPT and claude.ai connect to a web address, so
you run the server in HTTP mode and put a tunnel in front of it. The same question, "A screening test for a disease:
1% of people screened have it, the test catches 90% of cases, and 9% of healthy people test positive. Someone tests
positive. What is the chance they have the disease?", gave 9.1743% in ChatGPT (from the `screening.net` network) and
"about 9.2% (0.0917)" in claude.ai, both from UnBBayes.

![ChatGPT answering with 9.1743% from the UnBBayes tool](../assets/mcp-tunnel/chatgpt-answer.png)
![claude.ai answering about 9.2% with the connector's tool row shown](../assets/mcp-tunnel/claudeai-answer.png)

Both were tried live on 2026-12-15, with UnBBayes MCP 1.1.0. The apps' screens change often: if one looks different, look for
the field names below.

1. **Make a folder with only the networks you want to share**, and a long random token:

    ```sh
    export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"
    mkdir -p ~/Documents/UnBBayes-shared
    ~/Applications/unbbayes-mcp/unbbayes-mcp \
      --root ~/Documents/UnBBayes-shared --read-only --http 8765
    ```

    This is the launcher of the zip from [step 1](#1-install). Leave `--read-only` on unless the assistant must build or save networks.

2. **Start a tunnel** to port 8765 in another terminal. Either one works:

    ```sh
    cloudflared tunnel --url http://127.0.0.1:8765     # Cloudflare: prints https://<random>.trycloudflare.com
    ngrok http 8765                                    # ngrok: prints https://<random>.ngrok-free.app
    ```

    Your server's address is the printed URL followed by `/mcp`. If `cloudflared` answers `status 429`, the free
    quick tunnels are rate-limited for now: wait, or use a free Cloudflare account and a named tunnel
    (`cloudflared tunnel login`, `cloudflared tunnel create NAME`, then `cloudflared tunnel run --url http://127.0.0.1:8765 NAME`
    with a DNS name on your own domain).

3. **Add it in the app**, with the address from step 2 and the token from step 1:

    - **claude.ai:** Settings → Connectors → Add custom connector (you do this yourself in the app). Paste the
      address. claude.ai detects the sign-in method **API key** by itself: paste only the token into the *API
      key* field (*Send as* is `Authorization: Bearer` by default; no extra header is needed). Claude cannot
      change a connector's authentication afterwards: to change it, remove the connector and add it again. In a
      new chat, the connector is under + → Plugins → Connectors; the answer shows "Used" and the connector's name.

      ![claude.ai's Add custom connector dialog with the API key sign-in detected and the token field empty (the address shown is the example one used for the test)](../assets/mcp-tunnel/claudeai-add-custom-connector.png)

    - **ChatGPT:** Plugins → Add → **Add custom MCP server** (seen on a Plus account on 2026-12-15; OpenAI's
      [help page](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)
      documents it for Business, Enterprise and Edu). The form asks for a name and description, then a
      **Connection**: *Server URL* (paste the address from step 2) or *Tunnel* (OpenAI's own tunnel, which needs a
      tunnel ID and an API key from the OpenAI Platform and OpenAI's `tunnel-client` program, so it is more work
      than the Cloudflare route). Then **Authentication**: *OAuth*, *No authentication* or *OAuth or no
      authentication*. There is no field for a fixed token or header, and UnBBayes' HTTP mode does not do OAuth
      yet, so for ChatGPT start the server without the token (leave out the `export` line and add `--no-auth` to the command) and
      choose *No authentication*.
      Do that only for a short test with read-only mode and a folder of example networks, and stop the tunnel
      right after: anyone who learns the address can call the tools while it is up.

      ![ChatGPT's Add custom MCP server form: Server URL, No authentication](../assets/mcp-tunnel/chatgpt-add-custom-mcp-server.png)

4. **Ask a question** such as "A screening test is 90% sensitive and 91% specific, and the condition affects
    1% of people. If someone tests positive, what is the chance they have it?" and look for the UnBBayes tool
    call in the answer.

    What you should see: ChatGPT's answer comes with a result card from UnBBayes, and claude.ai's shows
    "Used" and the connector's name. The test question named UnBBayes ("Use the screening.net network in UnBBayes"), so
    it shows that the connection works and the numbers come from UnBBayes; whether an app picks UnBBayes on
    its own is a different question, measured in the [tool-selection eval](https://github.com/UnBBayes/unbbayes/issues/1496).

5. **When you are done,** press Ctrl-C in both terminals. The tunnel and the token stop working.

Anyone who has the address and the token can open every network in the folder, so share only what you
mean to. If the app says it cannot connect, see "`401` or `403` over HTTP" under
[Troubleshooting](../user-guide/mcp.md#troubleshooting) in the user guide.

## 9. How sure is the answer? Ranges and bounds

This step needs MCP 1.3.0 or later. Its downloads already include the UnBBayes core that `bounds` needs (4.51.0).

A published number often comes as a range: "the sensitivity is between 0.85 and 0.95". When Claude enters a
table with `set_cpt`, it can record that range next to the number (`range`, with the `source` and `reference`),
and `bounds` then answers with the lowest and the highest probability over every choice of numbers inside
the ranges. The question:

> Use UnBBayes. A disease affects between 0.5% and 2% of people. The test finds between 85% and 95% of
> cases, and between 3% and 8% of healthy people test positive. Someone tests positive. How likely is it
> that they have the disease, and how sure is that?

The calls, and the numbers the server returns (the test of this step runs these exact calls):

```text
[tool] new_network {"name": "DiseaseTest"}
[tool] add_node {"name": "Disease", "states": ["yes", "no"]}
[tool] add_node {"name": "Test", "states": ["positive", "negative"]}
[tool] add_edge {"from": "Disease", "to": "Test"}
[tool] set_cpt {"node": "Disease", "probabilities": [0.01, 0.99], "source": "literature", "reference": "prevalence study", "range": [0.005, 0.02]}
[tool] set_cpt {"node": "Test", "source": "literature", "reference": "test accuracy study", "rows": [{"given": {"Disease": "yes"}, "probabilities": [0.9, 0.1], "range": [0.85, 0.95]}, {"given": {"Disease": "no"}, "probabilities": [0.05, 0.95], "range": [0.03, 0.08]}]}
[tool] set_evidence {"evidence": {"Test": "positive"}}
[tool] bounds {"node": "Disease"}
```

`bounds` answers "Disease = yes: between 0.0507 and 0.393 given Test = positive (exact; 2 tables' ranges used)":

| Disease | Lowest | Highest |
|---|---|---|
| yes | 0.050686 | 0.392562 |
| no | 0.607438 | 0.949314 |

With the middle numbers alone, `query` gives 0.1538; the ranges say the true value can be anywhere from about
5% to 39%. Both ends are Bayes' rule at a corner of the ranges: the lowest at prevalence 0.005, sensitivity
0.85 and false-positive rate 0.08, the highest at 0.02, 0.95 and 0.03. The answer also says:

- **`method`**: `exact` means every corner of the ranges was tried (here 2 × 2 × 2 = 8, in
  `vertexCombinations`). Past 4,096 corners the method is `outer`: an interval that surely contains the true
  one but may be wider. Quote the word with the numbers.
- **Which tables it used** (`tablesUsed`), which had ranges but cannot change this answer (`tablesNotNeeded`),
  and which were read as plain numbers (`tablesAsPoints`, with the reason: no range given, or the table
  changed since the range was recorded).
- **Only "node is in state S" findings.** A soft or likelihood finding is refused (`bounds_finding_not_hard`),
  never skipped, because leaving it out would answer another question.

The ranges are saved with the network, in `DiseaseTest.net.provenance.json` next to the `.net` file, so
`bounds` gives the same answer after `save_network` and `open_network`. The maths and the limits are in the
[design note](../design/interval-answers.md).

The desktop editor shows the same answer, from UnBBayes 4.51.0. Save the network (`save_network`), open the `.net`
file in UnBBayes and compile it: under the evidence tree, **Bounds from the tables' ranges** gives the lowest and highest probability of
each state of the node you choose, with the method. To see them for a finding, double-click a state
and click **Propagate evidence**.
It reads the ranges from the side file, and it appears only for a network saved with ranges.

![The bounds display under the evidence tree: Disease = yes between 5.07% and 39.26% given Test = positive](../assets/mcp-tutorial/bounds/bounds-panel.png)

!!! success "Checked by a test"
    `McpTutorialBoundsStepTest` runs the calls above and compares the result with the table, in English and in
    Portuguese.

## 10. A tidy drawing

A network that Claude builds one node at a time gets its nodes in the order they were added, not in the order of
cause and effect. `layout_network` arranges the whole drawing in one step, which matters when you open the saved file in
UnBBayes. The question:

> Use UnBBayes. Build a network for a house alarm, node by node: Mary calls, the alarm, John calls, a burglary, an
> earthquake. A burglary or an earthquake sets off the alarm, and the alarm makes John and Mary call. Then arrange it.

The calls (this step needs MCP 1.3.0 or later):

```text
[tool] new_network {"name": "House alarm"}
[tool] add_node {"name": "MaryCalls", "states": ["yes", "no"]}
[tool] add_node {"name": "Alarm", "states": ["on", "off"]}
[tool] add_node {"name": "JohnCalls", "states": ["yes", "no"]}
[tool] add_node {"name": "Burglary", "states": ["yes", "no"]}
[tool] add_node {"name": "Earthquake", "states": ["yes", "no"]}
[tool] add_edge {"from": "Burglary", "to": "Alarm"}
[tool] add_edge {"from": "Earthquake", "to": "Alarm"}
[tool] add_edge {"from": "Alarm", "to": "JohnCalls"}
[tool] add_edge {"from": "Alarm", "to": "MaryCalls"}
[tool] layout_network {}
```

`layout_network` answers "Arranged 5 nodes in 3 layers, causes above effects.": Burglary and Earthquake at the top, Alarm
below them, JohnCalls and MaryCalls at the bottom. Only the positions change, and `undo` puts every node back. A network
made in one call with `create_network` is already arranged this way.

!!! success "Checked by a test"
    `McpTutorialLayoutStepTest` runs the calls above, checks the three layers and the undo, in English and in
    Portuguese.

## 11. Learn from data

This step needs MCP 1.4.0 or later, with UnBBayes Learning, which its downloads include. So far you gave every number. With
a table of past cases, UnBBayes can learn them, and the arcs too. Download
[trains.csv](../assets/mcp-tutorial/learning/trains.csv) into your networks folder: 1,000 made-up mornings, one per line,
each saying if it snowed, if the train was late and if a meeting was missed. The question:

> Use UnBBayes. Learn a network from trains.csv. Snow comes first, then the train, then the meeting. I missed a meeting:
> how likely is it that it snowed?

The calls:

```text
[tool] new_network {"name": "Trains"}
[tool] load_data {"path": "trains.csv", "name": "trains"}
[tool] learn_network {"data": "trains", "order": ["Snow", "TrainLate", "MeetingMissed"], "name": "Trains"}
[tool] query {"targets": ["Snow"], "evidence": {"MeetingMissed": "yes"}}
```

`learn_network` finds two arcs, Snow → TrainLate → MeetingMissed, and `query` answers "P(Snow | MeetingMissed = yes) = no
0.484688, yes 0.515312". It snowed on 20% of the mornings, so a missed meeting makes snow much more likely: 52%.

- **You give the order.** Data shows that two things go together, not which one causes the other. `order` says what comes
  first, so no arc goes back in time. Without it, check the direction of every arc.
- **It takes at most 120 seconds** (`--learn-timeout-seconds`). If the search runs out of time, you get the best network it
  had found, and the answer says so (`stopped_early`).
- **The data stays on your computer, but the assistant sees the answers.** They list each column's name and values, not the
  rows. The first line of the file must name the columns.

### Keep your own network, and learn only its numbers

`fit_cpts` keeps the arcs and learns the tables. Its `prior_weight` says how many cases your current numbers are worth. Try
it with a wrong number: a 50% chance of snow, when the data says 20%.

```text
[tool] set_cpt {"node": "Snow", "probabilities": [0.5, 0.5], "source": "user"}
[tool] fit_cpts {"data": "trains", "prior_weight": 100}
[tool] get_cpt {"node": "Snow"}
[tool] undo {}
[tool] fit_cpts {"data": "trains", "prior_weight": 10000}
[tool] get_cpt {"node": "Snow"}
```

| `prior_weight` | P(Snow = yes) after `fit_cpts` |
|---|---|
| 0 (the default): the data decides | 0.2006 |
| 100: your number counts as 100 mornings | 0.2273 |
| 10,000: your number counts as 10,000 mornings | 0.4727 |

So a high weight on a wrong number makes the result worse: with 10,000, a thousand mornings barely move it. Leave it at 0
unless you trust the numbers you have, and then choose it by how many cases they rest on.

!!! success "Checked by a test"
    `LearningIT` runs the calls above with the published Learning plug-in and compares the numbers, in English and in
    Portuguese.

## 12. A number: is the oven faulty?

This step needs MCP 1.4.0 or later. So far every variable had states, such as yes and no. A temperature has a value. From this
version a node can be a [number](../user-guide/numeric-nodes.md) with a distribution. The question:

> Use UnBBayes. 5% of our ovens are faulty. A good oven is around 60 °C, give or take 5; a faulty one around 85, give or take 10. An
> alarm starts at 80. The thermometer says 75: how likely is it that the oven is faulty? And if all I know is that the alarm is on?

The calls:

```text
[tool] new_network {"name": "Oven"}
[tool] add_node {"name": "Faulty", "states": ["yes", "no"]}
[tool] add_node {"name": "Temperature", "states": ["low", "high"]}
[tool] add_node {"name": "Alarm", "states": ["on", "off"]}
[tool] add_edge {"from": "Faulty", "to": "Temperature"}
[tool] add_edge {"from": "Temperature", "to": "Alarm"}
[tool] set_cpt {"node": "Faulty", "probabilities": [0.05, 0.95], "source": "user"}
[tool] set_distribution {"node": "Temperature", "type": "Real", "unit": "°C", "distribution": "case { Faulty = yes -> normal(85, 10); else -> normal(60, 5) }"}
[tool] set_distribution {"node": "Alarm", "distribution": "case { Temperature >= 80 -> on; else -> off }"}
[tool] query {"targets": ["Faulty"], "evidence": {"Temperature": {"value": 75}}}
[tool] query {"targets": ["Faulty"], "evidence": {"Alarm": "on"}}
```

At 75 °C the oven is faulty with 58.96%, and with an alarm with 99.91%. Both answers say `"precision": "exact"`.

- **`type` makes the node a number.** Its two states, low and high, are replaced by 32 intervals that UnBBayes calculates with.
- **Alarm keeps its states,** and its table is calculated from the limit of 80. Nobody types a table with 32 rows.
- **A value or a range** is the evidence: `{"value": 75}` or `{"range": [70, 80]}`.
- **Some answers are approximate,** and say why. [Exact and approximate answers](../user-guide/numeric-nodes.md#exact-and-approximate-answers)
  explains when.

!!! success "Checked by a test"
    `McpTutorialNumberStepTest` runs the calls above and compares the numbers, in English and in Portuguese.

## Where to go next

- The [user guide](../user-guide/mcp.md): every group of tools with an example, the settings, the limits and
  what to do when something goes wrong.
- [Combine what an expert knows with a small table of data](mcp-expert-data.md): your arcs, with numbers from you and from
  the data, and how much data is enough.
- The [medical base-rate demo](../developer/mcp-demo-medical.md): the same idea with published numbers and a
  script that checks them.
- The [install page](../developer/mcp-server.md): HTTP mode for ChatGPT and claude.ai, other clients, and
  how the downloads are made.

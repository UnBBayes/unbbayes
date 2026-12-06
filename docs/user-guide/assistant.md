# The UnBBayes Assistant

!!! warning "Preview"
    The assistant is new and not in a release yet (issues #488 and #489). It needs a language
    model, either on your computer or from a cloud service, and its answers can be wrong.
    UnBBayes computes every number. If the assistant states a number that no UnBBayes tool
    produced, the panel flags it in red.

The assistant is a hands-on helper that sits beside the editor and works in your window. It
builds or fixes your network, fills in tables, and shows how evidence changes the
probabilities, one step at a time, explaining each step as it does it. Ask "If the X-ray is
abnormal, how likely is lung cancer? Show me." and it sets the evidence in your window,
propagates, and tells you what moved. General questions belong in your usual chat tool; this
one is for doing the work in UnBBayes.

- **Numbers come from UnBBayes.** To answer, it runs the same operations you would: queries,
  conditional probability tables, d-separation and expected utilities. Under each answer it
  lists what it ran.
- **It shows, not just tells.** To show the effect of evidence, it compiles the network, sets
  the evidence in your window and propagates, so you watch the bars move. A blue card says
  what it set, and **Clear** on the card puts the network back to its prior probabilities.
- **Changes happen in your network, and one click takes them back.** When you ask for a
  change, the assistant makes it right away. A card in the chat says what changed, in plain
  words ("Added node Fever", "Linked B → Fever"), and the changed nodes are selected in the
  graph. **Undo** on the card takes the change back (and **Redo** puts it back). The change is
  one step of the editor's own history, so **Edit > Undo** does the same. A card that removed
  something is red, so a deleted node is hard to miss.
- **Prefer to approve first?** Tick **Ask before changing my network** in **Settings**. The
  assistant then lists its changes, and nothing happens until you click **Apply**.
- **It cites the docs.** Answers about UnBBayes link to the pages of this site that it used.

## Open it

Click the sparkle button next to Help in the toolbar, or choose **Help > UnBBayes
Assistant...**. It opens as a panel on the right of the main window;
drag its edge to resize it. **Float** in its header moves it to a window of its own, and
**Dock** puts it back. UnBBayes remembers your choice.

The assistant works on whichever network window is selected when you send a message. It
handles Bayesian networks and influence diagrams for now. To change the network, it must be in
edit mode; if it's compiled, the assistant switches it back to edit mode first.

If no network is open, the assistant starts a new one when you send a message, so you can ask
it to build one with you. The note it shows has an **Open a file...** link if you meant to work
on a saved network.

## Set it up

The first time, pick the model service:

| Service | Cost | Where your network goes |
|---|---|---|
| **Ollama** on this computer | free | stays on this computer |
| **Google Gemini** | free key from Google AI Studio | Google |
| **GitHub Models** | free with a GitHub token, rate-limited | GitHub |
| **OpenAI**, **Anthropic** or another compatible service | your paid key | that service |

UnBBayes selects Ollama when it's running and has a model. To install one, run
`ollama pull qwen3.5:9b` in a terminal (about 7 GB; it runs on a 16 GB Mac). In our
[evaluation](../developer/assistant-evaluation.md) it showed results in the window and built
networks well, at about 10 seconds per task. If you have the memory for it,
nemotron-3.5-lightning:30b built networks a little better but takes two to three times as long.
If several models are installed, UnBBayes picks the first of nemotron-3.5-lightning:30b,
qwen3.5:9b, gpt-oss:20b, gemma4:12b, qwen3:8b and llama3.2. Without a model, Gemini is selected; click **Get a key**
to get a free one.

Your key is saved only on your computer, in `~/.unbbayes/assistant.properties`, and only you
can read that file. UnBBayes ships with no key and sends nothing until you send a message.

![Setting up the assistant](../assets/user-guide/assistant-setup-light.png#only-light)
![Setting up the assistant](../assets/user-guide/assistant-setup-dark.png#only-dark)

## Watch it in your window

Ask it to show you something, for example "If the X-ray is abnormal, how likely is lung cancer?
Show me." The assistant says what it's about to do, sets the evidence in your window and
propagates. The blue card lists the evidence it set; **Clear** removes it. Then it explains
what changed, with numbers from UnBBayes.

![The assistant set X = yes in the window and explains how lung cancer and tuberculosis moved](../assets/user-guide/assistant-walkthrough-light.png#only-light)
![The assistant set X = yes in the window and explains how lung cancer and tuberculosis moved](../assets/user-guide/assistant-walkthrough-dark.png#only-dark)

## Ask and change

In the example below, the assistant answered from two queries on `asia.net`, with a table,
then added a node when asked. The card lists the change, with **Undo**.

![A conversation about asia.net with a change and its Undo link](../assets/user-guide/assistant-chat-light.png#only-light)
![A conversation about asia.net with a change and its Undo link](../assets/user-guide/assistant-chat-dark.png#only-dark)

*These screenshots use scripted model replies, made by `AssistantScreenshots` in the tests.
The numbers in them come from a real UnBBayes query.*

## Build a network with it

Ask for a network to learn from, for example "Create a moderate network and teach me how to
build it." The assistant builds it in steps you can follow: the nodes, then the arrows, then the
tables. Before each step it explains why, and how you would do the same by hand. Each step has
its own card, so you can undo the arrows and keep the nodes. The numbers in the tables are
illustrative; change them in the table editor.

![The assistant docked on the right, after building a wet-grass network step by step](../assets/user-guide/assistant-docked-light.png#only-light)
![The assistant docked on the right, after building a wet-grass network step by step](../assets/user-guide/assistant-docked-dark.png#only-dark)

## Fill in a table with your numbers

For your own model, the assistant doesn't make up numbers: it asks you. Say "Help me fill in the
table of WetGrass" and it asks one plain question at a time, for example "Out of 100 days with
rain, on how many is the grass wet?". It writes each answer into the table at once, so you see
the row fill in, then asks about the next row.

A node with many parents has many rows: three yes/no causes already make eight. For a node with
three or more parents, the assistant offers a shortcut first:

- **Noisy-OR**: one number per cause, "out of 100 cases with only this cause, how many have the
  effect?", and one for none of them (the *leak*). UnBBayes works out every other row: the
  causes act independently, so two causes together make the effect more likely than either
  alone.
- **A usual row plus exceptions**: "usually 2 in 100; with a burglary, 95 in 100", and the
  assistant writes every row from that.

![The assistant offers noisy-OR for Fever's three causes, asks four questions, and fills in the table](../assets/user-guide/assistant-elicit-light.png#only-light)
![The assistant offers noisy-OR for Fever's three causes, asks four questions, and fills in the table](../assets/user-guide/assistant-elicit-dark.png#only-dark)

Either way, the numbers in the table are yours, and you can change any of them in the table
editor. For effects with more than two states, use the
[Noisy-MAX plug-in](../tutorials/noisy-max.md).

The message box grows as you type, up to ten lines. **Enter** sends; **Shift+Enter** adds a
line.

## Good to know

- The card's **Undo** takes back only its own change. If you edited the network after it,
  the card says so: use **Edit > Undo** to step back through your edits first.
- Answers can include tables, lists and headings.
- When it shows evidence, the assistant compiles your network and changes the evidence in
  your window; that's the point. When it only needs a number for itself, it queries a copy,
  which leaves your window alone.
- **New chat** forgets the conversation. **Settings** changes the service, model or key.
- Developers: the assistant's engine is GUI-free (`unbbayes.assistant`). It is built on the
  [action layer](../developer/action-layer.md), which the MCP server (in review) uses too.

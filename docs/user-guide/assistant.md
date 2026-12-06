# The UnBBayes Assistant

!!! warning "Preview"
    The assistant is new and not in a release yet (issues #488 and #489). It needs a language
    model, either on your computer or from a cloud service, and its answers can be wrong.
    UnBBayes computes every number. If the assistant states a number that no UnBBayes tool
    produced, the panel flags it in red.

The assistant is a tutor that sits beside the editor. Ask it about the network that's open
("How likely is lung cancer if the X-ray is abnormal?", "Why are these two nodes
independent?") or about UnBBayes itself ("How do I learn a network from data?").

- **Numbers come from UnBBayes.** To answer, it runs the same operations you would: queries,
  conditional probability tables, d-separation and expected utilities. Under each answer it
  lists what it ran.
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

Choose **Help > UnBBayes Assistant...**. It opens as a panel on the right of the main window;
drag its edge to resize it. **Float** in its header moves it to a window of its own, and
**Dock** puts it back. UnBBayes remembers your choice.

The assistant works on whichever network window is selected when you send a message. It
handles Bayesian networks and influence diagrams for now. To change the network, it must be in
edit mode, not compiled.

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
`ollama pull llama3.2` in a terminal. Without a model, Gemini is selected; click **Get a key**
to get a free one.

Your key is saved only on your computer, in `~/.unbbayes/assistant.properties`, and only you
can read that file. UnBBayes ships with no key and sends nothing until you send a message.

![Setting up the assistant](../assets/user-guide/assistant-setup-light.png#only-light)
![Setting up the assistant](../assets/user-guide/assistant-setup-dark.png#only-dark)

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

The message box grows as you type, up to ten lines. **Enter** sends; **Shift+Enter** adds a
line.

## Good to know

- The card's **Undo** takes back only its own change. If you edited the network after it,
  the card says so: use **Edit > Undo** to step back through your edits first.
- Answers can include tables, lists and headings.
- Queries run on a copy of the network. Asking a question never compiles, resets or clears
  the evidence in your window.
- **New chat** forgets the conversation. **Settings** changes the service, model or key.
- Developers: the assistant's engine is GUI-free (`unbbayes.assistant`). It is built on the
  [action layer](../developer/action-layer.md), which the MCP server (in review) uses too.

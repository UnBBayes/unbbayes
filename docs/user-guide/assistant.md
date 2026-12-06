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
- **You approve every change.** When it suggests adding a node, an arc or a table, it lists
  the changes, and nothing happens until you click **Apply**. The changes are then one step:
  **Edit > Undo** takes them all back. **Reject** leaves the network as it was.
- **It cites the docs.** Answers about UnBBayes link to the pages of this site that it used.

## Open it

Choose **Help > UnBBayes Assistant...**. The assistant works on whichever network window is
selected when you send a message. It handles Bayesian networks and influence diagrams for now.
To apply changes, the network must be in edit mode, not compiled.

The assistant is in development builds only for now: released versions don't show the menu item
yet. To try it in a release, start UnBBayes with `-Dunbbayes.assistant=true`.

## Set it up

The first time, pick the model service:

| Service | Cost | Where your network goes |
|---|---|---|
| **Ollama** on this computer | free | stays on this computer |
| **Google Gemini** | free key from Google AI Studio | Google |
| **OpenAI**, **Anthropic** or another compatible service | your paid key | that service |

UnBBayes selects Ollama when it's running and has a model. To install one, run
`ollama pull qwen3:8b` in a terminal (about 5 GB). On a recent Mac it answers in under a
minute or two; smaller models such as `llama3.2` answer faster but often misuse the tools. Without a model, Gemini is selected; click **Get a key**
to get a free one.

Your key is saved only on your computer, in `~/.unbbayes/assistant.properties`, and only you
can read that file. UnBBayes ships with no key and sends nothing until you send a message.

![Setting up the assistant](../assets/user-guide/assistant-setup-light.png#only-light)
![Setting up the assistant](../assets/user-guide/assistant-setup-dark.png#only-dark)

## Ask and apply

In the example below, the assistant answered from a query on `asia.net`, then proposed a new
node. The network doesn't change until **Apply**.

![A conversation about asia.net with a proposed change](../assets/user-guide/assistant-chat-light.png#only-light)
![A conversation about asia.net with a proposed change](../assets/user-guide/assistant-chat-dark.png#only-dark)

*These screenshots use scripted model replies, made by `AssistantScreenshots` in the tests.
The numbers in them come from a real UnBBayes query.*

## Good to know

- Queries run on a copy of the network. Asking a question never compiles, resets or clears
  the evidence in your window.
- **New chat** forgets the conversation. **Settings** changes the service, model or key.
- Developers: the assistant's engine is GUI-free (`unbbayes.assistant`). It is built on the
  [action layer](../developer/action-layer.md), which the MCP server (in review) uses too.

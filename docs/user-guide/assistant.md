# The UnBBayes Assistant

!!! warning "Preview"
    The assistant is new: it is in development builds and alpha releases, not in final releases
    yet (issues #488, #489 and #918). It needs a language model, either on your computer or
    from a cloud service, and its answers can be wrong. UnBBayes calculates the probabilities,
    from the numbers in the network's tables. In a table that the assistant fills in, they are
    its own estimates. If the assistant states a number that no UnBBayes tool produced, the
    panel flags it in red.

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
- **Slow on a local model?** In **Settings**, set **Model thinking** to **Off (fastest)**. Models
  that think before answering, such as qwen3 on Ollama, then answer much sooner (qwen3:8b: about
  1 s instead of 14 s per answer), but they get harder questions, such as d-separation, wrong
  more often. **Model's default** leaves it to the model. Not every service accepts every level.
- **It cites the docs.** Answers about UnBBayes link to the pages of this site that it used.

New to it? The tutorial [Build and learn with the assistant](../tutorials/assistant.md) walks
through each of these in twenty minutes.

## Open it

Click the sparkle button next to Help in the toolbar, or choose **Help > UnBBayes
Assistant...**. It opens as a panel on the right of the main window;
drag its edge to resize it. **Float** in its header moves it to a window of its own, and
**Dock** puts it back. UnBBayes remembers your choice.

The assistant works on whichever network window is selected when you send a message. It
handles Bayesian networks and influence diagrams for now. To change the network, it must be in
edit mode; if it's compiled, the assistant switches it back to edit mode first.

A new conversation offers three suggested questions as buttons above the message box, such as
**Show me how evidence changes the probabilities in this network.** Click one to send it, or
press **Tab** to reach it and **Space** to send it. Screen readers such as VoiceOver read them as
buttons. They go away once you send a message, and **New chat** brings them back.

If no network is open, the assistant starts a new one when you send a message, so you can ask
it to build one with you. The note it shows has an **Open a file...** link if you meant to work
on a saved network.

The assistant is in development builds and in alpha and beta releases (such as 4.46.66-alpha1) for now:
final releases and release candidates don't show it yet. To try it in one of those, start UnBBayes
with `-Dunbbayes.assistant=true`.

## Set it up

The first time, pick the model service:

| Service | Cost | Where your network goes |
|---|---|---|
| **Ollama** on this computer | free | stays on this computer |
| **Ollama** on another computer, by its address | free | that computer |
| **Google Gemini** | your own key: free tier or paid; in the European Economic Area, Switzerland and the United Kingdom, a paid key | Google |
| **OpenAI**, **Anthropic** or another compatible service | your paid key | that service |

Ollama can also use a model on another computer, or one of its cloud models. Then your network and questions go
there, and the set-up says where.

UnBBayes selects Ollama when it's running and has a model. To install one, run
`ollama pull qwen3.5:9b` in a terminal (about 7 GB to download). [How much memory a
model takes](#how-much-memory-a-model-takes) has the numbers. In our
[evaluation](../developer/assistant-evaluation.md) it showed results in the window and built
networks well, at about 10 seconds per task. If you have the memory for it,
nemotron-3.5-lightning:30b built networks a little better but takes two to three times as long.
If several models are installed, UnBBayes picks the first of nemotron-3.5-lightning:30b,
qwen3.5:9b, gpt-oss:20b, gemma4:12b and qwen3:8b. It never picks llama3.2, which is too small to
build networks. Without a model, no service is selected: pick one yourself. UnBBayes never chooses a cloud service for you.

The assistant asks Ollama for a context of 32,768 tokens, the amount of text the model can read at once, so there
is nothing to set. If you set a larger one in Ollama, it keeps yours. Two messages can still come up:

- **Ollama read only part of the request.** The conversation outgrew the context, or your version of Ollama is too
  old to be asked. Set the context length the message gives in Ollama's settings, or start a new conversation.
- **The model is too large for this computer.** It didn't fit in memory, or it was too slow because of that. Close other programs, or choose a smaller model.

### How much memory a model takes

After one question, on our test Mac, which has 128 GB:

| Model in Ollama | Memory |
|---|---|
| nemotron-3.5-lightning:30b | 20 GB |
| qwen3.5:9b | 8 GB |
| gpt-oss:20b | 13 GB |
| gemma4:12b | 9 GB |
| qwen3:8b | 9 GB |

While it loads and reads the first question, nemotron-3.5-lightning:30b took up to 39 GB for a moment.

A long conversation takes more. With qwen3.5:9b it was up to 16 GB in the first 30 requests, and up to 18 GB when the
conversation filled the context, after 44. A new conversation starts small again. We haven't tried any of these models on
a computer with less memory. If yours has 16 GB, click **New chat** for each new network, and choose a smaller model if
the computer gets slow.

When a conversation ends, or you close UnBBayes, it has Ollama unload the model, which frees that memory. The next
conversation then starts about 6 seconds later on that Mac. UnBBayes unloads only a model that it loaded itself, on this
computer, and leaves it alone if it sees that another program has used it too. Any other model stays until Ollama unloads it, by default after
five minutes without use.

### Your key

Your key is saved only on your computer, in `~/.unbbayes/assistant.properties`, and only you
can read that file. UnBBayes ships with no key and sends nothing until you send a message.
[Use a hosted model](assistant-hosted.md) shows how to get a Gemini key, what is sent, and the limits. On the free
tier, Google may use what you send, and the answers, to improve its products, and people may read them, so don't use it
with a network that has private data.

![Setting up the assistant](../assets/user-guide/assistant-setup-light.png#only-light)
![Setting up the assistant](../assets/user-guide/assistant-setup-dark.png#only-dark)

## Watch it in your window

Ask it to show you something, for example "If the X-ray is abnormal, how likely is lung cancer?
Show me." The assistant says what it's about to do, sets the evidence in your window and
propagates. The blue card lists the evidence it set; **Clear** removes it. Then it explains
what changed, with numbers from UnBBayes.

![The assistant set X = yes in the window and explains how lung cancer and tuberculosis moved](../assets/user-guide/assistant-walkthrough-light.png#only-light)
![The assistant set X = yes in the window and explains how lung cancer and tuberculosis moved](../assets/user-guide/assistant-walkthrough-dark.png#only-dark)

## Ask why

After a walkthrough, ask why, for example "Why did lung cancer go up so much?" The assistant
asks UnBBayes what each finding did: the probability with all the evidence, without that one
finding, and the difference. It names the finding that moved it most and the path it acts
along, such as X <- E <- L (an abnormal X-ray points to "tuberculosis or cancer", and through
it to cancer). The nodes on that path are selected in your window. Your evidence stays as it was.

![The assistant explains that the X-ray moved lung cancer most, along X <- E <- L, selected on the canvas](../assets/user-guide/assistant-explain-light.png#only-light)
![The assistant explains that the X-ray moved lung cancer most, along X <- E <- L, selected on the canvas](../assets/user-guide/assistant-explain-dark.png#only-dark)

## Ask and change

In the example below, the assistant answered from two queries on `asia.net`, with a table,
then added a node when asked. The card lists the change, with **Undo**.

![A conversation about asia.net with a change and its Undo link](../assets/user-guide/assistant-chat-light.png#only-light)
![A conversation about asia.net with a change and its Undo link](../assets/user-guide/assistant-chat-dark.png#only-dark)

*These screenshots use scripted model replies, made by `AssistantScreenshots` in the tests.
The numbers in them come from a real UnBBayes query.*

## Check your network and fix it

Ask "Check my network and fix it." The assistant runs a check that changes nothing and lists
what it found: tables of nodes with parents that were never filled in or are the same in every
row, rows that don't sum to 1, states without real names (such as "State 0"), nodes with no
arcs, tables too large to fill in by hand, and whether the network compiles. It explains each
problem in plain words, then fixes them in your window one at a time, each with its own
**Undo** card. When a fix needs numbers, such as a table nobody filled in, it asks you for them.

## Build a network with it

Ask for a network, for example "Build me a network for why the grass is wet: rain or the
sprinkler." The assistant adds the nodes and the arrows, fills in every table with its own
estimates, and shows the result in the window, compiled, with the bars. Then it tells you what
it did, usually with a list headed **What I filled in**, with each table in words; a **Try it**
line with one thing to click; and one question, whether to change any numbers, add a node, or
go through the tables step by step. The network records them as the assistant's estimates
(source *llm*); change any of them in the table editor or by asking.

**Look at each table before you use the network.** The numbers are always the assistant's own
estimates, even when it doesn't say so. Read them in the network, not in the answer. A model
can fill in numbers that make no sense, and the network still compiles. Click **Return to edit
mode**, then the node. In the wet-grass network, the grass has to be at least as likely to be
wet with rain and the sprinkler as with only one of them. If it isn't, type the right numbers
in the table yourself. Asked to change one row, the assistant sometimes changes other tables too.

A small model sometimes stops before every table is filled in. The assistant then sends it back to
finish, up to five times, and arranges and compiles the network itself if only that is left. If the
network still isn't ready, the answer ends with the nodes that need a table: ask for those, or fill
them in yourself. This applies when you leave the numbers to it. If your request mentions numbers or
tables, for example "I'll give you the numbers" or "don't invent any", or asks to be taught, its
questions come to you.

![The assistant docked on the right, after building a wet-grass network: the window is compiled and shows the bars, and the answer lists the estimates it filled in](../assets/user-guide/assistant-build-light.png#only-light)
![The assistant docked on the right, after building a wet-grass network: the window is compiled and shows the bars, and the answer lists the estimates it filled in](../assets/user-guide/assistant-build-dark.png#only-dark)

To learn how to build one, say so: "Create a moderate network and teach me how to build it, step
by step," or turn on **Step by step** under the message box. Then the assistant builds it in
steps you can follow: the nodes, then the arrows, then the tables. Before each step it explains
why, and how you would do the same by hand. Each step has its own card, so you can undo the arrows
and keep the nodes. The numbers in the tables are your call: it asks about one table at a time,
with its suggestion ("Rain given Cloudy: I'd suggest 80% yes if Cloudy, 20% if not. Use these, or
tell me yours?"), and writes them only once you agree.

![The assistant docked on the right, after building a wet-grass network step by step and filling the tables you agreed to](../assets/user-guide/assistant-docked-light.png#only-light)
![The assistant docked on the right, after building a wet-grass network step by step and filling the tables you agreed to](../assets/user-guide/assistant-docked-dark.png#only-dark)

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

## Go at your own speed

The assistant's text appears as it writes it, in grey until the reply is complete; then the
panel checks its numbers and shows it in full.

**Step by step**, under the message box, makes the assistant pause after each change it makes
and each result it shows in your window. Look at the window, read the explanation, then click
**Next** to go on. You can also type a question instead: the assistant answers it and carries
on from there. UnBBayes remembers the box; it's off at first.

![The assistant added a Fever node and paused; the Next button waits](../assets/user-guide/assistant-step-by-step-light.png#only-light)
![The assistant added a Fever node and paused; the Next button waits](../assets/user-guide/assistant-step-by-step-dark.png#only-dark)

While the assistant works, the send button becomes **Stop** (a square). It stops after the
step that is running: the changes made so far stay, each with its **Undo**, and the panel says
it stopped. A reply still being written is dropped. Your next message tells the assistant it
was stopped, so it doesn't pick the work back up unless you ask.

![While the assistant writes its next step, the send button is the Stop button](../assets/user-guide/assistant-stop-light.png#only-light)
![While the assistant writes its next step, the send button is the Stop button](../assets/user-guide/assistant-stop-dark.png#only-dark)

## Learn with a lesson

**Lessons**, at the top of the panel, lists short lessons built from the tutorials:

- **Your first network**: open chest-clinic, compile it, enter evidence, and watch one
  explanation explain another away.
- **Build it yourself**: a two-node network by hand, from nodes to a question.
- **Big tables with noisy-OR**: fill an 8-row table from four numbers.
- **Meet the assistant**: what the assistant does in your window.

Click one to start. The lesson opens the network it needs (a copy of an example, or a new
network) and posts its first step. The copy has no file yet: **File > Save** asks where to put
it. The lesson bar, above the message box, shows where you are:

- **Check** looks at your network and window. If the step is done, the next one appears; if
  not, it says what is still missing, for example "The network isn't compiled yet."
  Steps that only ask you to look have **Next** instead.
- **Hint** gives a nudge for the step.
- **End** stops the lesson. The network and the conversation stay.

Ask the assistant anything along the way: it knows which step you are on, explains why it
matters, and gives a hint before doing it for you. It does the step with its tools only if you
ask. It never decides whether a step is done: **Check** does, in code, so a lesson goes the
same with any model, or with none.

![A lesson: step 2 asks to compile; Check says the network isn't compiled yet, and the hint
follows](../assets/user-guide/assistant-lesson-light.png#only-light)
![A lesson: step 2 asks to compile; Check says the network isn't compiled yet, and the hint
follows](../assets/user-guide/assistant-lesson-dark.png#only-dark)

## Save and share a conversation

When an answer goes wrong, or you'd like the team to see how a conversation went, save it:
click the save icon at the top of the panel, or right-click the conversation and choose
**Save conversation...**.

![The Save conversation dialog: what it saves, a box for each optional part, the folder, and Save and Cancel](../assets/user-guide/assistant-save-dialog-light.png#only-light)
![The Save conversation dialog: what it saves, a box for each optional part, the folder, and Save and Cancel](../assets/user-guide/assistant-save-dialog-dark.png#only-dark)

It writes two files side by side, named after the date and time:

- a **Markdown** file (`.md`) to read: each message, each answer, and each tool call the
  assistant made, with its arguments and its result or error;
- a **JSON** file (`.json`) with the same, plus the times, for tools.

Both also say which model and service answered, the settings that change how the assistant
works (asking before changes, step by step, thinking), and the UnBBayes version. Before saving,
choose what else goes in:

- **The network before and after**, as text in the files and as two `.net` files that open in
  UnBBayes. On by default.
- **The help pages each answer used.** On by default.
- **The assistant's instructions to the model.** Off by default: they are long and the same
  for everyone.

Save is off while an answer is being written: wait for it to finish, or click Stop.

The files go to `~/.unbbayes/conversations` unless you pick another folder. When they're saved,
the assistant says how many files it wrote and where.

![The Conversation saved message: how many files, the folder, and Open folder, Report to the team and Close](../assets/user-guide/assistant-saved-light.png#only-light)
![The Conversation saved message: how many files, the folder, and Open folder, Report to the team and Close](../assets/user-guide/assistant-saved-dark.png#only-dark)

**Open folder** shows the files. **Report to the team...** opens the folder too, then a new
GitHub issue in your browser, with the model and the file names filled in. Write what happened,
then drag the files from the folder into the issue. The folder starts with a dot, so Finder and
the browser's file picker hide it: opening it is the easy way to reach the files. If it can't
be opened, the assistant shows its full path, with a **Copy path** button.

**Privacy.** Nothing is sent by itself: saving is always your choice, and so is sharing. Your
API key, any key or token in your environment, and your home folder's path (written as `~`)
are never in the files. They can contain your network and your questions, so read them before
you share.

## Known limits

- Asked for a new network while one is open ("open a new network", "start over with a different
  one"), the assistant opens an empty network in a new window and builds there; the network that
  was open stays as it was, with its undo history. Version 4.46.66-alpha1 couldn't do this: it
  could edit the open network instead, so in alpha 1 open one with **File > New... > BN** (or the
  panel's **New network** link) first. Each change can be undone from its card
  ([#1274](https://github.com/UnBBayes/unbbayes/issues/1274)).

## Good to know

- The card's **Undo** takes back only its own change. If you edited the network after it,
  the card says so: use **Edit > Undo** to step back through your edits first.
- Cards from an earlier conversation, for example before you switched to another network or changed the settings, no
  longer have **Undo** or **Clear**, and say so. In that network's own window, **Edit > Undo** takes back its last
  change, and **Reset beliefs** clears its evidence.
- Answers can include tables, lists and headings.
- When it shows evidence, the assistant compiles your network and changes the evidence in
  your window; that's the point. When it only needs a number for itself, it queries a copy,
  which leaves your window alone.
- **New chat** forgets the conversation. **Settings** changes the service, model or key.
- Developers: the assistant's engine is GUI-free (`unbbayes.assistant`). It is built on the
  [action layer](../developer/action-layer.md), which the MCP server (in review) uses too.

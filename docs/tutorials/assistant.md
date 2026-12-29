# Build and learn with the assistant

The UnBBayes Assistant is a helper beside the editor that works in your window: it shows how
evidence moves the probabilities, explains why, builds or fixes a network with you, runs
lessons, and saves the conversation. This tutorial takes you through each of those on the chest-clinic example and a small
network of your own. It takes about twenty minutes. The [user guide](../user-guide/assistant.md)
describes every part of the panel.

*Em português: [Construir e aprender com o assistente](../pt/tutorial-assistente.md).*

!!! warning "Preview"
    The assistant is new: it is in development, alpha and beta builds. It needs a language model,
    and the model's words can be wrong. UnBBayes calculates the probabilities, from the numbers in
    the network's tables. In a table that the assistant fills in, they are its own estimates. The
    panel flags in red any number in a reply that no UnBBayes tool produced. The screenshots use
    scripted model replies; their numbers come from real UnBBayes queries. The lessons in step 6
    are checked by a test, `LessonTest`, which replays each one.

Before you start, [install and run UnBBayes](../get-started/install.md). Knowing
[Your first Bayesian network](../get-started/first-network.md) helps but isn't needed: lesson 1
in step 6 is that tutorial.

## 1. Set up a model

1. Click the sparkle button next to Help in the toolbar (or **Help > UnBBayes Assistant...**).
   The panel opens on the right. Development, alpha and beta builds always show the button. In a
   final release, [turn the assistant on](../user-guide/assistant.md#open-it) first.
2. Pick a service. The free, private choice is **Ollama** on your computer: install it from
   [ollama.com](https://ollama.com), then run, in a terminal:

    ```bash
    ollama pull qwen3.5:9b
    ```

    It is about 7 GB to download, and takes about 8 GB of memory after one question:
    [How much memory a model takes](../user-guide/assistant.md#how-much-memory-a-model-takes). UnBBayes selects Ollama by itself when it is
    running with a model. Without one, pick a hosted service and use your own key:
    [Use a hosted model](../user-guide/assistant-hosted.md) says how, and what is sent. With **Google Gemini**, read the
    two notes on the screen first.
3. Click **Save and start**. Your key, if any, stays in `~/.unbbayes/assistant.properties`.

![Setting up the assistant: the service, the model and the key](../assets/user-guide/assistant-setup-light.png#only-light)
![Setting up the assistant: the service, the model and the key](../assets/user-guide/assistant-setup-dark.png#only-dark)

## 2. Watch evidence move the probabilities

1. Choose **File > Open...** and open `examples/bn/net/asia.net` (chest clinic).
2. Ask: *If the X-ray is abnormal, how likely is lung cancer? Show me.*

The assistant compiles the network, sets **X = yes** in your window, and propagates, so you see
the bars move. The blue card lists the evidence it set; **Clear** puts the network back. Under
the reply, it lists what it ran.

![The assistant set X = yes in the window and explains how lung cancer and tuberculosis moved](../assets/user-guide/assistant-walkthrough-light.png#only-light)
![The assistant set X = yes in the window and explains how lung cancer and tuberculosis moved](../assets/user-guide/assistant-walkthrough-dark.png#only-dark)

## 3. Ask why

1. Ask: *Show me a smoker with an abnormal X-ray and dyspnoea. How likely is lung cancer?*
2. Then ask: *Why did it go up so much?*

The assistant asks UnBBayes what each finding did: the probability with all the evidence,
without that one finding, and the difference. It names the finding that moved lung cancer most,
the X-ray, and the path it acts along, X <- E <- L, which it selects in your window.

![The assistant explains that the X-ray moved lung cancer most, along X <- E <- L](../assets/user-guide/assistant-explain-light.png#only-light)
![The assistant explains that the X-ray moved lung cancer most, along X <- E <- L](../assets/user-guide/assistant-explain-dark.png#only-dark)

## 4. Build a network with it

1. Start an empty network with the first toolbar button, or close the others: with no
   network open, the assistant starts one. If a network is already open and you ask for a new
   one, the assistant opens it in a new window and leaves the open one as it was.
2. For a quick start, ask: *Build me a network for why the grass is wet: rain or the sprinkler.*

    The assistant adds the nodes and the arrows, puts causes above their effects, fills in every
    table with its own estimates, and compiles, so you see the bars. The numbers are always its own
    estimates, not data, even when it doesn't say so. Read them in the network, not in the answer.
    Change any of them in its table, or ask, for example *Rain is more like 30%*, and look at the tables
    again.

3. Look at the table of the wet grass before you use the network. Click **Return to edit mode**, then
   the wet grass's node: its table is above the network. With rain **and** the sprinkler, the grass has to
   be at least as likely to be wet as with only one of them.

    Models sometimes get this wrong, small ones above all. If yours did, type
    the right numbers in the table yourself. Asked to change one row, the assistant sometimes changes
    other tables too.

A small local model sometimes stops before the network is finished. If yours does, build a small one by
hand with the lesson **Build it yourself** (step 6), or try a larger model.

![The assistant built the wet-grass network, filled in its estimates and compiled it](../assets/user-guide/assistant-build-light.png#only-light)
![The assistant built the wet-grass network, filled in its estimates and compiled it](../assets/user-guide/assistant-build-dark.png#only-dark)

To learn how it's done, start another empty network and ask instead: *Build a network about rain, a
sprinkler and wet grass, and teach me as you go.*

This time the assistant adds the nodes, then the arrows, explaining each step and how you would do it by
hand. Each change has its own card with **Undo**. It asks before it writes any table: it
shows **suggested numbers, not set yet**, says where they come from, and asks you. Answer
*Yes, use those*, or give your own, for example *Rain is more like 30%*. Only then does it write
them and show the result in your window.

![The assistant suggested the tables, asked, and filled them in after "Yes, use those."](../assets/user-guide/assistant-docked-light.png#only-light)
![The assistant suggested the tables, asked, and filled them in after "Yes, use those."](../assets/user-guide/assistant-docked-dark.png#only-dark)

For a node with three or more causes, it offers **noisy-OR**: one number per cause instead of a
row per combination.

![The assistant offers noisy-OR for Fever's three causes, asks four questions, and fills in the table](../assets/user-guide/assistant-elicit-light.png#only-light)
![The assistant offers noisy-OR for Fever's three causes, asks four questions, and fills in the table](../assets/user-guide/assistant-elicit-dark.png#only-dark)

## 5. Check, fix, and go step by step

1. Ask: *Check my network and fix it.* The assistant runs a check that changes nothing, lists
   what it found (tables never filled in, rows that don't add up to 1, unnamed states, nodes
   with no arrows), explains each in plain words, and fixes them one at a time, asking you for
   any numbers.
2. Tick **Step by step** under the message box and ask for a change, for example *Add fever as a
   symptom of bronchitis*. The assistant pauses after each change: look, then click **Next**,
   or type a question. While it works, the send button is **Stop**.

![Step by step: the assistant added Fever and paused; Next waits](../assets/user-guide/assistant-step-by-step-light.png#only-light)
![Step by step: the assistant added Fever and paused; Next waits](../assets/user-guide/assistant-step-by-step-dark.png#only-dark)

## 6. Take a lesson

1. Click **Lessons** at the top of the panel and pick one:
    - **Your first network**: chest clinic, compile, evidence, explaining away.
    - **Build it yourself**: two nodes by hand, from nodes to a question.
    - **Big tables with noisy-OR**: an 8-row table from four numbers.
    - **Meet the assistant**: steps 2, 3 and 5 of this tutorial, as a lesson.
2. Do the step it shows, then click **Check** in the lesson bar. If something is missing, it
   says what, for example *The network isn't compiled yet.* **Hint** gives a nudge; **End**
   stops the lesson and keeps your network.
3. Ask the assistant anything on the way. It knows which step you are on and hints before doing
   it for you. **Check** decides when a step is done, in code, so a lesson works the same with
   any model.

![A lesson: step 2 asks to compile; Check says the network isn't compiled yet](../assets/user-guide/assistant-lesson-light.png#only-light)
![A lesson: step 2 asks to compile; Check says the network isn't compiled yet](../assets/user-guide/assistant-lesson-dark.png#only-dark)

## 7. Save and share a conversation

1. Click the save icon at the top of the panel.
2. Keep the ticked boxes: the network before and after, and the help pages each answer used. Click
   **Save**.
3. Click **Open folder**. The conversation is there as a Markdown file to read and a JSON file for
   tools, with the network before and after as two `.net` files.

![The Save conversation dialog: what it saves, a box for each optional part, and the folder](../assets/user-guide/assistant-save-dialog-light.png#only-light)
![The Save conversation dialog: what it saves, a box for each optional part, and the folder](../assets/user-guide/assistant-save-dialog-dark.png#only-dark)

Nothing is sent. To tell the team about a problem, click **Report to the team...**: a new GitHub
issue opens in your browser, and you attach the files yourself. Your API key and your home
folder's path aren't in them, but your network and questions are, so read them first.

## What next

- The [user guide](../user-guide/assistant.md) covers the settings, approving changes before
  they happen, and what to do when a reply goes wrong.
- [How we measure the assistant](../developer/assistant-evaluation.md): graded tasks, run on
  each model, with the latest results.

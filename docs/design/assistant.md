# The Assistant in the window: UX spec

**Status:** In review; the direction was approved by Rommel on 2026-12-23. Two independent design reviews were answered on 2026-12-24, the second one on learning from data — **Issues:** #1768 (this design), #1070 and #1071 (learning from data), #1074 (suggested arcs), #1076 (the web panel) — **Updated:** 2026-12-24 — **Owner:** Org · Product designer

**Context.** The Assistant works in the user's own window: it builds networks, fills in tables, fixes problems and sets
evidence. Today people follow that work in the chat, card by card, while the network beside it only selects the nodes that changed.

**Goal.** Someone who asks for a change sees it on the network, knows which numbers the Assistant chose, and can take
back any part of it without losing their own work.

**In short**

- **A line above the network** says what the Assistant is doing or did, with **Stop** or **Undo** beside it. We call it the strip.
- **A small star marks each node it changed.** *Look at each* goes from one to the next.
- **≈ marks a number that the Assistant chose.** It stays until the person types their own or clicks *Use these numbers*.
- **Undo takes back only the Assistant's change.** When later work depends on it, it says what else goes, and asks.
- **The user's evidence never disappears without a word.**
- **Learning from data comes first,** in UnBBayes 4.x: the person chooses the file, sees what an online model would get, and says what they already know.
- **The rest needs the windows of Core 5.0** ([Core 5.0 windows](core-5.md)) and comes with Core 5.1.

## What Rommel decided

"yes to all" (2026-12-23, [#1768](https://github.com/UnBBayes/unbbayes/issues/1768)):

1. **Direction:** this design is the direction for the Assistant.
2. **When:** Core 5.1, so it doesn't delay 5.0.
3. **The set-up downloads the free model,** after a click that says how large it is.
4. **Undo may take back both,** the Assistant's change and a later one, when one depends on the other. The independent review asked
   for less when it is possible: so two changes that don't depend on each other are never undone together.

"yes" (2026-12-24, [#1071](https://github.com/UnBBayes/unbbayes/issues/1071#issuecomment-8025820627)): *Learn from your data* is the Assistant's next release after beta 1.
With an online model, the screen says what leaves the computer before anything is sent, and only the user chooses the file.

## Rules for every page

- **The strip acts on the latest change.** Its card in the chat has only *Show*. Older cards keep their own *Undo*. For a proposal it is the other way round: the buttons are in the card, and the strip has *Show*.
- **Hide marks** only takes the stars and the strip off the screen. It never accepts a number. The marks are never saved in the file. They also go when the tab closes, and when a new answer brings its own. A node that the person edits loses its mark.
- **≈ and =** stand in the cells of a table: ≈ is a number that the Assistant chose, = is one calculated from the person's own numbers. Numbers from data have neither, because the table names the file.
- **It always asks before it deletes something or replaces a number that the person typed,** whatever the menu under the message box says.
- **Evidence:** the Assistant adds and takes back only its own. When an edit removes the node or the state it belongs to, the strip names what was dropped, and *Undo* brings it back.
- **While it works** the person can look, move and zoom. To edit, they stop it first; the tools say so.
- **Every percentage** follows Core's rule for beliefs, in the chat too.

**Room.** The Assistant is a column of the window, outside the tabs: 348 px, resizable. The network always keeps 640 px:

| Width of the window | What happens |
|---|---|
| 1524 px or more | List, network, details and Assistant stand side by side |
| Below 1524 px | The details open over the network, with the button **Details** |
| Below 1240 px | The list opens the same way, with **List** |
| Below 988 px | The Assistant goes below the network |

![A wide window: all four side by side](../assets/design/assistant/light/29-wide.png#only-light)
![A wide window: all four side by side](../assets/design/assistant/dark/29-wide.png#only-dark)

![A window of 1280 px: Details opens over the network](../assets/design/assistant/light/28-1280.png#only-light)
![A window of 1280 px: Details opens over the network](../assets/design/assistant/dark/28-1280.png#only-dark)

![A small window: the Assistant below the network](../assets/design/assistant/light/16-small.png#only-light)
![A small window: the Assistant below the network](../assets/design/assistant/dark/16-small.png#only-dark)

In a small window the canvas scrolls to the node that changed, and the last change keeps its *Undo* in view.

## Open the Assistant

![The Assistant beside a network](../assets/design/assistant/light/01-open.png#only-light)
![The Assistant beside a network](../assets/design/assistant/dark/01-open.png#only-dark)

- The tool **Assistant** opens and closes the column. It has a name, not only a star.
- The suggestions fit what is open: a network, a data file, or nothing. A click fills the message box and sends it.
- One sentence is always there: *UnBBayes calculates the results. When I choose a number for a table, I mark it ≈.*
- Under the message box, a menu says how it changes the network: **Changes my network at once**, **One step at a time**, or **Asks me before it changes anything**. A tick, **Ask me for every number**, goes with any of the three.

## Build and change a network

### While it builds

![While it builds: the strip says which part is being done](../assets/design/assistant/light/02-working.png#only-light)
![While it builds: the strip says which part is being done](../assets/design/assistant/dark/02-working.png#only-dark)

- The plan is in plain words, ticked as it goes. The names of the tools are under *Details*.
- **Stop** is only in the strip. Esc does the same. The next message can already be written.

### When it is done

![When it is done: one line for all the changes, and the numbers it chose](../assets/design/assistant/light/03-built.png#only-light)
![When it is done: one line for all the changes, and the numbers it chose](../assets/design/assistant/dark/03-built.png#only-dark)

- The answer lists the numbers that the Assistant chose *before* it says a result: *With my example numbers, …*
- **Use these numbers** makes them the person's own, and the ≈ goes. Typing another number does the same for that cell.

### Look at each change

![One change at a time, with the table it filled in](../assets/design/assistant/light/04-changes.png#only-light)
![One change at a time, with the table it filled in](../assets/design/assistant/dark/04-changes.png#only-dark)

- **‹** and **›** go through the changes, and the network and the table show where they are.
- **Undo this one** leaves the others. On a node, it also takes the arcs and the table that the Assistant gave it, and says so.

### Fill in a table together

![A table filled in from the person's answers](../assets/design/assistant/light/05-table.png#only-light)
![A table filled in from the person's answers](../assets/design/assistant/dark/05-table.png#only-dark)

It asks a few questions instead of one for each cell. The table opens in its usual place, and = marks what was calculated from the answers.

### When it asks first

![A proposal, drawn on the network with dashes](../assets/design/assistant/light/08-ask-first.png#only-light)
![A proposal, drawn on the network with dashes](../assets/design/assistant/dark/08-ask-first.png#only-dark)

The proposal has a dashed outline and **+**. A part can be unticked. The message box stays on, so the person can answer in words.

### Undo something from before

![An older change, with later work that depends on it](../assets/design/assistant/light/15-older-undo.png#only-light)
![An older change, with later work that depends on it](../assets/design/assistant/dark/15-older-undo.png#only-dark)

- **Nothing depends on it:** the Assistant's change goes, and the line says *Undone. What you changed later stays.*
- **Something depends on it:** a card lists what goes too, and the button has the number: **Undo all 3**.
- **Redo** brings everything back, in both cases.
- A later edit *depends on* a change when it uses a node, a state, an arc or a table that the change made. An arc from a new node does. Moving another node doesn't.

### When you stop it

![Stopped halfway: what is done stays](../assets/design/assistant/light/24-stopped.png#only-light)
![Stopped halfway: what is done stays](../assets/design/assistant/dark/24-stopped.png#only-dark)

What is finished stays. **Go on** does the rest, and **Undo all** takes back what was done. A step that failed looks the same, with the reason.

## Evidence and explanations

![Evidence that the Assistant set](../assets/design/assistant/light/06-evidence.png#only-light)
![Evidence that the Assistant set](../assets/design/assistant/dark/06-evidence.png#only-dark)

The observation is on the network like any other, with a star. **Undo** takes back only this one, and puts back what it replaced.

![Why a belief changed: the path has numbered steps](../assets/design/assistant/light/07-why.png#only-light)
![Why a belief changed: the path has numbered steps](../assets/design/assistant/dark/07-why.png#only-dark)

- The path has thick arcs with numbered steps, and the rest of the network is pale. The numbers are the same as in the answer.
- **Hide** ends the explanation and brings back the strip that was there.

## Check a network

![Four things to fix, marked on the nodes](../assets/design/assistant/light/09-check.png#only-light)
![Four things to fix, marked on the nodes](../assets/design/assistant/dark/09-check.png#only-dark)

- Each problem has a mark on its node, and its own fix.
- One card covers all: *Shall I fix these 4?* It says what it will ask for, and that it removes nothing.

## Set it up

![Where should the model run?](../assets/design/assistant/light/10-setup.png#only-light)
![Where should the model run?](../assets/design/assistant/dark/10-setup.png#only-dark)

- Each card says what it costs, and what is sent to whom. Google's warning about free keys is on its card.
- **Start** is off until everything is there, and the words beside it say what is missing. **Not now** and **×** always work.
- **The model's memory:** *It uses 8 GB of memory, and much more in a long conversation.* That was measured on one Mac with 128 GB: 8 GB after one question, 27 to 29 GB after ten networks ([#3154](https://github.com/UnBBayes/unbbayes/issues/3154)). Change the words when it is measured on a smaller computer.

![Ollama isn't on this computer](../assets/design/assistant/light/22-setup-missing.png#only-light)
![Ollama isn't on this computer](../assets/design/assistant/dark/22-setup-missing.png#only-dark)

![The download stopped](../assets/design/assistant/light/23-setup-stopped.png#only-light)
![The download stopped](../assets/design/assistant/dark/23-setup-stopped.png#only-dark)

![With your own key](../assets/design/assistant/light/11-setup-key.png#only-light)
![With your own key](../assets/design/assistant/dark/11-setup-key.png#only-dark)

## Learn from data

This is the next release, so its screens are also drawn [for UnBBayes 4.x](#in-unbbayes-4x).

### Choose the file

![The file was read, and the Assistant asks what is already known](../assets/design/assistant/light/19-learn-file.png#only-light)
![The file was read, and the Assistant asks what is already known](../assets/design/assistant/dark/19-learn-file.png#only-dark)

- **Only the person chooses the file,** in the usual window or by dropping it on the Assistant. The model can't name one or open one.
- The card says how many cases and columns there are, and what is missing. If a column has a value that looks like a code for *missing*, such as -99, it asks.
- A column of numbers with more than 10 different values is named, with an offer to group them into ranges.
- Nothing is learned before **Learn**.

### Before an online model sees anything

![What would be sent to Google](../assets/design/assistant/light/30-learn-online.png#only-light)
![What would be sent to Google](../assets/design/assistant/dark/30-learn-online.png#only-dark)

- UnBBayes reads the file on this computer. Then this card shows **everything** the model would get: each column's name and values, the number of cases, and how many values are missing. **The cases and the file's name are never sent**, nor its folder.
- **An unticked column** isn't sent and isn't learned. It is taken out before anything else reads the file, so no message can name it.
- **A column with more than 20 different values starts unticked,** with their number instead of the values, because it may hold names or codes of people: *PatientName: 1,000 different values*.
- **The learned network tells more than names:** with few cases behind a column, its probabilities describe those few people. So the card says that the model later sees it *with its probabilities*.
- **Send** agrees for this file, these columns and this service. Another file, one more column or another service asks again.
- **Don't send** keeps the file unused, and the box offers **Learn in the Learning window** and **Another file…**.

**A network whose numbers came from a file carries a note:** *learned from a file*, and the names of the columns. Before an online model reads such a network for the first time, the same card comes up: *Send this network to Google? It was learned from your file. Gemini would get the names, the values and
the probabilities.* So it also comes after **Don't send**, after a change from a model on this computer to an online one, and when the file is opened again next month. Without a yes, the Assistant answers only what needs no network, and says so.

- **The note belongs to the whole network,** not to a table. It stays when an arc or a state changes, and every way of saving writes it: *File > Save*, *Save as* and the Assistant's own action.
- **Three ways to get one:** the Assistant learned the network, *Keep my arcs, learn only the tables* filled it (its *Undo* takes the note away again), or it came from the Learning window. All three are in the same release, because the card promises it.
- **The note has a random number of its own,** made when the network is learned. The agreement refers to that number, so two files with the same columns never share one agreement.
- **The agreement stays on this computer,** in the Assistant's settings: which note, which columns, and which service. It is never saved with the network, so a colleague who gets the file is asked.
- **If the note is missing,** UnBBayes can't know that the network came from a file, and treats it like any other. That is so for networks that were learned before this release or in another program, or when a note beside the network wasn't copied with it. The guide says this.

**The learned network has a neutral name,** *Learned network*, because its name also goes to the model. The person can save it under any name. For a network with the note, the model still gets *Learned network*, never that name or its folder. Only the person sees *Learned from Chest_Clinic.txt*.

**Which model is on this computer.** The card isn't shown for one. Both must be true: Ollama's address is this computer, **and** the model itself runs here. Ollama also offers models that run on its own servers through the same local address. Its list of models marks them
(`remote_model` and `remote_host`, [Ollama's documentation](https://docs.ollama.com/api/tags)). Such a model, or one that UnBBayes can't tell, counts as online: the header names *Ollama's servers*, and the card says *Send this to Ollama?*

### What you already know

![What the person said, and two suggestions](../assets/design/assistant/light/31-learn-suggest.png#only-light)
![What the person said, and two suggestions](../assets/design/assistant/dark/31-learn-suggest.png#only-dark)

- **From you:** what the person said, to check that it was understood. Three kinds:

| The person says | The box shows | What the search gets |
|---|---|---|
| *Smoking causes cancer* | *Fumante → Cance, must be there* | A required arc |
| *An X-ray doesn't cause cancer* | *XRay → Cance, can't be there* | A forbidden arc |
| *Smoking comes before cancer* | *Fumante comes before Cance* | The arc *Cance → Fumante* is forbidden. No arc is forced |

- **"Comes before" adds nothing that wasn't said.** Each pair forbids only the arc backwards. If A comes before B and B before C, then C → A is forbidden too. *A before B* and *C before D* say nothing about A and C, so they aren't made into one list. The search's own order is used only when the person puts all columns in order. If a longer way still leads backwards, the result names it as a thing to check.
- **When it is unclear** which kind was meant, the Assistant asks. It never turns *before* into *must be there*.
- **Suggestions** (#1074) stand apart. Each has a reason and **starts without a tick**. Unticked ones don't reach the search.
- Two facts that contradict each other are named before the search starts, and **Learn** is off until one goes. That includes arcs that go round in a circle.
- **Go on in Learning** takes the file and the ticked facts to the Learning window. That one has every setting and, in [Learning 2.0](learning-2.md), how sure each arc is.

**What stops the learning is said on the card, before Learn:**

| Found in the file | Words |
|---|---|
| Too large: by default more than 100,000 cases, 200 columns or 64 MB | *This file has 240,000 cases. The Assistant can learn from up to 100,000. The Learning window can take more.* |
| A column with one value | *Country has only one value, so it can't tell you anything. It is left out.* |
| Something is missing in every case | *Every case has something missing, so there is no complete case to learn from. Leave out the column with the most gaps:* **Leave out Age** |
| A column of numbers with more than 10 different values | *Age has 63 different numbers. Each one counts as a state of its own.* **Leave it out** |

### What it learned

![The learned network, in its own tab, with three things to check](../assets/design/assistant/light/20-learn-result.png#only-light)
![The learned network, in its own tab, with three things to check](../assets/design/assistant/dark/20-learn-result.png#only-dark)

- While it learns, the strip counts the seconds and has **Stop**, and the window stays usable. A stop leaves no half-made network.
- The network opens **in its own tab**. The one that was open doesn't change.
- The answer names **up to three things to check**, never more: a node without arcs, an arc that is there because the person said so, a column without cases. UnBBayes finds them; the model only words them.
- **At the time limit** there are two outcomes. Usually the best network so far opens, and the strip says so. If the tables didn't finish either, there is no network: *There wasn't enough time for a network with 40 columns. Leave some out, or use the Learning window.*

![Where a learned number comes from](../assets/design/assistant/light/21-learn-table.png#only-light)
![Where a learned number comes from](../assets/design/assistant/dark/21-learn-table.png#only-dark)

- The table says *From 1,000 cases in Chest_Clinic.txt*, and a row has the number of cases behind each column. Fewer than 10 are in bold.
- **Keep my arcs, learn only the tables** works on the open network. At least one column must have a node's name, and its values must be that node's states. Before it starts, it lists the columns that aren't used and the values that don't fit. All nodes must be chance nodes with states; with a decision or a utility node it says why it can't. One *Undo* brings every table back.

### In UnBBayes 4.x

The release comes before Core 5.0, so there is no strip, no marks and no tabs. The words and the rules are the same.

![UnBBayes 4.x: what would be sent](../assets/design/assistant/light/32-today-file.png#only-light)
![UnBBayes 4.x: what would be sent](../assets/design/assistant/dark/32-today-file.png#only-dark)

![UnBBayes 4.x: ready to learn](../assets/design/assistant/light/33-today-ready.png#only-light)
![UnBBayes 4.x: ready to learn](../assets/design/assistant/dark/33-today-ready.png#only-dark)

![UnBBayes 4.x: the result, in a new window](../assets/design/assistant/light/34-today-result.png#only-light)
![UnBBayes 4.x: the result, in a new window](../assets/design/assistant/dark/34-today-result.png#only-dark)

- **Every question is in the box above the message,** where proposals are today. The chat can't hold check boxes, and the box stays in view.
- The box never takes more than half of the panel's height. More columns than fit scroll inside it, and the buttons stay.
- While it learns, the line above the message says *Learning from 1,000 cases… 12 s*, and *Send* is **Stop**, as today.
- **Show** brings the new window to the front. There is no *Undo*: closing the window without saving is enough, and the open network never changed.
- The number of cases behind each column isn't shown in the table yet. The answer names the weak ones.

| Function | In this release? |
|---|---|
| Leave out a column, facts, suggestions, *Stop*, three things to check | Yes |
| **Keep my arcs, learn only the tables** | Yes. It is the one that changes the open network, so its card has *Undo*, as every step today |
| **Learn in the Learning window,** after *Don't send* | Yes: it opens the window, where the person chooses the file again. The network it makes has the note |
| **Go on in Learning,** with the file and the facts | Later. Learning's window can't take them today; it comes with Learning 2.0 |
| **More,** with other search methods, and smoothing | Later. The usual one is used. The Learning window has them |
| Group numbers into ranges | Later, with Learning. Until then, *Leave it out* |
| **Learn longer** | Later. An action can't go over the session's limit, 120 seconds by default |

## Lessons, problems and saving

![A lesson: the step and its buttons stay in view](../assets/design/assistant/light/12-lesson.png#only-light)
![A lesson: the step and its buttons stay in view](../assets/design/assistant/dark/12-lesson.png#only-dark)

![When something goes wrong](../assets/design/assistant/light/13-no-answer.png#only-light)
![When something goes wrong](../assets/design/assistant/dark/13-no-answer.png#only-dark)

![Save the conversation](../assets/design/assistant/light/14-save.png#only-light)
![Save the conversation](../assets/design/assistant/dark/14-save.png#only-dark)

- The bar of a lesson has the instruction, so it stays when the person asks something in between.
- A problem says what happened, that nothing changed, and what to do next. *Try again* names the message it sends again.

## Long, large and other models

![A long conversation](../assets/design/assistant/light/25-long.png#only-light)
![A long conversation](../assets/design/assistant/dark/25-long.png#only-dark)

![Many changes in a large network](../assets/design/assistant/light/26-large.png#only-light)
![Many changes in a large network](../assets/design/assistant/dark/26-large.png#only-dark)

![Beside a MEBN theory](../assets/design/assistant/light/27-mebn.png#only-light)
![Beside a MEBN theory](../assets/design/assistant/dark/27-mebn.png#only-dark)

- **Long:** older answers are one line each, with their own *Undo*. Only the latest is marked on the network.
- **Large:** below 40% zoom a star would be too small, so the changed nodes are filled in the Assistant's colour.
- **A kind of model it can't change yet:** it says so, still answers questions, and asks before it starts a new network.

## In the web editor

![The same column, strip and marks in the web editor](../assets/design/assistant/light/17-web.png#only-light)
![The same column, strip and marks in the web editor](../assets/design/assistant/dark/17-web.png#only-dark)

The screen is the same. Where its model runs, who pays and what is stored are open in #1076, so the picture names no model.

**In a shared network** (Rommel's decision of 24 December 2026, on #1076):

- **Everybody who can edit sees the Assistant's changes,** with the name of the person who asked for them: on the line above the network and in each mark's tooltip.
- **Each person can undo only the changes they asked for.** On the others, *Undo* isn't there.
- **When somebody else's later change depends on yours,** *Undo* would take theirs back too, so it isn't done. The line names the person and the change: *Ana's change to Dyspnea depends on this one, so it can't be undone.* On a computer of one's own nothing changes: there, both can be undone together.

## Where every function goes

The list comes from the code, main at 798667b47, and was checked by the reviewer of the Assistant's team, who didn't draw it. **No function is dropped.** *Not drawn* means that the place is decided but no picture shows it.

**Open, close and place**

| Today | New design |
|---|---|
| *Help › UnBBayes Assistant…*, only in test versions or with a start option | The same item, and the tool **Assistant** at the right end of the bar ([Open the Assistant](#open-the-assistant)). Which versions show it is a release decision, not a design one |
| The spark on the tool bar. It opens the panel, or puts it back at 440 px, and never closes it | **Assistant**, with its name. It opens and closes the panel |
| The docked panel, 440 px wide, resizable | A column of the window, 348 px wide, resizable, outside the tabs. It works on the tab in front |
| Its own floating window, 380 × 420 px or more | **⋯ › Float in its own window**. Not drawn |
| *Dock* and *Float*; the choice is remembered | The same, in **⋯** |
| **✕** closes the panel and keeps the conversation | The same |
| A narrow window: the panel and the network share what is left | The Assistant goes under the network, with the last change and the message box ([Rules for every page](#rules-for-every-page)) |

**The panel's header**

| Today | New design |
|---|---|
| Model name; the service is in a tooltip | Model and where it runs, in words: *on this computer*, or the service's name. A click opens the models (#2201) |
| *Lessons* | **⋯ › Lessons**, and **Take a lesson…** on the first page ([Open the Assistant](#open-the-assistant)) |
| *New chat*: clears the conversation, the lesson and a waiting proposal, but not the network. Ignored while the Assistant works | The same, with the pencil. While it works, it stops first, then starts again |
| Saving the set-up or starting a lesson: the model forgets the conversation, though the text stays on the screen, and nothing says so | The model still starts afresh, so that a new service never gets what you told another one. A line in the chat says so: *New model from here. It doesn't know what was said above.* The older cards keep working (#3352). |
| *Save conversation*; off while it works, with the reason in the tooltip | **⋯ › Save this conversation…** ([Lessons, problems and saving](#lessons-problems-and-saving)) |
| *Settings* | **⋯ › Set up…** ([Set it up](#set-it-up)) |

**Set-up**

| Today | New design |
|---|---|
| Shown when something is missing, and by *Settings* | The same |
| Service: Ollama, Gemini, OpenAI, Anthropic or Other, in a list | Cards that say what each one costs and where your network goes ([Set it up](#set-it-up)) |
| It picks a saved service, or else Ollama when it runs and has a model. Never an outside service | The same rule, now written at the end of the page |
| *Model*, a field where any name works. Ollama's is filled in from the models it finds; the others get a fixed name | **Model** ([Set it up](#set-it-up)), a list where you can also type a name. With Ollama it is picked for you, and **More** on its card changes it. |
| *Address* | **More**, for Ollama too ([Set it up](#set-it-up)), and on the page of **Another service**. When Ollama's address is another computer, the card says that your network goes there. |
| *API key*, hidden while you type | **Your key** ([Set it up](#set-it-up)) |
| Links: *Install Ollama*, *Get a key* | **Get Ollama…** on its card when it isn't there ([Set it up](#set-it-up)), and **Get a key** beside the field |
| *Model thinking*: default, off, low, medium or high. Another value shows only if it is written in the settings file | **More**, the same choices, for Ollama too. Not drawn open. |
| Check box *Ask before changing* | The menu under the message box: **Asks me before it changes anything** ([When it asks first](#when-it-asks-first)) |
| Notes: what is sent, where the key is stored | On each card, and under the key. The name of the file is in the key's tooltip and in **More** |
| Notes on Ollama: running, no model yet, not found | On its card. No model yet: **Download** ([Set it up](#set-it-up)), with its size and the memory it uses. If it stops, **Continue**. The download is new: today you type a command |
| Google's two notes and two links, also shown once in the chat | The same words and links ([Set it up](#set-it-up)), and once in the chat |
| *Save and start*; two messages when something is missing | **Start**. It is off until all is there, and the words beside it say what is missing |
| Message *Could not save the settings* | The same message, above the buttons. Not drawn. |
| *Cancel*. It does nothing until the set-up is complete (#3353) | **Not now** and **✕**, always |

**The first page and the message box**

| Today | New design |
|---|---|
| Welcome text, one for an empty window and one for an open network | The same two cases |
| Three starters, sent at once; they come back with *New chat* | Four starters as cards, by what is open. **Learn a network from my data** is new |
| The box grows from 3 to 10 lines; *Enter* sends, *Shift+Enter* starts a line | The same, from 1 line |
| *Send*. Off while it works or a proposal waits | **Send**. You can write while it works ([While it builds](#while-it-builds)), and send when it ends |
| The line that says what it is doing | The strip above the network, and the list in the chat ([While it builds](#while-it-builds)) |
| Check box *Step by step* | The menu under the box: **One step at a time** |
| Both check boxes at once: each change waits for you, and the Assistant asks for each table's numbers | The same menu has a tick, **Ask me for every number**, that goes with any of the three choices. Not drawn. |

**While it works**

| Today | New design |
|---|---|
| *Thinking…* and *Writing…*, and the answer in grey while it is written | The same. The view doesn't jump to the end when you have scrolled up |
| One line for each step, with the tool's internal name | The plan in plain words, ticked as it goes ([While it builds](#while-it-builds)). The names are under **Details** |
| A step that failed, with ✗ and the reason | The same mark in the plan, with the reason in plain words. The strip is the one of [When you stop it](#when-you-stop-it). |
| For a build, UnBBayes itself arranges the nodes, compiles and shows the result if the model didn't | The same, as the last steps of the plan. The arranging counts as one of the changes. |
| *Stop* | **Stop** above the network, or **Esc** ([While it builds](#while-it-builds)). What is finished stays, with **Go on** and **Undo all** ([When you stop it](#when-you-stop-it)) |
| Step by step: it waits, with *Next*; a message also continues | **Next step** in the strip. A message still continues. Not drawn |

**Answers**

| Today | New design |
|---|---|
| Text with headings, lists, tables and code | The same. Long tables fold (#2270), and percentages have one format (#2202) |
| Links open the browser; *Sources* under an answer | The same |
| A box under the answer, *Not from UnBBayes*, that lists the numbers no calculation gave | The same box. Not drawn |

**Changes to your network**

| Today | New design |
|---|---|
| A card for each change: nodes added, removed or renamed; states; arcs | The strip and the marks on the network ([When it is done](#when-it-is-done), [Look at each change](#look-at-each-change)), and one card in the chat for each answer |
| Cards for tables: typed, by noisy-OR, or from counts | The table opens. Each cell says where its number comes from: ≈ chosen by the Assistant ([Look at each change](#look-at-each-change)), = calculated from your numbers ([Fill in a table together](#fill-in-a-table-together)) |
| Cards for the layout, a moved node, the network's name, a node's colour, explanations and folders | The same strip, with its own words: *The Assistant arranged the network*. Not drawn one by one |
| After each change, the changed nodes are selected and the changed table opens | The marks show the changed nodes, so your own selection stays. The table opens as today ([Fill in a table together](#fill-in-a-table-together)). |
| *Undo* on a card. One answer can leave several cards, each with its own step | One card for each answer. **Undo all** takes back every step of it, last one first; **Undo this one**, and the window's own **Undo** ([When it is done](#when-it-is-done), [Look at each change](#look-at-each-change)) |
| *Redo* on a card. It refuses when the network changed after the undo | The window's **Redo**, and on the card. When the network changed after the undo, the card says so and has no **Redo**: ask the Assistant to do it again. Not drawn. |
| *Undo* refuses when something was changed later | It takes back only the Assistant's change and keeps yours. When yours depends on it, it lists what goes too, and asks ([Undo something from before](#undo-something-from-before)) |
| A proposal: a list with *Apply* and *Reject*; the box is off until you answer | The proposal is drawn on the network with dashes; **Do it** or **Don't**, and you can untick a part ([When it asks first](#when-it-asks-first)). The box stays on |
| A suggested table, not set yet | Shown in the table's place, with **Use these numbers**. Not drawn |
| Numbers that the Assistant chose are recorded as the Assistant's in the network | The same, and marked ≈ in the table and the details until you type your own or click **Use these numbers** ([When it is done](#when-it-is-done), [Look at each change](#look-at-each-change)) |

**Evidence and explanations**

| Today | New design |
|---|---|
| A card with the evidence it set, and a bar for the first state of each node, when there are 4 or fewer | It is set on your network, and the bars there show the result ([Evidence and explanations](#evidence-and-explanations)) |
| *Clear*. It removes all evidence, also yours | **Undo** removes only what the Assistant observed, and puts back what it replaced. **Clear evidence** is the window's own |
| Setting evidence drops the uncertain evidence that you entered | Yours stays, always. If the two can't be used together, the Assistant doesn't set its own, and says why. |
| Impossible evidence: all evidence is cleared, yours too | Core's own rule: the impossible observation isn't added, yours stays, and the answer says why |
| A change to the network, or *Undo* on a card, goes back to edit mode, and the evidence is lost | Core's own rule: evidence stays, by the names of node and state. If an edit removes one of them, the status line says which observation was dropped. |
| The path of an explanation is selected on the network | The path with thick, numbered arcs, and the rest of the network pale. **Hide** ends it ([Evidence and explanations](#evidence-and-explanations)) |
| Checking the network, as text in the answer | Marks on the network and in the list, each with its fix, and **Fix them** for all ([Check a network](#check-a-network)) |

**Which network it works on**

| Today | New design |
|---|---|
| The window in front; a line says *Now working on…* | The tab in front; the same line. An older card names its network and acts only on that one. Today two cases go wrong (#3352) |
| With no network: it starts a new one, or *Open a file…* | The same, on the first page. Not drawn |
| It can open a second network | In a new tab. The first one stays as it is |
| Only Bayesian networks and influence diagrams. In another window it says *No network was open*, starts a new network and answers there | It says that it can't change this kind of model yet, still answers questions, and asks before it starts a new network ([Long, large and other models](#long-large-and-other-models)) |
| A long conversation: every card stays open | Older answers become one line with their own **Undo**. Only the latest one is marked on the network ([Long, large and other models](#long-large-and-other-models)) |
| Many changes at once: one long card | The arrows go through them, and the card shows the first ones and **Show all** ([Long, large and other models](#long-large-and-other-models)) |

**Learning from data, when the learning plug-in is there**

| Today | New design |
|---|---|
| The action can load any data file you can read, or cases typed in the chat. Today the desktop Assistant can't reach it yet (#3370) | **Only you choose the file**, in the usual window or by dropping it on the Assistant. The model can't name one or open one. It says how many cases and columns there are and what is missing ([Choose the file](#choose-the-file)). Typing cases still works |
| Loading gives the model every column's name and its values | With an online model, you see all of it and agree **before** anything is sent, and you can leave columns out ([Before an online model sees anything](#before-an-online-model-sees-anything)). If you say no, you can still learn in the Learning window, without a model. A network learned from a file has a note that says so, also when you saved it or made it in the Learning window. An online model reads it only after you agree, on this computer. |
| Arcs that the Assistant proposes from what it knows: planned (#1074) | Each is a box that starts empty, with a reason. It counts only if you tick it ([What you already know](#what-you-already-know)) |
| The Learning window, with every setting and how sure each arc is: planned for Learning 2.0 (#1153) | **Go on in Learning** takes the file and what you already said to that window ([What you already know](#what-you-already-know)) |
| Values that also mean *missing*, such as -99 | It asks when a column has a value that looks like one |
| Numbers in a column are read as names of states | It says so before learning, and offers to leave the column out. Grouping them into ranges comes later, with Learning |
| Limits: 100,000 cases, 200 columns and 64 MB | The card says which one the file goes over, and that the Learning window can take more |
| A column with a single value stops the learning, and so does a file where every case has something missing | Both are said before **Learn**, with the way out |
| Only one learning at a time: a second call is refused | **Learn** is off while it learns, and its tooltip says so |
| Smoothing (*pseudocount*) | The usual one case for each cell. Another value: in **More**, later, and in the Learning window. |
| Arcs that must or must not be there, and an order | It asks what you already know, in your words, and shows how it understood you ([Choose the file](#choose-the-file)) |
| It learns arcs and tables, and replaces the network that is open | The new network opens in its own tab, with a neutral name, so nothing is replaced ([What it learned](#what-it-learned)). In UnBBayes 4.x, in a new window ([In UnBBayes 4.x](#in-unbbayes-4x)) |
| A time limit of 120 seconds. The best network found so far is kept; if its tables don't finish either, there is no network | The same two outcomes, each with its words. **Learn longer** comes later, because today's limit can't be passed. Not drawn |
| Five search methods | The usual one. The others come later, in **More** on the card. The Learning window has them |
| It can learn only the tables of the network that is open. At least one column must have the name of a node, its values must be the node's states, and all nodes must be chance nodes with states | The same: *Keep my arcs, learn only the tables*. Before it starts, it lists the columns that aren't used and the values that don't fit, and says why it can't work with a decision or a utility node. Your own numbers can count as a number of cases. **Undo all** brings every table back. Not drawn |
| The warnings are text: check the arcs, because data shows association | Up to three things to check, each with its place on the network ([What it learned](#what-it-learned)) |
| Which numbers come from data is recorded in the network | The table says from which file, and how many cases are behind each column ([What it learned](#what-it-learned)). These numbers have no ≈ |

**Planned, and where it goes**

| Planned | Where it goes |
|---|---|
| An off switch, and the Assistant in final versions (#1065) | **Options › Assistant**: *Show the Assistant*. Off, the tool, the menu item and the panel go away, and nothing starts |
| Long tables in an answer (#2270) | Four rows, then **Show all 12 rows**. Not drawn |
| One format for percentages (#2202) | Core's rule, in the chat too |
| The order of the buttons in *Conversation saved* (#2252) | The main button at the right, as in every window of Core 5.0 |
| Arcs from general knowledge (#1074), and how well they work (#1072) | Picture 31. The measurement has no screen |
| A lesson that learns from data (#1073) | In **Lessons**, with the same bar as the others ([Lessons, problems and saving](#lessons-problems-and-saving)) |
| The panel in the web editor (#1076) | Picture 17. Where its model runs, who pays and what is stored are open there |
| How sure each arc is, in Learning 2.0 (#1153) | In Learning's window, through **Go on in Learning** |
| Numeric nodes (#3360) | They are read, changed and observed as other nodes. Their numbers have ≈ for two reasons then, so the tooltip says which: *chosen by the Assistant*, or *close, not exact* |

**Lessons**

| Today | New design |
|---|---|
| Four lessons, with 6, 6, 4 and 4 steps; a link to the tutorial | The same, in **⋯ › Lessons** |
| Bar with the title, the step, *Check*, *Hint*, *Next* and *End* | The same bar, above the message box ([Lessons, problems and saving](#lessons-problems-and-saving)) |
| *Not yet*, with the reason; no hint for this step; lesson finished; lesson couldn't open | The same words |

**Saving and reporting**

| Today | New design |
|---|---|
| Save as text and as a file for tools; the network before and after, help pages, instructions | The same choices ([Lessons, problems and saving](#lessons-problems-and-saving)) |
| The folder, with *Change…* | The same |
| It removes your key, other secrets and your home folder's name | The same |
| After saving: *Open folder*, *Report to the team…*, *Close*; *Copy path* if the folder won't open | The same. **Report to the team…** can also be chosen first: it saves, then opens the folder and a GitHub page that you read and send yourself |
| Messages *There is nothing to save yet* and *Could not save the conversation* | The same words. With nothing to save, the menu's item is off. Not drawn. |
| Right-click on the conversation: save | The same |

**When something goes wrong**

| Today | New design |
|---|---|
| Key refused; model or address not found; too many requests; daily limit; service busy | One note for each: what happened, that nothing changed, and what to do next ([Lessons, problems and saving](#lessons-problems-and-saving)) |
| The service answers from another address: nothing is sent there, and it says to put that address in the settings if you trust it | A note with that address and **Set up…**, because trying again can't help. Not drawn. |
| No answer in 120 seconds; answer cut off or unreadable | The same note, with **Try again**, which sends your message again; today you type it again |
| The service's own words | Under **Details** |
| A build that didn't finish: the names of nodes without a table | Marks on those nodes, as in [Check a network](#check-a-network), with **Go on**. Not drawn |
| Limit of 40 calls to the model in one message | The same limit. The note offers **Go on**. Not drawn |

## How it is built

The engine (`unbbayes.assistant`) already has no window, and reaches the network only through `Workspace`. That stays. What is new is a record of each answer, which the strip, the
marks, the cards and *Undo* all read.

```mermaid
classDiagram
    class Workspace {
        <<Strategy>>
        +read(action, args)
        +apply(calls, stepName)
        +show(args)
    }
    class AnswerChanges {
        <<Memento>>
        network, steps, touched, evidence before
    }
    class ChangeUndo {
        <<Command>>
        +dependents(AnswerChanges)
        +undo(AnswerChanges)
        +redo(AnswerChanges)
    }
    class AssistantState {
        <<State>>
        working, done, asking, stopped, explaining
    }
    class ChangeStrip {
        <<Observer>>
    }
    class ChangeMarks {
        <<Decorator>>
    }
    class LearningTask {
        file, columns, facts
        +learn()
        +stop()
    }
    Workspace --> AnswerChanges : records
    AssistantState --> AnswerChanges
    ChangeStrip --> AssistantState
    ChangeMarks --> AnswerChanges
    ChangeUndo --> AnswerChanges
    class DataConsent {
        <<Proxy>>
        file, columns, service
        +allows(what, service)
    }
    LearningTask --> Workspace : opens the result
    LearningTask --> DataConsent
    Workspace --> DataConsent : before a model reads
```

`AnswerChanges`, `ChangeUndo`, `AssistantState`, `LearningTask` and `DataConsent` have no window, so tests and the web panel can use them.

**Today's code already has** one undo step for each group of edits (`Workspace.apply`), a card for each step with its own network, the sources of a table's numbers
(`Provenance`, saved beside the network), the check for numbers that no calculation gave (`NumberCheck`), and the learning actions with required and forbidden arcs, an order and a time limit.

**It needs:**

1. **Undo of a step that isn't the last one.** `StepUndo` refuses when anything came after. `ChangeUndo` finds what depends on the step, and undoes the step and those edits as one new step. It must refuse rather than guess.
2. **Evidence kept by names** through an edit and its undo, as in Core 5.0's *Beliefs*.
3. **The source of each cell,** not only of each row, to draw ≈ and =. A row that mixes them is recorded as mixed today.
4. **The number of cases for each column** in what `learn_network` and `fit_cpts` return.
5. **A consent that code checks, not the model.** One method (`DataConsent`) stands before every way from a file to an online model, and needs the person's answer for that file, those columns and that service. The ways are: what `load_data` returns, which includes the path today; what `learn_network` and `fit_cpts` return, with `ignoredColumns`; every error message of the three; and every action that reads a network learned from a file, `describe_network` and the summary of the open network included. For a network with the note, the model gets a neutral name in place of the network's. The note on where a table's numbers come from names the file today; a model gets *a data file* instead.
6. **The model can't choose a file.** `load_data` has an argument `path` and counts as read-only, and the Assistant runs such actions at once. So the desktop never offers a model `load_data` with `path`, and refuses a call that has it anyway. Only the window's own code loads a file. The model gets the data set by a neutral name, *your file*.
7. **Leaving out columns while the file is read,** because messages and results list the names of all columns that were loaded.
8. **The contradictions checked before the search.** The learner does it only when it starts; the same check has to be callable alone.
9. **The learning actions in the desktop app:** finding them (#3370), keeping the data between calls (#3371), and running in the background with *Stop* (#3372).
10. **The note *learned from a file* on the whole network.** Nothing in the desktop writes one today: only the action `save_network` writes the sources of the tables, to `<network>.provenance.json`, and those of a table go away when an arc changes. The note needs one place in the network, and every way of saving has to write it. Inside
    the network's own file is best, because it then survives a copy; where a format can't keep it, it goes beside the file. The Core team decides which formats can. The Learning window sets the same note on what it makes. It carries a random number, and `DataConsent` keeps the agreement under it. A test: a yes for one file is no yes for a second file with the same columns.

## Building order

Small pull requests, in this order. Each one that changes a screen gets a design review.

**A. Learn from your data,** the next release, in UnBBayes 4.x:

| # | Piece | Needs |
|---|---|---|
| 1 | #3370, #3371 and #3372, without a screen | Nothing |
| 2 | Choosing the file, reading it without the columns left out, and the consent for the file and for the learned network (5, 6 and 7 above). The note, in every way of saving and from the Learning window (10 above) | 1 |
| 3 | The box *Ready to learn*, with the person's facts, the contradictions (8 above) and what stops the learning | 2 |
| 4 | Suggestions (#1074). The release doesn't wait for them | 3 |
| 5 | The number of cases for each column (4 above), and the result in a new window with up to three things to check | 3 |
| 6 | *Keep my arcs, learn only the tables* | 5 |
| 7 | Guide and lesson (#1073) in English and Portuguese | 5 |

**B. The rest,** in Core 5.1:

| # | Piece | Needs |
|---|---|---|
| 8 | `AnswerChanges` and `ChangeUndo`, with evidence kept (1 and 2 above) | Nothing; it also fixes #3352 |
| 9 | The column, its header and its widths | Core 5.0's tabs |
| 10 | The strip and the marks | 8, 9 |
| 11 | ≈ and = in the table and the details | 3 above, 10 |
| 12 | *Look at each*, *Undo this one*, older cards | 10 |
| 13 | Proposals, problems and explanations on the network | 10 |
| 14 | The set-up with the download | 9 |
| 15 | Learning in tabs, with the cases for each column in the table | 10, and A |
| 16 | Pictures, guide and tutorial in English and Portuguese | What ships |

## Words

The words of [Core 5.0](core-5.md#words) hold here. New ones:

| English | Português |
|---|---|
| Assistant · Hide marks · Look at each | Assistente · Ocultar marcas · Ver uma a uma |
| Undo this one · Undo all | Desfazer este · Desfazer tudo |
| Undone. What you changed later stays. | Desfeito. O que você mudou depois fica. |
| Use these numbers | Usar estes números |
| With my example numbers, … | Com meus números de exemplo, … |
| Changes my network at once | Muda minha rede na hora |
| Asks me before it changes anything | Pergunta antes de mudar algo |
| Shall I do this? · Do it · Don't | Posso fazer isto? · Fazer · Não fazer |
| Shall I fix these 4? · Fix them · One at a time | Posso corrigir as 4? · Corrigir · Uma a uma |
| Go on · Stopped by you | Continuar · Parado por você |
| Send this to Google? · Send · Don't send | Enviar isto ao Google? · Enviar · Não enviar |
| Untick a column to leave it out of the network too. | Desmarque uma coluna para deixá-la fora da rede também. |
| Ready to learn · Learn · Add something | Pronto para aprender · Aprender · Acrescentar algo |
| From you · My suggestions: tick what you agree with | De você · Minhas sugestões: marque se concordar |
| must be there · can't be there · comes before | tem que existir · não pode existir · vem antes de |
| Learn in the Learning window · Leave it out | Aprender na janela Aprendizagem · Deixar de fora |
| Send this network to Google? It was learned from your file. | Enviar esta rede ao Google? Ela foi aprendida com seu arquivo. |
| It is there because you said so. The data can't confirm its direction. | Ele existe porque você disse. Os dados não confirmam a direção. |
| Ana's change to Dyspnea depends on this one, so it can't be undone. | A mudança de Ana em Dispneia depende desta, então não dá para desfazer. |
| Learned from … · Three things to check | Aprendi com … · Três coisas para conferir |
| Set up the Assistant · Get Ollama… · Check again | Configurar o Assistente · Obter o Ollama… · Conferir de novo |

![The Assistant in Portuguese](../assets/design/assistant/light/18-built-pt.png#only-light)
![The Assistant in Portuguese](../assets/design/assistant/dark/18-built-pt.png#only-dark)

## Accessibility

- **Keyboard:** F6 also goes to the strip and to the chat. In the strip, the arrow keys go between its buttons. Esc stops the Assistant.
- **Screen readers** hear the start, the end and a failure, once each, not every step. A changed node reads *Rain, changed by the Assistant*. A cell reads *0.2, chosen by the Assistant*.
- **Never colour alone:** the star, ≈, =, the dashes with **+** and the step numbers all have a shape or a word.
- **Long names:** the strip cuts the name first, with all of it in the tooltip. It never cuts a button.
- **Contrast** follows Core's colours: 4.5:1 for text and 3:1 for lines.

## Risks

- **Undo of an older step can go wrong in ways nobody sees.** It needs tests that make random edits, undo one, and compare the network with one built without it. Until piece 8 has them, today's refusal stays.
- **People may take ≈ for "nearly right".** It means *chosen by the Assistant*. The tooltip and the legend always say so.
- **A consent that people click without reading.** The card shows the real names and values, not a general sentence, and columns with many values start unticked.
- **Suggested arcs can be wrong in a convincing way.** So they start without a tick, and #1072 measures whether they help.

## Done when

- Each row of [Where every function goes](#where-every-function-goes) has been tried.
- A test with an online model records everything that is sent: before *Send*, no column name or value; after it, only the ticked columns, and never a case, the file's name or its folder. The same test asks a question after **Don't send**, after a change of service, after an error, about a network from the Learning window, about one that was saved, changed and opened again, and with one of Ollama's cloud models behind the local address.
- After a change of service, the new one gets a new conversation, as today, and nothing of the old one.
- Another user account that opens the saved network is asked. A model never gets the file's name as the network's name.
- A model that calls `load_data` with a `path` gets a refusal, and no file is read.
- With `Chest_Clinic.txt` and *Smoking causes cancer*, the network has the 7 arcs of the picture. With *Smoking comes before cancer*, no arc *Cance → Fumante* appears, and none is forced.
- Evidence that the user entered is still there after every kind of change and undo, or the window named what was dropped.
- Pictures in light and dark, English and Portuguese, match these, and the design review says ok.

## About the pictures

They are Swing components painted off screen, not a working program. UnBBayes calculated all probabilities. It also learned the network in the learning pictures: 1,000 cases of `examples/sample/Chest_Clinic.txt`, with GES and
BIC, and the arc *Fumante → Cance* required. Illustrative: the conversations, which no model wrote, the download's progress, and the moment while it builds. Source: `tools/design-mockups/AssistantMockups.java`.

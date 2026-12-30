# PR-OWL 2 in the MEBN editor

**Status:** Approved: the direction and three answers by Rommel on 2026-12-23 ([his answer](https://github.com/UnBBayes/unbbayes/issues/1768#issuecomment-8023749311)), the page by [its design review](https://github.com/UnBBayes/unbbayes/pull/4867) on 2026-12-30 ·
**Issue:** [#4794](https://github.com/UnBBayes/unbbayes/issues/4794) · **Ships with:** Core 5.0, on the day of MEBN 2.0, as its own plug-in version · **Updated:** 2026-12-30

## Problem

A MEBN model (*multi-entity Bayesian network*) says how things of a kind relate, such as vehicles and the reports about them. **PR-OWL 2** keeps such a model,
and the facts about real vehicles, in one **ontology**: a file in OWL, the web's language for describing things, which other programs can read too.

Asking a question of such a file takes too many steps today. A person chooses a reader by names such as *UnBBayes File with PR-OWL 2 and structural reasoner*, then
finds an options window to say where the facts are, though they are in the file that was just opened. When a node doesn't say how its arguments fit its property,
its facts are left out and nothing says so.

[#2217](https://github.com/UnBBayes/unbbayes/issues/2217) moved the plug-ins' tabs and options to the new MEBN editor. This page is the rest of the design, and says which parts are there already.

## Goals and non-goals

- **Goals:** open a file and ask. See what was read and what is missing. Say where the facts are in the user's words. Keep every function of today's three plug-ins.
- **Non-goals:** a new design of Protégé's own editor; new reasoners; decisions and utilities (MEDG); one code for the two PR-OWL 2 plug-ins
  ([#344](https://github.com/UnBBayes/unbbayes/issues/344)).

## Who it is for

Someone who has facts in an ontology or in a database of facts, and wants the probability of what isn't in them. They know their subject and the words *class* and
*property*. They don't know which of our plug-ins reads what.

| Plug-in | What it is for |
|---|---|
| **PR-OWL 2** | Opens the model and its facts. Enough for most people |
| **PR-OWL 2 Protégé** | The same, with the editor of Protégé, a program for ontologies, in a tab, and a choice of *reasoner*: the program that finds what follows from the facts |
| **PR-OWL 2 RL** | For many facts, kept in a *triplestore*: a database of facts, such as GraphDB |

## What Rommel accepted

1. This is the direction for PR-OWL 2.
2. The facts in the ontology are used as soon as the file opens, when it has facts.
3. When both *PR-OWL 2* and *PR-OWL 2 Protégé* can open a file, UnBBayes asks once for each file, with *PR-OWL 2* already chosen.

**What is different from the pictures he saw.** None of it changes these three answers.

- All pictures are redrawn in the MEBN editor 2.0 as it is built: its header, its panels and its words.
- **Imports always go into the model's own ontology.** The accepted picture let you choose another one. Saving writes only the model's own, so such an import was lost.
- `pr-owl2.owl` can't be removed, because saving puts it back. The picture now has a model with imports of its own.
- Three cases that were only described are now drawn: a condition that a triplestore can't check (13), no connection yet (21), and the facts in a separate file (18 and 19).
- In the options, *Keep the facts in another ontology file* and *Use the types of things too* have the clearer words that #2217 gave them.

## Design

```mermaid
flowchart TD
    open["Open a file"] --> who{"Which plug-ins<br>can open it?"}
    who -->|one| read["Read the model"]
    who -->|"PR-OWL 2 and<br>PR-OWL 2 Protégé"| ask["Ask once, and<br>remember for this file"] --> read
    read --> facts{"Where are the facts?"}
    facts -->|"in the ontology"| use["Use them at once"]
    facts -->|"nowhere yet"| load["Say so. Evidence files<br>can be loaded"]
    facts -->|"in a triplestore"| connect["Connect"]
    use --> q["Ask a question"]
    load --> q
    connect --> q
```

The number of a picture is the number in its file's name, so they aren't in order here.

### Open a file

![The MEBN editor with the vehicle model: the panel on the right says what was read, 11 entities and 20 observations, and that 3 nodes are to look at](../assets/design/prowl2/light/01-opened.png#only-light)
![The MEBN editor with the vehicle model: the panel on the right says what was read, 11 entities and 20 observations, and that 3 nodes are to look at](../assets/design/prowl2/dark/01-opened.png#only-dark)

**Picture 1.** The panel says **what was read** and **what to look at**. The knowledge base button names what is in use: *Knowledge base: this ontology, 20 observations*. There is nothing
to load or choose. *Show them* opens *Properties to nodes* with only those nodes. The panel stays until something is selected, and comes back when nothing is.
With nothing to look at, that part isn't there.

![A window asks how to read VehicleIdentification.ubf, with PR-OWL 2 chosen and PR-OWL 2 with the editor of Protégé as the other choice](../assets/design/prowl2/light/02-open-as.png#only-light)
![A window asks how to read VehicleIdentification.ubf, with PR-OWL 2 chosen and PR-OWL 2 with the editor of Protégé as the other choice](../assets/design/prowl2/dark/02-open-as.png#only-dark)

**Picture 2.** UnBBayes asks only when more than one plug-in can open the file. **Remember for this file** is on. *File › Open as…* asks again, and the window says so.

![The vehicle model from a damaged file: the panel first says what is missing in the file, then what was read](../assets/design/prowl2/light/22-damaged.png#only-light)
![The vehicle model from a damaged file: the panel first says what is missing in the file, then what was read](../assets/design/prowl2/dark/22-damaged.png#only-dark)

**Picture 22.** Today a window lists the **reading warnings** when a file opens. They move to the panel, above *What was read*, under **Missing in the file**, one note each. *Details* opens today's full text, and a note about one node has a link to it.
*To look at* is different: nothing was lost there, and the person can settle it. The warnings:

| Today's warning | Its note |
|---|---|
| The `.ubf` ends too early · entities without a place in their order | As in picture 22 · *{0} have no place in the order.* with **Put them in order**, to the list of entities |
| A state couldn't be read | *The state {0} of {1} couldn't be read, so its table may not fit.* with a link to the node |
| A type without the one above it · types that the file makes the same | *{0} was read without the type above it.* · *{0} were read as separate types.* |
| Decision or utility nodes | *{0} were read as ordinary nodes, so don't trust the answers. The MEDG plug-in reads them.* |
| A part of a condition is missing | MEBN's own message, unchanged: MEBN shows it, not the plug-in |

**Saving over such a file** would lose for good what is missing, so the first **Save** asks: *{0} was read with parts missing. Save over it?* with **Save as…** (the default), **Save over it** and **Cancel**. Until the panel has these notes, today's window stays.

![The procurement model, laid out, and the panel says that there are no Lot entities yet, with the evidence file of the folder to load](../assets/design/prowl2/light/12-no-entities.png#only-light)
![The procurement model, laid out, and the panel says that there are no Lot entities yet, with the evidence file of the folder to load](../assets/design/prowl2/dark/12-no-entities.png#only-dark)

**Picture 12.** An ontology **without facts** keeps MEBN's own knowledge base, so the evidence files beside the model (`.plm`) can still be loaded. When an MFrag has no positions in the file, it is arranged, and the
status line says so.

### A node and its property

![The node ObjectType is selected; its panel shows the OWL property ObjectType and that obj is the subject; the side tab lists 16 properties](../assets/design/prowl2/light/03-node.png#only-light)
![The node ObjectType is selected; its panel shows the OWL property ObjectType and that obj is the subject; the side tab lists 16 properties](../assets/design/prowl2/dark/03-node.png#only-dark)

**Picture 3.** The facts of a property become observations of the node linked to it. The node's panel shows the link, and what each argument is in a fact. **Change…** opens the list of properties
in the panel. **Remove the link** also clears the arguments, and *Undo* brings both back. Dragging a property from the list to the MFrag makes a node.

![A note above the MFrag: 2 of the 3 nodes were added, Speed was not, because there is already a node with this name](../assets/design/prowl2/light/20-some-not-added.png#only-light)
![A note above the MFrag: 2 of the 3 nodes were added, Speed was not, because there is already a node with this name](../assets/design/prowl2/dark/20-some-not-added.png#only-dark)

**Picture 20.** One note for all the nodes of a drag, not a window for each.

### Properties to nodes

![A table with every node, its property and its arguments; the panel suggests that t is the subject, with an example from the file](../assets/design/prowl2/light/04-properties.png#only-light)
![A table with every node, its property and its arguments; the panel suggests that t is the subject, with an example from the file](../assets/design/prowl2/dark/04-properties.png#only-dark)

**Picture 4.** Every node in one table. A node that doesn't say how its arguments fit has a warning sign and *Not said*. For a node with one argument, the panel **suggests** the answer and shows one fact
of the file read that way. Nothing changes until **Use this**.

**Make a node from a property…** does what the drag does: it asks for the MFrag, in a list, for the properties selected on the left. **Add…**, **Remove…** and **New property…** change the ontology's own properties.
**Remove…** asks first, and says how many nodes are linked to the property.

![The node MTI has two arguments, each linked by a property of its own; the example shows the three facts that make one observation](../assets/design/prowl2/light/14-two-arguments.png#only-light)
![The node MTI has two arguments, each linked by a property of its own; the example shows the three facts that make one observation](../assets/design/prowl2/dark/14-two-arguments.png#only-dark)

**Picture 14.** When neither argument is the subject or the value, each has a property of its own, with a direction.

### Imports

![Four ontologies as cards with arrows: the model imports pr-owl2.owl and another one, which imports a fourth; the panel says what goes when the import is removed](../assets/design/prowl2/light/05-imports.png#only-light)
![Four ontologies as cards with arrows: the model imports pr-owl2.owl and another one, which imports a fourth; the panel says what goes when the import is removed](../assets/design/prowl2/dark/05-imports.png#only-dark)

**Picture 5.** A card for each ontology: where it was read from and what it brings. The panel says **what removing it does before you do it**: what goes with it, and how many of its names the model uses.
This example comes with *PR-OWL 2 Protégé* (`SPL/FeatureRecommendation10`).

For `pr-owl2.owl` the panel says *Every PR-OWL 2 model imports this one, so it can't be removed.* · *Todo modelo PR-OWL 2 importa esta, então ela não pode ser removida.* An imported file must be in the model's folder, or the saved model wouldn't open again.

### Where the facts are

![The options window: In the ontology is first and recommended, then with the reasoner of Protégé, in a triplestore, and in evidence files](../assets/design/prowl2/light/06-knowledge-base.png#only-light)
![The options window: In the ontology is first and recommended, then with the reasoner of Protégé, in a triplestore, and in evidence files](../assets/design/prowl2/dark/06-knowledge-base.png#only-dark)

**Picture 6.** The choices are named by **where the facts are**. The one that fits this file comes first, with the reason.

![The options with Keep the facts in a separate ontology file switched on, and the name of the file, VehicleFacts.owl](../assets/design/prowl2/light/18-separate-file.png#only-light)
![The options with Keep the facts in a separate ontology file switched on, and the name of the file, VehicleFacts.owl](../assets/design/prowl2/dark/18-separate-file.png#only-dark)

**Picture 18.** With a **separate file**, its name is in the options, on the button and in the menu.

![The options with the reasoner of Protégé: one list, Reasoner, with None first](../assets/design/prowl2/light/07-protege-reasoner.png#only-light)
![The options with the reasoner of Protégé: one list, Reasoner, with None first](../assets/design/prowl2/dark/07-protege-reasoner.png#only-dark)

**Picture 7.** With Protégé, one list replaces *Current reasoner* and *Choose another reasoner*. *None* is always its first line; the others are the reasoners that are installed.

![The Knowledge base menu with the facts in the ontology: load, save, clear, choose another knowledge base](../assets/design/prowl2/light/15-knowledge-menu.png#only-light)
![The Knowledge base menu with the facts in the ontology: load, save, clear, choose another knowledge base](../assets/design/prowl2/dark/15-knowledge-menu.png#only-dark)

**Picture 15.** The menu, with the facts in the model's ontology. The model and its facts are one file there, so the menu says **Save the model with its evidence**, and it does what **File › Save** does: it writes the `.ubf` and the `.owl`, keeps the old files when
something goes wrong, and shows Core's messages. Today it writes only the `.owl`, at once, without that care, so the two files can stop matching.
**Load evidence** has no "…" here, because it reads no file: the facts came with the model. It brings the reasoner up to date with them. Its tooltip says so: *The facts are already here. This brings the reasoner up to date.* · *Os fatos já estão aqui. Isto atualiza o raciocinador.*

![The Knowledge base menu with a separate file: the ontology files of the folder, with a tick on the one loaded](../assets/design/prowl2/light/19-separate-menu.png#only-light)
![The Knowledge base menu with a separate file: the ontology files of the folder, with a tick on the one loaded](../assets/design/prowl2/dark/19-separate-menu.png#only-dark)

**Picture 19.** With a separate file, the menu lists the ontologies of the model's folder, at most five, without the model's own and those it imports. *Load* and *Save* then ask for a file, so they end in "…".

### A triplestore

![The options with a triplestore chosen: address, repository, Connect, and a note that nothing answers at the address](../assets/design/prowl2/light/08-triplestore.png#only-light)
![The options with a triplestore chosen: address, repository, Connect, and a note that nothing answers at the address](../assets/design/prowl2/dark/08-triplestore.png#only-dark)

**Picture 8.** When it can't connect, a note says what is wrong and what to try. The words stay on the screen; no window to close.

![The Ask panel says that UnBBayes is not connected to a triplestore, with a link to connect](../assets/design/prowl2/light/21-connect-first.png#only-light)
![The Ask panel says that UnBBayes is not connected to a triplestore, with a link to connect](../assets/design/prowl2/dark/21-connect-first.png#only-dark)

**Picture 21.** Asking without a connection. **Connect…** opens the options at *Address*. After connecting, the question is still filled in.

![The Ask panel names the condition that the triplestore can not check, with a link that shows it in its MFrag](../assets/design/prowl2/light/13-not-checked.png#only-light)
![The Ask panel names the condition that the triplestore can not check, with a link that shows it in its MFrag](../assets/design/prowl2/dark/13-not-checked.png#only-dark)

**Picture 13.** Some conditions can't be asked of a triplestore. The panel names the condition, takes you to it, and says what helps.

### Ask, and the answer

![The Ask panel: the node Tracked for the entity Obj1, using the 20 observations in the knowledge base](../assets/design/prowl2/light/09-ask.png#only-light)
![The Ask panel: the node Tracked for the entity Obj1, using the 20 observations in the knowledge base](../assets/design/prowl2/dark/09-ask.png#only-dark)

**Picture 9.** The *Ask* panel is MEBN's own.

![The answer: 96.8 percent Tracked, with a network of 7 nodes, and the 3 observations that it used](../assets/design/prowl2/light/10-answer.png#only-light)
![The answer: 96.8 percent Tracked, with a network of 7 nodes, and the 3 observations that it used](../assets/design/prowl2/dark/10-answer.png#only-dark)

**Picture 10.** So is the answer. PR-OWL 2 adds nothing to it.

![The answer from a triplestore: 70.1 percent, with the answer and its parents, 6 of 26 nodes](../assets/design/prowl2/light/11-triplestore-answer.png#only-light)
![The answer from a triplestore: 70.1 percent, with the answer and its parents, 6 of 26 nodes](../assets/design/prowl2/dark/11-triplestore-answer.png#only-dark)

**Picture 11.** With a triplestore, the status line says *1 observation from the triplestore*, without "of", because UnBBayes doesn't count what is there.

### Save as

![The Save as window with the list Format: what PR-OWL 2 and MEBN keep, and a box to write the answers of this session](../assets/design/prowl2/light/17-save-as.png#only-light)
![The Save as window with the list Format: what PR-OWL 2 and MEBN keep, and a box to write the answers of this session](../assets/design/prowl2/dark/17-save-as.png#only-dark)

**Picture 17.** **Save** keeps the format. **Save as…** says what each format keeps. The box counts this session's answers, and is there only when there are any and the format can hold them.

### Protégé's own editor

![The tab OWL 2 entities: a line above the editor of Protégé, with the button Update what follows from the facts](../assets/design/prowl2/light/16-owl-entities.png#only-light)
![The tab OWL 2 entities: a line above the editor of Protégé, with the button Update what follows from the facts](../assets/design/prowl2/dark/16-owl-entities.png#only-dark)

**Picture 16.** The inside is Protégé's and stays as it is. The line above it has its one command that matters to the model.

## In Portuguese

![A tabela Propriedades para nós em português, com a sugestão para um argumento](../assets/design/prowl2/light-pt/04-properties.png#only-light)
![A tabela Propriedades para nós em português, com a sugestão para um argumento](../assets/design/prowl2/dark-pt/04-properties.png#only-dark)

![As opções de MEBN em português: onde estão os fatos](../assets/design/prowl2/light-pt/06-knowledge-base.png#only-light)
![As opções de MEBN em português: onde estão os fatos](../assets/design/prowl2/dark-pt/06-knowledge-base.png#only-dark)

![O painel Perguntar em português: a condição que o triplestore não consegue verificar](../assets/design/prowl2/light-pt/13-not-checked.png#only-light)
![O painel Perguntar em português: a condição que o triplestore não consegue verificar](../assets/design/prowl2/dark-pt/13-not-checked.png#only-dark)

The longer words fit at 1280 pixels. All 22 pictures were painted in Portuguese, light and dark, and are in `docs/assets/design/prowl2/light-pt` and `dark-pt`.

## States

| | What the screen shows |
|---|---|
| **Reading** | Core's own progress on the page that opens, with the file's name. Nothing is shown half read |
| **Empty: no properties** | In the list: *This ontology has no properties of its own yet.* · *Esta ontologia ainda não tem propriedades próprias.* with **New property…** |
| **Empty: no resident nodes** | In the table: *This model has no resident nodes yet.* · *Este modelo ainda não tem nós residentes.* with **Make a node from a property…** |
| **Nothing found by the filter** | *No property has "{0}" in its name.* · *Nenhuma propriedade tem "{0}" no nome.* with **Clear the filter** · **Limpar o filtro** |
| **No imports of its own** | The model's card and `pr-owl2.owl`; the two buttons are above |
| **Connecting, updating** | The button says *Connecting…* · *Conectando…* or *Updating…* · *Atualizando…* and is grey; the rest of the window works |
| **Disabled** | While a question is being answered, what changes the model is grey, as in the MEBN editor. A tooltip says *Wait for the answer, or stop it.* · *Espere a resposta ou interrompa.* |
| **First use and return** | No tour. *What was read* is there at each opening, because the file may have changed |

### When something goes wrong

Each is a sentence in the place where it happened, with **Details** for the program's own text.

| Case | English | Portuguese |
|---|---|---|
| Written by a newer version | *{0} was saved by a newer version of UnBBayes, and this one can't read it. Update the PR-OWL 2 plug-in, then open it again.* | *{0} foi salvo por uma versão mais nova do UnBBayes, e esta não consegue lê-lo. Atualize o plug-in PR-OWL 2 e abra-o de novo.* |
| The `.owl` is missing | *{0} needs {1}, and it isn't in the same folder. Put the two files together, then open {0} again.* | *{0} precisa de {1}, que não está na mesma pasta. Coloque os dois arquivos juntos e abra {0} de novo.* |
| An import isn't found ([#3793](https://github.com/UnBBayes/unbbayes/issues/3793)) | On its card: *Not found.* In the panel: *It isn't in this model's folder, and its address doesn't answer. Put the file in the folder, then open the model again.* | *Não encontrada.* · *Não está na pasta deste modelo, e o endereço não responde. Coloque o arquivo na pasta e abra o modelo de novo.* |
| The reasoner can't be used | *{0} couldn't be started. {1} is still in use.* | *Não foi possível iniciar o {0}. O {1} continua em uso.* |
| Protégé has an error | *Protégé couldn't do this. The model is as it was.* (the second sentence only when it is known) | *O Protégé não conseguiu fazer isso. O modelo está como estava.* |
| The model has nodes that are numbers, and is saved as PR-OWL 2 | *The model wasn't saved. This file format can't hold numbers yet, and these nodes are numbers: {0}. Save the model as MEBN, which keeps them.* · **Save as…** | *O modelo não foi salvo. Este formato de arquivo ainda não guarda números, e estes nós são números: {0}. Salve o modelo como MEBN, que os guarda.* · **Salvar como…** |
| The model's name doesn't fit a PR-OWL 2 file | *The model wasn't saved. In a PR-OWL 2 file, its name can have only letters without accents, digits and _. This one is "{0}".* · **Rename the model** | *O modelo não foi salvo. Em um arquivo PR-OWL 2, o nome dele só pode ter letras sem acento, números e _. O deste é "{0}".* · **Renomear o modelo** |
| An import fails | The five sentences that are built (`importFailed` and the others in `Resources.java`) | The same |

## Behaviour, keyboard and accessibility

- **Undo.** *Change…*, the arguments, *Use this*, *Remove the link* and a new node are one step each, with the ontology's part. So are creating, renaming and deleting an entity type, which change a class of the ontology.
  This is **item 13** of the [plan](#plan) and isn't built: today *Undo* leaves the ontology as it is. **Until then**, *Remove the link* and deleting an entity type keep today's questions, which say that it can't be undone.
  **Before Core 5.0,** whether 13 is ready or not: after an *Undo*, the saved file holds what the screen shows. Nobody has tried yet what is saved then, so this is tried first ([the Uber TL's ruling](https://github.com/UnBBayes/unbbayes/issues/4794#issuecomment-8227380304)): change a link, make a node from a property,
  and make, rename and delete an entity type; *Undo*, save, open again. Where the file differs, it is repaired, or that step has no *Undo* and says so.
  Removing an import or a property always asks first, because it can't be undone.
- **Without a mouse.** *Make a node from a property…* does what the drag does. In *Imports*, the arrow keys go from card to card along the arrows, and *Enter* moves to the panel. *Shift F10* opens a card's menu.
- **Order of the focus.** *Properties to nodes*: filter, list, its buttons, *Show*, table, panel. *Imports*: the two buttons, cards, panel. *Ask*: a problem comes before the fields, and its link is the next stop.
- **Screen readers.** A card's name is *{name}, {where from}, imported by {name}*. A row reads the node, its property and its arguments, and *to look at* when there is a warning. The notes of pictures 8, 13, 20 and 21 are read when they appear.
- **Not by colour alone.** *Not said* has a sign and words. *Connected* is a word. A kind of property has its own shape.
- **Contrast.** The colours are Core's (`CanvasPalette`), in both themes; text has at least 4.5 to 1.
- **Small windows.** Below 1000 pixels the panel is closed and **Details** opens it over the table or the drawing, as in the MEBN editor. The drawing scrolls; its cards don't shrink.

## Every function has a place

The 72 functions of the three plug-ins today. *Built* means in the code of MEBN 2.0 and the plug-ins (#2217); the numbers are the items of the [plan](#plan).

### Open and save

| Today | Where it goes | Built |
|---|---|---|
| Open a `.ubf` file (and the `.owl` next to it) | **Open…**, or drop the file on the window. The panel says what was read (picture 1) | partly: it opens; the summary is to build (1) |
| Open an `.owl` file directly | The same | partly: as above (1) |
| Two errors on opening a `.ubf`: it was written by a newer version that can't be read here, or its `.owl` is missing | The same two cases, as a sentence that names the file ([When something goes wrong](#when-something-goes-wrong)) | to build, 1 |
| Choose the reader: *UnBBayes File with PR-OWL 2 and structural reasoner* · *…with PR-OWL 2.0* · *…with PR-OWL 2 RL* · *PR-OWL 2.0 (simple mode)* | Read from the file's content. **Open as…** asks only when two can open it (picture 2). *Simple mode*, which seems not to be in the published plug-in, gives the same model as *PR-OWL 2*, so it is one choice | partly: it asks when two plug-ins can open it, with their technical names (3) |
| The window of reading warnings on opening | **Missing in the file**, in the panel (picture 22) | the window; the panel is to build (2) |
| *UnBBayes File with PR-OWL 1 in OWL2*, which only opens files | A choice of its own in **Open as…**: *PR-OWL 1 model written in OWL 2*. A `.ubf` that is recognised opens without a question. **Save as…** offers *PR-OWL 2* and *MEBN*, since this format can't be written | partly: it opens, with its technical name (3) |
| An older `.ubf` with PR-OWL 1 | MEBN's own reader opens it, as today: *MEBN model*. The PR-OWL 2 readers don't recognise it | yes; the plain name with item 3 |
| Save as `.ubf` and `.owl` | **Save**: the format the file was opened in, without a question | yes |
| The same question about readers when you save, which is also how you change the format | **File › Save as…** › **Format** (picture 17). | partly: the format is asked; what each one keeps is to build (9) |
| Saving also writes this session's answers in the ontology, without saying so | A box in **Save as…** with their number (picture 17), only for the format *PR-OWL 2*, the only one that writes them today. **Save** goes on writing them. | to build, 9 |
| Opening reads the answers saved in the ontology | Stays. No window lists them today, and none does here | yes |
| A save that is refused, because something would be lost: conditions that a PR-OWL 2 file can't keep, or a formula that names something deleted | The same sentences, in Core's message for a file that wasn't saved, with a link to each condition and **Save as…**. The old files stay as they were | partly: the sentences; the links are to build (9) |
| A save that is refused, because PR-OWL 2 files can't hold **nodes that are numbers** yet | The same message, naming the nodes, each a link to it ([words](#when-something-goes-wrong)). **Save as…** opens with *MEBN* chosen, the format that keeps them | partly: the sentence; the links and the choice are to build (9) |
| A save that is refused, because of the **model's name**: these files take only letters without accents, digits and _ | A sentence that says so, with **Rename the model**, which puts the cursor in the name. Today: *Invalid name: …* | to build, 9 |
| Question before writing over a file; the safe save that keeps the old file; the message when a formula names something deleted | Core's own messages, unchanged | yes |

### Properties to nodes, today *Property2Node*

| Today | Where it goes | Built |
|---|---|---|
| The tab *Property2Node*, with its own MTheory tree and MFrag canvas | **Properties to nodes** (picture 4). The tree and the canvas are the ones in **MTheory**, not a second copy | yes |
| Button *Show OWL Properties* | The list on the left of **Properties to nodes**, and the tab **OWL properties** beside **Model** (picture 3) | yes |
| Field *Filter* | **Filter 16 properties**, in both places. Today only *PR-OWL 2* has it; with Protégé it is new | yes |
| Select several properties in the list | The same list; the line under it says *one or more*. | yes |
| Drag properties to the MFrag: a node with the states true, false and absurd for each, linked to its property. With Protégé the new node has no states | The same drag (picture 3), or **Make a node from a property…** without a mouse (picture 4). With Protégé the node gets the same states as in *PR-OWL 2* | partly: the drag; the button is to build (6) |
| Icon for each kind of property: links things, holds a value, annotation | An arrow for a link, a square for a value, and a page for an annotation, which this example doesn't have; the kind is written in the panel. | partly: the icon; the kind in the panel is to build (4) |
| Tooltip with the property's full address (IRI) | The same tooltip. No picture shows a tooltip | yes |
| PR-OWL's own properties mixed in the list | **Show PR-OWL's own (45)**, off at first | yes |
| *rdf:type* in the list, when its option is on | The same option (picture 18). Only *PR-OWL 2* has it, as today | yes |
| Messages: a node with this name already exists · there is no MFrag · this can't be dropped here | One note above the canvas. When only some of the nodes can't be made, it says how many were, and which one wasn't and why (picture 20). | yes |
| Message *No OWL model found*, when the model has no ontology | No message is needed: a model without an ontology doesn't get the tabs **Imports** and **Properties to nodes**, as today | yes |

### A node's property, today *Defines uncertainty of*

| Today | Where it goes | Built |
|---|---|---|
| Button *Defines uncertainty of*, which shows the panel | Always in the panel of the selected node (picture 3) | to build, 4 |
| The node's name and its property | The same panel, and one row for each node in **Properties to nodes** | partly: the table; the panel is to build (4) |
| *Select another OWL property*, with its window (list, OK, Cancel) | **Change…** (picture 3), or the list in the panel (picture 4) | partly: from the table, with today's window (4) |
| *Clear the selection*, with a question; it also clears the arguments | **Remove the link**. It can be undone, so it doesn't ask | partly: from the table, with a question (4) |
| *Map the arguments*, with its window (Confirm, Cancel) | In the panel, under the property; no window (pictures 3, 4 and 14) | partly: from the table, with today's window (4 and 5) |
| For each argument: *is subject of* | **The one it is about (subject)** | partly: in today's window (5) |
| For each argument: *is object in* | **The value (object)** | partly: in today's window (5) |
| For each argument: no mapping | **Not said** (pictures 4 and 14). | to build, 5 |
| For each argument: choose another property | **Linked by another property** and its list, one for each argument (picture 14). | partly: in today's window (5) |
| For each argument linked that way: whether it is the subject or the object of that property. It starts with neither, and then *Confirm* removes both links without saying so | A third list under the property: **rpt is its value (object)**, **rpt is the one it is about (subject)** or **Not said** (picture 14). **Not said** gets the same warning as in the table. | to build, 5 |
| List of argument mappings, or *No mappings* with a warning | The column **Its arguments in the property**, with the same warning | yes |

### Imports

| Today | Where it goes | Built |
|---|---|---|
| The tree of ontologies, which opens and closes | A drawing with a card for each ontology (picture 5) | partly: a tree; the drawing is to build (7) |
| *Import file*, also right-click *New import › From file* (`.owl`) | **Import a file…** | yes |
| *Import URI*, also right-click *New import › Specify the URI* | **Import from an address…** | yes |
| The import goes into the ontology selected in the tree | Always into the model's own ontology. Saving writes only that one, so today an import into another ontology is lost | yes |
| *Remove selected*, also right-click *Remove currently selected import* | **Remove the import…**, also on a right-click on the card. Only what the model's own ontology imports can be removed, and never `pr-owl2.owl`: saving puts it back | partly: the button; the right-click is to build (7) |
| The main ontology can't be removed | The same: its panel has no **Remove the import…** | yes |
| Errors, with the program's internal text | A sentence that says what failed and what to try, with the program's text after *Details* | yes |

### Where the facts are

| Today | Where it goes | Built |
|---|---|---|
| Knowledge base *PR-OWL 2 adaptive reasoner* | **In the ontology (PR-OWL 2)** (picture 6) | partly: its name is to build (8) |
| Knowledge base *Protégé reasoners (for PR-OWL 2)* | **In the ontology, with Protégé's reasoner** (picture 7) | partly: its name is to build (8) |
| Knowledge base *Triplestore Reasoner* | **In a triplestore (PR-OWL 2 RL)** (picture 8) | partly: its name is to build (8) |
| *Choose a separate file for findings* (`.owl`), in both options pages | **Keep the facts in a separate ontology file**, with the file's name (picture 18), also with Protégé (picture 7) | partly: the box; the file's name in view is to build (8) |
| *Enable reasoning with rdf:type* | **Let nodes use rdf:type, the type of an individual** (picture 18): in the list of properties, in questions, when saving and when opening, as today. Only *PR-OWL 2* has it | yes |
| The frame *Available OWL2 Reasoners*, around the two options above | Dropped: it lists no reasoner. A line says that the reasoner is HermiT, and the two options stay | yes |
| *Current reasoner* and *Choose another reasoner*, with Protégé | One list, **Reasoner** (picture 7) | partly: a list; the choice *None* first is to build (8) |
| Error when the reasoner can't be used | A note under the choice, and the reasoner used before stays ([words](#when-something-goes-wrong)) | to build, 8 |
| *Confirm* · *Cancel* | **OK** · **Cancel**, as in MEBN's options | yes |
| Load the facts | **Knowledge base** menu › **Load evidence** (picture 15) | yes |
| Save the facts and entities in the ontology, at once and in place | The same menu › **Save the model with its evidence**, which is **File › Save** (picture 15) | partly: it writes only the `.owl`, without the safe save (8) |
| Save the facts in another file, when they are kept apart. It asks where | The same menu › **Save evidence…** (picture 19), which asks where. **Load evidence…** asks too. | yes |
| Clear the facts | The same menu › **Clear evidence…**. | yes |

### Entity types

| Today | Where it goes | Built |
|---|---|---|
| Creating, renaming or deleting an entity type changes the class in the ontology at once. *Undo* doesn't bring it back | The same, in MEBN's **Entities**. Deleting asks, and says what goes with it. With item 13, *Undo* brings the class back too | yes, but for *Undo* (13) |

### Triplestore

| Today | Where it goes | Built |
|---|---|---|
| *Database URL* · *Repository Name* | **Address** · **Repository** (picture 8) | partly: the fields; the new words are to build (8) |
| *Connect* | **Connect** | yes |
| Button *ON*/*OFF*, green or red, in the options and in the editor's bar | A word: **Connected** or **Not connected**, in the options and on the **Knowledge base** button (pictures 8 and 11) | yes |
| Field in the editor's bar with the repository's address | At the top of the **Knowledge base** menu, as text | yes |
| Messages: connected · couldn't connect | A note that says what is wrong and what to try (picture 8) | partly: the message; the note beside it is to build (8) |
| Message *Connect to a triplestore first*, when you ask a question | The same case, in the **Ask** panel, with a link to the connection (picture 21) | partly: the message; the link is to build (12) |
| Messages for conditions that a triplestore can't check: *if and only if*, *implies*, *for all*, *there is* and some with *not* | In the **Ask** panel, with the condition and its MFrag, and a link that opens it (picture 13) | partly: the message; the panel is to build (12) |
| *Load* and *Save* facts, which end in an error (*not implemented*) or do nothing | Dropped for a triplestore: they never worked, and the menu hides them | yes |
| *Clear*, with a triplestore: it removes the entities and observations you added in the editor. The triplestore stays as it is | **Clear evidence…** in the same menu. Its question says that the triplestore isn't changed. | yes |

### Protégé's tab, today *OWL2Entities*

| Today | Where it goes | Built |
|---|---|---|
| Protégé's own editor, with its menus | **OWL 2 entities** (picture 16). It isn't redesigned. | yes |
| *Reasoner › Synchronize Reasoner* | **Update what follows from the facts**, above Protégé's editor (picture 16). | to build, 11 |
| The error window *Protégé Error* | The same case, as a sentence with *Details* ([words](#when-something-goes-wrong)) | to build, 11 |

### Questions and answers

| Today | Where it goes | Built |
|---|---|---|
| Ask a question about a PR-OWL 2 model; see the answer's network | **Ask…** and **Beliefs**, MEBN's own (pictures 9, 10 and 11) | yes, except the cases of item 12 |
| *Plugins › Search plug-in suggestion using OWL reasoner*, in the Protégé plug-in | Dropped. When it finds suggestions and you accept, it says *Download Completed!* and downloads nothing. It also seems to be missing from the published plug-in, so few people have seen it. Core's **Plugins** window finds and installs plug-ins | to build, 11; its code is still there |

## Words

The pictures have the words, in English and in Portuguese, and each pair is in `tools/design-mockups/Prowl2Mockups.java` as `t("English", "Português")`. Use them as they are. Where #2217 has a text already, the built one is kept, except these:

| Built | Becomes |
|---|---|
| *{0} is the object* · *{0} é o objeto* | *{0} is its value (object)* · *{0} é o valor dela (objeto)* in the panel; the table keeps the short one |
| *PR-OWL 2 adaptive reasoner* | *In the ontology (PR-OWL 2)* · *Na ontologia (PR-OWL 2)* |
| *Protégé reasoners (for PR-OWL 2)* | *In the ontology, with Protégé's reasoner* · *Na ontologia, com o raciocinador do Protégé* |
| *Triplestore Reasoner* | *In a triplestore (PR-OWL 2 RL)* · *Em um triplestore (PR-OWL 2 RL)* |
| *PowerLoom* | *In evidence files (PowerLoom)* · *Em arquivos de evidências (PowerLoom)* |
| *Database URL* · *Repository name* | *Address* · *Repository* — *Endereço* · *Repositório* |
| *Remove the link between…? …This can't be undone.* | No question, once *Undo* covers it |

New, and not in a picture:

| English | Português |
|---|---|
| {0} have no place in the order. · Put them in order | {0} não têm lugar na ordem. · Pôr em ordem |
| The state {0} of {1} couldn't be read, so its table may not fit. | Não foi possível ler o estado {0} de {1}, então a tabela dele pode não servir. |
| {0} was read without the type above it. · {0} were read as separate types. | {0} foi lido sem o tipo acima dele. · {0} foram lidos como tipos separados. |
| {0} were read as ordinary nodes, so don't trust the answers. The MEDG plug-in reads them. | {0} foram lidos como nós comuns, então não confie nas respostas. O plug-in MEDG sabe lê-los. |
| {0} was read with parts missing. Save over it? · Save over it | {0} foi lido com partes faltando. Salvar por cima? · Salvar por cima |
| PR-OWL 1 model written in OWL 2 | Modelo PR-OWL 1 escrito em OWL 2 |

The numbers in the pictures come from the plug-ins' own examples: *VehicleIdentification* (96.8 %, with PR-OWL 2 1.1.1) and *FraudInPublicProcurement* (70.1 %, with PR-OWL 2 RL 1.0.11, from the example's files in memory).
The case that nothing answers at the address is an illustration.

## For whoever builds it

- **Where it is built** ([the Uber TL's ruling](https://github.com/UnBBayes/unbbayes/issues/1438#issuecomment-8225893337)): in the text-mode module, *PR-OWL 2*, the one that stays when the two become one (#344). Items 4 to 7 are parts of the editor, so they go into the
  **shared package** that #2217 made, `unbbayes.gui.mebn.plugin.ontology`, behind `ModelOntology`, which both plug-ins implement.
- **With only *PR-OWL 2 Protégé* installed,** nothing of today is lost:

    | Items | What they get |
    |---|---|
    | 4 to 7, 10 and 12 | The same as with *PR-OWL 2*, because these belong to the shared package, the editor and the *Ask* panel |
    | 8 | The new names and the one list of reasoners (picture 7), in that plug-in's own options, **and the safe save** (picture 15): today this plug-in too writes the `.owl` in place |
    | 11 | Theirs alone |
    | 1, 2 and 9 | As today, until #344: the facts are used after *In the ontology, with Protégé's reasoner* is chosen in the options, and saving asks for the format |
- **Item 4 needs one more extension point.** A plug-in can replace the panel of its own kinds of node. Here it adds a part inside MEBN's panel of a resident node.
- **Items 4 and 5** replace the two old windows (`PropertySelectionDialog`, `ArgumentMappingDialog`) that `askProperty` and `askArguments` still open.
- **Item 8:** the words of the menu come from `KnowledgeBaseSection`, which only the triplestore implements. PR-OWL 2 needs its own, for *this ontology* and for the separate file's name.
- **Item 12:** the engine already stops with the condition and its MFrag (`ConditionNotAnsweredException`). The panel needs them, not a new check.
- **Item 3** comes with Core's part, [#2223](https://github.com/UnBBayes/unbbayes/issues/2223) and [#3183](https://github.com/UnBBayes/unbbayes/issues/3183), which is in 5.0. Each of the three plug-ins says what it recognises and its plain name.

## Key decisions

**D1. Facts in the ontology are used on opening; an ontology without facts keeps MEBN's own knowledge base.** So nobody loads what is already there, and the `.plm` files beside a model still work.

| Option | Good | Bad |
|---|---|---|
| **Use the ontology only when it has facts (chosen)** | Nothing to load; old evidence files still work | Two cases to explain |
| Always use the ontology | One rule | `.plm` files beside a model stop working |
| Ask each time | Nothing by surprise | A question whose answer is in the file |

**D2. The options say where the facts are, not which reasoner.** People know where their facts are. The plug-in's name is in brackets, for who looks for it.

**D3. A missing match is suggested, never filled in by itself.** With one argument, the subject is the likely answer, but a wrong guess would change answers without a word.

**D4. Imports go only into the model's own ontology.** Only that one is saved. Writing into other people's ontologies would be a new function, with its own risks.

**D5. *Remove the link* doesn't ask, and removing an import does.** The first can be undone, once item 13 is built. Until then it asks.

**D6. Protégé's editor isn't redesigned.** It is another project's program. We design its frame.

## Risks and open questions

- **Large ontologies.** Counting what an import brings, and which of its names the model uses, must not hold up the opening. The cards can show the counts when they are ready.
- **An MFrag without positions (item 10).** No code that arranges it was found. If the editor does it already, only the status line is left.
- **Undo for the ontology's part** (item 13) isn't there yet, and its cost isn't known. It doesn't hold 5.0: until it is ready, the questions stay. What is saved after an *Undo* does hold it.
- **To check while building:** a node that is pasted keeps its link and its arguments; a type can't take the name of a class that is there already, so that no class loses what the ontology says about it.
- **Observations of a relation between three things** were once found when loaded and not when asked ([#250](https://github.com/UnBBayes/unbbayes/issues/250), of 2016). Item 5 lets people make such links easily, so check it first.
- **New property…**, **Add…** and **Remove…** are the only new functions here. They can wait: with Protégé, its own editor does this.

## Plan

The order is by what helps most. A to D are for Core 5.0. The Uber TL confirms the list after the review.

| Phase | Builds (items of #4794) | Done when |
|---|---|---|
| **A. Open and ask** | 1 facts used on opening · 2 what was read, what to look at · 8 options by where the facts are, and one way to save them | *VehicleIdentification* is opened and *Tracked* is asked without touching an option; *ProcurementRedFlags* still loads its `.plm` |
| **B. Properties** | 4 the property in the node's panel · 5 arguments in the panel, with a suggestion · 6 the list beside the table, a node without a mouse · **13, new:** *Undo* with the ontology's part | The three nodes to look at in *VehicleIdentification* are settled with the keyboard only, saved, and opened again with the same links. First of all: what is saved after an *Undo* ([behaviour](#behaviour-keyboard-and-accessibility)) |
| **C. A triplestore's problems** | 12 the condition named, with its link; *Connect first* with its link | Both cases are shown in *Ask*, and the link lands on the condition or on *Address* |
| **D. Open as, save as** | 3 asked by content, with plain names (with #2223) · 9 *Save as…* · 10 arranging | A file that only one plug-in recognises opens without a question. Pictures 2, 12 and 17 match, in both themes and both languages |
| **E. May come after 5.0** | 7 imports as a drawing · 11 Protégé's tab | Until then *Imports* is the list that #2217 built, and *Reasoner › Synchronize Reasoner* stays in Protégé's menu |

**Item 13 is new in this page**, and items 2, 8 and 9 grew: the reading warnings, one way to save, and the links in a refused save. **In every phase**, the texts come in English and in Portuguese ([#602](https://github.com/UnBBayes/unbbayes/issues/602)), and the options page is read in the dark theme too
([#3476](https://github.com/UnBBayes/unbbayes/issues/3476), closed by phase A).

In each phase, the tutorial's pictures ([#3815](https://github.com/UnBBayes/unbbayes/issues/3815)) are taken again, in English and in Portuguese.

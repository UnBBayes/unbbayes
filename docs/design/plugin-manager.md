# The plug-in manager

**Status:** In review · **Issue:** [#1788](https://github.com/UnBBayes/unbbayes/issues/1788) ·
**Ships with:** Core 5.0 · **Updated:** 2026-12-24

## Problem

To add a plug-in today, a person finds its ZIP on a releases page, looks up which other ZIPs it needs, and unzips them in the right
folder. Nothing says that a newer version exists. With Core 5.0 it gets worse: every plug-in made for UnBBayes 4 stops loading
([#2395](https://github.com/UnBBayes/unbbayes/issues/2395)), and each one would have to be replaced by hand.

## Goals and non-goals

- **Goals:** see what is installed and what it does. Install, update and remove a plug-in without knowing what a ZIP or a folder is.
  After the move to 5.0, update everything with one click. Never run a file that isn't the one we published.
- **Non-goals:** installers and app stores, an update of UnBBayes itself, plug-ins published by other people, signatures.

## Who it is for

A student, a teacher or a researcher who wants one more kind of model, or who just moved to UnBBayes 5. They know what they want to do
("learn a network from a table"), not the name of a file.

## The window

*Plugins › Manage plug-ins…* opens it. *Reload Plugins* stays in the menu. The versions and sizes in the pictures are examples.

![The plug-in manager over the Core 5.0 window: three updates on top, then the supported plug-ins](../assets/design/plugin-manager/light/01-installed.png#only-light)
![The plug-in manager over the Core 5.0 window: three updates on top, then the supported plug-ins](../assets/design/plugin-manager/dark/01-installed.png#only-dark)

- **Installed** has what this computer has. The groups come in this order, and an empty group isn't shown: *Need your attention*, *Not updated* (or
  *Not changed*), *Updating*, *After the restart*, *Changed at this start*, *Updates*, *Supported*, *Experimental*, *Added by hand*. A plug-in is in one group only, the first that fits.
- **More plug-ins** has what can be added, under *Supported* and *Experimental*.
- A row has the name, the version, a label, one sentence on what it does, a link to its page, and its buttons. The label is *Comes with UnBBayes*, *Newer than the one
  that came with UnBBayes*, *Experimental* or *Added by hand*. Under the title *Experimental* the label isn't repeated.
- *Comes with UnBBayes* means that the plug-in is in the download. It can be updated, not removed.
- UnBBayes' own parts, such as `unbbayes.core` and `unbbayes.io.NetIO`, are plug-ins inside, but they aren't listed.

**Search** looks in the names, the sentences and the technical names of both views. The matches of the open view come first, and those of the other view follow under its name, with
their buttons. So nobody reads that a plug-in doesn't exist when it is one click away.

![Markov typed under Installed: nothing installed matches, and Markov logic networks is shown below with Install](../assets/design/plugin-manager/light/09-search.png#only-light)
![Markov typed under Installed: nothing installed matches, and Markov logic networks is shown below with Install](../assets/design/plugin-manager/dark/09-search.png#only-dark)

**The other way in.** On the start page, *Other kinds of model…* ends with a line *More plug-ins…*, which opens this window at that view. So *Other kinds of model…* no longer hides when no
plug-in is there.

### Supported and experimental

Of the 27 published plug-ins, 16 are supported and come with UnBBayes. The other 11 are experimental: the 10 of the release list, and MEBN Learning, which has releases of its own and is called a preview
in its tutorial. The window says what each word means, once,
under the title of the group:

- **Supported:** *Tested with every release of UnBBayes. Each has a tutorial.*
- **Experimental:** *They start with this UnBBayes and have a short page to try them. They can still change, and some parts may not work.*

![The experimental plug-ins, each with its sentence, a link to try it and Install](../assets/design/plugin-manager/light/02-more.png#only-light)
![The experimental plug-ins, each with its sentence, a link to try it and Install](../assets/design/plugin-manager/dark/02-more.png#only-dark)

An edition with fewer plug-ins ([#1787](https://github.com/UnBBayes/unbbayes/issues/1787)) needs nothing new: what isn't in its download
is under *More plug-ins*, still under *Supported*.

**MEBN Learning has an *Install* of its own.** *Install* in this window adds the plug-in. The one inside MEBN Learning comes later and installs the separate program that does the learning. Its sentence here says so.

## What each action does

**Install.** The row changes to *Downloading, 3 of 8 MB* with a bar. The file is checked, and then the plug-in waits for the restart. When it needs a
plug-in that isn't there, that one is installed too, and the row says so before the click: *Also installs Learning.*

**Update, Update all.** *Update all* takes every plug-in that has a newer version for this UnBBayes. The number on the button says how
many. When a new version needs a newer version of another plug-in, the row says *Also updates Learning.* One that fails doesn't stop the others, except those that need it. The new version goes to UnBBayes 5's folder in the user's home, also for a plug-in that came with
UnBBayes, because the program's folder can't be written to. A copy for UnBBayes 4 stays where it is, see [UnBBayes 4 beside 5](#unbbayes-4-beside-5).

![Three plug-ins being updated: one ready, one downloading, one waiting](../assets/design/plugin-manager/light/03-updating.png#only-light)
![Three plug-ins being updated: one ready, one downloading, one waiting](../assets/design/plugin-manager/dark/03-updating.png#only-dark)

**Remove.** No question, because *Undo* is there until the restart. There is one exception: when other plug-ins need it, see below.

**Go back to 2.0.0.** For a plug-in that came with UnBBayes and was updated. It removes the newer copy, so the one that came with
UnBBayes is used again.

**Restart.** Nothing changes in the running program. The strip at the bottom says what is waiting, and each row has **Undo**.
**Restart UnBBayes** asks about unsaved work with the question of *Quit*, and then starts UnBBayes again. **Later** closes the
window, and the changes are made at the next start. *Reload Plugins* doesn't load what waits here. Where UnBBayes can't start itself again, the button is **Quit UnBBayes** and the
strip says *Start it again to use the changes.*

![After the changes: two updated, one new, one removed, and the button to restart](../assets/design/plugin-manager/light/04-restart.png#only-light)
![After the changes: two updated, one new, one removed, and the button to restart](../assets/design/plugin-manager/dark/04-restart.png#only-dark)

**After the restart,** the window opens again at *Installed* and says what changed, where to find a new plug-in, and what couldn't be done. After **Later**, the next start doesn't open it.
The status bar then says *3 plug-ins were changed.* with a link **Show**. The rows go back to their usual groups when the window is closed.

![After the restart: one plug-in not changed because a file was in use, one installed, one updated, one removed with two files kept](../assets/design/plugin-manager/light/10-done.png#only-light)
![After the restart: one plug-in not changed because a file was in use, one installed, one updated, one removed with two files kept](../assets/design/plugin-manager/dark/10-done.png#only-dark)

### Plug-ins that need each other

| Case | What happens |
|---|---|
| Removing one that others need | One question that names them all: *Remove Learning and 2 others?* with **Remove all 3** and **Cancel**. For two in all, the button is **Remove both** |
| A new version needs a newer version of another plug-in | Both are updated. The row says *Also updates Learning.* before the click |
| *Go back* while another plug-in needs the newer version | The button is off, and the row says why: *MEDG needs 2.0.1.* |
| *Undo* on one that brought others | The others are undone too, unless another waiting plug-in needs them |
| *Undo* on one that another waiting plug-in needs | Both are undone. The row says so before the click: *Undo also takes back Data mining.* |
| A download fails, and another plug-in in the same *Update all* needs it | That one isn't changed either: *Not updated, because it needs Learning 2.1.0.* The versions in use stay as they are |

What waits is always a set that works together. UnBBayes checks the whole set before the restart, not one plug-in at a time.

### UnBBayes 4 beside 5

Some people keep UnBBayes 4 for a while, for example for a course. It reads its plug-ins from `~/.unbbayes/plugins`. If UnBBayes 5 changed that folder, *Update all* would take MEBN away from UnBBayes 4, because MEBN 2.0 needs UnBBayes 5.
So **UnBBayes 5 doesn't change what UnBBayes 4 uses:**

- **UnBBayes 5 has a folder of its own,** `~/.unbbayes/5/plugins`. *Install* and *Update* write only there, and **Open my plug-ins folder** opens it. A later major version gets its own too.
- **It still looks into today's folder,** `~/.unbbayes/plugins`. A plug-in there that it can use is loaded. One made for UnBBayes 4 is named at the first start and offered as an update.
- **After the update, the copy for UnBBayes 4 stays.** It isn't named and isn't counted. A quiet line says *1.24.0 is for UnBBayes 4. This UnBBayes doesn't use it.*, with **Remove 1.24.0** for those who don't have UnBBayes 4 any more.
- **Only a click on *Remove* takes something out of today's folder,** and then it goes to `kept`. *Update*, *Go back* and the clean-up never touch that folder.
- ***Remove* on a plug-in that has a copy for UnBBayes 4 too** takes only the one that UnBBayes 5 uses. The plug-in goes back to *More plug-ins*, and the copy that stays isn't named at later starts, because the user has decided.
- **With `-Dunbbayes.user.plugins=FOLDER`** UnBBayes uses that folder only, as today. There too, *Update* and the clean-up leave a copy for UnBBayes 4 in place.

### Files of the user in a plug-in's folder

People do have files there. The tutorials open models in a plug-in's `examples` folder, and *Save* writes there. Markov logic networks can read its database settings from its own folder.

- **Nothing in this window deletes a file that the user made or changed.** Before a folder goes, by *Remove*, *Update*, *Go back* or the clean-up of an older copy, UnBBayes looks for files that were added or changed since the installation. It moves them to
  `~/.unbbayes/kept/<plug-in>-<version>`, and the row says *2 files of yours in its folder were kept.* with **Show the files**.
- When UnBBayes can't tell, as for a copy added by hand, it moves the whole folder there, and the row names the place.
- **A kept model has to open.** An OOBN or MSBN example is a folder with one file for each class or section. So when a file in a folder inside `examples` was added or changed, that whole folder is kept, and not only the file.
- **Nothing in `kept` is written over.** When `<plug-in>-<version>` is already there, the next one is `<plug-in>-<version>-2`, then `-3`. UnBBayes never deletes anything in `kept`.

## When something is wrong

### The first start of UnBBayes 5

One message names every plug-in that was refused and that no newer copy replaces. **Update all** opens the manager and starts there. **Later** closes it. *Manage plug-ins…*
opens the manager at *Need your attention*. A plug-in for which UnBBayes knows no version for UnBBayes 5 is named too, with *ask its author*, and *Update all* doesn't count it.

![The message at the start: five plug-ins need a newer version, four have one](../assets/design/plugin-manager/light/08-refused.png#only-light)
![The message at the start: five plug-ins need a newer version, four have one](../assets/design/plugin-manager/dark/08-refused.png#only-dark)

**Which plug-ins the message names,** at this start and at every other one ([the Uber TL's rule](https://github.com/UnBBayes/unbbayes/pull/3915#issuecomment-8049792964), for each plug-in, over all the folders that UnBBayes 5 looks into):

| What UnBBayes finds | Message at the start | Row in the window |
|---|---|---|
| The newest copy is in use, and an older one is left out, also one made for UnBBayes 4. Example: MEBN 1.24.0 in today's folder, and 5.0 brings 2.0.0 | Not named, not counted | In its usual group: the older copy isn't used, or is for UnBBayes 4, with **Remove 1.24.0** |
| The newest copy can't be used, and an older one is in use in its place | Named: which one can't be used, why, and which one is in use | The same, under *Need your attention* |
| No copy can be used | Named once, with its newest version | The same, under *Need your attention* |

A plug-in that needs a refused one is in the last row only if no usable copy of the one it needs is there. This narrows *every refused plug-in* in [#2395](https://github.com/UnBBayes/unbbayes/issues/2395). The console still has a line for each copy.

- **Plug-ins in the folder of the old UnBBayes aren't seen.** Until now the guides said to unzip a plug-in inside the UnBBayes folder, and 5.0 comes in a new one. UnBBayes doesn't search the disk for the old one. *What's new* and the
  migration guide ([#1050](https://github.com/UnBBayes/unbbayes/issues/1050)) say in one line: *Plug-ins that you had put in the old UnBBayes folder: add them again under Plugins › Manage plug-ins… › More plug-ins.* The install page and the tutorials then use this window, not a ZIP.
- The message comes back at a start only when the list of plug-ins with a problem has changed. Until then, the menu item shows
  the number: *Manage plug-ins… (5)*.
- Without internet, the right side is empty and the blue button is **Manage plug-ins…**.
- Other problems, such as a missing plug-in or a newest copy that can't be used, are in the same message, with the reason under each name. Its title is then *{0} plug-ins need your attention*. There is never a second
  message at the same start.

### Too old, too new, and two versions

![Three plug-ins that need attention, each with one sentence, and below them an older copy that isn't used](../assets/design/plugin-manager/light/05-problems.png#only-light)
![Three plug-ins that need attention, each with one sentence, and below them an older copy that isn't used](../assets/design/plugin-manager/dark/05-problems.png#only-dark)

- **Made for UnBBayes 4:** not in use. The button updates it, if there is a version. If not, the row says so.
- **Two versions of one plug-in** ([#3421](https://github.com/UnBBayes/unbbayes/issues/3421)): the newest is in use, wherever it is. That isn't a problem, so the plug-in stays in its usual group. A line says which copy isn't used, and the button removes that one. The manager removes
  older copies that it installed itself, so this line is for copies added by hand and for those in today's folder.
- **The same version twice:** the one in UnBBayes' own folder is in use. The line says *It is installed twice. One is enough.*
- **The newest needs a newer UnBBayes:** the row and the message at the start say which version it needs and which one is in use instead.
- A newer version that needs a newer UnBBayes is never offered as an update. The row of the plug-in says *2.2.0 needs UnBBayes 5.1*, with a
  link to the download page.
- **A plug-in unzipped by hand into UnBBayes' own folder** is *Added by hand* too, because UnBBayes knows what was in its download. When that folder can't be written to, **Remove** is off, and the row says *It is in the program's folder:* with
  the path as a link.
- **A plug-in that became part of another** (such as PRM - RU, [#2212](https://github.com/UnBBayes/unbbayes/issues/2212)): the row says *PRM - RU is now part of PRM.* and its button is **Replace**. *Update all* does it too.

### A change that fails at the restart

The files are exchanged when UnBBayes starts, before any plug-in is loaded. When a file is in use or can't be written, that plug-in and those that need it stay as they were, and work. There is one window at the start, not two:

- After **Restart UnBBayes**, this window opens anyway and says it under *Not changed*. The start message doesn't come.
- After **Later**, the start message says it, together with other problems: *1 change couldn't be made*, with the reason under the name.

The change isn't lost: UnBBayes tries it again at each start, until it works or the user clicks **Don't update** (or **Don't install**,
**Don't remove**). It is under *Not changed* until then.

**With a second UnBBayes open,** the changes can't be made safely. **Restart UnBBayes** is then off, and the strip says *Close the other UnBBayes first.* When the last one is closed and UnBBayes is started again, the changes are made.

### A check that fails

The file is compared with the fingerprint (SHA-256) that was published with it. If they differ, the file is deleted and the old version stays.
**Tell us** opens a new issue on GitHub in the browser, with the plug-in and the two versions filled in. The person reads it and sends it.

![One plug-in was not updated because its file is not the published one; the other two were](../assets/design/plugin-manager/light/06-check-failed.png#only-light)
![One plug-in was not updated because its file is not the published one; the other two were](../assets/design/plugin-manager/dark/06-check-failed.png#only-dark)

### No internet

The names and sentences come with UnBBayes, so *Installed* works as always and *More plug-ins* can still be read. The versions and *Install* need the internet.

Not every failure is the internet:

- GitHub answers with an error, or the list can't be read: *The list of plug-ins can't be read right now. Try again later.*
- The list has a newer format than this UnBBayes knows: *This UnBBayes is too old for the list of plug-ins. Update UnBBayes.* with a link to the download page. *Installed* works as always.

![Without internet: one line, Try again, and Install is off](../assets/design/plugin-manager/light/07-offline.png#only-light)
![Without internet: one line, Try again, and Install is off](../assets/design/plugin-manager/dark/07-offline.png#only-dark)

### Other states

| State | What is seen |
|---|---|
| Loading | *Installed* is there at once. The foot says *Checking for updates…* and nothing moves under the pointer: *Updates* appears when the check ends |
| Everything is up to date | No *Updates* group. The foot says *Everything is up to date* |
| Nothing left to add | *More plug-ins* says *You have every plug-in.* |
| Search finds nothing in either view | *No plug-in matches “{0}”.* and **Clear search** |
| The connection breaks during a download | The row says *The download stopped.* and has **Try again** |
| The folder can't be written, or the disk is full | *UnBBayes couldn't save the plug-in in {0}.* and the reason in one sentence. The old version stays |
| Closing during a download | The same as **Cancel**: what is ready stays, the rest isn't installed |
| Two UnBBayes are open | The second one says that changes are waiting, and has no buttons that change plug-ins. No restart until one is closed |

## Portuguese

![O gerenciador de plug-ins em português: três atualizações](../assets/design/plugin-manager/light/01-installed-pt.png#only-light)
![O gerenciador de plug-ins em português: três atualizações](../assets/design/plugin-manager/dark/01-installed-pt.png#only-dark)
![Os plug-ins experimentais em português](../assets/design/plugin-manager/light/02-more-pt.png#only-light)
![Os plug-ins experimentais em português](../assets/design/plugin-manager/dark/02-more-pt.png#only-dark)
![Os plug-ins que precisam de atenção, em português](../assets/design/plugin-manager/light/05-problems-pt.png#only-light)
![Os plug-ins que precisam de atenção, em português](../assets/design/plugin-manager/dark/05-problems-pt.png#only-dark)
![O aviso ao abrir, em português](../assets/design/plugin-manager/light/08-refused-pt.png#only-light)
![O aviso ao abrir, em português](../assets/design/plugin-manager/dark/08-refused-pt.png#only-dark)

## Every function has a place

| Function | From | Where it is |
|---|---|---|
| List the published plug-ins, with version and description | [#1788](https://github.com/UnBBayes/unbbayes/issues/1788) | Both views, one row each |
| Show which come with UnBBayes and which were installed | #1788 | *Comes with UnBBayes*, *Experimental*, *Added by hand* on the row |
| Install into the user's folder, now one for each major version, after the SHA-256 check, and refuse on a mismatch | #1788 | **Install**; [A check that fails](#a-check-that-fails) |
| Remove a plug-in that the user installed | #1788 | **Remove**, with **Undo** until the restart |
| Update all, and name those with no version for this UnBBayes | #1788, [#3358](https://github.com/UnBBayes/unbbayes/issues/3358) | **Update all**; the start message; *Need your attention* |
| A newer version replaces the one that came with UnBBayes, and this can be seen | #1788 | *Newer than the one that came with UnBBayes*, and **Go back to {0}** |
| An older or equal copy is skipped | #1788, [#3421](https://github.com/UnBBayes/unbbayes/issues/3421) | A quiet line in its usual group. No message at the start |
| The newest version can't be used | #3421 | The row and the start message name it and say which one is in use |
| Refused plug-ins at the start of 5.0, all in one message, with versions | [#2395](https://github.com/UnBBayes/unbbayes/issues/2395) | [The first start of UnBBayes 5](#the-first-start-of-unbbayes-5) |
| A plug-in that needs a refused or missing one | #2395 | The row says which one is missing. **Install {0}** or **Update {0}** is its button |
| The problem sentences in two languages | [#2922](https://github.com/UnBBayes/unbbayes/issues/2922) | [Words](#words) |
| A restart, when one is needed | #1788 | The strip at the bottom |
| Plug-ins that depend on each other in a circle | #2395 | One general sentence, because only authors will see it |
| Which loader is used, a setting | #2395 | Not in this window: it is for developers |
| UnBBayes 4 on the same computer keeps its plug-ins | review of this page | [UnBBayes 4 beside 5](#unbbayes-4-beside-5) |
| Another folder for the user's plug-ins (`-Dunbbayes.user.plugins`) | today | **Open my plug-ins folder** opens that one, and *Install* uses it |
| MEBN Learning, with releases of its own | today | *More plug-ins*, under *Experimental* |
| A plug-in merged into another | [#2212](https://github.com/UnBBayes/unbbayes/issues/2212) | **Replace** |
| Several plug-ins in one ZIP | today | One row for each ZIP, with the name of the main plug-in |
| Add a plug-in by hand, as today | today | **Open my plug-ins folder** |
| Reload Plugins | today | Stays in the menu. It doesn't load what waits for the restart |
| Today's window for plug-in problems | today | Replaced by the start message and *Need your attention* |
| Editions with fewer plug-ins | [#1787](https://github.com/UnBBayes/unbbayes/issues/1787) | *More plug-ins*, under *Supported* |

## Words

These names are used everywhere: in this window, in the release notes, in the docs, and as the captions of [#3260](https://github.com/UnBBayes/unbbayes/issues/3260). The Protégé plug-in is *PR-OWL 2 in Protégé*, and *PR-OWL 2* alone is the text mode.

| Plug-in | English | Português |
|---|---|---|
| `unbbayes.prs.mebn` | **MEBN** · Models of many things and how they relate, in PR-OWL files. | **MEBN** · Modelos de muitas coisas e das relações entre elas, em arquivos PR-OWL. |
| `unbbayes.prs.mebn.ontology.prowl2.textmode` | **PR-OWL 2** · Keeps a MEBN model and its facts in one ontology. | **PR-OWL 2** · Guarda um modelo MEBN e seus fatos em uma só ontologia. |
| `unbbayes.gui.mebn.ontology.protege` | **PR-OWL 2 in Protégé** · Edits the ontology of a MEBN model with Protégé. | **PR-OWL 2 no Protégé** · Edita a ontologia de um modelo MEBN com o Protégé. |
| `unbbayes.prs.mebn.simulation.sampling.GibbsSampling` | **Gibbs sampling for MEBN** · Approximate answers for large MEBN questions. | **Amostragem de Gibbs para MEBN** · Respostas aproximadas para perguntas MEBN grandes. |
| `unbbayes.prs.mebn.ssbn.noisymax` | **Noisy-MAX for MEBN** · Faster answers when a node has many independent causes. | **Noisy-MAX para MEBN** · Respostas mais rápidas quando um nó tem muitas causas independentes. |
| `unbbayes.learning` | **Learning** · Learns a network from a table of data. | **Aprendizagem** · Aprende uma rede a partir de uma tabela de dados. |
| `unbbayes.learning.incrementalLearning` | **Incremental learning** · Improves a network's tables with new data. | **Aprendizagem incremental** · Melhora as tabelas de uma rede com novos dados. |
| `unbbayes.simulation.montecarlo.sampling` | **Logic sampling** · Draws example cases from a network. | **Amostragem lógica** · Sorteia casos de exemplo de uma rede. |
| `unbbayes.simulation.likelihoodweighting.inference` | **Likelihood weighting** · Approximate beliefs, best when the evidence is not rare. | **Ponderação pela verossimilhança** · Crenças aproximadas, melhor quando a evidência não é rara. |
| `unbbayes.simulation.sampling.GibbsSampling` | **Gibbs sampling** · Approximate beliefs, for networks too large for exact answers. | **Amostragem de Gibbs** · Crenças aproximadas, para redes grandes demais para respostas exatas. |
| `unbbayes.prs.msbn` | **Multiply sectioned networks** · Cuts a very large network into parts that share nodes. | **Redes multisseccionadas** · Corta uma rede muito grande em partes que compartilham nós. |
| `unbbayes.prs.oobn` | **Object-oriented networks** · Draw a small network once and use it many times. | **Redes orientadas a objetos** · Desenhe uma rede pequena uma vez e use-a muitas vezes. |
| `unbbayes.oobn.resources.ja` | **Japanese for object-oriented networks** · The words of that plug-in in Japanese. | **Japonês para redes orientadas a objetos** · Os textos desse plug-in em japonês. |
| `unbbayes.prs.bn.incrementalJT` | **Incremental junction tree** · Recalculates only what changed when you edit a network. | **Árvore de junção incremental** · Recalcula só o que mudou quando você edita uma rede. |
| `…JunctionTreeLPEAlgorithm` | **Most likely combination** · Finds the most and the least likely combination of states. | **Combinação mais provável** · Encontra a combinação de estados mais provável e a menos provável. |
| `…NoisyMax` | **Noisy-MAX tables** · Fills in a large table from a few numbers for each cause. | **Tabelas Noisy-MAX** · Preenche uma tabela grande com poucos números para cada causa. |
| `unbbayes.datamining` | **Data mining** · Predicts one column of a table from the others, with trees, rules and neural networks. | **Mineração de dados** · Prevê uma coluna de uma tabela a partir das outras, com árvores, regras e redes neurais. |
| `unbbayes.learning.mebn` | **MEBN Learning** · Learns a MEBN model from tables of data. Needs a program that it helps you install. | **Aprendizagem MEBN** · Aprende um modelo MEBN a partir de tabelas de dados. Precisa de um programa que ele ajuda a instalar. |
| `unbbayes.prs.mln` | **Markov logic networks** · Rules with weights, such as “friends of smokers smoke”. Needs a PostgreSQL server. | **Redes lógicas de Markov** · Regras com pesos, como “amigos de fumantes fumam”. Precisa de um servidor PostgreSQL. |
| `unbbayes.prs.medg` | **MEDG** · Adds decisions to a MEBN model. | **MEDG** · Acrescenta decisões a um modelo MEBN. |
| `unbbayes.metaphor` | **Metaphor** · A simple front for a diagnosis network. | **Metáfora** · Uma tela simples para uma rede de diagnóstico. |
| `unbbayes.metaphor.afin` | **Metaphor AFIN** · A second version of the simple front, for any network. | **Metáfora AFIN** · Uma segunda versão da tela simples, para qualquer rede. |
| `unbbayes.gui.mebn.prowl2rl` | **PR-OWL 2 RL** · PR-OWL 2 for very many facts. Needs a GraphDB server. | **PR-OWL 2 RL** · PR-OWL 2 para muitos fatos. Precisa de um servidor GraphDB. |
| `unbbayes.prs.prm` | **PRM** · Puts probabilities on the tables of a database. | **PRM** · Põe probabilidades nas tabelas de um banco de dados. |
| `unbbayes.prs.prm2` | **PRM - RU** · PRM for a database server, where the links can be uncertain too. | **PRM - RU** · PRM para um servidor de banco de dados, em que as ligações também podem ser incertas. |
| `unbbayes.prs.sbn.plugin` | **Subjective networks** · Beliefs that also say how much data is behind them. | **Redes subjetivas** · Crenças que também dizem quantos dados há por trás delas. |
| `unbbayes.model.umpst` | **UMP-ST** · Writes down what a MEBN model is for, before you build it. | **UMP-ST** · Registra para que serve um modelo MEBN, antes de construí-lo. |

The window. What the Portuguese pictures show isn't repeated here.

| Where | English | Português |
|---|---|---|
| Menu | Manage plug-ins… | Gerenciar plug-ins… |
| Group | Not updated | Não atualizado |
| Group | Not changed | Não alterado |
| Group | Updating {0} plug-ins | Atualizando {0} plug-ins |
| Group | After the restart | Depois de reiniciar |
| Group | Changed at this start | Alterados ao abrir |
| Buttons | Undo · Restart UnBBayes · Quit UnBBayes · Later | Desfazer · Reiniciar o UnBBayes · Sair do UnBBayes · Depois |
| Buttons | Cancel · Try again · Tell us · Clear search | Cancelar · Tentar de novo · Avisar · Limpar busca |
| Foot | What is already updated is kept if you cancel. | O que já foi atualizado fica, se você cancelar. |
| Foot | Restart to use the changes: {0} updated, {1} new, {2} removed. (a count of zero is left out) | Reinicie para usar as mudanças: {0} atualizados, {1} novos, {2} removidos. |
| Foot | Checking for updates… | Verificando atualizações… |
| Foot | Everything is up to date | Tudo está atualizado |
| Row | Downloading, {0} of {1} MB | Baixando, {0} de {1} MB |
| Row | Waiting | Na fila |
| Row | Checked and ready | Verificado e pronto |
| Row | Updated. Until the restart, {0} is in use. | Atualizado. Até reiniciar, a versão {0} continua em uso. |
| Row | Installed. It appears after the restart. | Instalado. Aparece depois de reiniciar. |
| Row | Goes away at the restart. Your files stay. | Sai ao reiniciar. Seus arquivos ficam. |
| Row | The file that arrived isn't the one we published, so it was deleted. You still have {0}. Try again. If it happens again, tell us. | O arquivo recebido não é o que publicamos, por isso foi apagado. Você continua com a {0}. Tente de novo. Se acontecer outra vez, avise-nos. |
| Row, a new plug-in | The file that arrived isn't the one we published, so it was deleted. Try again. If it happens again, tell us. | O arquivo recebido não é o que publicamos, por isso foi apagado. Tente de novo. Se acontecer outra vez, avise-nos. |
| Row | Also installs {0}. | Instala também: {0}. |
| Row | {0} needs UnBBayes {1}. | A versão {0} precisa do UnBBayes {1}. |
| Row | Version {0} needs UnBBayes {1}, so {2} is in use. | A versão {0} precisa do UnBBayes {1}, por isso a {2} está em uso. |
| Row | Also updates {0}. | Atualiza também: {0}. |
| Row | {0} needs {1}. (*Go back* is off) | {0} precisa da {1}. |
| Row | Undo also takes back {0}. | Desfazer também cancela: {0}. |
| Row | Not updated, because it needs {0} {1}. | Não atualizado, porque precisa de {0} {1}. |
| Row | An older copy, {0}, is in your folder. It isn't used. | Há uma cópia mais antiga, a {0}, na sua pasta. Ela não é usada. |
| Row | {0} is for UnBBayes 4. This UnBBayes doesn't use it. | A {0} é para o UnBBayes 4. Este UnBBayes não a usa. |
| Row | It is installed twice. One is enough. | Está instalado duas vezes. Uma basta. |
| Row | It is in the program's folder: {0} | Está na pasta do programa: {0} |
| Row | {0} is now part of {1}. · Replace | {0} agora faz parte de {1}. · Substituir |
| Row | The download stopped. | O download parou. |
| Row | UnBBayes couldn't save the plug-in in {0}. | O UnBBayes não conseguiu salvar o plug-in em {0}. |
| Remove, two in all | Remove {0} too? | Remover também: {0}? |
| Remove, three or more | Remove {0} and {1} others? | Remover {0} e mais {1}? |
| Remove, three or more | {0} need it and can't work without it. Your files stay. | {0} precisam dele e não funcionam sem ele. Seus arquivos ficam. |
| Remove, three or more | Remove all {0} | Remover os {0} |
| Remove, two in all | {0} needs {1} and can't work without it. Your files stay. | {0} precisa de {1} e não funciona sem ele. Seus arquivos ficam. |
| Remove, two in all | Remove both | Remover os dois |
| Restart | Start it again to use the changes. | Abra-o de novo para usar as mudanças. |
| Restart | Close the other UnBBayes first. | Feche antes o outro UnBBayes. |
| After the restart | Installed. Find it under {0}. | Instalado. Está no menu {0}. |
| After the restart | Updated from {0}. | Atualizado a partir da {0}. |
| After the restart | Removed. | Removido. |
| After the restart | Still {0}, because a file was in use. UnBBayes tries again at the next start. | Continua na {0}, porque um arquivo estava em uso. O UnBBayes tenta de novo quando for aberto. |
| After the restart | {0} files of yours in its folder were kept. · Show the files | {0} arquivos seus que estavam na pasta dele foram guardados. · Mostrar os arquivos |
| After the restart | Don't update · Don't install · Don't remove | Não atualizar · Não instalar · Não remover |
| Status bar | {0} plug-ins were changed. Show | {0} plug-ins foram alterados. Mostrar |
| Start page | More plug-ins… | Mais plug-ins… |
| Search | No installed plug-in matches “{0}”. · In More plug-ins · In Installed | Nenhum plug-in instalado corresponde a “{0}”. · Em Mais plug-ins · Em Instalados |
| No internet | UnBBayes can't reach the internet. The plug-ins you have keep working. | O UnBBayes não consegue acessar a internet. Os plug-ins que você tem continuam funcionando. |
| List | The list of plug-ins can't be read right now. Try again later. | Não é possível ler a lista de plug-ins agora. Tente mais tarde. |
| List | This UnBBayes is too old for the list of plug-ins. Update UnBBayes. | Este UnBBayes é antigo demais para a lista de plug-ins. Atualize o UnBBayes. |
| Empty | You have every plug-in. | Você tem todos os plug-ins. |
| Search | No plug-in matches “{0}”. | Nenhum plug-in corresponde a “{0}”. |
| Problem | It needs {0}, which isn't installed. | Precisa de {0}, que não está instalado. |
| Problem | It needs {0}, which can't be used either. | Precisa de {0}, que também não pode ser usado. |
| Problem | It needs {0} {1} or newer, and {2} is installed. | Precisa de {0} {1} ou mais novo, e a versão instalada é a {2}. |
| Problem | It needs UnBBayes {0}, and this is {1}. | Precisa do UnBBayes {0}, e este é o {1}. |
| Problem | Made for UnBBayes {0}, so it isn't in use. | Feito para o UnBBayes {0}, por isso não está em uso. |
| Problem | It didn't start. Remove it and install it again. | Não iniciou. Remova-o e instale-o de novo. |
| Problem | It and {0} need each other, so neither can start. Tell its author. | Ele e {0} precisam um do outro, por isso nenhum inicia. Avise o autor. |
| Message | {0} plug-ins need your attention | {0} plug-ins precisam de atenção |
| Message | {0} changes couldn't be made | {0} mudanças não puderam ser feitas |
| Message | ask its author | peça ao autor |

Counts of one have words of their own, for example *1 plug-in was changed.* / *1 plug-in foi alterado.*

## For whoever builds it

**The published list** (the Uber TL's points on PR [#3915](https://github.com/UnBBayes/unbbayes/pull/3915)):

- **Nobody types it.** The release tools take the version, the UnBBayes it asks for and the plug-ins it needs from the `plugin.xml` inside the published ZIP, and the SHA-256 from the ZIP itself. A check compares the list with the
  published files.
- **It has every version that can still be wanted,** not only the newest. Otherwise UnBBayes 5.0 finds nothing any more on the day a plug-in asks for 5.1.
- **It has a format number.** UnBBayes 5.0 will read lists written years later. It ignores fields that it doesn't know.
- **It can say *replaced by*,** for a plug-in that became part of another.
- **It is a plain file at a fixed address,** not a question to GitHub's API. The API allows few requests per hour from one address, so a class of students behind one address would read that the list can't be read.
- It includes plug-ins with releases of their own, such as MEBN and MEBN Learning.

**Names and sentences** come from one file. The release tools make from it the copy inside Core, which is there without internet, and the one in the list. When the list has a newer text, the list wins. The same file says where a plug-in is
found after the installation (*Tools*, *Sampling*), and gives the release notes their names.

**The files:**

- A ZIP is unpacked only inside its own new folder. A file name in it that points elsewhere stops the installation. The new folder takes the old one's place only when it is complete.
- The manager notes the files and fingerprints of each plug-in that it installs, so that it can find the user's own files later. Core brings the same note for the plug-ins of its download.

## Keyboard and accessibility

- The focus starts in the search field. *Tab* goes to the view, the rows' links and buttons in reading order, and the foot. *Esc* closes the window.
- A screen reader hears the plug-in's name with each button: *Update MEBN to 2.0.1*, not *Update*.
- Changes of a row are announced once each: downloading, ready, not updated. The percentages aren't read out.
- After a click, the focus stays on the row, on the button that replaced the old one.
- No state is told by colour alone: each has its sentence, and the icon only helps. Text has a contrast of at least 4.5:1, in light and dark.
- At 200% text the buttons go under the sentence, and the list scrolls only up and down.

## Key decisions

- **D1. Two views, not one long list.** What I have and what I could add are two questions, and 27 rows with every kind of button can't be read.
- **D2. Changes wait for the restart.** Windows doesn't let a program replace a file that is in use, and models that are open may need the old
  version. Waiting also makes *Undo* free. Should loading without a restart come later, only the strip goes away.
- **D3. Remove doesn't ask.** *Undo* is better than a question that everybody answers with yes.
- **D4. No list of the plug-ins a row needs.** They are installed with it. The row names them only when the click would add one.
- **D5. Files come only from UnBBayes's own releases on GitHub,** over HTTPS, each with its published SHA-256. The window has no field for an address.
- **D6. UnBBayes looks for updates only when this window opens,** or when the start message has refused plug-ins to name. Nothing about the user or
  the installed plug-ins is sent. *Open question 1.*
- **D7. A plug-in that comes with UnBBayes can't be removed or switched off.** *Open question 2.*
- **D8. The user's own files are kept, without a question.** People don't know that a model they saved is inside a plug-in's folder, so a question about it would not help them.
- **D9. After *Restart UnBBayes* the window opens again.** It is the only moment when *where is it now?* and *what couldn't be done?* have a reader.
- **D10. An old copy that a newer one replaces isn't a problem.** It gets a quiet line, no message and no number.
- **D11. Each major version has its own plug-ins folder.** Nobody expects a click in one program to take a plug-in away from another. The cost is a second copy on the disk, which **Remove 1.24.0** takes away.

## Risks and open questions

- **Risk:** the fingerprint and the file come from the same place, so somebody who takes over the releases can change both. The check catches broken and mixed-up
  files, and a file changed on its way. Signatures are a non-goal here.
- **Risk:** an update breaks something. **Go back** and **Remove** work also when the plug-in doesn't start, because the manager doesn't need it.
- **Question 1 (Rommel):** should UnBBayes look for updates by itself, say once a week? Recommended: no, only when the window opens.
- **Question 2 (Rommel):** may a person switch off a plug-in that comes with UnBBayes? Recommended: not in 5.0.

## Plan

| Phase | Builds | Done when |
|---|---|---|
| 1 | The published list and the file of names; the start message in two languages | A 5.0 with five 4.x plug-ins shows one message that names all five, in English and Portuguese. With an old MEBN in the user's folder as well, the message still names five. The check fails when the list and a published ZIP differ |
| 2 | The window: both views, search, install, update, Update all, remove, undo, restart | From that same 5.0, *Update all* and one restart leave every plug-in that has a 5.0 version in use. The test uses a local server, not GitHub. After it, a 4.x started with the same user folder still has every plug-in that it had |
| 3 | The things that go wrong: no internet, a wrong file, a full disk, two versions, too new, plug-ins that need each other, a change that fails at the restart, the user's own files | One test for each row of *Other states* and of *Plug-ins that need each other*, and for each problem sentence. A changed file is never unpacked. A ZIP with a name that points outside is refused. A model saved in a plug-in's `examples` is in `kept` after *Remove*, *Update*, *Go back* and the clean-up of an older copy, with a test for each, and an OOBN example kept there opens. One test for each row of the table of what the message names |
| 4 | Pictures and pages in English and Portuguese: *Install a plug-in*, the tutorials that say to unzip, *What's new*, the migration guide ([#1050](https://github.com/UnBBayes/unbbayes/issues/1050)) | The product designer has seen real pictures, light and dark, in both languages, also at 200% text |

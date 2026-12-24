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

- **Installed** has what this computer has. The groups come in this order, and an empty group isn't shown: *Need your attention*,
  *Updates*, *Supported*, *Experimental*, *Added by hand*. A plug-in is in one group only, the first that fits.
- **More plug-ins** has what can be added, under *Supported* and *Experimental*.
- A row has the name, the version, where it comes from, one sentence on what it does, a link to its page, and its buttons.
- *Comes with UnBBayes* means that the plug-in is in the download. It can be updated, not removed.
- **Search** looks in the names, the sentences and the technical names, in both views. The group titles stay.

### Supported and experimental

Of the 26 published plug-ins, 16 are supported and come with UnBBayes. The other 10 are experimental. The window says what each word means, once,
under the title of the group:

- **Supported:** *Tested with every release of UnBBayes. Each has a tutorial.*
- **Experimental:** *They start with this UnBBayes and have a short page to try them. They can still change, and some parts may not work.*

![The experimental plug-ins, each with its sentence, a link to try it and Install](../assets/design/plugin-manager/light/02-more.png#only-light)
![The experimental plug-ins, each with its sentence, a link to try it and Install](../assets/design/plugin-manager/dark/02-more.png#only-dark)

An edition with fewer plug-ins ([#1787](https://github.com/UnBBayes/unbbayes/issues/1787)) needs nothing new: what isn't in its download
is under *More plug-ins*, still under *Supported*.

## What each action does

**Install.** The row changes to *Downloading, 3 of 8 MB* with a bar. The file is checked, and then the plug-in waits for the restart. When it needs a
plug-in that isn't there, that one is installed too, and the row says so before the click: *Also installs Learning.*

**Update, Update all.** *Update all* takes every plug-in that has a newer version for this UnBBayes. The number on the button says how
many. One that fails doesn't stop the others. The new version goes to the user's own folder, also for a plug-in that came with
UnBBayes, because the program's folder can't be written to.

![Three plug-ins being updated: one ready, one downloading, one waiting](../assets/design/plugin-manager/light/03-updating.png#only-light)
![Three plug-ins being updated: one ready, one downloading, one waiting](../assets/design/plugin-manager/dark/03-updating.png#only-dark)

**Remove.** No question, because *Undo* is there until the restart. There is one exception: when another plug-in needs it, UnBBayes asks
*Remove MEDG too?* with **Remove both** and **Cancel**. The user's models are never touched.

**Go back to 2.0.0.** For a plug-in that came with UnBBayes and was updated. It removes the newer copy, so the one that came with
UnBBayes is used again.

**Restart.** Nothing changes in the running program. The strip at the bottom says what is waiting, and each row has **Undo**.
**Restart UnBBayes** asks about unsaved work with the question of *Quit*, and then starts UnBBayes again. **Later** closes the
window, and the changes are made at the next start. Where UnBBayes can't start itself again, the button is **Quit UnBBayes** and the
strip says *Start it again to use the changes.*

![After the changes: two updated, one new, one removed, and the button to restart](../assets/design/plugin-manager/light/04-restart.png#only-light)
![After the changes: two updated, one new, one removed, and the button to restart](../assets/design/plugin-manager/dark/04-restart.png#only-dark)

## When something is wrong

### The first start of UnBBayes 5

One message names every plug-in that was refused. **Update all** opens the manager and starts there. **Later** closes it. *Manage plug-ins…*
opens the manager at *Need your attention*. A plug-in with no version for UnBBayes 5 is named too, and *Update all* doesn't count it.

![The message at the start: five plug-ins need a newer version, four have one](../assets/design/plugin-manager/light/08-refused.png#only-light)
![The message at the start: five plug-ins need a newer version, four have one](../assets/design/plugin-manager/dark/08-refused.png#only-dark)

- The message comes back at a start only when the list of plug-ins with a problem has changed. Until then, the menu item shows
  the number: *Manage plug-ins… (5)*.
- Without internet, the right side is empty and the blue button is **Manage plug-ins…**.
- Other problems, such as a missing plug-in, use the same message, titled *{0} plug-ins can't be used*, with the reason under each name. There is never a second
  message at the same start.

### Too old, too new, and two versions

![Four plug-ins that need attention, each with one sentence and one button](../assets/design/plugin-manager/light/05-problems.png#only-light)
![Four plug-ins that need attention, each with one sentence and one button](../assets/design/plugin-manager/dark/05-problems.png#only-dark)

- **Made for UnBBayes 4:** not in use. The button updates it, if there is a version. If not, the row says so.
- **Two versions of one plug-in** ([#3421](https://github.com/UnBBayes/unbbayes/issues/3421)): the newest is in use, wherever it is. The row says which one is
  used, and its button removes the other. The manager removes older copies that it installed itself, so this row is for copies added by hand.
- **The newest needs a newer UnBBayes:** the row says which version it needs and which one is in use instead.
- A newer version that needs a newer UnBBayes is never offered as an update. The row of the plug-in says *2.2.0 needs UnBBayes 5.1*, with a
  link to the download page.

### A check that fails

The file is compared with the fingerprint (SHA-256) that was published with it. If they differ, the file is deleted and the old version stays.
**Tell us** opens a new issue on GitHub in the browser, with the plug-in and the two versions filled in. The person reads it and sends it.

![One plug-in was not updated because its file is not the published one; the other two were](../assets/design/plugin-manager/light/06-check-failed.png#only-light)
![One plug-in was not updated because its file is not the published one; the other two were](../assets/design/plugin-manager/dark/06-check-failed.png#only-dark)

### No internet

The names and sentences come with UnBBayes, so *Installed* works as always and *More plug-ins* can still be read. The versions and *Install* need the internet.

![Without internet: one line, Try again, and Install is off](../assets/design/plugin-manager/light/07-offline.png#only-light)
![Without internet: one line, Try again, and Install is off](../assets/design/plugin-manager/dark/07-offline.png#only-dark)

### Other states

| State | What is seen |
|---|---|
| Loading | *Installed* is there at once. The foot says *Checking for updates…* and nothing moves under the pointer: *Updates* appears when the check ends |
| Everything is up to date | No *Updates* group. The foot says *Everything is up to date* |
| Nothing left to add | *More plug-ins* says *You have every plug-in.* |
| Search finds nothing | *No plug-in matches “{0}”.* and **Clear search** |
| The connection breaks during a download | The row says *The download stopped.* and has **Try again** |
| The folder can't be written, or the disk is full | *UnBBayes couldn't save the plug-in in {0}.* and the reason in one sentence. The old version stays |
| Closing during a download | The same as **Cancel**: what is ready stays, the rest isn't installed |
| Two windows of UnBBayes are open | The second one says that changes are waiting, and has no buttons that change plug-ins |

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
| Install into the user's folder after the SHA-256 check, and refuse on a mismatch | #1788 | **Install**; [A check that fails](#a-check-that-fails) |
| Remove a plug-in that the user installed | #1788 | **Remove**, with **Undo** until the restart |
| Update all, and name those with no version for this UnBBayes | #1788, [#3358](https://github.com/UnBBayes/unbbayes/issues/3358) | **Update all**; the start message; *Need your attention* |
| A newer version replaces the one that came with UnBBayes, and this can be seen | #1788 | *Newer than the one that came with UnBBayes*, and **Go back to {0}** |
| An older or equal copy is skipped | #1788, [#3421](https://github.com/UnBBayes/unbbayes/issues/3421) | *Two versions are installed*. No message at the start |
| The newest version can't be used | #3421 | The row and the start message name it and say which one is in use |
| Refused plug-ins at the start of 5.0, all in one message, with versions | [#2395](https://github.com/UnBBayes/unbbayes/issues/2395) | [The first start of UnBBayes 5](#the-first-start-of-unbbayes-5) |
| A plug-in that needs a refused or missing one | #2395 | The row says which one is missing. **Install {0}** or **Update {0}** is its button |
| The problem sentences in two languages | [#2922](https://github.com/UnBBayes/unbbayes/issues/2922) | [Words](#words) |
| A restart, when one is needed | #1788 | The strip at the bottom |
| Several plug-ins in one ZIP | today | One row for each ZIP, with the name of the main plug-in |
| Add a plug-in by hand, as today | today | **Open my plug-ins folder** |
| Reload Plugins | today | Stays in the menu |
| Today's window for plug-in problems | today | Replaced by the start message and *Need your attention* |
| Editions with fewer plug-ins | [#1787](https://github.com/UnBBayes/unbbayes/issues/1787) | *More plug-ins*, under *Supported* |

## Words

Names and sentences of the plug-ins. They live with UnBBayes, next to the list of published plug-ins, so that they are there without
internet. A plug-in published later brings its own in the list.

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
| `unbbayes.prs.oobn.resources.ja` | **Japanese for object-oriented networks** · The words of that plug-in in Japanese. | **Japonês para redes orientadas a objetos** · Os textos desse plug-in em japonês. |
| `unbbayes.prs.bn.incrementalJT` | **Incremental junction tree** · Recalculates only what changed when you edit a network. | **Árvore de junção incremental** · Recalcula só o que mudou quando você edita uma rede. |
| `…JunctionTreeLPEAlgorithm` | **Most likely combination** · Finds the most and the least likely combination of states. | **Combinação mais provável** · Encontra a combinação de estados mais provável e a menos provável. |
| `…NoisyMax` | **Noisy-MAX tables** · Fills in a large table from a few numbers for each cause. | **Tabelas Noisy-MAX** · Preenche uma tabela grande com poucos números para cada causa. |
| `unbbayes.datamining` | **Data mining** · Predicts one column of a table from the others, with trees, rules and neural networks. | **Mineração de dados** · Prevê uma coluna de uma tabela a partir das outras, com árvores, regras e redes neurais. |
| `unbbayes.prs.mln` | **Markov logic networks** · Rules with weights, such as “friends of smokers smoke”. Needs a PostgreSQL server. | **Redes lógicas de Markov** · Regras com pesos, como “amigos de fumantes fumam”. Precisa de um servidor PostgreSQL. |
| `unbbayes.prs.medg` | **MEDG** · Adds decisions to a MEBN model. | **MEDG** · Acrescenta decisões a um modelo MEBN. |
| `unbbayes.metaphor` | **Metaphor** · A simple front for a diagnosis network. | **Metáfora** · Uma tela simples para uma rede de diagnóstico. |
| `unbbayes.metaphor.afin` | **Metaphor AFIN** · A second version of the simple front, for any network. | **Metáfora AFIN** · Uma segunda versão da tela simples, para qualquer rede. |
| `unbbayes.gui.mebn.prowl2rl` | **PR-OWL 2 RL** · PR-OWL 2 for very many facts. Needs a GraphDB server. | **PR-OWL 2 RL** · PR-OWL 2 para muitos fatos. Precisa de um servidor GraphDB. |
| `unbbayes.prs.prm` | **PRM** · Puts probabilities on the tables of a database. | **PRM** · Põe probabilidades nas tabelas de um banco de dados. |
| `unbbayes.prs.prm2` | **PRM - RU** · PRM for a database server, where the links can be uncertain too. | **PRM - RU** · PRM para um servidor de banco de dados, em que as ligações também podem ser incertas. |
| `unbbayes.prs.sbn.plugin` | **Subjective networks** · Beliefs that also say how much data is behind them. | **Redes subjetivas** · Crenças que também dizem quantos dados há por trás delas. |
| `unbbayes.model.umpst` | **UMP-ST** · Writes down what a MEBN model is for, before you build it. | **UMP-ST** · Registra para que serve um modelo MEBN, antes de construí-lo. |

The window. What the pictures show isn't repeated here.

| Where | English | Português |
|---|---|---|
| Menu | Manage plug-ins… | Gerenciar plug-ins… |
| Foot | Checking for updates… | Verificando atualizações… |
| Foot | Everything is up to date | Tudo está atualizado |
| Row | Also installs {0}. | Instala também: {0}. |
| Row | {0} needs UnBBayes {1}. | A versão {0} precisa do UnBBayes {1}. |
| Row | Version {0} needs UnBBayes {1}, so {2} is in use. | A versão {0} precisa do UnBBayes {1}, por isso a {2} está em uso. |
| Row | The download stopped. | O download parou. |
| Row | UnBBayes couldn't save the plug-in in {0}. | O UnBBayes não conseguiu salvar o plug-in em {0}. |
| Remove | Remove {0} too? | Remover também: {0}? |
| Remove | {0} needs {1} and can't work without it. Your files stay. | {0} precisa de {1} e não funciona sem ele. Seus arquivos ficam. |
| Remove | Remove both | Remover os dois |
| Restart | Start it again to use the changes. | Abra-o de novo para usar as mudanças. |
| Empty | You have every plug-in. | Você tem todos os plug-ins. |
| Search | No plug-in matches “{0}”. | Nenhum plug-in corresponde a “{0}”. |
| Problem | It needs {0}, which isn't installed. | Precisa de {0}, que não está instalado. |
| Problem | It needs {0}, which can't be used either. | Precisa de {0}, que também não pode ser usado. |
| Problem | It needs {0} {1} or newer, and {2} is installed. | Precisa de {0} {1} ou mais novo, e a versão instalada é a {2}. |
| Problem | It needs UnBBayes {0}, and this is {1}. | Precisa do UnBBayes {0}, e este é o {1}. |
| Problem | Made for UnBBayes {0}, so it isn't in use. | Feito para o UnBBayes {0}, por isso não está em uso. |
| Problem | It didn't start. Remove it and install it again. | Não iniciou. Remova-o e instale-o de novo. |
| Message | {0} plug-ins can't be used | {0} plug-ins não podem ser usados |

## Keyboard and accessibility

- The focus starts in the search field. *Tab* goes to the view, the rows' links and buttons in reading order, and the foot. *Esc* closes the window.
- A screen reader hears the plug-in's name with each button: *Update MEBN to 2.0.1*, not *Update*.
- Changes of a row are announced once each: downloading, ready, not updated. The percentages aren't read out.
- After a click, the focus stays on the row, on the button that replaced the old one.
- No state is told by colour alone: each has its sentence, and the icon only helps. Text has a contrast of at least 4.5:1, in light and dark.
- At 200% text the buttons go under the sentence, and the list scrolls only up and down.

## Key decisions

- **D1. Two views, not one long list.** What I have and what I could add are two questions, and 26 rows with every kind of button can't be read.
- **D2. Changes wait for the restart.** Windows doesn't let a program replace a file that is in use, and models that are open may need the old
  version. Waiting also makes *Undo* free. Should loading without a restart come later, only the strip goes away.
- **D3. Remove doesn't ask.** *Undo* is better than a question that everybody answers with yes.
- **D4. No list of the plug-ins a row needs.** They are installed with it. The row names them only when the click would add one.
- **D5. Files come only from UnBBayes's own releases on GitHub,** over HTTPS, each with its published SHA-256. The window has no field for an address.
- **D6. UnBBayes looks for updates only when this window opens,** or when the start message has refused plug-ins to name. Nothing about the user or
  the installed plug-ins is sent. *Open question 1.*
- **D7. A plug-in that comes with UnBBayes can't be removed or switched off.** *Open question 2.*

## Risks and open questions

- **Risk:** the fingerprint and the file come from the same place, so somebody who takes over the releases can change both. The check catches broken and mixed-up
  files, and a file changed on its way. Signatures are a non-goal here.
- **Risk:** an update breaks something. **Go back** and **Remove** work also when the plug-in doesn't start, because the manager doesn't need it.
- **Question 1 (Rommel):** should UnBBayes look for updates by itself, say once a week? Recommended: no, only when the window opens.
- **Question 2 (Rommel):** may a person switch off a plug-in that comes with UnBBayes? Recommended: not in 5.0.

## Plan

| Phase | Builds | Done when |
|---|---|---|
| 1 | The published list with versions, needs, the UnBBayes each version is for, SHA-256, names and sentences; the start message in two languages | A 5.0 with five 4.x plug-ins shows one message that names all five, in English and Portuguese |
| 2 | The window: both views, search, install, update, Update all, remove, undo, restart | From that same 5.0, *Update all* and one restart leave every plug-in that has a 5.0 version in use. The test uses a local server, not GitHub |
| 3 | The things that go wrong: no internet, a wrong file, a full disk, two versions, too new | One test for each row of *Other states* and each problem sentence. A changed file is never unpacked |
| 4 | Pictures and pages in English and Portuguese: *Install a plug-in*, the migration guide ([#1050](https://github.com/UnBBayes/unbbayes/issues/1050)) | The product designer has seen real pictures, light and dark, in both languages, also at 200% text |

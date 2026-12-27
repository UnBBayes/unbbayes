# MEBN quick start: from download to a first query

The shortest path from nothing to an answer from a *Multi-Entity Bayesian Network* (MEBN): download UnBBayes and
its MEBN plug-in, open the *Starship* example, load a situation, and ask how much danger our own starship is in.
Seven steps, each with one thing to do. The [last section](#how-long-it-takes) says how long they take.

*Em português: [Início rápido do MEBN](../pt/mebn-inicio-rapido.md).
To learn what each part of the model means, and to add a finding and ask again, follow
[A first MEBN model and query](../tutorials/mebn.md) next.*

<!-- tutorial-test: unbbayes.docs.MebnQuickStartPageTest -->
<!-- MebnQuickStartPageTest checks the answer table of this page and of docs/pt/mebn-inicio-rapido.md against
     the query, and that the example's files are where the page says. The timings are measured by
     tools/docs-screenshots/time-mebn-quick-start.sh (issue #1212). -->

!!! success "Checked by a test"
    The answer at the end of this page is recomputed from `StarTrek.ubf` on each build by
    [`MebnQuickStartPageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/MebnQuickStartPageTest.java).

You need **Java 21**: `java -version` in a terminal says which Java you have
([Install and run](install.md#1-install-java) says how to get it).

## 1. Download UnBBayes

From the core release on GitHub, for example [v4.54.0](https://github.com/UnBBayes/unbbayes/releases/tag/v4.54.0),
download `unbbayes-<version>.zip` (`unbbayes-4.54.0.zip`, 20 MB).

## 2. Download the MEBN plug-in

From the newest **MEBN** release, for example
[mebn-v1.26.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.26.0), download
`unbbayes.prs.mebn-<version>-dist.zip` (`unbbayes.prs.mebn-1.26.0-dist.zip`, 17 MB).

!!! tip "Take the newest one"
    The core release has a MEBN ZIP too, the one that was current when the core came out. Both work for this page, but an older
    one gives a slightly different answer, and the MEBN release has the newest.

!!! note "Which core"
    MEBN 1.26.0 needs UnBBayes 4.53.0 or later. For an older UnBBayes, stay with MEBN 1.25.0.

## 3. Unzip both

Unzip `unbbayes-<version>.zip` anywhere. Then unzip the MEBN ZIP into the `plugins/` folder of the folder you
got. In a terminal:

```sh
unzip unbbayes-4.54.0.zip
unzip unbbayes.prs.mebn-1.26.0-dist.zip -d unbbayes-4.54.0/plugins
```

## 4. Start UnBBayes

In the folder `unbbayes-<version>/`, double-click `unbbayes.bat` (Windows), or run `./unbbayes.sh` (Linux and
macOS). The main window opens.

## 5. Open the Starship MTheory

Choose **File > Open...** and open, inside the UnBBayes folder,
`plugins/unbbayes.prs.mebn-<version>/examples/mebn/StarTrek/StarTrek.ubf`. The MEBN editor opens. (The
picture shows one of its MFrags, **DangerToSelf_MFrag**, which you get by double-clicking it in the tree on the
left; you don't need to.)

![The MEBN editor with the Starship MTheory open](../assets/tutorials/mebn/light/01-mtheory.png#only-light)
![The MEBN editor with the Starship MTheory open](../assets/tutorials/mebn/dark/01-mtheory.png#only-dark)

## 6. Load the situation

The first button right of **KB: Default** is **Load Knowledge Base**. Click it and open
`examples/mebn/StarTrek/KnowledgeBase_Situation1.plm`, in the same folder. Click **OK** on the message that it
loaded.

![The message "Knowledge Base was successfully loaded" over the MEBN editor](../assets/tutorials/mebn/light/02-kb-loaded.png#only-light)
![The message "Knowledge Base was successfully loaded" over the MEBN editor](../assets/tutorials/mebn/dark/02-kb-loaded.png#only-dark)

## 7. Ask the question

Click the first button of the tool bar, **Execute Query**. Select **DangerToSelf(s, t)** and click the green
arrow. Choose **ST0** (our starship) and **T0** (the first time step), and click **Execute Query**.

![The Query dialog: DangerToSelf(s, t) selected](../assets/tutorials/mebn/light/04-query-node.png#only-light)
![The Query dialog: DangerToSelf(s, t) selected](../assets/tutorials/mebn/dark/04-query-node.png#only-dark)

![The Query dialog: Starship_label ST0 and TimeStep_label T0](../assets/tutorials/mebn/light/05-query-arguments.png#only-light)
![The Query dialog: Starship_label ST0 and TimeStep_label T0](../assets/tutorials/mebn/dark/05-query-arguments.png#only-dark)

UnBBayes builds the *situation-specific Bayesian network* (SSBN) for the question and compiles it. The answer
is the last node of the tree on the left, **DangerToSelf__ST0_T0**:

![The SSBN, compiled; the tree on the left ends with DangerToSelf__ST0_T0, Un 74.43%](../assets/tutorials/mebn/light/06-ssbn.png#only-light)
![The SSBN, compiled; the tree on the left ends with DangerToSelf__ST0_T0, Un 74.43%](../assets/tutorials/mebn/dark/06-ssbn.png#only-dark)

| Node | State | Probability |
|---|---|---|
| DangerToSelf__ST0_T0 | Un | 74.43 % |
| DangerToSelf__ST0_T0 | Hi | 13.75 % |
| DangerToSelf__ST0_T0 | Medium | 7.05 % |
| DangerToSelf__ST0_T0 | Low | 4.76 % |

The danger to our starship is *Un*acceptable with 74.43 %. [A first MEBN model and query](../tutorials/mebn.md)
explains why, and what changes when a new sensor report comes in.

!!! note "74.51 % or 74.58 % instead of 74.43 %?"
    You have an earlier version of MEBN: 1.23.3 answers 74.51 %, and 1.23.2 and older answer 74.58 %. Their example model has a
    typing mistake in the script of `SRDistance`, so a sensor report says nothing about the distance of a ship
    ([#3149](https://github.com/UnBBayes/unbbayes/issues/3149)). Versions before 1.23.3 also change the order of the time steps when they
    load the situation ([#3311](https://github.com/UnBBayes/unbbayes/issues/3311)). MEBN 1.24.0 and later have neither fault.

## How long it takes

This page is the baseline for the headless MEBN queries of
[#358](https://github.com/UnBBayes/unbbayes/issues/358), whose goal is a first query in ten minutes or less
([#1212](https://github.com/UnBBayes/unbbayes/issues/1212)). Two parts make up the time: what the program does,
and what you do.

**The program** takes about 3 seconds for the whole path, measured on
UnBBayes 4.49.0 with MEBN 1.21.0 (the release ZIPs, checked against their published SHA-256), median of five runs
on an Apple M5 Max computer (macOS, Java 21.0.13), by
[`time-mebn-quick-start.sh`](../../tools/docs-screenshots/time-mebn-quick-start.sh). It unzips both files, then
does steps 4 to 7 through the same menus and buttons and stops the clock when each result is on the screen:

| Step | Program time (s) |
|---|---|
| 3. Unzip UnBBayes | 0.11 |
| 3. Unzip the MEBN plug-in | 0.11 |
| 4. Start UnBBayes, until the main window shows | 0.62 |
| 5. Open the MTheory | 0.33 |
| 6. Load the situation | 0.06 |
| 7. Ask the question: build and compile the SSBN | 1.65 |
| **Total** | **2.88** |

**You** do the rest, and that is nearly all of the time. Each step below has its clicks (a double-click counts as
one), the characters you type, and the times you have to look for something. The *floor* is what a practised user
needs for those, from the keystroke-level model (Card, Moran and Newell, 1980: 1.3 s to point and click,
0.28 s per character, 1.35 s to find or decide). It leaves out reading this page and the downloads. Each row
is rounded to the second; the total is not.

| Step | Clicks | Characters typed | Things to find | Floor (s) |
|---|---|---|---|---|
| 1. Download UnBBayes | 2 | 0 | 1: the ZIP among the release's files | 4 |
| 2. Download the MEBN plug-in | 2 | 0 | 2: the plug-ins release, then its MEBN ZIP among 16 | 5 |
| 3. Unzip both | 0 (in a file manager: 3) | 93 (the two `unzip` commands and Enter) | 1: the `plugins/` folder | 27 |
| 4. Start UnBBayes | 0 (Windows: 1) | 36 (`cd unbbayes-4.49.0 && ./unbbayes.sh` and Enter) | 1 | 11 |
| 5. Open the MTheory | 8 (File, Open..., five folders, the file) | 0 | 1: the file, five folders deep | 12 |
| 6. Load the situation | 3 (the button, the file, OK) | 0 | 1: a button with an icon and no text | 5 |
| 7. Ask the question | 9 (the button, the node, the arrow, two lists of two clicks, Execute, the answer in the tree) | 0 | 2: a button with no text, then the arguments | 14 |
| **Total** | **24** | **129** | **9** | **79** |

So a practised user needs about 80 s with the terminal commands of step 3, or about 57 s when unzipping
in a file manager (3 clicks instead of 93 characters), plus the downloads (37 MB: about 6 s at 50 Mbit/s, 30 s at
10 Mbit/s). A first-time user needs longer, and how much longer is what a person with a stopwatch has to measure.
Reading this page from step 1 to the answer (270 words), at 200 words a minute, adds about 1.4 minutes.

The slowest steps, and what #358 can remove:

- **Step 2, finding the plug-in.** It is on another release than the core, which carries an older MEBN ZIP as
  well. (In this measurement it was one of 16 ZIPs of a plug-ins release; MEBN has its own releases now.) A first-time user has to know that MEBN is a plug-in, and which of the two ZIPs to take.
- **Step 5, opening the MTheory.** The example sits five folders deep inside the plug-in's folder, and the
  path has the plug-in's version in it.
- **Steps 6 and 7, finding the buttons.** **Load Knowledge Base** and **Execute Query** have icons and no text;
  this page and the tutorial point to them by their place in the tool bar.
- **Step 7 is also the slowest for the program** (1.65 s), since it builds and compiles the SSBN. The
  steps before it take 1.23 s together.

To measure again, on another release or computer:

```sh
tools/docs-screenshots/time-mebn-quick-start.sh unbbayes-4.49.0.zip unbbayes.prs.mebn-1.21.0-dist.zip 5
```

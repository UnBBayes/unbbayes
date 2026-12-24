# Learn an MTheory from data in the UnBBayes window

<!-- #2583 (E4, GUI half). Pictures and numbers: a run with the released UnBBayes 4.50.0 and MEBN plug-in 1.22.0,
     this plug-in built from main at 41479b95 (E3 #2582 merged), mebn-learning installed with uv tool from the same
     tree, Java 21, painted with printAll (tools/docs-screenshots/LearnMTheoryTutorial.java, seed 7).
     The install commands and the plug-in's download were run against the release on 2026-12-23. -->

This tutorial runs the MEBN learning cycle from the UnBBayes window. You choose an MTheory whose answers you know.
UnBBayes then draws data from it, learns a new MTheory from that data alone, and opens the two MTheories side by side
with a report that compares them. The learned MTheory is an ordinary MEBN model: you can edit it and ask it
questions like any other.

*Em português: [Aprender uma MTheory a partir de dados na janela do UnBBayes](../pt/mebn-learning-na-janela.md).*

The menu item is a **preview**: it runs the `mebn-learning` program, a Python package of the UnBBayes project, and
shows what it does. The same cycle runs without a window in
[Learn an MTheory from data, end to end, without a window](mebn-learning-headless.md), which also explains every
part of the report.

## What you need

- UnBBayes 4.50.0 or later, with the MEBN plug-in 1.22.0 or later; 1.23.1 is recommended ([Install](../get-started/install.md)).
- Java 21 on the PATH, for the UnBBayes side: the version UnBBayes is built and tested with ([Install](../get-started/install.md#1-install-java)).
- [uv](https://docs.astral.sh/uv/) (or pipx), to install the `mebn-learning` program, and the network once.

**1. Install the program.** It goes on your PATH, where the menu item looks for it:

```sh
uv tool install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning"
mebn-learning setup-java
```

`setup-java` downloads, once, one jar with the released UnBBayes core and MEBN plug-in, checks its SHA-256 and keeps
it in your user cache. The program uses it to draw data, save MTheories and answer questions.

**2. Install the plug-in.** Download `unbbayes.learning.mebn-0.2.0-dist.zip` from the
[mebn-learning release](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-learning-v0.2.0), unzip it into the
`plugins` folder of your UnBBayes folder, and start UnBBayes.

**3. Get the example.** Put the Vehicle Identification MTheory and a population for it in one folder. The
population names the regions, objects and reports to draw data for: 10 regions, 60 objects and 60 reports. Name it
after the MTheory, `VehicleIdentification.population.json`, and the dialog fills it in for you:

```sh
mkdir mebn-learning-demo && cd mebn-learning-demo
base=https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.2.0
curl -fLO $base/examples/mebn/VehicleIdentification/VehicleIdentification.ubf
curl -fLO $base/examples/mebn/VehicleIdentification/VehicleIdentification.owl
curl -fL -o VehicleIdentification.population.json $base/modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json
```

## 1. Open the dialog

Choose **Tools > Learn MTheory from data... (preview)**.

![The Tools menu open, with the item Learn MTheory from data... (preview)](../assets/tutorials/mebn-learning-gui/light/01-tools-menu.png#only-light)
![The Tools menu open, with the item Learn MTheory from data... (preview)](../assets/tutorials/mebn-learning-gui/dark/01-tools-menu.png#only-dark)

If a MEBN window is selected, its MTheory is filled in. Otherwise click **Browse...** next to **Original MTheory (.ubf)**
and choose `VehicleIdentification.ubf`. The population next to it is filled in too.

## 2. Fill in the run

![The dialog: the MTheory, the population, seed 7, the run folder, and mebn-learning found on the PATH](../assets/tutorials/mebn-learning-gui/light/02-dialog.png#only-light)
![The dialog: the MTheory, the population, seed 7, the run folder, and mebn-learning found on the PATH](../assets/tutorials/mebn-learning-gui/dark/02-dialog.png#only-dark)

- **Seed:** type `7`. The same MTheory, population and seed give the same data, the same learned MTheory and the
  same report, so you can check your run against this page.
- **Run folder:** the default is `VehicleIdentification-learned-seed7` next to the MTheory. It must not exist or must
  be empty: a run never writes over another.
- **mebn-learning program:** leave it empty. The line under it says where the program was found on the PATH. If it
  isn't found, a message gives the install command; you can also choose the program with **Browse...**.

## 3. Run it

Click **Run**. The program's output appears in the dialog while it draws the data, learns, saves the learned
MTheory and writes the report. **Cancel** stops the program and everything it started. On this example the run
took under a minute; most of it is the five questions, each asked of both MTheories.

![The dialog after the run: the command, the line wrote .../report.md: 6 arcs compared, and Done](../assets/tutorials/mebn-learning-gui/light/03-run.png#only-light)
![The dialog after the run: the command, the line wrote .../report.md: 6 arcs compared, and Done](../assets/tutorials/mebn-learning-gui/dark/03-run.png#only-dark)

The last line of the output is the program's summary:

```text
wrote .../VehicleIdentification-learned-seed7/report.md: 6 arcs compared (3 in both, 1 by another path, 2 missing, 2 added), 5 questions (1 failed)
```

!!! tip "It says 3 failed instead of 1 failed?"
    That happens on a computer with less than 16 GB of memory. By default Java takes a quarter of the memory, and
    UnBBayes refuses a question whose tables might not fit in that. The learned MTheory is the same; only the report's
    questions are affected. To let Java use 4 GB:

    1. Close UnBBayes and open a terminal in your UnBBayes folder.
    2. On macOS and Linux, type `export JAVA_TOOL_OPTIONS=-Xmx4g` and then `./unbbayes.sh`. On Windows, in PowerShell,
       type `$env:JAVA_TOOL_OPTIONS = "-Xmx4g"` and then `.\unbbayes.bat`.
    3. Run the example again, with another run folder.

    The setting counts only for an UnBBayes started from that terminal window, not from its icon. `JAVA_OPTS`, which
    gives the UnBBayes window itself more memory, doesn't reach the questions. This was tried on a Linux computer with
    8 GB.

When the run fails, the dialog says why: the input it couldn't read, a run folder it couldn't write, or the step
that failed, with that step's log file in the output.

## 4. Compare the two MTheories

When the run is done, UnBBayes opens three windows: the original MTheory (`original.ubf`, a copy of yours), the
learned one (`learned/learned.ubf`), and the comparison report below them. Click **Close** to put the dialog away.

![The original and the learned MTheory side by side, and the comparison report below them](../assets/tutorials/mebn-learning-gui/light/04-results.png#only-light)
![The original and the learned MTheory side by side, and the comparison report below them](../assets/tutorials/mebn-learning-gui/dark/04-results.png#only-dark)

The learned MTheory has one MFrag per learned attribute, named after the entity and the attribute
(`Object__Location_MFrag`, for example). Its first table in the report compares the arcs:

| in both | missing | added | reversed | other path |
|---|---|---|---|---|
| 3 | 2 | 2 | 0 | 1 |

Three arcs of the original were learned as they are. `ObjectType ← TerrainType` was learned through another path,
two were missed, and two were added that the original doesn't have. Scroll down for the tables (how far each learned
table is from the original's) and the five questions asked of both MTheories. Your report should have these same
numbers; [Read the report](mebn-learning-headless.md#3-read-the-report) explains each part.

The learned MTheory is a model like any other: select its window and ask it a question, as in
[A first MEBN model and query](mebn.md). Every file of the run is in the run folder: the drawn data, the learned
theory, the report as Markdown (`report.md`) and as data (`report.json`).

**Known limit.** In the MEBN window, many strong findings that contradict each other can give a wrong answer with no
error, and very many findings that agree can show NaN or zeros instead of an answer ([#2926](https://github.com/UnBBayes/unbbayes/issues/2926)). The report's questions have no findings.

## Next steps

- [Learn an MTheory from data, end to end, without a window](mebn-learning-headless.md): the same run from a
  terminal, and questions of your own with findings.
- Your own MTheory: give the dialog another `.ubf` and a population for it. The population names each entity type's
  instances and gives the relations the contexts read;
  [sampling.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.2.0/python/mebn-learning/docs/sampling.md)
  has the rules. Keep it small at first.

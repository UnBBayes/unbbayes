# Documentation screenshots

Screenshots in the docs are made from the code, not by hand, so they can be redone whenever the GUI
changes (issue #411). A *scenario* is a small Java program that starts UnBBayes, does a tutorial's steps
through the same GUI paths a reader uses (buttons, the evidence tree), and paints the main window into a
PNG after each step. The window paints itself, so no screen capture is involved: nothing else on the
desktop shows up, and it works while you use the computer.

```sh
tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net docs/assets/tutorials/first-network
tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net docs/assets/tutorials/first-network-pt pt
```

Each run writes `light/` and `dark/` folders. Pages show the one that matches the reader's theme:

```markdown
![Alt text](../assets/tutorials/first-network/light/01-open.png#only-light)
![Alt text](../assets/tutorials/first-network/dark/01-open.png#only-dark)
```

- `Shots.java`: start UnBBayes at a fixed window size, open a network, paint the window at 2x.
- `FirstNetworkTutorial.java`: the scenario for "Your first Bayesian network".
- `BiggerModelTutorial.java`: section 6 of the same page, "Try a bigger model" (#2464): `examples/gallery/bnlearn/insurance.net` compiled, Age = Adolescent, Accident open in the evidence tree. Run `capture.sh BiggerModelTutorial examples/gallery/bnlearn/insurance.net docs/assets/tutorials/first-network-bigger` (and `first-network-bigger-pt pt`): its own folders, because `capture.sh` empties the output folder.
- `GalleryDownloadTutorial.java`: File > Open with `asia.net` as the gallery's download page serves it, for the
  "Or download it from the gallery" paragraph of the same page (#2433). Make the file with
  `tools/gallery/downloads.py` (`credited_net("asia", ".")`) into a folder named `Downloads`, then
  `capture.sh GalleryDownloadTutorial <Downloads>/asia.net docs/assets/tutorials/first-network-gallery` (and
  `first-network-gallery-pt pt`). Its own folders, because `capture.sh` empties the output folder first. The
  picture of the download page beside it (`gallery-download.png`) is a browser screenshot of the Asia entry
  (`#asia`) in the built site, 900 px wide at 2x, light and dark.
- `MebnLearningCheck.java`: the tutorial on checking the learner in the MEBN Learning window (#3024): the vehicle model with 400 objects through all five steps,
  then with 60, with the real learning program. Pictures: `docs/assets/tutorials/mebn-learning-gui` and `mebn-learning-gui-pt`. Run one theme at a time, each with
  new folders (see the class comment). Without a display, run it on Linux with `xvfb-run -a -s "-screen 0 3200x2400x24"` and `-Dsun.java2d.uiScale=2` in
  `JAVA_TOOL_OPTIONS`: at a scale of 1, the text is measured for half the size of the pictures, and its ends are cut off.
- `MebnLearningWindow.java`: the MEBN Learning window (#3017) through its real menu item: the start page without and with the learning
  program, then each run of its list opened. The class comment says what it needs.
- `MebnLearningKeyColumns.java`: the same window with a column that is part of a key or a link of several columns (#3315). One picture is on the design page
  `docs/design/mebn-learning-0.3.md`.
- `MebnLearningOwnData.java`: the same window, for the tutorial on learning from your own data (#3025): the flights of `python/mebn-learning/examples/flights`
  through all six steps, as a reader does them, with the real learning program. Pictures: `docs/assets/tutorials/mebn-learning-own-data` and
  `mebn-learning-own-data-pt`. Run one theme at a time, each with new folders (see the class comment).
- `McpOpenedNetwork.java`: a network opened, compiled and (with `MCP_EVIDENCE="Node=state,..."`) given evidence, for the MCP tutorial (#1432).
- `NumericNodesTutorial.java`: the scenario for "Build a network with a number in it" (#3600). It builds the network from an empty one, so its file argument isn't
  used, and prints what the window says at each step, to compare with the page. Run
  `capture.sh NumericNodesTutorial none docs/assets/tutorials/numeric-nodes` (and `numeric-nodes-pt pt`).
- `HelpMenuShots.java`: the Help menu (#449).
- `ToolsMenuShots.java`: the Tools menu with the icons of the plug-ins in `UNBBAYES_HOME` (#1806), for before and after shots of plug-in icons. `-Dshots.menu=samplingMenu` (through `JAVA_TOOL_OPTIONS`) shoots the Sampling menu instead (#1807). A submenu works too: `-Dshots.menu=newMenu` shoots File > New (#1808).
- `FileOpenCheck.java`: File > Open with the plug-ins in `UNBBAYES_HOME`; paints the file chooser, and exits with status 1 if another dialog comes first or the PRM (RU) plug-in is missing (#2034).
- `MebnQuickStart.java` and `time-mebn-quick-start.sh`: not pictures but timings, for the MEBN quick start
  (`docs/get-started/mebn-quick-start.md`, #1212). The script unzips a core release ZIP and the MEBN plug-in's
  ZIP, runs the scenario (start, open `StarTrek.ubf`, load the situation, the first query, through the same
  buttons as `MebnTutorial.java`) in a new JVM each time, checks the answer, and prints the median of each step
  as a Markdown table:

  ```sh
  tools/docs-screenshots/time-mebn-quick-start.sh unbbayes-4.49.0.zip unbbayes.prs.mebn-1.21.0-dist.zip 5
  ```

- `NewsPostShots.java`: the before/after pictures of the release announcement (#406) and the What's new pages. It only uses API the
  SVN import already had, so it runs on old builds too.
- `capture-before.sh`: the same as `capture.sh`, but builds and runs an old commit (default `eeaad58b0`,
  the SVN import, 4.22.18) in a worktree under `target/`, for "before" pictures. Old builds have no dark
  theme, so it writes `light/` only:

  ```sh
  tools/docs-screenshots/capture-before.sh NewsPostShots examples/bn/net/asia.net <home-site>/public/news/2026-12-new-editor/before
  ```

- `capture.sh`: builds the core, runs a scenario in both themes (English or Portuguese interface), and
  compresses the PNGs with `pngquant` if it is installed (`brew install pngquant`).

Plug-in tutorials (#443) run UnBBayes as users install it: point `UNBBAYES_HOME` at an unpacked download
with the plug-in's ZIP in its `plugins/` folder, such as the ones `tools/plugin-check/check-plugins.sh`
leaves in `target/plugin-check/check/`. The scenario then runs on that download's jar:

```sh
UNBBAYES_HOME=target/plugin-check/check/unbbayes.learning-1.3.9-SNAPSHOT-dist \
  tools/docs-screenshots/capture.sh LearningTutorial modules/unbbayes.learning/examples/Chest_Clinic.txt \
  docs/assets/tutorials/learning
```

- `Dialogs.java`: for plug-ins, whose steps go through menus, file choosers and modal dialogs. It clicks a
  menu item by its text, chooses a file, waits for a dialog and clicks its buttons without blocking, and paints
  a dialog with a title bar over the main window (`shootWithDialog`), since a dialog is a window of its own.
  A scenario that uses only these and the core's classes needs no plug-in classes to compile.
- `LearningTutorial.java`: the scenario for "Learn a network from data".
- `MebnTutorial.java` and `MebnNoisyMaxTutorial.java`: the scenarios for "A first MEBN model and query" (#420).
  The MEBN buttons have icons only, so they find buttons by their place (the tool bar of a named pane) and
  read a few private fields by reflection; the MTheory tree needs a real double-click event. Run them with
  `UNBBAYES_HOME` set to the MEBN (or Noisy-MAX) download, and the `.ubf` from the module's `examples/`:

    ```sh
    UNBBAYES_HOME=target/plugin-check/check/unbbayes.prs.mebn-1.20.18-SNAPSHOT-dist \
      tools/docs-screenshots/capture.sh MebnTutorial \
      modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf docs/assets/tutorials/mebn
    UNBBAYES_HOME=target/plugin-check/check/unbbayes.prs.mebn.ssbn.noisymax-0.0.2-SNAPSHOT-dist \
      tools/docs-screenshots/capture.sh MebnNoisyMaxTutorial \
      modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf docs/assets/tutorials/mebn-noisy-max
    ```
- `MebnScriptTutorial.java`: the script editor's errors and warning, for the "Find the mistakes in a script" section of the same
  page (#2602); run it like `MebnTutorial`, into `docs/assets/tutorials/mebn-script` (and `mebn-script-pt pt`).
- `MebnLpd2Tutorial.java`: a table in LPD 2 in the script editor, an error's line and column, and the answer, for the LPD 2 guide
  (`docs/user-guide/lpd2.md`) and "Count the parents in a table" of the same page (#3950); it needs MEBN 1.25.0 or later. Run it like
  `MebnTutorial`, into `docs/assets/tutorials/mebn-lpd2` (and `mebn-lpd2-pt pt`).
- `MebnNumbersTutorial.java`: a node that is a number, its findings and its answer, for step 10 of the same page (#2595); run it like
  `MebnTutorial`, with `ServerRoom/ServerRoom.ubf`, into `docs/assets/tutorials/mebn-numbers` (and `mebn-numbers-pt pt`).
- `MebnChangeTutorial.java`: a renamed variable and the question before a deletion, for "Rename and delete" of the same page (#3599);
  run it like `MebnTutorial`, into `docs/assets/tutorials/mebn-change` (and `mebn-change-pt pt`).
- `Prowl2Tutorial.java`: the scenario for "A PR-OWL 2 ontology in the MEBN editor" (#421). It answers the
  "I/O extension conflict" question with the PR-OWL 2 reader and picks the PR-OWL 2 knowledge base in MEBN
  Options. Run it with `UNBBAYES_HOME` set to the PR-OWL 2 text-mode download (it includes the MEBN plug-in),
  and the `.ubf` that download ships; add `pt` for the Portuguese images (`docs/assets/tutorials/prowl2-pt`):

    ```sh
    D=target/plugin-check/check/unbbayes.prs.mebn.ontology.prowl2.textmode-1.0.3-SNAPSHOT-dist
    UNBBAYES_HOME=$D tools/docs-screenshots/capture.sh Prowl2Tutorial \
      $D/plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-1.0.3-SNAPSHOT/resources/VehicleIdentification/VehicleIdentification.ubf \
      docs/assets/tutorials/prowl2
    ```
- `Prowl2ProtegeTutorial.java` and `Prowl2RlTutorial.java`: the Protégé and PR-OWL 2 RL sections of the same
  page. They run `Prowl2Tutorial`'s steps with another reader and knowledge base; the RL one also connects
  to a GraphDB server and runs the query, so start GraphDB and load the repository first, as the page says
  (`-Dprowl2rl.url` and `-Dprowl2rl.repository` change the defaults, `http://localhost:7200/` and `procurement`;
  #606). `capture.sh` passes the core jar's `Add-Opens` to
  Java, as `java -jar` does: the Protégé plug-in needs them.

    ```sh
    D=target/plugin-check/check/unbbayes.gui.mebn.ontology.protege-1.2.11-SNAPSHOT-dist
    UNBBAYES_HOME=$D tools/docs-screenshots/capture.sh Prowl2ProtegeTutorial \
      $D/plugins/unbbayes.gui.mebn.ontology.protege-1.2.11-SNAPSHOT/examples/VehicleIdentification/VehicleIdentification.ubf \
      docs/assets/tutorials/prowl2-protege
    D=target/plugin-check/check/unbbayes.gui.mebn.prowl2rl-1.0.8-SNAPSHOT-dist
    UNBBAYES_HOME=$D tools/docs-screenshots/capture.sh Prowl2RlTutorial \
      $D/plugins/unbbayes.gui.mebn.prowl2rl-1.0.8-SNAPSHOT/examples/FraudInPublicProcurement.ubf \
      docs/assets/tutorials/prowl2-rl
    ```
- `MedgTutorial.java`: the scenario for "Try multi-entity decision graphs" (#681). It answers the "I/O extension
  conflict" question with **PR-OWL 2 Decision**, loads `fisher.plm`, picks the **SSID generator** in MEBN
  Options and queries AllowableCatchVolume(NORTHSEA, YEAR2015). The SSID opens in a window of its own; the
  scenario closes all but two nodes of its evidence tree and scrolls the drawing to them (#687). Run it with
  `UNBBAYES_HOME` set to the MEDG download (it includes the MEBN and Protégé plug-ins), in English and
  Portuguese (`docs/assets/tutorials/medg-pt`, with `pt`):

    ```sh
    D=target/plugin-check/check/unbbayes.prs.medg-0.0.1-SNAPSHOT-dist
    UNBBAYES_HOME=$D tools/docs-screenshots/capture.sh MedgTutorial \
      $D/plugins/unbbayes.prs.medg-0.0.1-SNAPSHOT/examples/fisher/fisher.ubf docs/assets/tutorials/medg
    ```
- `MetaphorTutorial.java`: the scenario for "Try the metaphor plug-ins" (#505). It needs both metaphor
  plug-ins in one download: copy `target/plugin-check/check/unbbayes.metaphor-*-dist` and add the folder
  `plugins/unbbayes.metaphor.afin-*` of the AFIN download to its `plugins/`. Pass that download's
  `examples/bn/net/Cardio7Final4.net`; the scenario takes `asia.net` from the same folder.
- `InfluenceDiagramTutorial.java`: the scenario for "Make a decision with an influence diagram" (#413), a core
  feature: run it on the core download that `check-plugins.sh` unpacks (no plug-in), in English and Portuguese:

    ```sh
    B=$(ls -d target/plugin-check/base/unbbayes-*/)
    UNBBAYES_HOME=$B tools/docs-screenshots/capture.sh InfluenceDiagramTutorial \
      examples/bn/net/oil-wildcatter.net docs/assets/tutorials/influence-diagrams
    UNBBAYES_HOME=$B tools/docs-screenshots/capture.sh InfluenceDiagramTutorial \
      examples/bn/net/oil-wildcatter.net docs/assets/tutorials/influence-diagrams-pt pt
    ```

On Linux without a display, run it under `xvfb-run -a`. To add a tutorial, copy `FirstNetworkTutorial.java`,
change the steps, and check each image against the page before committing.

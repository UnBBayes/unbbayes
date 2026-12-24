# File formats

The file formats that UnBBayes reads and writes on the `main` branch, the class that handles each one, and
what is known to be lost when you save. For how to open and save in the editor, see
[Open and save](../user-guide/editor.md#open-and-save).

!!! info "How this page was checked"
    Each claim below was checked on `main` by loading examples from [`examples/bn/`](../../examples/bn/net/asia.net)
    through the Java API, saving them in every format, loading the saved file again and comparing the
    networks: node names, descriptions, states, parent order, positions, sizes, colours, node types,
    probability tables cell by cell, and the prior probabilities computed with the junction tree. "Lost"
    means a difference found that way; a field that was not compared is not listed. Many of the losses are
    fixed in open pull requests, linked from their issues.

## Summary

| Format | Extension | Read by | Written by | Editor | Text mode |
|---|---|---|---|---|---|
| Hugin NET | `.net` | `NetIO` | `NetIO` | open, save | read (`CountCompatibleNetIO`) |
| NET compressed with GZIP | `.net.gz` | `GZIPNetIO` | `GZIPNetIO` | open, save | no |
| UnBBayes XMLBIF 0.4, 0.5, 0.6 | `.xml` | `XMLBIFIO` | `XMLBIFIO` (always 0.6) | open, save | read |
| Netica DNE | `.dne` | `DneIO` | none that works (see [below](#netica-dne)) | open only | read |
| libDAI factor graph | `.fg` | none | `LibDAIFactorGraphIO` | no | no |
| Junction tree structure | `.json` | none | `JSONStructureIO` | no | write, with `-json` |
| Evidence for text mode | any, usually `.txt` | `EvidenceIO` | none | no | read, with `-i` |

All classes are in the package [`unbbayes.io`](../../src/main/java/unbbayes/io/NetIO.java) (`JSONStructureIO`
in `unbbayes.io.structure`). They implement `BaseIO` (`load(File)`, `save(File, Graph)`).

The editor does not call these classes directly. It uses the plug-ins in the `plugins/` folder of the
release (`unbbayes.io.NetIO`, `unbbayes.io.XMLBIFIO`, `unbbayes.io.DneIO`, `unbbayes.io.GZIPNetIO`), and
picks the class from the file extension. The repository also has a plug-in for `LibDAIFactorGraphIO`, but
the release zip does not include it, so the editor does not offer `.fg`. Text mode
([`TextModeRunner`](../../src/main/java/unbbayes/example/TextModeRunner.java)) has its own list: `.net`
(with `CountCompatibleNetIO`), `.dne` and `.xml`. A `.net.gz` file given to `-n` is not recognised:
text mode prints its help.

Formats of the plug-ins that are not on `main` (MEBN/PR-OWL, OOBN, MSBN) are listed at the
[end of this page](#formats-of-plug-ins-not-on-main).

## Hugin NET

`.net`, the text format of [Hugin](https://www.hugin.com/). It is UnBBayes's main format and the one used
by most examples. Class: [`NetIO`](../../src/main/java/unbbayes/io/NetIO.java).

**What is read**: the `net` block (`name`, `node_size`, `tree`, UnBBayes colours), `node`, `decision`,
`utility` and `continuous node` blocks (`label` as the description, `position`, `states`, UnBBayes
explanation fields), and `potential` blocks (`data`, `normal`). Bayesian networks and influence diagrams
both round-trip: `asia.net`, `alarm.net`, `Football.net`, `ChestClinic.net`, and the influence diagrams
`car_buyer.net` and `mildew3.net` reload with the same nodes, states, descriptions, positions, colours and
tables.

**Known losses and limits**

- **Attributes UnBBayes does not know are dropped.** In a node, an unknown attribute such as `subtype` or a
  user attribute prints `This file do not conform with the NET specification. l.14: Unknown statement:
  subtype` on the console, and the file still opens. Unknown attributes of the `net` block (for example
  its `label`) and Hugin's `HR_...` attributes are dropped without a message.
- **`node_size` keeps one number**: `node_size = (80 40)` is saved as `node_size = (40 40)`.
- **Individual node sizes are not saved.** A node made wider in XMLBIF 0.6 (for example `Sprinkler` in
  `WetGrass_XMLBIF6.xml`, 101×60) comes back at the default size.
- **Continuous nodes cannot be saved**: saving `examples/bn/xml-bif/CN.xml` as `.net` fails with
  `ArrayIndexOutOfBoundsException` ([#102](https://github.com/UnBBayes/unbbayes/issues/102)). Use XMLBIF.
- **Line breaks in descriptions break the file.** `examples/bn/dne/01 - ChestClinic.dne` has the title
  "Tuberculosis *(line break)* or Cancer". Saved as `.net` and opened again, the description is cut to
  "Tuberculosis" and the loader reports `Unknown statement: or` ([#103](https://github.com/UnBBayes/unbbayes/issues/103)).
  Other quoted strings are not escaped either ([#109](https://github.com/UnBBayes/unbbayes/issues/109)).
- **Node names with parentheses cannot be read back**, so situation-specific networks made by the MEBN
  plug-in do not reopen: `examples/mebn/CGU/FraudInPublicProcurement-SSBN.net` fails with
  `Missing '{'`, and so does `examples/mebn/CGU/SSBN.xml` after saving it as `.net`
  ([#101](https://github.com/UnBBayes/unbbayes/issues/101)).
- **Parent order follows the table.** After saving, a node's parents are listed in the order of the
  variables of its table, which can differ from the order in the original file (`D`'s parents `[E, B]`
  become `[B, E]` for `asia_XMLBIF5.xml`). The table and the probabilities do not change.

**Text mode** reads `.net` with [`CountCompatibleNetIO`](../../src/main/java/unbbayes/io/CountCompatibleNetIO.java),
a `NetIO` that also reads tables of counts (Dirichlet parameters) listed in the network attribute
`UnBBayes_Count_Tables`, for example in
[`src/test/resources/N1N2N3_counts.net`](../../src/test/resources/N1N2N3_counts.net).

## NET compressed with GZIP

`.net.gz`, a `.net` file compressed with GZIP, for large networks. Class:
[`GZIPNetIO`](../../src/main/java/unbbayes/io/GZIPNetIO.java), a `NetIO`. It keeps and loses exactly what
`.net` does: every example above gave the same result in `.net` and `.net.gz`. In the editor's file
dialogs it is **NET in GZIP (.net.gz)**. Text mode does not read it.

## UnBBayes XMLBIF

`.xml`. Class: [`XMLBIFIO`](../../src/main/java/unbbayes/io/XMLBIFIO.java), which delegates to one class per
version in `unbbayes.io.xmlbif.version4`, `version5` and `version6`.

!!! warning "Not the XMLBIF of other tools"
    These are UnBBayes's own XML schemas, not the XMLBIF 0.3 format of Cozman used by tools such as Weka.
    A minimal XMLBIF 0.3 file (`<BIF VERSION="0.3">`) does not load: UnBBayes reports
    `This format is not supported.`

- **Reading**: `XMLBIFIO` tries version 0.6, then 0.5, then 0.4. All three load: `asia.xml` and
  `WetGrass.xml` (0.4, root element `<mstns:BIF VERSION="0">`), `asia_XMLBIF5.xml` and `CN.xml` (0.5),
  `WetGrass_XMLBIF6.xml` and `car_buyer_XMLBIF6.xml` (0.6).
- **Pictures**: a file may carry pictures (`mmedia`, or `MMIDIA` in 0.4). UnBBayes doesn't show them and doesn't
  write them when you save, so a file saved again has none. A damaged picture is left out, and the rest of the
  file opens ([#3119](https://github.com/UnBBayes/unbbayes/issues/3119)).
- **Writing**: always version 0.6 (`<XMLBIF version="0.6">`). Saving in 0.4 or 0.5 is not possible
  ([#71](https://github.com/UnBBayes/unbbayes/issues/71) for 0.4).

**What is kept**: XMLBIF 0.6 is the most complete format. Every example round-tripped through it with no
difference, including what `.net` loses: individual node sizes, influence diagrams, continuous nodes
(`CN.xml`) and descriptions with line breaks.

**Known losses**

- **Parent order of 0.5 files.** Loading a 0.5 file and saving it (as 0.6, `.net` or `.net.gz`) changes
  the order of a node's parents: in `asia_XMLBIF5.xml`, `D`'s parents `[E, B]` become `[B, E]` and `E`'s
  `[L, T]` become `[T, L]`. The tables and probabilities are the same
  ([#21](https://github.com/UnBBayes/unbbayes/issues/21)).

## Netica DNE

`.dne`, the text format of [Netica](https://www.norsys.com/). Class:
[`DneIO`](../../src/main/java/unbbayes/io/DneIO.java). In the GUI it is a format to **open**, not to save;
through the API, `DneIO.save` writes `.dne` (#89, #90).

**What is read**: for each `node`, `title` (as the description), `states`, `statetitles` (only when there
is no `states` line, [#113](https://github.com/UnBBayes/unbbayes/issues/113)), `parents`, `probs`,
`functable`, the `center` of its `visual` block (as the position) and `kind = CONSTANT`. Everything else
is ignored, for example comments, `user` blocks, fonts and node sets. The examples `01 - ChestClinic.dne`,
`AirID_2009.dne`, `Threat_Assessment.dne`, `Pathfinder.dne` and `coma.dne` load, and give the same prior
probabilities after saving them as `.net` or `.xml`.

**Known losses and limits**

- **The network name is the file name.** The `bnet` header is not read: `01 - ChestClinic.dne` (header
  `bnet ChestClinic`) opens as a network named `01 - ChestClinic`.
- **Netica title nodes** (`kind = CONSTANT`, for example `TITLE1` in `coma.dne`) are loaded as nodes with no
  states. When saved as `.net` or `.xml` they get one state, `absurd`.
- **Influence diagrams** (decision and utility nodes) cannot be loaded from `.dne`
  ([#85](https://github.com/UnBBayes/unbbayes/issues/85); not tested here).
- **Saving**: the editor does not offer `.dne` (**Save** on a `.dne` file asks for a new file name). The
  class has a `save` method, but on `main` it writes Hugin NET syntax (`net { ... }`) into the `.dne` file.
  `DneIO` cannot read that file back: every example saved this way reloaded without arcs, tables,
  descriptions or positions, and the decision and utility nodes of `car_buyer.net` were lost. A real Netica
  writer is in an open pull request ([#83](https://github.com/UnBBayes/unbbayes/issues/83)).

## libDAI factor graph

`.fg`, the factor-graph format of [libDAI](https://staff.fnwi.uva.nl/j.m.mooij/libDAI/). Class:
[`LibDAIFactorGraphIO`](../../src/main/java/unbbayes/io/LibDAIFactorGraphIO.java). Write only: it writes one
factor per node (its variables, their numbers of states and the table entries) and cannot load.
Use it from Java; the release does not include its plug-in, so the editor does not offer it. Continuous
nodes are not written: for `CN.xml` (four nodes, three continuous) the file announces four factors but
contains only the discrete one.

## Junction tree structure (JSON)

Text mode with `-json` writes the structure the junction tree algorithm built: the nodes, the cliques and
the separators, in a file `structure.json` in the current folder (or `OUTPUT.structure.json` with `-o
OUTPUT`). Class: [`JSONStructureIO`](../../src/main/java/unbbayes/io/structure/JSONStructureIO.java). It
describes the compiled network and cannot be loaded as a network.

```sh
java -jar unbbayes.jar -n examples/bn/net/asia.net -json
```

```json
{"nodes":["X","B","D","A","S","L","T","E"],"cliques":[{"nodes":["B","L","S"],"id":"C0","type":"clique"}, ...
```

## Evidence files

Text mode's `-i FILE` reads evidence with [`EvidenceIO`](../../src/main/java/unbbayes/io/EvidenceIO.java):
one `NODE: STATE` per line, where `STATE` is a state name or its index starting at 1, and `#` starts a
comment. See [Check it from the command line](../get-started/first-network.md#check-it-from-the-command-line).

- A state name may hold spaces: the state is the rest of the line after the colon, so `C5: no defect` sets the
  state `no defect`. Quotes around the name are allowed and removed (`C5: "no defect"`).
- An unknown node, an unknown state, a state number outside the node's states, or a node with no state is an
  error that names the file and the line (`evidence.txt, line 3: node C5 has no state "maybe" (its states: no
  defect, defect).`), printed before the usage text. From 4.50.0 an unknown node is an error too; earlier
  versions skipped such a line without a word ([#292](https://github.com/UnBBayes/unbbayes/issues/292)).

## Formats of plug-ins (not on `main`)

These formats belong to plug-ins whose source is not on `main`. It is being imported in
[PR #144](https://github.com/UnBBayes/unbbayes/pull/144) (under `modules/`). They were **not checked** for
this page; the classes are named from that branch.

| Format | Extension | Plug-in, classes |
|---|---|---|
| MEBN with PR-OWL | `.ubf` (UnBBayes file) with an `.owl` ontology | MEBN plug-in: `unbbayes.io.mebn.UbfIO`, `PrOwlIO`; PR-OWL 2: `UbfIO2` |
| Object-oriented BN | `.oobn` | OOBN plug-in, package `unbbayes.io.oobn` |
| Multiply sectioned BN | a folder of `.net` files | MSBN plug-in: `unbbayes.io.msbn.impl.DefaultMSBNIO` |

Examples are in [`examples/mebn/`](../../examples/mebn/Asia/asia3.ubf), `examples/oobn/` and `examples/msbn/`.
To install the MEBN plug-in, see
[Installing the MEBN plug-in](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md).

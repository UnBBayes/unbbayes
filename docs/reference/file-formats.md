# File formats

<!-- tutorial-test: unbbayes.docs.FileFormatsReferencePageTest -->

The file formats that UnBBayes reads and writes, the class that handles each one, and what is lost when you
save. For how to open and save in the editor, see [Open and save](../user-guide/editor.md#open-and-save).

*Em português: [Formatos de arquivo](../pt/referencia-formatos.md).*

!!! success "Checked by a test"
    [`FileFormatsReferencePageTest`](../../src/test/java/unbbayes/docs/FileFormatsReferencePageTest.java) saves
    example networks in each format, opens the saved files and compares them with the originals. It checks every
    cell of the table [What each format keeps](#what-each-format-keeps) and the example warning.

## Summary

| Format | Extension | Read by | Written by | Editor | Text mode |
|---|---|---|---|---|---|
| Hugin NET | `.net` | `NetIO` | `NetIO` | open, save | read (`CountCompatibleNetIO`) |
| NET compressed with GZIP | `.net.gz` | `GZIPNetIO` | `GZIPNetIO` | open, save | no |
| UnBBayes XMLBIF 0.4, 0.5, 0.6 | `.xml` | `XMLBIFIO` | `XMLBIFIO` (always 0.6) | open, save | read |
| Netica DNE | `.dne` | `DneIO` | `DneIO`, from Java only (see [below](#netica-dne)) | open only | read |
| libDAI factor graph | `.fg` | none | `LibDAIFactorGraphIO` | save only | no |
| Junction tree structure | `.json` | none | `JSONStructureIO` | no | write, with `-json` |
| Evidence for text mode | any, usually `.txt` | `EvidenceIO` | none | no | read, with `-i` |

All classes are in the package [`unbbayes.io`](../../src/main/java/unbbayes/io/NetIO.java) (`JSONStructureIO`
in `unbbayes.io.structure`). They implement `BaseIO` (`load(File)`, `save(File, Graph)`).

The editor does not call these classes directly. It uses the plug-ins in the `plugins/` folder of the release, one for
each of the first five formats, and picks the class from the file extension. Text mode
([`TextModeRunner`](../../src/main/java/unbbayes/example/TextModeRunner.java)) has its own list: `.net` (with
`CountCompatibleNetIO`), `.dne` and `.xml`. A `.net.gz` file given to `-n` is not recognised: text mode prints its help.

Formats of the plug-ins (MEBN/PR-OWL, OOBN, MSBN) are listed at the [end of this page](#formats-of-plug-ins).

## What each format keeps

"Yes" means that the saved file, opened again, has the same as the network that was saved. `.net.gz` is the same as
`.net`.

| What | .net | .xml | .dne |
|---|---|---|---|
| Nodes, states, arcs and tables | yes | yes | yes |
| Decision and utility nodes | yes | yes | yes |
| Continuous nodes | no | yes | no |
| Descriptions, also with line breaks | yes | yes | yes |
| Node names with parentheses | yes | yes | no |
| A network name with spaces | yes | yes | no |
| Node positions | yes | yes | yes |
| Node colours | yes | yes | no |
| The size of a single node | no | yes | no |
| The note *learned from a file* | yes | yes | no |

- **Continuous nodes** are never dropped in silence: saving stops with a message that names the node and, for `.net`,
  tells you to use XMLBIF.
- **The order of a node's parents** can change when you change format, for example from `[B, E]` to `[E, B]` when
  `asia.net` is saved as `.xml`. The probabilities don't change.
- **The note *learned from a file*** has the names of the columns that a network was learned from, and a random number, so
  that UnBBayes can ask you before an online model sees the network. It never has the file's name, its number of rows or a
  value. A format with no place for it, such as `.dne`, `.fg` or one of a plug-in, has it beside the network, in
  `<file>.provenance.json`: keep the two files together. UnBBayes keeps the note since version 4.53.0. Older versions open
  these files, and lose the note when they save. **The names of the columns stay in the note, also after you delete their
  nodes.** Before you share a network, open its file, or the one beside it, in a text editor and search for
  `FromFile`. Unpack a `.net.gz` first.

## Warnings when a file opens

Some problems don't stop a file from opening. The editor then lists them in a window titled *Opened with warnings*;
from Java, call `getLoadWarnings()` after `load`. For example, `examples/mebn/CGU/FraudInPublicProcurement-SSBN.net`
opens with this one:

> The node hierarchy was written by an older version without escapes: 16 labels were read as folders and repaired

| Format | You are warned when |
|---|---|
| `.net` | Hugin's own declarations (`HR_...`) were left out; a table is empty; a hierarchy or a quote written by an older version was repaired or cut |
| `.xml` | the file was read as another version than the one it declares |
| `.dne` | a `user` block or a solved decision's policy was left out; a node has no table, or only an `equation`, so UnBBayes makes its states equally likely; the state titles don't fit the states; a node has a `kind` that UnBBayes doesn't know; a node has names for its states and also number ranges (`levels`), and the ranges were left out; a node has `evidence`, or one that can't be used |

A table reported as empty has to be filled in before you compile the network.

## Hugin NET

`.net`, the text format of [Hugin](https://www.hugin.com/). It is UnBBayes's main format and the one used
by most examples. Class: [`NetIO`](../../src/main/java/unbbayes/io/NetIO.java).

**What is read**: the `net` block (`name`, `node_size`, `tree`, UnBBayes colours), `node`, `decision`,
`utility` and `continuous node` blocks (`label` as the description, `position`, `states`, UnBBayes
explanation fields), and `potential` blocks (`data`, `normal`).

**Limits**

- **Attributes UnBBayes does not know are dropped.** In a node, an unknown attribute such as `subtype` prints
  `This file do not conform with the NET specification. l.10: Unknown statement: subtype` on the console, and the file
  still opens. Unknown attributes of the `net` block, for example its `label`, are dropped without a message.
- **Continuous nodes cannot be saved**, as `examples/bn/xml-bif/CN.xml` shows. Use XMLBIF.
- **Individual node sizes are not saved.** A node made wider in XMLBIF 0.6 (for example `Sprinkler` in
  `WetGrass_XMLBIF6.xml`, 101×60) comes back at the network's node size.

The note *learned from a file* is the attribute `UnBBayes_LearnedFromFile` of the `net` block, with a JSON text in ASCII.

**Notes** of a node or of the network are the attribute `UnBBayes_Notes`, one quoted string with `\n` for a line break, in the `node`, `decision` or `utility` block or in the `net` block. An explanation node keeps its text in `%descricao` instead. Without notes nothing is written, older versions open the file with a warning for each note and skip it, and the other formats don't keep it.

**Tables of counts** (Dirichlet parameters) are the ones that the network attribute `UnBBayes_Count_Tables` names, for example
in [`src/test/resources/N1N2N3_counts.net`](../../src/test/resources/N1N2N3_counts.net). From UnBBayes 5.0, `NetIO` divides
each column by its sum when it opens the file, and a column of zeros becomes an even split. So the editor shows probabilities.

- **Saving writes the counts again**, with the attribute, also after the network was compiled.
- **A table that you changed is saved with its probabilities.** Its node leaves the attribute.

Before UnBBayes 5.0, the editor shows the counts themselves until the network is compiled, and saving leaves the attribute out.

**Text mode** reads `.net` with [`CountCompatibleNetIO`](../../src/main/java/unbbayes/io/CountCompatibleNetIO.java),
a `NetIO` that keeps every table as counts if the file has no such attribute.

## NET compressed with GZIP

`.net.gz`, a `.net` file compressed with GZIP, for large networks. Class:
[`GZIPNetIO`](../../src/main/java/unbbayes/io/GZIPNetIO.java), a `NetIO`. It keeps and loses exactly what
`.net` does. In the editor's file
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
- **Writing**: always version 0.6 (`<XMLBIF version="0.6">`), whatever version the file had.
- **The note *learned from a file*** is a comment before the header, `<!-- unbbayes.learnedFromFile {...} -->`. Older
  versions refuse a file with an attribute or an element that they don't know, and skip a comment.

XMLBIF 0.6 is the most complete format: it is the only one that keeps continuous nodes and the size of a single node.

## Netica DNE

`.dne`, the text format of [Netica](https://www.norsys.com/). Class:
[`DneIO`](../../src/main/java/unbbayes/io/DneIO.java). The editor opens it but does not offer it for saving. From
Java, `DneIO.save` writes it: see
[Open and save other formats with the API](../tutorials/file-formats-tutorial-api.md).

**What is read**: the name of the network, and for each `node` its `title` (as the description), `states`,
`statetitles`, `levels`, `numstates`, `parents`, `probs`, `functable`, the `center` of its `visual` block (as the position) and its `kind`,
with decision and utility nodes. The lines of a node can be in any order. A node made from a template (`define node T {...}` and
`node A (T) {...}`) gets the lines of the template that it doesn't have itself, also the table. The rest is ignored, for example comments, fonts
and node sets.

**Limits**

- **Netica title nodes** (`kind = CONSTANT`, for example `TITLE1` in `coma.dne`) are loaded as nodes with one state,
  `constant`, and are saved that way in every format.
- **Number ranges** (`levels`) become the states of a node with `discrete = FALSE` that has no names for its states, for
  example `0To2`. If the node has names, they are used and the ranges are left out, with a message.
- **States without names**: with `discrete = TRUE`, each number of `levels` is the name of a state, for example `2020`. A number
  that is there again gets another name, `2020_2`. With only `numstates`, the names are `state0`, `state1` and so on, because
  Netica counts them from 0. `numstates` can be 10,000 at most.
- **`@imposs`** in a table is a case that the author holds for impossible. If a file has one, every node with more than one state
  gets the extra state `absurd` for these cases. **`@undef`** is a case without probabilities: all states are equally likely
  there, and a message names the node.
- **A table with too few or too many values** isn't read: the file doesn't open, and the message names the node and the line.
  The same goes for a table of more than 10 million values.
- **A node without `probs` and `functable`** gets the same probability for every state, as in Netica, and a message names it.
  Its `belief` isn't used: it is the result that Netica last showed, with the evidence of that moment. If such a
  node has an `equation`, Netica calculates its table from it. UnBBayes doesn't read equations, so fill in that table yourself.
- **Evidence** is entered by the first *Compile* after the file is opened, and by `open_network` of the assistant and MCP. After
  that it is evidence like any other: *Undo*, *Reset* or a later *Compile* takes it back. A message names the nodes, and saving
  the network doesn't keep it. The forms are a state (`evidence = young`), the number of a state counted from 0 (`#0` or `0` is the
  first one, also on a node with ranges), an option of a decision, and likelihoods (`(0.5, 0.1)`). A measured value (`value = 5`, or
  a number with a decimal point in `evidence`) goes to its range, or to the state that has this value. On the border of two ranges it
  goes to the upper one. If a node has both `evidence` and `value`, `evidence` counts.
  Any other evidence is left out, and a message names it. A Java program enters it with
  [`FileEvidence`](../../src/main/java/unbbayes/io/FileEvidence.java). The web version enters it when the
  file is opened; the other plug-ins and text mode don't enter it.
- **Names must be Netica identifiers when saving**: letters, digits and `_`. Other characters are replaced, so
  `Chest-clinic` becomes `Chest_clinic`.
- **Continuous nodes cannot be saved.**

## libDAI factor graph

`.fg`, the factor-graph format of [libDAI](https://staff.fnwi.uva.nl/j.m.mooij/libDAI/). Class:
[`LibDAIFactorGraphIO`](../../src/main/java/unbbayes/io/LibDAIFactorGraphIO.java). Write only: it writes one
factor per node (its variables, their numbers of states and the table entries) and cannot load.
The editor offers it in **Save as...**. Continuous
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

## Formats of plug-ins

These formats belong to plug-ins, whose source is under `modules/`. What they lose when saving was **not
checked** for this page.

| Format | Extension | Plug-in, classes |
|---|---|---|
| MEBN with PR-OWL | `.ubf` (UnBBayes file) with an `.owl` ontology | MEBN plug-in: `unbbayes.io.mebn.UbfIO`, `PrOwlIO`; PR-OWL 2: `UbfIO2` |
| Object-oriented BN | `.oobn` | OOBN plug-in, `unbbayes.io.oobn.impl.DefaultOOBNIO` |
| Multiply sectioned BN | a folder of `.net` files | MSBN plug-in: `unbbayes.io.msbn.impl.DefaultMSBNIO` |

Examples are in [`examples/mebn/`](../../examples/mebn/Asia/asia3.ubf), `examples/oobn/` and `examples/msbn/`.
To install the MEBN plug-in, see
[Installing the MEBN plug-in](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md).

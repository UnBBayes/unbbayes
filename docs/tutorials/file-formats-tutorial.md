# Open and save other formats

UnBBayes keeps networks in the Hugin `.net` format, but it also opens networks made with
[Netica](https://www.norsys.com/) (`.dne`) and saves them in two more formats: its own XMLBIF (`.xml`), the most
complete one, and `.net` compressed with GZIP (`.net.gz`), for large networks. This tutorial opens a Netica
network, saves it in both formats, opens the saved files and checks that the probabilities did not change. It
takes about ten minutes.

*Em português: [Abrir e salvar outros formatos](../pt/formatos-de-arquivo.md).
Without the editor, from Java code: [Open and save other formats with the API](file-formats-tutorial-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md), which shows how to open a network and compile it.

<!-- tutorial-test: unbbayes.docs.FileFormatsPageTest -->
<!-- The test opens release-examples/bn/dne/Threat_Assessment.dne, compiles it, saves it as .xml and .net.gz, opens
     each saved file, compiles it, and checks the table of this page and of docs/pt/formatos-de-arquivo.md, and the
     belief lines Netica wrote into the file (#412, #443). -->

!!! success "Checked by a test"
    Every number on this page is recomputed from `Threat_Assessment.dne` on each build by
    [`FileFormatsPageTest`](../../src/test/java/unbbayes/docs/FileFormatsPageTest.java), which saves and reopens
    the network in each format, so what you see is what UnBBayes gives. See [Tutorials](index.md) for the others.

## Nothing to install

The readers and writers of these formats are plug-ins that come with UnBBayes: the `plugins/` folder of your
UnBBayes folder has `unbbayes.io.DneIO` (Netica), `unbbayes.io.XMLBIFIO` (XMLBIF) and `unbbayes.io.GZIPNetIO`
(NET in GZIP), next to `unbbayes.io.NetIO` (NET). The editor picks one from the file's extension.

## 1. Open the Netica file

Choose **File > Open...** and open `examples/bn/dne/Threat_Assessment.dne` from your UnBBayes folder
([`Threat_Assessment.dne`](../../release-examples/bn/dne/Threat_Assessment.dne) in the source code).

![Threat_Assessment.dne open: thirteen nodes around IDPlatform, the window titled Threat_Assessment_v3](../assets/tutorials/file-formats/light/01-open.png#only-light)
![Threat_Assessment.dne open: thirteen nodes around IDPlatform, the window titled Threat_Assessment_v3](../assets/tutorials/file-formats/dark/01-open.png#only-dark)

The network judges whether an aircraft on the radar is a threat. **IDPlatform**, the type of aircraft, explains
what the sensors report: the transponder answer (**IFF**), the radar's recognition (**ATR**), **Speed**,
**Altitude** and the electronic signals (**ESM**). **Threat** depends on the aircraft, its **AttackProfile** and the
**Intelligence** reports. The window's title shows the network's name inside the file, `Threat_Assessment_v3`,
and then the file name.

## 2. Compile it

Click **Compile Bayesian Network** in the window's toolbar.

![Threat_Assessment compiled: the probabilities of every node, Threat High 33.55 %](../assets/tutorials/file-formats/light/02-compiled.png#only-light)
![Threat_Assessment compiled: the probabilities of every node, Threat High 33.55 %](../assets/tutorials/file-formats/dark/02-compiled.png#only-dark)

Before any sensor report, a track is a threat with probability 33.55 %. Netica stores its own answer in the file:
each node has a `belief` line with the probabilities Netica computed when it saved the network. For Threat it is
`belief = (0.3354952, 0.6645048)`: UnBBayes reads Netica's tables and gets the same numbers (the table in
[step 6](#6-open-the-saved-files) compares them).

The nodes of a Netica file keep Netica's positions. The boxes of the compiled view are larger than Netica's, so
some overlap (Speed and Altitude are behind ATR and IDPlatform here): drag them apart if you need to.

## 3. Save as XMLBIF

1. Choose **File > Save as...**.
2. Type the name `Threat_Assessment.xml` and click **Save**. The extension chooses the format: `.xml` is XMLBIF.

![The Save dialog: File Name Threat_Assessment.xml; Files of Type lists Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz)](../assets/tutorials/file-formats/light/03-save-as.png#only-light)
![The Save dialog: File Name Threat_Assessment.xml; Files of Type lists Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz)](../assets/tutorials/file-formats/dark/03-save-as.png#only-dark)

UnBBayes says **File saved**. Click **OK**. The window's title now names the new file.

![The message File saved, over the compiled network](../assets/tutorials/file-formats/light/04-saved.png#only-light)
![The message File saved, over the compiled network](../assets/tutorials/file-formats/dark/04-saved.png#only-dark)

You can save while the network is compiled, as here, or in edit mode: the file is the same.

## 4. Save as NET in GZIP

Do the same again with the name `Threat_Assessment.net.gz`. It is the `.net` format compressed with GZIP, so
the file is much smaller than the `.xml`.

## 5. What about saving as Netica?

The editor opens `.dne` files but does not save them yet. Try **File > Save as...** with the name
`Threat_Assessment_copy.dne`: UnBBayes answers that it *cannot handle this file format* and lists the formats it
saves. No file is written.

![The error: This module cannot handle this file format; Expected format: Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz), LibDAI's factor graph (.fg)](../assets/tutorials/file-formats/light/05-dne-refused.png#only-light)
![The error: This module cannot handle this file format; Expected format: Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz), LibDAI's factor graph (.fg)](../assets/tutorials/file-formats/dark/05-dne-refused.png#only-dark)

The Netica writer exists, but it is offered only from Java until its files are checked in Netica:
[Open and save other formats with the API](file-formats-tutorial-api.md) saves a `.dne` and reads it back.

## 6. Open the saved files

1. Choose **File > Open...** and open `Threat_Assessment.xml`. Click **Compile Bayesian Network**.
2. Do the same with `Threat_Assessment.net.gz`.

![Threat_Assessment.xml open and compiled: the same probabilities](../assets/tutorials/file-formats/light/06-xml.png#only-light)
![Threat_Assessment.xml open and compiled: the same probabilities](../assets/tutorials/file-formats/dark/06-xml.png#only-dark)

![Threat_Assessment.net.gz open and compiled: the same probabilities](../assets/tutorials/file-formats/light/07-gz.png#only-light)
![Threat_Assessment.net.gz open and compiled: the same probabilities](../assets/tutorials/file-formats/dark/07-gz.png#only-dark)

Each file gives the probabilities of step 2, the same as Netica's:

| Node | State | In Netica's file | Opened from .dne | Opened from .xml | Opened from .net.gz |
|---|---|---|---|---|---|
| Threat | High | 33.55 % | 33.55 % | 33.55 % | 33.55 % |
| AttackProfile | Aggresive | 26 % | 26 % | 26 % | 26 % |
| IFF | Garbled | 28.85 % | 28.85 % | 28.85 % | 28.85 % |
| IDPlatform | Airliner | 15.37 % | 15.37 % | 15.37 % | 15.37 % |
| Hostility | Hostile | 15 % | 15 % | 15 % | 15 % |

The tables, states and positions came through both formats. What each format keeps and loses in other networks
(for example, `.net` cannot hold continuous nodes; XMLBIF keeps everything) is in [File formats](../reference/file-formats.md).

## Known issues

- [#621](https://github.com/UnBBayes/unbbayes/issues/621): a Netica file with *title nodes* (text boxes, such as
  the title and copyright of `coma.dne` or `Pathfinder.dne` in the source code's `examples/bn/dne/`) opens and
  compiles, but cannot be saved in any format; as `.xml` it writes a file that does not open.
  `Threat_Assessment.dne` has none.
- [#622](https://github.com/UnBBayes/unbbayes/issues/622): the window's title shows the file name in lower case
  (`threat_assessment.dne`).

## Next steps

- [Open and save other formats with the API](file-formats-tutorial-api.md): the same conversions from Java code,
  Netica included.
- [File formats](../reference/file-formats.md): every format, and what it keeps.

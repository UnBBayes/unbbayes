# Try multi-entity decision graphs

An MEBN model (see [A first MEBN model and query](mebn.md)) answers "what is likely?". A *multi-entity decision
graph* (MEDG) also answers "what should I do?": it adds **decision** nodes (choices you make) and **utility** nodes
(how much you value the outcome) to MEBN. For a question about one decision, UnBBayes builds a
*situation-specific influence diagram* (SSID) from the model and the facts you load, and gives the expected
utility of each choice. In this tutorial you open a small fishery model, load four years of observations, and
ask how much fish to allow caught in the North Sea in 2015. It takes about five minutes.

*Em português: [Experimentar os grafos de decisão multi-entidade](../pt/medg.md).
Without the editor, from Java code: [Try multi-entity decision graphs with the API](medg-api.md).*

!!! warning "Experimental"
    The MEDG plug-in is **experimental**: it works for the steps below, but it has rough edges (see
    [Known issues](#known-issues)) and may change. Use it to try the idea, not for decisions that matter.

Before you start, [install and run UnBBayes](../get-started/install.md) and try
[A first MEBN model and query](mebn.md): this page uses the same MEBN editor.

<!-- tutorial-test: unbbayes.docs.MedgPageTest -->
<!-- MedgPageTest opens the same file with the same reader, loads the same observations, runs the same query
     with the SSID generator, and checks the three tables of this page and of docs/pt/medg.md (#681, #443). -->

!!! success "Checked by a test"
    The observations and every number of step 4 are recomputed from `fisher.ubf` and `fisher.plm` on each build
    by [`MedgPageTest`](../../modules/unbbayes.prs.medg/src/test/java/unbbayes/docs/MedgPageTest.java), so the
    numbers you see are the numbers UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the MEDG plug-in

MEDG needs two other plug-ins. From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
these three and unzip them into the `plugins/` folder of your UnBBayes folder:

- the MEBN plug-in, `unbbayes.prs.mebn-<version>-dist.zip`;
- the PR-OWL 2 Protégé plug-in, `unbbayes.gui.mebn.ontology.protege-<version>-dist.zip` (MEDG models are
  PR-OWL 2 ontologies);
- the MEDG plug-in, `unbbayes.prs.medg-<version>-dist.zip`.

Start UnBBayes again (`unbbayes.sh`, or `unbbayes.bat` on Windows).

## The model

The MEDG plug-in's folder has the example in `examples/fisher/`
(`plugins/unbbayes.prs.medg-<version>/examples/fisher/` in your UnBBayes folder,
[`modules/unbbayes.prs.medg/release-examples/fisher/`](../../modules/unbbayes.prs.medg/release-examples/fisher/)
in the source code): the model, `fisher.ubf` with its ontology `fisher.owl`, and the observations, `fisher.plm`.

A fishery agency sets, each year, how much fish may be caught in a sea. Its one MFrag, **FisherMFrag**, has, for
a sea and a year:

- **ActualFishVolume** (`Low`, `Medium`, `High`): how much fish there really is. It depends on the fish and on
  the catch allowed the year before;
- **ObservedFishVolume**: what a survey counts, a noisy view of the actual volume;
- **AllowableCatchVolume** (`Low`, `Medium`, `High`), a **decision**: the catch the agency allows, chosen after
  seeing the survey;
- **UtilitySea**, a **utility**: what that year's catch is worth to the agency. In this example it looks only
  at the catch: 100 for `High`, 1 for `Medium`, 0 for `Low`.

The observations name one sea, NORTHSEA, and the years 2012 to 2016, each with the one before it. The surveys
counted:

| Year | Observed fish volume |
|---|---|
| YEAR2012 | High |
| YEAR2013 | High |
| YEAR2014 | Medium |
| YEAR2015 | Low |

## 1. Open the model

Choose **File > Open...** and open `fisher.ubf`. UnBBayes asks which reader to use: choose
**PR-OWL 2 Decision** and click **OK**. (The other reader doesn't know decision
and utility nodes.) UnBBayes asks only for models that have such nodes; up to MEDG 0.1.1, it asked for every `.ubf`.

![The question "I/O extension conflict": "More than one I/O component can handle this file extension. Please, choose one.", with PR-OWL 2 Decision chosen](../assets/tutorials/medg/light/01-reader.png#only-light)
![The question "I/O extension conflict": "More than one I/O component can handle this file extension. Please, choose one.", with PR-OWL 2 Decision chosen](../assets/tutorials/medg/dark/01-reader.png#only-dark)

The MEBN editor opens the model. Click **FisherMFrag** in the MTheory tree to see it: the decision is the
lilac rectangle, the utility the pink diamond.

![FisherMFrag: context nodes at the top, the input nodes ActualFishVolume(sea, tPrev) and AllowableCatchVolume(sea, tPrev), the resident nodes ActualFishVolume(sea, t) and ObservedFishVolume(sea, t), the decision AllowableCatchVolume(sea, t) and the utility UtilitySea](../assets/tutorials/medg/light/02-mtheory.png#only-light)
![FisherMFrag: context nodes at the top, the input nodes ActualFishVolume(sea, tPrev) and AllowableCatchVolume(sea, tPrev), the resident nodes ActualFishVolume(sea, t) and ObservedFishVolume(sea, t), the decision AllowableCatchVolume(sea, t) and the utility UtilitySea](../assets/tutorials/medg/dark/02-mtheory.png#only-dark)

To add a decision or utility node yourself, open the last button of the node palette (**...**): MEDG adds **Decision** and **Utility** there, next to MEBN's **Identity node**, each with its icon. Since MEDG 0.1.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![The node palette's ... list open: Utility, Identity node and Decision, each with its icon](../assets/tutorials/medg/light/02-node-types.png#only-light)
![The node palette's ... list open: Utility, Identity node and Decision, each with its icon](../assets/tutorials/medg/dark/02-node-types.png#only-dark)

## 2. Load the observations

The first button right of **KB: Default** is **Load Knowledge Base**: click it, open `fisher.plm` from the
same folder, and click **OK** on the message that it was loaded. The model now knows the sea, the years and the
four surveys of the table above.

## 3. Choose the SSID generator

Click **Open MEBN Options** (the gear of the tool bar), open the **SSBN Algorithm** tab, choose
**SSID generator** and click **Confirm**. The default algorithm builds Bayesian networks only; the SSID generator
keeps the decisions and utilities and builds an influence diagram.

![MEBN Options, SSBN Algorithm tab: SSID generator chosen, next to Default Algorithm and Bayes-Ball Algorithm; below, the SSID options, Automatically connect decision node instances unticked](../assets/tutorials/medg/light/03-options.png#only-light)
![MEBN Options, SSBN Algorithm tab: SSID generator chosen, next to Default Algorithm and Bayes-Ball Algorithm; below, the SSID options, Automatically connect decision node instances unticked](../assets/tutorials/medg/dark/03-options.png#only-dark)

## 4. Ask about the 2015 decision

Click the first button of the tool bar, **Execute Query**. Select **AllowableCatchVolume(sea, t)** and click the
green arrow. Choose the arguments, **NORTHSEA** for the sea and **YEAR2015** for the year, then click the last
button, **Execute Query**.

UnBBayes builds an influence diagram of 19 nodes (the fish volume, catch decision and utility of each year from
2012 to 2016, and the surveys after 2012), compiles it and opens it in a window named after your question,
**SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)**. The drawing has one row of nodes per year and opens on the
decision you asked about. The evidence tree on the left has every node; the picture shows it with all but two
closed.

![The SSID window, titled "SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)": in the evidence tree, ActualFishVolume__NORTHSEA_YEAR2015 Low 99.66 % and AllowableCatchVolume__NORTHSEA_YEAR2015 High 400, Low 300, Medium 301; in the drawing, the 2015 survey, decision AllowableCatchVolume__NORTHSEA_YEAR2015 and utility UtilitySea__NORTHSEA_YEAR2015](../assets/tutorials/medg/light/04-ssid.png#only-light)
![The SSID window, titled "SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)": in the evidence tree, ActualFishVolume__NORTHSEA_YEAR2015 Low 99.66 % and AllowableCatchVolume__NORTHSEA_YEAR2015 High 400, Low 300, Medium 301; in the drawing, the 2015 survey, decision AllowableCatchVolume__NORTHSEA_YEAR2015 and utility UtilitySea__NORTHSEA_YEAR2015](../assets/tutorials/medg/dark/04-ssid.png#only-dark)

For a decision node the tree shows the **expected utility** of each choice, given the observations, instead of
a probability:

| Catch allowed in 2015 | Expected utility |
|---|---|
| High | 400 |
| Medium | 301 |
| Low | 300 |

Each figure adds up the utility nodes of all the years in the diagram, so only the differences matter: allowing
a `High` catch is worth 100 more than `Low`, and `Medium` 1 more. The best choice is the largest, `High`.

The chance nodes show probabilities, as in an SSBN. After a `Low` survey in 2015, the fish that year are almost
certainly low:

| State | ActualFishVolume in 2015 |
|---|---|
| High | 0.16 % |
| Medium | 0.18 % |
| Low | 99.66 % |
| absurd | 0.00 % |

The fish don't change the choice, because in this example the utility looks only at the catch. Give
**UtilitySea** a table that also looks at **ActualFishVolume** (a large catch from a small stock is worth less)
and the observations start to matter: that is the kind of trade-off MEDG is for.

## Known issues

- Some node names have the year in lower case (`year2012`, `year2014`), although the model and the observations
  write `YEAR2012` ([#696](https://github.com/UnBBayes/unbbayes/issues/696)).
- The plug-in's names (**SSID generator**, **PR-OWL 2 Decision**) are in English in every language: they come from
  the plug-in's manifest, which has no translations ([#688](https://github.com/UnBBayes/unbbayes/issues/688)).
- The example's utility looks only at the catch, so `High` always wins; it shows how the pieces fit, not a real
  fishery policy.

## Next steps

- [Try multi-entity decision graphs with the API](medg-api.md): the same steps from Java code.
- [Make a decision with an influence diagram](influence-diagrams.md): decisions and utilities in a single
  network, without MEBN.
- [A PR-OWL 2 ontology in the MEBN editor](prowl2.md): the ontology language MEDG models are written in.

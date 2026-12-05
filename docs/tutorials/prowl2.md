# A PR-OWL 2 ontology in the MEBN editor

In [A first MEBN model and query](mebn.md) the MTheory (the MEBN model) and the situation are two files: a
PR-OWL ontology and a PowerLoom knowledge base. *PR-OWL 2* puts both in one OWL 2 ontology: the MTheory's
random variables are tied to the ontology's classes and properties, and the situation is the ontology's own
individuals and facts, so an OWL reasoner answers the questions MEBN asks about it. In this tutorial you open
the *Vehicle identification* ontology in the MEBN editor, choose the PR-OWL 2 knowledge base, and ask what kind
of object a sensor saw. It takes about fifteen minutes.

*Em português: [Uma ontologia PR-OWL 2 no editor MEBN](../pt/prowl2.md).
Without the editor, from Java code or a command: [A PR-OWL 2 ontology in text mode](prowl2-api.md).*

Before you start, do [A first MEBN model and query](mebn.md): this page uses the same editor, the same Query
dialog and the same kind of SSBN.

<!-- tutorial-test: unbbayes.docs.Prowl2PageTest -->
<!-- Prowl2PageTest (text-mode module) runs the same query with the text-mode plug-in's knowledge base and checks
     the table of results of this page, of docs/pt/prowl2.md and of prowl2-api.md (#421, #443).
     Prowl2ProtegePageTest (Protégé module) runs it with the Protégé knowledge base and checks the Protégé table.
     The screenshots come from tools/docs-screenshots/Prowl2Tutorial.java, Prowl2ProtegeTutorial.java and
     Prowl2RlTutorial.java, which drive the editor. -->

!!! success "Checked by a test"
    On each build,
    [`Prowl2PageTest`](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/java/unbbayes/docs/Prowl2PageTest.java)
    runs the query again, with the knowledge base this page chooses, and checks the table of results;
    [`Prowl2ProtegePageTest`](../../modules/unbbayes.gui.mebn.ontology.protege/src/test/java/unbbayes/docs/Prowl2ProtegePageTest.java)
    does the same with the Protégé knowledge base. See [Tutorials](index.md) for the others.

## Install the plug-ins

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download two plug-ins and unzip
them into the `plugins/` folder of your UnBBayes folder:

- the MEBN plug-in, `unbbayes.prs.mebn-<version>-dist.zip`;
- the PR-OWL 2 text-mode plug-in, `unbbayes.prs.mebn.ontology.prowl2.textmode-<version>-dist.zip`. Despite its
  name, it also adds PR-OWL 2 to the editor: a file reader, a knowledge base backed by an OWL reasoner
  (HermiT), and two tabs.

Start UnBBayes again.

## The ontology

The text-mode plug-in's folder has the example `resources/VehicleIdentification/`
(`plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-<version>/resources/VehicleIdentification/` in your
UnBBayes folder). It is a small surveillance problem. A sensor report says what kind of object it saw and how
fast it moved; the terrain and the weather of the region change how much the report can be trusted.

- `VehicleIdentification.owl`: the ontology. The MTheory, *VehiclesIdentification_MTheory*, has 6 MFrags and 12
  random variables, such as **ObjectType(obj)** (tracked vehicle, wheeled vehicle or not a vehicle),
  **ImageTypeReport(rpt)**, **MTI(rpt, t)** (the speed a moving target indicator reports) and
  **TerrainType(rgn)**. The situation has two objects, two regions and four reports; among them, the report **Rpt1** is
  about the object **Obj1** in the region **Rgn1**, the image says *Tracked*, the speed at T1 is *Slow*, and the
  terrain is *VeryRough*.
- `VehicleIdentification.ubf`: the editor's layout of the MTheory. Open this one.
- `catalog-v001.xml`: points the ontology's import of the PR-OWL 2 upper ontology to the local copy
  `../pr-owl2.owl`, so nothing is downloaded.

Keep the three files together.

## 1. Open the ontology

Choose **File > Open...** and open `VehicleIdentification.ubf`. Two readers can open a `.ubf` file now, so
UnBBayes asks which one to use. Choose **UnBBayes File with PR-OWL 2 and structural reasoner** and click
**OK**.

![The question "I/O extension conflict": "More than one I/O component can handle this file extension. Please, choose one.", with UnBBayes File with PR-OWL 2 and structural reasoner chosen](../assets/tutorials/prowl2/light/01-reader.png#only-light)
![The question "I/O extension conflict": "More than one I/O component can handle this file extension. Please, choose one.", with UnBBayes File with PR-OWL 2 and structural reasoner chosen](../assets/tutorials/prowl2/dark/01-reader.png#only-dark)

The other reader, *UnBBayes File*, is the PR-OWL 1 one of [A first MEBN model and query](mebn.md); it does not
read PR-OWL 2.

## 2. Look at the MTheory

The MEBN editor opens with two more tabs than in the MEBN tutorial: **Property2Node**, which ties random
variables to the ontology's properties, and **Imports**, the ontologies this one imports. In the MTheory tree,
double-click **Object_MFrag**.

![The MEBN editor with the tabs MTheory, Property2Node and Imports; Object_MFrag open: the context nodes isA(obj, Object), isA(rgn, Region) and rgn = Location(obj), the input node TerrainType(rgn) and the resident node ObjectType(obj); the tool bar says KB: Default](../assets/tutorials/prowl2/light/02-mtheory.png#only-light)
![The MEBN editor with the tabs MTheory, Property2Node and Imports; Object_MFrag open: the context nodes isA(obj, Object), isA(rgn, Region) and rgn = Location(obj), the input node TerrainType(rgn) and the resident node ObjectType(obj); the tool bar says KB: Default](../assets/tutorials/prowl2/dark/02-mtheory.png#only-dark)

**ObjectType(obj)** is defined here. Its context nodes say what *obj* and *rgn* are: an *Object*, a *Region*,
and the region where the object is (**rgn = Location(obj)**). With PR-OWL 2 the OWL reasoner answers these
questions from the ontology's classes and properties; there is no PowerLoom file to load.

## 3. Choose the PR-OWL 2 knowledge base

The tool bar says **KB: Default**: the PowerLoom knowledge base of the MEBN tutorial, which knows nothing about
this ontology's individuals. Click the gear button of the tool bar, **Open MEBN Options**. In the
**Knowledge Base** tab, select **PR-OWL 2 adaptive reasoner** and click **Confirm**.

![MEBN Options, Knowledge Base tab: Available Knowledge Bases, PR-OWL 2 adaptive reasoner selected; below it, the reasoner's parameters; Confirm and Cancel buttons](../assets/tutorials/prowl2/light/03-knowledge-base.png#only-light)
![MEBN Options, Knowledge Base tab: Available Knowledge Bases, PR-OWL 2 adaptive reasoner selected; below it, the reasoner's parameters; Confirm and Cancel buttons](../assets/tutorials/prowl2/dark/03-knowledge-base.png#only-dark)

The tool bar now says **KB: PR-OWL 2 adaptive reasoner**. Leave the reasoner's parameters as they are: the
findings come from the same ontology.

## 4. Ask what kind of object Obj1 is

Click the first button of the tool bar, **Execute Query**. Select **ObjectType(obj)** and click the green
arrow. Choose **Obj1 (Object)** for the object (argument 0); it is first in the list. Click the last button,
**Execute Query**.

![The Query dialog: "Select the arguments' values:", Object_label Obj1 (Object); Back, Close and Execute Query buttons; the tool bar says KB: PR-OWL 2 adaptive reasoner](../assets/tutorials/prowl2/light/04-query.png#only-light)
![The Query dialog: "Select the arguments' values:", Object_label Obj1 (Object); Back, Close and Execute Query buttons; the tool bar says KB: PR-OWL 2 adaptive reasoner](../assets/tutorials/prowl2/dark/04-query.png#only-dark)

UnBBayes asks the OWL reasoner which individuals and facts the query needs, builds the SSBN (the
situation-specific Bayesian network), enters the facts as findings (a green tick) and compiles it.

![The SSBN, compiled: 7 nodes; TerrainType__Rgn1 VeryRough, ImageTypeReport__Rpt1 Tracked and MTI__Rpt1_T1 Slow with a green tick at 100%; ObjectType__Obj1 Tracked 96.84%](../assets/tutorials/prowl2/light/05-ssbn.png#only-light)
![The SSBN, compiled: 7 nodes; TerrainType__Rgn1 VeryRough, ImageTypeReport__Rpt1 Tracked and MTI__Rpt1_T1 Slow with a green tick at 100%; ObjectType__Obj1 Tracked 96.84%](../assets/tutorials/prowl2/dark/05-ssbn.png#only-dark)

Obj1 is a tracked vehicle, with 96.84 %:

| Node | Most likely state | Probability |
|---|---|---|
| ObjectType__Obj1 | Tracked | **96.84 %** |
| ImageTypeReport__Rpt1 | Tracked | 100.00 % |
| MTI__Rpt1_T1 | Slow | 100.00 % |
| TerrainType__Rgn1 | VeryRough | 100.00 % |
| Speed__Obj1_T1 | Slow | 72.08 % |
| Speed__Obj1_T0 | Medium | 50.38 % |
| Weather__Rgn1 | Clear | 79.25 % |

The three nodes at 100 % are the findings, read from the ontology. The report of a tracked image, of an object
moving slowly over very rough terrain, is what makes *Tracked* likely. These are the numbers of
[the text-mode page](prowl2-api.md): the editor and the API use the same knowledge base.

## The Protégé editor

The **PR-OWL 2 Protégé** plug-in (`unbbayes.gui.mebn.ontology.protege-<version>-dist.zip`) embeds the Protégé
4.1 ontology editor in the MEBN editor, so you can edit the ontology's classes and individuals next to the
MTheory. It brings its own reader and its own knowledge base, with a choice of OWL reasoners. Unzip it into
`plugins/`, next to the MEBN plug-in, and start UnBBayes again. Its folder,
`plugins/unbbayes.gui.mebn.ontology.protege-<version>/`, has the same example in `examples/VehicleIdentification/`.

Open `VehicleIdentification.ubf` from that folder and choose **UnBBayes File with PR-OWL 2.0**.

![The question "I/O extension conflict", with UnBBayes File with PR-OWL 2.0 chosen](../assets/tutorials/prowl2-protege/light/01-reader.png#only-light)
![The question "I/O extension conflict", with UnBBayes File with PR-OWL 2.0 chosen](../assets/tutorials/prowl2-protege/dark/01-reader.png#only-dark)

The MEBN window has one more tab, **OWL2Entities**: Protégé's views of the ontology's classes, properties and
individuals. In **MEBN Options > Knowledge Base**, select **Protégé reasoners (for PR-OWL 2)**. Its parameters
show the current reasoner, HermiT; keep it, and click **Confirm**.

![MEBN Options, Knowledge Base tab: Protégé reasoners (for PR-OWL 2) selected; below it, Current reasoner HermiT and the reasoners to choose from, HermiT 1.3.1 and None](../assets/tutorials/prowl2-protege/light/02-knowledge-base.png#only-light)
![MEBN Options, Knowledge Base tab: Protégé reasoners (for PR-OWL 2) selected; below it, Current reasoner HermiT and the reasoners to choose from, HermiT 1.3.1 and None](../assets/tutorials/prowl2-protege/dark/02-knowledge-base.png#only-dark)

Run the same query, **ObjectType(Obj1)**. The SSBN is the same as with the text-mode plug-in: the same 7 nodes,
the same findings and the same probabilities.

![The SSBN, compiled: the same 7 nodes; ObjectType__Obj1 Tracked 96.84%; the window has the tabs MTheory, OWL2Entities, Imports and Property2Node](../assets/tutorials/prowl2-protege/light/03-ssbn.png#only-light)
![The SSBN, compiled: the same 7 nodes; ObjectType__Obj1 Tracked 96.84%; the window has the tabs MTheory, OWL2Entities, Imports and Property2Node](../assets/tutorials/prowl2-protege/dark/03-ssbn.png#only-dark)

| Knowledge base | SSBN nodes | P(ObjectType__Obj1 = Tracked) |
|---|---|---|
| Protégé reasoners (for PR-OWL 2) | 7 | 96.84 % |

## PR-OWL 2 RL (query not verified)

The **PR-OWL 2 RL** plug-in (`unbbayes.gui.mebn.prowl2rl-<version>-dist.zip`) is for ontologies in the OWL 2 RL
profile, a part of OWL 2 that rule engines can reason over at scale. It keeps the situation in an RDF triple
store. Install it next to the MEBN and Protégé plug-ins: it builds on both. Its example is a model for detecting fraud in
public procurement: `plugins/unbbayes.gui.mebn.prowl2rl-<version>/examples/FraudInPublicProcurement.ubf`.
Open it and choose **UnBBayes File with PR-OWL 2 RL**.

![The question "I/O extension conflict", with UnBBayes File with PR-OWL 2 RL chosen](../assets/tutorials/prowl2-rl/light/01-reader.png#only-light)
![The question "I/O extension conflict", with UnBBayes File with PR-OWL 2 RL chosen](../assets/tutorials/prowl2-rl/dark/01-reader.png#only-dark)

The MTheory, *FraudPreventionAndDetectionInPublicProcurements_MTheory*, opens. In **SuspiciousProcurement_MFrag**,
whether a procurement is suspicious, **isSuspiciousProcurement(procurement)**, depends on whether its competition
was compromised, whether a person responsible for a participating enterprise owns a suspended enterprise, and
whether its committee is suspicious.

![The MEBN editor with SuspiciousProcurement_MFrag open: context nodes isA(procurement, Procurement), isA(person, Person), isA(enterprise, Enterprise), isParticipantIn and isResponsibleFor; input nodes isCompetitionCompromised, ownsSuspendedEnterprise and hasSuspiciousCommittee; the resident node isSuspiciousProcurement(procurement)](../assets/tutorials/prowl2-rl/light/02-mtheory.png#only-light)
![The MEBN editor with SuspiciousProcurement_MFrag open: context nodes isA(procurement, Procurement), isA(person, Person), isA(enterprise, Enterprise), isParticipantIn and isResponsibleFor; input nodes isCompetitionCompromised, ownsSuspendedEnterprise and hasSuspiciousCommittee; the resident node isSuspiciousProcurement(procurement)](../assets/tutorials/prowl2-rl/dark/02-mtheory.png#only-dark)

Its knowledge base, **Triplestore Reasoner** in MEBN Options, asks a GraphDB server for the individuals and
facts: you give it the server's address and a repository with the ontology loaded, and click **Connect**.

![MEBN Options, Knowledge Base tab: Triplestore Reasoner selected; below it, Connection Configuration with empty Database URL and Repository Name fields, a Connect button and a red OFF status](../assets/tutorials/prowl2-rl/light/03-knowledge-base.png#only-light)
![MEBN Options, Knowledge Base tab: Triplestore Reasoner selected; below it, Connection Configuration with empty Database URL and Repository Name fields, a Connect button and a red OFF status](../assets/tutorials/prowl2-rl/dark/03-knowledge-base.png#only-dark)

The zip ships no server and no repository data, so this tutorial stops here. Without a connection, a query
such as isSuspiciousProcurement(procurement1) ends in an error, and the other knowledge base, Protégé
reasoners, gives an SSBN of one node with no findings
([#606](https://github.com/UnBBayes/unbbayes/issues/606)).

## Known issues

- [#606](https://github.com/UnBBayes/unbbayes/issues/606): PR-OWL 2 RL queries need a GraphDB server, and
  without one Execute Query ends in an error.
- [#602](https://github.com/UnBBayes/unbbayes/issues/602): in the Portuguese interface, the PR-OWL 2 reader,
  knowledge base and tabs keep their English names; in the dark theme, the reasoner's parameters in MEBN
  Options are on a white panel.
- [#573](https://github.com/UnBBayes/unbbayes/issues/573): in the dark theme, some MEBN text is hard to read
  (the Description box, the argument labels of the Query dialog).
- [#557](https://github.com/UnBBayes/unbbayes/issues/557): the SSBN algorithm prints a long trace on standard
  output (in the terminal you started UnBBayes from).
- The MEBN buttons have icons and no text; hover over a button to see its name.

## Next steps

- [A PR-OWL 2 ontology in text mode](prowl2-api.md): the same query from Java code, or with one command.
- [A first MEBN model and query](mebn.md): MEBN with a PR-OWL 1 MTheory and a PowerLoom situation.
- [The PR-OWL 2 text-mode plug-in](../wiki/the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md): the
  older notes on the plug-in's editor features.
- [PR-OWL](https://www.pr-owl.org/): the language, and the PR-OWL 2 upper ontology.

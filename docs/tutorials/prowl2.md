# A PR-OWL 2 ontology in the MEBN editor

In [A first MEBN model and query](mebn.md) the MTheory (the MEBN model) and the situation are two files: a
PR-OWL ontology and a PowerLoom knowledge base. *PR-OWL 2* puts both in one OWL 2 ontology: the MTheory's
random variables are tied to the ontology's classes and properties, and the situation is the ontology's own
individuals and facts, so an OWL reasoner answers the questions MEBN asks about it. In this tutorial you open
the *Vehicle identification* ontology in the MEBN editor, choose the PR-OWL 2 knowledge base, and ask what kind
of object a sensor saw. It takes about fifteen minutes.

*Em português: [Uma ontologia PR-OWL 2 no editor MEBN](../pt/prowl2.md).
Without the editor, from Java code or a command: [A PR-OWL 2 ontology with the API](prowl2-api.md).*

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

Choose **File > Open...** and open `VehicleIdentification.ubf`. The file says in its first line that it is a
PR-OWL 2 file (`Version=2.0`), so UnBBayes opens it with the plug-in's reader, **UnBBayes File with PR-OWL 2 and
structural reasoner**, without asking. The MEBN plug-in's own reader, *UnBBayes File*, is the PR-OWL 1 one of
[A first MEBN model and query](mebn.md); it opens only PR-OWL 1 files.
With a MEBN plug-in older than 1.23.1, UnBBayes asks which reader to use: choose
**UnBBayes File with PR-OWL 2 and structural reasoner** and click **OK**.

## 2. Look at the MTheory

The MEBN editor opens with two more tabs than in the MEBN tutorial: **Property2Node**, which ties random
variables to the ontology's properties, and **Imports**, the ontologies this one imports. In the MTheory tree,
double-click **Object_MFrag**.

![The MEBN editor with the tabs MTheory, Property2Node and Imports; Object_MFrag open: the context nodes isA(obj, Object), isA(rgn, Region) and rgn = Location(obj), the input node TerrainType(rgn) and the resident node ObjectType(obj); the tool bar says KB: Default](../assets/tutorials/prowl2/light/02-mtheory.png#only-light)
![The MEBN editor with the tabs MTheory, Property2Node and Imports; Object_MFrag open: the context nodes isA(obj, Object), isA(rgn, Region) and rgn = Location(obj), the input node TerrainType(rgn) and the resident node ObjectType(obj); the tool bar says KB: Default](../assets/tutorials/prowl2/dark/02-mtheory.png#only-dark)

**ObjectType(obj)** is defined here. Its context nodes say what *obj* and *rgn* are: an *Object*, a *Region*,
and the region where the object is (**rgn = Location(obj)**). With PR-OWL 2 the OWL reasoner answers these
questions from the ontology's classes and properties; there is no PowerLoom file to load.

Next to **MTheory**, the PR-OWL 2 plug-in adds the **Property2Node** and **Imports** tabs, each with its icon. Since PR-OWL 2 text mode 1.1.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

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

Open `VehicleIdentification.ubf` from that folder. With this plug-in and the one of step 1 installed, two readers
open PR-OWL 2 files, so UnBBayes asks which one to use: choose **UnBBayes File with PR-OWL 2.0** and click **OK**.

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

## PR-OWL 2 RL

The **PR-OWL 2 RL** plug-in (`unbbayes.gui.mebn.prowl2rl-<version>-dist.zip`) is for ontologies in the OWL 2 RL
profile, a part of OWL 2 that rule engines can reason over at scale. It keeps the situation in an RDF triple
store, GraphDB, and asks it for the individuals and facts with SPARQL queries. Install it next to the MEBN and
Protégé plug-ins: it builds on both. This section takes about twenty minutes, most of it to install GraphDB.

<!-- Prowl2RlPageTest (in modules/unbbayes.prs.mebn.softprwol) runs the query on the same three files in an
     in-memory store and checks the two tables of this section, here and in docs/pt/prowl2.md (#606). -->

### Start GraphDB

GraphDB Free runs in a container. On a Mac, [Colima](https://github.com/abiosoft/colima) runs containers
without Docker Desktop; on Linux, use Docker itself. With [Homebrew](https://brew.sh/):

```sh
brew install colima docker
colima start --cpu 2 --memory 4
docker run -d --name graphdb -p 127.0.0.1:7200:7200 ontotext/graphdb:10.8.5
```

When it has started, GraphDB's Workbench answers at <http://localhost:7200/>. The free edition needs no
licence key and no registration. When you are done, `docker stop graphdb` and `colima stop` stop it, and
`colima start` and `docker start graphdb` start it again with the same data.

### Load the example's data

The example is a model for detecting fraud in public procurement. It needs a repository with the OWL 2 RL rule
set and three files: the PR-OWL 2 RL definitions, the example's ontology, and a small situation,
`FraudInPublicProcurement-data.ttl`. That situation was written for this tutorial: the data set the example was
first built with is not in the repository. In it, enterprise1 and enterprise2 take part in procurement1;
person1 is responsible for enterprise1 and for enterprise3, which is suspended; person2 is responsible for
enterprise2; member1 is on the procurement's committee.

From the plug-in's folder, `plugins/unbbayes.gui.mebn.prowl2rl-<version>/`, create the repository
`procurement` and load the files:

```sh
curl -X POST -F config=@examples/FraudInPublicProcurement-graphdb.ttl http://localhost:7200/rest/repositories
curl -X POST -H 'Content-Type: application/rdf+xml' --data-binary @pr-owl/pr-owl2rl.owl \
     http://localhost:7200/repositories/procurement/statements
curl -X POST -H 'Content-Type: application/rdf+xml' --data-binary @examples/FraudInPublicProcurement.owl \
     http://localhost:7200/repositories/procurement/statements
curl -X POST -H 'Content-Type: text/turtle' --data-binary @examples/FraudInPublicProcurement-data.ttl \
     http://localhost:7200/repositories/procurement/statements
```

`curl http://localhost:7200/repositories/procurement/size` then prints the number of statements, 2713 with the
rule set's inferences.

### Open the model

Open `plugins/unbbayes.gui.mebn.prowl2rl-<version>/examples/FraudInPublicProcurement.ubf`. The file says it is a
PR-OWL 2 RL file (`Version=2.5`), so UnBBayes opens it with **UnBBayes File with PR-OWL 2 RL** without asking.
With a MEBN plug-in older than 1.23.1 or a PR-OWL 2 plug-in older than 1.2.15, UnBBayes asks which reader to use:
choose **UnBBayes File with PR-OWL 2 RL** and click **OK**.

The MTheory, *FraudPreventionAndDetectionInPublicProcurements_MTheory*, opens. In **SuspiciousProcurement_MFrag**,
whether a procurement is suspicious, **isSuspiciousProcurement(procurement)**, depends on whether its competition
was compromised, whether a person responsible for a participating enterprise owns a suspended enterprise, and
whether its committee is suspicious.

![The MEBN editor with SuspiciousProcurement_MFrag open: context nodes isA(procurement, Procurement), isA(person, Person), isA(enterprise, Enterprise), isParticipantIn and isResponsibleFor; input nodes isCompetitionCompromised, ownsSuspendedEnterprise and hasSuspiciousCommittee; the resident node isSuspiciousProcurement(procurement)](../assets/tutorials/prowl2-rl/light/02-mtheory.png#only-light)
![The MEBN editor with SuspiciousProcurement_MFrag open: context nodes isA(procurement, Procurement), isA(person, Person), isA(enterprise, Enterprise), isParticipantIn and isResponsibleFor; input nodes isCompetitionCompromised, ownsSuspendedEnterprise and hasSuspiciousCommittee; the resident node isSuspiciousProcurement(procurement)](../assets/tutorials/prowl2-rl/dark/02-mtheory.png#only-dark)

### Connect

Click the gear button of the tool bar, **Open MEBN Options**. In the **Knowledge Base** tab, select
**Triplestore Reasoner**. Under it, enter the **Database URL** `http://localhost:7200/` and the **Repository name**
`procurement`, and click **Connect**. A message says that you are connected, and so does the status beside the
button.
Click **Confirm**.

![MEBN Options, Knowledge Base tab: Triplestore Reasoner selected; below it, Connection Configuration with Database URL http://localhost:7200/, Repository Name procurement, a Connect button and a green ON status](../assets/tutorials/prowl2-rl/light/03-knowledge-base.png#only-light)
![MEBN Options, Knowledge Base tab: Triplestore Reasoner selected; below it, Connection Configuration with Database URL http://localhost:7200/, Repository Name procurement, a Connect button and a green ON status](../assets/tutorials/prowl2-rl/dark/03-knowledge-base.png#only-dark)

The tool bar now shows **KB: Triplestore Reasoner**, ON, and the repository's address. If you run a
query before you connect, a message says how to connect.

### Ask whether procurement1 is suspicious

Click the first button of the tool bar, **Execute Query**. Select
**isSuspiciousProcurement(procurement)** and click the green arrow. Choose **procurement1 (Procurement)**
(argument 0): the list shows the procurements the repository knows. Click the last button, **Execute Query**.

![The Query dialog for isSuspiciousProcurement: argument 0, Procurement_label, set to procurement1 (Procurement)](../assets/tutorials/prowl2-rl/light/04-query.png#only-light)
![The Query dialog for isSuspiciousProcurement: argument 0, Procurement_label, set to procurement1 (Procurement)](../assets/tutorials/prowl2-rl/dark/04-query.png#only-dark)

The knowledge base finds the two participants, the people responsible for them and the committee member, and
one finding: enterprise3 is suspended.

| Query | SSBN nodes | P(isSuspiciousProcurement__procurement1 = true) |
|---|---|---|
| isSuspiciousProcurement(procurement1) | 26 | **70.12 %** |

![The SSBN of isSuspiciousProcurement(procurement1): isSuspended__enterprise3 is a finding (true, 100 %), ownsSuspendedEnterprise of person1 is true at 100 %, and isSuspiciousProcurement__procurement1 is true at 70.12 %](../assets/tutorials/prowl2-rl/light/05-ssbn.png#only-light)
![The SSBN of isSuspiciousProcurement(procurement1): isSuspended__enterprise3 is a finding (true, 100 %), ownsSuspendedEnterprise of person1 is true at 100 %, and isSuspiciousProcurement__procurement1 is true at 70.12 %](../assets/tutorials/prowl2-rl/dark/05-ssbn.png#only-dark)

The suspended enterprise drives the answer: person1, responsible for a participant, owns it. The other
reasons for suspicion stay unlikely, because the data says nothing about them:

| Node | P(true) |
|---|---|
| ownsSuspendedEnterprise__person1 | 100.00 % |
| isCompetitionCompromised__procurement1 | 0.28 % |
| hasSuspiciousCommittee__procurement1 | 0.87 % |
| hasRelatedParticipants__procurement1 | 0.22 % |
| hasMemberRelatedToParticipant__procurement1 | 0.22 % |

!!! quote "Cite the MEBN and PR-OWL work"
    For work that uses MEBN or PR-OWL in UnBBayes, cite the 2010 chapter:

    > Carvalho, R. N., Laskey, K. B., Costa, P. C. G., Ladeira, M., Santos, L. L., & Matsumoto, S. (2010). UnBBayes: Modeling uncertainty for plausible reasoning in the Semantic Web. In G. Wu (Ed.), *Semantic Web* (pp. 1–28). InTech. https://doi.org/10.5772/7315

    ```bibtex
    @incollection{carvalho2010unbbayes,
      author    = {Carvalho, Rommel N. and Laskey, Kathryn B. and Costa, Paulo C. G. and Ladeira, Marcelo and
                   Santos, Laecio L. and Matsumoto, Shou},
      title     = {{UnBBayes}: Modeling Uncertainty for Plausible Reasoning in the {Semantic Web}},
      booktitle = {Semantic Web},
      editor    = {Wu, Gang},
      publisher = {InTech},
      year      = {2010},
      pages     = {1--28},
      doi       = {10.5772/7315},
      isbn      = {978-953-7619-54-1}
    }
    ```

    For UnBBayes in general, see [Cite UnBBayes](../project/cite.md).

## A second example: public procurement red flags

The repository also has a larger PR-OWL 2 example, `examples/mebn/ProcurementRedFlags/` (#1983): red flags in
public procurement (a bidding cartel, a buyer that steers awards, firms that are related, cover bids) as an MTheory
of 20 MFrags, with hidden variables and noisy-or tables. It is in the repository, not in the plug-in's ZIP. **Every
probability in it is illustrative: it is not a model of any real organisation.** Copy the folder
(`ProcurementRedFlags.ubf`, `ProcurementRedFlags.owl` and `ProcurementRedFlags-Scene.plm`, kept together) to your
computer.

Open it as in [step 1](#1-open-the-ontology): **File > Open...**, then `ProcurementRedFlags.ubf`.

The MEBN editor opens with the MTheory tree. Double-click **Rigging_MF**: its resident node **Collusion(l)** is a
noisy-or of three causes, an active cartel in the lot's market, a buyer that steers awards and two tenderers that
are related; they are the input nodes of the MFrag. The model's description (select the MTheory) lists the hidden
variables and where the numbers come from.

![The MEBN editor with Rigging_MF selected in the MTheory tree and the MFrag open; its nodes sit in the top left corner of the canvas](../assets/tutorials/prowl2-procurement/light/02-collusion.png#only-light)
![The MEBN editor with Rigging_MF selected in the MTheory tree and the MFrag open; its nodes sit in the top left corner of the canvas](../assets/tutorials/prowl2-procurement/dark/02-collusion.png#only-dark)

The file stores no node positions, so the nodes of each MFrag start in one corner: drag them apart.

The model has no individuals of its own: no market, lot or organisation. A small invented scene comes in a file of
its own. Keep **KB: Default** in the tool bar, click the first button to its right, **Load Knowledge Base**, open
`ProcurementRedFlags-Scene.plm`, and click **OK** when UnBBayes says it loaded. It holds a lot L1 that buyer B1
tenders in market M1 in the third period, Q3; its two tenderers, O1 and O2; and a person, H1, who may control both.

Is there collusion for the lot? Click **Execute Query**, the first button of the tool bar, select **Collusion(l)**,
click the green arrow, choose **L1**, and click the last button, **Execute Query**.

![The Query dialog: "Select the arguments' values:", with L1 (Lot) chosen for Lot_label, over the MEBN editor](../assets/tutorials/prowl2-procurement/light/03-query.png#only-light)
![The Query dialog: "Select the arguments' values:", with L1 (Lot) chosen for Lot_label, over the MEBN editor](../assets/tutorials/prowl2-procurement/dark/03-query.png#only-dark)

UnBBayes builds a network from the scene: the cartel through the three periods, the buyer, and who controls the two
firms. Its last node, **Collusion__L1**, is the answer.

![The network of the query: CartelActive for M1 in periods Q1, Q2 and Q3, Controls and Related for the two firms, and, in the list on the left, Collusion__L1 with true at 17.02%](../assets/tutorials/prowl2-procurement/light/04-ssbn.png#only-light)
![The network of the query: CartelActive for M1 in periods Q1, Q2 and Q3, Controls and Related for the two firms, and, in the list on the left, Collusion__L1 with true at 17.02%](../assets/tutorials/prowl2-procurement/dark/04-ssbn.png#only-dark)

| Node | P(true) |
|---|---|
| CartelActive__m1_q3 | 15.92% |
| Collusion__L1 | 17.02% |

Nothing suspicious has been observed yet, so 17% is what the model expects before any red flag: the noisy-or of the
cartel, the steering buyer and the related tenderers. A test,
[`ProcurementRedFlagsTest`](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/java/unbbayes/prs/mebn/prowl2/procurement/ProcurementRedFlagsTest.java),
loads the same scene file and checks both numbers, and compares them with a hand calculation.

## Known issues

- **Some conditions can't be saved in a PR-OWL 2 format yet:** ∀, ∃, a comparison with true, false or absurd, and, except in the text
  mode, a comparison with an entity. The save stops, a message names the condition, and your old files stay as they were. Save as
  UnBBayes' own `.ubf` instead: it keeps them from MEBN 1.24.0 on ([#3564](https://github.com/UnBBayes/unbbayes/issues/3564)).
- **A question can stop at a condition.** The PR-OWL 2 knowledge base checks a yes-or-no node, a comparison with `=` between a
  variable, a state or an entity and one other variable or node, and ¬ in front of these. The Triplestore Reasoner also checks ∧ and
  ∨ between them. With any other condition, such as one with →, ∀ or ∃, the question stops, and a message names the condition and its
  MFrag ([#3583](https://github.com/UnBBayes/unbbayes/issues/3583)). Instead of *A* ∧ *B*, you can use two context nodes, *A* and *B*.
- [#602](https://github.com/UnBBayes/unbbayes/issues/602): in the Portuguese interface, the PR-OWL 2 reader,
  knowledge base and tabs keep their English names; in the dark theme, the reasoner's parameters in MEBN
  Options are on a white panel.
- The MEBN buttons have icons and no text; hover over a button to see its name.

## Next steps

- [A PR-OWL 2 ontology with the API](prowl2-api.md): the same query from Java code, or with one command.
- [A first MEBN model and query](mebn.md): MEBN with a PR-OWL 1 MTheory and a PowerLoom situation.
- [The PR-OWL 2 text-mode plug-in](../wiki/the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md): the
  older notes on the plug-in's editor features.
- [PR-OWL](https://www.pr-owl.org/): the language, and the PR-OWL 2 upper ontology.

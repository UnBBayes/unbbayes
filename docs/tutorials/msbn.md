# Multiply-sectioned networks

A *multiply-sectioned Bayesian network* (MSBN) is one big network cut into **sections**: smaller networks that
share some nodes. Each section can be built, stored and updated on its own, and evidence moves from one section
to another through the shared nodes when you *shift attention*. In this tutorial you open a Star Trek model cut
into five sections, enter evidence in two of them, and watch it reach a third. It takes about fifteen minutes.

*Em português: [Redes multisseccionadas](../pt/redes-multisseccionadas.md).
Without the editor, from Java code: [Multiply-sectioned networks with the API](msbn-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md): you enter evidence and read probabilities the
same way here.

<!-- tutorial-test: unbbayes.docs.MSBNPageTest -->
<!-- The test opens the same folder, reads the sections, shared nodes and probabilities tables from this page
     and from docs/pt/redes-multisseccionadas.md, and checks them against the plug-in (#418, #443). -->

!!! success "Checked by a test"
    The sections, the nodes they share and every probability on this page are recomputed from the `starTrek`
    folder on each build by
    [`MSBNPageTest`](../../modules/unbbayes.prs.msbn/src/test/java/unbbayes/docs/MSBNPageTest.java), so what
    you see is what UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the MSBN plug-in

MSBN is a plug-in. From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.prs.msbn-<version>-dist.zip` and unzip it into the `plugins/` folder of your UnBBayes folder. Start
UnBBayes again: the toolbar has a new button for a new MSBN, and **File > Open** now opens a folder of `.net`
files as an MSBN.

### Find the plug-in

Open **File > New...**: **MSBN** has its own icon, next to the core's **BN**. Since MSBN 1.2.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![File > New... with BN and MSBN and their icons](../assets/tutorials/msbn/light/00-menu.png#only-light)
![File > New... with BN and MSBN and their icons](../assets/tutorials/msbn/dark/00-menu.png#only-dark)

## The model

An MSBN is a **folder**, with one `.net` file per section. The plug-in folder has the example
`examples/msbn/starTrek/` (`plugins/unbbayes.prs.msbn-<version>/examples/msbn/starTrek/` in your UnBBayes
folder, [`modules/unbbayes.prs.msbn/examples/msbn/starTrek/`](../../modules/unbbayes.prs.msbn/examples/msbn/starTrek/)
in the source code). You are on a starship. Another ship, *StarShip0*, is in the zone *Zone8*, and its distance
to you has been measured at three moments, 21, 18 and 15 (the latest). Is it a threat?

| Section | Its nodes |
|---|---|
| Zone8 | Zone8_CloakMode, Zone8_ZoneEShips, Zone8_ZoneFShips, Zone8_ZoneMD, Zone8_ZoneMDPrev, Zone8_ZoneNature |
| StarShip0 | DistanceTimeslice15_DistFromOwn, StarShip0_CloakMode, StarShip0_HarmPotential, StarShip0_OperatorSpecies, StarShip0_StarshipClass, Zone8_ZoneEShips, Zone8_ZoneFShips |
| DistanceTimeslice21 | DistanceTimeslice21_DistFromOwn, DistanceTimeslice21_DistFromOwnPrev |
| DistanceTimeslice18 | DistanceTimeslice18_DistFromOwn, DistanceTimeslice21_DistFromOwn |
| DistanceTimeslice15 | DistanceTimeslice15_DistFromOwn, DistanceTimeslice18_DistFromOwn |

- **Zone8**: what kind of place the zone is (`ZoneNature`), how many enemy ships (`ZoneEShips`) and friendly
  ships (`ZoneFShips`) are there, from `C0` (none) to `MoreThan3`, and its magnetic disturbance.
- **StarShip0**: who operates the ship (`OperatorSpecies`), its class, whether it is cloaked, and whether it may
  harm you (`HarmPotential`), which depends on its class and its distance now. The state `Absurd` means
  "there is no ship".
- **DistanceTimeslice21, 18 and 15**: the distance to the ship at each moment, given the one before.

A node with the same name in two files is one node, **shared** by the two sections. That is how the sections
are linked:

| Sections | Shared nodes |
|---|---|
| StarShip0 and Zone8 | Zone8_ZoneEShips, Zone8_ZoneFShips |
| DistanceTimeslice15 and StarShip0 | DistanceTimeslice15_DistFromOwn |
| DistanceTimeslice15 and DistanceTimeslice18 | DistanceTimeslice18_DistFromOwn |
| DistanceTimeslice18 and DistanceTimeslice21 | DistanceTimeslice21_DistFromOwn |

An object-oriented network can build this same MSBN from classes, with each section an instance of a class
(see [Object-oriented networks](oobn.md)).

## 1. Open the folder

1. Choose **File > Open**. In the file dialog, select the folder `starTrek` (don't open it) and click
   **Open**.
2. The MSBN window opens. On the left, the list of sections, one per file; on the right, the first section,
   as in the network editor.

![The MSBN window: five sections listed on the left, the first one drawn on the right](../assets/tutorials/msbn/light/01-open.png#only-light)
![The MSBN window: five sections listed on the left, the first one drawn on the right](../assets/tutorials/msbn/dark/01-open.png#only-dark)

Click a section in the list to see it. The sections are listed in the order the operating system gives the
files ([#549](https://github.com/UnBBayes/unbbayes/issues/549)), so yours may come in another order.

## 2. Compile

Click the third button above the list, **Compile Bayesian Network**. UnBBayes links the sections into a tree,
the *hypertree*, through their shared nodes, and compiles each one. The list becomes that tree, and one section,
the *active* one, shows its evidence tree and its nodes with their probabilities.

![The compiled MSBN: the hypertree of sections on the left, the active section's probabilities on the right](../assets/tutorials/msbn/light/02-compiled.png#only-light)
![The compiled MSBN: the hypertree of sections on the left, the active section's probabilities on the right](../assets/tutorials/msbn/dark/02-compiled.png#only-dark)

Only the active section is up to date. To read or change another section, you shift attention to it: UnBBayes
then walks the hypertree from the active section to that one, passing along what each section knows about the
nodes it shares with the next.

## 3. Shift attention to the zone

In the tree, click **Zone8(Zone8)**. UnBBayes asks *Shift Attention?*: click **Yes**.

![The question "Shift Attention?" with Cancel, No and Yes buttons](../assets/tutorials/msbn/light/03-shift.png#only-light)
![The question "Shift Attention?" with Cancel, No and Yes buttons](../assets/tutorials/msbn/dark/03-shift.png#only-dark)

## 4. Two enemy ships

Your sensors count two enemy ships in the zone. In the evidence tree, under **Zone8_ZoneEShips**, double-click
**C2**, then click **Propagate evidence**. Zone8 is now up to date: the zone is probably a planetary system.

![Zone8 after Zone8_ZoneEShips = C2: ZoneNature is PlanetarySystem with 74.69%](../assets/tutorials/msbn/light/04-zone.png#only-light)
![Zone8 after Zone8_ZoneEShips = C2: ZoneNature is PlanetarySystem with 74.69%](../assets/tutorials/msbn/dark/04-zone.png#only-dark)

StarShip0 doesn't know yet. Click **StarShip0(StarShip0)** in the tree and **Yes**: the evidence reaches it
through the shared nodes `Zone8_ZoneEShips` and `Zone8_ZoneFShips`, and the chance that the ship may harm you
rises from 8.12 % to 57.45 %.

![StarShip0 after the shift: HarmPotential is True with 57.45%](../assets/tutorials/msbn/light/05-starship.png#only-light)
![StarShip0 after the shift: HarmPotential is True with 57.45%](../assets/tutorials/msbn/dark/05-starship.png#only-dark)

## 5. The ship was out of range

Your logs say that two moments ago, at moment 21, the ship was out of range.

1. Click **DistanceTimeslice21(DistanceTimeslice21)** in the tree and **Yes**.
2. Under **DistanceTimeslice21_DistFromOwn**, double-click **OutOfRange**, then click **Propagate evidence**.

    ![DistanceTimeslice21 after DistanceTimeslice21_DistFromOwn = OutOfRange](../assets/tutorials/msbn/light/06-distance.png#only-light)
    ![DistanceTimeslice21 after DistanceTimeslice21_DistFromOwn = OutOfRange](../assets/tutorials/msbn/dark/06-distance.png#only-dark)

3. Click **StarShip0(StarShip0)** and **Yes**. On its way, the evidence goes through DistanceTimeslice18 and
   DistanceTimeslice15: a ship that was out of range is probably still far, and less likely to harm you.

    ![StarShip0 after both pieces of evidence: HarmPotential is True with 36.33%](../assets/tutorials/msbn/light/07-starship-again.png#only-light)
    ![StarShip0 after both pieces of evidence: HarmPotential is True with 36.33%](../assets/tutorials/msbn/dark/07-starship-again.png#only-dark)

The StarShip0 section after compiling (what it shows when you shift attention to it before any evidence), then
after each piece of evidence:

| Node | State | Before | Two enemy ships | And out of range at time 21 |
|---|---|---|---|---|
| Zone8_ZoneEShips | C2 | 2.41 % | 100.00 % | 100.00 % |
| StarShip0_OperatorSpecies | Cardassian | 2.90 % | 37.62 % | 37.62 % |
| DistanceTimeslice15_DistFromOwn | Phaser2Range | 22.14 % | 22.14 % | 13.60 % |
| DistanceTimeslice15_DistFromOwn | OutOfRange | 18.81 % | 18.81 % | 43.93 % |
| StarShip0_HarmPotential | True | 8.12 % | 57.45 % | 36.33 % |

The enemy ships change who the ship is but not where it is; the old distance changes where it is but not who it
is. Both reach StarShip0 only through the nodes it shares with its neighbours, and you get the same numbers as
one big network with all the nodes would give.

## Known issues

- [#549](https://github.com/UnBBayes/unbbayes/issues/549): the order of the sections depends on the operating
  system.
- An MSBN always uses the junction tree algorithm. An uncertain finding is entered as a likelihood, not as new probabilities, and a
  number can't be observed: choose one of its steps.
- A section can't have decisions or utilities: *Compile* names the node and stops.
- Sections can't share their nodes in a circle: *Compile* names a node and the sections where it is missing. Add it there, or put
  sections together ([#4407](https://github.com/UnBBayes/unbbayes/issues/4407)).
- The probabilities were compared with those of the whole network as one on random networks with up to 12 nodes and four sections.
  Larger ones haven't been checked in this way.

## Next steps

- [Multiply-sectioned networks with the API](msbn-api.md): the same steps from Java code.

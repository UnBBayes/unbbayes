# Object-oriented networks

A big network often repeats itself: the same few nodes for every ship, every zone, every time step. An
*object-oriented Bayesian network* (OOBN) lets you draw that part once, as a **class**, and use it many times,
as **instances**. In this tutorial you open a small Star Trek model built from three classes, see how its
instances are wired together, compile it, and ask whether a ship in a zone with two enemy ships may harm you. It
takes about fifteen minutes.

*Em português: [Redes orientadas a objetos](../pt/redes-orientadas-a-objetos.md).
Without the editor, from Java code: [Object-oriented networks with the API](oobn-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md): you enter evidence and read probabilities the
same way here.

<!-- tutorial-test: unbbayes.docs.OOBNPageTest -->
<!-- The test opens the same file, reads the classes, instances, links and probabilities tables from this page
     and from docs/pt/redes-orientadas-a-objetos.md, and checks them against the plug-in (#417, #443). -->

!!! success "Checked by a test"
    The classes, the instances, the links between them and every probability on this page are recomputed from
    `HarmPotentialST4T3.oobn` on each build by
    [`OOBNPageTest`](../../modules/unbbayes.prs.oobn/src/test/java/unbbayes/docs/OOBNPageTest.java), so what
    you see is what UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the OOBN plug-in

OOBN is a plug-in, and it needs the MSBN plug-in: UnBBayes compiles an OOBN into a
multiply-sectioned network (MSBN). From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases),
download `unbbayes.prs.oobn-<version>-dist.zip` **and** `unbbayes.prs.msbn-<version>-dist.zip`, and unzip both
into the `plugins/` folder of your UnBBayes folder. Start UnBBayes again: the toolbar has two new buttons,
for a new MSBN and a new OOBN, and **File > Open** now opens `.oobn` files.

### In Japanese

A third ZIP, `unbbayes.oobn.resources.ja-<version>-dist.zip`, adds a Japanese translation of the OOBN
plug-in's own texts: the class list, its buttons and tooltips, the status bar, the menu that changes a node's
type, and its messages. Unzip it into `plugins/` too, and start UnBBayes in Japanese, for example
`JAVA_OPTS="-Duser.language=ja" ./unbbayes.sh`. The rest of UnBBayes, and the MSBN window, stay in English, and
four OOBN texts are not translated yet ([#520](https://github.com/UnBBayes/unbbayes/issues/520)).

### Find the plug-in

Open **File > New...**: **OOBN** and **MSBN** have their own icons, next to the core's **BN**. Since OOBN 1.4.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![File > New... with BN, MSBN and OOBN and their icons](../assets/tutorials/oobn/light/00-menu.png#only-light)
![File > New... with BN, MSBN and OOBN and their icons](../assets/tutorials/oobn/dark/00-menu.png#only-dark)

## The model

The plug-in folder has the example `examples/oobn/StarTrek/`
(`plugins/unbbayes.prs.oobn-<version>/examples/oobn/StarTrek/` in your UnBBayes folder,
[`modules/unbbayes.prs.oobn/examples/oobn/StarTrek/`](../../modules/unbbayes.prs.oobn/examples/oobn/StarTrek/)
in the source code): one file per class. You are on a starship. Another ship, *StarShip0*, is in the zone
*Zone8*, and its distance to you has been measured at three moments. Is it a threat?

A class has **input nodes**, which an instance gets from outside, and **output nodes**, which other instances
can use. The three classes:

| Class | Input nodes | Output nodes |
|---|---|---|
| StarShip | StarShip_ZoneEShips, StarShip_ZoneFShips, Starship_DistFromOwn | CloakMode, HarmPotential, OperatorSpecies, StarshipClass |
| Zone | CloakMode, ZoneMDPrev | ZoneEShips, ZoneFShips, ZoneMD, ZoneNature |
| DistanceTimeslice | DistFromOwnPrev | DistFromOwn |

- **Zone**: what kind of place it is (`ZoneNature`: deep space, the edge of a black hole, a planetary system),
  how many enemy ships (`ZoneEShips`) and friendly ships (`ZoneFShips`) are there, from `C0` (none) to
  `MoreThan3`, and its magnetic disturbance (`ZoneMD`).
- **StarShip**: who operates the ship (`OperatorSpecies`), its class, whether it is cloaked, and whether it may
  harm you (`HarmPotential`). Who is out there depends on the zone's ships; whether it may harm you depends on
  the ship's class and its distance. The state `Absurd` means "there is no ship".
- **DistanceTimeslice**: the distance to the ship now (`DistFromOwn`) given the distance one time step before
  (`DistFromOwnPrev`).

The fourth file, `HarmPotentialST4T3.oobn`, is the class that puts them together.

## 1. Open the classes

1. Choose **File > Open** and open `HarmPotentialST4T3.oobn`. UnBBayes also reads the classes it uses from the
   same folder.
2. The OOBN window opens. On the left, the **Classes List** has the four classes; the first one, *StarShip*,
   is open for editing. The status bar at the bottom names it.

![The OOBN window: the classes list with StarShip, Zone, DistanceTimeslice and HarmPotentialST4T3; the StarShip class drawn on the right](../assets/tutorials/oobn/light/01-open.png#only-light)
![The OOBN window: the classes list with StarShip, Zone, DistanceTimeslice and HarmPotentialST4T3; the StarShip class drawn on the right](../assets/tutorials/oobn/dark/01-open.png#only-dark)

In the drawing, input nodes are grey and output nodes are yellow; a node that is neither (a *private* node) is
white. Click a node to see its probability table above the drawing. To change a node's type, right-click it.
Node names are cut short in the drawing; click a node to read its full name in the **Name** field.

## 2. See how the instances are wired

Double-click **HarmPotentialST4T3** in the classes list. Its drawing has no nodes of its own, only five
**instances**, drawn as boxes, each holding the input and output nodes of its class:

![The HarmPotentialST4T3 class: boxes for DistanceTimeslice21, 18 and 15, Zone8 and StarShip0, with arcs between their nodes](../assets/tutorials/oobn/light/02-top.png#only-light)
![The HarmPotentialST4T3 class: boxes for DistanceTimeslice21, 18 and 15, Zone8 and StarShip0, with arcs between their nodes](../assets/tutorials/oobn/dark/02-top.png#only-dark)

| Instance | Of class |
|---|---|
| StarShip0 | StarShip |
| Zone8 | Zone |
| DistanceTimeslice21 | DistanceTimeslice |
| DistanceTimeslice18 | DistanceTimeslice |
| DistanceTimeslice15 | DistanceTimeslice |

An arc from an output of one instance to an input of another says that the input *is* that output. An
instance's nodes are named after the instance, so `Zone8_ZoneEShips` is the `ZoneEShips` of `Zone8`:

| Output of an instance | Input it feeds |
|---|---|
| Zone8_ZoneEShips | StarShip0_StarShip_ZoneEShips |
| Zone8_ZoneFShips | StarShip0_StarShip_ZoneFShips |
| DistanceTimeslice21_DistFromOwn | DistanceTimeslice18_DistFromOwnPrev |
| DistanceTimeslice18_DistFromOwn | DistanceTimeslice15_DistFromOwnPrev |
| DistanceTimeslice15_DistFromOwn | StarShip0_Starship_DistFromOwn |

So the starship sees the zone's ships, and the three time slices form a chain that ends at the ship's current
distance. The inputs of `Zone8` (`CloakMode`, `ZoneMDPrev`) are not fed by anything: they keep the prior
probabilities of their class. The boxes of Zone8 and StarShip0 overlap in this example; drag one to see both.

## 3. Compile

1. With **HarmPotentialST4T3** open, click the last button above the classes list, **Compile OOBN using
   selected class**.

    UnBBayes turns the class into a *multiply-sectioned Bayesian network* (MSBN), with one **section** per
    instance, and opens it in a new window, the list of sections on the left:

    ![The MSBN window: five sections listed on the left, the first one drawn on the right](../assets/tutorials/oobn/light/03-sections.png#only-light)
    ![The MSBN window: five sections listed on the left, the first one drawn on the right](../assets/tutorials/oobn/dark/03-sections.png#only-dark)

2. Click the third button above the list, **Compile Bayesian Network**. UnBBayes links the sections into a tree
   (the *hypertree*) and shows one section, the *active* one, compiled: its evidence tree and its nodes with
   their probabilities.

    ![The compiled MSBN: the tree of sections on the left, one section's probabilities on the right](../assets/tutorials/oobn/light/04-compiled.png#only-light)
    ![The compiled MSBN: the tree of sections on the left, one section's probabilities on the right](../assets/tutorials/oobn/dark/04-compiled.png#only-dark)

    Which section comes first, and so the shape of the tree, can change from one run to the next
    ([#522](https://github.com/UnBBayes/unbbayes/issues/522)); the probabilities don't.

## 4. Two enemy ships

Your sensors count two enemy ships in the zone. That is evidence for the Zone8 section.

1. In the tree of sections, click **Zone8(Zone8)**. UnBBayes asks *Shift Attention?*: click **Yes**.

    ![The question "Shift Attention?" with Cancel, No and Yes buttons](../assets/tutorials/oobn/light/05-shift.png#only-light)
    ![The question "Shift Attention?" with Cancel, No and Yes buttons](../assets/tutorials/oobn/dark/05-shift.png#only-dark)

2. In the evidence tree, under **Zone8_ZoneEShips**, double-click **C2**, then click **Propagate evidence**.
   The zone is now probably a planetary system.

    ![Zone8 after Zone8_ZoneEShips = C2: ZoneNature is PlanetarySystem with 74.69%](../assets/tutorials/oobn/light/06-evidence.png#only-light)
    ![Zone8 after Zone8_ZoneEShips = C2: ZoneNature is PlanetarySystem with 74.69%](../assets/tutorials/oobn/dark/06-evidence.png#only-dark)

3. Click **StarShip0(StarShip0)** in the tree and **Yes** again. Shifting attention carries the evidence from
   Zone8 to StarShip0 through what the two sections share, `Zone8_ZoneEShips` and `Zone8_ZoneFShips`.

    ![StarShip0 after the shift: HarmPotential is True with 57.45%](../assets/tutorials/oobn/light/07-starship.png#only-light)
    ![StarShip0 after the shift: HarmPotential is True with 57.45%](../assets/tutorials/oobn/dark/07-starship.png#only-dark)

The StarShip0 section before any evidence (what it shows when you shift attention to it right after
compiling) and after the two enemy ships:

| Node | State | Before | Given Zone8_ZoneEShips = C2 |
|---|---|---|---|
| Zone8_ZoneEShips | C2 | 2.41 % | 100.00 % |
| StarShip0_OperatorSpecies | Absurd | 86.07 % | 0.19 % |
| StarShip0_OperatorSpecies | Romulan | 2.72 % | 24.59 % |
| StarShip0_OperatorSpecies | Cardassian | 2.90 % | 37.62 % |
| StarShip0_StarshipClass | WarBird | 4.08 % | 35.92 % |
| StarShip0_CloakMode | True | 3.13 % | 24.05 % |
| StarShip0_HarmPotential | True | 8.12 % | **57.45 %** |

Before the evidence, the most likely state of `OperatorSpecies` is `Absurd`: most zones have no ship at all.
Two enemy ships make a ship almost certain (`Absurd` falls to 0.19 %), most likely Cardassian or Romulan, often a
warbird, and the chance that it may harm you rises from 8.12 % to 57.45 %.

## Known issues

- [#518](https://github.com/UnBBayes/unbbayes/issues/518): the drawing's tooltip says *left* click to change a
  node's type (it is a right click), and the status bar says *editting*.
- [#520](https://github.com/UnBBayes/unbbayes/issues/520): four texts of the Japanese translation are missing.
- Instances can't share their nodes in a circle, for example if one instance's output is another one's input, both depend on the class
  around them, and nothing there connects these nodes. *Compile* then names a node and the instances
  ([#4407](https://github.com/UnBBayes/unbbayes/issues/4407)).
- In the compiled network, a node `m` in the instance `x` is called `x_m`. If another node gets the same name, *Compile* names both and
  stops: give one of them another name ([#4422](https://github.com/UnBBayes/unbbayes/issues/4422)).
- [#522](https://github.com/UnBBayes/unbbayes/issues/522): the order of the sections changes between runs.

## Next steps

- [Object-oriented networks with the API](oobn-api.md): the same steps from Java code.
- [Multiply-sectioned networks](msbn.md): sections, the
  hypertree and shifting attention, on the MSBN this model compiles into.

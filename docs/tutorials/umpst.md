# Write the requirements of a model with UMP-ST

!!! warning "Experimental"
    UMP-ST is an experimental plug-in: it works for the steps below, but it has known issues (listed at the
    end) and may change. The supported plug-ins are in [Tutorials](index.md).

UMP-ST (Uncertainty Modeling Process for Semantic Technologies) is the first part of building a MEBN or
PR-OWL model: before any node or probability, you write down what the model is for. You start from a
**goal**, the question the model must help answer, break it into **hypotheses** the model must be able to
judge, and list the **entities** it talks about. Later steps add attributes, relationships, rules and groups,
which become the MEBN model. In this tutorial you write the start of a model that flags public procurements
for audit, save it and open it again. It takes about five minutes.

*Em português: [Escrever os requisitos de um modelo com o UMP-ST](../pt/umpst.md).
Without the window, from Java code: [Write the requirements of a model with the API](umpst-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md).

<!-- tutorial-test: unbbayes.docs.UmpstPageTest -->
<!-- The test builds the project of the table below, saves it as File > Save as does and opens it as
     File > Open does, then checks that the project holds exactly the rows of the table, on this page and on
     docs/pt/umpst.md (#506, #443). -->

!!! success "Checked by a test"
    What the project holds after you save it and open it again (the table in step 4) is checked on each build
    by [`UmpstPageTest`](../../modules/unbbayes.pomc/pomcPlugin/src/test/java/unbbayes/docs/UmpstPageTest.java),
    which saves and reopens the same project. See [Tutorials](index.md) for the others.

## Install the UMP-ST plug-in

UMP-ST is a plug-in. From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.model.umpst-<version>-dist.zip` (version 1.1.6 or later: older ZIPs open an empty window,
[#510](https://github.com/UnBBayes/unbbayes/issues/510)) and unzip it into the `plugins/` folder of your
UnBBayes folder. Start UnBBayes again: the **Tools** menu now has **UMPST**.

### Find the plug-in

Open the **Tools** menu: **UMPST** has its own icon, a clipboard with a checklist. Inside UMP-ST, the phase, goal, hypothesis, entity and rule markers and the add, edit, search and delete buttons have icons too. Since UMP-ST 1.2.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![The Tools menu with UMPST and its icon](../assets/tutorials/umpst/light/00-menu.png#only-light)
![The Tools menu with UMPST and its icon](../assets/tutorials/umpst/dark/00-menu.png#only-dark)

## 1. Start a project

1. Choose **Tools > UMPST**. The UMP-ST window opens inside UnBBayes, with its own **File** and **Help** menus.
2. In that window, choose **File > New Project**. Five tabs appear: **Goals**, **Entities**, **Rules**,
   **Groups** and **Implementation**, the steps of the process.

![The UMP-ST window after File > New Project: the five tabs and an empty list of goals](../assets/tutorials/umpst/light/01-new-project.png#only-light)
![The UMP-ST window after File > New Project: the five tabs and an empty list of goals](../assets/tutorials/umpst/dark/01-new-project.png#only-dark)

## 2. Write the goal and its hypotheses

1. In the **Goals** tab, click the **+** button (*Add new goal*) on the right.
2. In **Description**, type `Identify whether a procurement should be audited` and click **Save**. The
   form stays open and gets two lists below: **List of Subgoals** and **List of Hypothesis**.

![The goal form after Save: the description filled in, today's date, and the empty lists of subgoals and hypotheses](../assets/tutorials/umpst/light/02-goal.png#only-light)
![The goal form after Save: the description filled in, today's date, and the empty lists of subgoals and hypotheses](../assets/tutorials/umpst/dark/02-goal.png#only-dark)

3. Under **List of Hypothesis**, click **+** (*Add new hyphotesis*). Type
   `Is the winner enterprise run by a front?`, click **Save**, then **Return** to go back to the goal.
4. Do the same for a second hypothesis, `Was competition compromised?`.

The goal's form now lists both hypotheses, numbered 1 and 2, and its **Goal Traceability** table shows them too.

![The goal form with two hypotheses in its list and in the traceability table](../assets/tutorials/umpst/light/03-hypotheses.png#only-light)
![The goal form with two hypotheses in its list and in the traceability table](../assets/tutorials/umpst/dark/03-hypotheses.png#only-dark)

Click **Return** to go back to the list of goals.

## 3. List the entities

1. Open the **Entities** tab and click **+** (*Add new entity*).
2. Type `Enterprise` in **Description** and click **Save**. The entity's form gets lists for its attributes and
   for the goals and hypotheses it traces back to.

![The entity form for Enterprise, with its empty list of attributes](../assets/tutorials/umpst/light/04-entity.png#only-light)
![The entity form for Enterprise, with its empty list of attributes](../assets/tutorials/umpst/dark/04-entity.png#only-dark)

3. Click **Return**, and add a second entity, `Person`, the same way.

![The Entities tab listing Enterprise (1) and Person (2)](../assets/tutorials/umpst/light/05-entities.png#only-light)
![The Entities tab listing Enterprise (1) and Person (2)](../assets/tutorials/umpst/dark/05-entities.png#only-dark)

## 4. Save the project and open it again

1. In the UMP-ST window, choose **File > Save as** and save the project as `procurement.ump`. A message says
   *File save successfull.*; click **OK**.

![The message "File save successfull." over the Entities tab](../assets/tutorials/umpst/light/06-saved.png#only-light)
![The message "File save successfull." over the Entities tab](../assets/tutorials/umpst/dark/06-saved.png#only-dark)

2. Close the UMP-ST window. Choose the main **File > Open...** and open `procurement.ump`: UnBBayes knows the
   `.ump` extension and opens a UMP-ST window named after the file, with the goal in its **Goals** tab.

![The project opened again: the window is titled UMP-ST - procurement.ump and lists goal 1](../assets/tutorials/umpst/light/07-reopened.png#only-light)
![The project opened again: the window is titled UMP-ST - procurement.ump and lists goal 1](../assets/tutorials/umpst/dark/07-reopened.png#only-dark)

The project holds what you wrote, with the numbers UMP-ST gave each item:

| Kind | ID | Description |
|---|---|---|
| Goal | 1 | Identify whether a procurement should be audited |
| Hypothesis of goal 1 | 1 | Is the winner enterprise run by a front? |
| Hypothesis of goal 1 | 2 | Was competition compromised? |
| Entity | 1 | Enterprise |
| Entity | 2 | Person |

The file is XML (the `.ump` format), with one element per goal, hypothesis and entity, so you can keep it in
version control and compare versions.

## Known issues

- [#555](https://github.com/UnBBayes/unbbayes/issues/555): the UMP-ST window is in English in every language,
  and has typos (*hyphotesis*, *successfull*, *a entity*).
- [#559](https://github.com/UnBBayes/unbbayes/issues/559): no example project opens, and the ZIP has no
  examples; this tutorial starts from an empty project for that reason.
- [#570](https://github.com/UnBBayes/unbbayes/issues/570): in the dark theme the traceability tables are white
  with grey text, and the entity form is titled *Goals Details*.
- **Help > Help** opens the plug-in's old help window (JavaHelp, in English), not this site.

## Next steps

- [Write the requirements of a model with the API](umpst-api.md): the same project from Java code.
- The **Rules**, **Groups** and **Implementation** tabs carry the requirements on to a MEBN model; see
  [MEBN](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) for the models
  they lead to.

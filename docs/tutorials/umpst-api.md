# Write the requirements of a model with the API

!!! warning "Experimental"
    UMP-ST is an experimental plug-in: its classes may change. The supported plug-ins are in
    [Tutorials](index.md).

*Em português: [Escrever os requisitos de um modelo com a API](../pt/umpst-api.md).*

This is [Write the requirements of a model with UMP-ST](umpst.md) without the window: a Java program that
writes the same goal, hypotheses and entities, saves them in a `.ump` file and opens the file again. Use it to
create or check UMP-ST projects from your own programs, for example to list the requirements of many projects.

<!-- api-tutorial: plugin=unbbayes.model.umpst main=ModelRequirements args=target/api-tutorials/procurement.ump -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed UMP-ST ZIP,
     runs it and compares its output with the Output block, on every build (#506, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the UMP-ST
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The UMP-ST plug-in, `unbbayes.model.umpst-<version>-dist.zip` (1.1.6 or later) from the same release,
  unzipped into the `plugins/` folder ([Install the UMP-ST plug-in](umpst.md#install-the-ump-st-plug-in)).
  Its jar, `plugins/unbbayes.model.umpst-<version>/unbbayes.model.umpst-<version>.jar`, has the UMP-ST classes.

## The program

Save it as `ModelRequirements.java` in your UnBBayes folder.

```java title="ModelRequirements.java"
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;

import unbbayes.io.umpst.FileSave;
import unbbayes.io.umpst.UmpIO;
import unbbayes.model.umpst.entity.EntityModel;
import unbbayes.model.umpst.goal.GoalModel;
import unbbayes.model.umpst.goal.HypothesisModel;
import unbbayes.model.umpst.project.UMPSTProject;

/** Writes the requirements of a procurement-fraud model with UMP-ST, saves them and reads them back. */
public class ModelRequirements {

    public static void main(String[] args) throws Exception {
        // 1. A project with one goal: what the model must answer
        UMPSTProject project = new UMPSTProject();
        project.setAuthorModel("");      // the file's header needs an author and a date, even empty
        project.setDate("");
        GoalModel goal = new GoalModel("1", "Identify whether a procurement should be audited", "", "", "", null);
        project.getMapGoal().put(goal.getId(), goal);

        // 2. Two hypotheses of that goal: what the model must be able to tell
        addHypothesis(project, goal, "1", "Is the winner enterprise run by a front?");
        addHypothesis(project, goal, "2", "Was competition compromised?");

        // 3. Two entities: the things the model talks about
        for (String name : new String[] { "Enterprise", "Person" }) {
            String id = String.valueOf(project.getMapEntity().size() + 1);
            project.getMapEntity().put(id, new EntityModel(id, name, "", "", ""));
        }

        // 4. Save the project in the .ump format of File > Save as, then open it as File > Open does
        File file = new File(args.length > 0 ? args[0] : "procurement.ump");
        new FileSave().saveAsNewFormat(file, project);
        UMPSTProject read = (UMPSTProject) new UmpIO().load(file);

        // 5. What the file holds
        System.out.println("Project " + read.getModelName() + ": " + read.getMapGoal().size() + " goal, "
                + read.getMapHypothesis().size() + " hypotheses, " + read.getMapEntity().size() + " entities");
        for (GoalModel g : new TreeMap<String, GoalModel>(read.getMapGoal()).values()) {
            System.out.println("Goal " + g.getId() + ": " + g.getName());
            for (HypothesisModel h : new TreeMap<String, HypothesisModel>(g.getMapHypothesis()).values()) {
                System.out.println("  Hypothesis " + h.getId() + ": " + h.getName());
            }
        }
        for (EntityModel e : new TreeMap<String, EntityModel>(read.getMapEntity()).values()) {
            System.out.println("Entity " + e.getId() + ": " + e.getName());
        }
    }

    /** Adds a hypothesis to a goal, linked both ways, as the hypothesis form's Save button does. */
    private static void addHypothesis(UMPSTProject project, GoalModel goal, String id, String text) {
        Set<GoalModel> goals = new HashSet<GoalModel>();
        goals.add(goal);
        HypothesisModel hypothesis = new HypothesisModel(id, text, "", "", "", goals, null, null);
        goal.getMapHypothesis().put(id, hypothesis);
        project.getMapHypothesis().put(id, hypothesis);
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.model.umpst-<version>/*" ModelRequirements.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.model.umpst-<version>/*" ModelRequirements procurement.ump
```

On Windows, separate the class path with `;` instead of `:`. The program writes `procurement.ump` (the
argument) and prints:

```text title="Output"
Project procurement: 1 goal, 2 hypotheses, 2 entities
Goal 1: Identify whether a procurement should be audited
  Hypothesis 1: Is the winner enterprise run by a front?
  Hypothesis 2: Was competition compromised?
Entity 1: Enterprise
Entity 2: Person
```

These are the rows of the table in step 4 of [the GUI tutorial](umpst.md#4-save-the-project-and-open-it-again).

## How it works

1. **A project and a goal.** `UMPSTProject` is the whole project, the model of the UMP-ST window. It keeps
   goals, hypotheses, entities, attributes, relationships, rules and groups in maps by ID. The window numbers
   items 1, 2, ... in the order you add them; the program does the same. The header of the file needs an
   author and a date, so the program sets both, empty: `FileSave` fails on a project without them.
2. **Hypotheses.** A hypothesis knows its goals (`goalRelated`), and the goal lists it in `getMapHypothesis()`.
   The project's own `getMapHypothesis()` holds every hypothesis. `addHypothesis` sets all three, as the
   hypothesis form's **Save** button does.
3. **Entities.** `EntityModel` takes an ID, a description, comments, an author and a date. Attributes and
   relationships go in its maps and the project's, the same way.
4. **Save and open.** `FileSave.saveAsNewFormat` writes the XML format of **File > Save as**; it names the
   model after the file (`procurement`). `UmpIO` is the reader the main **File > Open...** uses; it also
   tells you when a file is in the old text format that UMP-ST can no longer read.
5. **Print.** The maps are hash maps, so the program sorts them by ID (`TreeMap`) to print in order.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java.

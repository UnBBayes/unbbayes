# Try PRM with the API

This is [Try probabilistic relational models (PRM)](prm.md) without the editor: a Java program that opens the
same family tree, asks for George Washington's blood type, then gives Mary's blood type as evidence and asks
again. Use it to query PRMs from your own programs.

!!! warning "Experimental"
    The PRM plug-in is experimental: its classes and file format may change. See the
    [known issues](prm.md#known-issues) of the GUI page.

<!-- api-tutorial: plugin=unbbayes.prs.prm main=PrmQuery args=modules/unbbayes.prs.prm/examples/BloodType_AUX.sql -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed PRM ZIP,
     runs it and compares its output with the Output block, on every build (#502, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the PRM
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The PRM plug-in, `unbbayes.prs.prm-<version>-dist.zip` from the same release, unzipped into the `plugins/`
  folder ([Install the PRM plug-in](prm.md#install-the-prm-plug-in)). Its jar,
  `plugins/unbbayes.prs.prm-<version>/unbbayes.prs.prm-<version>.jar`, has the PRM classes, and its
  `examples/` folder has the model, `BloodType_AUX.sql` (described in [The model](prm.md#the-model)).

## The program

Save it as `PrmQuery.java` in your UnBBayes folder.

```java title="PrmQuery.java"
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;
import unbbayes.prs.prm.IPRMObject;
import unbbayes.prs.prm.compiler.PRMToBNCompiler;

/** Opens the blood type PRM and asks for George Washington's blood type, without and with evidence. */
public class PrmQuery {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "BloodType_AUX.sql");

        // 1. Without evidence: compile from George Washington's BloodType cell
        IPRM prm = (IPRM) new DefaultSQLPRMIO().load(file);
        print("No evidence", compile(prm));

        // 2. Mary's blood type is O: give her cell a value, then compile again
        prm = (IPRM) new DefaultSQLPRMIO().load(file);
        bloodType(prm, "Mary").setValue("O");
        print("Given Mary's blood type is O", compile(prm));
    }

    /** Builds the Bayesian network of every cell related to George Washington's BloodType, compiled. */
    private static ProbabilisticNetwork compile(IPRM prm) {
        return (ProbabilisticNetwork) PRMToBNCompiler.newInstance().compile(null, prm,
                Collections.singleton(bloodType(prm, "George Washington")));
    }

    /** The BloodType cell of the Person whose id is given. */
    private static IAttributeValue bloodType(IPRM prm, String id) {
        IPRMClass person = prm.findPRMClassByName("Person");
        for (IPRMObject row : person.getPRMObjects()) {
            if (id.equals(row.getAttributeValueMap().get(person.findAttributeDescriptorByName("id")).getValue())) {
                return row.getAttributeValueMap().get(person.findAttributeDescriptorByName("BloodType"));
            }
        }
        throw new IllegalArgumentException("No Person " + id);
    }

    private static void print(String title, ProbabilisticNetwork net) {
        System.out.println(title + ": " + net.getNodeCount() + " nodes");
        System.out.println(String.format("  %-36s %7s %7s %7s %7s", "Node", "A", "B", "AB", "O"));
        // the compiler adds the nodes in no fixed order: sort them by name
        List<Node> nodes = new ArrayList<Node>(net.getNodes());
        nodes.sort(Comparator.comparing(Node::getName));
        for (Node node : nodes) {
            TreeVariable variable = (TreeVariable) node;
            StringBuilder line = new StringBuilder(String.format("  %-36s", node.getName()));
            for (int s = 0; s < variable.getStatesSize(); s++) {
                line.append(String.format(Locale.ROOT, " %6.2f%%", 100 * variable.getMarginalAt(s)));
            }
            System.out.println(line);
        }
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.prs.prm-<version>/*" PrmQuery.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.prs.prm-<version>/*" PrmQuery \
    plugins/unbbayes.prs.prm-<version>/examples/BloodType_AUX.sql
```

On Windows, separate the class path with `;` instead of `:`. The program prints some `log4j:WARN` lines on
the error output first; they are harmless.

```text title="Output"
No evidence: 4 nodes
  Node                                       A       B      AB       O
  AuxPerson_Mary_BloodType              75.00%   0.00%   0.00%  25.00%
  Person_Augustine_BloodType            75.00%   0.00%   0.00%  25.00%
  Person_George Washington_BloodType    60.94%   0.00%   0.00%  39.06%
  Person_Mary_BloodType                 75.00%   0.00%   0.00%  25.00%
Given Mary's blood type is O: 4 nodes
  Node                                       A       B      AB       O
  AuxPerson_Mary_BloodType               0.00%   0.00%   0.00% 100.00%
  Person_Augustine_BloodType            75.00%   0.00%   0.00%  25.00%
  Person_George Washington_BloodType    37.50%   0.00%   0.00%  62.50%
  Person_Mary_BloodType                  0.00%   0.00%   0.00% 100.00%
```

These are the numbers of steps 2 and 3 of [the GUI tutorial](prm.md).

## How it works

1. **Open the model.** `DefaultSQLPRMIO` reads the plug-in's SQL dialect into an `IPRM`: one `IPRMClass` per
   table, one `IPRMObject` per row, and in each row one `IAttributeValue` (a cell) per column. The
   dependencies come from the comments on the columns.
2. **Find a cell.** `findPRMClassByName` and `findAttributeDescriptorByName` find the table and the column;
   `getAttributeValueMap()` gives a row's cells. A cell whose `getValue()` is null is a random variable.
3. **Compile.** `PRMToBNCompiler.compile(null, prm, query)` builds a `ProbabilisticNetwork` from the cells
   related to the query cell, one node per cell named `<table>_<id>_<column>`, compiles it with the junction
   tree algorithm and propagates the evidence. The first argument, a database controller, is not used by this
   compiler. The query must be exactly one cell.
4. **Give evidence.** `setValue("O")` on a cell makes it evidence, as typing O in the Skeleton tab does. The
   program loads the file again so that the first query stays without evidence.
5. **Read the result.** Each node is a `TreeVariable`: `getMarginalAt(state)` is the probability of a state.
   The compiler adds the nodes in no fixed order, so the program sorts them by name.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java; the
  compiled PRM is an ordinary network.
- [Tutorials](index.md): the other plug-ins.

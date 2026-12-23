# Try PRM with the API

This is [Try probabilistic relational models (PRM)](prm.md) without the editor: a Java program that opens the
same family tree, asks for George Washington's blood type, then gives Mary's blood type as evidence and asks
again. Use it to query PRMs from your own programs. A second program, at the end, opens the database of the
other PRM plug-in, [PRM - RU](#the-other-prm-plug-in-prm---ru).

*Em português: [Experimentar os modelos relacionais probabilísticos com a API](../pt/prm-api.md).*

!!! warning "Experimental"
    The PRM plug-in is experimental: its classes and file format may change. See the
    [known issues](prm.md#known-issues) of the GUI page.

<!-- api-tutorial: plugin=unbbayes.prs.prm main=PrmQuery args=modules/unbbayes.prs.prm/examples/BloodType_AUX.sql -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed PRM ZIP,
     runs it and compares its output with the Output block, on every build (#502, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the PRM
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here; the same for the PRM - RU program, on its own ZIP.
    See [Tutorials](index.md) for the others.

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

## The other PRM plug-in: PRM - RU

This is [The other PRM plug-in: PRM - RU](prm.md#the-other-prm-plug-in-prm---ru) without the window: a program
that opens the plug-in's example database, `BloodType.db`, and prints what the PRM - RU window draws, the table
`PERSON` with its columns and its two foreign keys, and the rows. Like the GUI page, it stops at the schema.

<!-- api-tutorial: plugin=unbbayes.prs.prm2 main=PrmRuSchema args=modules/unbbayes.prs.prm.ru/examples/bloodType/BloodType.db -->
<!-- run-api-tutorials.sh runs this program on the installed PRM - RU ZIP (#691). -->

You need the PRM - RU plug-in, `unbbayes.prs.prm2-<version>-dist.zip`, unzipped into `plugins/`. Its folder has
the classes in `unbbayes.prs.prm2-<version>.jar`, the libraries they need (Derby, DdlUtils...) in `lib/`, and the
example database, a [Derby](https://db.apache.org/derby/) folder, in `examples/bloodType/BloodType.db/`. Save
the program as `PrmRuSchema.java`.

```java title="PrmRuSchema.java"
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.stream.Stream;

import org.apache.commons.beanutils.DynaBean;
import org.apache.ddlutils.model.Column;
import org.apache.ddlutils.model.ForeignKey;
import org.apache.ddlutils.model.Reference;
import org.apache.ddlutils.model.Table;

import unbbayes.prm.controller.dao.IDBController;
import unbbayes.prm.controller.dao.imp.DBControllerImp;

/** Opens the BloodType Derby database with the PRM - RU plug-in and prints its schema and its rows. */
public class PrmRuSchema {

    public static void main(String[] args) throws Exception {
        // 1. Derby writes into the database it opens: work on a copy, in a temporary folder
        Path copy = Files.createTempDirectory("prm-ru").resolve("BloodType.db");
        copyFolder(new File(args[0]).toPath(), copy);
        System.setProperty("derby.stream.error.file", copy.getParent().resolve("derby.log").toString());

        // 2. Connect, as the New data source dialog does with its JDBC URL
        IDBController db = new DBControllerImp();
        db.init("jdbc:derby:" + copy);
        try {
            // 3. The schema the window draws: tables, columns and foreign keys
            for (Table table : db.getRelSchema().getTables()) {
                System.out.println("Table " + table.getName() + ":");
                for (Column column : table.getColumns()) {
                    System.out.println("  " + column.getName() + " " + column.getType()
                            + (column.isPrimaryKey() ? " (primary key)" : ""));
                }
                for (ForeignKey key : table.getForeignKeys()) {
                    for (Reference reference : key.getReferences()) {
                        System.out.println("  " + reference.getLocalColumnName() + " -> "
                                + key.getForeignTableName() + "." + reference.getForeignColumnName());
                    }
                }
                // 4. The rows
                System.out.println("  Rows:");
                for (Iterator<DynaBean> rows = db.getTableValues(table); rows.hasNext();) {
                    DynaBean row = rows.next();
                    StringBuilder line = new StringBuilder("   ");
                    for (Column column : table.getColumns()) {
                        line.append(' ').append(column.getName()).append('=').append(row.get(column.getName()));
                    }
                    System.out.println(line);
                }
            }
        } finally {
            db.end();
        }
    }

    private static void copyFolder(Path from, Path to) throws IOException {
        try (Stream<Path> paths = Files.walk(from)) {
            for (Path path : (Iterable<Path>) paths::iterator) {
                Files.copy(path, to.resolve(from.relativize(path).toString()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
```

Compile and run it in your UnBBayes folder:

```sh
P=plugins/unbbayes.prs.prm2-<version>
javac -cp "unbbayes.jar:lib/*:$P/*:$P/lib/*" PrmRuSchema.java
java -cp ".:unbbayes.jar:lib/*:$P/*:$P/lib/*" PrmRuSchema $P/examples/bloodType/BloodType.db
```

```text title="Output"
Table PERSON:
  ID INTEGER (primary key)
  FATHER INTEGER
  MOTHER INTEGER
  NAME VARCHAR
  BLOODTYPE VARCHAR
  MOTHER -> PERSON.ID
  FATHER -> PERSON.ID
  Rows:
    ID=1 FATHER=null MOTHER=null NAME=Pedro BLOODTYPE=null
    ID=2 FATHER=null MOTHER=null NAME=Vilma BLOODTYPE=null
    ID=3 FATHER=1 MOTHER=2 NAME=Pebles BLOODTYPE=null
    ID=10 FATHER=11 MOTHER=12 NAME=bacteria cabeluda BLOODTYPE=O
    ID=11 FATHER=null MOTHER=null NAME=bicho BLOODTYPE=A
    ID=12 FATHER=null MOTHER=null NAME=baraja BLOODTYPE=B
    ID=13 FATHER=12 MOTHER=14 NAME=uruguaya BLOODTYPE=AB
    ID=14 FATHER=null MOTHER=null NAME=samara BLOODTYPE=O
    ID=34 FATHER=null MOTHER=12 NAME=XX BLOODTYPE=null
```

The table is the one of the [GUI page](prm.md#the-other-prm-plug-in-prm---ru)'s last screenshot.

1. **A copy.** Derby writes into the database folder it opens (its log, its transaction files), so the program
   copies the folder to a temporary one first and sends Derby's log, `derby.log`, there too.
2. **Connect.** `DBControllerImp.init(url)` opens a JDBC URL, as the **New data source** dialog does. It takes Derby
   and MySQL URLs: `jdbc:derby:<folder>` opens an embedded Derby database, with no server;
   `jdbc:mysql://<host>:<port>/<database>?user=...` a MySQL one. `end()` closes it.
3. **The schema.** `getRelSchema()` reads the database's tables into an Apache DdlUtils `Database`: each
   `Table` has its `Column`s and its `ForeignKey`s. The window draws a foreign key as an arrow from the column
   to the column it references.
4. **The rows.** `getTableValues(table)` reads a table's rows as `DynaBean`s, one value per column name. An
   empty cell (`null`) is what the PRM would estimate.

## Next steps

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save networks from Java; the
  compiled PRM is an ordinary network.
- [Tutorials](index.md): the other plug-ins.

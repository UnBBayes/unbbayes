# Try probabilistic relational models (PRM)

A *probabilistic relational model* (PRM) adds probabilities to a relational database. Each table is a class,
each row an object, and an attribute can depend on attributes of related rows, found through foreign keys.
Here a person's blood type depends on the blood types of the father and the mother. You open a tiny family
tree, ask for George Washington's blood type, then tell UnBBayes his mother's and ask again. It takes about
five minutes.

*Em português: [Experimentar os modelos relacionais probabilísticos (PRM)](../pt/prm.md).
Without the editor, from Java code: [Try PRM with the API](prm-api.md).*

!!! warning "Experimental"
    The PRM plug-ins are experimental (*ALPHA* in their own words): they work for small examples like this
    one, have rough edges (see [Known issues](#known-issues)) and may change. Before you start,
    [install and run UnBBayes](../get-started/install.md) and read
    [Your first Bayesian network](../get-started/first-network.md).

<!-- tutorial-test: unbbayes.docs.PrmPageTest -->
<!-- The PRM - RU part ("Ask for XX's blood type"): unbbayes.prm.controller.prm.BloodTypeQueryTest checks the XX row of its table on both pages (#2384). -->
<!-- The test opens the same .sql file, compiles it from George Washington's BloodType as the Skeleton tab's
     compile button does, without and with Mary = O, and checks both tables of this page and of
     docs/pt/prm.md (#502, #443). -->

!!! success "Checked by a test"
    Every probability on this page is recomputed from `BloodType_AUX.sql` on each build by
    [`PrmPageTest`](../../modules/unbbayes.prs.prm/src/test/java/unbbayes/docs/PrmPageTest.java), so the
    numbers you see are the numbers UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the PRM plug-in

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.prs.prm-<version>-dist.zip` and unzip it into the `plugins/` folder of your UnBBayes folder. Start
UnBBayes again (`unbbayes.sh`, or `unbbayes.bat` on Windows): **File > Open** now also opens PRM files
(`.sql`), and **File > New...** has **PRM**, which starts an empty one (also a tool-bar button).

### Find the plug-in

Open **File > New...**: **PRM** has its own icon, two tables joined by a relation; the same icon is on its tool-bar button. Since PRM 0.2.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![File > New... with BN and PRM and their icons](../assets/tutorials/prm/light/00-menu.png#only-light)
![File > New... with BN and PRM and their icons](../assets/tutorials/prm/dark/00-menu.png#only-dark)

## The model

The plug-in folder has the example `examples/BloodType_AUX.sql`
(`plugins/unbbayes.prs.prm-<version>/examples/` in your UnBBayes folder,
[`modules/unbbayes.prs.prm/examples/BloodType_AUX.sql`](../../modules/unbbayes.prs.prm/examples/BloodType_AUX.sql)
in the source code). It is an SQL script in the plug-in's own dialect:

- a table `Person` with the columns `id`, `Father`, `Mother` and `BloodType`, whose values are `A`, `B`,
  `AB` and `O`;
- three people: George Washington, his father Augustine and his mother Mary. Nobody's blood type is known;
- in a comment on the `BloodType` column, its dependency: a person's blood type depends on the father's and
  the mother's, with a table of 64 probabilities (4 blood types for each of the 16 pairs of parents' types).

The plug-in allows only one dependency on the same attribute ([#533](https://github.com/UnBBayes/unbbayes/issues/533)), so the mother's blood type goes through
a second table, `AuxPerson`, whose `BloodType` simply copies the `Person`'s. That is why it is called
`_AUX`.

## 1. Open the model

1. Choose **File > Open...** and open `BloodType_AUX.sql`. The PRM window opens, on the **Schema** tab: the
   tables (classes) on the left.
2. Click **Person**: its columns (attributes) appear on the right. `id`, `Father` and `Mother` are
   *mandatory*: every row has a value. `BloodType` is not: where it is empty, it is a random variable.

![The PRM window on the Schema tab: the classes Person and AuxPerson on the left, and Person's attributes id, Father, Mother and BloodType(A,B,AB,O)](../assets/tutorials/prm/light/01-schema.png#only-light)
![The PRM window on the Schema tab: the classes Person and AuxPerson on the left, and Person's attributes id, Father, Mother and BloodType(A,B,AB,O)](../assets/tutorials/prm/dark/01-schema.png#only-dark)

## 2. Ask for George Washington's blood type

1. Click the **Skeleton** tab, then **Person**. The table shows its rows (the objects): George Washington,
   whose father is Augustine and mother is Mary, and his parents. The `BloodType` column is empty.
2. Click the empty `BloodType` cell of George Washington's row.

![The Skeleton tab: Person's rows George Washington, Augustine and Mary, with the compile button and the Show generated BN check box above](../assets/tutorials/prm/light/02-skeleton.png#only-light)
![The Skeleton tab: Person's rows George Washington, Augustine and Mary, with the compile button and the Show generated BN check box above](../assets/tutorials/prm/dark/02-skeleton.png#only-dark)

3. Keep **Show generated BN** checked and click the compile button, the third button of the toolbar
   (*Compile PRM using selected cell*).

UnBBayes builds a Bayesian network from the cells related to that one: one node per cell, named
`<table>_<id>_<column>`, with the probabilities of the dependency. It opens the network already compiled.
The nodes are placed at random ([#536](https://github.com/UnBBayes/unbbayes/issues/536)): drag them where you like.

![The compiled network: Augustine's and Mary's blood type nodes above George Washington's, which is A with 60.94 % and O with 39.06 %](../assets/tutorials/prm/light/03-compiled.png#only-light)
![The compiled network: Augustine's and Mary's blood type nodes above George Washington's, which is A with 60.94 % and O with 39.06 %](../assets/tutorials/prm/dark/03-compiled.png#only-dark)

| Node | A | B | AB | O |
|---|---|---|---|---|
| Person_Augustine_BloodType | 75.00 % | 0.00 % | 0.00 % | 25.00 % |
| Person_Mary_BloodType | 75.00 % | 0.00 % | 0.00 % | 25.00 % |
| AuxPerson_Mary_BloodType | 75.00 % | 0.00 % | 0.00 % | 25.00 % |
| Person_George Washington_BloodType | 60.94 % | 0.00 % | 0.00 % | 39.06 % |

Augustine's and Mary's parents are not in the table, so the plug-in gives them the first column of the
dependency's table, the one for two parents of type A: 75 % A and 25 % O, and no chance of B or AB ([#535](https://github.com/UnBBayes/unbbayes/issues/535)).
George Washington's blood type follows from theirs.

## 3. Tell UnBBayes Mary's blood type

1. Close the network window. In the PRM window, still on **Skeleton** and **Person**, double-click the
   `BloodType` cell of Mary's row, type `O` and press Enter. A cell with a value is evidence.
2. Click George Washington's `BloodType` cell again, then the compile button.

![The Skeleton tab with O in Mary's BloodType cell](../assets/tutorials/prm/light/04-evidence.png#only-light)
![The Skeleton tab with O in Mary's BloodType cell](../assets/tutorials/prm/dark/04-evidence.png#only-dark)

The new network has Mary's node set to O, and George Washington's blood type changes:

![The network compiled again: Mary's node is O with 100 %, George Washington's is A with 37.5 % and O with 62.5 %](../assets/tutorials/prm/light/05-given-mary.png#only-light)
![The network compiled again: Mary's node is O with 100 %, George Washington's is A with 37.5 % and O with 62.5 %](../assets/tutorials/prm/dark/05-given-mary.png#only-dark)

| Blood type | No evidence | Given Mary's is O |
|---|---|---|
| A | 60.94 % | 37.50 % |
| B | 0.00 % | 0.00 % |
| AB | 0.00 % | 0.00 % |
| O | 39.06 % | 62.50 % |

A mother of type O passes on an O gene, so O becomes the more likely type. Type only A or O in the parents'
cells: B or AB has probability 0 here, and the network then shows 0 % everywhere, without a message ([#535](https://github.com/UnBBayes/unbbayes/issues/535)).

## The other PRM plug-in: PRM - RU

`unbbayes.prs.prm2-<version>-dist.zip` installs a second, separate PRM plug-in, *PRM with reference
uncertainty*. It reads the tables from a real database through JDBC, and you draw the dependencies between
columns in a diagram. Its examples are [Derby](https://db.apache.org/derby/) databases, which need no server.
To see one:

1. Choose **File > New... > PRM - RU**. Its icon shows the same two tables as PRM's, with a dashed, uncertain relation. Since PRM - RU 0.3.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

    ![File > New... with BN and PRM - RU and their icons](../assets/tutorials/prm-ru/light/00-menu.png#only-light)
    ![File > New... with BN and PRM - RU and their icons](../assets/tutorials/prm-ru/dark/00-menu.png#only-dark)

2. In **New data source**, replace the whole URL by
    `jdbc:derby:plugins/unbbayes.prs.prm2-<version>/examples/bloodType/BloodType.db` (if you started UnBBayes
    from another folder, write the full path after `jdbc:derby:`) and click **OK**. The field starts with the shape
    of a MySQL URL whose `user=` and `password=` are empty: fill them in only for a database server of your own.
    BloodType is an embedded Derby database and needs neither.

    ![The New data source dialog with the JDBC URL of the BloodType example](../assets/tutorials/prm-ru/light/06-ru-source.png#only-light)
    ![The New data source dialog with the JDBC URL of the BloodType example](../assets/tutorials/prm-ru/dark/06-ru-source.png#only-dark)

The window shows the database's table `PERSON`, with the arrows of its two foreign keys, `FATHER` and
`MOTHER`, to its own `ID`. Derby writes into the database folder it opens: work on a copy if you want to keep
the example as it is.

![The PRM - RU window: the PERSON table with the columns ID, FATHER, MOTHER, NAME and BLOODTYPE](../assets/tutorials/prm-ru/light/07-ru-schema.png#only-light)
![The PRM - RU window: the PERSON table with the columns ID, FATHER, MOTHER, NAME and BLOODTYPE](../assets/tutorials/prm-ru/dark/07-ru-schema.png#only-dark)

### Ask for XX's blood type

The database knows some blood types and not others. `XX` (id 34) has none, but her mother, `baraja` (id 12),
is B. Make a person's blood type depend on the mother's, then ask for XX's.

1. In the `PERSON` table of the window, click `BLOODTYPE` (the parent: the mother's), then `BLOODTYPE` again
    (the child: the person's). The **Select a parent path** dialog lists the ways from one to the other
    through the foreign keys. Choose `PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE`: from the
    mother's blood type, through her `ID`, to the `MOTHER` of her child. If the paths are cut off, widen the
    dialog until you can read `PERSON.ID PERSON.MOTHER`: the father's path starts with the same words. Keep
    the aggregate function as it is (with one mother it is not used) and click **OK**. A table button appears
    at the end of the `BLOODTYPE` row.

    ![The Select a parent path dialog with the path PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE](../assets/tutorials/prm-ru/light/08-ru-dependency.png#only-light)
    ![The Select a parent path dialog with the path PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE](../assets/tutorials/prm-ru/dark/08-ru-dependency.png#only-dark)

2. Click that table button. The first table is for a person whose mother is not in the database: the plug-in
    fills it with the share of each blood type among the known ones. Click **Accept**. The second table is the
    child's blood type (rows) given the mother's (columns). Type these numbers in it and click **Accept**:

    | Child ↓ · mother → | A | AB | B | O |
    |---|---|---|---|---|
    | A | 0.7 | 0.1 | 0.1 | 0.1 |
    | AB | 0.1 | 0.7 | 0.1 | 0.1 |
    | B | 0.1 | 0.1 | 0.7 | 0.1 |
    | O | 0.1 | 0.1 | 0.1 | 0.7 |

    They are made up for this page: the child has the mother's type with 70 %, each other type with 10 %. Real
    inheritance depends on both parents, as in the PRM example above.

    A parent that isn't in the database is unknown. If the attribute depends on itself, as here, and a row has no
    parent at all, the row takes the first table of step 2 as it is. If the row has a parent through another
    dependency, or the missing parent is another attribute, the table of the known states is weighted instead: each
    state of the missing parent counts as much as that parent's "no parent" table says, and equally if it has none.
    Where several rows are
    parents through one dependency (a mother's several children, say), the aggregate function combines their columns:
    **mean**, **min**, **max** or **add**. **subtract** works with one parent only, since the rows have no order.

    ![The table of PERSON.BLOODTYPE given the mother's, with 0.7 on the diagonal and 0.1 elsewhere](../assets/tutorials/prm-ru/light/09-ru-table.png#only-light)
    ![The table of PERSON.BLOODTYPE given the mother's, with 0.7 on the diagonal and 0.1 elsewhere](../assets/tutorials/prm-ru/dark/09-ru-table.png#only-dark)

3. Click the button at the right of the `PERSON` title: the table's rows appear under the diagram. Click XX's
    empty `BLOODTYPE` cell (row `34`).

UnBBayes builds a Bayesian network from the rows related to XX and opens it compiled: one node per person,
named `PERSON <id> BLOODTYPE`. The blood types the database knows are evidence: `baraja`'s B and the O of her
other child, `bacteria cabeluda` (id 10).

![The compiled network: PERSON 12 BLOODTYPE is B and PERSON 10 BLOODTYPE is O (evidence), PERSON 34 BLOODTYPE is B with 70 % and A, AB and O with 10 % each](../assets/tutorials/prm-ru/light/10-ru-compiled.png#only-light)
![The compiled network: PERSON 12 BLOODTYPE is B and PERSON 10 BLOODTYPE is O (evidence), PERSON 34 BLOODTYPE is B with 70 % and A, AB and O with 10 % each](../assets/tutorials/prm-ru/dark/10-ru-compiled.png#only-dark)

| Node | A | AB | B | O |
|---|---|---|---|---|
| PERSON 12 BLOODTYPE (baraja) | 0.00 % | 0.00 % | 100.00 % | 0.00 % |
| PERSON 10 BLOODTYPE (bacteria cabeluda) | 0.00 % | 0.00 % | 0.00 % | 100.00 % |
| PERSON 34 BLOODTYPE (XX) | 10.00 % | 10.00 % | 70.00 % | 10.00 % |

With the mother's type known, XX's is the table's column for a mother of type B. Her sibling's O changes
nothing: it only tells about the mother, who is already known. Before PRM - RU 0.3.1 this click failed with
an error, because `baraja` has no mother in the table
([#2384](https://github.com/UnBBayes/unbbayes/issues/2384)).

With PRM - RU installed, **File > Open** goes straight to the file chooser, whatever you open. Before PRM - RU
0.3.0 it first showed the **New data source** dialog
([#2034](https://github.com/UnBBayes/unbbayes/issues/2034)).

## Known issues

- [#533](https://github.com/UnBBayes/unbbayes/issues/533): the other example, `BloodType.sql`, opens but cannot be
  compiled: the plug-in allows only one dependency on the same attribute. Use `BloodType_AUX.sql`.
- [#535](https://github.com/UnBBayes/unbbayes/issues/535): a person whose parents are unknown gets the first
  column of the table (B and AB impossible), and impossible evidence gives 0 % everywhere without a message.
- [#536](https://github.com/UnBBayes/unbbayes/issues/536): the compiled network places its nodes at random.

## Next steps

- [Try PRM with the API](prm-api.md): the same two questions from Java code.
- [Your first Bayesian network](../get-started/first-network.md): what you can do with the compiled network.
- [Tutorials](index.md): the other plug-ins.

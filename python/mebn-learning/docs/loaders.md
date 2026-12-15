# Loading a relational database

`mebn-learning import <source> <out> [--rules main|sensitivity]` reads a relational database, applies the
preprocessing rules of the evaluation plan (section 2.3) and writes a data folder that `mebn-learning learn` reads,
plus `labels.json` (what each state means) and `import-report.md` (rows per table, every template with its states,
every dropped or skipped column with the reason).

## Sources

**A folder of CSV files** with a `database.json` schema file and one `<table>.csv` per table (header row required):

```json
{
  "name": "my-database",
  "tables": {
    "person": {"primary_key": ["p_id"], "columns": {"zip": "categorical"}},
    "takes":  {}
  },
  "foreign_keys": [{"table": "takes", "columns": ["p_id"], "references": "person"}],
  "order": ["person.age", "person.zip"]
}
```

- `primary_key`: the key columns of the table. Foreign keys point at the referenced table's single-column key
  (or at `ref_columns`, one column).
- `columns`: only to declare a kind that should not be inferred: `numeric`, `categorical`, `text`, `date`, `id` or
  `drop`. A column of digits that is an identifier, or a coded category such as an atom type, must be declared.
- `order` (optional): the order of the templates (`table.column`), which the learner takes as given. Default: tables
  sorted so that referenced tables come first, ties by table name, then column order as in the source.

**A SQLite file** (`.sqlite`, `.sqlite3`, `.db`), opened read-only. Keys come from its `PRIMARY KEY` and `FOREIGN KEY`
declarations; there is nothing to declare, so identifiers of digits and coded categories follow the inference below.

## Data model

Entity types are tables (every table, in row order: row *i* is entity *i*). A relation is a foreign key, named
`table.column`. A template is a column that is kept, named `table.column`.

## Preprocessing

| rule | main | sensitivity (plan: second rule set) |
|---|---|---|
| numeric column | three bins at the terciles of the training rows | two bins (median) |
| categorical column with many values | more than 6 values: the 5 most frequent and `other` | more than 4: the 3 most frequent and `other` |
| missing value (blank, NULL, NA, N/A, nan, none, ?) | a state of its own, `missing`, only if the column has any | same |
| free text (mean length 40 or more), identifiers, columns with one value | dropped | same |
| dates | dropped; the values stay in `Loaded.dates` to order a split | same |
| primary and foreign key columns | dropped (they define entities and relations) | same |

"Training rows" default to all rows; `preprocess(..., train_rows=...)` takes a mask per table, and then cut points and
frequency ranking use only those rows.

### Choices the plan's text does not make

1. **Few-valued numbers are categorical.** A numeric column with no more distinct values than a categorical column may
   have (6, or 4 under the sensitivity rules) gets one state per value, not terciles.
2. **Link tables stay entity types.** The plan says a table that links two types and has no attributes becomes a
   relation. The learner's language has functional relations only (each row points at exactly one row), so a many-to-many
   link cannot be one yet; the table stays an entity type with two relations, and the report says so.
3. **A foreign key with missing values is skipped** (a row must point at exactly one row); composite keys are skipped.
   A foreign key that points at a row that does not exist is an error naming the table and row.
4. **Identifiers.** A string column with a different value in every row is an identifier. A numeric column is an
   identifier only if it is integer, unique per row, and named `id` or `…_id`; any other column of digits (for example a
   birth number) must be declared `"id"`, or it is binned as a number.
5. **Template order** as above; the learner does not learn it. The rule is exact (plan section 2.3; research lead, #1776), so that the
   Java plug-in of mebn-learning 0.5.0 can match it:
   - at each step the next table is the **first by name** among those whose referenced tables are all already placed;
   - names are compared **by Unicode code point**, case-sensitive, with no locale (`Bio` before `dispat`; `Dispat` before `bio`).
     Java's `String.compareTo` agrees except for characters outside the Basic Multilingual Plane; a `Collator` does not;
   - **every declared reference counts** for readiness, even one that is not used later as a relation; a table's reference to
     itself does not;
   - if no table is ready (a cycle), the **first remaining table by name** is placed. Known limit: a table outside a cycle that
     references it can be placed before it (`A` references `M`, `M` references `N`, `N` references `M` gives `A`, `M`, `N`).

   `tests/test_relational.py` pins the order of the `uw-cse-like` fixture (`course`, `person`, `advisedBy`, `taughtBy`, worked by hand) and
   each point above on small cases. The `"order"` list of a schema file replaces all of this. A registered run's per-database file has
   **no `"order"` list** (research lead, #1776), so the order of such a run is this rule.

## The real data sets

`mebn-learning datasets` lists UW-CSE, Mutagenesis, Hepatitis and Financial with their source and licence status. It
does not use the network. **Nothing in this package downloads them**: the licences were not found stated and the download
is not approved. The tests use small synthetic fixtures in `tests/fixtures/` that imitate the *shape* of each database
(tables, keys, foreign keys, kinds of column) from public descriptions; they are not checked against the real files, and
their row counts are the fixtures' own. `tests/make_fixtures.py` writes them.

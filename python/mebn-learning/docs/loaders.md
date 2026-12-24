# Loading a relational database

`mebn-learning import <source> <out> [--rules main|sensitivity]` reads a relational database, applies the
preprocessing rules of the evaluation plan (section 2.3) and writes a data folder that `mebn-learning learn` reads,
plus `labels.json` (what each state means) and `import-report.md` (rows per table, every template with its states,
every dropped or skipped column with the reason).

This is the evaluation's import. For your own tables, [`check-data`](own-data.md) lists every problem at once and lets you choose.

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

## RelBench databases (H5)

Since evaluation plan 1.6 the real databases of H5 are RelBench's rel-f1, rel-arxiv and rel-stack (plan section 2.3,
amendment 6). They come as parquet files, so they have their own loader and a dry-load command (#2425):

```sh
uv sync --extra parquet          # or: pip install 'mebn-learning[parquet]'
mebn-learning dry-load <database folder> data/h5/<db>/declaration.json [--rules main|sensitivity] [--out FOLDER]
```

- **pyarrow is an optional extra** (`parquet`), imported only by this loader; without it the command stops with an error
  that names the extra. The base install stays numpy and scipy.
- **The data stay outside the repository.** The folder is an argument (`manifest.yaml` and `db/<table>.parquet`, as
  RelBench publishes them); nothing derived from the data is committed. rel-f1 (CC BY-NC-SA 3.0) and rel-stack
  (CC BY-SA) put duties on any derived file we publish (plan 2.3).
- **Keys and time columns come from RelBench's `manifest.yaml`** (`pkey`, `fkeys`, `time_col`). The manifest is read by
  a small reader of the subset RelBench writes (nested mappings of scalars), not by a YAML library. A table with
  `pkey: null` is a link table: its rows are entities with one relation to each table it points at (plan 2.3,
  "Relations").
- **Column kinds come from the declaration** `data/h5/<db>/declaration.json`, written from RelBench's and the upstream
  documentation and the manifest, never from data values. It has the kinds of `database.json` (`id`, `text`, `date`,
  `drop`, `categorical`, `numeric`); for each declared kind, `doc` gives the documentation line it comes from and where.
  Columns it does not declare are classified by the rules above, so a quantity still gets the plan's rule for
  few-valued numbers. A time column must be declared `date`; its values are kept as text to order a split.
- **Every input is checked against the declaration's SHA-256** (taken from the download record): a file whose digest
  differs, or that the declaration does not list, is refused. Each file is read once into memory, hashed, and parsed from
  those same bytes (#2499), so a file changed on disk after the check cannot reach the result. The cost is the largest
  file's size in memory while its table is read: on rel-stack (posts history, 0.56 GB) the dry load's peak went from
  1.62 GB to 2.23 GB under heavyrun, with the same report.
- **Columns declared `id`, `text` or `drop` are not read**, since they are dropped anyway (rel-stack's posts and
  history are mostly text).
- **The dry-load report** (`dry-load.md`, `dry-load.json`) gives the input digests, the rows per table, each column's
  kind and the reason (a declared column cites its documentation), the relations, the references left out with why,
  the table order and the template order of plan 2.3, the time and the peak memory. It carries no data value: a
  binned column says how many bins it got, not where they were cut. There is no learning run and no score.

The held-out split and the scoring harness of H5 are #2426. Nothing is learned or scored on H5 data before the run
freeze (#2427).


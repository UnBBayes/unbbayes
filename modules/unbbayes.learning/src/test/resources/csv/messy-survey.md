# Data dictionary: messy-survey.csv

A small synthetic categorical data set for the CSV reader's missing-value handling (#1308), reusable by the
import wizard (#1304). It was written by hand for these tests; it describes no real people. Nine records, one
blank line, five columns.

Missing values are written two ways: a blank cell, and the declared marker `-99`. `None` in **Pet** is a real
category (no pet) and looks like missing on purpose: it must stay a state.

| Column | Values | Blank | -99 | Missing (declared -99) |
|---|---|---|---|---|
| Smoker | Yes, No | 2 | 0 | 2 |
| Cough | Yes, No | 0 | 2 | 2 |
| Pet | Dog, Cat, None | 1 | 0 | 1 |
| Region | North East, South, West, "West, coast" (a quoted comma) | 1 | 0 | 1 |
| Visits | 0, 1, 2 (counts read as categories) | 0 | 2 | 2 |

Read with `CsvDataSet.read(reader, "?", Set.of("-99"))`, the **Missing** column is what `getMissingCounts()`
returns. Without the declaration, `-99` is a state of Cough and Visits and only the blanks are missing.

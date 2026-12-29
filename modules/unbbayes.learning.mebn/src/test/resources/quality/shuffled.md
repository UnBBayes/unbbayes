# It doesn't predict any column better than its overall frequencies

It found no column that helps predict another.

Your tables have no dates, so the hidden rows were picked at random.

The tested rows lead to only 2 rows of TimeStep, too few to test on others. So the test is on new rows of Region within the same 2 rows of TimeStep. This says nothing about other rows of TimeStep.

Rows in different groups can still point to the same row of another table, so the ranges can be somewhat too narrow.

The saved model was learned again on all the rows, with the same choices. The scores come from before that.

## Each column, given everything else that is known

Each column is predicted given everything else that is known about the row and the rows linked to it, on rows the model hadn't seen. The gain is the drop in log-loss against the column's overall frequencies: confident mistakes cost most, and more is better.

| Column | Prediction | Gain (99.3% range) | Tested on |
|---|---|---|---|
| Region.TerrainType | No better | none | 60 rows, 60 groups by Region |
| Region.Weather | No better | none | 60 rows, 60 groups by Region |
| Object.ObjectType | No better | none | 120 rows, 49 groups by Region |
| Report.GISReport | No better | none | 120 rows, 49 groups by Region (Report.ReportedObject → Object.Location) |
| Report.ImageTypeReport | No better | none | 120 rows, 49 groups by Region (Report.ReportedObject → Object.Location) |
| Object_TimeStep.Speed | No better | none | 240 rows, 49 groups by Region |
| Report_TimeStep.MTI | No better | none | 240 rows, 49 groups by Region (Report_TimeStep.Report → Report.ReportedObject → Object.Location) |

*Better* and *Worse* need at least 30 separate groups and a range wholly on one side of zero. Below 10 groups there is no range. The range resamples whole groups, and is wider with more columns.

These rows were used for 1 test on this computer.

## Each column, from its parents only

What the arcs to a column say about it. The one-row method is a simpler one, which looks at one linked row at a time. It reads only parents too.

| Column | From its parents | Gain (99.3% range) | Over the one-row method |
|---|---|---|---|
| Region.TerrainType | No better | none | none |
| Region.Weather | No better | none | none |
| Object.ObjectType | No better | none | none |
| Report.GISReport | No better | none | none |
| Report.ImageTypeReport | No better | none | none |
| Object_TimeStep.Speed | No better | none | none |
| Report_TimeStep.MTI | No better | none | none |

## The arcs of the saved model

None.

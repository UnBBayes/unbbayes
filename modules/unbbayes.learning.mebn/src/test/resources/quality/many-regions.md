# It predicts 6 of your 7 columns better than their overall frequencies

Your tables have no dates, so the hidden rows were picked at random.

Don't rely on this model to predict Region.Weather. It found nothing that goes with Region.Weather, so there it can only repeat how often each value occurs.

The tested rows lead to only 2 rows of TimeStep, too few to test on others. So the test is on new rows of Region within the same 2 rows of TimeStep. This says nothing about other rows of TimeStep.

Rows in different groups can still point to the same row of another table, so the ranges can be somewhat too narrow.

The saved model was learned again on all the rows, with the same choices. The scores come from before that.

## Each column, given everything else that is known

Each column is predicted given everything else that is known about the row and the rows linked to it, on rows the model hadn't seen. The gain is the drop in log-loss against the column's overall frequencies: confident mistakes cost most, and more is better.

| Column | Prediction | Gain (99.3% range) | Tested on |
|---|---|---|---|
| Region.TerrainType | Better | 1.11 (1.00 to 1.22) | 60 rows, 60 groups by Region |
| Report.GISReport | Better | 0.62 (0.49 to 0.75) | 400 rows, 60 groups by Region (Report.ReportedObject → Object.Location) |
| Object.ObjectType | Better | 0.57 (0.39 to 0.72) | 400 rows, 60 groups by Region |
| Object_TimeStep.Speed | Better | 0.52 (0.42 to 0.62) | 800 rows, 60 groups by Region |
| Report.ImageTypeReport | Better | 0.31 (0.17 to 0.45) | 400 rows, 60 groups by Region (Report.ReportedObject → Object.Location) |
| Report_TimeStep.MTI | Better | 0.17 (0.12 to 0.22) | 800 rows, 60 groups by Region (Report_TimeStep.Report → Report.ReportedObject → Object.Location) |
| Region.Weather | No better | none | 60 rows, 60 groups by Region |

*Better* and *Worse* need at least 30 separate groups and a range wholly on one side of zero. Below 10 groups there is no range. The range resamples whole groups, and is wider with more columns.

These rows were used for 1 test on this computer.

## Each column, from its parents only

What the arcs to a column say about it. The one-row method is a simpler one, which looks at one linked row at a time. It reads only parents too.

| Column | From its parents | Gain (99.3% range) | Over the one-row method |
|---|---|---|---|
| Region.TerrainType | No better | none | none |
| Report.GISReport | Better | 0.62 (0.49 to 0.75) | 0.00 (0.00 to 0.00) |
| Object.ObjectType | Better | 0.33 (0.24 to 0.42) | 0.00 (-0.01 to 0.01) |
| Object_TimeStep.Speed | Better | 0.52 (0.42 to 0.62) | 0.00 (0.00 to 0.00) |
| Report.ImageTypeReport | Better | 0.31 (0.17 to 0.45) | 0.00 (0.00 to 0.00) |
| Report_TimeStep.MTI | Better | 0.17 (0.12 to 0.22) | 0.00 (0.00 to 0.00) |
| Region.Weather | No better | none | none |

## Would it help you pick?

For each value, the tested rows that the model ranks highest, a tenth of them, and how many of those have the value. A group of numbers has the limits of the saved model. Each round of the test cuts the numbers at slightly different points, which makes the ranking a little less sharp. When many rows are equally likely, they share the places.

| Column | Value | Ranked highest | Have the value | At random |
|---|---|---|---|---|
| Region.TerrainType | OffRoad | 6 | 6 | about 1.8 |
| Region.TerrainType | Road | 6 | 6 | about 2.8 |
| Region.TerrainType | VeryRough | 6 | 6 | about 1.4 |
| Report.GISReport | OffRoad | 40 | 33 | about 14.4 |
| Report.GISReport | Road | 40 | 32 | about 16.7 |
| Report.GISReport | VeryRough | 40 | 31 | about 8.9 |
| Object.ObjectType | NonVehicle | 40 | 24 | about 3.9 |
| Object.ObjectType | Tracked | 40 | 40 | about 20.0 |
| Object.ObjectType | Wheeled | 40 | 40 | about 16.1 |
| Object_TimeStep.Speed | Fast | 80 | 31 | about 4.9 |
| Object_TimeStep.Speed | Medium | 80 | 65 | about 29.4 |
| Object_TimeStep.Speed | Slow | 80 | 65 | about 37.8 |
| Object_TimeStep.Speed | Stationary | 80 | 7 | about 5.2 |
| Object_TimeStep.Speed | VeryFast | 80 | 5 | about 2.7 |
| Report.ImageTypeReport | NonVehicle | 40 | 33 | about 6.8 |
| Report.ImageTypeReport | Tracked | 40 | 24 | about 17.5 |
| Report.ImageTypeReport | Wheeled | 40 | 25 | about 15.7 |
| Report_TimeStep.MTI | Fast | 80 | 22 | about 10.0 |
| Report_TimeStep.MTI | Medium | 80 | 39 | about 28.1 |
| Report_TimeStep.MTI | NoReport | 80 | 12 | about 12.6 |
| Report_TimeStep.MTI | Slow | 80 | 41 | about 29.3 |

## The arcs of the saved model

| Arc | Does it help? | Own gain (99.3% range) | Found again in |
|---|---|---|---|
| Region.TerrainType → Report.GISReport, over Report.ReportedRegion | ✓ Helps | 0.62 (0.49 to 0.75) | 20 of 20 random halves of Region |
| Region.TerrainType → Object.ObjectType, over Report.ReportedObject backwards and Report.ReportedRegion | ✓ Helps | 0.33 (0.24 to 0.42) | 20 of 20 random halves of Region |
| Object.ObjectType → Report.ImageTypeReport, over Report.ReportedObject | ✓ Helps | 0.31 (0.17 to 0.45) | 20 of 20 random halves of Region |
| Object.ObjectType → Object_TimeStep.Speed, over Object_TimeStep.Object | ✓ Helps | 0.23 (0.15 to 0.33) | 20 of 20 random halves of Region |
| Object.ObjectType → Report_TimeStep.MTI, over Report_TimeStep.Report and Report.ReportedObject | ✓ Helps | 0.17 (0.12 to 0.22) | 20 of 20 random halves of Region |
| Region.TerrainType → Object_TimeStep.Speed, over Object_TimeStep.Object and Object.Location | ✓ Helps | 0.07 (0.03 to 0.12) | 14 of 20 random halves of Region |

**✓ Helps** means that the arc helps beyond the column's other arcs: the column was learned again from those only, and both were scored on the same hidden rows. It needs at least 30 separate groups and a range wholly above zero. **?** means that it isn't clear that the arc adds anything. Another column could sometimes take an arc's place.

**Found again:** the learner ran on 20 random halves of the groups. When an arc goes through a table where many rows share one row, it also ran on halves of that table, and the lowest count is shown.

With the column order reversed, 3 of the 6 still join the same two columns.
